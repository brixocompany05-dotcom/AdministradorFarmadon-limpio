package com.app.administradorfarmadon.compras.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.logica.CursorPedidos
import com.app.administradorfarmadon.compras.logica.EstadoFechaDoc
import com.app.administradorfarmadon.compras.logica.EstadoPedidoCompra
import com.app.administradorfarmadon.compras.logica.aplicarCentinela
import com.app.administradorfarmadon.compras.logica.avanzarCursor
import com.app.administradorfarmadon.compras.logica.clasificarFechaDoc
import com.app.administradorfarmadon.compras.logica.combinarResultadosBusquedaHistorial
import com.app.administradorfarmadon.compras.logica.fallosMapeoPedidos
import com.app.administradorfarmadon.compras.logica.normalizarQueryProveedor
import com.app.administradorfarmadon.compras.logica.ordenDeterminista
import com.app.administradorfarmadon.compras.logica.parsearFechaPedido
import com.app.administradorfarmadon.compras.logica.rangoMesMs
import com.app.administradorfarmadon.compras.modelo.*
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale

/** Vocales y eñe que se ignoran al buscar sin tildes. */
private const val ACENTOS_BUSQUEDA = "áéíóúüñÁÉÍÓÚÜÑ"

/** Página del listener de recientes: lo visible + si el servidor tiene más (centinela). */
data class PaginaPedidos(
    val pedidos: List<PedidoCompra>,
    val hayMas: Boolean
)

/** Resumen honesto del backfill: qué se corrigió y qué queda por revisar. */
data class ResultadoBackfill(
    /** true solo si se agotó la colección; false = pendiente (tope o cambio de sede). */
    val completado: Boolean = false,
    val corregidos: Int = 0,
    val yaOk: Int = 0,
    val ilegibles: Int = 0,
    val sinFecha: Int = 0,
    /** Cambiaron en el servidor a mitad del trabajo: se omitieron, no se pisaron. */
    val omitidosPorCambio: Int = 0,
    val revisados: Int = 0
) {
    fun sumar(otro: ResultadoBackfill) = ResultadoBackfill(
        completado = completado && otro.completado,
        corregidos = corregidos + otro.corregidos,
        yaOk = yaOk + otro.yaOk,
        ilegibles = ilegibles + otro.ilegibles,
        sinFecha = sinFecha + otro.sinFecha,
        omitidosPorCambio = omitidosPorCambio + otro.omitidosPorCambio,
        revisados = revisados + otro.revisados
    )
}
/**
 * Mapea un documento de pedido a su modelo. Documento corrupto o incompleto:
 * se reporta con null, jamás se inventa (R3/F6).
 */
@Suppress("UNCHECKED_CAST")
internal fun mapearPedido(doc: DocumentSnapshot): PedidoCompra? {
    return try {
        // Documento incompleto: si los campos obligatorios vienen con tipo inválido, no se inventa vacío.
        if (doc.contains("items") && doc.get("items") != null && doc.get("items") !is List<*>) return null
        if (doc.contains("recepciones") && doc.get("recepciones") != null && doc.get("recepciones") !is List<*>) return null
        if (doc.contains("bitacora") && doc.get("bitacora") != null && doc.get("bitacora") !is List<*>) return null
        if (doc.contains("devoluciones") && doc.get("devoluciones") != null && doc.get("devoluciones") !is List<*>) return null
        val numeroOrdenRaw = doc.getString("numeroOrden").orEmpty()
        val provNombreRaw = doc.getString("proveedorNombre").orEmpty()
        val provIdRaw = doc.getString("proveedorId").orEmpty()
        val itemsRawCheck = doc.get("items") as? List<*> ?: emptyList<Any>()
        val recepRawCheck = doc.get("recepciones") as? List<*> ?: emptyList<Any>()
        // Sin identidad mínima (orden + proveedor + contenido) es corrupto: se reporta, no se pinta como válido.
        if (numeroOrdenRaw.isBlank() && provNombreRaw.isBlank() && provIdRaw.isBlank() && itemsRawCheck.isEmpty() && recepRawCheck.isEmpty()) return null
        val itemsRaw = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
        val items = itemsRaw.map { m ->
            val contenidoPresentacionesRaw = m["contenidoPresentaciones"] as? Map<*, *>
            val contenidoPresentaciones = contenidoPresentacionesRaw
                ?.mapNotNull { (clave, valor) ->
                    val nombre = (clave as? String)?.trim().orEmpty()
                    val contenido = (valor as? Number)?.toDouble() ?: 0.0
                    if (nombre.isNotBlank() && contenido > 0.0) nombre to contenido else null
                }
                ?.toMap()
                ?: emptyMap()
            ItemPedidoCompra(
                productoId = m["productoId"] as? String ?: "",
                productoNombre = m["productoNombre"] as? String ?: "",
                presentacion = m["presentacion"] as? String ?: "Und",
                presentacionId = m["presentacionId"] as? String ?: "",
                factorContenido = (m["factorContenido"] as? Number)?.toDouble() ?: 0.0,
                unidadContenido = m["unidadContenido"] as? String ?: "",
                contenidoPresentaciones = contenidoPresentaciones,
                categoria = m["categoria"] as? String ?: "",
                codigo = m["codigo"] as? String ?: "",
                precioCompra = (m["precioCompra"] as? Number)?.toDouble() ?: 0.0,
                cantidad = (m["cantidad"] as? Number)?.toInt() ?: 0,
                cantidadRecibida = (m["cantidadRecibida"] as? Number)?.toInt() ?: 0,
                cantidadRegalada = (m["cantidadRegalada"] as? Number)?.toInt() ?: 0,
                totalCostoRecibido = (m["totalCostoRecibido"] as? Number)?.toDouble() ?: 0.0
            )
        }

        val recepcionesRaw = doc.get("recepciones") as? List<Map<String, Any>> ?: emptyList()
        val recepciones = recepcionesRaw.map { r ->
            val rItemsRaw = r["items"] as? List<Map<String, Any>> ?: emptyList()
            val rItems = rItemsRaw.map { ri ->
                val contenidoPresentacionesRaw = ri["contenidoPresentaciones"] as? Map<*, *>
                val contenidoPresentaciones = contenidoPresentacionesRaw
                    ?.mapNotNull { (clave, valor) ->
                        val nombre = (clave as? String)?.trim().orEmpty()
                        val contenido = (valor as? Number)?.toDouble() ?: 0.0
                        if (nombre.isNotBlank() && contenido > 0.0) nombre to contenido else null
                    }
                    ?.toMap()
                    ?: emptyMap()

                ItemRecepcionEntrega(
                    productoId = ri["productoId"] as? String ?: "",
                    productoNombre = ri["productoNombre"] as? String ?: "",
                    presentacion = ri["presentacion"] as? String ?: "Und",
                    presentacionId = ri["presentacionId"] as? String ?: "",
                    presentacionPedida = ri["presentacionPedida"] as? String ?: "",
                    factorPedido = (ri["factorPedido"] as? Number)?.toDouble() ?: 0.0,
                    presentacionCambiada = ri["presentacionCambiada"] as? Boolean ?: false,
                    cantidadPedidoEquivalente = (ri["cantidadPedidoEquivalente"] as? Number)?.toInt() ?: 0,
                    loteNumero = ri["loteNumero"] as? String ?: "",
                    vencimiento = ri["vencimiento"] as? String ?: "",
                    codigoBarras = ri["codigoBarras"] as? String ?: "",
                    cantidadComprada = (ri["cantidadComprada"] as? Number)?.toInt() ?: 0,
                    bonificacionGratis = (ri["bonificacionGratis"] as? Number)?.toInt() ?: 0,
                    cantidadTotal = (ri["cantidadTotal"] as? Number)?.toDouble() ?: 0.0,
                    costoUnitarioReal = (ri["costoUnitarioReal"] as? Number)?.toDouble() ?: 0.0,
                    costoTotalReal = (ri["costoTotalReal"] as? Number)?.toDouble() ?: 0.0,
                    // A6: sin leer estos campos, una recepción recargada perdía
                    // si la fila era adicional y el factor de presentación.
                    esAdicional = ri["esAdicional"] as? Boolean ?: false,
                    factorContenido = (ri["factorContenido"] as? Number)?.toDouble() ?: 1.0,
                    unidadContenido = ri["unidadContenido"] as? String ?: "",
                    contenidoPresentaciones = contenidoPresentaciones
                )
            }

            RecepcionEntrega(
                id = r["id"] as? String ?: "",
                fechaLegible = r["fechaLegible"] as? String ?: "",
                fechaMs = (r["fechaMs"] as? Number)?.toLong() ?: 0L,
                usuarioNombre = r["usuarioNombre"] as? String ?: "",
                usuarioEmail = r["usuarioEmail"] as? String ?: "",
                numeroFactura = r["numeroFactura"] as? String ?: "",
                facturaId = r["facturaId"] as? String ?: "",
                fechaEmisionPapel = r["fechaEmisionPapel"] as? String ?: "",
                condicionPago = r["condicionPago"] as? String ?: "Contado",
                fechaVencimientoPago = r["fechaVencimientoPago"] as? String ?: "",
                montoFactura = (r["montoFactura"] as? Number)?.toDouble() ?: 0.0,
                montoPagado = (r["montoPagado"] as? Number)?.toDouble() ?: 0.0,
                items = rItems,
                notas = r["notas"] as? String ?: "",
                cierreConAjuste = r["cierreConAjuste"] as? Boolean ?: false,
                tipo = r["tipo"] as? String ?: "RECEPCION",
                // Legado: algunas actas guardaron el motivo en "detalle". Sin este fallback se pierde la causa.
                motivo = (r["motivo"] as? String)?.takeIf { it.isNotBlank() }
                    ?: (r["detalle"] as? String ?: ""),
                conDevolucion = (r["conDevolucion"] as? Boolean) ?: (((r["unidadesDevueltas"] as? Number)?.toInt() ?: 0) > 0),
                unidadesDevueltas = (r["unidadesDevueltas"] as? Number)?.toInt() ?: 0,
                unidadesYaVendidas = (r["unidadesYaVendidas"] as? Number)?.toInt() ?: 0,
                papelMonto = (r["papelMonto"] as? Number)?.toDouble() ?: 0.0,
                recibidoAcumulado = (r["recibidoAcumulado"] as? Number)?.toDouble() ?: 0.0,
                diferenciaPapel = (r["diferenciaPapel"] as? Number)?.toDouble() ?: 0.0,
                causaDiferencia = r["causaDiferencia"] as? String ?: "",
                detalleDiferencia = r["detalleDiferencia"] as? String ?: "",
                comprobanteAnulado = r["comprobanteAnulado"] as? Boolean ?: false
            )
        }

        val bitacoraRaw = doc.get("bitacora") as? List<Map<String, Any>> ?: emptyList()
        val bitacora = bitacoraRaw.map { b ->
            EntradaBitacoraPedido(
                tipo = b["tipo"] as? String ?: "",
                usuario = b["usuario"] as? String ?: "",
                fecha = b["fecha"] as? String ?: "",
                fechaMs = (b["fechaMs"] as? Number)?.toLong() ?: 0L,
                detalle = b["detalle"] as? String ?: ""
            )
        }

        val devolucionesRaw = doc.get("devoluciones") as? List<Map<String, Any>> ?: emptyList()
        val devoluciones = devolucionesRaw.map { d ->
            EntradaDevolucionPedido(
                id = d["id"] as? String ?: "",
                tipo = d["tipo"] as? String ?: "DEVOLUCION_FISICA",
                productoId = d["productoId"] as? String ?: "",
                productoNombre = d["productoNombre"] as? String ?: "",
                loteNumero = d["loteNumero"] as? String ?: "",
                cantidadDevuelta = (d["cantidadDevuelta"] as? Number)?.toDouble() ?: 0.0,
                guiaRetiro = d["guiaRetiro"] as? String ?: "",
                motivo = d["motivo"] as? String ?: "",
                fechaLegible = d["fechaLegible"] as? String ?: "",
                fechaMs = (d["fechaMs"] as? Number)?.toLong() ?: 0L,
                usuarioEmail = d["usuarioEmail"] as? String ?: ""
            )
        }

        PedidoCompra(
            id = doc.getString("id") ?: doc.id,
            numeroOrden = doc.getString("numeroOrden") ?: "",
            farmaciaId = doc.getString("farmaciaId") ?: "",
            sucursalId = doc.getString("sucursalId") ?: "",
            proveedorId = doc.getString("proveedorId") ?: "",
            proveedorNombre = doc.getString("proveedorNombre") ?: "",
            proveedorRuc = doc.getString("proveedorRuc") ?: "",
            proveedorTelefono = doc.getString("proveedorTelefono") ?: "",
            items = items,
            recepciones = recepciones,
            totalProductos = doc.getLong("totalProductos")?.toInt() ?: items.size,
            totalUnidades = doc.getLong("totalUnidades")?.toInt() ?: items.sumOf { it.cantidad },
            // F1: el Total es SIEMPRE la suma de las líneas. El campo guardado
            // solo es un caché viejo; si no cuadra con las filas, mandan las filas.
            totalInversion = items.sumOf { it.subtotal },
            montoFacturadoReal = doc.getDouble("montoFacturadoReal") ?: 0.0,
            estado = run {
                val rawEstado = doc.getString("estado").orEmpty().trim()
                val st = EstadoPedidoCompra.desdeString(rawEstado)
                if (st == EstadoPedidoCompra.DESCONOCIDO) "DESCONOCIDO" else st.id
            },
            fechaEmision = doc.getString("fechaEmision") ?: "",
            fechaEmisionMs = doc.getLong("fechaEmisionMs") ?: 0L,
            fechaRecepcion = doc.getString("fechaRecepcion") ?: "",
            notas = doc.getString("notas") ?: "",
            usuarioEmisor = doc.getString("usuarioEmisor") ?: "",
            bitacora = bitacora,
            devoluciones = devoluciones,
            ticketsConsolidacion = (doc.get("ticketsConsolidacion") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            version = doc.getLong("version") ?: 0L,
            recepcionEditandoPor = doc.getString("recepcionEditandoPor") ?: "",
            recepcionEditandoMs = doc.getLong("recepcionEditandoMs") ?: 0L
        )
    } catch (e: Exception) {
        Log.e("PedidosLectura", "Error crítico mapeando documento de pedido ${doc.id} en Firestore: ${e.message}", e)
        null
    }
}
/**
 * Un tramo del HISTORIAL de un mes: 50 pedidos y si el servidor confirmó más.
 * El cursor recuerda el borde (fecha + ids vistos) para no saltar ni repetir
 * ante empates de milisegundo. Un clic = una sola consulta (51 + borde).
 */
data class TramoHistorial(
    val pedidos: List<PedidoCompra>,
    val hayMas: Boolean,
    val cursorSiguiente: CursorPedidos?
)

/**
 * Dueño de la lectura de pedidos: abiertas en vivo, historial, búsqueda,
 * tramos por mes, conteos y backfill honesto. Solo lee; jamás escribe
 * (R5: la escritura vive en su propia puerta).
 */
internal class PedidosLecturaDatos(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "PedidosLectura"
    }

    /**
     * Observa los pedidos ABIERTOS de la sucursal activa en tiempo real.
     * UNA escucha con una única consulta: los 50 abiertos más recientes,
     * con centinela limite+1 — con exactamente [limite] docs
     * NO se afirma que haya más.
     * Emite solo cuando el contenido cambia: una reconexión que repite la misma
     * página no se vuelve a enviar ni repinta la pantalla.
     * Un solo camino de error (R19): una falla real se reporta con
     * [onErrorEscucha] y cierra la escucha; el botón REINTENTAR la recrea.
     * Los pendientes fuera de la ventana no se escuchan aquí: el tablero
     * "En camino" muestra los abiertos recientes y el Historial consulta el mes
     * elegido en el servidor vía [cargarHistorialDelMes], siempre fresco.
     */
    fun observarPedidosAbiertos(
        limite: Long = 50,
        onErrorEscucha: ((String) -> Unit)? = null
    ): Flow<PaginaPedidos> = callbackFlow {
        val ids = farmaciaYSucursalActiva()
        if (ids == null) {
            close(IllegalStateException("No hay una farmacia y sucursal activas para cargar pedidos."))
            return@callbackFlow
        }
        val (farmaciaId, sucursalId) = ids
        val col = FarmadonPaths.pedidosAbiertos(firestore, farmaciaId, sucursalId)
        observarEn(col, limite, onErrorEscucha, "pedidosAbiertos")
    }

    fun observarHistorial(
        limite: Long = 50,
        onErrorEscucha: ((String) -> Unit)? = null
    ): Flow<PaginaPedidos> = callbackFlow {
        val ids = farmaciaYSucursalActiva()
        if (ids == null) {
            close(IllegalStateException("No hay una farmacia y sucursal activas para cargar pedidos."))
            return@callbackFlow
        }
        val (farmaciaId, sucursalId) = ids
        val col = FarmadonPaths.pedidosHistorial(firestore, farmaciaId, sucursalId)
        observarEn(col, limite, onErrorEscucha, "pedidosHistorial")
    }

    /**
     * Búsqueda viva del historial por los identificadores que la persona ve:
     * N° de orden, nombre del proveedor, RUC y N° de comprobante/factura.
     *
     * Firestore no busca "contiene" ni campos dentro de arrays de objetos, así
     * que se combinan consultas acotadas a [limite]:
     * 1. Prefijo de `proveedorNombre` (global).
     * 2. Prefijo de `numeroOrden` en mayúsculas (global).
     * 3. Prefijo de `proveedorRuc` cuando el texto es numérico (global).
     * 4. Últimas órdenes por fecha, para encontrar el comprobante anotado
     *    dentro de `recepciones[]` y filtrar en memoria.
     *
     * Los resultados se deduplican y ordenan en [combinarResultadosBusquedaHistorial].
     * Los listeners se retiran todos en awaitClose (R8).
     */
    fun observarBusquedaHistorial(
        query: String,
        limite: Long = 50,
        onErrorEscucha: ((String) -> Unit)? = null
    ): Flow<List<PedidoCompra>> = callbackFlow {
        val q = query.trim()
        if (q.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val ids = farmaciaYSucursalActiva()
        if (ids == null) {
            val err = IllegalStateException("No hay una farmacia y sucursal activas para buscar pedidos.")
            onErrorEscucha?.invoke(err.message ?: err.toString())
            cerrarPorErrorEscucha(err)
            return@callbackFlow
        }
        val (farmaciaId, sucursalId) = ids
        val col = FarmadonPaths.pedidosHistorial(firestore, farmaciaId, sucursalId)
        val lim = limite.coerceIn(1, 100)

        // El prefijo del servidor usa solo la primera palabra: Firestore compara
        // texto exacto, así "distribuidora central" no encontraría
        // "Distribuidora Central" por la mayúscula de la segunda palabra.
        // La primera palabra acota la consulta y el filtro en memoria exige
        // que aparezcan todas las palabras escritas.
        val primerTermino = q.substringBefore(' ').trim().ifBlank { q }
        val qProv = normalizarQueryProveedor(primerTermino)
        // Si la persona escribe sin tildes ("drogueria"), el prefijo exacto no
        // encuentra "Droguería". Se suma una consulta con las 3 primeras letras
        // (capitalizadas) y el filtro en memoria exige el texto completo.
        val qProvTolerante = primerTermino
            .takeIf { termino ->
                termino.length >= 4 &&
                    termino.all { c -> c.isLetter() } &&
                    termino.none { c -> c in ACENTOS_BUSQUEDA }
            }
            ?.take(3)
            ?.lowercase(Locale.ROOT)
            ?.replaceFirstChar { it.uppercase(Locale.ROOT) }
        val qOrden = q.uppercase(Locale.ROOT)
        val qRuc = q.takeIf { texto -> texto.length >= 6 && texto.all { it.isDigit() } }

        val queryProveedor = col
            .orderBy("proveedorNombre")
            .startAt(qProv)
            .endAt(qProv + "\uf8ff")
            .limit(lim)

        val queryProveedorTolerante = qProvTolerante?.let { prefijo ->
            col
                .orderBy("proveedorNombre")
                .startAt(prefijo)
                .endAt(prefijo + "\uf8ff")
                .limit(lim)
        }

        val queryOrden = col
            .orderBy("numeroOrden")
            .startAt(qOrden)
            .endAt(qOrden + "\uf8ff")
            .limit(lim)

        val queryRuc = qRuc?.let { ruc ->
            col
                .orderBy("proveedorRuc")
                .startAt(ruc)
                .endAt(ruc + "\uf8ff")
                .limit(lim)
        }

        // Trae documentos del historial ordenados por fecha para filtrar en cliente por comprobante/factura,
        // dado que Firestore no indexa arrays anidados de objetos (recepciones[].numeroFactura).
        val queryRecientes = col
            .orderBy("fechaEmisionMs", Query.Direction.DESCENDING)
            .limit(lim)

        var docsProveedor = emptyList<DocumentSnapshot>()
        var docsProveedorTolerante = emptyList<DocumentSnapshot>()
        var docsOrden = emptyList<DocumentSnapshot>()
        var docsRuc = emptyList<DocumentSnapshot>()
        var docsRecientes = emptyList<DocumentSnapshot>()

        fun emitirCombinado() {
            val todos = docsProveedor + docsProveedorTolerante + docsOrden + docsRuc + docsRecientes
            val idsLeidos = todos.map { it.id }
            val mapeados = todos.map { mapearPedido(it) }
            val fallos = fallosMapeoPedidos(idsLeidos, mapeados)
            if (fallos.isNotEmpty()) {
                val textoError = "No se pudo leer la orden ${fallos.joinToString()}: revisa el documento en Firestore."
                Log.e(TAG, textoError)
                onErrorEscucha?.invoke(textoError)
            }
            val pedidos = combinarResultadosBusquedaHistorial(
                ordenes = mapeados.filterNotNull(),
                query = q,
                limite = lim.toInt()
            )
            trySend(pedidos)
        }

        val listenerProveedor = queryProveedor.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error buscando en historial por nombre de proveedor: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }
            docsProveedor = snapshot?.documents ?: emptyList()
            emitirCombinado()
        }

        val listenerProveedorTolerante = queryProveedorTolerante?.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error buscando en historial por proveedor sin tildes: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }
            docsProveedorTolerante = snapshot?.documents ?: emptyList()
            emitirCombinado()
        }

        val listenerOrden = queryOrden.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error buscando en historial por número de orden: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }
            docsOrden = snapshot?.documents ?: emptyList()
            emitirCombinado()
        }

        val listenerRuc = queryRuc?.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error buscando en historial por RUC: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }
            docsRuc = snapshot?.documents ?: emptyList()
            emitirCombinado()
        }

        val listenerRecientes = queryRecientes.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando historial para búsqueda por comprobante: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }
            docsRecientes = snapshot?.documents ?: emptyList()
            emitirCombinado()
        }

        awaitClose {
            listenerProveedor.remove()
            listenerProveedorTolerante?.remove()
            listenerOrden.remove()
            listenerRuc?.remove()
            listenerRecientes.remove()
        }
    }

    private suspend fun kotlinx.coroutines.channels.ProducerScope<PaginaPedidos>.observarEn(
        col: CollectionReference,
        limite: Long,
        onErrorEscucha: ((String) -> Unit)?,
        nombreNodo: String
    ) {
        val pedido = limite.coerceIn(50, 2000)
        val queryRecientes = col
            .orderBy("fechaEmisionMs", Query.Direction.DESCENDING)
            .limit(pedido + 1)

        var docsRecientes = emptyList<DocumentSnapshot>()
        var ultimaEmitida: PaginaPedidos? = null

        fun emitirCombinado() {
            val (docsVisibles, hayMas) =
                aplicarCentinela(docsRecientes, pedido.toInt())

            val idsLeidos = docsVisibles.map { it.id }
            val mapeados = docsVisibles.map { mapearPedido(it) }
            val fallos = fallosMapeoPedidos(idsLeidos, mapeados)
            if (fallos.isNotEmpty()) {
                val textoError = "No se pudo leer la orden ${fallos.joinToString()}: revisa el documento en Firestore."
                Log.e(TAG, textoError)
                onErrorEscucha?.invoke(textoError)
            }

            val pedidos = mapeados.filterNotNull().sortedByDescending { it.fechaEmisionMs }
            val pagina = PaginaPedidos(pedidos, hayMas)
            if (pagina == ultimaEmitida) return
            ultimaEmitida = pagina
            trySend(pagina)
        }

        val listenerRecientes = queryRecientes.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando $nombreNodo recientes: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }
            docsRecientes = snapshot?.documents ?: emptyList()
            emitirCombinado()
        }

        awaitClose {
            listenerRecientes.remove()
        }
    }

    suspend fun cargarTramoHistorial(
        anio: Int,
        mes0: Int,
        cursor: CursorPedidos? = null,
        limite: Long = 50
    ): Result<TramoHistorial> {
        val ids = farmaciaYSucursalActiva()
            ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para consultar el mes."))
        val (farmaciaId, sucursalId) = ids
        return try {
            val zona = ZonaComercial.horaria()
            val (inicio, fin) = rangoMesMs(anio, mes0, zona)
            val lim = limite.coerceIn(1, 100).toInt()
            // Colchón del borde: los ids ya vistos vuelven en la consulta (<= borde)
            // y se quitan en memoria; pedirlos evita prometer de menos ante empates.
            val colchon = cursor?.idsVistosEnBorde?.size ?: 0
            var q = FarmadonPaths.pedidosHistorial(firestore, farmaciaId, sucursalId)
                .whereGreaterThanOrEqualTo("fechaEmisionMs", inicio)
                .whereLessThan("fechaEmisionMs", fin)
                .orderBy("fechaEmisionMs", Query.Direction.DESCENDING)
            if (cursor != null) {
                q = q.whereLessThanOrEqualTo("fechaEmisionMs", cursor.fechaMs)
            }
            val snap = q.limit((lim + 1 + colchon).toLong())
                .get()
                .await()
            // Orden determinista (fecha DESC, id ASC): los empates llegan igual
            // en cada consulta y el cursor no salta ni repite por orden del servidor.
            val pedidos = ordenDeterminista(
                snap.documents.mapNotNull { mapearPedido(it) }
            )
            val frescos = if (cursor == null) pedidos else pedidos.filter { it.id !in cursor.idsVistosEnBorde }
            val (visibles, hayMas) = aplicarCentinela(frescos, lim)
            val base = cursor ?: CursorPedidos(fechaMs = Long.MAX_VALUE)
            val cursorSig = if (!hayMas) null else avanzarCursor(base, visibles)
            Result.success(TramoHistorial(visibles, hayMas, cursorSig))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error cargando tramo del historial $mes0/$anio: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Total de pedidos del mes en el servidor (conteo, 0 documentos).
     * Se pide una sola vez por mes; si falla, la pantalla muestra sin total.
     */
    suspend fun contarHistorialDelMes(anio: Int, mes0: Int): Result<Int> {
        val ids = farmaciaYSucursalActiva()
            ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para contar el mes."))
        val (farmaciaId, sucursalId) = ids
        return try {
            val zona = ZonaComercial.horaria()
            val (inicio, fin) = rangoMesMs(anio, mes0, zona)
            val total = FarmadonPaths.pedidosHistorial(firestore, farmaciaId, sucursalId)
                .whereGreaterThanOrEqualTo("fechaEmisionMs", inicio)
                .whereLessThan("fechaEmisionMs", fin)
                .count()
                .get(AggregateSource.SERVER)
                .await()
                .count.toInt()
            Result.success(total)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error contando historial del mes $mes0/$anio: ${e.message}", e)
            Result.failure(e)
        }
    }
    /**
     * Backfill: rellena fechaEmisionMs ausente o en cero con la fechaEmision legible.
     * Trabajo identificado por (farmaciaId, sucursalId): antes de cada página se
     * revalida el contexto y si cambió se devuelve lo avanzado con
     * completado=false (pendiente, jamás éxito). Inventaría por __name__ (NO por
     * fechaEmisionMs): así alcanza los documentos que el orderBy de fecha jamás
     * devuelve. Cada página se escribe en una transacción que relee cada
     * candidato y solo escribe si sigue ausente/cero con la misma fechaEmision:
     * si otra tablet lo corrigió primero se cuenta yaOk (no error); si cambió
     * la fecha se omite (no se pisa). Nunca inventa fechas: texto inválido o
     * fecha no positiva se clasifica ilegible. Idempotente y aprobado por el dueño.
     */
    suspend fun backfillFechasEmisionMs(lotePagina: Long = 100, paginasMax: Int = 20): Result<ResultadoBackfill> {
        val idsIniciales = farmaciaYSucursalActiva()
            ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para corregir fechas."))
        val (farmaciaId, sucursalId) = idsIniciales
        val r1 = backfillEnNodo(FarmadonPaths.pedidosAbiertos(firestore, farmaciaId, sucursalId), lotePagina, paginasMax)
        val r2 = backfillEnNodo(FarmadonPaths.pedidosHistorial(firestore, farmaciaId, sucursalId), lotePagina, paginasMax)
        if (r1.isFailure) return r1
        if (r2.isFailure) return r2
        return Result.success(r1.getOrThrow().sumar(r2.getOrThrow()))
    }

    private suspend fun backfillEnNodo(
        col: CollectionReference,
        lotePagina: Long = 100,
        paginasMax: Int = 20
    ): Result<ResultadoBackfill> {
        val idsIniciales = farmaciaYSucursalActiva()
            ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para corregir fechas."))
        return try {
            val zona = ZonaComercial.horaria()
            val lote = lotePagina.coerceIn(10, 200)
            var ultimo: DocumentSnapshot? = null
            var corregidos = 0
            var yaOk = 0
            var ilegibles = 0
            var sinFecha = 0
            var omitidos = 0
            var revisados = 0
            repeat(paginasMax.coerceIn(1, 200)) {
                // Revalidar contexto antes de cada página: solo sede activa.
                if (farmaciaYSucursalActiva() != idsIniciales) {
                    return Result.success(ResultadoBackfill(false, corregidos, yaOk, ilegibles, sinFecha, omitidos, revisados))
                }
                var q = col.orderBy(FieldPath.documentId()).limit(lote)
                if (ultimo != null) q = q.startAfter(ultimo)
                val snap = q.get().await()
                if (snap.isEmpty) {
                    return Result.success(ResultadoBackfill(true, corregidos, yaOk, ilegibles, sinFecha, omitidos, revisados))
                }
                revisados += snap.size()
                data class Candidato(val ref: DocumentReference, val texto: String, val parsed: Long)
                val candidatos = mutableListOf<Candidato>()
                snap.documents.forEach { doc ->
                    val tieneCampo = doc.contains("fechaEmisionMs")
                    val ms = doc.getLong("fechaEmisionMs") ?: 0L
                    val texto = doc.getString("fechaEmision").orEmpty()
                    when (clasificarFechaDoc(tieneCampo, ms, texto, zona)) {
                        EstadoFechaDoc.OK -> yaOk++
                        EstadoFechaDoc.SIN_FECHA -> sinFecha++
                        EstadoFechaDoc.ILEGIBLE -> ilegibles++
                        EstadoFechaDoc.AUSENTE_CORREGIBLE,
                        EstadoFechaDoc.CERO_CORREGIBLE -> {
                            val parsed = parsearFechaPedido(texto, zona)
                            if (parsed > 0L) candidatos.add(Candidato(doc.reference, texto, parsed))
                            else ilegibles++
                        }
                    }
                }
                if (candidatos.isNotEmpty()) {
                    // La transacción cuenta su propio resultado: ante reintento por
                    // contención todo se recalcula, jamás se duplica el conteo.
                    // Si la sede cambió a mitad, no se escribe nada (omitidos).
                    data class SaldoTx(val escritos: Int, val yaOkOtro: Int, val omitidos: Int)
                    val saldo = firestore.runTransaction { tx ->
                        if (farmaciaYSucursalActiva() != idsIniciales) return@runTransaction SaldoTx(0, 0, candidatos.size)
                        var e = 0
                        var y = 0
                        var o = 0
                        candidatos.forEach { cand ->
                            val fresh = tx.get(cand.ref)
                            val msFresco = if (fresh.contains("fechaEmisionMs")) fresh.getLong("fechaEmisionMs") ?: 0L else 0L
                            val textoFresco = fresh.getString("fechaEmision").orEmpty()
                            when {
                                msFresco != 0L -> y++
                                textoFresco != cand.texto -> o++
                                else -> {
                                    tx.update(cand.ref, "fechaEmisionMs", cand.parsed)
                                    e++
                                }
                            }
                        }
                        SaldoTx(e, y, o)
                    }.await()
                    corregidos += saldo.escritos
                    yaOk += saldo.yaOkOtro
                    omitidos += saldo.omitidos
                }
                if (snap.size() < lote) {
                    return Result.success(ResultadoBackfill(true, corregidos, yaOk, ilegibles, sinFecha, omitidos, revisados))
                }
                ultimo = snap.documents.last()
            }
            // Tope de páginas alcanzado sin agotar: pendiente, nunca completado=true.
            Result.success(ResultadoBackfill(false, corregidos, yaOk, ilegibles, sinFecha, omitidos, revisados))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error en backfill de fechaEmisionMs: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Índice de lotes EXISTENTES para los productos de una orden (lectura puntual al abrir
     * la recepción). Llave = número de lote en mayúsculas. Retorna Result:
     * el flujo de recepción continúa normal pero informa con veracidad si la lectura falló.
     */
    suspend fun cargarIndiceLotesDeProductos(productoIds: List<String>): Result<Map<String, List<LoteExistenteVista>>> {
        val ids = farmaciaYSucursalActiva() ?: return Result.failure(IllegalStateException("No hay sesión activa de farmacia y sucursal"))
        val (farmaciaId, sucursalId) = ids
        val indice = mutableMapOf<String, MutableList<LoteExistenteVista>>()
        return try {
            for (productoId in productoIds.distinct().filter { it.isNotBlank() }) {
                val snap = FarmadonPaths.sucursal(firestore, farmaciaId, sucursalId)
                    .collection("inventario").document(productoId).get().await()
                @Suppress("UNCHECKED_CAST")
                val lotesRaw = snap.get("lotes") as? Map<String, Any> ?: continue
                lotesRaw.forEach { (_, data) ->
                    val m = data as? Map<*, *> ?: return@forEach
                    val numero = (m["numero"] as? String)?.trim()?.uppercase() ?: ""
                    if (numero.isBlank()) return@forEach
                    val disp = (m["cantidad"] as? Number)?.toDouble() ?: 0.0
                    val bloq = (m["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                    val vista = LoteExistenteVista(
                        productoId = productoId,
                        productoNombre = snap.getString("nombre") ?: "",
                        numero = numero,
                        cantidad = disp + bloq,
                        vencimiento = (m["vencimiento"] as? String) ?: ""
                    )
                    indice.getOrPut(numero) { mutableListOf() }.add(vista)
                }
            }
            Result.success(indice)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error cargando índice de lotes: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun leerPedidoAbierto(pedidoId: String): Result<PedidoCompra?> {
        val ids = farmaciaYSucursalActiva()
            ?: return Result.failure(IllegalStateException("No hay farmacia o sucursal activa"))
        val (farmaciaId, sucursalId) = ids
        if (pedidoId.isBlank()) return Result.failure(IllegalArgumentException("pedidoId no puede estar vacío"))
        return try {
            val snap = FarmadonPaths.pedidosAbiertos(firestore, farmaciaId, sucursalId)
                .document(pedidoId).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                val pedido = mapearPedido(snap)
                Result.success(pedido)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error leyendo pedido abierto $pedidoId: ${e.message}", e)
            Result.failure(e)
        }
    }
}