package com.app.administradorfarmadon.compras.logica

import android.util.Log
import androidx.compose.foundation.lazy.LazyListState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.demanda.datos.DemandaPerdidaRepository
import com.app.administradorfarmadon.compartido.demanda.modelo.DemandaPerdidaItem
import com.app.administradorfarmadon.compartido.demanda.modelo.EstadoDemandaPerdida
import com.app.administradorfarmadon.compras.casos.*
import com.app.administradorfarmadon.compras.casos.AplicarDescartarFaltantesPedido
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.datos.PedidoCompra
import com.app.administradorfarmadon.compras.datos.PedidoCompraRepository
import com.app.administradorfarmadon.compras.logica.coordinadores.*
import com.app.administradorfarmadon.compras.modelo.PedidoProveedor
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository

import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.logica.ProductosCreadosRecientes
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PresentacionResumen
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel principal del módulo de Compras (R4, R5, R5.1).
 *
 * Actúa como fachada y orquestador entre la interfaz Compose y los coordinadores especializados:
 * - [SincronizacionComprasCoordinador]: Escuchas en tiempo real y contexto de sucursales.
 * - [ReposicionCarritoGestor]: Concurrencia y optimismo del carrito de reposición.
 * - [GestionPedidosCoordinador]: Ciclo de vida y emisión atómica de órdenes.
 * - [RecepcionMercaderiaCoordinador]: Asentamiento de recepciones físicas y anexo de facturas.
 * - [CuentasFacturasCoordinador]: Operaciones financieras de facturas, abonos, prórrogas y anulación.
 * - [GestionProveedoresCoordinador]: Mantenimiento de proveedores, catálogo y escucha viva quirúrgica.
 * - [SaldoProveedorCoordinador]: Gestión de créditos a favor de proveedores.
 * - [HistorialPedidosCoordinador]: Paginación con cursor y consultas de historial.
 */
class ComprasViewModel @JvmOverloads constructor(
    private val proveedorRepository: ProveedorRepository = ProveedorRepository(),
    private val facturaRepository: FacturaCompraRepository = FacturaCompraRepository(),
    private val inventarioRepository: InventarioFirestoreRepository = InventarioFirestoreRepository(),
    private val pedidoCompraRepository: PedidoCompraRepository = PedidoCompraRepository(),

    private val metodosPagoRepository: MetodosPagoRepository = MetodosPagoRepository(),
    private val aplicarAbono: AplicarAbonoFactura = AplicarAbonoFactura(),
    private val aplicarAnulacionAbono: AplicarAnulacionAbonoFactura = AplicarAnulacionAbonoFactura(),
    private val aplicarNotaCredito: AplicarNotaCreditoFactura = AplicarNotaCreditoFactura(),
    private val aplicarAnulacion: AplicarAnulacionFactura = AplicarAnulacionFactura(),
    private val aplicarRecepcion: AplicarRecepcionPedido = AplicarRecepcionPedido(),
    private val aplicarDescartarFaltantes: AplicarDescartarFaltantesPedido = AplicarDescartarFaltantesPedido(),
    private val aplicarAnexar: AplicarAnexarFactura = AplicarAnexarFactura(),
    private val aplicarProrroga: AplicarProrrogaVencimiento = AplicarProrrogaVencimiento(),
    private val aplicarSaldoProveedor: AplicarSaldoProveedor = AplicarSaldoProveedor(),
    private val demandaPerdidaRepository: DemandaPerdidaRepository = DemandaPerdidaRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "ComprasViewModel"
    }

    private val _uiState = MutableStateFlow(
        ComprasUiState(
            simboloMoneda = SessionManager.monedaSimboloEfectivo,
            sucursalNombre = SessionManager.sucursalNombre,
            paisIso = SessionManager.paisIso
        )
    )
    val uiState: StateFlow<ComprasUiState> = _uiState.asStateFlow()

    // Scroll de cada pestaña vive en el ViewModel (actividad): no salta al navegar entre módulos.
    val listaReposicion = LazyListState()
    val listaProveedores = LazyListState()
    val listaCuentas = LazyListState()

    private val generacionContexto = AtomicInteger(1)
    val generacionContextoActual: Int get() = generacionContexto.get()

    val esUsuarioAutorizadoPlata: Boolean
        get() = com.app.administradorfarmadon.compartido.logica.PuertaDueno.puedeOperarDinero(SessionManager.rol)

    private val ordenLock = AccionesOrdenLock()

    // Coordinadores especializados
    private val carritoGestor = ReposicionCarritoGestor(
        uiState = _uiState,
        scope = viewModelScope,
        generacionContexto = generacionContexto,
        pedidoCompraRepository = pedidoCompraRepository,
        onMarcarErrorEscucha = { sincronizacionCoordinador.marcarErrorEscucha(it) }
    )

    private val pedidosCoordinador = GestionPedidosCoordinador(
        uiState = _uiState,
        scope = viewModelScope,
        generacionContexto = generacionContexto,
        ordenLock = ordenLock,
        pedidoCompraRepository = pedidoCompraRepository,
        inventarioRepository = inventarioRepository,
        carritoGestor = carritoGestor,
        aplicarDescartarFaltantes = aplicarDescartarFaltantes
    )

    private val recepcionCoordinador = RecepcionMercaderiaCoordinador(
        uiState = _uiState,
        scope = viewModelScope,
        generacionContexto = generacionContexto,
        ordenLock = ordenLock,
        pedidoCompraRepository = pedidoCompraRepository,
        aplicarRecepcion = aplicarRecepcion,
        aplicarAnexar = aplicarAnexar
    )

    private val cuentasCoordinador = CuentasFacturasCoordinador(
        uiState = _uiState,
        scope = viewModelScope,
        generacionContexto = generacionContexto,
        inventarioRepository = inventarioRepository,
        aplicarAbono = aplicarAbono,
        aplicarAnulacionAbono = aplicarAnulacionAbono,
        aplicarNotaCredito = aplicarNotaCredito,
        aplicarAnulacion = aplicarAnulacion,
        aplicarProrroga = aplicarProrroga
    )

    private val proveedoresCoordinador: GestionProveedoresCoordinador = GestionProveedoresCoordinador(
        uiState = _uiState,
        scope = viewModelScope,
        generacionContexto = generacionContexto,
        proveedorRepository = proveedorRepository,
        inventarioRepository = inventarioRepository,
        carritoGestor = carritoGestor,
        onRecargarInventarioSilencioso = { sincronizacionCoordinador.recargarInventarioSilencioso() },
        onTraerCatalogoFresco = { sincronizacionCoordinador.traerCatalogoFresco() },
        onMarcarErrorEscucha = { sincronizacionCoordinador.marcarErrorEscucha(it) }
    )

    private val saldoCoordinador = SaldoProveedorCoordinador(
        uiState = _uiState,
        scope = viewModelScope,
        aplicarSaldoProveedor = aplicarSaldoProveedor
    )

    private val historialCoordinador = HistorialPedidosCoordinador(
        uiState = _uiState,
        scope = viewModelScope,
        generacionContexto = generacionContexto,
        pedidoCompraRepository = pedidoCompraRepository,
        onMarcarErrorEscucha = { sincronizacionCoordinador.marcarErrorEscucha(it) }
    )

    private val abiertosCoordinador = PedidosAbiertosCoordinador(
        uiState = _uiState,
        scope = viewModelScope,
        pedidoCompraRepository = pedidoCompraRepository,
        onMarcarErrorEscucha = { sincronizacionCoordinador.marcarErrorEscucha(it) }
    )

    private val sincronizacionCoordinador: SincronizacionComprasCoordinador = SincronizacionComprasCoordinador(
        uiState = _uiState,
        scope = viewModelScope,
        generacionContexto = generacionContexto,
        proveedorRepository = proveedorRepository,
        facturaRepository = facturaRepository,
        metodosPagoRepository = metodosPagoRepository,
        inventarioRepository = inventarioRepository,
        onCambioDeSucursal = ::reiniciarEscuchasPorCambioDeSucursal,
        onSuscribirAbiertos = { abiertosCoordinador.suscribirAbiertos() },
        onSuscribirHistorial = { historialCoordinador.suscribirHistorial() },
        onEjecutarBackfill = { historialCoordinador.ejecutarBackfillMantenimiento() },
        onIniciarCarritoCompartido = { carritoGestor.iniciarCarritoCompartido() },
        onReasegurarEscritoresCarrito = { carritoGestor.reasegurarTodosLosEscritores() },
        onEstablecerProveedorAbierto = { proveedoresCoordinador.establecerProveedorAbiertoReposicion(it) },
        getProveedorAbiertoActual = { proveedoresCoordinador.proveedorAbiertoActual },
        getEstaEscuchaProveedorAbiertoActiva = { proveedoresCoordinador.estaEscuchaProveedorAbiertoActiva }
    )

    init {
        sincronizacionCoordinador.observarCambiosDeSucursal()
        sincronizacionCoordinador.iniciarEscuchasTiempoReal()
        val jobCarrito = carritoGestor.iniciarCarritoCompartido()
        sincronizacionCoordinador.registrarEscuchaJob(jobCarrito)
        // Un producto creado en esta sesión no existe en la foto del catálogo.
        // Se suma en cuanto nace, aunque Compras se abra después de crearlo.
        viewModelScope.launch {
            ProductosCreadosRecientes.ids.collect { pendientes ->
                pendientes.forEach { id -> incorporarProductoNuevoAlCatalogo(id) }
            }
        }
    }

    private fun reiniciarEscuchasPorCambioDeSucursal() {
        val nuevaGen = generacionContexto.incrementAndGet()
        Log.d(TAG, "Reinicio de escuchas por cambio de sucursal. Nueva generación: $nuevaGen")
        val teniaRecepcionAbierta = _uiState.value.mostrarRecepcionMercaderia || _uiState.value.pedidoParaRecepcionar != null
        val opsPendientes = carritoGestor.contarOpsPendientes()

        sincronizacionCoordinador.limpiarPorCambioDeSucursal()
        carritoGestor.limpiarPorCambioDeSucursal()
        recepcionCoordinador.limpiarPorCambioDeSucursal()
        cuentasCoordinador.limpiarPorCambioDeSucursal()
        proveedoresCoordinador.limpiarPorCambioDeSucursal()
        saldoCoordinador.limpiarPorCambioDeSucursal()
        historialCoordinador.limpiarPorCambioDeSucursal()
        abiertosCoordinador.limpiarPorCambioDeSucursal()
        ordenLock.limpiar()

        _uiState.update {
            it.copy(
                proveedorSeleccionadoId = null,
                facturaSeleccionadaId = null,
                simboloMoneda = SessionManager.monedaSimboloEfectivo,
                sucursalNombre = SessionManager.sucursalNombre,
                paisIso = SessionManager.paisIso,
                proveedores = emptyList(),
                facturas = emptyList(),
                documentosFacturaConError = emptyList(),
                metodosPago = emptyList(),
                pedidosAbiertos = emptyList(),
                pedidosAbiertosCargando = true,
                pedidosAbiertosError = null,
                // La ventana de "En camino" vuelve a su tamaño base al cambiar de sede:
                // la escucha se recrea y no se arrastra el "Ver más" de la sede anterior.
                abiertosLimite = PASO_VENTANA_ABIERTOS,
                abiertosHayMas = false,
                cargandoMasAbiertos = false,
                errorMasAbiertos = null,
                historialPedidos = emptyList(),
                historialCargando = true,
                historialError = null,
                pedidosMesServidor = emptyList(),
                horaConsultaMesMs = null,
                demandaPerdidaPendiente = emptyList(),
                demandaPerdidaError = null,
                procesandoDemandaId = null,
                demandaPendienteCreacion = null,
                limitePedidos = 50,
                cargandoMesPedidos = false,
                errorPedidosMes = null,
                cursorHistorialMes = null,
                historialMesHayMas = false,
                totalHistorialMes = null,
                anioHistorialMes = null,
                mesHistorialMes = null,
                cargandoMasHistorial = false,
                errorMasHistorial = null,
                busquedaHistorialQuery = "",
                busquedaHistorialResultados = emptyList(),
                busquedaHistorialCargando = false,
                busquedaHistorialError = null,
                busquedaQuery = "",
                facturasCargando = true,
                facturasError = null,
                pedidosPorProveedor = emptyMap(),
                todosLosProductos = emptyList(),
                catalogoCargando = true,
                catalogoError = null,
                cargando = true,
                errorEscucha = null,
                mostrarRecepcionMercaderia = false,
                pedidoParaRecepcionarId = null,
                facturaRecepcionExistenteId = null,
                procesandoRecepcion = false,
                cargandoIndiceRecepcion = false,
                indiceLotesOrden = emptyMap(),
                idRecepcionActiva = "",
                sucursalRecepcionActiva = "",
                farmaciaRecepcionActiva = "",
                errorRecepcion = null,
                enviandoPedido = false,
                mostrarDialogoAnulacion = false,
                facturaParaAnularId = null,
                procesandoAnulacion = false,
                cargandoLineasAnulacion = false,
                lineasAnulacion = emptyList(),
                errorAnulacion = null,
                mostrarDialogoAbono = false,
                facturaParaAbonarId = null,
                procesandoPago = false,
                mostrarDialogoProrroga = false,
                facturaParaProrrogaId = null,
                procesandoProrroga = false,
                mostrarDialogoNotaCredito = false,
                facturaParaNotaCreditoId = null,
                procesandoNotaCredito = false,
                errorNotaCredito = null,
                mostrarDialogoProveedor = false,
                proveedorEditandoId = null,
                guardandoProveedor = false,
                eliminandoProveedor = false,
                errorGuardadoProveedor = null,
                errorAnexarFactura = null,
                errorIndiceLotes = null,
                anexandoFactura = false,
                envioExitosoProveedor = null,
                unidadesExitoEnvio = 0,
                envioExitosoNumeroOrden = null,
                envioExitosoEstado = null,
                dialogoErrorEnvio = null,
                mensajeExito = null,
                mensajeInfo = null,
                proveedoresConTrabajoPendiente = emptySet(),
                mensajeError = when {
                    teniaRecepcionAbierta -> "Cambiaste de sucursal; la recepción se invalidó."
                    opsPendientes > 0 -> "Cambiaste de sucursal. Se descartaron $opsPendientes cambios del carrito que no se confirmaron. Vuelve a la sede anterior para revisarlos."
                    else -> it.mensajeError
                }
            )
        }
        viewModelScope.launch {
            listaReposicion.scrollToItem(0)
            listaProveedores.scrollToItem(0)
            listaCuentas.scrollToItem(0)
        }
        sincronizacionCoordinador.iniciarEscuchasTiempoReal()
        val jobCarrito = carritoGestor.iniciarCarritoCompartido()
        sincronizacionCoordinador.registrarEscuchaJob(jobCarrito)
    }

    // ── NAVEGACIÓN Y PESTAÑAS ──

    /**
     * Cambia la pestaña principal del módulo (REPOSICION, PROVEEDORES, CUENTAS, HISTORIAL).
     * Activa o pausa las escuchas bajo demanda según corresponda (R8).
     *
     * @param tab Identificador de la pestaña de destino.
     */
    fun seleccionarTab(tab: String) {
        _uiState.update {
            it.copy(
                tabSeleccionada = tab,
                busquedaQuery = "",
                mensajeError = null,
                mostrarDialogoProveedor = false,
                proveedorEditandoId = null,
                proveedorEditandoOriginal = null,
                errorGuardadoProveedor = null
            )
        }
        if (tab == "HISTORIAL") {
            // El historial vive bajo demanda: su escucha arranca aquí, no con la app.
            sincronizacionCoordinador.registrarEscuchaJob(historialCoordinador.suscribirHistorial())
        } else {
            historialCoordinador.pausarHistorial()
        }
        if (tab == "REPOSICION" && _uiState.value.todosLosProductos.isEmpty()) {
            val farmaciaId = SessionManager.clienteIdGarantizado
            val sucursalId = SessionManager.sucursalIdEfectiva
            if (farmaciaId.isNotBlank() && sucursalId.isNotBlank()) {
                sincronizacionCoordinador.cargarInventarioInicial(farmaciaId, sucursalId)
            }
        }
    }

    // ── REPOSICIÓN Y CARRITO ──

    fun hayTrabajoPendiente(clave: String): Boolean = carritoGestor.hayTrabajoPendiente(clave)

    fun proveedoresConTrabajoPendiente(): Set<String> = carritoGestor.proveedoresConTrabajoPendiente()

    fun intentarPurgarHuerfanos(forzar: Boolean = false) = carritoGestor.intentarPurgarHuerfanos(forzar)

    fun reintentarSincronizacionCarrito(proveedorNombre: String? = null) = carritoGestor.reintentarSincronizacionCarrito(proveedorNombre)

    fun modificarCantidadProducto(producto: PharmProduct, delta: Int) =
        carritoGestor.modificarCantidadProducto(producto, delta)

    /**
     * Elige el empaque (Caja, Blíster, Unidad…) de una línea del carrito.
     * La cantidad se reinicia a 0 si la línea ya tenía unidades, para no
     * convertir una cantidad de cajas en blísters sin que la persona lo vea.
     */
    fun seleccionarPresentacionCarrito(
        proveedorClave: String,
        proveedorId: String,
        proveedorNombre: String,
        producto: PharmProduct,
        presentacion: PresentacionResumen
    ) = carritoGestor.seleccionarPresentacionCarrito(
        proveedorClave = proveedorClave,
        proveedorId = proveedorId,
        proveedorNombre = proveedorNombre,
        producto = producto,
        presentacion = presentacion
    )

    /** Prepara el borrador de reposición con los faltantes reales del catálogo. */
    fun prepararPedidoSugerido() = carritoGestor.prepararPedidoSugerido()

    /**
     * Ajusta una línea del carrito del proveedor abierto, aunque el producto no
     * pertenezca a su catálogo (pedido pasado desde Sin Proveedor).
     */
    fun modificarCantidadEnCarritoProveedor(claveProveedor: String, productoId: String, delta: Int) =
        carritoGestor.modificarCantidadEnCarritoProveedor(claveProveedor, productoId, delta)

    fun limpiarPedidoProveedor(proveedorNombre: String, borrarServidor: Boolean = true) =
        carritoGestor.limpiarPedidoProveedor(proveedorNombre, borrarServidor)

    /**
     * Quita del borrador un producto que ya no existe en el inventario.
     *
     * @param claveProveedor ID o nombre del proveedor dueño del borrador.
     * @param productoId Identificador del producto huérfano a retirar.
     */
    fun quitarProductoDelCarrito(claveProveedor: String, productoId: String) =
        carritoGestor.quitarProductoDelCarrito(claveProveedor, productoId)

    // ── GESTIÓN DE PEDIDOS / ÓRDENES ──

    fun confirmarPedidoEnviado(pedido: PedidoProveedor) = pedidosCoordinador.confirmarPedidoEnviado(pedido)

    fun cancelarPedidoEnviado(pedidoId: String, onResultado: ((Boolean, String) -> Unit)? = null) =
        pedidosCoordinador.cancelarPedidoEnviado(pedidoId, onResultado)

    fun cerrarOrdenConAjuste(
        pedidoId: String,
        motivo: String = "Quiebre de stock en proveedor",
        onResultado: ((Boolean, String) -> Unit)? = null
    ) = pedidosCoordinador.cerrarOrdenConAjuste(pedidoId, motivo, onResultado)



    fun consumirEnvioExitoso() = pedidosCoordinador.consumirEnvioExitoso()

    fun cerrarDialogoErrorEnvio() = pedidosCoordinador.cerrarDialogoErrorEnvio()

    // ── RECEPCIÓN DE MERCADERÍA ──

    fun abrirRecepcionMercaderia(pedido: PedidoCompra) = recepcionCoordinador.abrirRecepcionMercaderia(pedido)

    fun cerrarRecepcionMercaderia() = recepcionCoordinador.cerrarRecepcionMercaderia()

    fun descartarAvisoOrdenCerrada() {
        recepcionCoordinador.descartarAvisosOrden()
    }

    fun descartarAvisoOrdenActualizada() {
        recepcionCoordinador.descartarAvisosOrden()
    }

    fun actualizarRecepcion(pedidoId: String) {
        recepcionCoordinador.actualizarRecepcionConOrdenFresca(pedidoId)
    }

    fun asentarRecepcionPedido(
        pedidoId: String,
        numeroFactura: String,
        condicionPago: String,
        fechaVencimientoPago: String,
        fechaEmisionPapel: String = "",
        montoFactura: Double,
        montoPagado: Double,
        metodoPago: String = "",
        pagosRecepcion: List<PagoDetalle> = emptyList(),
        saldoAFavorUsado: Double = 0.0,
        itemsRecepcion: List<ItemRecepcionEntrega>,
        cerrarConAjuste: Boolean = false,
        notasActa: String = "",
        causaDiferencia: String = "",
        detalleDiferencia: String = "",
        faltantesDescartados: List<String> = emptyList()
    ) = recepcionCoordinador.asentarRecepcionPedido(
        pedidoId, numeroFactura, condicionPago, fechaVencimientoPago, fechaEmisionPapel,
        montoFactura, montoPagado, metodoPago, pagosRecepcion, saldoAFavorUsado,
        itemsRecepcion, cerrarConAjuste, notasActa, causaDiferencia, detalleDiferencia,
        faltantesDescartados
    )

    fun incorporarNuevoProductoARecepcion(productoId: String) {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank() || productoId.isBlank()) return
        viewModelScope.launch {
            try {
                val producto = inventarioRepository.leerFichaRecienEscrita(farmaciaId, sucursalId, productoId)
                if (producto != null && contextoDeSesionSigueSiendo(farmaciaId, sucursalId)) {
                    sincronizacionCoordinador.incorporarProductoRecienCreado(producto, farmaciaId, sucursalId)
                    _uiState.update { it.copy(nuevoProductoParaRecepcion = producto) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error incorporando producto recién creado a recepción: ${e.message}", e)
            }
        }
    }

    fun consumirNuevoProductoRecepcion() {
        _uiState.update { it.copy(nuevoProductoParaRecepcion = null) }
    }

    // ── DEMANDA PERDIDA (Mostrador POS → Reposición) ──

    /** Marca pendiente de creación de ficha para cerrarla al volver de Nuevo Producto. */
    fun prepararCreacionDesdeDemanda(item: DemandaPerdidaItem) {
        _uiState.update { it.copy(demandaPendienteCreacion = item) }
    }

    /**
     * Completa la demanda cuando la persona regresa tras crear la ficha en Inventario
     * e incorpora el nuevo producto al catálogo de Compras.
     */
    fun completarCreacionDesdeDemanda(productoId: String) {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val pendiente = _uiState.value.demandaPendienteCreacion
        if (productoId.isNotBlank() && farmaciaId.isNotBlank() && sucursalId.isNotBlank()) {
            viewModelScope.launch {
                try {
                    val producto = inventarioRepository.leerFichaRecienEscrita(farmaciaId, sucursalId, productoId)
                    if (producto != null && contextoDeSesionSigueSiendo(farmaciaId, sucursalId)) {
                        sincronizacionCoordinador.incorporarProductoRecienCreado(producto, farmaciaId, sucursalId)
                    }
                    if (pendiente != null) {
                        demandaPerdidaRepository.marcarEstado(
                            itemId = pendiente.id,
                            nuevoEstado = EstadoDemandaPerdida.ATENDIDA,
                            versionEsperada = pendiente.version
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo cerrar demanda tras crear producto: ${e.message}", e)
                } finally {
                    _uiState.update {
                        it.copy(
                            demandaPendienteCreacion = null,
                            mensajeExito = if (pendiente != null) "Producto creado para «${pendiente.nombreVisible}»." else it.mensajeExito
                        )
                    }
                }
            }
        } else {
            _uiState.update { it.copy(demandaPendienteCreacion = null) }
        }
    }

    /**
     * Suma el producto agotado al borrador del proveedor habitual (o Sin Proveedor)
     * y cierra la alerta de demanda perdida para no duplicar pedidos.
     */
    fun pedirDesdeDemandaPerdida(item: DemandaPerdidaItem) {
        if (_uiState.value.procesandoDemandaId != null) return
        val producto = _uiState.value.todosLosProductos.firstOrNull { it.id == item.productoId }
        if (producto == null) {
            _uiState.update { it.copy(mensajeError = "Este producto ya no está en el catálogo de esta sede.") }
            return
        }
        _uiState.update { it.copy(procesandoDemandaId = item.id, mensajeError = null) }
        viewModelScope.launch {
            try {
                modificarCantidadProducto(producto, 1)
                val res = demandaPerdidaRepository.marcarEstado(
                    itemId = item.id,
                    nuevoEstado = EstadoDemandaPerdida.ATENDIDA,
                    versionEsperada = item.version
                )
                res.onSuccess {
                    _uiState.update {
                        it.copy(
                            procesandoDemandaId = null,
                            mensajeExito = "Agregado al borrador de pedido: ${producto.name}"
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            procesandoDemandaId = null,
                            mensajeError = err.message ?: "Se agregó al borrador, pero no se pudo actualizar el aviso."
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (_uiState.value.procesandoDemandaId == item.id) {
                    _uiState.update { it.copy(procesandoDemandaId = null) }
                }
            }
        }
    }

    /** Descarta un faltante anotado en mostrador que la farmacia decide no pedir. */
    fun descartarDemandaPerdida(item: DemandaPerdidaItem) {
        if (_uiState.value.procesandoDemandaId != null) return
        _uiState.update { it.copy(procesandoDemandaId = item.id, mensajeError = null) }
        viewModelScope.launch {
            try {
                val res = demandaPerdidaRepository.marcarEstado(
                    itemId = item.id,
                    nuevoEstado = EstadoDemandaPerdida.DESCARTADA,
                    versionEsperada = item.version
                )
                res.onSuccess {
                    _uiState.update { it.copy(procesandoDemandaId = null) }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            procesandoDemandaId = null,
                            mensajeError = err.message ?: "No se pudo descartar la solicitud."
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (_uiState.value.procesandoDemandaId == item.id) {
                    _uiState.update { it.copy(procesandoDemandaId = null) }
                }
            }
        }
    }

    /**
     * Suma al catálogo de Compras un producto creado en esta sesión.
     *
     * Lee solo su ficha canónica: la transacción de creación ya la dejó en la
     * caché local, así que aparece al instante en «Vincular producto» y en
     * «Sin proveedor». Si la lectura falla, la próxima recarga completa lo
     * recupera; nunca se pinta un producto inventado ni a medias.
     */
    private fun incorporarProductoNuevoAlCatalogo(productoId: String) {
        val id = productoId.trim()
        if (id.isBlank()) return
        if (_uiState.value.todosLosProductos.any { it.id == id }) {
            ProductosCreadosRecientes.consumir(id)
            return
        }
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        viewModelScope.launch {
            try {
                val producto = inventarioRepository.leerFichaRecienEscrita(farmaciaId, sucursalId, id)
                if (producto == null) {
                    // La ficha no existe: no hay nada real que mostrar.
                    ProductosCreadosRecientes.consumir(id)
                    return@launch
                }
                if (!contextoDeSesionSigueSiendo(farmaciaId, sucursalId)) return@launch
                sincronizacionCoordinador.incorporarProductoRecienCreado(producto, farmaciaId, sucursalId)
                ProductosCreadosRecientes.consumir(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Se conserva pendiente: la próxima lectura o el próximo aviso lo retoma.
                Log.e(TAG, "No se pudo sumar el producto recién creado al catálogo: ${e.message}", e)
            }
        }
    }

    /** La lectura terminó en la misma farmacia y sede donde empezó (R1). */
    private fun contextoDeSesionSigueSiendo(farmaciaId: String, sucursalId: String): Boolean =
        farmaciaId == SessionManager.clienteIdGarantizado &&
            sucursalId == SessionManager.sucursalIdEfectiva

    fun anexarFacturaAOrden(
        pedidoId: String,
        numeroFactura: String,
        montoTotal: Double,
        condicionPago: String,
        fechaVencimientoPago: String = "",
        fechaEmisionPapel: String = "",
        metodoPago: String = "",
        numeroComprobantePago: String = "",
        causaDiferencia: String = ""
    ) = recepcionCoordinador.anexarFacturaAOrden(
        pedidoId, numeroFactura, montoTotal, condicionPago,
        fechaVencimientoPago, fechaEmisionPapel, metodoPago, numeroComprobantePago,
        causaDiferencia
    )

    fun descartarFaltantesPedido(
        pedidoId: String,
        productoIds: List<String>,
        onResultado: ((Boolean, String) -> Unit)? = null
    ) = pedidosCoordinador.descartarFaltantesPedido(pedidoId, productoIds, onResultado)

    // ── PROVEEDORES Y CATÁLOGO ──

    /**
     * Selecciona un proveedor para visualizar su ficha detallada, catálogo asociado o historial.
     *
     * @param proveedorId Identificador único del proveedor.
     */
    fun seleccionarProveedor(proveedorId: String) {
        proveedoresCoordinador.seleccionarProveedor(proveedorId)
    }

    /**
     * Limpia la selección de proveedor si este fue retirado o dado de baja de forma remota.
     */
    fun deseleccionarProveedorPorRetiroRemoto() {
        proveedoresCoordinador.deseleccionarProveedorPorRetiroRemoto()
    }

    fun establecerProveedorAbiertoReposicion(proveedorNombre: String?) =
        proveedoresCoordinador.establecerProveedorAbiertoReposicion(proveedorNombre)

    fun abrirDialogoCrearProveedor() = proveedoresCoordinador.abrirDialogoCrearProveedor()

    fun abrirDialogoEditarProveedor(proveedor: Proveedor) = proveedoresCoordinador.abrirDialogoEditarProveedor(proveedor)

    fun cerrarDialogoProveedor() = proveedoresCoordinador.cerrarDialogoProveedor()

    fun guardarProveedor(
        nombre: String,
        idFiscal: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double = 0.0
    ) = proveedoresCoordinador.guardarProveedor(nombre, idFiscal, contacto, telefono, email, direccion, montoMinimo)


    /**
     * Consulta padrones fiscales oficiales (DNI o RUC) para autocompletar fichas de proveedores (R8).
     *
     * @param tipo Tipo de documento fiscal ("DNI" o "RUC").
     * @param numero Número de identificación oficial.
     * @param onResultado Callback con nombre/razón social y dirección fiscal encontrada o nulls.
     */
    fun consultarDocumentoProveedor(
        tipo: String,
        numero: String,
        onResultado: (String?, String?) -> Unit
    ) = proveedoresCoordinador.consultarDocumentoProveedor(tipo, numero, onResultado)

    fun darDeBajaProveedor(
        proveedor: Proveedor,
        nuevoProveedor: Proveedor? = null,
        desvincularProductos: Boolean = false,
        onResult: (Boolean, String) -> Unit
    ) = proveedoresCoordinador.darDeBajaProveedor(proveedor, nuevoProveedor, desvincularProductos, onResult)

    /** Búsqueda del RUC con resultado completo para el alta guiada por RUC. */
    fun buscarRucProveedor(
        numero: String,
        onResultado: (com.app.administradorfarmadon.compartido.datos.ResultadoConsultaDoc) -> Unit
    ) = proveedoresCoordinador.buscarRucProveedor(numero, onResultado)

    fun reactivarProveedor(
        proveedor: Proveedor,
        onResult: (Boolean, String) -> Unit
    ) = proveedoresCoordinador.reactivarProveedor(proveedor, onResult)

    fun vincularProductoAProveedor(
        productoId: String,
        proveedor: Proveedor,
        cantidadAPedir: Int = 0,
        onResultado: ((Result<Unit>) -> Unit)? = null
    ) = proveedoresCoordinador.vincularProductoAProveedor(productoId, proveedor, cantidadAPedir, onResultado)

    /** Afiliación masiva: varios productos al mismo proveedor en una sola operación. */
    fun vincularProductosMasivo(
        productoIds: List<String>,
        proveedor: Proveedor,
        onResultado: ((Result<Unit>) -> Unit)? = null
    ) = proveedoresCoordinador.vincularProductosMasivo(productoIds, proveedor, onResultado)

    fun desvincularProductoDeProveedor(
        productoId: String,
        onResultado: ((Result<Unit>) -> Unit)? = null
    ) = proveedoresCoordinador.desvincularProductoDeProveedor(productoId, onResultado)

    /**
     * Pasa el pedido armado sin proveedor al proveedor elegido y, si se pidió,
     * guarda ese proveedor como habitual de los productos.
     */
    fun moverPedidoSinProveedorAProveedor(
        proveedor: Proveedor,
        guardarComoHabitual: Boolean,
        onResultado: ((Result<Unit>) -> Unit)? = null
    ) = proveedoresCoordinador.moverPedidoSinProveedorAProveedor(
        proveedor = proveedor,
        guardarComoHabitual = guardarComoHabitual,
        onResultado = onResultado
    )

    // ── CUENTAS POR PAGAR / FACTURAS ──

    /**
     * Selecciona una factura de compra para consultar su desglose, abonos o estado financiero.
     *
     * @param facturaId Identificador único de la factura.
     */
    fun seleccionarFactura(facturaId: String) {
        // Una selección manual en Facturas rompe el rastro de regreso al proveedor:
        // el botón de volver solo pertenece al recorrido que nació en su historial.
        if (_uiState.value.facturaOrigenProveedorId != null) {
            _uiState.update { it.copy(facturaOrigenProveedorId = null) }
        }
        cuentasCoordinador.seleccionarFactura(facturaId)
    }

    /**
     * Abre la factura de origen desde el historial de un proveedor y recuerda el
     * camino de regreso a esa misma ficha y a su pestaña Historial (R18, R32).
     *
     * @param proveedorId Proveedor desde cuyo historial se abrió la factura.
     * @param facturaId Factura de origen seleccionada.
     */
    fun abrirFacturaDesdeHistorialProveedor(proveedorId: String, facturaId: String) {
        // Se pausa la escucha de la ficha mientras la persona revisa la factura
        // (R8), pero se conserva el proveedor seleccionado para que su pestaña,
        // su scroll y su contexto vuelvan exactamente al regresar (R18, R32).
        establecerProveedorAbiertoReposicion(null)
        _uiState.update {
            it.copy(
                tabSeleccionada = "CUENTAS",
                facturaSeleccionadaId = facturaId,
                facturaOrigenProveedorId = proveedorId.ifBlank { null },
                subpestanaProveedorSolicitada = null,
                mensajeError = null
            )
        }
    }

    /**
     * Regresa de la factura de origen a la ficha del proveedor y a su pestaña
     * Historial, sin perder el contexto del recorrido (R18, R32).
     */
    fun volverAHistorialProveedor() {
        val proveedorId = _uiState.value.facturaOrigenProveedorId ?: return
        _uiState.update {
            it.copy(
                tabSeleccionada = "PROVEEDORES",
                facturaSeleccionadaId = "",
                facturaOrigenProveedorId = null,
                subpestanaProveedorSolicitada = "HISTORIAL",
                mensajeError = null
            )
        }
        seleccionarProveedor(proveedorId)
    }

    /**
     * Consume la pestaña solicitada por el regreso para no forzarla en cada
     * recomposición de la ficha del proveedor.
     */
    fun consumirSubpestanaProveedorSolicitada() {
        if (_uiState.value.subpestanaProveedorSolicitada == null) return
        _uiState.update { it.copy(subpestanaProveedorSolicitada = null) }
    }

    /**
     * Deselecciona la factura si fue anulada o retirada remotamente del listado activo.
     */
    fun deseleccionarFacturaPorRetiroRemoto() {
        cuentasCoordinador.deseleccionarFacturaPorRetiroRemoto()
    }

    /**
     * Aplica un filtro de estado sobre el listado de facturas (TODAS, PENDIENTES, PAGADAS, ANULADAS, etc.).
     *
     * @param filtro Criterio de filtrado seleccionado.
     */
    fun setFiltroEstadoFactura(filtro: String) {
        cuentasCoordinador.setFiltroEstadoFactura(filtro)
    }

    fun abrirDialogoAbono(factura: FacturaCompra) = cuentasCoordinador.abrirDialogoAbono(factura)

    fun cerrarDialogoAbono() = cuentasCoordinador.cerrarDialogoAbono()

    fun cerrarDialogoAbonoConExplicacion(mensaje: String) = cuentasCoordinador.cerrarDialogoAbonoConExplicacion(mensaje)

    fun registrarAbonoFactura(
        facturaId: String,
        monto: Double,
        metodoPago: String,
        numeroOperacion: String,
        pagos: List<PagoDetalle> = emptyList()
    ) = cuentasCoordinador.registrarAbonoFactura(facturaId, monto, metodoPago, numeroOperacion, pagos)

    fun anularAbonoFactura(facturaId: String, abonoId: String, motivo: String = "") =
        cuentasCoordinador.anularAbonoFactura(facturaId, abonoId, motivo)

    fun abrirDialogoProrroga(factura: FacturaCompra) = cuentasCoordinador.abrirDialogoProrroga(factura)

    fun cerrarDialogoProrroga() = cuentasCoordinador.cerrarDialogoProrroga()

    fun prorrogarVencimientoFactura(facturaId: String, nuevaFechaVencimiento: String, motivo: String = "") =
        cuentasCoordinador.prorrogarVencimientoFactura(facturaId, nuevaFechaVencimiento, motivo)

    fun abrirDialogoNotaCredito(factura: FacturaCompra) = cuentasCoordinador.abrirDialogoNotaCredito(factura)

    fun cerrarDialogoNotaCredito() = cuentasCoordinador.cerrarDialogoNotaCredito()

    fun registrarNotaCredito(
        facturaId: String,
        numeroDocumento: String,
        monto: Double,
        motivo: String,
        productoId: String = "",
        productoNombre: String = "",
        loteNumero: String = "",
        cantidad: Double = 0.0,
        lineas: List<ComandoOperacionCompras.LineaNotaCredito> = emptyList()
    ) = cuentasCoordinador.registrarNotaCredito(
        facturaId, numeroDocumento, monto, motivo, productoId, productoNombre, loteNumero, cantidad, lineas
    )

    fun abrirDialogoAnularFactura(factura: FacturaCompra) = cuentasCoordinador.abrirDialogoAnularFactura(factura)

    fun cerrarDialogoAnularFactura() = cuentasCoordinador.cerrarDialogoAnularFactura()

    fun confirmarAnulacionFactura(
        motivo: String,
        respuestaPlata: String?,
        metodoDevolucion: String? = null,
        referenciaDevolucion: String? = null,
        conDevolucion: Boolean = true,
        devolverRetenidas: Boolean = false
    ) = cuentasCoordinador.confirmarAnulacionFactura(
        motivo,
        respuestaPlata,
        metodoDevolucion,
        referenciaDevolucion,
        conDevolucion,
        devolverRetenidas
    )

    // ── SALDO A FAVOR DE PROVEEDOR ──

    fun aplicarCreditoAFactura(
        proveedorId: String,
        facturaDestinoId: String,
        consumos: List<ComandoOperacionCompras.ConsumoCreditoNota>,
        notas: String = "",
        onComplete: (Result<Unit>) -> Unit
    ) = saldoCoordinador.aplicarCreditoAFactura(proveedorId, facturaDestinoId, consumos, notas, onComplete)

    fun registrarReembolsoCredito(
        proveedorId: String,
        comprobante: String,
        consumos: List<ComandoOperacionCompras.ConsumoCreditoNota> = emptyList(),
        monto: Double = 0.0,
        motivo: String = "",
        onComplete: (Result<Unit>) -> Unit
    ) = saldoCoordinador.registrarReembolsoCredito(proveedorId, comprobante, consumos, monto, motivo, onComplete)

    fun declararSaldoPerdido(
        proveedorId: String,
        monto: Double,
        motivo: String,
        consumos: List<ComandoOperacionCompras.ConsumoCreditoNota> = emptyList(),
        onComplete: (Result<Unit>) -> Unit
    ) = saldoCoordinador.declararSaldoPerdido(proveedorId, monto, motivo, consumos, onComplete)

    // ── HISTORIAL DE PEDIDOS ──

    fun reintentarPedidosAbiertos() = abiertosCoordinador.reintentarAbiertos()

    /**
     * "Ver 50 más" del panel En camino: amplía la ventana viva de órdenes abiertas.
     * Si no hay más (el servidor no lo confirmó) o ya hay una ampliación en curso,
     * no hace nada: nunca ofrece algo que no es (R3).
     */
    fun cargarMasPedidosAbiertos() = abiertosCoordinador.ampliarVentana()

    private var jobBusquedaFacturaExacta: kotlinx.coroutines.Job? = null

    /**
     * Busca un N° de comprobante EXACTO fuera de la ventana reciente, de a poco.
     *
     * Se dispara solo cuando la persona escribió el número y no está en el mes
     * cargado; espera 400 ms para no golpear el servidor en cada tecla, trae como
     * máximo 5 resultados y nunca descarga historial. La causa de un fallo se
     * conserva para mostrarla tal cual (R3, R19).
     */
    fun buscarFacturaPorNumeroExacto(numero: String) {
        val limpio = numero.trim()
        jobBusquedaFacturaExacta?.cancel()
        if (limpio.isBlank()) {
            _uiState.update {
                it.copy(
                    facturasBusquedaExacta = emptyList(),
                    buscandoFacturaExacta = false,
                    errorBusquedaFacturaExacta = null
                )
            }
            return
        }
        jobBusquedaFacturaExacta = viewModelScope.launch {
            kotlinx.coroutines.delay(400)
            _uiState.update { it.copy(buscandoFacturaExacta = true, errorBusquedaFacturaExacta = null) }
            facturaRepository.buscarPorNumeroExacto(limpio).fold(
                onSuccess = { lista ->
                    _uiState.update {
                        it.copy(
                            facturasBusquedaExacta = lista,
                            buscandoFacturaExacta = false,
                            errorBusquedaFacturaExacta = null
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            facturasBusquedaExacta = emptyList(),
                            buscandoFacturaExacta = false,
                            errorBusquedaFacturaExacta = e.message?.takeIf { m -> m.isNotBlank() }
                                ?: "No se pudo buscar en el historial."
                        )
                    }
                }
            )
        }
    }

    /** Limpia el resultado puntual cuando la persona borra la búsqueda o cambia de mes. */
    fun limpiarBusquedaFacturaExacta() {
        jobBusquedaFacturaExacta?.cancel()
        jobBusquedaFacturaExacta = null
        _uiState.update {
            it.copy(
                facturasBusquedaExacta = emptyList(),
                buscandoFacturaExacta = false,
                errorBusquedaFacturaExacta = null
            )
        }
    }

    fun reintentarHistorial() = historialCoordinador.reintentarHistorial()

    fun cargarHistorialDelMes(anio: Int, mes0: Int) = historialCoordinador.cargarHistorialDelMes(anio, mes0)

    /** Actualizar del Historial: recarga el mes desde el primer tramo aunque ya esté cargado. */
    fun actualizarHistorialDelMes(anio: Int, mes0: Int) = historialCoordinador.cargarHistorialDelMes(anio, mes0, forzar = true)

    fun cargarMasHistorial() = historialCoordinador.cargarMasHistorial()
    fun buscarEnHistorial(query: String) = historialCoordinador.buscarEnHistorial(query)
    fun reintentarBusquedaHistorial() = historialCoordinador.reintentarBusquedaHistorial()
    fun cancelarBusquedaHistorial() = historialCoordinador.cancelarBusqueda()

    // ── SINCRONIZACIÓN Y ERRORES ──

    fun reintentarEscuchas() = sincronizacionCoordinador.reintentarEscuchas()

    fun recargarInventarioSilencioso() = sincronizacionCoordinador.recargarInventarioSilencioso()

    /** Al volver a Compras, incluye el producto recién creado en pedidos y en vincular. */
    fun refrescarCatalogoAlVolverAPantalla() = sincronizacionCoordinador.refrescarCatalogoAlVolverAPantalla()

    internal fun esFallaDeRed(error: Throwable?, detalle: String = ""): Boolean =
        carritoGestor.esFallaDeRed(error, detalle)

    // ── MENSAJES Y CONSUMOS UI ──

    fun consumirMensajeExito() {
        _uiState.update { it.copy(mensajeExito = null) }
    }

    fun avisarContextoVencido(texto: String) {
        _uiState.update { it.copy(mensajeInfo = texto) }
    }

    fun consumirMensajeInfo() {
        _uiState.update { it.copy(mensajeInfo = null) }
    }

    fun consumirMensajeError() {
        _uiState.update { it.copy(mensajeError = null) }
    }

    override fun onCleared() {
        super.onCleared()
        sincronizacionCoordinador.limpiar()
        carritoGestor.limpiar()
        proveedoresCoordinador.limpiar()
        historialCoordinador.limpiar()
        abiertosCoordinador.limpiar()
        ordenLock.limpiar()
    }
}
