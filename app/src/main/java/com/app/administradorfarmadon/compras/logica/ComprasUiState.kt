package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compartido.demanda.modelo.DemandaPerdidaItem
import com.app.administradorfarmadon.compras.modelo.*
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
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

/**
 * Paso de la ventana viva de "En camino". Cada "Ver 50 más" suma este bloque
 * a la escucha de órdenes abiertas (F1: un solo número en un solo lugar).
 */
const val PASO_VENTANA_ABIERTOS: Int = 50

data class ComprasUiState(
    val tabSeleccionada: String = "REPOSICION",
    val todosLosProductos: List<PharmProduct> = emptyList(),
    /**
     * El catálogo base (todosLosProductos) todavía no tiene respuesta del servidor.
     * Solo cuando esta carga termina se puede decir "sin productos" o "vacío": antes
     * de eso la pantalla muestra su tarjeta con esqueleto, nunca un vacío falso (R3).
     */
    val catalogoCargando: Boolean = true,
    /**
     * Causa real del último fallo al cargar el catálogo base. Es la única fuente
     * de verdad de ese error: el panel izquierdo no atribuye fallos de otras
     * escuchas (proveedores, pedidos) a la carga del catálogo (R3, R19).
     */
    val catalogoError: String? = null,
    val proveedores: List<Proveedor> = emptyList(),
    val facturas: List<FacturaCompra> = emptyList(),
    val documentosFacturaConError: List<DocumentoConError> = emptyList(),
    val metodosPago: List<InstanciaPago> = emptyList(),
    /** De observarPedidosAbiertos(): ENVIADO, ENTREGA_PARCIAL. */
    val pedidosAbiertos: List<PedidoCompra> = emptyList(),
    val pedidosAbiertosCargando: Boolean = true,
    val pedidosAbiertosError: String? = null,
    /** Cuántas órdenes abiertas se piden al servidor (crece de 50 en 50 con "Ver 50 más"). */
    val abiertosLimite: Int = PASO_VENTANA_ABIERTOS,
    /** El servidor confirmó que hay más órdenes abiertas que las ya cargadas. */
    val abiertosHayMas: Boolean = false,
    /** Se pidió ampliar la ventana y la respuesta del servidor todavía no llega. */
    val cargandoMasAbiertos: Boolean = false,
    /** Causa real del último fallo al ampliar la ventana (se muestra al pie del panel). */
    val errorMasAbiertos: String? = null,
    /** De observarHistorial(): RECIBIDO, CANCELADO, COMPLETADA_AJUSTE, DESCONOCIDO. */
    val historialPedidos: List<PedidoCompra> = emptyList(),
    val historialCargando: Boolean = true,
    val historialError: String? = null,
    /** Mes completo traído del servidor en la última elección (siempre fresco). */
    val pedidosMesServidor: List<PedidoCompra> = emptyList(),
    /** Punto donde quedó la carga del mes (tramos de 50): null = mes completo o sin empezar. */
    val cursorHistorialMes: CursorPedidos? = null,
    /** El servidor confirmó más tramos del mes. Solo así aparece VER MÁS. */
    val historialMesHayMas: Boolean = false,
    /** Total del mes contado en el servidor. null = aún no se sabe, no se inventa. */
    val totalHistorialMes: Int? = null,
    /** Mes al que pertenecen los tramos cargados (para no mezclar meses). */
    val anioHistorialMes: Int? = null,
    val mesHistorialMes: Int? = null,
    /** Carga de un tramo más en curso (VER MÁS deshabilitado mientras tanto). */
    val cargandoMasHistorial: Boolean = false,
    /** Error REAL del último tramo: causa real + reintento, sin borrar lo cargado. */
    val errorMasHistorial: String? = null,
    /** Hora del servidor en que el mes elegido respondió. null = el mes elegido
     *  aún no está confirmado por el servidor (no se muestra "Consultado"). */
    val horaConsultaMesMs: Long? = null,
    /** Límite de la primera página viva (fijo; el mes se trae completo aparte).
     *  Decisión del dueño: en "TODOS" se muestran primero los 50 más recientes. */
    val limitePedidos: Int = 50,
    val cargandoMesPedidos: Boolean = false,
    val errorPedidosMes: String? = null,
    /** Búsqueda viva en todo el historial por número de orden o proveedor (R1, R8, R19). */
    val busquedaHistorialQuery: String = "",
    val busquedaHistorialResultados: List<PedidoCompra> = emptyList(),
    val busquedaHistorialCargando: Boolean = false,
    val busquedaHistorialError: String? = null,
    /** Carga/error propios del listener de facturas (no globales): Cuentas por Pagar no confunde
     *  "proveedores ya llegó" con "facturas listo", ni un error de otro módulo con vacío. */
    val facturasCargando: Boolean = true,
    val facturasError: String? = null,
    /** Búsqueda puntual por N° exacto fuera de la ventana reciente (de a poco, con tope). */
    val facturasBusquedaExacta: List<FacturaCompra> = emptyList(),
    val buscandoFacturaExacta: Boolean = false,
    val errorBusquedaFacturaExacta: String? = null,
    val pedidosPorProveedor: Map<String, Map<String, Int>> = emptyMap(),
    /** Presentación elegida por producto y proveedor; el stock siempre vive en unidad física. */
    val presentacionesCarrito: Map<String, Map<String, SeleccionPresentacionCarrito>> = emptyMap(),
    /** Quién aportó cada unidad del carrito (producto → usuario → cantidad). */
    val contribuidoresCarrito: Map<String, Map<String, Map<String, AporteCarrito>>> = emptyMap(),
    val simboloMoneda: String = "",
    val sucursalNombre: String = "",
    /** País ISO tal cual lo trae la sesión; vacío = no se pudo leer. El legado sin país lo decide ConfigNacional (R25). */
    val paisIso: String = "",
    val procesandoSaldoAFavor: Boolean = false,
    val errorAbono: String? = null,
    val mostrarRecepcionMercaderia: Boolean = false,
    val mostrarAvisoOrdenCerrada: Boolean = false,
    val mostrarAvisoOrdenActualizada: Boolean = false,
    val pedidoParaRecepcionarId: String? = null,
    val facturaRecepcionExistenteId: String? = null,
    val nuevoProductoParaRecepcion: PharmProduct? = null,
    val procesandoRecepcion: Boolean = false,
    val cargandoIndiceRecepcion: Boolean = false,
    val indiceLotesOrden: Map<String, List<LoteExistenteVista>> = emptyMap(),
    val categoriasProducto: List<CategoriaProducto> = emptyList(),
    /** Identificador único de la sesión de recepción (creado al abrir formulario, 1C). */
    val idRecepcionActiva: String = "",
    /** Sede capturada al abrir la pantalla de recepción (blindaje R1 / 1F). */
    val sucursalRecepcionActiva: String = "",
    val farmaciaRecepcionActiva: String = "",
    val proveedorSeleccionadoId: String? = null,
    val facturaSeleccionadaId: String? = null,
    /** Proveedor desde cuyo historial se abrió la factura; sostiene el regreso exacto (R18, R32). */
    val facturaOrigenProveedorId: String? = null,
    /** Pestaña one-shot que la ficha del proveedor debe abrir al regresar (p. ej. HISTORIAL). */
    val subpestanaProveedorSolicitada: String? = null,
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
    val proveedorEditandoId: String? = null,
    /** Foto FIEL de la ficha tal como se abrió el formulario: base del guardado parcial (R26). */
    val proveedorEditandoOriginal: Proveedor? = null,
    val mostrarDialogoAbono: Boolean = false,
    val facturaParaAbonarId: String? = null,
    val mostrarDialogoProrroga: Boolean = false,
    val facturaParaProrrogaId: String? = null,
    val procesandoProrroga: Boolean = false,
    /** Error REAL al prorrogar vencimiento; desacoplado del bus genérico mensajeError (R19). */
    val errorProrroga: String? = null,
    // ── NOTA DE CRÉDITO / AJUSTE DE FACTURA (el papel se reduce con documento) ──
    val mostrarDialogoNotaCredito: Boolean = false,
    val facturaParaNotaCreditoId: String? = null,
    val procesandoNotaCredito: Boolean = false,
    // ── DIÁLOGO ANULAR FACTURA (plan Anular Factura: papel + producto + plata juntos) ──
    val mostrarDialogoAnulacion: Boolean = false,
    val facturaParaAnularId: String? = null,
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
    val proveedoresConTrabajoPendiente: Set<String> = emptySet(),
    /** Demanda perdida anotada desde POS pendiente de revisión en Reposición (R1, R7). */
    val demandaPerdidaPendiente: List<DemandaPerdidaItem> = emptyList(),
    val demandaPerdidaError: String? = null,
    val procesandoDemandaId: String? = null,
    val demandaPendienteCreacion: DemandaPerdidaItem? = null
) {
    val totalProductosCatalogo: Int get() = todosLosProductos.size
    val totalProveedores: Int get() = proveedores.size

    /**
     * Proveedor en edición resuelto reactivamente contra la lista viva de proveedores (SSOT / R25).
     * Evita conservar un snapshot congelado en memoria y garantiza sincronización automática
     * ante cambios concurrentes o actualizaciones en tiempo real.
     */
    val proveedorEditando: Proveedor?
        get() = if (proveedorEditandoId.isNullOrBlank()) null else proveedores.find { it.id == proveedorEditandoId }

    /**
     * Pedido de compra en proceso de recepción física resuelto reactivamente contra la lista viva
     * de pedidos abiertos (SSOT / R25). Garantiza que si otra terminal actualiza la orden, el diálogo
     * de recepción observe la versión más reciente en tiempo real.
     */
    val pedidoParaRecepcionar: PedidoCompra?
        get() = if (pedidoParaRecepcionarId.isNullOrBlank()) null else pedidosAbiertos.find { it.id == pedidoParaRecepcionarId }

    /**
     * Factura comercial previa vinculada a la recepción resuelta reactivamente contra la lista viva
     * de facturas registradas (SSOT / R25). Previene conservar copias desactualizadas en memoria.
     */
    val facturaRecepcionExistente: FacturaCompra?
        get() = if (facturaRecepcionExistenteId.isNullOrBlank()) null else facturas.find { it.id == facturaRecepcionExistenteId }

    val totalProductosPorAgotarse: Int
        get() = todosLosProductos.count { (it.minStock > 0 && it.stock <= it.minStock) || it.stock <= 0 }

    val pedidosEnCaminoCount: Int
        get() = pedidosAbiertos.size

    val pedidosHistorialCount: Int
        get() = historialPedidos.size

    /** Historial visible: ventana viva del historial + el mes servido.
     *  Sin duplicados y con la versión viva primero (reemplaza la foto vieja). */
    val pedidosHistorialTotal: List<PedidoCompra>
        get() = (historialPedidos + pedidosMesServidor).distinctBy { it.id }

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
        get() = facturas.filter { !it.esAnulada && (!it.esTotalmentePagada || it.esSinTotalFijo) }

    val facturasVencidas: List<FacturaCompra>
        get() = facturasPendientes.filter { esFacturaVencida(it) }

    val facturasPagadas: List<FacturaCompra>
        get() = facturas.filter { it.esTotalmentePagada && !it.esSinTotalFijo }

    val facturaSeleccionada: FacturaCompra?
        get() = if (facturaSeleccionadaId.isNullOrBlank()) null else facturas.find { it.id == facturaSeleccionadaId }

    /** Proyección reactiva de la factura a anular (SSOT / R25: no guarda copia paralela). */
    val facturaParaAnular: FacturaCompra?
        get() = if (facturaParaAnularId.isNullOrBlank()) null else facturas.find { it.id == facturaParaAnularId }

    val facturaParaAbonar: FacturaCompra?
        get() = if (facturaParaAbonarId.isNullOrBlank()) null else facturas.find { it.id == facturaParaAbonarId }

    val facturaParaProrroga: FacturaCompra?
        get() = if (facturaParaProrrogaId.isNullOrBlank()) null else facturas.find { it.id == facturaParaProrrogaId }

    val facturaParaNotaCredito: FacturaCompra?
        get() = if (facturaParaNotaCreditoId.isNullOrBlank()) null else facturas.find { it.id == facturaParaNotaCreditoId }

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

fun ComprasUiState.consumirEnvioExitoso(): ComprasUiState = copy(
    envioExitosoProveedor = null,
    unidadesExitoEnvio = 0,
    envioExitosoNumeroOrden = null,
    envioExitosoEstado = null
)

