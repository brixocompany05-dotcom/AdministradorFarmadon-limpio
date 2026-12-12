package com.app.administradorfarmadon.inventario.compartido.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoMaestroContrato
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.RetiroLoteContrato
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.inventario.compartido.modelo.ClienteAfectadoLote
import com.app.administradorfarmadon.inventario.compartido.modelo.PrecioCompartido
import com.app.administradorfarmadon.inventario.compartido.modelo.PreviewRetiroLote
import com.app.administradorfarmadon.inventario.compartido.modelo.RetiroLote
import com.app.administradorfarmadon.inventario.compartido.modelo.RetiroLoteSede
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Dueño de la cédula maestra fuera de la transacción de nacimiento (R25).
 *
 * Se usa después de editar la ficha de una sede: recorta la identidad nueva,
 * actualiza la cédula y propaga esa identidad a las fichas de las demás sedes
 * en un solo lote atómico. Nunca toca stock, lotes, costo de compra, mínimo,
 * ubicación ni proveedor de ninguna sede.
 */
class ProductoMaestroRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "ProductoMaestroRepo"
    }

    /**
     * Propaga la identidad de una ficha editada a la cédula y a sus hermanas.
     *
     * @param clienteId Farmacia dueña.
     * @param sucursalId Sede donde se acaba de editar la ficha.
     * @param productoId Ficha editada.
     * @param actorEmail Correo de quien hizo el cambio, para el rastro compartido.
     * @param actorNombre Nombre visible de quien hizo el cambio.
     * @param sedeNombre Nombre visible de la sede que hizo el cambio.
     * @return Cantidad de fichas de sede actualizadas, o el error real.
     */
    suspend fun propagarIdentidad(
        clienteId: String,
        sucursalId: String,
        productoId: String,
        actorEmail: String = "",
        actorNombre: String = "",
        sedeNombre: String = "",
        permiteFraccionarFinal: Boolean? = null
    ): Result<Int> {
        if (clienteId.isBlank() || sucursalId.isBlank() || productoId.isBlank()) {
            return Result.failure(IllegalArgumentException("Contexto de farmacia o sede no válido."))
        }
        return try {
            val childRef = FarmadonPaths.inventario(db, clienteId, sucursalId).document(productoId)
            // La ficha acaba de escribirse en una transacción local: el caché
            // del SDK ya tiene la verdad nueva. Una lectura Source.SERVER
            // inmediata puede traer la copia vieja del backend y revertir el
            // precio recién guardado. Se lee el caché y, si no está, el servidor.
            val childSnap = runCatching { childRef.get(Source.CACHE).await() }
                .getOrElse { childRef.get(Source.SERVER).await() }
            if (!childSnap.exists()) {
                return Result.failure(IllegalStateException("La ficha editada ya no existe en esta sede."))
            }
            val identidad = ProductoMaestroContrato.identidadDesdeFicha(childSnap.data.orEmpty())
                .toMutableMap()
            // La caché puede no haber aplicado aún el cambio de la transacción
            // recién confirmada. La persona ya eligió este valor: se propaga el
            // final explícito para que la sincronización no lo revierta.
            if (permiteFraccionarFinal != null) {
                identidad["permiteFraccionar"] = permiteFraccionarFinal
            }
            val precios = ProductoMaestroContrato.preciosDesdeFicha(childSnap.data.orEmpty())
            val principalId = identidad["presentacionPrincipalId"]?.toString().orEmpty()
            val precioPrincipal = ProductoMaestroContrato.precioPrincipal(identidad, precios)
            val masterId = childSnap.getString("productoMaestroId")
                ?.takeIf { it.isNotBlank() } ?: productoId
            val masterRef = FarmadonPaths.productoMaestro(db, clienteId, masterId)
            val masterSnap = masterRef.get(Source.SERVER).await()

            val sedesActuales = if (masterSnap.exists()) {
                leerSedes(masterSnap.get("sedes"))
            } else {
                mutableMapOf()
            }
            val candidatas = LinkedHashMap(sedesActuales)
            candidatas[sucursalId] = productoId

            val lote = db.batch()
            val sedesFinales = linkedMapOf<String, String>()
            var actualizadas = 0

            for ((sedeId, hijaId) in candidatas) {
                val ref = FarmadonPaths.inventario(db, clienteId, sedeId).document(hijaId)
                val snap = if (sedeId == sucursalId && hijaId == productoId) {
                    childSnap
                } else {
                    ref.get(Source.SERVER).await()
                }
                if (!snap.exists()) continue

                sedesFinales[sedeId] = hijaId
                val presentaciones = ProductoMaestroContrato.fusionarPresentacionesConPrecios(
                    crudoSede = snap.get("presentaciones"),
                    crudoMaestro = identidad["presentaciones"],
                    precios = precios
                )
                val updates = identidad.toMutableMap().apply {
                    this["presentaciones"] = presentaciones
                    this["productoMaestroId"] = masterId
                }
                val updatesConPrecios = ProductoMaestroContrato.aplicarPrecios(
                    ficha = updates,
                    precios = precios,
                    principalId = principalId
                )
                lote.set(ref, updatesConPrecios, SetOptions.merge())
                actualizadas++
            }

            // El rastro del precio solo se escribe cuando el precio cambió de
            // verdad. Una edición de nombre, categoría o presentación no debe
            // mover la fecha ni el responsable del último cambio de precio.
            val precioAnterior = if (masterSnap.exists()) {
                (masterSnap.get("precioVenta") as? Number)?.toDouble() ?: 0.0
            } else {
                0.0
            }
            val precioCambio = kotlin.math.abs(precioPrincipal - precioAnterior) > 0.001

            val ahora = FieldValue.serverTimestamp()
            val maestro = identidad.toMutableMap().apply {
                this["id"] = masterId
                this["clienteId"] = clienteId
                this["sedes"] = sedesFinales
                this["preciosPresentaciones"] = precios
                this["precioVenta"] = precioPrincipal
                this["actualizadoEn"] = ahora
                if (precioCambio) {
                    this["precioAnterior"] = precioAnterior
                    this["precioActualizadoPor"] = actorNombre.ifBlank { actorEmail }.ifBlank { "Sin registrar" }
                    this["precioActualizadoPorEmail"] = actorEmail
                    this["precioActualizadoEn"] = ahora
                    this["precioActualizadoEnMs"] = HoraServidor.ahoraMs()
                    this["precioActualizadoDesdeSede"] = sucursalId
                    this["precioActualizadoDesdeSedeNombre"] = sedeNombre
                }
            }
            if (!masterSnap.exists()) {
                maestro["archivadoGlobal"] = false
                maestro["creadoEn"] = ahora
            }
            lote.set(masterRef, maestro, SetOptions.merge())

            val codigoNuevo = ProductoMaestroContrato.codigoPrincipal(identidad)
            val codigoAnterior = if (masterSnap.exists()) {
                CodigoBarraHelper.limpiar(masterSnap.getString("codigoBarras").orEmpty())
            } else {
                ""
            }
            if (codigoNuevo != codigoAnterior) {
                if (codigoNuevo.isNotBlank()) {
                    val lockRef = FarmadonPaths.productosMaestrosCodigos(db, clienteId)
                        .document(codigoNuevo)
                    val lock = lockRef.get(Source.SERVER).await()
                    val duenio = if (lock.exists()) lock.getString("productoMaestroId").orEmpty() else ""
                    if (lock.exists() && duenio.isNotBlank() && duenio != masterId) {
                        return Result.failure(
                            IllegalArgumentException(
                                "El código '$codigoNuevo' ya pertenece a otro producto de la farmacia."
                            )
                        )
                    }
                    lote.set(
                        lockRef,
                        mapOf(
                            "productoMaestroId" to masterId,
                            "nombre" to identidad["nombre"]?.toString().orEmpty(),
                            "actualizadoEn" to ahora
                        )
                    )
                }
                if (codigoAnterior.isNotBlank()) {
                    val oldRef = FarmadonPaths.productosMaestrosCodigos(db, clienteId)
                        .document(codigoAnterior)
                    val old = oldRef.get(Source.SERVER).await()
                    if (old.exists() && old.getString("productoMaestroId") == masterId) lote.delete(oldRef)
                }
            }

            val claveNueva = ProductoMaestroContrato.claveIdentidad(identidad)
            val claveAnterior = if (masterSnap.exists()) {
                masterSnap.getString("identidadClave").orEmpty()
            } else {
                ""
            }
            if (claveNueva.isNotBlank() && claveNueva != claveAnterior) {
                val lockRef = FarmadonPaths.productosMaestrosIdentidad(db, clienteId)
                    .document(claveNueva)
                val lock = lockRef.get(Source.SERVER).await()
                val duenio = if (lock.exists()) lock.getString("productoMaestroId").orEmpty() else ""
                if (lock.exists() && duenio.isNotBlank() && duenio != masterId) {
                    return Result.failure(
                        IllegalArgumentException(
                            "Otro producto de la farmacia ya usa esta misma identidad."
                        )
                    )
                }
                lote.set(
                    lockRef,
                    mapOf(
                        "productoMaestroId" to masterId,
                        "nombre" to identidad["nombre"]?.toString().orEmpty(),
                        "actualizadoEn" to ahora
                    )
                )
                if (claveAnterior.isNotBlank()) {
                    val oldRef = FarmadonPaths.productosMaestrosIdentidad(db, clienteId)
                        .document(claveAnterior)
                    val old = oldRef.get(Source.SERVER).await()
                    if (old.exists() && old.getString("productoMaestroId") == masterId) lote.delete(oldRef)
                }
            }

            if (claveNueva.isNotBlank()) {
                // Un solo candado de identidad por cédula: cualquier llave
                // vieja que apunte a esta cédula se retira en el mismo lote.
                val locks = FarmadonPaths.productosMaestrosIdentidad(db, clienteId)
                    .whereEqualTo("productoMaestroId", masterId)
                    .get(Source.SERVER)
                    .await()
                for (doc in locks.documents) {
                    if (doc.id != claveNueva) lote.delete(doc.reference)
                }
            }

            lote.commit().await()
            Result.success(actualizadas)
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo propagar la identidad maestra: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Observa la cédula maestra que contiene esta ficha y devuelve su rastro
     * compartido de precio.
     *
     * La búsqueda va por `sedes.{sucursalId} == productoId`, así no se duplica
     * la lectura de la ficha hija ni se guarda una copia paralela en la
     * pantalla. Si el producto todavía no tiene cédula, emite un rastro vacío.
     *
     * @param clienteId Farmacia dueña.
     * @param sucursalId Sede actual.
     * @param productoId Ficha de inventario de la sede.
     * @return Flujo con la cantidad de sedes y el último cambio de precio.
     */
    fun observarPrecioCompartido(
        clienteId: String,
        sucursalId: String,
        productoId: String
    ): Flow<PrecioCompartido> = callbackFlow {
        if (clienteId.isBlank() || sucursalId.isBlank() || productoId.isBlank()) {
            trySend(PrecioCompartido())
            awaitClose { }
            return@callbackFlow
        }
        val registro = FarmadonPaths.productosMaestros(db, clienteId)
            .whereEqualTo("sedes.$sucursalId", productoId)
            .limit(1)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    cerrarPorErrorEscucha(error)
                    return@addSnapshotListener
                }
                trySend(precioCompartidoDesde(snapshot?.documents?.firstOrNull()))
            }
        awaitClose { registro.remove() }
    }

    /** Lee el rastro compartido de una cédula; vacío si aún no tiene precios. */
    private fun precioCompartidoDesde(doc: DocumentSnapshot?): PrecioCompartido {
        if (doc == null || !doc.exists()) return PrecioCompartido()
        val sedes = leerSedes(doc.get("sedes"))
        return PrecioCompartido(
            maestroId = doc.id,
            sedes = sedes.size,
            precioActual = (doc.get("precioVenta") as? Number)?.toDouble() ?: 0.0,
            precioAnterior = (doc.get("precioAnterior") as? Number)?.toDouble() ?: 0.0,
            actualizadoPor = doc.getString("precioActualizadoPor").orEmpty(),
            actualizadoPorEmail = doc.getString("precioActualizadoPorEmail").orEmpty(),
            actualizadoEnMs = (doc.get("precioActualizadoEnMs") as? Number)?.toLong() ?: 0L,
            actualizadoDesdeSede = doc.getString("precioActualizadoDesdeSede").orEmpty(),
            actualizadoDesdeSedeNombre = doc.getString("precioActualizadoDesdeSedeNombre").orEmpty()
        )
    }

    /**
     * Vista previa del retiro de un lote: producto, sedes que lo tienen y
     * cantidades reales, antes de confirmar.
     *
     * Es una lectura puntual: no bloquea la venta ni escribe nada. La verdad
     * final se re-lee dentro de la transacción de [marcarRetiroLote].
     *
     * @param clienteId Farmacia dueña.
     * @param sucursalId Sede desde la que se mira el lote.
     * @param productoId Ficha de esa sede.
     * @param lote Número de lote.
     * @param vencimiento Vencimiento del lote.
     * @return Vista previa con las sedes y cantidades, o la causa real.
     */
    suspend fun previsualizarRetiroLote(
        clienteId: String,
        sucursalId: String,
        productoId: String,
        lote: String,
        vencimiento: String
    ): Result<PreviewRetiroLote> {
        if (clienteId.isBlank() || sucursalId.isBlank() || productoId.isBlank() || lote.isBlank()) {
            return Result.failure(IllegalArgumentException("Faltan datos para revisar el retiro del lote."))
        }
        return try {
            val childRef = FarmadonPaths.inventario(db, clienteId, sucursalId).document(productoId)
            val childSnap = childRef.get(Source.SERVER).await()
            if (!childSnap.exists()) {
                return Result.failure(IllegalStateException("La ficha ya no existe en esta sede."))
            }
            val masterId = childSnap.getString("productoMaestroId").orEmpty().ifBlank { productoId }
            val masterSnap = FarmadonPaths.productoMaestro(db, clienteId, masterId)
                .get(Source.SERVER)
                .await()
            val sedesMap = if (masterSnap.exists()) {
                leerSedes(masterSnap.get("sedes"))
            } else {
                mutableMapOf()
            }
            sedesMap[sucursalId] = productoId
            val nombres = leerNombresSedes(clienteId)
            val afectadas = mutableListOf<RetiroLoteSede>()
            for ((sedeId, hijaId) in sedesMap) {
                val snap = if (sedeId == sucursalId && hijaId == productoId) {
                    childSnap
                } else {
                    FarmadonPaths.inventario(db, clienteId, sedeId)
                        .document(hijaId)
                        .get(Source.SERVER)
                        .await()
                }
                if (!snap.exists()) continue
                val lotesRaw = snap.get("lotes") as? Map<*, *> ?: continue
                val encontrado = buscarLote(lotesRaw, lote, vencimiento) ?: continue
                val cantidad = RetiroLoteContrato.cantidadFisica(encontrado.second)
                afectadas.add(
                    RetiroLoteSede(
                        sedeId = sedeId,
                        sedeNombre = nombres[sedeId]
                            ?: if (sedeId == sucursalId) SessionManager.sucursalNombre else sedeId,
                        productoId = hijaId,
                        cantidad = cantidad
                    )
                )
            }
            val clave = RetiroLoteContrato.clave(masterId, lote, vencimiento)
            val retiroSnap = FarmadonPaths.retirosLote(db, clienteId)
                .document(clave)
                .get(Source.SERVER)
                .await()
            val retiro = if (retiroSnap.exists()) retiroDesdeDoc(retiroSnap) else null

            Result.success(
                PreviewRetiroLote(
                    productoMaestroId = masterId,
                    productoNombre = childSnap.getString("nombre").orEmpty(),
                    lote = lote,
                    vencimiento = vencimiento,
                    sedes = afectadas.sortedBy { it.sedeNombre },
                    retiroExistente = retiro?.takeIf { it.activo },
                    clientesAfectados = emptyList(),
                    ventasRevisadas = 0,
                    clientesAfectadosLegible = true,
                    clientesAfectadosCargando = afectadas.isNotEmpty()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo previsualizar el retiro del lote: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Consulta en segundo plano qué comprobantes recientes entregaron unidades
     * de este lote, sin bloquear el botón de confirmación sanitaria.
     */
    suspend fun buscarClientesAfectadosRetiroLote(
        clienteId: String,
        sedes: List<RetiroLoteSede>,
        lote: String,
        vencimiento: String
    ): Result<Pair<List<ClienteAfectadoLote>, Int>> {
        if (clienteId.isBlank() || lote.isBlank() || sedes.isEmpty()) {
            return Result.success(emptyList<ClienteAfectadoLote>() to 0)
        }
        return try {
            Result.success(buscarClientesAfectados(clienteId, sedes, lote, vencimiento))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo consultar clientes afectados del lote: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Barrido paginado acotado del historial reciente de ventas de las sedes
     * afectadas buscando qué comprobantes entregaron unidades de este lote.
     */
    private suspend fun buscarClientesAfectados(
        clienteId: String,
        sedes: List<RetiroLoteSede>,
        lote: String,
        vencimiento: String
    ): Pair<List<ClienteAfectadoLote>, Int> {
        val ventasRepo = VentasRepository()
        val porComprobante = linkedMapOf<String, ClienteAfectadoLote>()
        var revisadas = 0
        val loteNorm = lote.trim()
        val vencNorm = vencimiento.trim()
        for (sede in sedes) {
            var ultimo: DocumentSnapshot? = null
            var paginas = 0
            while (paginas < 5) {
                var q = FarmadonPaths.ventas(db, clienteId, sede.sedeId)
                    .orderBy("fechaHoraMs", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(500L)
                if (ultimo != null) q = q.startAfter(ultimo)
                val snap = q.get(Source.SERVER).await()
                if (snap.isEmpty) break
                revisadas += snap.size()
                for (doc in snap.documents) {
                    val venta = ventasRepo.parseVenta(doc.id, doc.data) ?: continue
                    if (venta.estado == Venta.ESTADO_ANULADA ||
                        venta.estado == Venta.ESTADO_DEVOLUCION_TOTAL
                    ) continue
                    for (item in venta.items) {
                        if (item.productoId != sede.productoId) continue
                        for (consumido in item.lotesConsumidos) {
                            if (!consumido.loteNumero.equals(loteNorm, ignoreCase = true)) continue
                            if (vencNorm.isNotBlank() && consumido.vencimiento.isNotBlank() &&
                                !consumido.vencimiento.equals(vencNorm, ignoreCase = true)
                            ) continue
                            val clave = "${sede.sedeId}|${venta.numeroCompleto.ifBlank { venta.id }}"
                            val previo = porComprobante[clave]
                            val fila = ClienteAfectadoLote(
                                nombre = venta.cliente.nombre.ifBlank { "Consumidor Final" },
                                documento = venta.cliente.numeroDocumento,
                                comprobante = venta.numeroCompleto.ifBlank { venta.id },
                                fechaMs = venta.fechaHoraMs,
                                cantidadFisica = consumido.cantidadFisica +
                                    (previo?.cantidadFisica ?: 0.0),
                                sedeNombre = sede.sedeNombre
                            )
                            porComprobante[clave] = fila
                        }
                    }
                }
                if (snap.size() < 500) break
                ultimo = snap.documents.last()
                paginas++
            }
        }
        return porComprobante.values.sortedByDescending { it.fechaMs } to revisadas
    }

    /**
     * Marca un retiro de lote para toda la farmacia en UNA sola transacción:
     * escribe la cédula compartida y la marca local de cada ficha que tiene
     * el lote. Si algo falla, no queda una sede marcada y otra vendiendo.
     *
     * La transacción re-lee las fichas y las cantidades actuales. Si una venta
     * se cruza, Firestore reintenta y el retiro marca lo que realmente queda.
     *
     * @param clienteId Farmacia dueña.
     * @param sucursalId Sede desde la que se marca.
     * @param productoId Ficha de esa sede.
     * @param lote Número de lote.
     * @param vencimiento Vencimiento del lote.
     * @param motivo Motivo humano del retiro.
     * @param fuente Quién lo ordenó.
     * @param actorEmail Correo de quien marca.
     * @param actorNombre Nombre de quien marca.
     * @param sedeNombre Nombre de la sede de origen.
     * @return Retiro compartido creado, o la causa real.
     */
    suspend fun marcarRetiroLote(
        clienteId: String,
        sucursalId: String,
        productoId: String,
        lote: String,
        vencimiento: String,
        motivo: String,
        fuente: String,
        actorEmail: String,
        actorNombre: String,
        sedeNombre: String
    ): Result<RetiroLote> {
        RetiroLoteContrato.validarParametrosRetiro(
            clienteId = clienteId,
            sucursalId = sucursalId,
            productoId = productoId,
            lote = lote,
            motivo = motivo,
            fuente = fuente
        )?.let { mensaje ->
            return Result.failure(IllegalArgumentException(mensaje))
        }
        if (!PuertaDueno.puedeOperarDinero(SessionManager.rol)) {
            return Result.failure(
                SecurityException("Solo el Dueño, un Administrador o un Supervisor pueden retirar un lote.")
            )
        }
        return try {
            val nombres = leerNombresSedes(clienteId)
            val responsable = actorNombre.ifBlank { actorEmail }.ifBlank { "Sin registrar" }
            val retiro = db.runTransaction { tx ->
                val childRef = FarmadonPaths.inventario(db, clienteId, sucursalId).document(productoId)
                val childSnap = tx.get(childRef)
                if (!childSnap.exists()) throw IllegalStateException("La ficha ya no existe en esta sede.")
                val masterId = childSnap.getString("productoMaestroId").orEmpty().ifBlank { productoId }
                val masterSnap = tx.get(FarmadonPaths.productoMaestro(db, clienteId, masterId))
                val sedesMap = if (masterSnap.exists()) {
                    leerSedes(masterSnap.get("sedes"))
                } else {
                    mutableMapOf()
                }
                sedesMap[sucursalId] = productoId
                val clave = RetiroLoteContrato.clave(masterId, lote, vencimiento)
                val retiroRef = FarmadonPaths.retirosLote(db, clienteId).document(clave)
                val retiroSnap = tx.get(retiroRef)
                if (retiroSnap.exists() && retiroSnap.getString("estado") == RetiroLote.ESTADO_ACTIVO) {
                    throw IllegalStateException("Este lote ya está retirado en toda la farmacia.")
                }
                val ahoraMs = HoraServidor.ahoraMs()
                val afectadas = mutableListOf<RetiroLoteSede>()
                val escrituras = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                for ((sedeId, hijaId) in sedesMap) {
                    val ref = FarmadonPaths.inventario(db, clienteId, sedeId).document(hijaId)
                    val snap = if (sedeId == sucursalId && hijaId == productoId) childSnap else tx.get(ref)
                    if (!snap.exists()) continue
                    val lotesRaw = snap.get("lotes") as? Map<*, *> ?: continue
                    val encontrado = buscarLote(lotesRaw, lote, vencimiento) ?: continue
                    val data = encontrado.second
                    val cantidad = RetiroLoteContrato.cantidadFisica(data)
                    afectadas.add(
                        RetiroLoteSede(
                            sedeId = sedeId,
                            sedeNombre = nombres[sedeId]
                                ?: if (sedeId == sucursalId) sedeNombre else sedeId,
                            productoId = hijaId,
                            cantidad = cantidad
                        )
                    )
                    RetiroLoteContrato.aplicarMarcaLote(
                        loteData = data,
                        clave = clave,
                        motivo = motivo,
                        fuente = fuente,
                        responsable = responsable,
                        ahoraMs = ahoraMs
                    )
                    val lotes = copiarLotes(lotesRaw)
                    lotes[encontrado.first] = data
                    val updates = StockLotesContrato.paqueteStock(lotes)
                    val prioId = snap.getString("lotePrioritarioId").orEmpty()
                    if (RetiroLoteContrato.debeLimpiarPrioridad(prioId, encontrado.first, data)) {
                        StockLotesContrato.limpiarLotePrincipal(updates)
                    }
                    escrituras.add(ref to updates)
                }
                val retiro = RetiroLote(
                    id = clave,
                    productoMaestroId = masterId,
                    productoNombre = childSnap.getString("nombre").orEmpty(),
                    lote = lote,
                    vencimiento = vencimiento,
                    estado = RetiroLote.ESTADO_ACTIVO,
                    motivo = motivo,
                    fuente = fuente,
                    creadoPor = responsable,
                    creadoPorEmail = actorEmail,
                    creadoEnMs = ahoraMs,
                    sedeOrigenId = sucursalId,
                    sedeOrigenNombre = sedeNombre,
                    sedes = afectadas.sortedBy { it.sedeNombre }
                )
                tx.set(retiroRef, retiroToMap(retiro))
                for ((ref, updates) in escrituras) {
                    tx.update(ref, updates)
                }
                retiro
            }.await()
            Result.success(retiro)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo marcar el retiro del lote: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Libera un retiro activo en una sola transacción: cambia la cédula a
     * LIBERADO y limpia la marca local de todas las fichas afectadas.
     *
     * No borra el historial: conserva quién retiró, cuándo, por qué y quién
     * liberó. La cuarentena local previa no se toca.
     *
     * @param clienteId Farmacia dueña.
     * @param sucursalId Sede desde la que se libera.
     * @param productoId Ficha de esa sede.
     * @param lote Número de lote.
     * @param vencimiento Vencimiento del lote.
     * @param motivoLiberacion Motivo humano de la liberación.
     * @param actorEmail Correo de quien libera.
     * @param actorNombre Nombre de quien libera.
     * @param sedeNombre Nombre de la sede de origen.
     * @return Éxito, o la causa real.
     */
    suspend fun liberarRetiroLote(
        clienteId: String,
        sucursalId: String,
        productoId: String,
        lote: String,
        vencimiento: String,
        motivoLiberacion: String,
        actorEmail: String,
        actorNombre: String,
        sedeNombre: String
    ): Result<Unit> {
        RetiroLoteContrato.validarParametrosLiberacion(
            clienteId = clienteId,
            sucursalId = sucursalId,
            productoId = productoId,
            lote = lote,
            motivoLiberacion = motivoLiberacion
        )?.let { mensaje ->
            return Result.failure(IllegalArgumentException(mensaje))
        }
        if (!PuertaDueno.puedeOperarDinero(SessionManager.rol)) {
            return Result.failure(
                SecurityException("Solo el Dueño, un Administrador o un Supervisor pueden liberar un retiro.")
            )
        }
        return try {
            val responsable = actorNombre.ifBlank { actorEmail }.ifBlank { "Sin registrar" }
            db.runTransaction { tx ->
                val childRef = FarmadonPaths.inventario(db, clienteId, sucursalId).document(productoId)
                val childSnap = tx.get(childRef)
                if (!childSnap.exists()) throw IllegalStateException("La ficha ya no existe en esta sede.")
                val masterId = childSnap.getString("productoMaestroId").orEmpty().ifBlank { productoId }
                val clave = RetiroLoteContrato.clave(masterId, lote, vencimiento)
                val retiroRef = FarmadonPaths.retirosLote(db, clienteId).document(clave)
                val retiroSnap = tx.get(retiroRef)
                if (!retiroSnap.exists() || retiroSnap.getString("estado") != RetiroLote.ESTADO_ACTIVO) {
                    throw IllegalStateException("Este lote ya no está retirado.")
                }
                val retiro = retiroDesdeDoc(retiroSnap)
                    ?: throw IllegalStateException("No se pudo leer el retiro del lote.")
                val masterSnap = tx.get(FarmadonPaths.productoMaestro(db, clienteId, masterId))
                val sedesMap = linkedMapOf<String, String>()
                if (masterSnap.exists()) sedesMap.putAll(leerSedes(masterSnap.get("sedes")))
                retiro.sedes.forEach { sedesMap[it.sedeId] = it.productoId }
                sedesMap[sucursalId] = productoId
                val ahoraMs = HoraServidor.ahoraMs()
                val lecturas = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                for ((sedeId, hijaId) in sedesMap) {
                    val ref = FarmadonPaths.inventario(db, clienteId, sedeId).document(hijaId)
                    val snap = if (sedeId == sucursalId && hijaId == productoId) childSnap else tx.get(ref)
                    if (!snap.exists()) continue
                    val lotesRaw = snap.get("lotes") as? Map<*, *> ?: continue
                    val encontrado = buscarLote(lotesRaw, lote, vencimiento) ?: continue
                    val data = encontrado.second
                    RetiroLoteContrato.aplicarLiberacionLote(
                        loteData = data,
                        responsable = responsable,
                        ahoraMs = ahoraMs
                    )
                    val lotes = copiarLotes(lotesRaw)
                    lotes[encontrado.first] = data
                    lecturas.add(ref to StockLotesContrato.paqueteStock(lotes))
                }
                for ((ref, updates) in lecturas) {
                    tx.update(ref, updates)
                }
                tx.update(
                    retiroRef,
                    mapOf(
                        "estado" to RetiroLote.ESTADO_LIBERADO,
                        "liberadoPor" to responsable,
                        "liberadoPorEmail" to actorEmail,
                        "liberadoEn" to FieldValue.serverTimestamp(),
                        "liberadoEnMs" to ahoraMs,
                        "motivoLiberacion" to motivoLiberacion
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo liberar el retiro del lote: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Lista los retiros activos de la farmacia para la pantalla central.
     *
     * Consulta solo por `estado` (índice automático), con tope de 50 y orden
     * en memoria. No recorre productos ni sedes.
     *
     * @param clienteId Farmacia dueña.
     * @return Retiros activos, el más reciente primero.
     */
    suspend fun leerRetirosLoteActivos(clienteId: String): Result<List<RetiroLote>> {
        if (clienteId.isBlank()) return Result.failure(IllegalArgumentException("Falta la farmacia."))
        return try {
            val snap = FarmadonPaths.retirosLote(db, clienteId)
                .whereEqualTo("estado", RetiroLote.ESTADO_ACTIVO)
                .limit(50)
                .get(Source.SERVER)
                .await()
            Result.success(
                snap.documents.mapNotNull { retiroDesdeDoc(it) }
                    .sortedByDescending { it.creadoEnMs }
            )
        } catch (e: Exception) {
            Log.e(TAG, "No se pudieron leer los retiros de lote: ${e.message}", e)
            Result.failure(e)
        }
    }

    /** Lee los nombres de las sedes para mostrar el impacto con palabras reales. */
    private suspend fun leerNombresSedes(clienteId: String): Map<String, String> =
        try {
            val snap = FarmadonPaths.sucursales(db, clienteId).get(Source.SERVER).await()
            snap.documents.associate { it.id to (it.getString("nombre") ?: it.id) }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudieron leer los nombres de las sedes: ${e.message}", e)
            emptyMap()
        }

    /** Busca un lote local por número y vencimiento normalizados. */
    private fun buscarLote(
        lotesRaw: Map<*, *>,
        lote: String,
        vencimiento: String
    ): Pair<String, MutableMap<String, Any>>? {
        val loteNorm = RetiroLoteContrato.normalizarLote(lote)
        val vencNorm = RetiroLoteContrato.normalizarVencimiento(vencimiento)
        for ((k, v) in lotesRaw) {
            val m = v as? Map<*, *> ?: continue
            val num = (m["numero"] as? String) ?: k.toString()
            if (RetiroLoteContrato.normalizarLote(num) != loteNorm) continue
            val venc = (m["vencimiento"] as? String).orEmpty()
            if (RetiroLoteContrato.normalizarVencimiento(venc) != vencNorm) continue
            @Suppress("UNCHECKED_CAST")
            return k.toString() to (m as Map<String, Any>).toMutableMap()
        }
        return null
    }

    /** Copia profunda del mapa de lotes para escribir una sola vez. */
    private fun copiarLotes(raw: Any?): MutableMap<String, Any> {
        val mapa = raw as? Map<*, *> ?: return mutableMapOf()
        val salida = mutableMapOf<String, Any>()
        for ((k, v) in mapa) {
            val key = k?.toString() ?: continue
            if (v is Map<*, *>) {
                salida[key] = v.entries.associate { it.key.toString() to it.value }.toMutableMap()
            } else if (v != null) {
                salida[key] = v
            }
        }
        return salida
    }

    /** Serializa el retiro compartido para Firestore. */
    private fun retiroToMap(retiro: RetiroLote): Map<String, Any> = mapOf(
        "productoMaestroId" to retiro.productoMaestroId,
        "productoNombre" to retiro.productoNombre,
        "lote" to retiro.lote,
        "vencimiento" to retiro.vencimiento,
        "estado" to retiro.estado,
        "motivo" to retiro.motivo,
        "fuente" to retiro.fuente,
        "creadoPor" to retiro.creadoPor,
        "creadoPorEmail" to retiro.creadoPorEmail,
        "creadoEn" to FieldValue.serverTimestamp(),
        "creadoEnMs" to retiro.creadoEnMs,
        "sedeOrigenId" to retiro.sedeOrigenId,
        "sedeOrigenNombre" to retiro.sedeOrigenNombre,
        "sedes" to retiro.sedes.associate { sede ->
            sede.sedeId to mapOf(
                "sedeId" to sede.sedeId,
                "sedeNombre" to sede.sedeNombre,
                "productoId" to sede.productoId,
                "cantidad" to sede.cantidad
            )
        }
    )

    /** Lee un retiro compartido desde Firestore. */
    private fun retiroDesdeDoc(doc: DocumentSnapshot): RetiroLote? {
        if (!doc.exists()) return null
        val sedesRaw = doc.get("sedes") as? Map<*, *> ?: emptyMap<Any, Any>()
        val sedes = sedesRaw.entries.mapNotNull { (k, v) ->
            val m = v as? Map<*, *> ?: return@mapNotNull null
            RetiroLoteSede(
                sedeId = (m["sedeId"] as? String) ?: k.toString(),
                sedeNombre = (m["sedeNombre"] as? String).orEmpty(),
                productoId = (m["productoId"] as? String).orEmpty(),
                cantidad = (m["cantidad"] as? Number)?.toDouble() ?: 0.0
            )
        }
        return RetiroLote(
            id = doc.id,
            productoMaestroId = doc.getString("productoMaestroId").orEmpty(),
            productoNombre = doc.getString("productoNombre").orEmpty(),
            lote = doc.getString("lote").orEmpty(),
            vencimiento = doc.getString("vencimiento").orEmpty(),
            estado = doc.getString("estado").orEmpty().ifBlank { RetiroLote.ESTADO_ACTIVO },
            motivo = doc.getString("motivo").orEmpty(),
            fuente = doc.getString("fuente").orEmpty(),
            creadoPor = doc.getString("creadoPor").orEmpty(),
            creadoPorEmail = doc.getString("creadoPorEmail").orEmpty(),
            creadoEnMs = (doc.get("creadoEnMs") as? Number)?.toLong() ?: 0L,
            sedeOrigenId = doc.getString("sedeOrigenId").orEmpty(),
            sedeOrigenNombre = doc.getString("sedeOrigenNombre").orEmpty(),
            liberadoPor = doc.getString("liberadoPor").orEmpty(),
            liberadoEnMs = (doc.get("liberadoEnMs") as? Number)?.toLong() ?: 0L,
            motivoLiberacion = doc.getString("motivoLiberacion").orEmpty(),
            sedes = sedes
        )
    }

    /** Convierte el mapa `sedes` en un mapa seguro de IDs de fichas hijas. */
    private fun leerSedes(crudo: Any?): MutableMap<String, String> {
        val mapa = crudo as? Map<*, *> ?: return mutableMapOf()
        val salida = mutableMapOf<String, String>()
        for ((llave, valor) in mapa) {
            val sede = llave?.toString()?.trim().orEmpty()
            val hija = valor?.toString()?.trim().orEmpty()
            if (sede.isNotBlank() && hija.isNotBlank()) salida[sede] = hija
        }
        return salida
    }
}
