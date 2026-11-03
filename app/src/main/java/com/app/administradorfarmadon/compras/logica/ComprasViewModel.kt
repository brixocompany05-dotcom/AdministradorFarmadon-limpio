package com.app.administradorfarmadon.compras.logica

import android.util.Log
import androidx.compose.foundation.lazy.LazyListState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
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
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.concurrent.atomic.AtomicInteger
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
    private val aplicarNotaCredito: AplicarNotaCreditoFactura = AplicarNotaCreditoFactura(),
    private val aplicarAnulacion: AplicarAnulacionFactura = AplicarAnulacionFactura(),
    private val aplicarRecepcion: AplicarRecepcionPedido = AplicarRecepcionPedido(),
    private val aplicarDescartarFaltantes: AplicarDescartarFaltantesPedido = AplicarDescartarFaltantesPedido(),
    private val aplicarAnexar: AplicarAnexarFactura = AplicarAnexarFactura(),
    private val aplicarProrroga: AplicarProrrogaVencimiento = AplicarProrrogaVencimiento(),
    private val aplicarRevision: AplicarMarcarRevisionFactura = AplicarMarcarRevisionFactura(),
    private val aplicarSaldoProveedor: AplicarSaldoProveedor = AplicarSaldoProveedor()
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
        aplicarNotaCredito = aplicarNotaCredito,
        aplicarAnulacion = aplicarAnulacion,
        aplicarProrroga = aplicarProrroga,
        aplicarRevision = aplicarRevision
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
                productoPendienteConfirmar = null,
                cantidadExtraPropuesta = 0,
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

    fun modificarCantidadProducto(producto: PharmProduct, delta: Int, ignorarAviso: Boolean = false) =
        carritoGestor.modificarCantidadProducto(producto, delta, ignorarAviso)

    /**
     * Ajusta una línea del carrito del proveedor abierto, aunque el producto no
     * pertenezca a su catálogo (pedido pasado desde Sin Proveedor).
     */
    fun modificarCantidadEnCarritoProveedor(claveProveedor: String, productoId: String, delta: Int) =
        carritoGestor.modificarCantidadEnCarritoProveedor(claveProveedor, productoId, delta)

    fun confirmarAdicionExtra() = carritoGestor.confirmarAdicionExtra()

    fun descartarAdicionExtra() = carritoGestor.descartarAdicionExtra()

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
                val producto = inventarioRepository.leerFicha(farmaciaId, sucursalId, productoId)
                if (producto != null) {
                    _uiState.update { current ->
                        val catalogoActualizado = if (current.todosLosProductos.none { it.id == producto.id }) {
                            current.todosLosProductos + producto
                        } else current.todosLosProductos
                        current.copy(
                            todosLosProductos = catalogoActualizado,
                            nuevoProductoParaRecepcion = producto
                        )
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("ComprasViewModel", "Error incorporando producto recién creado a recepción: ${e.message}")
            }
        }
    }

    fun consumirNuevoProductoRecepcion() {
        _uiState.update { it.copy(nuevoProductoParaRecepcion = null) }
    }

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

    fun migrarProductosLegadosCoincidencia(onResult: (Boolean, String) -> Unit) =
        proveedoresCoordinador.migrarProductosLegadosCoincidencia(onResult)

    fun vincularProductoAProveedor(
        productoId: String,
        proveedor: Proveedor,
        cantidadAPedir: Int = 0,
        onResultado: ((Result<Unit>) -> Unit)? = null
    ) = proveedoresCoordinador.vincularProductoAProveedor(productoId, proveedor, cantidadAPedir, onResultado)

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
        cuentasCoordinador.seleccionarFactura(facturaId)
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

    fun abrirDialogoProrroga(factura: FacturaCompra) = cuentasCoordinador.abrirDialogoProrroga(factura)

    fun cerrarDialogoProrroga() = cuentasCoordinador.cerrarDialogoProrroga()

    fun prorrogarVencimientoFactura(facturaId: String, nuevaFechaVencimiento: String, motivo: String = "") =
        cuentasCoordinador.prorrogarVencimientoFactura(facturaId, nuevaFechaVencimiento, motivo)

    fun marcarFacturaRevisada(facturaId: String) =
        cuentasCoordinador.marcarFacturaRevisada(facturaId)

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
        cantidad: Double = 0.0
    ) = cuentasCoordinador.registrarNotaCredito(
        facturaId, numeroDocumento, monto, motivo, productoId, productoNombre, loteNumero, cantidad
    )

    fun abrirDialogoAnularFactura(factura: FacturaCompra) = cuentasCoordinador.abrirDialogoAnularFactura(factura)

    fun cerrarDialogoAnularFactura() = cuentasCoordinador.cerrarDialogoAnularFactura()

    fun confirmarAnulacionFactura(
        motivo: String,
        respuestaPlata: String?,
        metodoDevolucion: String? = null,
        referenciaDevolucion: String? = null,
        conDevolucion: Boolean = true
    ) = cuentasCoordinador.confirmarAnulacionFactura(motivo, respuestaPlata, metodoDevolucion, referenciaDevolucion, conDevolucion)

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
