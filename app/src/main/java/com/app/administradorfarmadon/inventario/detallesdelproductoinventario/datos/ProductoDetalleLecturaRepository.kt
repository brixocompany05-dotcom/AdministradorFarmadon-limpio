package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Repositorio de Detalles de Producto en Cloud Firestore (Multi-Tenant).
 * Lee en tiempo real el producto, sus lotes activos y la bitácora de movimientos (Kardex),
 * todo aislado por sede: farmacias/{farmaciaId}/sucursales/{sucursalId}/...
 */

/**
 * Lecturas en tiempo real —” detalle, movimientos, reclamos, catálogo y códigos.
 * Extraído de ProductDetailFirestoreRepository (1.268 líneas) —” responsabilidad única.
 */
class ProductoDetalleLecturaRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "ProductoDetalleLecturaRepository"

        /**
         * Tope de seguridad de la ventana por fecha (Analítica y Mermas).
         *
         * No es un límite de negocio: es la red que evita que una bitácora
         * patológica congele la tablet. Con este tope entran ~160 ventas
         * diarias durante el mes completo, así que un producto estrella real
         * proyecta con sus 30 días y no con la última semana.
         */
        const val TOPE_VENTANA_MOVIMIENTOS: Long = 5_000
    }

    /**
     * Qué hacer cuando una escucha del Kardex falla (R28/F6).
     *
     * Una sola política para todas las escuchas del historial: internet se
     * espera, la falta de índice se resuelve con respaldo en memoria y
     * cualquier otra causa cierra con su error real (jamás una lista vacía
     * disfrazada de "no hubo movimientos").
     */
    private enum class DesenlaceErrorKardex {
        /** Red caída: Firestore reconecta solo, no se mata la escucha. */
        ESPERAR_RECONEXION,

        /** Falta índice compuesto: se reintenta sin orden y se ordena en memoria. */
        REINTENTAR_SIN_ORDEN,

        /** Cualquier otra causa: se propaga el error verdadero. */
        CERRAR
    }

    /**
     * Clasifica el error de una escucha del Kardex en una sola decisión (R28).
     *
     * @param flujo Nombre del flujo para el registro del programador.
     * @param error Error entregado por Firestore.
     * @return Qué debe hacer la escucha.
     */
    private fun desenlaceErrorKardex(
        flujo: String,
        error: FirebaseFirestoreException
    ): DesenlaceErrorKardex = when (error.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE -> {
            Log.w(TAG, "Conexión temporalmente no disponible en $flujo: ${error.message}")
            DesenlaceErrorKardex.ESPERAR_RECONEXION
        }
        FirebaseFirestoreException.Code.FAILED_PRECONDITION -> {
            Log.w(TAG, "Falta índice compuesto en $flujo, activando respaldo en memoria: ${error.message}")
            DesenlaceErrorKardex.REINTENTAR_SIN_ORDEN
        }
        else -> {
            Log.e(TAG, "Error escuchando $flujo: ${error.message}", error)
            DesenlaceErrorKardex.CERRAR
        }
    }

    fun observarDetalleProducto(clienteId: String, productId: String): Flow<MoldeProductos?> = callbackFlow {
        if (clienteId.isBlank() || productId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val docRef = FarmadonPaths.inventario(db, clienteId, SessionManager.sucursalIdEfectiva).document(productId)

        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                // Pérdida temporal de red o DNS (UNAVAILABLE): no matamos el listener;
                // Firestore reconecta automáticamente y entrega el snapshot cuando vuelve la red (F11/R10).
                if (error.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                    Log.w(TAG, "Conexión temporalmente no disponible escuchando detalle ($productId): ${error.message}")
                    return@addSnapshotListener
                }
                Log.e(TAG, "Error al escuchar detalle en Firestore: ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null && snapshot.exists()) {
                val productoMapeado = ProductoParser.parseToMolde(snapshot)
                if (productoMapeado != null) {
                    trySend(productoMapeado)
                } else {
                    // Ficha corrupta NO es ficha borrada: se reporta como error de
                    // lectura para que la pantalla avise y reintente (R3/F6).
                    Log.e(TAG, "Error mapeando detalle de producto: parser retornó null")
                    close(IllegalStateException("La ficha del producto llegó ilegible."))
                    return@addSnapshotListener
                }
            } else {
                trySend(null)
            }
        }

        awaitClose {
            listener.remove()
        }
    }

    /**
     * Escucha la última página del Kardex, de la más nueva hacia atrás.
     *
     * Es la lectura del historial para mirar y paginar, con su tope de filas.
     * Las pestañas que necesitan el mes completo (Analítica y Mermas) NO usan
     * esto: piden [observarMovimientosVentana] porque un tope de filas no es
     * un periodo de tiempo y un producto de alta rotación lo llena en días.
     *
     * @param clienteId Farmacia activa.
     * @param productId Producto del historial.
     * @param limit Filas por página.
     */
    fun observarMovimientosProducto(clienteId: String, productId: String, limit: Long = 200): Flow<List<MovimientoInventario>> = callbackFlow {
        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
        if (clienteId.isBlank() || productId.isBlank() || sucursalId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        var listener: ListenerRegistration? = null
        var fallbackListener: ListenerRegistration? = null

        val ref = FarmadonPaths.movimientos(db, clienteId, sucursalId)
            .whereEqualTo("productoId", productId)
            .orderBy("fechaMs", Query.Direction.DESCENDING)
            .limit(limit)

        listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                when (desenlaceErrorKardex("movimientos ($productId)", error)) {
                    // Red caída: Firestore reconecta solo, no se cierra la escucha (F11/R10).
                    DesenlaceErrorKardex.ESPERAR_RECONEXION -> return@addSnapshotListener

                    // Falta índice compuesto: se reintenta sin orderBy y se ordena en memoria.
                    DesenlaceErrorKardex.REINTENTAR_SIN_ORDEN -> {
                        listener?.remove()
                        val fallbackRef = FarmadonPaths.movimientos(db, clienteId, sucursalId)
                            .whereEqualTo("productoId", productId)
                            .limit(limit)
                        fallbackListener = fallbackRef.addSnapshotListener { fbSnapshot, fbError ->
                            if (fbError != null) {
                                when (desenlaceErrorKardex("respaldo de movimientos ($productId)", fbError)) {
                                    // El respaldo ya viene sin orden: solo la red merece espera.
                                    DesenlaceErrorKardex.ESPERAR_RECONEXION -> Unit
                                    else -> close(fbError)
                                }
                                return@addSnapshotListener
                            }
                            val lista = parsearDocumentosMovimientos(fbSnapshot?.documents, productId)
                            trySend(lista)
                        }
                        return@addSnapshotListener
                    }

                    // Cualquier otra causa: se propaga el error real (R28).
                    DesenlaceErrorKardex.CERRAR -> {
                        close(error)
                        return@addSnapshotListener
                    }
                }
            }

            val lista = parsearDocumentosMovimientos(snapshot?.documents, productId)
            trySend(lista)
        }

        awaitClose {
            listener.remove()
            fallbackListener?.remove()
        }
    }

    /**
     * Escucha el Kardex por VENTANA DE TIEMPO, no por tope de filas (R3).
     *
     * La usan la Analítica de demanda y el reporte de Mermas: un producto
     * estrella llena 200 filas en cinco días y las tres semanas anteriores
     * salían en cero porque nunca llegaban a pedirse. Aquí el corte es la
     * fecha ([desdeMs]), así que el mes se mira completo venda lo que venda.
     *
     * @param clienteId Farmacia activa.
     * @param productId Producto del historial.
     * @param desdeMs Inicio de la ventana (ver `RotacionStockHelper.inicioVentanaMs`).
     * @param tope Tope de seguridad de filas ([TOPE_VENTANA_MOVIMIENTOS]).
     */
    fun observarMovimientosVentana(
        clienteId: String,
        productId: String,
        desdeMs: Long,
        tope: Long = TOPE_VENTANA_MOVIMIENTOS
    ): Flow<List<MovimientoInventario>> = callbackFlow {
        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
        if (clienteId.isBlank() || productId.isBlank() || sucursalId.isBlank() || desdeMs <= 0L) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        var listener: ListenerRegistration? = null
        var fallbackListener: ListenerRegistration? = null

        val ventana = FarmadonPaths.movimientos(db, clienteId, sucursalId)
            .whereEqualTo("productoId", productId)
            .whereGreaterThanOrEqualTo("fechaMs", desdeMs)

        listener = ventana
            .orderBy("fechaMs", Query.Direction.DESCENDING)
            .limit(tope)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    when (desenlaceErrorKardex("ventana de movimientos ($productId)", error)) {
                        DesenlaceErrorKardex.ESPERAR_RECONEXION -> return@addSnapshotListener

                        DesenlaceErrorKardex.REINTENTAR_SIN_ORDEN -> {
                            listener?.remove()
                            val respaldo = FarmadonPaths.movimientos(db, clienteId, sucursalId)
                                .whereEqualTo("productoId", productId)
                                .whereGreaterThanOrEqualTo("fechaMs", desdeMs)
                                .limit(tope)
                            fallbackListener = respaldo.addSnapshotListener { fbSnapshot, fbError ->
                                if (fbError != null) {
                                    when (desenlaceErrorKardex("respaldo de la ventana ($productId)", fbError)) {
                                        // El respaldo ya viene sin orden: solo la red merece espera.
                                        DesenlaceErrorKardex.ESPERAR_RECONEXION -> Unit
                                        else -> close(fbError)
                                    }
                                    return@addSnapshotListener
                                }
                                val lista = parsearDocumentosMovimientos(fbSnapshot?.documents, productId)
                                trySend(lista)
                            }
                            return@addSnapshotListener
                        }

                        DesenlaceErrorKardex.CERRAR -> {
                            close(error)
                            return@addSnapshotListener
                        }
                    }
                }

                val lista = parsearDocumentosMovimientos(snapshot?.documents, productId)
                trySend(lista)
            }

        awaitClose {
            listener.remove()
            fallbackListener?.remove()
        }
    }

    /**
     * Mapea y ordena en memoria de forma segura la bitácora de movimientos del producto.
     */
    private fun parsearDocumentosMovimientos(
        documents: List<DocumentSnapshot>?,
        productId: String
    ): List<MovimientoInventario> {
        return documents?.mapNotNull { doc ->
            val id = doc.id
            val tipo = doc.getString("tipo") ?: ""
            val cantComercial = doc.getDouble("cantidadComercial")
            val cant = if (cantComercial != null && cantComercial != 0.0) {
                cantComercial
            } else {
                doc.getDouble("cantidad") ?: doc.getDouble("cantidadTotal") ?: 0.0
            }
            val cantTotalFisica = doc.getDouble("cantidadTotal") ?: doc.getDouble("cantidad") ?: 0.0
            val empaque = doc.getString("empaqueComercial")?.takeIf { it.isNotBlank() }
                ?: doc.getString("empaque") ?: ""
            val presId = doc.getString("presentacionId") ?: ""
            val presNombre = doc.getString("presentacionNombre")?.takeIf { it.isNotBlank() } ?: empaque
            val fechaRaw = doc.get("fecha")
            val createdAtRaw = doc.get("createdAt")
            val fechaLegibleRaw = doc.get("fechaLegible")

            val ts = (fechaRaw as? Timestamp) ?: (createdAtRaw as? Timestamp)
            val fechaMs = doc.getLong("fechaMs") ?: ts?.toDate()?.time ?: (fechaRaw as? Number)?.toLong() ?: 0L
            val fechaRawString = (fechaRaw as? String) ?: (fechaLegibleRaw as? String) ?: (createdAtRaw as? String) ?: ""
            val nombreReal = doc.getString("usuarioNombre")?.takeIf { it.isNotBlank() }
            val user = nombreReal ?: (doc.getString("usuarioEmail") ?: "").substringBefore("@")
            val loteNum = doc.getString("loteNumero") ?: doc.getString("lote") ?: ""
            val prov = doc.getString("proveedorNombre") ?: ""
            val fact = doc.getString("facturaNumero") ?: ""
            val refNum = doc.getString("referenciaNumero") ?: ""
            val mot = doc.getString("motivo") ?: ""

            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val fechaStr = when {
                fechaMs > 0L -> sdf.format(Date(fechaMs))
                ts != null -> sdf.format(ts.toDate())
                fechaRawString.isNotBlank() -> fechaRawString
                else -> ""
            }

            val refDetalle = buildString {
                val esAjustePrecio = tipo.equals("AJUSTE_PRECIOS_PRESENTACIONES", ignoreCase = true) || tipo.equals("AJUSTE_PRECIO", ignoreCase = true)
                if (esAjustePrecio) {
                    append(mot.ifBlank { refNum.ifBlank { "Ajuste de política comercial" } })
                } else {
                    if (refNum.isNotBlank()) append(refNum)
                    if (loteNum.isNotBlank() && !contains(loteNum)) {
                        if (isNotEmpty()) append("  ·  ")
                        append("Lote: $loteNum")
                    }
                    if (prov.isNotBlank() && !contains(prov)) {
                        if (isNotEmpty()) append("  ·  ")
                        append("Prov: $prov")
                    }
                    if (fact.isNotBlank() && fact != refNum && !contains(fact)) {
                        if (isNotEmpty()) append("  ·  ")
                        append("Fact: $fact")
                    }
                    if (mot.isNotBlank() && mot != refNum && mot != "Venta $refNum" && !startsWith("Venta $refNum")) {
                        if (isNotEmpty()) append("  ·  ")
                        append(mot)
                    }
                }
            }

            Pair(
                fechaMs,
                MovimientoInventario(
                    id = id,
                    productoId = productId,
                    tipo = tipo,
                    cantidad = cant,
                    cantidadTotal = cantTotalFisica,
                    stockAnterior = doc.getDouble("stockAnterior") ?: 0.0,
                    stockResultante = doc.getDouble("stockResultante") ?: 0.0,
                    fecha = fechaStr,
                    fechaMs = fechaMs,
                    loteNumero = loteNum,
                    usuarioNombre = user,
                    referencia = refDetalle,
                    unidadVisual = empaque,
                    presentacionId = presId,
                    presentacionNombre = presNombre,
                    costoTotal = doc.getDouble("costoTotal") ?: doc.getDouble("precioVenta") ?: 0.0,
                    referenciaId = doc.getString("referenciaId") ?: doc.getString("ventaId") ?: "",
                    referenciaNumero = refNum.ifBlank { doc.getString("ventaNumero") ?: "" }
                )
            )
        }?.sortedByDescending { it.first }?.map { it.second } ?: emptyList()
    }

    fun observarReclamosProducto(clienteId: String, productId: String): Flow<List<ExpedienteReclamoProveedor>> = callbackFlow {
        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
        if (clienteId.isBlank() || productId.isBlank() || sucursalId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val ref = FarmadonPaths.reclamosProveedores(db, clienteId, sucursalId)
            .whereEqualTo("productoId", productId)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando reclamos: ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }

            val lista = snapshot?.documents?.mapNotNull { doc ->
                val id = doc.id
                val prodId = doc.getString("productoId") ?: ""
                val prodNom = doc.getString("productoNombre") ?: ""
                val emp = doc.getString("empaque") ?: ""
                val loteNum = doc.getString("loteNumero") ?: ""
                val cant = doc.getDouble("cantidadDevuelta") ?: 0.0
                val cUnit = doc.getDouble("costoUnitario") ?: 0.0
                val mTot = doc.getDouble("montoTotal") ?: 0.0
                val provId = doc.getString("proveedorId") ?: ""
                val provNom = doc.getString("proveedorNombre") ?: ""
                val fact = doc.getString("facturaOrigen") ?: ""
                val guia = doc.getString("guiaRetiro") ?: ""
                val nc = doc.getString("notaCredito") ?: ""
                val mot = doc.getString("motivo") ?: ""
                val mod = doc.getString("modalidadCompensacion") ?: ""
                val est = doc.getString("estado") ?: ""
                val user = doc.getString("usuarioRegistroEmail") ?: ""
                val ts = doc.get("creadoEl") as? Timestamp

                val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                val fechaStr = ts?.toDate()?.let { sdf.format(it) } ?: ""

                ExpedienteReclamoProveedor(
                    id = id,
                    clienteId = clienteId,
                    productoId = prodId,
                    productoNombre = prodNom,
                    empaque = emp,
                    loteNumero = loteNum,
                    cantidadDevuelta = cant,
                    costoUnitario = cUnit,
                    montoTotal = mTot,
                    proveedorId = provId,
                    proveedorNombre = provNom,
                    facturaOrigen = fact,
                    guiaRetiro = guia,
                    notaCredito = nc,
                    motivo = mot,
                    modalidadCompensacion = mod,
                    estado = est,
                    usuarioRegistroEmail = user,
                    fechaRegistroStr = fechaStr
                )
            } ?: emptyList()

            trySend(lista)
        }

        awaitClose {
            listener.remove()
        }
    }


    fun observarCatalogoUbicaciones(clienteId: String): Flow<List<String>> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
        val docRef = FarmadonPaths.catalogos(db, clienteId, sucursalId).document("ubicaciones")

        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando catálogo de ubicaciones en vivo: ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null && snapshot.exists()) {
                val lista = (snapshot.get("lista") as? List<*>)
                    ?.mapNotNull { it?.toString()?.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.distinct()
                    ?.sorted() ?: emptyList()
                trySend(lista)
            } else {
                trySend(emptyList())
            }
        }

        awaitClose { listener.remove() }
    }

    /**
     * Verifica si un código de barras ya pertenece a OTRO producto de la sede.
     * Retorna el Nombre del producto en conflicto si existe, o null si está libre.
     * Fuente única: CodigoBarraHelper.buscarDuplicadoOutside (evita Regex y lógica duplicada).
     */

    suspend fun buscarDuplicadoCodigoBarras(clienteId: String, codigoBarras: String, currentProductoId: String): String? {
        return CodigoBarraHelper.buscarDuplicadoOutside(db, clienteId, codigoBarras, currentProductoId)?.second
    }

    /**
     * Genera un código interno FarmaDON garantizado como 100% único contra Firestore.
     *
     * Dueña única (R25): [CodigoBarraHelper]; aquí solo se expone por la puerta
     * de lectura del detalle, sin copiar el sorteo.
     */
    suspend fun generarCodigoInternoUnico(clienteId: String): String =
        CodigoBarraHelper.generarCodigoInternoUnico(db, clienteId)

    data class InfoEliminacion(
        val email: String = "",
        val fechaStr: String = "",
        val motivo: String = ""
    )

    /**
     * Busca quién eliminó un producto, distinguiendo "nadie lo registró" de "la red falló".
     *
     * La pantalla necesita saber la diferencia: sin ficha de borrado no hay nada que
     * mostrar, pero con un fallo de red debe avisar y ofrecer reintentar. Jamás se
     * devuelve un éxito vacío cuando la causa real fue la red.
     *
     * @param clienteId Farmacia del producto.
     * @param productoId Producto eliminado.
     * @return [ResultadoInfoEliminacion.SinInfo] si nadie registró el borrado,
     * [ResultadoInfoEliminacion.Encontrada] con la ficha, o
     * [ResultadoInfoEliminacion.ErrorRed] con la causa si la red falló.
     */
    suspend fun obtenerInfoEliminacionDetallada(clienteId: String, productoId: String): ResultadoInfoEliminacion {
        if (clienteId.isBlank() || productoId.isBlank()) return ResultadoInfoEliminacion.SinInfo
        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
            val tienda = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val q = RutasAuditoriaInventario.itemsProductosEliminados(tienda)
                .whereEqualTo("productoId", productoId)
                .limit(5).get().await()
            val doc = q.documents.maxByOrNull { it.getTimestamp("fecha")?.toDate()?.time ?: 0L }
                ?: return ResultadoInfoEliminacion.SinInfo
            val email = doc.getString("usuarioEmail") ?: doc.getString("eliminadoPorUid")
            val motivo = doc.getString("motivo")
            val fechaMs = doc.getTimestamp("fecha")?.toDate()?.time
            ResultadoInfoEliminacion.Encontrada(construirInfoEliminacion(email, motivo, fechaMs))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error buscando quién eliminó $productoId: ${e.message}", e)
            ResultadoInfoEliminacion.ErrorRed(e)
        }
    }

    /**
     * Busca quién eliminó un producto (compatibilidad).
     *
     * Devuelve null tanto cuando nadie registró el borrado como cuando la red falló.
     * Los usos nuevos deben preferir [obtenerInfoEliminacionDetallada], que distingue
     * ambos casos para avisar con honestidad.
     *
     * @param clienteId Farmacia del producto.
     * @param productoId Producto eliminado.
     * @return La ficha de borrado, o null si no hay ficha o la red falló.
     */
    suspend fun obtenerInfoEliminacion(clienteId: String, productoId: String): InfoEliminacion? {
        return when (val resultado = obtenerInfoEliminacionDetallada(clienteId, productoId)) {
            is ResultadoInfoEliminacion.Encontrada -> resultado.info
            else -> null
        }
    }
}

/**
 * Respuesta distinguida de buscar quién eliminó un producto.
 *
 * Separa tres verdades que no deben confundirse: que nadie registró el borrado
 * ([SinInfo]), que se encontró la ficha ([Encontrada]) y que la red falló y hay
 * que reintentar ([ErrorRed]).
 */
sealed interface ResultadoInfoEliminacion {
    /**
     * Nadie registró el borrado: el producto jamás tuvo ficha de eliminación.
     */
    object SinInfo : ResultadoInfoEliminacion

    /**
     * Se encontró la ficha de borrado.
     *
     * @param info Quién lo borró, cuándo y por qué.
     */
    data class Encontrada(val info: ProductoDetalleLecturaRepository.InfoEliminacion) : ResultadoInfoEliminacion

    /**
     * No se pudo averiguar por un problema de red o del servidor.
     *
     * @param causa Error que entregó la nube, con su causa real para reintentar.
     */
    data class ErrorRed(val causa: Throwable) : ResultadoInfoEliminacion
}

/**
 * Arma la ficha de "quién lo borró" desde los campos leídos en auditoría.
 *
 * Función pura, sin red: la cubren pruebas unitarias.
 *
 * @param email Quién lo borró (vacío en fichas viejas que no lo traen).
 * @param motivo Motivo auditado del borrado.
 * @param fechaMs Instante del borrado en milisegundos, o null si la ficha no lo trae.
 * @return La ficha lista para mostrar.
 */
fun construirInfoEliminacion(
    email: String?,
    motivo: String?,
    fechaMs: Long?
): ProductoDetalleLecturaRepository.InfoEliminacion {
    val fechaStr = if (fechaMs != null && fechaMs > 0L) {
        try {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(fechaMs))
        } catch (_: Exception) { "" }
    } else {
        ""
    }
    return ProductoDetalleLecturaRepository.InfoEliminacion(
        email = email.orEmpty(),
        fechaStr = fechaStr,
        motivo = motivo.orEmpty()
    )
}
