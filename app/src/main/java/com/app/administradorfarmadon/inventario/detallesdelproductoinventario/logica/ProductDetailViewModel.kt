package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ReemplazoSeleccionado
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.compartido.datos.ProductoMaestroRepository
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrecioCompartido
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.PreviewRetiroLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ProductoDetalleLecturaRepository
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ResultadoInfoEliminacion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.LotesOperacionesRepository
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.LotesDevolucionCanjeRepository
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoReclamoProveedor
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.PreciosEtiquetasRepository
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ProgresoBorrado
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ProveedorRitmoRepository
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.CampoConfiguracion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.compartido.logica.PerfTracker
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.google.firebase.auth.FirebaseAuth
import com.app.administradorfarmadon.compras.casos.AplicarCanjeProducto
import com.app.administradorfarmadon.compras.casos.AplicarCorreccionIngresoDirecto
import com.app.administradorfarmadon.compras.casos.AplicarDevolucionProveedor
import com.app.administradorfarmadon.compras.casos.AplicarIngresoNoCompra
import com.app.administradorfarmadon.compras.casos.AplicarSalidaAjuste
import com.app.administradorfarmadon.compras.casos.AplicarSalidaMuestra
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

class ProductDetailViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val lecturaRepo = ProductoDetalleLecturaRepository()
    private val lotesRepo = LotesOperacionesRepository()
    private val preciosRepo = PreciosEtiquetasRepository()
    private val maestroRepo = ProductoMaestroRepository()
    private val aplicarDevolucion = AplicarDevolucionProveedor()
    private val aplicarCorreccionIngreso = AplicarCorreccionIngresoDirecto()
    private val aplicarCanje = AplicarCanjeProducto()
    private val aplicarSalidaMuestra = AplicarSalidaMuestra()
    private val aplicarSalidaAjuste = AplicarSalidaAjuste()
    private var productJob: Job? = null
    private var movementsJob: Job? = null
    private var precioCompartidoJob: Job? = null
    private var precioCompartidoProductoId: String? = null
    // Historial del Kardex: UN solo observable por flujo (R25). El flujo de
    // movimientos lo escribe; la ficha jamás guarda una copia paralela.
    var movements by mutableStateOf<List<MovimientoInventario>>(emptyList())
        private set
    /** Bandera de carga del historial de movimientos para evitar parpadeos analíticos (R3 / R11). */
    var movimientosCargando by mutableStateOf(true)
        private set
    private var movimientosLimit: Long = 50

    // ── Ventana real de 30 días: Analítica y Mermas (R3) ──
    // El Kardex sigue paginando 200 filas; estas dos pestañas miran el MES y no
    // "lo que quepa en 200 filas". Es un flujo aparte, encendido solo cuando la
    // persona abre una de esas dos pestañas (F11: ni una lectura de más).
    /** Movimientos reales del mes, leídos por fecha y no por tope de filas. */
    var movimientosVentana by mutableStateOf<List<MovimientoInventario>>(emptyList())
        private set
    /** Verdadero mientras llega la ventana del mes. */
    var ventanaCargando by mutableStateOf(false)
        private set
    /** Verdadero si el tope de seguridad recortó el mes: se dice, nunca se calla. */
    var ventanaTruncada by mutableStateOf(false)
        private set
    /** Causa real si el mes no se pudo leer (R28/F6): jamás un mes falso en cero. */
    var ventanaError by mutableStateOf<String?>(null)
        private set
    private var ventanaJob: Job? = null
    private var ventanaProductoId: String? = null

    // ── Ritmo real del proveedor: pedidos + recepciones (R25) ──
    // No hay campos manuales: se mide de los pedidos históricos y se usa para
    // calcular el punto de pedido y la cantidad sugerida.
    private val ritmoRepo = ProveedorRitmoRepository()
    var ritmoProveedor by mutableStateOf<RitmoReposicion?>(null)
        private set
    var ritmoCargando by mutableStateOf(false)
        private set
    /** Causa real si el ritmo no se pudo leer; null si se midió o no hay historial. */
    var ritmoError by mutableStateOf<String?>(null)
        private set
    private var ritmoJob: Job? = null
    private var ritmoProductoId: String? = null

    // ── Proveedor habitual: asignación directa desde la ficha ──
    // Antes la ficha mandaba a "Compras > Proveedores" y obligaba a salir,
    // buscar el producto otra vez y volver. Ahora se resuelve en el mismo
    // lugar donde se ve el problema, con la puerta única del vínculo (R5.1).
    private val proveedorRepo = ProveedorRepository()
    private val correccionDevolucionRepo = com.app.administradorfarmadon.ventas.compartido.datos.CorreccionCondicionDevolucionRepository()
    /** Verdadero mientras se corrige la condición de una devolución. */
    var corrigiendoDevolucion by mutableStateOf(false)
        private set
    /** Proveedores activos para elegir uno sin salir de la ficha. */
    var proveedoresDisponibles by mutableStateOf<List<Proveedor>>(emptyList())
        private set
    /** Verdadero mientras se leen los proveedores. */
    var cargandoProveedores by mutableStateOf(false)
        private set
    /** Candado del vínculo: un doble toque no lanza dos escrituras (R9). */
    var asignandoProveedor by mutableStateOf(false)
        private set
    private var proveedoresJob: Job? = null

    // ── Reclamos al proveedor: la deuda no se pierde de vista (R25) ──
    // Cada devolución deja un expediente. Mientras no se cierre (nota de
    // crédito, reposición o rechazo), la ficha lo muestra como tarea viva.
    private val devolucionRepo = LotesDevolucionCanjeRepository()
    private val aplicarIngresoNoCompra = AplicarIngresoNoCompra()
    private val facturasRepo =
        com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository()
    private val inventarioRepo = InventarioFirestoreRepository()
    /** Expedientes del producto, en vivo desde el servidor. */
    var reclamosProveedor by mutableStateOf<List<ExpedienteReclamoProveedor>>(emptyList())
        private set
    /** Verdadero mientras se cierra un expediente. */
    var resolviendoReclamo by mutableStateOf(false)
        private set
    private var reclamosJob: Job? = null

    // ── Canje con otro producto: búsqueda acotada, sin cargar todo el catálogo ──
    /** Productos que coinciden con la búsqueda de reemplazo. */
    var productosReemplazo by mutableStateOf<List<MoldeProductos>>(emptyList())
        private set
    /** Verdadero mientras se buscan productos para el reemplazo. */
    var buscandoReemplazo by mutableStateOf(false)
        private set
    /** Causa real si la búsqueda falló; null si todo salió bien. */
    var errorBusquedaReemplazo by mutableStateOf<String?>(null)
        private set
    private var busquedaReemplazoJob: Job? = null

    private data class OperacionPendiente(val idem: String, val clave: String)
    private var devolucionPendiente: OperacionPendiente? = null
    private var canjePendiente: OperacionPendiente? = null
    private var anularPendiente: OperacionPendiente? = null
    private var bloqueoPendiente: OperacionPendiente? = null
    private var correccionPendiente: OperacionPendiente? = null
    private var costoPendiente: OperacionPendiente? = null
    private var proveedorLotePendiente: OperacionPendiente? = null
    private var prioridadPendiente: OperacionPendiente? = null
    private var muestraPendiente: OperacionPendiente? = null
    private var bajaRetenidoPendiente: OperacionPendiente? = null
    /**
     * Ticket del guardado de precios que aún no se confirmó (R9).
     *
     * Si el internet parpadea justo después de que Firebase aplicó el cambio,
     * el reintento debe ser la MISMA operación: mismo ticket, el servidor
     * reconoce que ya aterrizó y responde éxito sin duplicar el Kardex ni
     * acusar falsamente a "otro usuario". Al confirmarse se suelta, para que
     * un guardado nuevo (aunque sea con los mismos precios) sea una operación
     * nueva y el servidor vuelva a validar la verdad vigente.
     */
    private var preciosPendiente: OperacionPendiente? = null

    private fun idemPara(clave: String, pendiente: OperacionPendiente?): OperacionPendiente =
        if (pendiente?.clave == clave) pendiente else OperacionPendiente(UUID.randomUUID().toString(), clave)

    var uiState by mutableStateOf<ProductDetailState>(ProductDetailState.Loading)
        private set
    var infoEliminacion by mutableStateOf<ProductoDetalleLecturaRepository.InfoEliminacion?>(null)
        private set
    /** Producto al que pertenece [infoEliminacion]: el cartel jamás se pega a otro (lote9-2). */
    var infoEliminacionProductoId by mutableStateOf("")
        private set
    var kardexError by mutableStateOf<String?>(null)
        private set
    /** Aviso de éxito o fallo que sobrevive al giro; la persona lo cierra (lote9-1,7). */
    var avisoOperacion by mutableStateOf<AvisoOperacion?>(null)
        private set
    /**
     * Candado único de operaciones en curso (R25, lote9-4).
     *
     * Cada función se protege con su bandera: si un segundo toque llega
     * mientras está en curso, se ignora porque la operación ya partió. No hay
     * gemelas privadas: esta es la única fuente del candado.
     */
    var operacionesEnCurso by mutableStateOf(OperacionesEnCurso())
        private set
    /** Avance paso a paso del borrado definitivo, para el panel lateral. */
    var progresoBorrado by mutableStateOf<ProgresoBorrado?>(null)
        private set
    /** Limpia el avance de un borrado anterior antes de abrir el panel de otro. */
    fun limpiarProgresoBorrado() {
        progresoBorrado = null
    }

    /** Vista previa del retiro de lote que se está revisando. */
    var previewRetiroLote by mutableStateOf<PreviewRetiroLote?>(null)
        private set
    /** Verdadero mientras se leen las sedes que tienen el lote. */
    var cargandoPreviewRetiro by mutableStateOf(false)
        private set
    /** Causa real si no se pudo revisar el retiro. */
    var errorPreviewRetiro by mutableStateOf<String?>(null)
        private set
    /** Verdadero mientras se guarda el retiro en toda la farmacia. */
    var procesandoRetiroLote by mutableStateOf(false)
        private set
    /** Causa real si no se pudo guardar o liberar el retiro. */
    var errorRetiroLote by mutableStateOf<String?>(null)
        private set
    private val mutexRetiroLote = Mutex()
    private var previewRetiroJob: Job? = null
    private var clientesRetiroJob: Job? = null
    /** Verdadero mientras el Kardex puede traer más páginas (lote9-5). */
    var kardexHayMas by mutableStateOf(true)
        private set
    /** Verdadero mientras se trae la siguiente página del Kardex (lote9-5). */
    var kardexCargandoMas by mutableStateOf(false)
        private set
    /** Cursor simple: fecha más vieja ya vista en el Kardex (lote9-5). */
    var kardexCursorFechaMs by mutableStateOf<Long?>(null)
        private set

    private var currentLoadedProductId: String = ""

    init {
        // La ficha pertenece a UNA sede: al cambiar de sede se apaga todo lo
        // vivo de la anterior (escuchas + caché de transición) y el mismo
        // producto se re-pide bajo el contexto nuevo. Jamás se pinta ni se
        // opera la ficha de la sede anterior bajo la nueva (R1).
        viewModelScope.launch {
            var ultimaSucursal: String? = null
            SessionManager.sucursalFlow.collect { sucursal ->
                val efectiva = sucursal.ifBlank { SessionManager.sucursalIdEfectiva }
                if (ultimaSucursal == null) {
                    ultimaSucursal = efectiva
                    return@collect
                }
                if (efectiva != ultimaSucursal) {
                    ultimaSucursal = efectiva
                    alCambiarSucursal()
                }
            }
        }
    }

    private fun alCambiarSucursal() {
        productJob?.cancel(); productJob = null
        movementsJob?.cancel(); movementsJob = null
        precioCompartidoJob?.cancel(); precioCompartidoJob = null
        precioCompartidoProductoId = null
        ventanaJob?.cancel(); ventanaJob = null
        ritmoJob?.cancel(); ritmoJob = null
        proveedoresJob?.cancel(); proveedoresJob = null
        reclamosJob?.cancel(); reclamosJob = null
        busquedaReemplazoJob?.cancel(); busquedaReemplazoJob = null
        ubicacionesJob?.cancel(); ubicacionesJob = null
        previewRetiroJob?.cancel(); previewRetiroJob = null
        clientesRetiroJob?.cancel(); clientesRetiroJob = null
        PerfTracker.clearCache()
        val productoId = currentLoadedProductId
        currentLoadedProductId = ""
        movements = emptyList()
        movimientosVentana = emptyList()
        ventanaCargando = false
        ventanaTruncada = false
        ventanaError = null
        previewRetiroLote = null
        cargandoPreviewRetiro = false
        errorPreviewRetiro = null
        procesandoRetiroLote = false
        errorRetiroLote = null
        kardexHayMas = true
        kardexCargandoMas = false
        kardexCursorFechaMs = null
        limpiarInfoEliminacion()
        limpiarErrorKardex()
        limpiarAvisoOperacion()
        operacionesEnCurso = OperacionesEnCurso()
        uiState = ProductDetailState.Loading
        if (productoId.isNotBlank()) {
            loadProduct(productoId)
        }
    }

    /**
     * Publica un aviso informativo que sobrevive al giro (lote9-1, R25/UDF).
     *
     * Única puerta de avisos no-error: las operaciones la usan por dentro y
     * la pantalla solo para lo que nace en ella (lote agotado).
     *
     * @param mensaje Texto en palabras de persona.
     */
    fun publicarAviso(mensaje: String) {
        avisoOperacion = AvisoOperacion(mensaje = mensaje, esError = false)
    }

    /**
     * Traduce un fallo y lo guarda en el estado (lote9-1,8).
     *
     * Usa al dueño único [TraductorErroresHumanos]: cero crudo en inglés.
     *
     * @param error Falla tal como llegó.
     * @param accion Qué se intentaba, en infinitivo.
     */
    private fun publicarError(error: Throwable?, accion: String) {
        avisoOperacion = AvisoOperacion(
            mensaje = TraductorErroresHumanos.traducir(error, accion).texto(),
            esError = true
        )
    }

    /**
     * Limpia el aviso cuando la persona lo cierra (lote9-7).
     */
    fun limpiarAvisoOperacion() {
        avisoOperacion = null
    }

    /**
     * Limpia el error del Kardex tras mostrarlo o reintentar (lote9-3).
     */
    fun limpiarErrorKardex() {
        kardexError = null
    }

    /**
     * Limpia el cartel de borrado y su producto atado (lote9-2).
     */
    fun limpiarInfoEliminacion() {
        infoEliminacion = null
        infoEliminacionProductoId = ""
    }

    /**
     * Carga quién borró el producto distinguiendo red fallida de sin ficha (R19).
     *
     * Con ficha la guarda atada a SU producto; sin ficha limpia el cartel;
     * con la red fallida publica la causa con su siguiente paso en vez de
     * tragarla en un nulo silencioso.
     *
     * @param clienteId Farmacia activa.
     * @param productId Producto borrado.
     */
    private suspend fun cargarInfoEliminacionDistinguida(clienteId: String, productId: String) {
        when (val r = lecturaRepo.obtenerInfoEliminacionDetallada(clienteId, productId)) {
            is ResultadoInfoEliminacion.Encontrada -> {
                if (currentLoadedProductId == productId) {
                    infoEliminacion = r.info
                    infoEliminacionProductoId = productId
                }
            }
            is ResultadoInfoEliminacion.SinInfo -> {
                if (currentLoadedProductId == productId) {
                    infoEliminacion = null
                    infoEliminacionProductoId = productId
                }
            }
            is ResultadoInfoEliminacion.ErrorRed -> {
                if (currentLoadedProductId == productId) {
                    publicarError(r.causa, "averiguar quién lo borró")
                }
            }
        }
    }

    /**
     * Fija la carga del Kardex en sus dos formas (R25).
     *
     * La pantalla mira [kardexCargandoMas] y el candado mira su bandera: este
     * es el único escritor de ambas, así jamás discrepan.
     *
     * @param enCurso Verdadero mientras se trae una página.
     */
    private fun fijarCargaKardex(enCurso: Boolean) {
        kardexCargandoMas = enCurso
        operacionesEnCurso = operacionesEnCurso.copy(cargandoMasKardex = enCurso)
    }

    /**
     * Carga la ficha y su historial, limpiando lo ajeno (lote9-2,3).
     *
     * Al cambiar de producto limpia aviso, error del Kardex, cartel de
     * borrado y paginación para que nada viejo parpadee aquí.
     *
     * @param productId Producto pedido.
     */
    fun loadProduct(productId: String) {
        val isPrivileged = com.app.administradorfarmadon.compartido.logica.PuertaDueno.puedeOperarDinero(SessionManager.rol)
        val clienteId = SessionManager.clienteIdGarantizado

        if (clienteId.isBlank()) {
            uiState = ProductDetailState.Error("No hay una farmacia activa. Vuelve a iniciar sesión.")
            return
        }

        if (currentLoadedProductId != productId) {
            currentLoadedProductId = productId
            precioCompartidoJob?.cancel()
            precioCompartidoProductoId = null
            previewRetiroJob?.cancel(); previewRetiroJob = null
            clientesRetiroJob?.cancel(); clientesRetiroJob = null
            previewRetiroLote = null
            cargandoPreviewRetiro = false
            errorPreviewRetiro = null
            errorRetiroLote = null
            movimientosLimit = 50
            // Producto nuevo, historial nuevo: el Kardex ajeno no parpadea aquí.
            movements = emptyList()
            movimientosCargando = true
            limpiarInfoEliminacion()
            limpiarErrorKardex()
            limpiarAvisoOperacion()
            kardexHayMas = true
            fijarCargaKardex(false)
            kardexCursorFechaMs = null
            // La ventana del mes también es de ESTE producto: se apaga y se
            // vuelve a pedir cuando la persona abra Analítica o Mermas. Queda
            // en espera declarada: un mes que aún no se leyó no es un mes en cero.
            detenerVentanaAnalitica()
            ventanaCargando = true
        }

        productJob?.cancel()
        limpiarErrorKardex()

        // 1. Si el estado anterior es de otro producto (incluido borrado), limpiarlo de inmediato —” evita parpadeo de "ELIMINADO" en producto ajeno
        val prev = uiState
        val yaTieneFichaDeEsteProducto = prev is ProductDetailState.Success &&
            prev.product.indice == productId
        if (prev is ProductDetailState.Success && prev.product.indice != productId) {
            uiState = ProductDetailState.Loading
            // Limpiar caché stale del producto anterior
            if (PerfTracker.cachedDetailProduct?.indice != productId) {
                PerfTracker.cachedDetailProduct = null
            }
        }
        // 2. Si la ficha completa de ESTE producto ya está en memoria, manda
        // ella: no se reemplaza por el cascarón parcial de la lista (0 lotes)
        // ni se vuelve a construir la tabla en cada reapertura.
        val cached = PerfTracker.cachedDetailProduct
        if (yaTieneFichaDeEsteProducto) {
            // Conservar la ficha viva; el listener de Firestore la refresca.
        } else if (cached != null && cached.indice == productId) {
            uiState = ProductDetailState.Success(
                product = cached,
                isPrivileged = isPrivileged,
                lotesCargando = false
            )
        } else {
            val current = uiState
            if (current !is ProductDetailState.Success || current.product.indice != productId) {
                uiState = ProductDetailState.Loading
            }
        }

        productJob = viewModelScope.launch(Dispatchers.Default) {
            try {
                val flowDetalle = lecturaRepo.observarDetalleProducto(clienteId, productId)
                val flowReclamos = lecturaRepo.observarReclamosProducto(clienteId, productId)
                    .catch { emit(emptyList()) }

                val mostrarAlcanceMultisede = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                    .hayOtrasSedesOperativas(farmaciaId = clienteId)

                val flowPrecio = if (mostrarAlcanceMultisede) {
                    maestroRepo.observarPrecioCompartido(
                        clienteId = clienteId,
                        sucursalId = SessionManager.sucursalIdEfectiva,
                        productoId = productId
                    ).catch { emit(PrecioCompartido()) }
                } else {
                    flowOf(PrecioCompartido())
                }

                combine(flowDetalle, flowReclamos, flowPrecio) { fetchedProduct, reclamos, precioInfo ->
                    Triple(fetchedProduct, reclamos, precioInfo)
                }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .collect { (fetchedProduct, reclamos, precioInfo) ->
                    reclamosProveedor = reclamos
                    if (fetchedProduct != null) {
                        uiState = ProductDetailState.Success(
                            product = fetchedProduct,
                            isPrivileged = isPrivileged,
                            precioCompartido = precioInfo,
                            precioCompartidoError = null,
                            mostrarAlcanceMultisede = mostrarAlcanceMultisede,
                            lotesCargando = false
                        )
                    } else {
                        if (productId == PerfTracker.cachedDetailProduct?.indice || uiState is ProductDetailState.Loading || (uiState is ProductDetailState.Success && (uiState as ProductDetailState.Success).product.indice == productId)) {
                            when (val current = uiState) {
                                is ProductDetailState.Success -> {
                                    if (current.product.indice == productId) {
                                        uiState = current.copy(isDeleted = true)
                                        viewModelScope.launch {
                                            cargarInfoEliminacionDistinguida(clienteId, productId)
                                        }
                                    } else uiState = ProductDetailState.Error("Producto no encontrado o eliminado del inventario.")
                                }
                                else -> {
                                    uiState = ProductDetailState.Error("Producto no encontrado o eliminado del inventario.")
                                    viewModelScope.launch {
                                        cargarInfoEliminacionDistinguida(clienteId, productId)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                uiState = ProductDetailState.Error(TraductorErroresHumanos.traducir(e, "cargar la ficha del producto").texto())
            }
        }

        escucharReclamos(clienteId, productId)
    }

    /**
     * Enciende una sola escucha del rastro compartido del precio (R25/R35).
     *
     * La cédula maestra es la fuente de verdad del precio y del último cambio.
     * La pantalla no guarda una copia paralela: recibe el rastro y lo pinta.
     * Si la ficha cambia, se cancela la escucha anterior y se abre la nueva.
     *
     * @param clienteId Farmacia activa.
     * @param productId Ficha de la sede actual.
     */
    private fun asegurarObservadorPrecioCompartido(clienteId: String, productId: String) {
        if (precioCompartidoProductoId == productId) return
        precioCompartidoProductoId = productId
        precioCompartidoJob?.cancel()
        precioCompartidoJob = viewModelScope.launch {
            maestroRepo.observarPrecioCompartido(
                clienteId = clienteId,
                sucursalId = SessionManager.sucursalIdEfectiva,
                productoId = productId
            ).catch { error ->
                if (error is CancellationException) throw error
                val actual = uiState
                if (actual is ProductDetailState.Success && actual.product.indice == productId) {
                    uiState = actual.copy(
                        precioCompartidoError = TraductorErroresHumanos
                            .traducir(error, "leer el precio compartido")
                            .texto()
                    )
                }
            }.collect { info ->
                val actual = uiState
                if (actual is ProductDetailState.Success && actual.product.indice == productId) {
                    uiState = actual.copy(
                        precioCompartido = info,
                        precioCompartidoError = null
                    )
                }
            }
        }
    }

    /**
     * Prepara la vista previa del retiro de un lote.
     *
     * Lee la cédula y las fichas de las sedes que tienen el lote. No escribe
     * nada: la verdad final se re-lee dentro de la transacción de guardado.
     *
     * @param lote Lote que se quiere retirar.
     */
    fun prepararRetiroLote(lote: LoteProducto) {
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val productId = currentLoadedProductId
        if (clienteId.isBlank() || productId.isBlank()) {
            errorPreviewRetiro = "No hay una farmacia o un producto activo."
            return
        }
        if (lote.numero.isBlank()) {
            errorPreviewRetiro = "Este lote no tiene número; no se puede retirar por lote."
            return
        }
        previewRetiroJob?.cancel()
        clientesRetiroJob?.cancel()
        cargandoPreviewRetiro = true
        errorPreviewRetiro = null
        previewRetiroLote = null
        previewRetiroJob = viewModelScope.launch {
            try {
                val result = maestroRepo.previsualizarRetiroLote(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    productoId = productId,
                    lote = lote.numero,
                    vencimiento = lote.vencimiento
                )
                if (currentLoadedProductId != productId || SessionManager.sucursalIdEfectiva != sucursalId) {
                    return@launch
                }
                result.onSuccess { preview ->
                    previewRetiroLote = preview
                    cargandoPreviewRetiro = false
                    if (preview.sedes.isNotEmpty()) {
                        clientesRetiroJob = viewModelScope.launch {
                            val barrido = maestroRepo.buscarClientesAfectadosRetiroLote(
                                clienteId = clienteId,
                                sedes = preview.sedes,
                                lote = lote.numero,
                                vencimiento = lote.vencimiento
                            )
                            if (currentLoadedProductId != productId ||
                                SessionManager.sucursalIdEfectiva != sucursalId
                            ) {
                                return@launch
                            }
                            val actual = previewRetiroLote ?: return@launch
                            if (actual.lote != lote.numero || actual.vencimiento != lote.vencimiento) {
                                return@launch
                            }
                            barrido.onSuccess { (afectados, revisadas) ->
                                previewRetiroLote = actual.copy(
                                    clientesAfectados = afectados,
                                    ventasRevisadas = revisadas,
                                    clientesAfectadosLegible = true,
                                    clientesAfectadosCargando = false
                                )
                            }.onFailure {
                                previewRetiroLote = actual.copy(
                                    clientesAfectados = emptyList(),
                                    ventasRevisadas = 0,
                                    clientesAfectadosLegible = false,
                                    clientesAfectadosCargando = false
                                )
                            }
                        }
                    }
                }.onFailure {
                    errorPreviewRetiro = TraductorErroresHumanos
                        .traducir(it, "revisar el retiro del lote")
                        .texto()
                }
            } finally {
                cargandoPreviewRetiro = false
            }
        }
    }

    /**
     * Marca el retiro del lote en toda la farmacia.
     *
     * @param lote Lote retirado.
     * @param motivo Motivo humano del retiro.
     * @param fuente Quién lo ordenó.
     * @param onComplete Resultado para que la pantalla cierre o muestre la causa.
     */
    fun marcarRetiroLote(
        lote: LoteProducto,
        motivo: String,
        fuente: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (!mutexRetiroLote.tryLock()) return
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val productId = currentLoadedProductId
        if (clienteId.isBlank() || productId.isBlank()) {
            mutexRetiroLote.unlock()
            val error = IllegalStateException("No hay una farmacia o un producto activo.")
            errorRetiroLote = error.message
            onComplete(Result.failure(error))
            return
        }
        procesandoRetiroLote = true
        errorRetiroLote = null
        viewModelScope.launch {
            try {
                val result = maestroRepo.marcarRetiroLote(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    productoId = productId,
                    lote = lote.numero,
                    vencimiento = lote.vencimiento,
                    motivo = motivo,
                    fuente = fuente,
                    actorEmail = SessionManager.email,
                    actorNombre = SessionManager.nombreUsuario,
                    sedeNombre = SessionManager.sucursalNombre
                )
                if (currentLoadedProductId != productId || SessionManager.sucursalIdEfectiva != sucursalId) {
                    return@launch
                }
                if (result.isSuccess) {
                    previewRetiroLote = null
                    publicarAviso("Lote retirado en toda la farmacia")
                } else {
                    errorRetiroLote = TraductorErroresHumanos
                        .traducir(result.exceptionOrNull(), "retirar el lote")
                        .texto()
                    publicarError(result.exceptionOrNull(), "retirar el lote")
                }
                onComplete(result.map { Unit })
            } finally {
                procesandoRetiroLote = false
                mutexRetiroLote.unlock()
            }
        }
    }

    /**
     * Libera el retiro del lote en toda la farmacia.
     *
     * @param lote Lote liberado.
     * @param motivo Motivo humano de la liberación.
     * @param onComplete Resultado para que la pantalla cierre o muestre la causa.
     */
    fun liberarRetiroLote(
        lote: LoteProducto,
        motivo: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (!mutexRetiroLote.tryLock()) return
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val productId = currentLoadedProductId
        if (clienteId.isBlank() || productId.isBlank()) {
            mutexRetiroLote.unlock()
            val error = IllegalStateException("No hay una farmacia o un producto activo.")
            errorRetiroLote = error.message
            onComplete(Result.failure(error))
            return
        }
        procesandoRetiroLote = true
        errorRetiroLote = null
        viewModelScope.launch {
            try {
                val result = maestroRepo.liberarRetiroLote(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    productoId = productId,
                    lote = lote.numero,
                    vencimiento = lote.vencimiento,
                    motivoLiberacion = motivo,
                    actorEmail = SessionManager.email,
                    actorNombre = SessionManager.nombreUsuario,
                    sedeNombre = SessionManager.sucursalNombre
                )
                if (currentLoadedProductId != productId || SessionManager.sucursalIdEfectiva != sucursalId) {
                    return@launch
                }
                if (result.isSuccess) {
                    previewRetiroLote = null
                    publicarAviso("Retiro liberado")
                } else {
                    errorRetiroLote = TraductorErroresHumanos
                        .traducir(result.exceptionOrNull(), "liberar el retiro del lote")
                        .texto()
                    publicarError(result.exceptionOrNull(), "liberar el retiro del lote")
                }
                onComplete(result)
            } finally {
                procesandoRetiroLote = false
                mutexRetiroLote.unlock()
            }
        }
    }

    /**
     * Enciende el historial del Kardex solo cuando la persona abre la pestaña
     * que lo usa (Kardex o Configuración).
     *
     * La ficha nace en Lotes: no paga 50 movimientos ni una recomposición
     * grande por adelantado. Si la escucha ya está viva, no se duplica.
     */
    fun cargarMovimientos() {
        if (movementsJob?.isActive == true) return
        val clienteId = SessionManager.clienteIdGarantizado
        val productId = currentLoadedProductId
        if (clienteId.isBlank() || productId.isBlank()) return
        escucharMovimientos(clienteId, productId)
    }

    /**
     * Escucha los expedientes de reclamo al proveedor del producto.
     *
     * La ficha muestra una tarea viva mientras el expediente no esté cerrado:
     * así la nota de crédito o la reposición no se olvidan después de que la
     * mercadería ya salió del almacén.
     *
     * @param clienteId Farmacia activa.
     * @param productId Producto de la ficha.
     */
    private fun escucharReclamos(clienteId: String, productId: String) {
        reclamosJob?.cancel()
        reclamosJob = viewModelScope.launch {
            try {
                lecturaRepo.observarReclamosProducto(clienteId, productId).collect { lista ->
                    reclamosProveedor = lista
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Un fallo de lectura no puede inventar «no hay reclamos»:
                // se deja la lista como estaba y se avisa al abrir el panel.
                publicarAviso(
                    TraductorErroresHumanos.traducir(e, "leer los reclamos al proveedor").texto()
                )
            }
        }
    }

    /**
     * Escucha el historial con paginación real y error traducido (lote9-3,5).
     *
     * Guarda página, cursor y si hay más; el fallo se traduce a palabras de
     * persona y se limpia al reintentar.
     *
     * @param clienteId Farmacia activa.
     * @param productId Producto del historial.
     */
    private fun escucharMovimientos(clienteId: String, productId: String) {
        movementsJob?.cancel()
        movimientosCargando = true
        movementsJob = viewModelScope.launch {
            try {
                lecturaRepo.observarMovimientosProducto(clienteId, productId, movimientosLimit).collect { fetchedMovements ->
                    movements = fetchedMovements
                    movimientosCargando = false
                    limpiarErrorKardex()
                    kardexHayMas = AyudasDetalleProducto.resolverHayMasKardex(fetchedMovements.size, movimientosLimit)
                    kardexCursorFechaMs = AyudasDetalleProducto.cursorKardexUltimo(fetchedMovements.map { it.fechaMs })
                    fijarCargaKardex(false)
                }
            } catch (e: Exception) {
                movimientosCargando = false
                if (e is CancellationException) throw e
                val detalle = e.localizedMessage ?: e.message ?: "Error de lectura"
                android.util.Log.w("ProductDetailVM", "Historial de movimientos no disponible para $productId: $detalle")
                // Si la bitácora ya tiene movimientos en memoria, no alarmamos al usuario con un error
                // destructivo; mantenemos la caché visible y disponible (F6/R10).
                if (movements.isEmpty()) {
                    kardexError = AyudasDetalleProducto.traducirErrorKardex(e)
                }
                fijarCargaKardex(false)
            }
        }
    }

    /**
     * Reintenta escuchar los movimientos del Kardex tras una desconexión o error de red.
     */
    fun reintentarKardex() {
        val clienteId = SessionManager.clienteIdGarantizado
        val prodId = currentLoadedProductId
        if (clienteId.isNotBlank() && prodId.isNotBlank()) {
            limpiarErrorKardex()
            escucharMovimientos(clienteId, prodId)
        }
    }

    /**
     * Enciende el mes real del producto para Analítica y Mermas (R3).
     *
     * Se llama solo cuando la persona abre una de esas dos pestañas: mirar
     * precios o lotes no paga ni una lectura de más (F11). Si el mes de este
     * producto ya se está escuchando, no se vuelve a pedir.
     */
    fun asegurarVentanaAnalitica() {
        val productId = currentLoadedProductId
        val clienteId = SessionManager.clienteIdGarantizado
        if (productId.isBlank() || clienteId.isBlank()) return
        if (ventanaJob != null && ventanaProductoId == productId) return

        ventanaJob?.cancel()
        ventanaProductoId = productId
        ventanaError = null
        ventanaTruncada = false
        ventanaCargando = true
        val desdeMs = RotacionStockHelper.inicioVentanaMs(HoraServidor.ahoraMs())

        ventanaJob = viewModelScope.launch {
            try {
                lecturaRepo.observarMovimientosVentana(clienteId, productId, desdeMs).collect { lista ->
                    movimientosVentana = lista
                    ventanaTruncada = lista.size >= ProductoDetalleLecturaRepository.TOPE_VENTANA_MOVIMIENTOS
                    ventanaCargando = false
                    ventanaError = null
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Un mes que no se pudo leer no es un mes sin ventas (R28/F6):
                // se guarda el estado honesto y la pantalla lo dice con su causa.
                movimientosVentana = emptyList()
                ventanaCargando = false
                ventanaTruncada = false
                ventanaError = AyudasDetalleProducto.traducirErrorKardex(e)
                android.util.Log.w(
                    "ProductDetailVM",
                    "Ventana de 30 días no disponible para $productId: ${e.localizedMessage}"
                )
            }
        }
        asegurarRitmoProveedor()
    }

    /**
     * Mide el ritmo real del proveedor con sus pedidos y recepciones.
     *
     * No pide ningún campo nuevo: usa `fechaEmisionMs` y la primera recepción
     * física de los pedidos históricos. Si el producto no tiene proveedor o no
     * hay pedidos, deja el ritmo en null y la tarjeta lo explica.
     */
    fun asegurarRitmoProveedor() {
        val product = (uiState as? ProductDetailState.Success)?.product ?: return
        val productId = product.indice
        // Se evita repetir una medición en curso o ya lograda. Si la anterior
        // falló, volver a entrar a Analítica la reintenta (R10/R28).
        if (ritmoProductoId == productId &&
            (ritmoJob?.isActive == true || ritmoError == null)
        ) {
            return
        }

        // La regla vive en una sola pieza: ficha primero; lotes solo si todos
        // coinciden. Elegir uno al azar mezclaría ritmos de compra.
        val proveedorId = ProveedorHabitualProducto.resolver(product)
        if (proveedorId.isBlank()) {
            ritmoJob?.cancel()
            ritmoProveedor = null
            ritmoCargando = false
            ritmoError = null
            ritmoProductoId = productId
            return
        }

        ritmoJob?.cancel()
        ritmoProductoId = productId
        ritmoProveedor = null
        ritmoError = null
        ritmoCargando = true
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank {
            SessionManager.sucursalId
        }.ifBlank { "principal" }

        ritmoJob = viewModelScope.launch {
            try {
                val pedidos = ritmoRepo.cargarPedidos(clienteId, sucursalId, proveedorId)
                ritmoProveedor = CalculadoraRitmoReposicion.calcular(pedidos)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                ritmoProveedor = null
                // Un fallo de lectura no es "sin historial" (R28/F6): se dice
                // la causa real y la tarjeta no finge que el proveedor es nuevo.
                ritmoError = AyudasDetalleProducto.traducirErrorKardex(e)
                android.util.Log.w(
                    "ProductDetailVM",
                    "Ritmo del proveedor no disponible para $productId: ${e.localizedMessage}"
                )
            } finally {
                ritmoCargando = false
            }
        }
    }

    /**
     * Detiene la medición del proveedor al salir de la ficha.
     */
    private fun detenerRitmoProveedor() {
        ritmoJob?.cancel()
        ritmoJob = null
        ritmoProductoId = null
        ritmoProveedor = null
        ritmoCargando = false
        ritmoError = null
    }

    /**
     * Corrige una devolución marcada como dañada/vencida cuando el producto
     * estaba en buen estado: devuelve la mercadería al lote y anula la merma.
     *
     * No toca el dinero reembolsado ni la nota de crédito.
     *
     * @param devolucionId Id real de la devolución.
     * @param productoId Producto a corregir.
     */
    fun corregirCondicionDevolucion(devolucionId: String, productoId: String) {
        if (corrigiendoDevolucion) return
        corrigiendoDevolucion = true
        viewModelScope.launch {
            try {
                correccionDevolucionRepo.corregir(
                    devolucionId = devolucionId,
                    productoId = productoId,
                    motivo = "el producto estaba en buen estado"
                ).onSuccess { r ->
                    val cantidad = if (r.cantidadComercial == 1) {
                        "1 ${r.empaque}"
                    } else {
                        "${r.cantidadComercial} ${r.empaque}"
                    }
                    val lote = r.lotes.ifBlank { "el lote original" }
                    publicarAviso(
                        "Devolución corregida: $cantidad volvió a $lote. La merma quedó anulada y el dinero no cambió."
                    )
                }.onFailure { error ->
                    publicarError(error, "corregir la devolución")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                publicarError(e, "corregir la devolución")
            } finally {
                corrigiendoDevolucion = false
            }
        }
    }

    /**
     * Trae los proveedores activos para elegirlos sin salir de la ficha.
     *
     * Se lee una sola vez por apertura; si falla, se dice la causa real y la
     * persona puede reintentar (R10/R28).
     */
    fun cargarProveedores() {
        if (cargandoProveedores || proveedoresDisponibles.isNotEmpty()) return
        cargandoProveedores = true
        proveedoresJob = viewModelScope.launch {
            try {
                proveedoresDisponibles = proveedorRepo.observarProveedores()
                    .first()
                    .filter { it.activo }
                    .sortedBy { it.nombre.lowercase() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                publicarError(e, "cargar los proveedores")
            } finally {
                cargandoProveedores = false
            }
        }
    }

    /**
     * Asigna el proveedor habitual al producto desde la ficha (R5.1).
     *
     * Después del vínculo se vuelve a medir el tiempo de entrega con ESE
     * proveedor: la medición anterior ya no representa nada.
     *
     * @param productoId Id real del producto abierto.
     * @param proveedor Proveedor activo elegido por la persona.
     */
    fun asignarProveedorHabitual(productoId: String, proveedor: Proveedor) {
        if (asignandoProveedor) return
        if (productoId.isBlank() || proveedor.id.isBlank()) return
        asignandoProveedor = true
        viewModelScope.launch {
            try {
                proveedorRepo.vincularProducto(productoId, proveedor.id, proveedor.nombre)
                    .onSuccess {
                        publicarAviso(
                            "Proveedor asignado: ${proveedor.nombre}. " +
                                "Ya puedes pedirle y la app medirá su tiempo de entrega."
                        )
                        ritmoProductoId = null
                        ritmoProveedor = null
                        ritmoError = null
                        asegurarRitmoProveedor()
                    }
                    .onFailure { error -> publicarError(error, "asignar el proveedor") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                publicarError(e, "asignar el proveedor")
            } finally {
                asignandoProveedor = false
            }
        }
    }

    /**
     * Reintenta el mes real tras una caída de red o un error del servidor (R10/R28).
     */
    fun reintentarVentanaAnalitica() {
        detenerVentanaAnalitica()
        asegurarVentanaAnalitica()
    }

    /**
     * Apaga la ventana del mes y limpia su estado (R8/F11).
     *
     * Se usa al cambiar de producto y al salir de la ficha: el mes de un
     * producto nunca se queda pintado sobre el siguiente ni escuchando solo.
     */
    private fun detenerVentanaAnalitica() {
        ventanaJob?.cancel()
        ventanaJob = null
        ventanaProductoId = null
        movimientosVentana = emptyList()
        ventanaCargando = false
        ventanaTruncada = false
        ventanaError = null
        detenerRitmoProveedor()
    }

    /**
     * Pone o quita la cuarentena con aviso al estado (lote9-1,4).
     *
     * Publica éxito o fallo traducido y bandera observable.
     *
     * @param productId Producto del lote.
     * @param lote Lote afectado.
     * @param ponerEnCuarentena Verdadero para congelar, falso para liberar.
     * @param cantidadAfectada Unidades movidas.
     * @param motivo Motivo en palabras de persona.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun cambiarBloqueoLote(productId: String, lote: LoteProducto, ponerEnCuarentena: Boolean, cantidadAfectada: Double = 0.0, motivo: String, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.bloqueoLote) return
        operacionesEnCurso = operacionesEnCurso.copy(bloqueoLote = true)
        // R9: misma intención = mismo ticket; el reintento no repite el movimiento.
        val op = idemPara(
            "B|$productId|${lote.numero}|$ponerEnCuarentena|$cantidadAfectada|$motivo",
            bloqueoPendiente
        )
        bloqueoPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "cambiar la cuarentena del lote")
            onComplete(Result.failure(sinSede))
            operacionesEnCurso = operacionesEnCurso.copy(bloqueoLote = false)
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val result = lotesRepo.cambiarBloqueoLote(
                    clienteId = clienteId,
                    productId = productId,
                    lote = lote,
                    ponerEnCuarentena = ponerEnCuarentena,
                    cantidadAfectada = cantidadAfectada,
                    motivo = motivo,
                    usuarioEmail = userEmail,
                    operacionId = op.idem
                )
                if (result.isSuccess) {
                    bloqueoPendiente = null
                    // La ficha permite hablar en presentaciones reales
                    // ("1 tableta en cuarentena"), no en cajas decimales.
                    val producto = (uiState as? ProductDetailState.Success)?.product
                    publicarAviso(
                        AyudasDetalleProducto.mensajeCuarentena(
                            cantidadAfectada = cantidadAfectada,
                            producto = producto,
                            ponerEnCuarentena = ponerEnCuarentena
                        )
                    )
                    viewModelScope.launch {
                        com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher
                            .evaluarProductosPostOperacion(
                                farmaciaId = clienteId,
                                sucursalId = SessionManager.sucursalIdEfectiva,
                                productIds = listOf(productId)
                            )
                    }
                } else {
                    publicarError(result.exceptionOrNull(), "cambiar la cuarentena del lote")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(bloqueoLote = false)
            }
        }
    }

    /**
     * Elige el lote que se vende primero con aviso al estado (lote9-1,4).
     *
     * @param productId Producto del lote.
     * @param loteId Lote elegido, o nulo para volver al orden por vencimiento.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun definirLotePrioritario(productId: String, loteId: String?, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.definirPrioritario) return
        operacionesEnCurso = operacionesEnCurso.copy(definirPrioritario = true)
        val op = idemPara("P|$productId|${loteId.orEmpty()}", prioridadPendiente)
        prioridadPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "elegir el lote prioritario")
            onComplete(Result.failure(sinSede))
            operacionesEnCurso = operacionesEnCurso.copy(definirPrioritario = false)
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val userRol = SessionManager.rol
        viewModelScope.launch {
            try {
                val result = lotesRepo.definirLotePrioritario(
                    clienteId = clienteId,
                    productId = productId,
                    loteId = loteId,
                    usuarioRol = userRol,
                    usuarioEmail = userEmail
                )
                if (result.isSuccess) {
                    prioridadPendiente = null
                    publicarAviso(if (loteId.isNullOrBlank()) "Orden por vencimiento restaurado" else "Este lote se venderá primero")
                } else {
                    publicarError(result.exceptionOrNull(), "elegir el lote prioritario")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(definirPrioritario = false)
            }
        }
    }

    /**
     * Entrega una muestra sin cobro y la registra en el Kardex (R3, R14, R25).
     *
     * La muestra no se vende: sale con su propio movimiento, su destino y el
     * nombre de quien la entregó. El valor de referencia es informativo y no
     * toca el margen ni el costo real.
     *
     * @param productId Producto del lote.
     * @param lote Lote de muestra.
     * @param cantidad Envases maestros que salen.
     * @param destino Código de [ReglasSalidaMuestra].
     * @param destinatario Nombre del profesional (obligatorio si el destino es profesional).
     * @param onComplete Aviso del resultado a la pantalla.
     */
    fun entregarMuestra(
        productId: String,
        lote: LoteProducto,
        cantidad: Double,
        destino: String,
        destinatario: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (operacionesEnCurso.entregaMuestra) return
        operacionesEnCurso = operacionesEnCurso.copy(entregaMuestra = true)
        val op = idemPara(
            "M|$productId|${lote.numero}|${String.format(Locale.US, "%.3f", cantidad)}|" +
                "${destino.trim().uppercase()}|${destinatario.trim().uppercase()}",
            muestraPendiente
        )
        muestraPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(entregaMuestra = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "entregar la muestra")
            onComplete(Result.failure(sinSede))
            return
        }
        val producto = (uiState as? ProductDetailState.Success)?.product
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        viewModelScope.launch {
            try {
                val cmd = ComandoOperacionCompras.SalidaMuestra(
                    operacionId = op.idem,
                    farmaciaId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = userEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = productId,
                    productoNombre = producto?.nombre ?: lote.numero,
                    empaque = producto?.empaque.orEmpty(),
                    loteNumero = lote.numero,
                    vencimiento = lote.vencimiento,
                    cantidad = cantidad,
                    destino = destino,
                    destinatario = destinatario,
                    valorReferencialUnitario = producto?.precioCompra ?: 0.0,
                    usuarioRol = SessionManager.rol
                )
                val res = aplicarSalidaMuestra.ejecutar(cmd)
                if (res.esExitosaOYaAplicada) {
                    muestraPendiente = null
                    publicarAviso("Muestra entregada y registrada en el Kardex")
                    onComplete(Result.success(Unit))
                } else {
                    val causa = when (res) {
                        is ResultadoOperacionFinanciera.Conflicto -> res.motivo
                        is ResultadoOperacionFinanciera.ErrorPermanente -> res.causa
                        is ResultadoOperacionFinanciera.ErrorReintentable -> res.causa
                        is ResultadoOperacionFinanciera.Desconocido -> res.motivo
                        is ResultadoOperacionFinanciera.Cancelada -> res.motivo
                        else -> "No se pudo registrar la entrega de la muestra."
                    }
                    val err = IllegalStateException(causa)
                    publicarError(err, "entregar la muestra")
                    onComplete(Result.failure(err))
                }
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(entregaMuestra = false)
            }
        }
    }

    /**
     * Da de baja las unidades retenidas de un lote comprado (merma con costo).
     *
     * Descuenta primero lo retenido y deja el asiento de merma con su costo
     * real. No libera nada a la venta.
     *
     * @param productId Producto del lote.
     * @param lote Lote con unidades en cuarentena.
     * @param motivo Motivo auditables de la baja.
     * @param onComplete Resultado de la operación para la pantalla.
     */
    fun darDeBajaRetenido(
        productId: String,
        lote: LoteProducto,
        motivo: String,
        cantidad: Double = if (lote.retiroLoteActivo) {
            (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
        } else {
            lote.cantidadBloqueada
        },
        onComplete: (ResultadoOperacionFinanciera) -> Unit
    ) {
        val maximoPermitido = if (lote.retiroLoteActivo) {
            (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
        } else {
            lote.cantidadBloqueada.coerceAtLeast(0.0)
        }
        val cantFinal = cantidad.coerceIn(0.0, maximoPermitido)
        if (operacionesEnCurso.bajaRetenido) return
        operacionesEnCurso = operacionesEnCurso.copy(bajaRetenido = true)
        val op = idemPara(
            "B|$productId|${lote.numero}|${String.format(Locale.US, "%.3f", cantFinal)}|$motivo",
            bajaRetenidoPendiente
        )
        bajaRetenidoPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(bajaRetenido = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "dar de baja la retención")
            onComplete(
                ResultadoOperacionFinanciera.ErrorPermanente(
                    sinSede,
                    "No hay una farmacia activa. Vuelve a iniciar sesión."
                )
            )
            return
        }
        val producto = (uiState as? ProductDetailState.Success)?.product
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        viewModelScope.launch {
            try {
                val cmd = ComandoOperacionCompras.SalidaAjuste(
                    operacionId = op.idem,
                    farmaciaId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = userEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = productId,
                    productoNombre = producto?.nombre ?: lote.numero,
                    loteNumero = lote.numero,
                    cantidad = cantFinal,
                    tipo = "MERMA",
                    motivo = motivo,
                    usuarioRol = SessionManager.rol
                )
                val res = aplicarSalidaAjuste.ejecutar(cmd)
                if (res.esExitosaOYaAplicada) {
                    bajaRetenidoPendiente = null
                    val actual = uiState as? ProductDetailState.Success
                    if (actual != null && actual.product.indice == productId) {
                        val lotesAct = actual.product.lotes.toMutableMap()
                        val claveLote = lotesAct.entries.firstOrNull {
                            it.value.numero.equals(lote.numero, ignoreCase = true) ||
                                (lote.loteId.isNotBlank() && it.key == lote.loteId)
                        }?.key
                        if (claveLote != null) {
                            val prevLote = lotesAct[claveLote]!!
                            val descBloq = minOf(prevLote.cantidadBloqueada, cantFinal)
                            val nuevaBloq = (prevLote.cantidadBloqueada - descBloq).coerceAtLeast(0.0)
                            val restoDisp = (cantFinal - descBloq).coerceAtLeast(0.0)
                            val nuevaDisp = (prevLote.cantidad - restoDisp).coerceAtLeast(0.0)
                            lotesAct[claveLote] = prevLote.copy(
                                cantidad = nuevaDisp,
                                cantidadBloqueada = nuevaBloq
                            )
                            val prodAct = actual.product.copy(loteInfo = actual.product.loteInfo.copy(lotes = lotesAct))
                            uiState = actual.copy(product = prodAct)
                            PerfTracker.cachedDetailProduct = prodAct
                        }
                    }
                    publicarAviso("Retención resuelta: baja registrada y stock actualizado")
                } else {
                    val causa = when (res) {
                        is ResultadoOperacionFinanciera.Conflicto -> res.motivo
                        is ResultadoOperacionFinanciera.ErrorPermanente -> res.causa
                        is ResultadoOperacionFinanciera.ErrorReintentable -> res.causa
                        is ResultadoOperacionFinanciera.Desconocido -> res.motivo
                        is ResultadoOperacionFinanciera.Cancelada -> res.motivo
                        else -> "No se pudo dar de baja la retención."
                    }
                    publicarError(IllegalStateException(causa), "dar de baja la retención")
                }
                onComplete(res)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(bajaRetenido = false)
            }
        }
    }

    /**
     * Registra la devolución al proveedor con aviso al estado (lote9-1,4).
     *
     * @param productId Producto devuelto.
     * @param lote Lote devuelto.
     * @param cantidadDevuelta Unidades que vuelven al proveedor.
     * @param guiaRetiro Guía de retiro.
     * @param notaCredito Nota de crédito asociada.
     * @param motivo Motivo en palabras de persona.
     * @param modalidadCompensacion Cómo compensa el proveedor.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun registrarDevolucionProveedor(
        productId: String,
        lote: LoteProducto,
        cantidadDevuelta: Double,
        guiaRetiro: String,
        notaCredito: String,
        motivo: String,
        modalidadCompensacion: String,
        onComplete: (ResultadoOperacionFinanciera) -> Unit
    ) {
        if (operacionesEnCurso.devolucion) return
        operacionesEnCurso = operacionesEnCurso.copy(devolucion = true)
        val op = idemPara(
            "D|$productId|${lote.numero}|$cantidadDevuelta|$guiaRetiro|$notaCredito|$motivo|$modalidadCompensacion",
            devolucionPendiente
        )
        devolucionPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(devolucion = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "registrar la devolución")
            onComplete(ResultadoOperacionFinanciera.ErrorPermanente(sinSede, "No hay una farmacia activa. Vuelve a iniciar sesión."))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val notaPrevia = notaCredito.trim()
                if (notaPrevia.isNotBlank() &&
                    modalidadCompensacion == com.app.administradorfarmadon.inventario.compartido.logica.CompensacionProveedor.NOTA_CREDITO.clave
                ) {
                    val duplicadaMsg = devolucionRepo.verificarNotaCreditoDuplicada(
                        clienteId = clienteId,
                        sucursalId = SessionManager.sucursalIdEfectiva,
                        numeroNota = notaPrevia,
                        facturaNumero = lote.nroFactura.trim()
                    )
                    if (duplicadaMsg != null) {
                        devolucionPendiente = null
                        operacionesEnCurso = operacionesEnCurso.copy(devolucion = false)
                        val errDup = IllegalStateException(duplicadaMsg)
                        publicarError(errDup, "registrar la nota de crédito")
                        onComplete(ResultadoOperacionFinanciera.ErrorPermanente(errDup, duplicadaMsg))
                        return@launch
                    }
                }
                // La factura manda: si el comprobante dice crédito o contado, el
                // reclamo lo recuerda así. El lote puede haber quedado viejo.
                val facturaReal = try {
                    facturasRepo.buscarPorNumeroExacto(lote.nroFactura.trim())
                        .getOrNull()
                        ?.firstOrNull()
                } catch (e: Exception) {
                    null
                }
                val cmd = ComandoOperacionCompras.RegistrarDevolucionProveedor(
                    operacionId = op.idem,
                    farmaciaId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = userEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = productId,
                    loteNumero = lote.numero,
                    cantidadDevuelta = cantidadDevuelta,
                    guiaRetiro = guiaRetiro,
                    motivo = motivo,
                    modalidadCompensacion = modalidadCompensacion,
                    condicionPagoFactura = facturaReal?.condicionPago ?: lote.condicionPago,
                    vencimientoPagoFactura = facturaReal?.fechaVencimientoPago
                        ?: lote.fechaVencimientoPago,
                    usuarioRol = SessionManager.rol
                )
                val res = aplicarDevolucion.ejecutar(cmd)
                when (res) {
                    is ResultadoOperacionFinanciera.Aplicada -> {
                        devolucionPendiente = null
                        val notaLimpia = notaCredito.trim()
                        if (notaLimpia.isNotBlank() &&
                            modalidadCompensacion == com.app.administradorfarmadon.inventario.compartido.logica.CompensacionProveedor.NOTA_CREDITO.clave
                        ) {
                            val prod = (uiState as? ProductDetailState.Success)?.product
                            val costoUnit = lote.costoCompraUnitario.takeIf { it > 0.0 }
                                ?: lote.costoUltimoIngresoUnitario
                            val montoNota = cantidadDevuelta * costoUnit
                            val reclamoCreado = ExpedienteReclamoProveedor(
                                id = op.idem,
                                productoId = productId,
                                productoNombre = prod?.nombre ?: lote.numero,
                                loteNumero = lote.numero,
                                proveedorId = lote.proveedorId,
                                proveedorNombre = lote.proveedorNombre,
                                facturaOrigen = lote.nroFactura.trim(),
                                cantidadDevuelta = cantidadDevuelta,
                                montoTotal = montoNota
                            )
                            val cierreNota = devolucionRepo.resolverReclamo(
                                productId = productId,
                                reclamo = reclamoCreado,
                                resolucion = EstadoReclamoProveedor.RESOLUCION_NOTA_CREDITO,
                                detalle = "Nota de crédito $notaLimpia aplicada al devolver",
                                clienteId = clienteId,
                                sucursalId = SessionManager.sucursalIdEfectiva,
                                facturaId = facturaReal?.id.orEmpty(),
                                notaCreditoNumero = notaLimpia,
                                montoNota = montoNota,
                                productoNombre = reclamoCreado.productoNombre,
                                loteNumero = lote.numero,
                                cantidad = cantidadDevuelta,
                                cantidadTexto = prod?.let {
                                    FormatoCantidadInventario.formatear(cantidadDevuelta, it)
                                } ?: "$cantidadDevuelta",
                                usuarioNombre = SessionManager.nombreUsuario,
                                usuarioEmail = userEmail
                            )
                            if (cierreNota.isSuccess) {
                                publicarAviso("Devolución y nota de crédito $notaLimpia aplicadas a la factura.")
                            } else {
                                publicarAviso("Devolución registrada. La nota de crédito quedó pendiente en Reclamos: ${cierreNota.exceptionOrNull()?.message.orEmpty()}")
                            }
                        } else {
                            publicarAviso(res.mensaje.ifBlank { "Devolución registrada; stock actualizado." })
                        }
                    }
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        devolucionPendiente = null
                        publicarAviso(res.mensaje.ifBlank { "Esta devolución ya estaba registrada; el stock no se descontó otra vez." })
                    }
                    is ResultadoOperacionFinanciera.ErrorReintentable -> {
                        publicarError(res.error, "registrar la devolución")
                    }
                    is ResultadoOperacionFinanciera.Conflicto -> {
                        // La causa real manda: se conserva el motivo y se suma el paso.
                        avisoOperacion = AvisoOperacion(
                            mensaje = "${res.motivo} Revisa el inventario actual.",
                            esError = true
                        )
                        devolucionPendiente = null
                    }
                    is ResultadoOperacionFinanciera.ErrorPermanente -> {
                        publicarError(res.error, "registrar la devolución")
                        devolucionPendiente = null
                    }
                    is ResultadoOperacionFinanciera.Pendiente -> {
                        // En proceso: la clave SE CONSERVA, el reintento usa la misma identidad.
                        avisoOperacion = AvisoOperacion(
                            mensaje = TraductorErroresHumanos.pendienteSinConfirmar(res.mensaje, "la devolución").texto(),
                            esError = true
                        )
                    }
                    is ResultadoOperacionFinanciera.Desconocido -> {
                        // Sin confirmar: la clave SE CONSERVA, el reintento usa la misma identidad.
                        avisoOperacion = AvisoOperacion(
                            mensaje = TraductorErroresHumanos.pendienteSinConfirmar(res.motivo, "la devolución").texto(),
                            esError = true
                        )
                    }
                    is ResultadoOperacionFinanciera.Cancelada -> {
                        publicarError(IllegalStateException(res.motivo.ifBlank { "Devolución cancelada." }), "registrar la devolución")
                        devolucionPendiente = null
                    }
                }
                onComplete(res)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(devolucion = false)
            }
        }
    }

    /**
     * Registra el canje con aviso al estado (lote9-1,4).
     *
     * @param productId Producto del canje.
     * @param loteOrigen Lote que sale.
     * @param cantidadCanjeada Unidades canjeadas.
     * @param nuevoLoteNumero Lote nuevo que entra.
     * @param nuevoVencimiento Vencimiento del lote nuevo.
     * @param guiaCanje Guía del canje.
     * @param motivo Motivo en palabras de persona.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun registrarCanjeProducto(
        productId: String,
        loteOrigen: LoteProducto,
        cantidadCanjeada: Double,
        nuevoLoteNumero: String,
        nuevoVencimiento: String,
        guiaCanje: String,
        motivo: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (operacionesEnCurso.canje) return
        operacionesEnCurso = operacionesEnCurso.copy(canje = true)
        val op = idemPara(
            "C|$productId|${loteOrigen.numero}|$cantidadCanjeada|$nuevoLoteNumero|$nuevoVencimiento|$guiaCanje|$motivo",
            canjePendiente
        )
        canjePendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(canje = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "registrar el canje")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val cmd = ComandoOperacionCompras.RegistrarCanjeProducto(
                    operacionId = op.idem,
                    farmaciaId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = userEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = productId,
                    loteOrigenNumero = loteOrigen.numero,
                    cantidadCanjeada = cantidadCanjeada,
                    nuevoLoteNumero = nuevoLoteNumero,
                    nuevoVencimiento = nuevoVencimiento,
                    guiaCanje = guiaCanje,
                    motivo = motivo,
                    usuarioRol = SessionManager.rol
                )
                val res = aplicarCanje.ejecutar(cmd)
                val result = when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        canjePendiente = null
                        Result.success(Unit)
                    }
                    is ResultadoOperacionFinanciera.Conflicto ->
                        Result.failure(IllegalStateException(res.motivo))
                    is ResultadoOperacionFinanciera.ErrorReintentable ->
                        Result.failure(res.error)
                    is ResultadoOperacionFinanciera.ErrorPermanente ->
                        Result.failure(res.error)
                    is ResultadoOperacionFinanciera.Pendiente ->
                        Result.failure(IllegalStateException(res.mensaje.ifBlank { "Canje en proceso de confirmación." }))
                    is ResultadoOperacionFinanciera.Desconocido ->
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Estado desconocido del canje." }))
                    is ResultadoOperacionFinanciera.Cancelada ->
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Canje cancelado." }))
                }
                if (result.isSuccess) {
                    publicarAviso("Canje registrado")
                } else {
                    publicarError(result.exceptionOrNull(), "registrar el canje")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(canje = false)
            }
        }
    }

    /**
     * Corrige el vencimiento con aviso al estado (lote9-1,4).
     *
     * @param productId Producto del lote.
     * @param lote Lote corregido.
     * @param nuevoVencimiento Nueva fecha en palabras simples.
     * @param motivo Motivo en palabras de persona.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun corregirVencimientoLote(productId: String, lote: LoteProducto, nuevoVencimiento: String, motivo: String, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.correccionVencimiento) return
        operacionesEnCurso = operacionesEnCurso.copy(correccionVencimiento = true)
        // R9: misma intención = mismo ticket; el reintento no repite el asiento.
        val op = idemPara(
            "V|$productId|${lote.numero}|$nuevoVencimiento|$motivo",
            correccionPendiente
        )
        correccionPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(correccionVencimiento = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "corregir el vencimiento")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        viewModelScope.launch {
            try {
                val result = lotesRepo.corregirVencimientoLote(clienteId, productId, lote, nuevoVencimiento, motivo, userEmail, operacionId = op.idem)
                if (result.isSuccess) {
                    correccionPendiente = null
                    publicarAviso("Vencimiento corregido a $nuevoVencimiento")
                } else {
                    publicarError(result.exceptionOrNull(), "corregir el vencimiento")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(correccionVencimiento = false)
            }
        }
    }

    /**
     * Corrige el costo unitario del lote con aviso al estado.
     *
     * @param productId Producto del lote.
     * @param lote Lote corregido.
     * @param nuevoCosto Costo unitario nuevo ya validado por la pantalla.
     * @param motivo Motivo en palabras de persona.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun corregirCostoUnitarioLote(productId: String, lote: LoteProducto, nuevoCosto: Double, motivo: String, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.correccionCosto) return
        operacionesEnCurso = operacionesEnCurso.copy(correccionCosto = true)
        // R9: misma intención = mismo ticket; el reintento no repite el asiento.
        val op = idemPara(
            "C|$productId|${lote.numero}|$nuevoCosto|$motivo",
            costoPendiente
        )
        costoPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(correccionCosto = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "corregir el costo")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        viewModelScope.launch {
            try {
                val result = lotesRepo.corregirCostoUnitarioLote(clienteId, productId, lote, nuevoCosto, motivo, userEmail, operacionId = op.idem)
                if (result.isSuccess) {
                    costoPendiente = null
                    publicarAviso("Costo corregido a S/ " + String.format(java.util.Locale.US, "%.2f", nuevoCosto))
                } else {
                    publicarError(result.exceptionOrNull(), "corregir el costo")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(correccionCosto = false)
            }
        }
    }

    /**
     * Corrige el proveedor del lote con aviso al estado.
     *
     * @param productId Producto del lote.
     * @param lote Lote corregido.
     * @param proveedorId Id del proveedor elegido (puede ir vacío si solo se conoce el nombre).
     * @param proveedorNombre Nombre del proveedor elegido.
     * @param motivo Motivo en palabras de persona.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun corregirProveedorLote(productId: String, lote: LoteProducto, proveedorId: String, proveedorNombre: String, motivo: String, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.correccionProveedor) return
        operacionesEnCurso = operacionesEnCurso.copy(correccionProveedor = true)
        // R9: misma intención = mismo ticket; el reintento no repite el asiento.
        val op = idemPara(
            "P|$productId|${lote.numero}|$proveedorId|$proveedorNombre|$motivo",
            proveedorLotePendiente
        )
        proveedorLotePendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(correccionProveedor = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "corregir el proveedor")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        viewModelScope.launch {
            try {
                val result = lotesRepo.corregirProveedorLote(clienteId, productId, lote, proveedorId, proveedorNombre, motivo, userEmail, operacionId = op.idem)
                if (result.isSuccess) {
                    proveedorLotePendiente = null
                    publicarAviso("Proveedor del lote actualizado")
                } else {
                    publicarError(result.exceptionOrNull(), "corregir el proveedor")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(correccionProveedor = false)
            }
        }
    }

    /**
     * Guarda la nota libre (observaciones) del lote con aviso al estado.
     *
     * Es un set idempotente: no lleva ticket porque guardar el mismo texto
     * dos veces no duplica nada.
     *
     * @param productId Producto del lote.
     * @param lote Lote anotado.
     * @param observaciones Texto de la nota (vacío = borrar la nota).
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun guardarObservacionesLote(productId: String, lote: LoteProducto, observaciones: String, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.guardandoObservaciones) return
        operacionesEnCurso = operacionesEnCurso.copy(guardandoObservaciones = true)
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(guardandoObservaciones = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "guardar la nota")
            onComplete(Result.failure(sinSede))
            return
        }
        viewModelScope.launch {
            try {
                val result = lotesRepo.guardarObservacionesLote(clienteId, productId, lote, observaciones)
                if (result.isSuccess) {
                    publicarAviso(
                        if (observaciones.trim().isBlank()) "Nota del lote borrada" else "Nota del lote guardada"
                    )
                } else {
                    publicarError(result.exceptionOrNull(), "guardar la nota")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(guardandoObservaciones = false)
            }
        }
    }

    /**
     * Anula el ingreso con aviso al estado (lote9-1,4).
     *
     * @param productId Producto del lote.
     * @param lote Lote anulado.
     * @param motivo Motivo en palabras de persona.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun anularIngreso(productId: String, lote: LoteProducto, motivo: String, onComplete: (Result<Unit>) -> Unit) {
        if (operacionesEnCurso.anular) return
        operacionesEnCurso = operacionesEnCurso.copy(anular = true)
        val op = idemPara("A|$productId|${lote.numero}|$motivo", anularPendiente)
        anularPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(anular = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "anular el ingreso")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val cmd = ComandoOperacionCompras.CorregirIngresoDirecto(
                    operacionId = op.idem,
                    farmaciaId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = userEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = productId,
                    loteNumero = lote.numero,
                    motivo = motivo,
                    usuarioRol = SessionManager.rol
                )
                val res = aplicarCorreccionIngreso.ejecutar(cmd)
                val result = when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        anularPendiente = null
                        Result.success(Unit)
                    }
                    is ResultadoOperacionFinanciera.Conflicto ->
                        Result.failure(IllegalStateException(res.motivo))
                    is ResultadoOperacionFinanciera.ErrorReintentable ->
                        Result.failure(res.error)
                    is ResultadoOperacionFinanciera.ErrorPermanente ->
                        Result.failure(res.error)
                    is ResultadoOperacionFinanciera.Pendiente ->
                        Result.failure(IllegalStateException(res.mensaje.ifBlank { "Corrección en proceso de confirmación." }))
                    is ResultadoOperacionFinanciera.Desconocido ->
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Estado desconocido de la corrección." }))
                    is ResultadoOperacionFinanciera.Cancelada ->
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Corrección cancelada." }))
                }
                if (result.isSuccess) {
                    publicarAviso("Lote anulado")
                } else {
                    publicarError(result.exceptionOrNull(), "anular el ingreso")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(anular = false)
            }
        }
    }

    /**
     * Guarda precios con aviso al estado (lote9-1,4).
     *
     * Lleva ticket único por intención (R9): reintentar el mismo borrador tras
     * un parpadeo de red reusa el ticket y el servidor responde éxito porque el
     * cambio ya estaba aplicado, sin duplicar el Kardex ni inventar un choque
     * entre usuarios.
     *
     * @param productId Producto de los precios.
     * @param presentaciones Presentaciones nuevas.
     * @param presentacionesOriginales Presentaciones antes de editar.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun guardarPresentacionesYPrecios(
        productId: String,
        presentaciones: List<PresentacionProducto>,
        presentacionesOriginales: List<PresentacionProducto> = emptyList(),
        presentacionConteoId: String = "",
        presentacionConteoOriginal: String = "",
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (operacionesEnCurso.guardandoPrecios) return
        operacionesEnCurso = operacionesEnCurso.copy(guardandoPrecios = true)
        // R9: misma intención = mismo ticket; intención distinta = ticket nuevo.
        val op = idemPara(
            HuellaPresentacionesPrecios.calcular(productId, presentaciones, presentacionConteoId),
            preciosPendiente
        )
        preciosPendiente = op
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(guardandoPrecios = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "guardar los precios")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val result = preciosRepo.guardarPresentacionesYPrecios(
                    clienteId = clienteId,
                    productId = productId,
                    presentaciones = presentaciones,
                    usuarioEmail = userEmail,
                    presentacionesOriginales = presentacionesOriginales,
                    operacionId = op.idem,
                    presentacionConteoId = presentacionConteoId,
                    presentacionConteoOriginal = presentacionConteoOriginal
                )
                if (result.isSuccess) {
                    preciosPendiente = null
                    publicarAviso("Precios actualizados")
                } else {
                    publicarError(result.exceptionOrNull(), "guardar los precios")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(guardandoPrecios = false)
            }
        }
    }

    private var ubicacionesJob: Job? = null

    var ubicacionesDisponibles by mutableStateOf<List<String>>(emptyList())
        private set

    fun cargarCatalogoUbicaciones() {
        if (ubicacionesJob?.isActive == true) return
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) return
        ubicacionesJob?.cancel()
        ubicacionesJob = viewModelScope.launch {
            lecturaRepo.observarCatalogoUbicaciones(clienteId).collect { lista ->
                ubicacionesDisponibles = lista
            }
        }
    }

    suspend fun generarCodigoInternoUnico(): String {
        val clienteId = SessionManager.clienteIdGarantizado
        return lecturaRepo.generarCodigoInternoUnico(clienteId)
    }

    suspend fun buscarDuplicadoCodigo(codigo: String, currentProductId: String): String? {
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) return null
        return lecturaRepo.buscarDuplicadoCodigoBarras(clienteId, codigo, currentProductId)
    }

    /**
     * Guarda configuración con aviso al estado (lote9-1,4).
     *
     * @param productId Producto configurado.
     * @param ubicacion Ubicación en el almacén.
     * @param stockMinimo Mínimo en palabras simples.
     * @param activo Verdadero si sigue a la venta.
     */
    private data class SolicitudConfiguracion(
        val productId: String,
        /** Ajustes que la persona tocó: son los únicos que se escribirán. */
        val campos: Set<CampoConfiguracion>,
        val ubicacion: String,
        val stockMinimo: Double,
        val activo: Boolean,
        val diasAlertaVencimiento: Int,
        val nuevoCodigo: String?,
        val ubicacionSecundaria: String,
        val callbacks: MutableList<(Result<Unit>) -> Unit> = mutableListOf()
    )

    private var solicitudConfigPendiente: SolicitudConfiguracion? = null

    /**
     * Guarda configuración operativa y de logística del producto.
     * Implementa cola secuencial de consolidación: si el usuario modifica múltiples ajustes
     * rápidamente mientras la red responde, el último cambio no se descarta sino que se
     * ejecuta inmediatamente después, garantizando que todo cambio se guarde y que [onComplete]
     * siempre se invoque (R9, R10, R26).
     *
     * @param productId Producto a configurar.
     * @param campos Ajustes que la persona tocó: se escriben solo esos.
     * @param ubicacion Primera ubicación (mostrador).
     * @param stockMinimo Alerta de stock crítico.
     * @param activo Si está habilitado para la venta.
     * @param diasAlertaVencimiento Días de aviso previo.
     * @param nuevoCodigo Código nuevo, si cambia.
     * @param ubicacionSecundaria Segunda ubicación.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun guardarConfiguracionYLogistica(
        productId: String,
        campos: Set<CampoConfiguracion>,
        ubicacion: String,
        stockMinimo: Double,
        activo: Boolean,
        diasAlertaVencimiento: Int = AlertaVencimiento.DIAS_AVISO_DEFECTO,
        nuevoCodigo: String? = null,
        ubicacionSecundaria: String = "",
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (operacionesEnCurso.guardandoConfig) {
            val pendienteActual = solicitudConfigPendiente
            if (pendienteActual != null && pendienteActual.productId == productId) {
                pendienteActual.callbacks.add(onComplete)
                solicitudConfigPendiente = pendienteActual.copy(
                    // Se ACUMULAN las intenciones: si dos ajustes se cambian mientras
                    // la red responde, el que espera no pierde el del anterior.
                    campos = pendienteActual.campos + campos,
                    ubicacion = ubicacion,
                    stockMinimo = stockMinimo,
                    activo = activo,
                    diasAlertaVencimiento = diasAlertaVencimiento,
                    nuevoCodigo = nuevoCodigo ?: pendienteActual.nuevoCodigo,
                    ubicacionSecundaria = ubicacionSecundaria
                )
            } else {
                solicitudConfigPendiente = SolicitudConfiguracion(
                    productId = productId,
                    campos = campos,
                    ubicacion = ubicacion,
                    stockMinimo = stockMinimo,
                    activo = activo,
                    diasAlertaVencimiento = diasAlertaVencimiento,
                    nuevoCodigo = nuevoCodigo,
                    ubicacionSecundaria = ubicacionSecundaria,
                    callbacks = mutableListOf(onComplete)
                )
            }
            return
        }

        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "guardar la configuración")
            onComplete(Result.failure(sinSede))
            return
        }

        // Optimización en vivo inmediata del catálogo local
        if (ubicacion.isNotBlank()) {
            ubicacionesDisponibles = (ubicacionesDisponibles + ubicacion.trim()).filter { it.isNotBlank() }.distinct().sorted()
        }
        if (ubicacionSecundaria.isNotBlank()) {
            ubicacionesDisponibles = (ubicacionesDisponibles + ubicacionSecundaria.trim()).filter { it.isNotBlank() }.distinct().sorted()
        }

        val inicial = SolicitudConfiguracion(
            productId = productId,
            campos = campos,
            ubicacion = ubicacion,
            stockMinimo = stockMinimo,
            activo = activo,
            diasAlertaVencimiento = diasAlertaVencimiento,
            nuevoCodigo = nuevoCodigo,
            ubicacionSecundaria = ubicacionSecundaria,
            callbacks = mutableListOf(onComplete)
        )
        operacionesEnCurso = operacionesEnCurso.copy(guardandoConfig = true)
        ejecutarGuardadoConfiguracion(inicial)
    }

    private fun ejecutarGuardadoConfiguracion(solicitud: SolicitudConfiguracion) {
        val clienteId = SessionManager.clienteIdGarantizado
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            try {
                val result = preciosRepo.guardarConfiguracionYLogistica(
                    clienteId = clienteId,
                    productId = solicitud.productId,
                    campos = solicitud.campos,
                    ubicacion = solicitud.ubicacion,
                    stockMinimo = solicitud.stockMinimo,
                    activo = solicitud.activo,
                    diasAlertaVencimiento = solicitud.diasAlertaVencimiento,
                    usuarioEmail = userEmail,
                    nuevoCodigo = solicitud.nuevoCodigo,
                    ubicacionSecundaria = solicitud.ubicacionSecundaria
                )
                if (result.isSuccess) {
                    cargarCatalogoUbicaciones()
                    publicarAviso("Configuración guardada")
                } else {
                    publicarError(result.exceptionOrNull(), "guardar la configuración")
                }
                solicitud.callbacks.forEach { cb -> cb(result) }
            } finally {
                val siguiente = solicitudConfigPendiente
                if (siguiente != null && siguiente.productId == solicitud.productId) {
                    solicitudConfigPendiente = null
                    ejecutarGuardadoConfiguracion(siguiente)
                } else {
                    solicitudConfigPendiente = null
                    operacionesEnCurso = operacionesEnCurso.copy(guardandoConfig = false)
                }
            }
        }
    }

    /**
     * Enciende o apaga el ajuste automático del producto.
     *
     * @param productId Producto.
     * @param activa Nueva preferencia.
     * @param onComplete Aviso del resultado.
     */
    fun cambiarConfiguracionAutomatica(
        productId: String,
        activa: Boolean,
        onComplete: (Result<Unit>) -> Unit
    ) {
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "cambiar el ajuste automático")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        viewModelScope.launch {
            val result = preciosRepo.cambiarConfiguracionAutomatica(
                clienteId = clienteId,
                productId = productId,
                activa = activa,
                usuarioEmail = userEmail
            )
            if (result.isSuccess) {
                publicarAviso(if (activa) "Ajuste automático activado" else "Ajuste automático desactivado")
            } else {
                publicarError(result.exceptionOrNull(), "cambiar el ajuste automático")
            }
            onComplete(result)
        }
    }

    /**
     * Aplica la sugerencia automática con verificación de concurrencia.
     *
     * @param productId Producto.
     * @param stockMinimo Mínimo sugerido.
     * @param diasAlertaVencimiento Aviso sugerido.
     * @param esperadoStock Mínimo que la pantalla usó para calcular.
     * @param esperadoDias Días que la pantalla usó para calcular.
     * @param motivo Explicación del ajuste.
     * @param onComplete Aviso del resultado.
     */
    fun aplicarConfiguracionAutomatica(
        productId: String,
        stockMinimo: Double,
        diasAlertaVencimiento: Int,
        esperadoStock: Double,
        esperadoDias: Int,
        motivo: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "aplicar el ajuste automático")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        operacionesEnCurso = operacionesEnCurso.copy(guardandoConfig = true)
        viewModelScope.launch {
            try {
                val result = preciosRepo.aplicarConfiguracionAutomatica(
                    clienteId = clienteId,
                    productId = productId,
                    stockMinimo = stockMinimo,
                    diasAlertaVencimiento = diasAlertaVencimiento,
                    esperadoStock = esperadoStock,
                    esperadoDias = esperadoDias,
                    motivo = motivo,
                    usuarioEmail = userEmail
                )
                if (result.isSuccess) {
                    publicarAviso("Ajuste automático aplicado")
                } else {
                    publicarError(result.exceptionOrNull(), "aplicar el ajuste automático")
                }
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(guardandoConfig = false)
            }
        }
    }

    /**
     * Elimina el producto con aviso al estado (lote9-1,4).
     *
     * @param productId Producto eliminado.
     * @param motivo Motivo en palabras de persona (mínimo 10 letras).
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun eliminarProductoDefinitivo(
        productId: String,
        motivo: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (operacionesEnCurso.eliminando) {
            onComplete(Result.failure(IllegalStateException("Ya hay una eliminación en curso. Espera a que termine.")))
            return
        }
        // El panel lateral es dueño del feedback de este flujo (progreso y
        // error en su sitio): aquí no se publica el banner superior.
        if (motivo.trim().length < 10) {
            val corto = IllegalArgumentException("El motivo debe tener al menos 10 caracteres.")
            onComplete(Result.failure(corto))
            return
        }
        operacionesEnCurso = operacionesEnCurso.copy(eliminando = true)
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            operacionesEnCurso = operacionesEnCurso.copy(eliminando = false)
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        progresoBorrado = null
        viewModelScope.launch {
            try {
                val result = preciosRepo.eliminarProductoDefinitivo(
                    clienteId = clienteId,
                    productId = productId,
                    motivo = motivo,
                    usuarioEmail = userEmail,
                    onProgreso = { progresoBorrado = it }
                )
                onComplete(result)
            } finally {
                operacionesEnCurso = operacionesEnCurso.copy(eliminando = false)
            }
        }
    }

    /**
     * Cierra un expediente de reclamo al proveedor con su resultado real.
     *
     * @param reclamo Expediente a cerrar.
     * @param resolucion Resultado (nota de crédito, reposición o rechazo).
     * @param detalle Explicación para la auditoría.
     * @param onComplete Aviso al que llamó.
     */
    /**
     * Cierra un expediente de reclamo al proveedor registrando el reembolso de dinero,
     * opcionalmente ingresando el efectivo al turno abierto de Caja.
     */
    fun registrarReembolsoProveedor(
        reclamo: ExpedienteReclamoProveedor,
        medioLabel: String,
        referencia: String,
        entrarACaja: Boolean,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (resolviendoReclamo) return
        resolviendoReclamo = true
        viewModelScope.launch {
            if (entrarACaja) {
                val cajaRes = com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository()
                    .registrarMovimientoManual(
                        tipo = com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja.TIPO_INGRESO,
                        monto = reclamo.montoTotal,
                        motivo = "Reembolso proveedor",
                        observacion = "Reembolso ${reclamo.productoNombre} · Lote ${reclamo.loteNumero}".take(120),
                        idempotenciaId = "REEMBOLSO-${reclamo.id}"
                    )
                if (cajaRes.isFailure) {
                    resolviendoReclamo = false
                    val err = cajaRes.exceptionOrNull()
                        ?: IllegalStateException("No se pudo registrar el ingreso en Caja.")
                    publicarError(err, "ingresar el reembolso a Caja")
                    onComplete(Result.failure(err))
                    return@launch
                }
            }

            val refLimpia = referencia.trim()
            val detalleAuditable = buildString {
                append("Reembolso por $medioLabel")
                if (refLimpia.isNotBlank()) append(" (Op. $refLimpia)")
                val usuario = SessionManager.nombreUsuario.trim()
                if (usuario.isNotBlank()) append(" · Recibido por $usuario")
            }

            val res = devolucionRepo.resolverReclamo(
                productId = reclamo.productoId,
                reclamo = reclamo,
                resolucion = EstadoReclamoProveedor.RESOLUCION_REEMBOLSO,
                detalle = detalleAuditable,
                clienteId = SessionManager.clienteIdGarantizado,
                sucursalId = SessionManager.sucursalIdEfectiva,
                facturaId = "",
                notaCreditoNumero = "",
                montoNota = reclamo.montoTotal,
                productoNombre = reclamo.productoNombre,
                loteNumero = reclamo.loteNumero,
                cantidad = reclamo.cantidadDevuelta,
                cantidadTexto = "",
                usuarioNombre = SessionManager.nombreUsuario,
                usuarioEmail = SessionManager.email
            )
            resolviendoReclamo = false
            if (res.isSuccess) {
                publicarAviso(
                    if (entrarACaja) "Reembolso ingresado a Caja y registrado en historial."
                    else "Reembolso registrado en el historial ($medioLabel)."
                )
            } else {
                val causa = res.exceptionOrNull()
                publicarError(causa ?: IllegalStateException("No se pudo cerrar el reembolso."), "registrar el reembolso")
            }
            onComplete(res)
        }
    }

    fun resolverReclamoProveedor(
        reclamo: ExpedienteReclamoProveedor,
        resolucion: String,
        detalle: String,
        notaCreditoNumero: String = "",
        cantidadTexto: String = "",
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (resolviendoReclamo) return
        resolviendoReclamo = true
        viewModelScope.launch {
            // La nota de crédito debe llegar a la factura: se resuelve su id por
            // número y el repositorio la registra en la misma transacción.
            val facturaDelReclamo = if (
                resolucion == EstadoReclamoProveedor.RESOLUCION_NOTA_CREDITO &&
                reclamo.facturaOrigen.isNotBlank()
            ) {
                try {
                    facturasRepo.buscarPorNumeroExacto(reclamo.facturaOrigen.trim())
                        .getOrNull()?.firstOrNull()
                } catch (e: Exception) {
                    null
                }
            } else {
                null
            }
            val res = devolucionRepo.resolverReclamo(
                productId = reclamo.productoId,
                reclamo = reclamo,
                resolucion = resolucion,
                detalle = detalle,
                clienteId = SessionManager.clienteIdGarantizado,
                sucursalId = SessionManager.sucursalIdEfectiva,
                facturaId = facturaDelReclamo?.id.orEmpty(),
                notaCreditoNumero = notaCreditoNumero,
                montoNota = reclamo.montoTotal,
                productoNombre = reclamo.productoNombre,
                loteNumero = reclamo.loteNumero,
                cantidad = reclamo.cantidadDevuelta,
                cantidadTexto = cantidadTexto,
                usuarioNombre = SessionManager.nombreUsuario,
                usuarioEmail = SessionManager.email
            )
            resolviendoReclamo = false
            if (res.isFailure) {
                val causa = res.exceptionOrNull()
                publicarError(causa ?: IllegalStateException("No se pudo cerrar el reclamo."), "cerrar el reclamo")
            }
            onComplete(res)
        }
    }

    /**
     * Busca productos para reponer un canje con otro producto.
     *
     * No carga el catálogo entero: solo trae las coincidencias con tope de
     * seguridad y cancela la búsqueda anterior cuando la persona sigue
     * escribiendo (R8, R11).
     *
     * @param texto Lo que escribió la persona.
     */
    fun buscarProductosReemplazo(
        texto: String,
        proveedorId: String,
        productoOriginalId: String,
        proveedorNombre: String = ""
    ) {
        val consulta = texto.trim()
        busquedaReemplazoJob?.cancel()
        val productoActual = (uiState as? ProductDetailState.Success)
            ?.product
            ?.takeIf { it.indice == productoOriginalId }
        val provNombreEfectivo = proveedorNombre.trim()
            .ifBlank {
                reclamosProveedor.firstOrNull {
                    it.proveedorId.equals(proveedorId, ignoreCase = true)
                }?.proveedorNombre?.trim().orEmpty()
            }
            .ifBlank { productoActual?.proveedorBaseNombre?.trim().orEmpty() }

        if (consulta.length < 2) {
            busquedaReemplazoJob = viewModelScope.launch {
                buscandoReemplazo = true
                errorBusquedaReemplazo = null
                try {
                    if (consulta.isNotEmpty()) {
                        kotlinx.coroutines.delay(150)
                    }
                    val resProveedor = inventarioRepo.listarProductosProveedorParaCanje(
                        farmaciaId = SessionManager.clienteIdGarantizado,
                        sucursalId = SessionManager.sucursalIdEfectiva,
                        proveedorId = proveedorId,
                        proveedorNombre = provNombreEfectivo,
                        limit = 30
                    )
                    val coincideConsulta: (MoldeProductos) -> Boolean = { prod ->
                        consulta.isBlank() ||
                            prod.nombre.contains(consulta, ignoreCase = true) ||
                            prod.codigo.contains(consulta, ignoreCase = true) ||
                            prod.categoriaPrincipal.contains(consulta, ignoreCase = true)
                    }
                    val actualFiltrado = productoActual?.takeIf(coincideConsulta)
                    val catalogoProveedor = resProveedor.getOrElse { emptyList() }
                        .filter { it.indice != productoOriginalId && coincideConsulta(it) }
                    productosReemplazo = listOfNotNull(actualFiltrado) + catalogoProveedor
                    if (resProveedor.isFailure && productosReemplazo.isEmpty()) {
                        errorBusquedaReemplazo = TraductorErroresHumanos.traducir(
                            resProveedor.exceptionOrNull(),
                            "cargar productos del proveedor"
                        ).texto()
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    productosReemplazo = listOfNotNull(productoActual)
                    if (productosReemplazo.isEmpty()) {
                        errorBusquedaReemplazo =
                            TraductorErroresHumanos.traducir(e, "cargar productos del proveedor").texto()
                    }
                } finally {
                    buscandoReemplazo = false
                }
            }
            return
        }
        busquedaReemplazoJob = viewModelScope.launch {
            buscandoReemplazo = true
            errorBusquedaReemplazo = null
            try {
                kotlinx.coroutines.delay(250)
                val resultado = inventarioRepo.buscarTodoLoQueCoincida(
                    farmaciaId = SessionManager.clienteIdGarantizado,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    texto = consulta,
                    maximoResultados = 30
                )
                // Un canje es una compensación con EL MISMO proveedor: solo
                // puede reponer con el mismo producto o con otro producto de
                // su propio catálogo. Mezclar otro proveedor convertiría el
                // canje en una compra ajena y rompería su estado de cuenta.
                val filtrados = resultado.productos.filter { producto ->
                    val esDelProveedor =
                        (proveedorId.isNotBlank() &&
                            producto.proveedorBaseId.trim().equals(
                                proveedorId.trim(),
                                ignoreCase = true
                            )) ||
                            (provNombreEfectivo.isNotBlank() &&
                                producto.proveedorBaseNombre.trim().equals(
                                    provNombreEfectivo,
                                    ignoreCase = true
                                ))
                    producto.indice == productoOriginalId || esDelProveedor
                }
                productosReemplazo = filtrados.sortedByDescending {
                    it.indice == productoOriginalId
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                productosReemplazo = emptyList()
                errorBusquedaReemplazo =
                    TraductorErroresHumanos.traducir(e, "buscar productos").texto()
            } finally {
                buscandoReemplazo = false
            }
        }
    }

    /**
     * Registra la mercadería de reemplazo de un canje y cierra el expediente.
     *
     * La devolución ya sacó la mercadería original; esto acredita lo que el
     * proveedor repuso, **a su propio costo**, y deja el reclamo cerrado en la
     * misma pasada. Si el cierre falla, la entrada queda hecha y la ficha avisa
     * que falta cerrar el expediente: nunca se pierde ni el stock ni la deuda.
     *
     * @param reemplazo Producto, presentación, cantidad, lote, vencimiento y costo elegidos.
     * @param reclamo Expediente que se está reponiendo.
     * @param onComplete Aviso al que llamó.
     */
    fun registrarReposicionReclamo(
        reemplazo: ReemplazoSeleccionado,
        reclamo: ExpedienteReclamoProveedor,
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (resolviendoReclamo) return
        val producto = reemplazo.producto
        val presentacion = reemplazo.presentacion.trim().ifBlank { producto.empaque }
        val cantidad = reemplazo.cantidad
        val lote = reemplazo.loteNumero.trim().uppercase()
        val vencimiento = reemplazo.vencimiento.trim()
        val costoPresentacion = reemplazo.costoUnitario
        if (lote.isBlank() || vencimiento.isBlank() || cantidad <= 0.0 || costoPresentacion <= 0.0) {
            onComplete(
                Result.failure(
                    IllegalArgumentException(
                        "Completa la presentación, la cantidad, el lote, el vencimiento " +
                            "y el costo del reemplazo."
                    )
                )
            )
            return
        }
        resolviendoReclamo = true
        viewModelScope.launch {
            try {
                // Conversión al empaque físico del inventario usando la fuente única (R25):
                // evita dividir envases maestros ("Botella" = 1.0) entre contenido (750 ml).
                val presentacionProducto = producto.presentaciones.firstOrNull {
                    it.empaque.equals(presentacion, ignoreCase = true) ||
                        it.nombre.equals(presentacion, ignoreCase = true)
                }
                val fisicoPorUnidad = when {
                    presentacionProducto != null ->
                        UnidadVentaHelper.resolverFisicoPorUnidad(producto, presentacionProducto)
                    presentacion.equals(producto.empaque, ignoreCase = true) -> 1.0
                    else -> {
                        val unidadContenido = producto.contenidoUnidad.ifBlank { producto.unidadBase }
                        val factorEmpaque = UnidadVentaHelper.factorContenido(
                            producto.contenido,
                            producto.presentaciones,
                            unidadContenido
                        ).takeIf { it > 0.0 } ?: 1.0
                        val contenidoPres = PerfilUnidades.normalizarA(1.0, presentacion, unidadContenido)
                        if (contenidoPres > 0.0) contenidoPres / factorEmpaque else 1.0
                    }
                }.takeIf { it > 0.0 && it.isFinite() } ?: 1.0
                val cantidadEmpaque = cantidad * fisicoPorUnidad
                val costoEmpaque = costoPresentacion / fisicoPorUnidad
                val valorRecibido = CalculoFinancieroFactura.redondear2(
                    cantidad * costoPresentacion
                )
                val diferencia = CalculoFinancieroFactura.redondear2(
                    valorRecibido - reclamo.montoTotal
                )
                val diferenciaTexto = when {
                    diferencia > 0.01 ->
                        " · diferencia ${MonedaHelper.formatear(diferencia)} a favor del proveedor"
                    diferencia < -0.01 ->
                        " · diferencia ${MonedaHelper.formatear(-diferencia)} a favor de la farmacia"
                    else -> " · valores equivalentes"
                }
                val textoCantidadCanje = if (presentacion.equals(producto.empaque, ignoreCase = true) || presentacion.isBlank()) {
                    com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario.formatear(
                        cantidad,
                        producto
                    )
                } else {
                    val cantStr = if (kotlin.math.abs(cantidad - kotlin.math.round(cantidad)) < 0.001) {
                        kotlin.math.round(cantidad).toInt().toString()
                    } else {
                        String.format(java.util.Locale.US, "%.2f", cantidad)
                    }
                    "$cantStr $presentacion"
                }
                val cmd = ComandoOperacionCompras.IngresoNoCompra(
                    operacionId = UUID.randomUUID().toString(),
                    farmaciaId = SessionManager.clienteIdGarantizado,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = SessionManager.email,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = producto.indice,
                    productoNombre = producto.nombre,
                    empaque = producto.empaque,
                    loteNumero = lote,
                    vencimiento = vencimiento,
                    cantidad = cantidadEmpaque,
                    tipo = "CANJE",
                    motivo = "Reposición del proveedor · reclamo ${reclamo.id} · $textoCantidadCanje",
                    costoUnitario = costoEmpaque,
                    proveedorNombre = reclamo.proveedorNombre,
                    proveedorId = reclamo.proveedorId,
                    facturaOrigen = reclamo.facturaOrigen,
                    reclamoId = reclamo.id,
                    usuarioRol = SessionManager.rol
                )
                val res = aplicarIngresoNoCompra.ejecutar(cmd)
                when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        val cierre = devolucionRepo.resolverReclamo(
                            productId = producto.indice,
                            reclamo = reclamo,
                            resolucion = EstadoReclamoProveedor.RESOLUCION_REPOSICION,
                            detalle = "Reposición recibida · $textoCantidadCanje de " +
                                "${producto.nombre} · lote $lote · vence $vencimiento · " +
                                "${MonedaHelper.formatear(valorRecibido)}$diferenciaTexto",
                            clienteId = SessionManager.clienteIdGarantizado,
                            sucursalId = SessionManager.sucursalIdEfectiva
                        )
                        if (cierre.isFailure) {
                            publicarAviso("La reposición quedó registrada, pero falta cerrar el reclamo. Vuelve a intentarlo.")
                        }
                        onComplete(Result.success(Unit))
                    }
                    else -> {
                        val causa = IllegalStateException("No se pudo registrar la reposición. Vuelve a intentarlo.")
                        publicarError(causa, "registrar la reposición")
                        onComplete(Result.failure(causa))
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onComplete(
                    Result.failure(
                        IllegalStateException(
                            TraductorErroresHumanos.traducir(e, "registrar la reposición").texto(),
                            e
                        )
                    )
                )
            } finally {
                resolviendoReclamo = false
            }
        }
    }

    /**
     * Trae la siguiente página del Kardex con cursor y tope (lote9-5).
     *
     * No pide de nuevo cuando ya se llegó al final ni cuando otra carga
     * trabaja; el botón mira [kardexHayMas] y [kardexCargandoMas].
     */
    fun cargarMasMovimientos() {
        if (operacionesEnCurso.cargandoMasKardex || !kardexHayMas) return
        val current = uiState
        if (current is ProductDetailState.Success) {
            val pid = current.product.indice
            val clienteId = SessionManager.clienteIdGarantizado
            if (clienteId.isNotBlank()) {
                fijarCargaKardex(true)
                movimientosLimit += 50
                escucharMovimientos(clienteId, pid)
            }
        }
    }

    /**
     * Marca como impresas solo las etiquetas vistas, con aviso al estado (lote9-1).
     *
     * Pasa a la puerta canónica los avisos que la persona vio impresos: los
     * avisos de otra terminal sobreviven intactos. Con la lista vacía
     * (impresión manual) solo se registra la impresión, sin tocar avisos.
     *
     * @param productId Producto de la etiqueta.
     * @param presentacionIdsImpresas Avisos que la persona vio impresos.
     * @param onComplete Aviso directo al que llamó (compatibilidad).
     */
    fun marcarEtiquetaImpresa(
        productId: String,
        presentacionIdsImpresas: List<String> = emptyList(),
        cantidadesPorPresentacion: Map<String, Int> = emptyMap(),
        onComplete: (Result<Unit>) -> Unit = {}
    ) {
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            val sinSede = IllegalStateException("No hay una farmacia activa. Vuelve a iniciar sesión.")
            publicarError(sinSede, "marcar la etiqueta como impresa")
            onComplete(Result.failure(sinSede))
            return
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

        viewModelScope.launch {
            val result = preciosRepo.marcarEtiquetaImpresa(
                clienteId,
                productId,
                userEmail,
                presentacionIdsImpresas,
                cantidadesPorPresentacion
            )
            if (result.isSuccess) {
                publicarAviso("Etiqueta marcada como impresa")
            } else {
                publicarError(result.exceptionOrNull(), "marcar la etiqueta como impresa")
            }
            onComplete(result)
        }
    }

    /**
     * Detiene de inmediato las escuchas activas en Firestore al salir de la pantalla (R8 / F11).
     * Previene listeners zombis y consumo innecesario de cuota en segundo plano.
     *
     * Incluye la escucha del catálogo de ubicaciones: antes quedaba viva después
     * de cerrar la ficha, consumiendo lecturas en segundo plano sin que nadie la viera.
     */
    fun detenerObservaciones() {
        productJob?.cancel()
        productJob = null
        movementsJob?.cancel()
        movementsJob = null
        detenerVentanaAnalitica()
        ubicacionesJob?.cancel()
        ubicacionesJob = null
        reclamosJob?.cancel()
        reclamosJob = null
    }

    override fun onCleared() {
        super.onCleared()
        detenerObservaciones()
    }
}
