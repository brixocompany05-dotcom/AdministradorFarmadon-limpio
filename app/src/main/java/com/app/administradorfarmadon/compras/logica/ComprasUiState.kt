package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.*
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.inventario.compartido.modelo.DocumentoConError
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.text.SimpleDateFormat
import java.util.*

// Compatibilidad de tipos delegada a com.app.administradorfarmadon.compras.modelo (R6)
typealias ItemPedidoCompra = com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
typealias PedidoProveedor = com.app.administradorfarmadon.compras.modelo.PedidoProveedor
typealias ProductoEnCamino = com.app.administradorfarmadon.compras.modelo.ProductoEnCamino
typealias LineaAnulacionVista = com.app.administradorfarmadon.compras.modelo.LineaAnulacionVista

data class ComprasUiState(
    val tabSeleccionada: String = "REPOSICION",
    val subTabProveedor: String = "RESUMEN",
    val todosLosProductos: List<PharmProduct> = emptyList(),
    val proveedores: List<Proveedor> = emptyList(),
    val facturas: List<FacturaCompra> = emptyList(),
    val documentosFacturaConError: List<DocumentoConError> = emptyList(),
    val metodosPago: List<InstanciaPago> = emptyList(),
    val pedidosGuardados: List<PedidoCompra> = emptyList(),
    val pedidosPorProveedor: Map<String, Map<String, Int>> = emptyMap(),
    /** Quién aportó cada unidad del carrito (producto → usuario → cantidad). */
    val contribuidoresCarrito: Map<String, Map<String, Map<String, AporteCarrito>>> = emptyMap(),
    val mostrarDialogoRecepcion: Boolean = false,
    val pedidoParaRecepcionar: PedidoCompra? = null,
    val facturaRecepcionExistente: FacturaCompra? = null,
    val procesandoRecepcion: Boolean = false,
    val cargandoIndiceRecepcion: Boolean = false,
    val indiceLotesOrden: Map<String, List<LoteExistenteVista>> = emptyMap(),
    /** Identificador único de la sesión de recepción (creado al abrir formulario, 1C). */
    val idRecepcionActiva: String = "",
    /** Sede capturada al abrir el diálogo de recepción (blindaje R1 / 1F). */
    val sucursalRecepcionActiva: String = "",
    val farmaciaRecepcionActiva: String = "",
    val productoPendienteConfirmar: PharmProduct? = null,
    val cantidadExtraPropuesta: Int = 0,
    val proveedorSeleccionadoId: String? = null,
    val facturaSeleccionadaId: String? = null,
    val filtroEstadoFactura: String = "TODAS",
    val busquedaQuery: String = "",
    val cargando: Boolean = true,
    val guardandoProveedor: Boolean = false,
    val eliminandoProveedor: Boolean = false,
    /** Error REAL del guardado de proveedor, mostrado DENTRO del diálogo (R3: el bloqueo
     *  se ve donde ocurre; el snackbar quedaría tapado por el diálogo). */
    val errorGuardadoProveedor: String? = null,
    /** Error REAL de la anulación, visible DENTRO del panel (el snackbar queda tapado). */
    val errorAnulacion: String? = null,
    /** Error REAL de la nota de crédito, visible DENTRO del diálogo (el snackbar queda tapado). */
    val errorNotaCredito: String? = null,
    /** Error REAL al asentar recepción, visible DENTRO del panel
     *  (el snackbar quedaría tapado por el diálogo a pantalla ancha). */
    val errorRecepcion: String? = null,
    /** Error REAL al cargar índice de lotes existentes al abrir recepción. */
    val errorIndiceLotes: String? = null,
    val procesandoPago: Boolean = false,
    val enviandoPedido: Boolean = false,
    val anexandoFactura: Boolean = false,
    /** Error REAL al anexar el papel tardío; vive en el diálogo (no se pierde lo escrito). */
    val errorAnexarFactura: String? = null,
    val mostrarDialogoProveedor: Boolean = false,
    val proveedorEditando: Proveedor? = null,
    val mostrarDialogoAbono: Boolean = false,
    val facturaParaAbonarId: String? = null,
    val mostrarDialogoProrroga: Boolean = false,
    val facturaParaProrrogaId: String? = null,
    val procesandoProrroga: Boolean = false,
    // ── NOTA DE CRÉDITO / AJUSTE DE FACTURA (el papel se reduce con documento) ──
    val mostrarDialogoNotaCredito: Boolean = false,
    val facturaParaNotaCreditoId: String? = null,
    val procesandoNotaCredito: Boolean = false,
    // ── DIÁLOGO ANULAR FACTURA (plan Anular Factura: papel + producto + plata juntos) ──
    val mostrarDialogoAnulacion: Boolean = false,
    val facturaParaAnular: FacturaCompra? = null,
    val procesandoAnulacion: Boolean = false,
    val cargandoLineasAnulacion: Boolean = false,
    val lineasAnulacion: List<LineaAnulacionVista> = emptyList(),
    val mensajeExito: String? = null,
    val mensajeError: String? = null,
    /** Aviso neutro (ni éxito ni error): explica cierres por cambios de otra terminal. */
    val mensajeInfo: String? = null,
    val errorEscucha: String? = null,
    /** Una sola verdad de cierre: nombre del proveedor cuya orden se guardó con ÉXITO.
     *  La pantalla lo consume y cierra el detalle SOLO entonces (jamás al fallar). */
    val envioExitosoProveedor: String? = null,
    /** Unidades de la orden celebrada (acompañan al evento, se consumen juntas). */
    val unidadesExitoEnvio: Int = 0,
    val envioExitosoNumeroOrden: String? = null,
    val envioExitosoEstado: String? = null,
    /** Error modal de envío (M1): reintento con ticket ya procesado y borrador con unidades pendientes. */
    val dialogoErrorEnvio: String? = null,
    /** Proveedores con operaciones de carrito pendientes en cola o en vuelo (Fase 4). */
    val proveedoresConTrabajoPendiente: Set<String> = emptySet()
) {
    val totalProductosCatalogo: Int get() = todosLosProductos.size
    val totalProveedores: Int get() = proveedores.size

    val totalProductosPorAgotarse: Int
        get() = todosLosProductos.count { (it.minStock > 0 && it.stock <= it.minStock) || it.stock <= 0 }

    val pedidosEnCaminoCount: Int
        get() = pedidosGuardados.count { it.estado == "ENVIADO" || it.estado == "ENTREGA_PARCIAL" }

    val pedidosHistorialCount: Int
        get() = pedidosGuardados.count { MaquinaEstadosPedido.perteneceAHistorial(it.estado) }

    // ── 3. CUENTAS POR PAGAR (100% FINANCIERO) ──
    // "Hoy" según hora del servidor: las alertas de vencimiento jamás dependen del reloj del celular.
    private val hoy: Calendar get() = Calendar.getInstance().apply {
        timeInMillis = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private val sdfFecha: SimpleDateFormat get() = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    fun esFacturaVencida(factura: FacturaCompra): Boolean {
        if (factura.esTotalmentePagada) return false
        if (factura.fechaVencimientoPago.isBlank()) return false
        return try {
            val fechaVenc = sdfFecha.parse(factura.fechaVencimientoPago) ?: return true
            fechaVenc.before(hoy.time)
        } catch (e: Exception) {
            true
        }
    }

    val facturasPendientes: List<FacturaCompra>
        get() = facturas.filter { !it.esAnulada && !it.esTotalmentePagada }

    val facturasVencidas: List<FacturaCompra>
        get() = facturasPendientes.filter { esFacturaVencida(it) }

    val facturasPagadas: List<FacturaCompra>
        get() = facturas.filter { it.esTotalmentePagada }

    val facturaSeleccionada: FacturaCompra?
        get() = if (facturaSeleccionadaId.isNullOrBlank()) null else facturas.find { it.id == facturaSeleccionadaId }

    val facturasFiltradas: List<FacturaCompra>
        get() {
            val base = when (filtroEstadoFactura) {
                "PENDIENTES" -> facturasPendientes
                "VENCIDAS" -> facturasVencidas
                "PAGADAS" -> facturasPagadas
                else -> facturas
            }
            if (busquedaQuery.isBlank()) return base
            return base.filter {
                it.numeroFactura.contains(busquedaQuery, ignoreCase = true) ||
                        it.proveedorNombre.contains(busquedaQuery, ignoreCase = true) ||
                        it.rucProveedor.contains(busquedaQuery)
            }
        }
}
