package com.app.administradorfarmadon.inventario.compartido.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.ProveedorContrato
import com.app.administradorfarmadon.compras.logica.agruparLegadosPorProveedor
import com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor
import com.app.administradorfarmadon.compras.logica.formatearCantidadPedidosEnCamino
import com.app.administradorfarmadon.compras.logica.mensajeFalloDeLote
import com.app.administradorfarmadon.inventario.compartido.modelo.EntradaHistorialEstadoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.MovimientoSaldoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

/**
 * Repositorio de Proveedores / Distribuidores en Cloud Firestore (Multi-Tenant).
 * Permite listar, observar en tiempo real y registrar proveedores reutilizables por sede.
 */
class ProveedorRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "ProveedorRepository"

        /**
         * Entrada canónica del historial de vínculo (una sola dueña, R25).
         *
         * La usan la puerta única y la auto-vinculación al recibir: mismo
         * historial nazca donde nazca el vínculo.
         *
         * @param proveedorId Id del proveedor vinculado.
         * @param proveedorNombre Nombre del proveedor vinculado.
         * @param hastaEl Fecha real del cambio con hora del servidor (nunca centinela en arreglos).
         * @param cambiadoPorEmail Quien hizo el cambio.
         * @param accion Qué pasó (asignación o desvinculación).
         * @param operacionId Huella idempotente de la operación.
         * @return Mapa listo para arrayUnion.
         */
        internal fun entradaHistorialVinculo(
            proveedorId: String,
            proveedorNombre: String,
            hastaEl: com.google.firebase.Timestamp,
            cambiadoPorEmail: String,
            accion: String,
            operacionId: String
        ): Map<String, Any> = mapOf(
            "proveedorId" to proveedorId,
            "proveedorNombre" to proveedorNombre,
            "hastaEl" to hastaEl,
            "cambiadoPorEmail" to cambiadoPorEmail,
            "accion" to accion,
            "operacionId" to operacionId
        )

        /**
         * Campos canónicos del vínculo en la ficha (una sola dueña, R25).
         *
         * Espejos + limpieza de legados + historial. La puerta única y la
         * auto-vinculación al recibir escriben exactamente esta forma.
         *
         * @param proveedorId Id del proveedor vinculado.
         * @param proveedorNombre Nombre del proveedor vinculado.
         * @param entradaHistorial Entrada de [entradaHistorialVinculo].
         * @return Mapa listo para update.
         */
        internal fun camposVinculo(
            proveedorId: String,
            proveedorNombre: String,
            entradaHistorial: Map<String, Any>
        ): Map<String, Any> = mapOf(
            "proveedorId" to proveedorId,
            "proveedorNombre" to proveedorNombre,
            "proveedor" to proveedorNombre,
            "proveedorBaseNombre" to FieldValue.delete(),
            "distribuidor" to FieldValue.delete(),
            "historialProveedores" to FieldValue.arrayUnion(entradaHistorial)
        )
    }

    private fun getClienteId(): String {
        // Solo la farmacia real de la sesión es válida como contenedor (R1): nunca
        // el uid de un usuario, que no es una farmacia y mezclaría datos.
        return SessionManager.clienteIdGarantizado
    }

    fun llaveNombre(name: String): String {
        // Una sola dueña de la llave (F1): la misma que usan las reservas y los
        // caminos legados que solo conocen el nombre del proveedor.
        return ProveedorContrato.llaveNombre(name)
    }

    // ── FASE 1 · Extracciones mínimas testeables (misma lógica, mismo orden, solo movida) ──

    /**
     * D4: Transacción atómica de creación de proveedor con reserva única en
     * proveedores_nombres Y proveedores_ruc (G3). TODAS las lecturas primero,
     * TODAS las escrituras después.
     */
    internal fun aplicarCreacionProveedorEnTx(
        tx: Transaction,
        docRef: DocumentReference,
        nombreDocRef: DocumentReference,
        rucDocRef: DocumentReference,
        provId: String,
        nomLimpio: String,
        dataNueva: Map<String, Any?>
    ) {
        // 1. TODAS LAS LECTURAS PRIMERO
        val snap = tx.get(docRef)
        val snapNombre = tx.get(nombreDocRef)
        val snapRuc = tx.get(rucDocRef)

        // El documento fiscal ya reservado por OTRO (nombre distinto o id ajeno) rebota
        // con el dueño real: dos tablets con el mismo RUC a la vez → 1 gana, 1 ve "es de X".
        if (snapRuc.exists()) {
            val titularRuc = snapRuc.getString("proveedorId").orEmpty()
            val nombreTitularRuc = snapRuc.getString("nombre").orEmpty()
            val esPropia = titularRuc == provId &&
                (nombreTitularRuc.isBlank() || nombreTitularRuc.equals(nomLimpio, ignoreCase = true))
            if (!esPropia) {
                throw IllegalStateException(
                    "Ese documento ya es de '${nombreTitularRuc.ifBlank { "otro proveedor" }}'."
                )
            }
        }

        // El documento ya existe: o es un proveedor distinto (se rechaza con la verdad)
        // o es EL MISMO intento que ya había quedado guardado cuando se cortó la
        // respuesta de la red. Mismo contenido = éxito honesto: no se duplica nada y
        // a quien acaba de registrarlo no se le suelta un "ya existe" falso (R9, F10).
        if (snap.exists()) {
            if (ProveedorContrato.esMismaFichaCreacion(snap.data, dataNueva)) return
            throw IllegalStateException("Ya existe un proveedor con este RUC o identificador ('${nomLimpio}'). Revisa la lista antes de registrarlo.")
        }
        val titular = snapNombre.getString("proveedorId")
        if (snapNombre.exists() && !titular.isNullOrBlank() && titular != provId) {
            throw IllegalStateException("Ya existe el proveedor '$nomLimpio'. Usa otro nombre o edita la ficha.")
        }

        // 2. TODAS LAS ESCRITURAS DESPUÉS
        // Un solo reloj (F2): las reservas usan la hora del servidor, igual que
        // la ficha (actualizadoEl). El reloj de la tablet puede estar movido y
        // partiría la operación en dos tiempos distintos.
        val ahoraServidor = FieldValue.serverTimestamp()
        tx.set(docRef, dataNueva, com.google.firebase.firestore.SetOptions.merge())
        tx.set(nombreDocRef, ProveedorContrato.reservaNombre(provId, ahoraServidor, true))
        tx.set(rucDocRef, ProveedorContrato.reservaRuc(provId, nomLimpio, ahoraServidor, true))
    }

    /**
     * D4: Transacción atómica de edición con migración de reserva de nombre y de
     * documento fiscal (G3). El candado del RUC vive DENTRO de la misma escritura:
     * reservar el nuevo, liberar el viejo y actualizar la ficha van juntos.
     * TODAS las lecturas primero, TODAS las escrituras después.
     */
    internal fun aplicarEdicionProveedorEnTx(
        tx: Transaction,
        docRef: DocumentReference,
        nombresCol: CollectionReference,
        nombreDocRef: DocumentReference,
        rucCol: CollectionReference,
        rucDocRef: DocumentReference,
        provId: String,
        nomLimpio: String,
        newKey: String,
        data: Map<String, Any?>
    ) {
        // 1. TODAS LAS LECTURAS PRIMERO
        val snap = tx.get(docRef)
        if (!snap.exists()) {
            throw IllegalStateException(
                "El proveedor fue eliminado mientras lo editabas; no se guardó. " +
                    "Cierra el formulario y revisa la lista de proveedores."
            )
        }
        val oldNombre = snap.getString("nombre")?.trim().orEmpty()
        val oldKey = snap.getString("nombreKey")?.trim().takeIf { !it.isNullOrBlank() } ?: llaveNombre(oldNombre)
        val oldRuc = snap.getString("idFiscal")?.trim().orEmpty()
        val newRuc = data["idFiscal"]?.toString()?.trim().orEmpty()

        val snapNuevoNombre = if (oldKey != newKey) tx.get(nombreDocRef) else null

        if (snapNuevoNombre != null && snapNuevoNombre.exists()) {
            val titular = snapNuevoNombre.getString("proveedorId")
            if (!titular.isNullOrBlank() && titular != provId) {
                throw IllegalStateException("Ya existe el proveedor '$nomLimpio'. Usa otro nombre o edita la ficha.")
            }
        }

        // Documento nuevo (o el mismo, por migración de fichas viejas sin reserva).
        val snapRucNuevo = tx.get(rucDocRef)
        if (snapRucNuevo.exists()) {
            val titularRuc = snapRucNuevo.getString("proveedorId").orEmpty()
            if (!titularRuc.isNullOrBlank() && titularRuc != provId) {
                val nombreTitular = snapRucNuevo.getString("nombre").orEmpty()
                throw IllegalStateException(
                    "Ese documento ya es de '${nombreTitular.ifBlank { "otro proveedor" }}'."
                )
            }
        }

        val rucCambio = newRuc.isNotBlank() && !oldRuc.equals(newRuc, ignoreCase = true)
        val rucViejoRef = if (rucCambio && oldRuc.isNotBlank()) rucCol.document(oldRuc) else null
        val snapRucViejo = rucViejoRef?.let { tx.get(it) }

        // 2. TODAS LAS ESCRITURAS DESPUÉS
        if (oldKey != newKey && oldKey.isNotBlank()) {
            tx.delete(nombresCol.document(oldKey))
            tx.set(nombreDocRef, ProveedorContrato.reservaNombre(provId, FieldValue.serverTimestamp(), false))
        } else if (oldKey == newKey) {
            // Padre (R25/F2): la reserva nace del contrato con sello del
            // servidor; el merge conserva el creadoEl de la creación.
            tx.set(nombreDocRef, ProveedorContrato.reservaNombre(provId, FieldValue.serverTimestamp(), false), com.google.firebase.firestore.SetOptions.merge())
        }

        // Reserva del documento fiscal en la MISMA transacción que la ficha.
        if (rucCambio) {
            if (snapRucViejo != null && snapRucViejo.exists()) {
                val titularViejo = snapRucViejo.getString("proveedorId")
                if (titularViejo.isNullOrBlank() || titularViejo == provId) {
                    tx.delete(rucViejoRef)
                }
            }
            tx.set(rucDocRef, ProveedorContrato.reservaRuc(provId, nomLimpio, FieldValue.serverTimestamp(), false))
        } else if (newRuc.isNotBlank()) {
            // Misma ficha, misma RUC: crea la reserva si faltaba (migración al editar).
            // Padre (R25/F2) con sello del servidor; el merge conserva el creadoEl.
            tx.set(
                rucDocRef,
                ProveedorContrato.reservaRuc(provId, nomLimpio, FieldValue.serverTimestamp(), false),
                com.google.firebase.firestore.SetOptions.merge()
            )
        }

        // Preservar explícitamente saldoAFavor e historialSaldoAFavor del proveedor:
        // SetOptions.merge() garantiza que campos no incluidos en data (saldoAFavor, historialSaldoAFavor, creditoId)
        // se mantengan intactos en Firestore sin ser sobrescritos.
        tx.set(docRef, data, com.google.firebase.firestore.SetOptions.merge())
    }

    /**
     * Cuerpo de la transacción de baja atómica Todo-o-Nada (R9, R25).
     * Ejecuta TODAS las lecturas primero y TODAS las escrituras después,
     * unificando la baja de la ficha, la limpieza de carritos, la reasignación/desvinculación
     * de productos y el asiento de auditoría en el mismo acto transaccional.
     *
     * La verdad se decide AQUÍ, no en la pantalla (F2, R26):
     * - Si otra terminal ya archivó al proveedor con OTRA decisión, la baja se rechaza sin
     *   escribir nada. Si la decisión es la misma, el resultado ya está alcanzado.
     * - Si quedan productos por mover, el reintento continúa la MISMA operación: reutiliza
     *   la huella y el total originales de la firma, conserva quién archivó primero y deja
     *   sus asientos marcados como continuación (F4).
     * - El proveedor destino solo se revalida cuando de verdad hay productos que mover.
     * - El borrador de reposición se vuelve a comprobar adentro con la clave canónica
     *   `prov_<id>` (la misma que usan el preflight y el escritor del carrito).
     * (Los pedidos en camino se comprueban en el preflight justo antes de abrir la transacción:
     * Firestore no permite leer una búsqueda dentro de una transacción, y fingir que sí
     * dejaría el hueco abierto sin decirlo.)
     *
     * @param modoBaja Decisión tomada sobre los productos.
     * @param operacionIdBaja Huella del intento que nace en esta llamada (se firma si la ficha aún está activa).
     * @param totalProductosBaja Total real de productos del intento que nace en esta llamada.
     * @param construirAuditoria Construye el asiento del bloque con la huella y el total efectivos.
     * @param destinoRef Ficha del proveedor destino cuando se transfieren productos; null si no hay destino.
     * @param claveCarritoDe Clave del borrador por nombre (dueña: CarritoReposicionDatos).
     * @param claveCarritoPorId Clave canónica del borrador por ID, `prov_<id>`.
     * @return Qué ocurrió: si el resultado ya estaba completo y la firma efectiva de la operación.
     */
    internal fun aplicarBajaEnTransaccion(
        tx: Transaction,
        docRef: DocumentReference,
        carritoCol: CollectionReference,
        ahoraMs: Long,
        usuarioEmail: String,
        modoBaja: ProveedorContrato.ModoBaja,
        operacionIdBaja: String,
        totalProductosBaja: Int,
        productosUpdates: List<Pair<DocumentReference, Map<String, Any>>> = emptyList(),
        construirAuditoria: ((operacionId: String, totalProductos: Int, esContinuacion: Boolean) -> Pair<DocumentReference, Map<String, Any>>)? = null,
        destinoRef: DocumentReference? = null,
        claveCarritoDe: (String) -> String,
        claveCarritoPorId: (String) -> String
    ): ResultadoTransaccionBaja {
        // 1. TODAS LAS LECTURAS PRIMERO (Regla Cloud Firestore: All reads must precede all writes)
        val snap = tx.get(docRef)
        if (!snap.exists()) throw IllegalStateException("El proveedor no existe o ya fue retirado.")

        val provNombre = (snap.getString("nombre") ?: "").trim()
        val destinoId = destinoRef?.id.orEmpty()

        // La firma de la baja es la decisión original completa: modo, destino, huella y total.
        val yaArchivado = snap.getBoolean("activo") == false
        val mismaFirma = yaArchivado &&
            snap.getString("bajaModo") == modoBaja.name &&
            snap.getString("bajaDestinoId").orEmpty() == destinoId

        if (yaArchivado && !mismaFirma) {
            throw IllegalStateException(
                "Este proveedor ya fue archivado. Si tu decisión sobre los productos es la misma, no hay " +
                    "nada que hacer: el resultado ya quedó guardado. Si querías moverlos a otro destino o " +
                    "desvincularlos, reactiva el proveedor y repite la baja."
            )
        }

        val esContinuacion = yaArchivado && productosUpdates.isNotEmpty()
        val yaEstabaCompleto = yaArchivado && productosUpdates.isEmpty()
        val operacionIdEfectivo = if (yaArchivado) snap.getString("bajaOperacionId").orEmpty() else operacionIdBaja
        val totalProductosEfectivo = if (yaArchivado) {
            (snap.get("bajaTotalProductos") as? Number)?.toInt() ?: 0
        } else {
            totalProductosBaja
        }

        if (esContinuacion && operacionIdEfectivo.isBlank()) {
            throw IllegalStateException(
                "Este proveedor ya fue archivado, pero no quedó registrada la operación de productos de esta baja. " +
                    "Reactívalo y repite la baja para mover los productos que faltan."
            )
        }

        // Lectura previa del carrito por nombre
        val carritoPorNombreRef = if (provNombre.isNotBlank()) {
            carritoCol.document(claveCarritoDe(provNombre))
        } else null
        val snapCarroNombre = carritoPorNombreRef?.let { tx.get(it) }

        // Lectura previa del carrito por ID con su clave canónica (`prov_<id>`): la misma que
        // escribe el carrito y que ya comprueba el preflight. El ID crudo no coincidía en
        // fichas legadas (por ejemplo "prov-1") y dejaba vivo un borrador que nadie ve.
        val carritoPorIdRef = carritoCol.document(claveCarritoPorId(docRef.id))
        val snapCarroId = if (carritoPorIdRef.path != carritoPorNombreRef?.path) {
            tx.get(carritoPorIdRef)
        } else null

        // El destino solo se lee y revalida cuando hay productos que mover de verdad.
        val snapDestino = if (destinoRef != null && productosUpdates.isNotEmpty()) tx.get(destinoRef) else null

        // 1.b Comprobaciones del servidor antes de escribir una sola letra
        if (carritoTieneItems(snapCarroNombre) || carritoTieneItems(snapCarroId)) {
            throw IllegalStateException("Tiene borrador de reposición con productos pendientes, no se puede archivar.")
        }
        if (destinoRef != null && productosUpdates.isNotEmpty()) {
            if (destinoRef.id == docRef.id) {
                throw IllegalStateException("No puedes transferir los productos al mismo proveedor que se archiva.")
            }
            val destinoActivo = snapDestino?.getBoolean("activo") ?: false
            val destinoNombre = (snapDestino?.getString("nombre") ?: "").trim()
            if (!destinoActivo) {
                throw IllegalStateException(
                    "El proveedor destino '${destinoNombre.ifBlank { destinoRef.id }}' ya no está activo (alguien lo archivó en otra terminal). Elige otro destino."
                )
            }
        }

        // El resultado ya está alcanzado: no se escribe nada ni se toca la firma original.
        if (yaEstabaCompleto) {
            return ResultadoTransaccionBaja(
                yaEstabaCompleto = true,
                operacionId = operacionIdEfectivo,
                totalProductos = totalProductosEfectivo,
                esContinuacion = false
            )
        }

        // 2. TODAS LAS ESCRITURAS DESPUÉS
        // Solo una baja nueva firma la ficha. La continuación conserva quién archivó primero.
        if (!yaArchivado) {
            tx.update(
                docRef,
                ProveedorContrato.fichaBaja(
                    modo = modoBaja,
                    destinoId = destinoId,
                    operacionId = operacionIdEfectivo,
                    totalProductos = totalProductosEfectivo,
                    ahoraMs = ahoraMs,
                    usuarioEmail = usuarioEmail
                )
            )
        }

        if (snapCarroNombre != null && snapCarroNombre.exists()) {
            tx.delete(carritoPorNombreRef)
        }
        if (snapCarroId != null && snapCarroId.exists()) {
            tx.delete(carritoPorIdRef)
        }

        for ((prodRef, updates) in productosUpdates) {
            tx.update(prodRef, updates)
        }

        if (productosUpdates.isNotEmpty()) {
            construirAuditoria?.invoke(operacionIdEfectivo, totalProductosEfectivo, esContinuacion)
                ?.let { (auditoriaDocRef, auditoriaData) -> tx.set(auditoriaDocRef, auditoriaData) }
        }

        return ResultadoTransaccionBaja(
            yaEstabaCompleto = false,
            operacionId = operacionIdEfectivo,
            totalProductos = totalProductosEfectivo,
            esContinuacion = esContinuacion
        )
    }

    /**
     * ¿Este carrito guardado tiene productos pendientes? UNA sola regla (R25) con dos lecturas:
     * la del preflight y la de la transacción, para que nunca digan cosas distintas.
     *
     * @param snap Documento del carrito (null cuando no había carrito que leer).
     * @return true si hay al menos una cantidad mayor que cero.
     */
    internal fun carritoTieneItems(
        snap: com.google.firebase.firestore.DocumentSnapshot?
    ): Boolean {
        if (snap?.exists() != true) return false
        val itemsRaw = snap.get("items") as? Map<*, *> ?: return false
        return itemsRaw.any { (_, valor) ->
            val detalle = valor as? Map<*, *>
            val cantidad = (detalle?.get("cantidad") as? Number)?.toInt() ?: (valor as? Number)?.toInt() ?: 0
            cantidad > 0
        }
    }

    /**
     * 1.3 Ejecución por lotes: chunked 450 + conteo honesto + mensaje veraz.
     * El trabajo real de cada lote se inyecta (testeable sin Firestore).
     */
    internal suspend fun ejecutarPorLotes(
        idsLimpios: List<String>,
        ejecutarLote: suspend (chunk: List<String>, indice: Int, totalLotes: Int) -> Unit
    ): Result<Int> {
        val chunks = idsLimpios.chunked(450)
        var totalExitosos = 0
        for ((indice, chunk) in chunks.withIndex()) {
            try {
                ejecutarLote(chunk, indice, chunks.size)
                totalExitosos += chunk.size
            } catch (e: Exception) {
                val mensajeDetallado = mensajeFalloDeLote(
                    indice, chunks.size, totalExitosos, idsLimpios.size, e.message
                )
                Log.e(TAG, mensajeDetallado, e)
                return Result.failure(
                    FalloLoteParcialException(
                        procesados = totalExitosos,
                        total = idsLimpios.size,
                        causaOriginal = e,
                        mensaje = mensajeDetallado
                    )
                )
            }
        }
        return Result.success(totalExitosos)
    }

    /**
     * 4.2 Huella estable de la operación: mismo contenido → mismo operacionId.
     * El reintento guiado no genera auditorías duplicadas lógicas.
     */
    internal fun huellaOperacion(
        idsLimpios: List<String>,
        destinoId: String,
        destinoNombre: String,
        motivo: String,
        esDesvincular: Boolean
    ): String {
        val base = idsLimpios.sorted().joinToString(",") +
            "|" + destinoId.trim() + "|" + destinoNombre.trim() +
            "|" + motivo.trim() + "|" + esDesvincular
        return UUID.nameUUIDFromBytes(base.toByteArray(Charsets.UTF_8)).toString()
    }

    /**
     * Identificador estable del registro de auditoría de un bloque.
     *
     * El reintento del mismo intento escribe sobre el mismo documento en vez
     * de crear copias: mismo intento y mismo bloque, mismo identificador.
     *
     * @param operacionId Huella estable del intento completo.
     * @param indiceBloque Posición del bloque dentro del intento (empieza en 0).
     * @return Identificador único y repetible del documento de auditoría.
     */
    internal fun idAuditoriaBloque(operacionId: String, indiceBloque: Int): String =
        "${operacionId.trim()}-bloque-$indiceBloque"

    /**
     * Marca de tiempo del historial con el reloj del servidor (F2).
     *
     * El historial vive dentro de un arreglo y ahí el centinela del servidor
     * está prohibido: la marca es una fecha real con la hora corregida por el
     * servidor (HoraServidor, dueña única), igual que la auto-vinculación al
     * recibir. Nunca el reloj crudo de la tablet.
     *
     * @return Fecha lista para el campo hastaEl del historial.
     */
    internal fun marcaHistorialServidor(): com.google.firebase.Timestamp =
        com.google.firebase.Timestamp(Date(HoraServidor.ahoraMs()))

    /**
     * Estado vivo de los proveedores para la pantalla.
     *
     * Primero la caché local y después el servidor; si la red falla,
     * [ObservadorCatalogoFirestore] se reconecta solo, sin botón "Reintentar".
     *
     * @return Flujo de estados (Cargando / Disponible / SinAcceso).
     */
    fun observarProveedoresEstado(): Flow<EstadoCatalogo<Proveedor>> {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) {
            return flowOf(
                EstadoCatalogo.SinAcceso("No hay una farmacia activa para cargar los proveedores.")
            )
        }
        return ObservadorCatalogoFirestore.observar(
            consulta = FarmadonPaths.proveedores(db, clienteId, SessionManager.sucursalIdEfectiva)
                .orderBy("nombre", Query.Direction.ASCENDING),
            nombreCatalogo = "los proveedores",
            mapear = ::mapearProveedor
        )
    }

    /**
     * Compatibilidad para las pantallas que ya consumen una lista plana.
     *
     * Emite la lista en cada lectura (incluida la de caché) y, ante un error
     * definitivo, avisa por [onErrorEscucha] y termina con la causa. Las
     * pantallas nuevas deben usar [observarProveedoresEstado].
     *
     * @param onErrorEscucha Aviso opcional con el mensaje humano del error.
     * @return Flujo de listas de proveedores.
     */
    fun observarProveedores(onErrorEscucha: ((String) -> Unit)? = null): Flow<List<Proveedor>> =
        observarProveedoresEstado().transform { estado ->
            when (estado) {
                is EstadoCatalogo.Disponible -> emit(estado.items)
                is EstadoCatalogo.SinAcceso -> {
                    onErrorEscucha?.invoke(estado.mensaje)
                    throw IllegalStateException(estado.mensaje)
                }

                EstadoCatalogo.Cargando -> Unit
            }
        }

    /**
     * Traduce un documento de proveedor a su modelo, sin inventar datos.
     *
     * @param doc Documento de Firestore.
     * @return Proveedor o null si no tiene nombre (no se muestra una fila vacía).
     */
    private fun mapearProveedor(doc: DocumentSnapshot): Proveedor? {
        val id = doc.id
        val nombre = doc.getString("nombre") ?: ""
        val idFiscal = doc.getString("idFiscal") ?: ""
        val contacto = doc.getString("contacto") ?: ""
        val telefono = doc.getString("telefono") ?: ""
        val email = doc.getString("email") ?: ""
        val direccion = doc.getString("direccion") ?: ""
        val montoMinimoPedido = doc.getDouble("montoMinimoPedido")
            ?: (doc.get("montoMinimoPedido") as? Number)?.toDouble()
            ?: 0.0
        val saldoAFavor = doc.getDouble("saldoAFavor") ?: 0.0
        val historialRaw = doc.get("historialSaldoAFavor") as? List<*>
        val historialSaldo = historialRaw?.mapNotNull { m ->
            (m as? Map<*, *>)?.let { mapearMovimientoHistorial(it) }
        } ?: emptyList()
        val historialEstadoRaw = doc.get(ProveedorContrato.CAMPO_HISTORIAL_ESTADO) as? List<*>
        val historialEstado = historialEstadoRaw?.mapNotNull { e ->
            (e as? Map<*, *>)?.let { mapearEntradaHistorialEstado(it) }
        } ?: emptyList()
        if (nombre.isBlank()) return null
        return Proveedor(
            id = id,
            nombre = nombre,
            idFiscal = idFiscal,
            contacto = contacto,
            telefono = telefono,
            email = email,
            direccion = direccion,
            montoMinimoPedido = montoMinimoPedido,
            saldoAFavor = saldoAFavor,
            historialSaldoAFavor = historialSaldo,
            activo = doc.getBoolean("activo") ?: true,
            desactivadoElMs = (doc.get("desactivadoElMs") as? Number)?.toLong() ?: 0L,
            desactivadoPorEmail = doc.getString("desactivadoPorEmail") ?: "",
            historialEstado = historialEstado
        )
    }

    suspend fun registrarOActualizarProveedor(
        proveedor: Proveedor,
        fichaOriginal: Map<String, Any?>? = null
    ): Result<String> {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) return Result.failure(Exception("No se encontró sesión activa de farmacia."))
        val nomLimpio = proveedor.nombre.trim()
        val rucLimpio = proveedor.idFiscal.trim()
        if (nomLimpio.isBlank()) return Result.failure(Exception("El nombre del proveedor es obligatorio."))
        if (com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(nomLimpio)) {
            return Result.failure(Exception("Ingresa el nombre comercial o razón social real del proveedor."))
        }
        if (rucLimpio.isBlank()) {
            return Result.failure(Exception("El RUC o DNI del proveedor es obligatorio."))
        }
        val paisProv = try {
            com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso
        } catch (e: Exception) {
            Log.e(TAG, "Error leyendo país de sesión al validar proveedor: ${e.message}", e)
            return Result.failure(Exception("No se pudo leer el país; revisa el formato del documento a mano."))
        }
        if (!com.app.administradorfarmadon.compartido.logica.ConfigNacional.longitudDocumentoValida(rucLimpio, paisProv)) {
            return Result.failure(Exception("El documento fiscal del proveedor no cumple el formato de tu país (${com.app.administradorfarmadon.compartido.logica.ConfigNacional.descripcionDocs(paisProv)})."))
        }

        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva
            val colRef = FarmadonPaths.proveedores(db, clienteId, sucursalId)
            val nombresCol = FarmadonPaths.proveedoresNombres(db, clienteId, sucursalId)
            val rucCol = FarmadonPaths.proveedoresRuc(db, clienteId, sucursalId)

            val nomKey = llaveNombre(nomLimpio)
            // El id es determinista (nace del documento fiscal y, si faltara, del nombre).
            // Sirve para distinguir el REINTENTO de este mismo intento —cuando el internet
            // cortó la respuesta pero el proveedor sí quedó guardado— de un proveedor
            // realmente distinto, y no responder un "ya existe" falso (R9, F10).
            val provId = proveedor.id.ifBlank {
                if (rucLimpio.isNotBlank()) "prov_$rucLimpio"
                else if (nomKey.isNotBlank()) "prov_$nomKey"
                else UUID.randomUUID().toString()
            }

            // 1) Query directa por idFiscal/RUC (D4: 0 lecturas de toda la colección)
            if (rucLimpio.isNotBlank()) {
                val qRuc = colRef.whereEqualTo("idFiscal", rucLimpio).limit(2).get().await()
                val dupDocRuc = qRuc.documents.firstOrNull { it.id != provId }
                if (dupDocRuc != null) {
                    val dupNombre = dupDocRuc.getString("nombre") ?: "registrado"
                    return Result.failure(
                        Exception("Ya existe el proveedor '$dupNombre' con el documento fiscal $rucLimpio. No se puede duplicar.")
                    )
                }
            }

            // 2) Query directa por nombreKey (D4: 0 lecturas de toda la colección)
            val qNombre = colRef.whereEqualTo("nombreKey", nomKey).limit(2).get().await()
            val dupDocNombre = qNombre.documents.firstOrNull { it.id != provId }
            if (dupDocNombre != null) {
                val existente = dupDocNombre.getString("nombre") ?: nomLimpio
                return Result.failure(
                    Exception("Ya existe el proveedor '$existente'. Usa otro nombre o edita la ficha.")
                )
            }

            val docRef = colRef.document(provId)
            val nombreDocRef = nombresCol.document(nomKey)
            val rucDocRef = rucCol.document(rucLimpio)

            val data: Map<String, Any> = if (proveedor.id.isBlank()) {
                ProveedorContrato.fichaCreacion(
                    provId, nomLimpio, nomKey, rucLimpio,
                    proveedor.contacto.trim(), proveedor.telefono.trim(),
                    proveedor.email.trim(), proveedor.direccion.trim(),
                    proveedor.montoMinimoPedido
                )
            } else {
                // Edición parcial (R26): solo viajan los campos que la persona realmente
                // cambió respecto a la foto con la que abrió el formulario. Con merge, los
                // campos intactos conservan el valor vigente que un compañero haya guardado
                // mientras esta ficha estaba abierta (cero aplastamientos entre terminales).
                ProveedorContrato.fichaEdicionParcial(
                    provId, nomLimpio, nomKey, rucLimpio,
                    proveedor.contacto.trim(), proveedor.telefono.trim(),
                    proveedor.email.trim(), proveedor.direccion.trim(),
                    proveedor.montoMinimoPedido,
                    fichaOriginal
                )
            }

            if (proveedor.id.isBlank()) {
                // Creación con transacción: reserva atómica de nombre Y de documento fiscal (D4/G3)
                // Dos creaciones simultáneas con mismo RUC o nombre: 1 gana, la otra rebota con la verdad.
                db.runTransaction { tx ->
                    aplicarCreacionProveedorEnTx(tx, docRef, nombreDocRef, rucDocRef, provId, nomLimpio, data)
                }.await()
            } else {
                // Edición con transacción: nombre y documento se liberan/reservan en la MISMA tx (D4/G3)
                db.runTransaction { tx ->
                    aplicarEdicionProveedorEnTx(tx, docRef, nombresCol, nombreDocRef, rucCol, rucDocRef, provId, nomLimpio, nomKey, data)
                }.await()
            }
            Result.success(provId)
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando proveedor en Firestore: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * PUERTA ÚNICA DE ESCRITURA DEL VÍNCULO (PIEZA 2).
     * Toda vinculación, desvinculación o reasignación masiva pasa exclusivamente
     * por esta función. La auto-vinculación al recibir vive dentro de la
     * transacción de ingreso (misma atomicidad que el stock) pero escribe con
     * estos mismos constructores: misma forma, mismo historial (R25).
     * Escribe proveedorId + espejo proveedorNombre y proveedor, limpia campos legados
     * (proveedorBaseNombre, distribuidor), agrega historialProveedores (F2: hora del servidor)
     * y genera la auditoría correspondiente con identificador estable por bloque:
     * reintentar el mismo intento no crea registros duplicados.
     */
    suspend fun asignarProveedorAProductos(
        clienteId: String,
        sucursalId: String,
        productosIds: List<String>,
        destino: Proveedor?,
        motivo: String = "",
        usuarioEmail: String = "",
        usuarioNombre: String = "Administración"
    ): Result<Int> {
        val idsLimpios = productosIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (idsLimpios.isEmpty()) return Result.success(0)
        val f = clienteId.trim()
        val s = sucursalId.trim()
        if (f.isBlank() || s.isBlank()) return Result.failure(IllegalStateException("Identificadores de farmacia o sucursal vacíos."))

        return try {
            val colInventario = FarmadonPaths.inventario(db, f, s)
            val colAuditorias = FarmadonPaths.auditoria(db, f, s)
            val esDesvincular = destino == null

            val nuevoProvId = destino?.id?.trim().orEmpty()
            val nuevoProvNombre = destino?.nombre?.trim().orEmpty()
            // 4.2 operacionId por huella: dos intentos con el mismo contenido comparten id,
            // el reintento no genera auditorías duplicadas lógicas. El vínculo es idempotente.
            val operacionId = huellaOperacion(idsLimpios, nuevoProvId, nuevoProvNombre, motivo, esDesvincular)
            // Un solo reloj (F2): fecha real con hora del servidor (ver marcaHistorialServidor).
            val ahoraTimestamp = marcaHistorialServidor()

            // Formato de historial retrocompatible y consistente con el contrato histórico (C.8):
            // proveedorId, proveedorNombre, hastaEl, cambiadoPorEmail, mas accion y operacionId
            val accionHistorial = motivo.ifBlank { if (!esDesvincular) "ASIGNACION_PROVEEDOR" else "DESVINCULACION_PROVEEDOR" }
            val entradaHistorial = entradaHistorialVinculo(
                proveedorId = nuevoProvId,
                proveedorNombre = nuevoProvNombre,
                hastaEl = ahoraTimestamp,
                cambiadoPorEmail = usuarioEmail,
                accion = accionHistorial,
                operacionId = operacionId
            )

            // Eliminación atómica real con FieldValue.delete() (B.1)
            val updates: Map<String, Any> = if (!esDesvincular) {
                camposVinculo(nuevoProvId, nuevoProvNombre, entradaHistorial) +
                    ("actualizadoEl" to FieldValue.serverTimestamp())
            } else {
                mapOf(
                    "proveedorId" to FieldValue.delete(),
                    "proveedorNombre" to FieldValue.delete(),
                    "proveedor" to FieldValue.delete(),
                    "proveedorBaseNombre" to FieldValue.delete(),
                    "distribuidor" to FieldValue.delete(),
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "historialProveedores" to FieldValue.arrayUnion(entradaHistorial)
                )
            }

            // Procesamiento en lotes de hasta 450 productos por lote atómico (B.2 y B.3)
            // Cada WriteBatch incluye las mutaciones de productos Y su documento de auditoría
            // en el mismo acto transaccional atómico (R13 / R9).
            // 1.3 Ejecución delegada a función testeable (mismo conteo, mismo mensaje).
            return ejecutarPorLotes(idsLimpios) { chunk, indice, totalLotes ->
                val batch = db.batch()
                for (id in chunk) {
                    val docRef = colInventario.document(id)
                    batch.update(docRef, updates)
                }

                val claveBloque = idAuditoriaBloque(operacionId, indice)
                val auditDoc = colAuditorias.document(claveBloque)
                val auditData = mapOf(
                    "id" to auditDoc.id,
                    "operacionId" to operacionId,
                    "claveBloque" to claveBloque,
                    "loteIndice" to indice,
                    "totalLotes" to totalLotes,
                    "tipo" to if (!esDesvincular) "ASIGNACION_PROVEEDOR_MASIVA" else "DESVINCULACION_PROVEEDOR_MASIVA",
                    "motivo" to motivo,
                    "proveedorDestinoId" to nuevoProvId,
                    "proveedorDestinoNombre" to nuevoProvNombre,
                    "productosAfectadosIds" to chunk,
                    "cantidadProductosLote" to chunk.size,
                    "cantidadTotalSolicitada" to idsLimpios.size,
                    "usuarioEmail" to usuarioEmail,
                    "usuarioNombre" to usuarioNombre,
                    "fecha" to FieldValue.serverTimestamp()
                )
                batch.set(auditDoc, auditData)

                // El batch comitea productos Y auditoría juntos. Si falla, ninguno se escribe en este lote.
                batch.commit().await()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error en asignarProveedorAProductos: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun tieneBorradorConItems(
        clienteId: String,
        sucursalId: String,
        proveedorId: String,
        proveedorNombre: String
    ): Boolean {
        return try {
            val carritoCol = FarmadonPaths.carritoReposicion(db, clienteId, sucursalId)
            val repoPedidos = com.app.administradorfarmadon.compras.datos.PedidoCompraRepository()
            val claveDocNombre = if (proveedorNombre.isNotBlank()) repoPedidos.claveCarritoDoc(proveedorNombre) else null
            val claveDocId = if (proveedorId.isNotBlank()) repoPedidos.claveCarritoDocPorId(proveedorId) else null
            val docsToCheck = listOfNotNull(claveDocId, claveDocNombre, proveedorId.takeIf { it.isNotBlank() }).distinct()
            for (docKey in docsToCheck) {
                val snap = carritoCol.document(docKey).get().await()
                if (carritoTieneItems(snap)) return true
            }
            false
        } catch (_: Exception) {
            // Fail-closed (C2): ante cualquier falla de red/servidor no arriesga archivar con items pendientes
            true
        }
    }

    /**
     * C2: Preflight para verificar si un proveedor puede darse de baja / archivarse.
     *
     * Retorna éxito si no tiene pedidos en curso ni borrador de reposición con
     * productos. La deuda y las facturas pendientes NO bloquean el archivado:
     * siguen vivas y cobrables en "Cuentas por pagar".
     *
     * Si no puede, retorna failure con la razón exacta del servidor.
     */
    suspend fun validarPuedeDarDeBaja(
        clienteId: String,
        sucursalId: String,
        proveedorId: String
    ): Result<Unit> {
        if (clienteId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalStateException("No hay sesión activa de farmacia."))
        }
        val provId = proveedorId.trim()
        if (provId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identificador de proveedor inválido."))
        }
        return try {
            val docRef = FarmadonPaths.proveedores(db, clienteId, sucursalId).document(provId)
            val provSnap = docRef.get().await()
            if (!provSnap.exists()) return Result.failure(IllegalStateException("El proveedor no existe."))
            val provNombre = (provSnap.getString("nombre") ?: "").trim()

            // 1. Pedidos en curso (estado in listOf("BORRADOR", "ENVIADO", "ENTREGA_PARCIAL")).
            // Solo existen en abiertos: el historial no se consulta.
            val estadosEnCurso = listOf("BORRADOR", "ENVIADO", "ENTREGA_PARCIAL")
            val pedidosSnap = FarmadonPaths.pedidosAbiertos(db, clienteId, sucursalId)
                .whereEqualTo("proveedorId", provId).limit(51).get().await()
            val pedidosEnCursoId = pedidosSnap.documents.filter { doc ->
                val st = doc.getString("estado") ?: ""
                st in estadosEnCurso
            }
            val pedidosEnCursoNombre = if (provNombre.isNotBlank()) {
                FarmadonPaths.pedidosAbiertos(db, clienteId, sucursalId)
                    .whereEqualTo("proveedorNombre", provNombre).limit(51).get().await()
                    .documents.filter { doc ->
                        val st = doc.getString("estado") ?: ""
                        st in estadosEnCurso
                    }
            } else emptyList()
            val pedidosEnCurso = (pedidosEnCursoId + pedidosEnCursoNombre).distinctBy { it.id }
            val cantPedidos = pedidosEnCurso.size
            if (cantPedidos > 0) {
                val txt = formatearCantidadPedidosEnCamino(cantPedidos)
                return Result.failure(IllegalStateException("Tiene $txt pedidos en camino. Recíbelos, ciérralos o cancélalos antes de archivar."))
            }

            // 3. Borrador de reposición con items (fail-closed)
            if (tieneBorradorConItems(clienteId, sucursalId, provId, provNombre)) {
                return Result.failure(IllegalStateException("Tiene borrador de reposición con productos pendientes, no se puede archivar."))
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error validando si proveedor $provId puede darse de baja: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * PIEZA 3: Dar de baja a un proveedor en un solo acto atómico Todo-o-Nada (R9, R25).
     *
     * Oculta el proveedor de pedidos y listas activas sin destruir información contable,
     * compras, facturas, pedidos en tránsito ni saldos a favor.
     *
     * Si se proporcionan productos para reasignar o desvincular, se ejecutan junto con la baja de
     * la ficha y la limpieza de carritos: con 450 productos o menos todo viaja en una sola
     * transacción y, si algo falla, no se escribe nada (Cero Huérfanos). Por encima de ese tope el
     * primer bloque viaja en la transacción y el resto por lotes; si un lote cae, el resultado
     * dice exactamente cuántos productos quedaron movidos (F6: nunca un error que esconde un
     * avance parcial).
     *
     * Las decisiones se toman en el servidor, no en la pantalla (F2, R26): el proveedor destino,
     * el borrador de reposición y el estado real de la ficha se leen dentro de la transacción,
     * para que lo que haga otra terminal no se pierda en silencio. Si alguien ya archivó al
     * proveedor con la MISMA firma, el resultado se reconoce como alcanzado y no se reescribe
     * nada; si quedan productos, el reintento continúa la misma operación conservando la firma
     * original. Una firma distinta se rechaza con las dos salidas reales en el mensaje. Los
     * pedidos en camino se comprueban en el preflight inmediato previo, porque Firestore no
     * deja leer una búsqueda dentro de una transacción: ahí sí queda un hueco de milisegundos,
     * y está dicho en vez de fingirse imposible.
     *
     * @param clienteId Identificador de la farmacia.
     * @param sucursalId Identificador de la sucursal.
     * @param proveedorId Identificador del proveedor a archivar.
     * @param productosIds Lista de identificadores de productos a transferir o desvincular.
     * @param destino Proveedor activo receptor en caso de reasignación (null si se desvincula o conserva).
     * @param desvincularProductos true si se debe retirar el proveedor sin asignar uno nuevo.
     * @param usuarioEmail Correo de quien archiva.
     * @param usuarioNombre Nombre de quien archiva para la auditoría.
     * @return Result con el conteo real y si el resultado ya estaba completo.
     */
    suspend fun darDeBajaProveedor(
        clienteId: String,
        sucursalId: String,
        proveedorId: String,
        productosIds: List<String> = emptyList(),
        destino: Proveedor? = null,
        desvincularProductos: Boolean = false,
        usuarioEmail: String = "",
        usuarioNombre: String = "Administración"
    ): Result<ResultadoBajaProveedor> {
        val provId = proveedorId.trim()
        if (provId.isBlank()) return Result.failure(IllegalArgumentException("Identificador de proveedor inválido."))
        return try {
            // Re-validación rápida antes de baja
            val pre = validarPuedeDarDeBaja(clienteId, sucursalId, provId)
            if (pre.isFailure) return Result.failure(pre.exceptionOrNull() ?: IllegalStateException("No puede darse de baja."))

            val idsLimpios = productosIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val esDesvincular = desvincularProductos && destino == null
            val esReasignar = destino != null
            val debeModificarProductos = idsLimpios.isNotEmpty() && (esDesvincular || esReasignar)
            // La firma nace de la DECISIÓN, no de si en este instante quedan productos: tras un
            // primer intento exitoso el catálogo puede venir vacío y la decisión sigue siendo la
            // misma. Así el reintento se reconoce en vez de acusar una terminal imaginaria.
            val modoBaja = when {
                esReasignar -> ProveedorContrato.ModoBaja.TRANSFERIR
                esDesvincular -> ProveedorContrato.ModoBaja.DESVINCULAR
                else -> ProveedorContrato.ModoBaja.CONSERVAR
            }

            val docRef = FarmadonPaths.proveedores(db, clienteId, sucursalId).document(provId)
            val ahoraMs = HoraServidor.ahoraMs() // C.7: Hora de servidor oficial
            val carritoCol = FarmadonPaths.carritoReposicion(db, clienteId, sucursalId)
            val colInventario = FarmadonPaths.inventario(db, clienteId, sucursalId)
            val colAuditorias = FarmadonPaths.auditoria(db, clienteId, sucursalId)
            val repoPedidos = com.app.administradorfarmadon.compras.datos.PedidoCompraRepository()

            val nuevoProvId = destino?.id?.trim().orEmpty()
            val nuevoProvNombre = destino?.nombre?.trim().orEmpty()
            val motivo = if (esReasignar) "REASIGNACION_POR_BAJA" else "DESVINCULACION_POR_BAJA"
            val operacionId = if (debeModificarProductos) {
                huellaOperacion(idsLimpios, nuevoProvId, nuevoProvNombre, motivo, esDesvincular)
            } else ""
            val totalProductosBaja = if (debeModificarProductos) idsLimpios.size else 0
            val ahoraTimestamp = marcaHistorialServidor()

            val updatesProductos: Map<String, Any> = if (esReasignar) {
                val entradaHistorial = entradaHistorialVinculo(
                    proveedorId = nuevoProvId,
                    proveedorNombre = nuevoProvNombre,
                    hastaEl = ahoraTimestamp,
                    cambiadoPorEmail = usuarioEmail,
                    accion = motivo,
                    operacionId = operacionId
                )
                camposVinculo(nuevoProvId, nuevoProvNombre, entradaHistorial) + ("actualizadoEl" to FieldValue.serverTimestamp())
            } else if (esDesvincular) {
                val entradaHistorial = entradaHistorialVinculo(
                    proveedorId = "",
                    proveedorNombre = "",
                    hastaEl = ahoraTimestamp,
                    cambiadoPorEmail = usuarioEmail,
                    accion = motivo,
                    operacionId = operacionId
                )
                mapOf(
                    "proveedorId" to FieldValue.delete(),
                    "proveedorNombre" to FieldValue.delete(),
                    "proveedor" to FieldValue.delete(),
                    "proveedorBaseNombre" to FieldValue.delete(),
                    "distribuidor" to FieldValue.delete(),
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "historialProveedores" to FieldValue.arrayUnion(entradaHistorial)
                )
            } else emptyMap()

            // Un solo dueño del asiento de auditoría (R25). La huella de la cadena es la de la
            // operación ORIGINAL; el documento se identifica por el intento actual para no
            // pisar bloques anteriores. Así tres reintentos siguen siendo una sola migración.
            fun auditoriaLote(
                indice: Int,
                totalLotes: Int,
                chunk: List<String>,
                operacionIdOriginal: String,
                totalProductosOriginal: Int,
                esContinuacion: Boolean
            ): Pair<DocumentReference, Map<String, Any>> {
                val claveBloque = idAuditoriaBloque(operacionId, indice)
                val auditDoc = colAuditorias.document(claveBloque)
                val data = mapOf(
                    "id" to auditDoc.id,
                    "operacionId" to operacionIdOriginal,
                    "intentoId" to operacionId,
                    "esContinuacion" to esContinuacion,
                    "claveBloque" to claveBloque,
                    "loteIndice" to indice,
                    "totalLotes" to totalLotes,
                    "tipo" to if (esReasignar) "ASIGNACION_PROVEEDOR_MASIVA" else "DESVINCULACION_PROVEEDOR_MASIVA",
                    "motivo" to motivo,
                    "proveedorDestinoId" to nuevoProvId,
                    "proveedorDestinoNombre" to nuevoProvNombre,
                    "productosAfectadosIds" to chunk,
                    "cantidadProductosLote" to chunk.size,
                    "cantidadTotalSolicitada" to totalProductosOriginal,
                    "usuarioEmail" to usuarioEmail,
                    "usuarioNombre" to usuarioNombre,
                    "fecha" to FieldValue.serverTimestamp()
                )
                return auditDoc to data
            }

            val destinoRef = destino?.let {
                FarmadonPaths.proveedores(db, clienteId, sucursalId).document(it.id)
            }

            if (!debeModificarProductos || idsLimpios.size <= 450) {
                val listaUpdatesProds = if (debeModificarProductos) {
                    idsLimpios.map { colInventario.document(it) to updatesProductos }
                } else emptyList()

                val resultadoTx = db.runTransaction { tx ->
                    aplicarBajaEnTransaccion(
                        tx = tx,
                        docRef = docRef,
                        carritoCol = carritoCol,
                        ahoraMs = ahoraMs,
                        usuarioEmail = usuarioEmail,
                        modoBaja = modoBaja,
                        operacionIdBaja = operacionId,
                        totalProductosBaja = totalProductosBaja,
                        productosUpdates = listaUpdatesProds,
                        construirAuditoria = if (debeModificarProductos) {
                            { idOriginal: String, totalOriginal: Int, esContinuacion: Boolean ->
                                auditoriaLote(0, 1, idsLimpios, idOriginal, totalOriginal, esContinuacion)
                            }
                        } else null,
                        destinoRef = destinoRef,
                        claveCarritoDe = { nombre -> repoPedidos.claveCarritoDoc(nombre) },
                        claveCarritoPorId = { id -> repoPedidos.claveCarritoDocPorId(id) }
                    )
                }.await()

                Result.success(
                    ResultadoBajaProveedor(
                        productosMovidos = if (resultadoTx.yaEstabaCompleto) {
                            0
                        } else if (debeModificarProductos) {
                            idsLimpios.size
                        } else {
                            0
                        },
                        yaEstabaCompleto = resultadoTx.yaEstabaCompleto,
                        esContinuacion = resultadoTx.esContinuacion
                    )
                )
            } else {
                // Caso extraordinario (> 450 productos): el primer bloque viaja en la transacción
                // junto con la baja de la ficha; los lotes siguientes siguen por separado.
                val chunks = idsLimpios.chunked(450)
                val primerChunk = chunks[0]
                val listaUpdatesPrimerChunk = primerChunk.map { colInventario.document(it) to updatesProductos }

                val resultadoTx = db.runTransaction { tx ->
                    aplicarBajaEnTransaccion(
                        tx = tx,
                        docRef = docRef,
                        carritoCol = carritoCol,
                        ahoraMs = ahoraMs,
                        usuarioEmail = usuarioEmail,
                        modoBaja = modoBaja,
                        operacionIdBaja = operacionId,
                        totalProductosBaja = totalProductosBaja,
                        productosUpdates = listaUpdatesPrimerChunk,
                        construirAuditoria = { idOriginal: String, totalOriginal: Int, esContinuacion: Boolean ->
                            auditoriaLote(0, chunks.size, primerChunk, idOriginal, totalOriginal, esContinuacion)
                        },
                        destinoRef = destinoRef,
                        claveCarritoDe = { nombre -> repoPedidos.claveCarritoDoc(nombre) },
                        claveCarritoPorId = { id -> repoPedidos.claveCarritoDocPorId(id) }
                    )
                }.await()

                if (resultadoTx.yaEstabaCompleto) {
                    return Result.success(ResultadoBajaProveedor(0, true))
                }

                // Total real de la operación completa, no solo de lo que quedó en este intento.
                val totalOperacion = resultadoTx.totalProductos
                val movidosAntes = (totalOperacion - idsLimpios.size).coerceAtLeast(0)

                // Lotes restantes: si uno cae, el mensaje dice cuánto quedó guardado de verdad
                // en lugar de un "error" que esconde el avance parcial (F6, R3).
                val resLotes = ejecutarPorLotes(idsLimpios.drop(450)) { chunk, indice, _ ->
                    val indiceReal = indice + 1 // el bloque 0 ya viajó dentro de la transacción
                    val batch = db.batch()
                    for (id in chunk) {
                        batch.update(colInventario.document(id), updatesProductos)
                    }
                    val (auditDoc, auditData) = auditoriaLote(
                        indiceReal,
                        chunks.size,
                        chunk,
                        resultadoTx.operacionId,
                        totalOperacion,
                        resultadoTx.esContinuacion
                    )
                    batch.set(auditDoc, auditData)
                    batch.commit().await()
                }
                if (resLotes.isFailure) {
                    val causa = resLotes.exceptionOrNull()
                    val movidosDeLotes = (causa as? FalloLoteParcialException)?.procesados ?: 0
                    val movidosTotal = movidosAntes + primerChunk.size + movidosDeLotes
                    val causaInterna = (causa as? FalloLoteParcialException)?.causaOriginal ?: causa
                    return Result.failure(
                        FalloLoteParcialException(
                            procesados = movidosTotal,
                            total = totalOperacion,
                            causaOriginal = causaInterna,
                            mensaje = "El proveedor quedó archivado y $movidosTotal de $totalOperacion productos " +
                                "fueron movidos. Faltan ${totalOperacion - movidosTotal} por mover " +
                                "(${causaInterna?.message ?: "error de conexión"}). Reintenta con la misma " +
                                "opción de productos y el mismo destino: lo ya movido no se duplica."
                        )
                    )
                }

                Result.success(
                    ResultadoBajaProveedor(
                        productosMovidos = idsLimpios.size,
                        yaEstabaCompleto = false,
                        esContinuacion = resultadoTx.esContinuacion
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error dando de baja al proveedor $provId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Reactivar un proveedor previamente archivado.
     *
     * La reactivación y su entrada en el historial viajan en la misma transacción
     * (F4): quién la hizo y cuándo no se pierde, y la baja anterior tampoco. Si
     * otra terminal ya lo reactivó, el reintento no duplica la entrada ni pisa nada.
     *
     * @param usuarioEmail Correo de quien reactiva (queda en el historial).
     */
    suspend fun reactivarProveedor(
        clienteId: String,
        sucursalId: String,
        proveedorId: String,
        usuarioEmail: String = ""
    ): Result<Unit> {
        val provId = proveedorId.trim()
        if (provId.isBlank()) return Result.failure(IllegalArgumentException("Identificador de proveedor inválido."))
        return try {
            val docRef = FarmadonPaths.proveedores(db, clienteId, sucursalId).document(provId)
            val ahoraMs = HoraServidor.ahoraMs()
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("El proveedor no existe o ya fue retirado.")
                val activo = snap.getBoolean("activo") ?: false
                if (activo) return@runTransaction
                tx.update(docRef, ProveedorContrato.fichaReactivar(ahoraMs, usuarioEmail))
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error reactivando al proveedor $provId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Acción visible de ordenamiento (Decisión 3):
     * Vincula en lote aquellos productos que no tienen proveedorId pero cuyo texto
     * coincide con una droguería registrada y activa utilizando la verdad única (proveedorDeProducto).
     */
    suspend fun vincularProductosLegadosPorCoincidenciaExacta(
        clienteId: String,
        sucursalId: String,
        productos: List<PharmProduct>,
        proveedoresActivos: List<Proveedor>,
        usuarioEmail: String = "",
        usuarioNombre: String = "Administración"
    ): Result<Int> {
        return try {
            // 1.5 Una sola verdad para agrupar legados (testeable sin Firestore).
            val mapaPorProveedor: Map<Proveedor, List<String>> =
                agruparLegadosPorProveedor(
                    productos, proveedoresActivos
                )

            var totalMigrados = 0
            val fallos = mutableListOf<String>()
            var primeraCausa: Throwable? = null
            for ((prov, ids) in mapaPorProveedor) {
                val res = asignarProveedorAProductos(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    productosIds = ids,
                    destino = prov,
                    motivo = "MIGRACION_LEGADO_COINCIDENCIA_EXACTA",
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = usuarioNombre
                )
                if (res.isSuccess) {
                    totalMigrados += res.getOrNull() ?: 0
                } else {
                    // Falla visible con avance real (R3/F6): jamás éxito mudo
                    // cuando un proveedor quedó sin migrar.
                    val causa = res.exceptionOrNull()
                    if (primeraCausa == null) primeraCausa = causa
                    val detalle = if (causa is FalloLoteParcialException) {
                        "${prov.nombre} (${causa.procesados} de ${causa.total})"
                    } else {
                        prov.nombre
                    }
                    fallos += detalle
                    Log.e(TAG, "Migración legada falló para ${prov.nombre}: ${causa?.message}", causa)
                }
            }
            if (fallos.isNotEmpty()) {
                val totalPedidos = mapaPorProveedor.values.sumOf { it.size }
                return Result.failure(
                    FalloLoteParcialException(
                        procesados = totalMigrados,
                        total = totalPedidos,
                        causaOriginal = primeraCausa,
                        mensaje = "Se vincularon $totalMigrados de $totalPedidos productos; " +
                            "fallaron: ${fallos.joinToString()}. " +
                            "Reintenta: lo ya vinculado no se duplica."
                    )
                )
            }
            Result.success(totalMigrados)
        } catch (e: Exception) {
            Log.e(TAG, "Error vinculando productos legados: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Afiliación manual de un producto a un proveedor (desde Reposición → "Sin proveedor").
     * Pasa por la puerta única de escritura del vínculo (Pieza 2).
     */
    suspend fun vincularProducto(
        productoId: String,
        proveedorId: String,
        proveedorNombre: String
    ): Result<Unit> {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (productoId.isBlank()) return Result.failure(IllegalArgumentException("El producto es obligatorio."))
        if (proveedorId.isBlank()) return Result.failure(IllegalArgumentException("Selecciona un proveedor real."))

        val provDestino = Proveedor(id = proveedorId, nombre = proveedorNombre)
        val actorEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val actorNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }

        val res = asignarProveedorAProductos(
            clienteId = f,
            sucursalId = s,
            productosIds = listOf(productoId),
            destino = provDestino,
            motivo = "VINCULACION_MANUAL",
            usuarioEmail = actorEmail,
            usuarioNombre = actorNombre
        )
        return if (res.isSuccess) Result.success(Unit) else Result.failure(res.exceptionOrNull() ?: Exception("Error al vincular producto"))
    }

    /**
     * Desvinculación de un producto: limpia el proveedor asignado para que vuelva a "Sin proveedor".
     * Pasa por la puerta única de escritura del vínculo (Pieza 2).
     */
    suspend fun desvincularProducto(productoId: String): Result<Unit> {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (productoId.isBlank()) return Result.failure(IllegalArgumentException("El producto es obligatorio."))

        val actorEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val actorNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }

        val res = asignarProveedorAProductos(
            clienteId = f,
            sucursalId = s,
            productosIds = listOf(productoId),
            destino = null,
            motivo = "DESVINCULACION_MANUAL",
            usuarioEmail = actorEmail,
            usuarioNombre = actorNombre
        )
        return if (res.isSuccess) Result.success(Unit) else Result.failure(res.exceptionOrNull() ?: Exception("Error al desvincular producto"))
    }
}

/**
 * Resultado honesto de una baja de proveedor.
 *
 * @param productosMovidos Cuántos productos movió ESTE intento (0 si no había nada pendiente).
 * @param yaEstabaCompleto true cuando la ficha ya estaba archivada con la misma firma y no
 *   quedaba nada por mover: el resultado ya se alcanzó y no se escribió nada.
 * @param esContinuacion true cuando este intento terminó de mover lo que faltaba de una baja anterior.
 */
data class ResultadoBajaProveedor(
    val productosMovidos: Int,
    val yaEstabaCompleto: Boolean,
    val esContinuacion: Boolean = false
)

/**
 * Lo que la transacción de baja decidió y la firma efectiva que usó.
 *
 * @param yaEstabaCompleto true si no había nada que mover ni escribir.
 * @param operacionId Huella ORIGINAL de la operación (la del primer intento).
 * @param totalProductos Total real de productos de la operación original.
 * @param esContinuacion true si este intento retomó una baja ya firmada.
 */
internal data class ResultadoTransaccionBaja(
    val yaEstabaCompleto: Boolean,
    val operacionId: String,
    val totalProductos: Int,
    val esContinuacion: Boolean
)

/**
 * Excepción estructurada con avance real en fallos de lotes masivos (R3).
 */
class FalloLoteParcialException(
    val procesados: Int,
    val total: Int,
    val causaOriginal: Throwable?,
    mensaje: String
) : IllegalStateException(mensaje, causaOriginal)

/**
 * Mapeo canónico e íntegro de movimientos de saldo a favor desde Firestore (R1, R3, R14).
 * Incluye todos los campos de trazabilidad (creditoId, notaCreditoId, numeroDocumento, facturaOrigen, origenNota).
 */
internal fun mapearMovimientoHistorial(m: Map<*, *>): MovimientoSaldoProveedor? {
    return MovimientoSaldoProveedor(
        id = m["id"] as? String ?: "",
        tipo = m["tipo"] as? String ?: "",
        monto = (m["monto"] as? Number)?.toDouble() ?: 0.0,
        facturaId = m["facturaId"] as? String ?: "",
        facturaNumero = m["facturaNumero"] as? String ?: "",
        motivo = m["motivo"] as? String ?: "",
        documento = m["documento"] as? String ?: "",
        fechaLegible = m["fechaLegible"] as? String ?: "",
        fechaMs = (m["fechaMs"] as? Number)?.toLong() ?: 0L,
        usuarioNombre = m["usuarioNombre"] as? String ?: "",
        usuarioEmail = m["usuarioEmail"] as? String ?: "",
        creditoId = m["creditoId"] as? String ?: "",
        notaCreditoId = m["notaCreditoId"] as? String ?: "",
        numeroDocumento = m["numeroDocumento"] as? String ?: "",
        facturaOrigen = m["facturaOrigen"] as? String ?: "",
        origenNota = m["origenNota"] as? String ?: ""
    )
}

/**
 * Mapeo canónico de una entrada del historial de estados desde Firestore (F4, R3).
 *
 * La fecha vive como Timestamp del servidor dentro del arreglo (ahí el centinela
 * `FieldValue.serverTimestamp()` está prohibido) y se normaliza a milisegundos para
 * que el modelo puro no dependa de Firebase. Una entrada sin acción no dice nada
 * utilizable y se descarta; el resto de campos viajan con valor por defecto honesto.
 *
 * @param m Mapa crudo de la entrada.
 * @return Entrada del modelo, o null si la entrada no describe ninguna acción.
 */
internal fun mapearEntradaHistorialEstado(m: Map<*, *>): EntradaHistorialEstadoProveedor? {
    val accion = m["accion"] as? String ?: ""
    if (accion.isBlank()) return null
    val fechaMs = when (val fecha = m["fecha"]) {
        is com.google.firebase.Timestamp -> fecha.toDate().time
        is Number -> fecha.toLong()
        else -> 0L
    }
    return EntradaHistorialEstadoProveedor(
        accion = accion,
        usuarioEmail = m["usuarioEmail"] as? String ?: "",
        fechaMs = fechaMs,
        modo = m["modo"] as? String ?: "",
        destinoId = m["destinoId"] as? String ?: ""
    )
}

/**
 * Resuelve, dentro de una transacción, la ficha de un proveedor cuando el
 * llamador solo conoce su nombre (camino legado sin ID).
 *
 * La verdad del nombre vive en la reserva `proveedores_nombres` (llave
 * canónica única) y desde ahí se llega a la ficha real. Devuelve null cuando
 * el nombre no está reservado: no hay proveedor registrado con ese nombre.
 *
 * @param tx Transacción en curso (todas las lecturas antes de cualquier escritura).
 * @param nombresCol Reserva única de nombres de la sede.
 * @param proveedoresCol Fichas de proveedor de la sede.
 * @param nombre Nombre tal como lo escribió o guardó la pantalla.
 * @return Ficha del proveedor dueño del nombre, o null si no existe.
 */
internal fun resolverProveedorPorNombreEnTx(
    tx: Transaction,
    nombresCol: CollectionReference,
    proveedoresCol: CollectionReference,
    nombre: String
): DocumentSnapshot? {
    val clave = ProveedorContrato.llaveNombre(nombre)
    if (clave.isBlank()) return null
    val reserva = tx.get(nombresCol.document(clave))
    val provId = reserva.getString("proveedorId")?.trim().orEmpty()
    if (provId.isBlank()) return null
    return tx.get(proveedoresCol.document(provId))
}

