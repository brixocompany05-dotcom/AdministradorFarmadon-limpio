package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compras.datos.handlers.ClasificadorErrorFirestore
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.CanjeContrato
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Repositorio de Detalles de Producto en Cloud Firestore (Multi-Tenant).
 * Lee en tiempo real el producto, sus lotes activos y la bitácora de movimientos (Kardex),
 * todo aislado por sede: farmacias/{farmaciaId}/sucursales/{sucursalId}/...
 */

/**
 * Operaciones de lotes —” bloqueo, devolución, canje, anulación y merma. Transacciones atómicas todo-o-nada.
 * Extraído de ProductDetailFirestoreRepository (1.268 líneas) —” responsabilidad única.
 */
class LotesDevolucionCanjeRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object { private const val TAG = "LotesDevolucionCanjeRepository" }

    internal suspend fun registrarCanjeProducto(
        clienteId: String,
        sucursalId: String,
        productId: String,
        loteOrigen: LoteProducto,
        cantidadCanjeada: Double,
        nuevoLoteNumero: String,
        nuevoVencimiento: String,
        guiaCanje: String,
        motivo: String,
        usuarioEmail: String,
        operacionId: String = "",
        huella: String = "",
        usuarioNombre: String = ""
    ): ResultadoOperacionFinanciera {
        if (clienteId.isBlank() || sucursalId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                SecurityException("Aislamiento entre farmacias: contexto de farmacia o sucursal no válido."),
                "Aislamiento entre farmacias: contexto de farmacia o sucursal no válido."
            )
        }
        if (productId.isBlank() || loteOrigen.numero.isBlank() || cantidadCanjeada <= 0 || nuevoLoteNumero.isBlank() || nuevoVencimiento.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Datos insuficientes para procesar el canje de producto."),
                "Datos insuficientes para procesar el canje de producto."
            )
        }
        if ((cantidadCanjeada % 1.0) != 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La cantidad canjeada debe ser un número entero (no se admiten fracciones: $cantidadCanjeada)."),
                "La cantidad canjeada debe ser un número entero."
            )
        }
        if (motivo.trim().isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo de canje es obligatorio."),
                "El motivo de canje es obligatorio."
            )
        }
        val diasNuevo = FechaVencimientoHelper.diasHastaVencer(nuevoVencimiento.trim())
        if (diasNuevo != null && diasNuevo <= 0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El vencimiento nuevo $nuevoVencimiento está vencido o es hoy."),
                "El vencimiento nuevo $nuevoVencimiento está vencido o es hoy."
            )
        }

        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val idemFinal = resolverIdentidadCanje(operacionId, huella)
            val opRef = if (operacionId.isNotBlank()) {
                FarmadonPaths.operacionesCompras(db, clienteId, sucursalId).document(operacionId.trim())
            } else null
            val ahoraMs = HoraServidor.ahoraMs()
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val fechaLegible = sdf.format(Date(ahoraMs))

            val productRef = tiendaRef.collection("inventario").document(productId)
            val movimientoSalidaRef = tiendaRef.collection("movimientos").document("idem_$idemFinal")
            val movimientoEntradaRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())
            val canjeRef = tiendaRef.collection("canjes_proveedores").document(UUID.randomUUID().toString())

            val cleanKeyOrigen = FechaVencimientoHelper.llaveLote(loteOrigen.numero)
            val cleanKeyNuevo = FechaVencimientoHelper.llaveLote(nuevoLoteNumero)

            val resultadoTx = db.runTransaction { tx ->
                // 1. Verificación atómica en operaciones_compras (R14)
                if (opRef != null) {
                    val opSnap = tx.get(opRef)
                    if (opSnap.exists()) {
                        val huellaOp = opSnap.getString("huella").orEmpty()
                        return@runTransaction if (huellaOp == huella) {
                            ResultadoOperacionFinanciera.YaAplicada("El canje de producto ya estaba registrado; no se repitió.")
                        } else {
                            ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '$operacionId' pero distinto contenido.")
                        }
                    }
                }

                val snap = tx.get(productRef)
                if (!snap.exists()) throw IllegalStateException("El producto no existe en inventario.")
                if (tx.get(movimientoSalidaRef).exists()) {
                    return@runTransaction ResultadoOperacionFinanciera.YaAplicada("El canje ya fue aplicado.")
                }

                val lotesMap = (snap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
                lotesMap.entries.removeIf { (_, v) ->
                    val m = v as? Map<*, *>
                    val c = (m?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                    val cb = (m?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0
                    c < 0.001 && cb < 0.001
                }
                val res3 = FechaVencimientoHelper.resolverLote(lotesMap, loteOrigen.numero)
                    ?: throw IllegalStateException("El lote origen '${loteOrigen.numero}' ya no está disponible en inventario o fue consumido en otra terminal.")
                val (cleanKeyOrigenReal, loteDataOrigen) = res3
                val cantDisponible = (loteDataOrigen["cantidad"] as? Number)?.toDouble() ?: 0.0
                val cantBloqueada = (loteDataOrigen["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                val totalOrigen = cantDisponible + cantBloqueada

                if (cantidadCanjeada > totalOrigen) {
                    throw IllegalStateException("La cantidad a canjear ($cantidadCanjeada) supera el saldo total del lote origen ($totalOrigen).")
                }

                // El canje opera sobre el SALDO TOTAL del lote (disponible + cuarentena).
                // Un medicamento sospechoso jamás debe volver a estar "disponible" para poder canjearlo.
                val totalOperable = cantDisponible + cantBloqueada
                if (cantidadCanjeada > totalOperable) {
                    throw IllegalStateException("La cantidad a canjear ($cantidadCanjeada) supera el saldo total del lote ($totalOperable).")
                }

                val desdeDisponible = minOf(cantidadCanjeada, cantDisponible)
                val desdeBloqueada = cantidadCanjeada - desdeDisponible
                loteDataOrigen["cantidad"] = (cantDisponible - desdeDisponible).coerceAtLeast(0.0)
                loteDataOrigen["cantidadBloqueada"] = (cantBloqueada - desdeBloqueada).coerceAtLeast(0.0)
                loteDataOrigen["ultimoCanje"] = Timestamp(Date(HoraServidor.ahoraMs()))
                lotesMap[cleanKeyOrigenReal] = loteDataOrigen

                // 2. Acreditar en el lote nuevo
                val costoUnitarioHistorico = CostoRealLote.costoUnitario(loteDataOrigen)

                // Proveedor/factura FRESCOS del lote origen (leídos dentro del candado):
                // el lote nuevo hereda la cadena de trazabilidad completa, nunca vacía.
                val proveedorOrigenId = (loteDataOrigen["proveedorId"] as? String)?.trim().orEmpty()
                    .ifBlank { loteOrigen.proveedorId.trim() }
                val proveedorOrigenNombre = ((loteDataOrigen["proveedor"] as? String)
                    ?: (loteDataOrigen["proveedorNombre"] as? String)
                    ?: "").trim().ifBlank { loteOrigen.proveedorNombre.trim() }
                val facturaOrigenTxt = (loteDataOrigen["factura"] as? String)?.trim().orEmpty()
                    .ifBlank { loteOrigen.nroFactura.trim() }

                // El lote nuevo puede existir bajo llave moderna, legada o con otra capitalización:
                // resolverLote lo encuentra en los 3 casos y jamás crea una llave duplicada.
                val resNuevo = FechaVencimientoHelper.resolverLote(lotesMap, nuevoLoteNumero)
                val keyLoteNuevo = resNuevo?.first ?: cleanKeyNuevo
                val loteDataNuevo = resNuevo?.second ?: mutableMapOf<String, Any>()
                val cantNuevoActual = (loteDataNuevo["cantidad"] as? Number)?.toDouble() ?: 0.0
                val vtoExistenteNuevo = (loteDataNuevo["vencimiento"] as? String)?.takeIf { it.isNotBlank() }?.let { FechaVencimientoHelper.normalizar(it) }
                val vtoNuevoNorm = FechaVencimientoHelper.normalizar(nuevoVencimiento.trim()) ?: nuevoVencimiento.trim()
                if (vtoExistenteNuevo != null && vtoExistenteNuevo.isNotBlank() && vtoNuevoNorm.isNotBlank() && vtoExistenteNuevo != vtoNuevoNorm) {
                    throw IllegalArgumentException("El lote $nuevoLoteNumero ya vive con vencimiento $vtoExistenteNuevo. Ingresaste $vtoNuevoNorm — si es el mismo lote, usa $vtoExistenteNuevo.")
                }
                loteDataNuevo["numero"] = nuevoLoteNumero.trim().uppercase()
                loteDataNuevo["loteId"] = FechaVencimientoHelper.llaveLote(nuevoLoteNumero)
                loteDataNuevo["vencimiento"] = vtoExistenteNuevo ?: vtoNuevoNorm
                loteDataNuevo["cantidad"] = (cantNuevoActual + cantidadCanjeada).coerceAtLeast(0.0)
                loteDataNuevo["costoCompraUnitario"] = costoUnitarioHistorico
                loteDataNuevo["costoUnitario"] = costoUnitarioHistorico
                loteDataNuevo["proveedor"] = proveedorOrigenNombre
                loteDataNuevo["proveedorId"] = proveedorOrigenId
                loteDataNuevo["factura"] = facturaOrigenTxt
                // Compatibilidad: también deja llaves lectoras antiguas por si cliente viejo lee nroFactura
                loteDataNuevo["proveedorNombre"] = proveedorOrigenNombre
                loteDataNuevo["nroFactura"] = facturaOrigenTxt
                loteDataNuevo["esCanje"] = true
                loteDataNuevo["actualizadoEl"] = Timestamp(Date(HoraServidor.ahoraMs()))
                lotesMap[keyLoteNuevo] = loteDataNuevo

                // Si el lote origen quedó en 0 (y la reposición NO es el mismo lote),
                // desaparece del stock activo; su historial queda en el kardex.
                val cantidadOrigenFinal = (loteDataOrigen["cantidad"] as? Number)?.toDouble() ?: 0.0
                val bloqueadaOrigenFinal = (loteDataOrigen["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                val esMismoLote = cleanKeyNuevo.equals(cleanKeyOrigenReal, true)
                if (!esMismoLote && cantidadOrigenFinal <= 0.001 && bloqueadaOrigenFinal <= 0.001) {
                    lotesMap.remove(cleanKeyOrigenReal)
                }

                // Paquete único del canje (R25): ficha, asientos, expediente y diario
                // nacen del mismo Padre con los mismos valores.
                val empaqueCanje = (snap.getString("empaque") ?: snap.getString("unidadVisualInventario") ?: "").trim()
                val paquete = CanjeContrato.paqueteCanje(
                    lotes = lotesMap,
                    movimientoSalidaId = movimientoSalidaRef.id,
                    movimientoEntradaId = movimientoEntradaRef.id,
                    canjeId = canjeRef.id,
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    productId = productId,
                    productoNombre = (snap.getString("nombre") ?: ""),
                    empaque = empaqueCanje,
                    loteOrigenNumero = loteOrigen.numero,
                    nuevoLoteNumero = nuevoLoteNumero,
                    nuevoVencimiento = nuevoVencimiento,
                    cantidadCanjeada = cantidadCanjeada,
                    costoUnitarioHistorico = costoUnitarioHistorico,
                    proveedorNombre = proveedorOrigenNombre,
                    facturaOrigen = facturaOrigenTxt,
                    guiaCanje = guiaCanje,
                    motivo = motivo,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = usuarioNombre,
                    operacionId = operacionId,
                    huella = huella,
                    fechaLegible = fechaLegible,
                    ahoraMs = ahoraMs
                )
                val updatesProducto = paquete.ficha
                // Si el lote origen principal de consumo queda en 0, se limpia solo.
                if (((loteDataOrigen["cantidad"] as? Number)?.toDouble() ?: 0.0) <= 0.0) {
                    val principalActual = snap.getString("lotePrioritarioId") ?: ""
                    if (principalActual.isNotBlank() &&
                        (principalActual.equals(cleanKeyOrigen, true) || principalActual.equals(loteOrigen.numero, true))
                    ) {
                        StockLotesContrato.limpiarLotePrincipal(updatesProducto)
                    }
                }
                tx.update(
                    productRef,
                    updatesProducto
                )
                tx.set(movimientoSalidaRef, paquete.kardexSalida)
                tx.set(movimientoEntradaRef, paquete.kardexEntrada)
                tx.set(canjeRef, paquete.canje)
                if (opRef != null) {
                    tx.set(opRef, paquete.journal)
                }

                ResultadoOperacionFinanciera.Aplicada("Canje de producto registrado con éxito. Lote nuevo: ${nuevoLoteNumero.trim().uppercase()}.")
            }.await()

            when (resultadoTx) {
                is ResultadoOperacionFinanciera.Aplicada -> resultadoTx
                is ResultadoOperacionFinanciera.YaAplicada -> resultadoTx
                is ResultadoOperacionFinanciera.Conflicto -> resultadoTx
                is ResultadoOperacionFinanciera.ErrorPermanente -> resultadoTx
                else -> resultadoTx
            }
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Canje rechazado por validación: ${e.message}", e)
            ResultadoOperacionFinanciera.ErrorPermanente(e, e.message ?: "Datos inválidos para el canje.")
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Canje rechazado por estado: ${e.message}", e)
            ResultadoOperacionFinanciera.ErrorPermanente(e, e.message ?: "Estado inválido para el canje.")
        } catch (e: Exception) {
            Log.e(TAG, "Error registrando canje de $cantidadCanjeada unidades del producto $productId (lote ${loteOrigen.numero}): ${e.message}", e)
            clasificarFallaCanje(e)
        }
    }

    /**
     * Resuelve la identidad idempotente del canje con respaldo estable.
     *
     * Usa la identidad que trae la operación; si viene vacía, usa la huella
     * del contenido (igual contenido = igual identidad, así el reintento se
     * reconoce en el diario y no duplica). Solo sin ambas genera una nueva,
     * porque ahí no hay operación anterior que reconocer.
     *
     * @param operacionId Identidad que trae la operación (puede venir vacía).
     * @param huella Huella SHA-256 del contenido, estable entre reintentos.
     * @return Identidad a usar en el diario y en el asiento de salida.
     */
    internal fun resolverIdentidadCanje(operacionId: String, huella: String): String =
        operacionId.trim().ifBlank { huella.trim().ifBlank { UUID.randomUUID().toString() } }

    /**
     * Clasifica una falla del canje sin vestirla de definitiva.
     *
     * Un corte de red o un tiempo agotado NO es permanente: la nube quizá
     * guardó y solo se perdió la respuesta. Esos casos quedan DESCONOCIDOS
     * (pendientes de confirmar) con causa y siguiente paso en palabras de
     * persona; el reintento usa la misma identidad y no duplica. Solo lo
     * demás queda permanente, como antes.
     *
     * @param error Falla tal como llegó.
     * @return Desconocido si fue red o tiempo agotado; permanente en otro caso.
     */
    internal fun clasificarFallaCanje(error: Exception): ResultadoOperacionFinanciera {
        if (ClasificadorErrorFirestore.esErrorReintentable(error)) {
            return ResultadoOperacionFinanciera.Desconocido(
                TraductorErroresHumanos.traducir(error, "registrar el canje").texto()
            )
        }
        return ResultadoOperacionFinanciera.ErrorPermanente(error, error.message ?: "No se pudo registrar el canje.")
    }

    /**
     * Revisa los datos para resolver un reclamo antes de tocar la base.
     *
     * Todo en lenguaje de persona: si algo falta, devuelve el aviso listo
     * para mostrar en pantalla con su siguiente paso.
     *
     * @param reclamoId Identificador del reclamo a resolver.
     * @param resolucion Resultado elegido (canje, nota de crédito, rechazo).
     * @param clienteId Farmacia activa de la sesión.
     * @param sucursalId Sucursal activa de la sesión.
     * @return Aviso para la persona, o null cuando todo está completo.
     */
    internal fun validarResolucionReclamo(
        reclamoId: String,
        resolucion: String,
        clienteId: String,
        sucursalId: String
    ): String? {
        if (clienteId.isBlank() || sucursalId.isBlank()) {
            return "No hay farmacia activa. Cierra y vuelve a entrar, luego reintenta."
        }
        if (reclamoId.isBlank()) {
            return "El reclamo no tiene identificador. Cierra y vuelve a abrir la lista."
        }
        if (resolucion.trim().isBlank()) {
            return "Falta elegir el resultado del reclamo antes de guardar."
        }
        return null
    }

    /**
     * Arma los datos de la solución del reclamo con una sola forma canónica.
     *
     * @param resolucion Resultado elegido ya validado.
     * @param detalle Explicación de la solución.
     * @param ahoraMs Momento de la solución en milisegundos.
     * @return Mapa listo para actualizar la ficha del reclamo.
     */
    internal fun datosResolucionReclamo(
        resolucion: String,
        detalle: String,
        ahoraMs: Long
    ): Map<String, Any> = mapOf(
        "estado" to "RESUELTO",
        "resolucion" to resolucion.trim(),
        "detalleResolucion" to detalle.trim(),
        "fechaResolucion" to Timestamp(Date(ahoraMs))
    )

    /**
     * Resuelve un reclamo abierto y espera la confirmación del servidor.
     *
     * Guarda dentro de una transacción: lee la ficha, y si ya quedó resuelta
     * el reintento no duplica nada. Si algo falla, devuelve el error con su
     * causa para mostrarlo en pantalla con reintento.
     *
     * @param productId Producto del reclamo (se conserva por compatibilidad).
     * @param reclamo Expediente del reclamo a resolver.
     * @param resolucion Resultado elegido (canje, nota de crédito, rechazo).
     * @param detalle Explicación de la solución.
     * @param clienteId Farmacia activa de la sesión.
     * @param sucursalId Sucursal activa de la sesión.
     * @return Éxito vacío, o la falla con el aviso para la persona.
     */
    internal suspend fun resolverReclamo(
        productId: String,
        reclamo: ExpedienteReclamoProveedor,
        resolucion: String,
        detalle: String,
        clienteId: String,
        sucursalId: String
    ): Result<Unit> {
        val aviso = validarResolucionReclamo(reclamo.id, resolucion, clienteId, sucursalId)
        if (aviso != null) return Result.failure(IllegalArgumentException(aviso))
        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val ref = tiendaRef.collection("reclamos_proveedores").document(reclamo.id.trim())
            val updates = datosResolucionReclamo(resolucion, detalle, HoraServidor.ahoraMs())
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    throw IllegalStateException("El reclamo ya no existe. Cierra y vuelve a abrir la lista.")
                }
                if (snap.getString("estado") == "RESUELTO") return@runTransaction
                tx.update(ref, updates)
            }.await()
            Result.success(Unit)
        } catch (e: IllegalStateException) {
            Log.e(TAG, "No se pudo resolver reclamo ${reclamo.id}: ${e.message}", e)
            Result.failure(e)
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Resolución de reclamo rechazada: ${e.message}", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Error resolviendo reclamo ${reclamo.id}: ${e.message}", e)
            Result.failure(
                IllegalStateException(
                    TraductorErroresHumanos.traducir(e, "guardar la solución del reclamo").texto(),
                    e
                )
            )
        }
    }
}
