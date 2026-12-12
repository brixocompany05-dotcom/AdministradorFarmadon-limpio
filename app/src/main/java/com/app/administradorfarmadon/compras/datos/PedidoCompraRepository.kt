package com.app.administradorfarmadon.compras.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compras.logica.CursorPedidos
import com.app.administradorfarmadon.compras.modelo.*
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.flow.Flow

// Compatibilidad de tipos delegada a com.app.administradorfarmadon.compras.modelo (R6)
typealias ItemRecepcionEntrega = com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
typealias RecepcionEntrega = com.app.administradorfarmadon.compras.modelo.RecepcionEntrega
typealias PedidoCompra = com.app.administradorfarmadon.compras.modelo.PedidoCompra
typealias EntradaBitacoraPedido = com.app.administradorfarmadon.compras.modelo.EntradaBitacoraPedido
typealias LoteExistenteVista = com.app.administradorfarmadon.compras.modelo.LoteExistenteVista
typealias CarritoReposicionSnapshot = com.app.administradorfarmadon.compras.modelo.CarritoReposicionSnapshot
typealias ResultadoDescarteProducto = com.app.administradorfarmadon.compras.modelo.ResultadoDescarteProducto

/** Sede activa (una sola lectura para las tres piezas de la puerta). */
internal fun farmaciaYSucursalActiva(): Pair<String, String>? {
    val farmaciaId = SessionManager.clienteIdGarantizado
    val sucursalId = SessionManager.sucursalIdEfectiva
    if (farmaciaId.isBlank() || sucursalId.isBlank()) return null
    return farmaciaId to sucursalId
}

class PedidoCompraRepository(
    private val firestore: FirebaseFirestore = FarmadonFirestore.db
) {
    private val carrito: CarritoReposicionDatos by lazy { CarritoReposicionDatos(firestore) }
    private val lectura: PedidosLecturaDatos by lazy { PedidosLecturaDatos(firestore) }
    private val escritura: PedidosEscrituraDatos by lazy { PedidosEscrituraDatos(firestore, carrito) }

    //    CARRITO DE REPOSICIÓN COMPARTIDO EN FIRESTORE   
    // Un documento por proveedor. Todos los usuarios de la sucursal ven el mismo carrito.
    // Estructura: {items: {productoId: cantidad}, actualizadoPor: email}

    fun observarCarritosReposicion(onErrorEscucha: ((String) -> Unit)? = null): Flow<CarritoReposicionSnapshot> =
        carrito.observarCarritosReposicion(onErrorEscucha)

    /**
     * Clave segura de documento para el borrador: los nombres con "/" son ILEGALES
     * como ID en Firestore (ej. nombres antiguos con "/") y rompían el carrito.
     * El nombre real de pantalla viaja en el campo "proveedorNombre".
     * Pública para que otros repositorios verifiquen sin duplicar la regla.
     */
    fun claveCarritoDoc(proveedorNombre: String): String =
        carrito.claveCarritoDoc(proveedorNombre)

    /**
     * Clave segura de documento por ID de proveedor: R1/C5 identidad única por ID.
     * Si no tiene id, 'prov_nom_' + slug. Ya no colisionan por nombre si tienen distinto id.
     */
    fun claveCarritoDocPorId(proveedorId: String?): String =
        carrito.claveCarritoDocPorId(proveedorId)

    /**
     * Escritura del carrito compartido, ATÓMICA e IDEMPOTENTE (multiusuario seguro).
     *
     * 1 sola transacción por lote de toques (todo-o-nada).
     * Idempotencia por intentId: si se reintenta por corte de red y el servidor ya
     * lo había aplicado, retorna éxito directo sin duplicar ni sumar deltas dos veces.
     *
     * cambios: productoId -> delta a sumar (positivo o negativo).
     */
    suspend fun guardarProductosCarrito(
        proveedorNombre: String,
        cambios: Map<String, Int>,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        usuarioId: String = "",
        usuarioNombre: String = "",
        intentId: String = "",
        proveedorId: String? = null
    ): Result<Unit> =
        carrito.guardarProductosCarrito(
            proveedorNombre = proveedorNombre,
            cambios = cambios,
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam,
            usuarioId = usuarioId,
            usuarioNombre = usuarioNombre,
            intentId = intentId,
            proveedorId = proveedorId
        )

    /**
     * Guarda la presentación elegida para una línea del carrito compartido.
     * Es independiente de la cantidad: cambiar de empaque no toca las unidades.
     */
    suspend fun guardarSeleccionPresentacion(
        proveedorNombre: String,
        productoId: String,
        seleccion: SeleccionPresentacionCarrito,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        proveedorId: String? = null
    ): Result<Unit> =
        carrito.guardarSeleccionPresentacion(
            proveedorNombre = proveedorNombre,
            productoId = productoId,
            seleccion = seleccion,
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam,
            proveedorId = proveedorId
        )

    /**
     * Lee la verdad fresca del carrito de un proveedor (una sola lectura directa).
     * Se usa justo después de escribir: ya incluye lo recién confirmado.
     * Solo cantidades > 0; ausente o vacío = mapa vacío.
     */
    suspend fun leerCarritoProveedor(
        proveedorNombre: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        proveedorId: String? = null
    ): Result<Map<String, Int>> =
        carrito.leerCarritoProveedor(
            proveedorNombre = proveedorNombre,
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam,
            proveedorId = proveedorId
        )

    /**
     * Saca un producto del carrito de un proveedor y lo deja en 0 (lo quita).
     * Se usa al afiliarlo a OTRO proveedor para que no quede pidiendo en dos lados.
     * Si el producto no está, es éxito directo: nada que quitar.
     */
    suspend fun quitarProductoDeCarrito(
        proveedorNombre: String,
        productoId: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        proveedorId: String? = null
    ): Result<Unit> =
        carrito.quitarProductoDeCarrito(
            proveedorNombre = proveedorNombre,
            productoId = productoId,
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam,
            proveedorId = proveedorId
        )

    /**
     * Purga única de borradores huérfanos: documentos del carrito cuyo proveedor
     * ya no existe en el catálogo.
     * Lee el catálogo fresco del servidor para jamás borrar el carrito de un
     * proveedor recién creado en otra terminal. Retorna los nombres purgados
     * para limpiar también la memoria local. El grupo Sin Proveedor se conserva.
     */
    suspend fun purgarCarritosHuerfanos(
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<List<String>> =
        carrito.purgarCarritosHuerfanos(
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam
        )

    /**
     * Pasa todo el borrador sin proveedor al carrito de un proveedor real en
     * una sola transacción atómica. Ver [CarritoReposicionDatos.moverCarritoProveedor].
     */
    suspend fun moverCarritoProveedor(
        origenNombre: String,
        destinoId: String,
        destinoNombre: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        usuarioId: String = "",
        usuarioNombre: String = "",
        esperado: Map<String, Int>? = null
    ): Result<Unit> =
        carrito.moverCarritoProveedor(
            origenNombre = origenNombre,
            destinoId = destinoId,
            destinoNombre = destinoNombre,
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam,
            usuarioId = usuarioId,
            usuarioNombre = usuarioNombre,
            esperado = esperado
        )

    suspend fun eliminarCarritoProveedor(
        proveedorNombre: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        proveedorId: String? = null,
        snapshotEsperado: Map<String, Int>? = null
    ): Result<Unit> =
        carrito.eliminarCarritoProveedor(
            proveedorNombre = proveedorNombre,
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam,
            proveedorId = proveedorId,
            snapshotEsperado = snapshotEsperado
        )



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
    ): Flow<PaginaPedidos> =
        lectura.observarPedidosAbiertos(limite, onErrorEscucha)

    fun observarHistorial(
        limite: Long = 50,
        onErrorEscucha: ((String) -> Unit)? = null
    ): Flow<PaginaPedidos> =
        lectura.observarHistorial(limite, onErrorEscucha)

    /**
     * Búsqueda viva de pedidos en el historial por N° de orden, proveedor, RUC
     * o comprobante/factura (R1, R8, R19).
     * Combina consultas prefijo acotadas a [limite] (por defecto 50) con las
     * órdenes recientes para el comprobante anidado en recepciones[].
     */
    fun observarBusquedaHistorial(
        query: String,
        limite: Long = 50,
        onErrorEscucha: ((String) -> Unit)? = null
    ): Flow<List<PedidoCompra>> =
        lectura.observarBusquedaHistorial(query, limite, onErrorEscucha)

    suspend fun cargarTramoHistorial(
        anio: Int,
        mes0: Int,
        cursor: CursorPedidos? = null,
        limite: Long = 50
    ): Result<TramoHistorial> =
        lectura.cargarTramoHistorial(anio, mes0, cursor, limite)

    /**
     * Total de pedidos del mes en el servidor (conteo, 0 documentos).
     * Se pide una sola vez por mes; si falla, la pantalla muestra sin total.
     */
    suspend fun contarHistorialDelMes(anio: Int, mes0: Int): Result<Int> =
        lectura.contarHistorialDelMes(anio, mes0)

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
    suspend fun backfillFechasEmisionMs(lotePagina: Long = 100, paginasMax: Int = 20): Result<ResultadoBackfill> =
        lectura.backfillFechasEmisionMs(lotePagina, paginasMax)

    /**
     * Helper único de consolidación de ítems en transacción (R4).
     * Lo usan enviarPedidoDesdeCarrito y los caminos que suman a la orden viva.
     * 1B: Idempotente por ticketId (si ya se procesó ese ticket, no vuelve a sumar).
     * 3.8: Usa el precio nuevo si vino > 0 y deja constancia del cambio de precio en la bitácora.
     */
    internal fun consolidarItemsEnTransaccion(
        tx: Transaction,
        docRef: DocumentReference,
        snap: DocumentSnapshot,
        nuevosItems: List<ItemPedidoCompra>,
        usuarioNombre: String,
        ticketId: String = ""
    ): PedidoCompra =
        escritura.consolidarItemsEnTransaccion(tx, docRef, snap, nuevosItems, usuarioNombre, ticketId)


    /**
     * LOTE 1 - 1A: Operación atómica indivisible para enviar pedido desde carrito.
     * En una sola transacción de Firestore:
     * 1. Lee el borrador vigente del carrito en Firestore.
     * 2. Si hay orden viva en camino, suma a ella (con ticketId para no duplicar, 1B, y precio nuevo 3.8).
     *    Si no, crea la nueva orden, candado de número de orden y puntero de orden viva.
     * 3. Borra el carrito del proveedor.
     * Todo ocurre en la misma transacción: éxito total o fallo total (cero borradores perdidos).
     */
    suspend fun enviarPedidoDesdeCarrito(
        proveedorId: String,
        proveedorNombre: String,
        proveedorRuc: String,
        proveedorTelefono: String,
        ticketId: String,
        usuarioNombre: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        sumarAOrdenExistente: Boolean = false,
        seleccionesUi: Map<String, SeleccionPresentacionCarrito> = emptyMap()
    ): Result<PedidoCompra> =
        escritura.enviarPedidoDesdeCarrito(
            proveedorId = proveedorId,
            proveedorNombre = proveedorNombre,
            proveedorRuc = proveedorRuc,
            proveedorTelefono = proveedorTelefono,
            ticketId = ticketId,
            usuarioNombre = usuarioNombre,
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam,
            sumarAOrdenExistente = sumarAOrdenExistente,
            seleccionesUi = seleccionesUi
        )

    /**
     * Extra 1A: Comprueba honestamente si el borrador del proveedor sigue existiendo en el servidor.
     * Nunca se afirma que el borrador está intacto sin comprobarlo.
     */
    suspend fun comprobarExisteCarrito(
        proveedorNombre: String,
        proveedorId: String? = null,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): ResultadoExisteCarrito =
        carrito.comprobarExisteCarrito(
            proveedorNombre = proveedorNombre,
            proveedorId = proveedorId,
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam
        )

    /**
     * Cierra una orden con ajuste (cuando el proveedor quebró stock y no traerá el saldo).
     * Transaccional: relee el estado real antes de escribir para no pisar cambios concurrentes.
     */
    suspend fun cerrarOrdenConAjuste(
        pedidoId: String,
        motivo: String = "Quiebre de stock en proveedor",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<Unit> =
        escritura.cerrarOrdenConAjuste(pedidoId, motivo, farmaciaIdParam, sucursalIdParam)

    /**
     * Índice de lotes EXISTENTES para los productos de una orden (lectura puntual al abrir
     * la recepción). Llave = número de lote en mayúsculas. Retorna Result:
     * el flujo de recepción continúa normal pero informa con veracidad si la lectura falló.
     */
    suspend fun cargarIndiceLotesDeProductos(productoIds: List<String>): Result<Map<String, List<LoteExistenteVista>>> =
        lectura.cargarIndiceLotesDeProductos(productoIds)

    suspend fun cancelarPedido(
        pedidoId: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        usuarioNombre: String = ""
    ): Result<Unit> =
        escritura.cancelarPedido(pedidoId, farmaciaIdParam, sucursalIdParam, usuarioNombre)

    suspend fun leerPedidoAbierto(pedidoId: String): Result<PedidoCompra?> =
        lectura.leerPedidoAbierto(pedidoId)

    suspend fun actualizarPresenciaRecepcion(
        farmaciaId: String,
        sucursalId: String,
        pedidoId: String,
        identificador: String,
        tiempoMs: Long,
        ttlMs: Long = 120_000L
    ): Result<PresenciaResultado> =
        escritura.actualizarPresenciaRecepcion(
            farmaciaId = farmaciaId,
            sucursalId = sucursalId,
            pedidoId = pedidoId,
            identificador = identificador,
            tiempoMs = tiempoMs,
            ttlMs = ttlMs
        )

    suspend fun limpiarPresenciaRecepcionCondicional(
        farmaciaId: String,
        sucursalId: String,
        pedidoId: String,
        identificador: String
    ): Result<Unit> =
        escritura.limpiarPresenciaRecepcionCondicional(
            farmaciaId = farmaciaId,
            sucursalId = sucursalId,
            pedidoId = pedidoId,
            identificador = identificador
        )

}
