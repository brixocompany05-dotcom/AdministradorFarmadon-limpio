package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import kotlinx.coroutines.flow.distinctUntilChanged
import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ALTURA_DOCK_VIORA_DP
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.tieneMercaderiaPorRetirar
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.cantidadPorRetirar
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.codigoEscaneableParaCrear
import java.util.Locale
import com.app.administradorfarmadon.inventario.compartido.logica.PerfTracker
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailState
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailViewModel
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.ProductDetailScreen
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioBusquedaEstado
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioViewModel
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PieInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.debeMostrarVacioInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.derivarOpcionOrden
import androidx.compose.ui.platform.LocalContext
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.MotorAuditorInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.esCambioSede
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.filtrarSobreTodaLaSede
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverIndiceInicialLista
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverPie
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.ui.AlertasSidePanel
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.animacion.rememberInventarioLayoutState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.BotAuditorInventarioSheet
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.InventarioHeaderToolbar
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.SaaSBackground
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.paginacion.InfiniteLoadingFooter
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.EmptyInventarioState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.SinResultadosBusqueda
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.ProductRow
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.InventarioTableHeader
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.InventoryColumns
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.ProductRowSkeleton
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CapturaEscaneoHardware
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.importarcatalogo.ui.ImportarCatalogoScreen

/**
 * Pantalla principal del módulo de inventario.
 *
 * Muestra el catálogo de productos con búsqueda, filtros, paginación, métricas y panel de detalle.
 *
 * @param viewModel ViewModel principal de inventario.
 * @param onNavigateToCrearProducto Callback para navegar a la pantalla de nuevo producto.
 * @param onNavigateToCrearProductoConCodigo Callback para navegar a la pantalla de nuevo
 *        producto con un código de barras ya escaneado y escrito en su ficha.
 * @param onNavigateToEditarProducto Callback para navegar a la edición de un producto por su ID.
 * @param onDetailStateChanged Callback para notificar cambios en la visibilidad del detalle.
 * @param onFocusModeChanged Callback para notificar la activación/desactivación del modo enfoque.
 * @param productoIdInicial ID de producto opcional para abrir su detalle inmediatamente al cargar.
 * @param abrirEnModoEntrada Si es true, abre el producto inicial enfocado en el modo de entrada/recepción.
 * @param volverACrearTrasEntrada Si es true, al terminar esa entrada ofrece crear otro producto o volver al inventario.
 * @param onConsumirNavegacionDirecta Callback invocado tras procesar la navegación directa para limpiar el SavedStateHandle.
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InventarioScreen(
    viewModel: InventarioViewModel = viewModel(),
    onNavigateToCrearProducto: () -> Unit = {},
    onNavigateToCrearProductoConCodigo: (String) -> Unit = {},
    onNavigateToEditarProducto: (String) -> Unit = {},
    onNavigateToDuplicarProducto: (String) -> Unit = {},
    onNavigateToReposicionCompras: () -> Unit = {},
    onDetailStateChanged: (Boolean) -> Unit = {},
    onFocusModeChanged: (Boolean) -> Unit = {},
    productoIdInicial: String? = null,
    abrirEnModoEntrada: Boolean = false,
    volverACrearTrasEntrada: Boolean = false,
    abrirAlertasInicial: Boolean = false,
    abrirTrasladosInicial: Boolean = false,
    onConsumirNavegacionDirecta: () -> Unit = {},
    planPermiteMultiSede: Boolean = false,
    sucursalesDisponibles: List<com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal> = emptyList()
) {
    val s = recordarMedidaAdaptativa()

    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val estadoTab by viewModel.estadoTab.collectAsStateWithLifecycle()
    // Lista visible: el cálculo derivado mismo, sin copia en el estado (R25).
    val listaVisible by viewModel.listaVisible.collectAsStateWithLifecycle()
    // Universo completo de la sede: base de los conteos del panel de filtros y resolución inmediata de alertas (R25).
    val productosSedeState = viewModel.productosSede.collectAsStateWithLifecycle()
    val puedeImportarCatalogo by viewModel.puedeImportarCatalogo.collectAsStateWithLifecycle()
    val searchQuery = uiState.searchQuery

    var selectedProductId by rememberSaveable { mutableStateOf<String?>(null) }
    var modoEntradaDirecto by rememberSaveable { mutableStateOf(false) }
    // La entrada nació en el alta: al terminar se ofrece crear otro o volver.
    var accionesCreacionTrasEntrada by rememberSaveable { mutableStateOf(false) }
    // La alerta puede pedir la salida de un lote concreto: la ficha la abre con
    // ese lote ya elegido. Solo se guarda su id (sobrevive al giro).
    var modoSalidaDirecto by rememberSaveable { mutableStateOf(false) }
    var loteDirectoId by rememberSaveable { mutableStateOf<String?>(null) }
    var isAlertasPanelOpen by remember { mutableStateOf(false) }
    var mostrarImportarCatalogo by rememberSaveable { mutableStateOf(false) }
    var mostrarSelectorParecido by rememberSaveable { mutableStateOf(false) }
    var mostrarImportarLista by rememberSaveable { mutableStateOf(false) }
    val importarListaViewModel: com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.ImportarListaViewModel = viewModel()
    // El Excel se carga DIRECTO: tocar «Importar lista» abre el selector de
    // archivos al instante; al elegir, la pantalla completa entra ya en
    // revisión. Cancelar el selector no abre nada.
    val lanzadorImportacionDirecto = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importarListaViewModel.onArchivoElegido(
                uri = uri,
                nombresExistentes = productosSedeState.value.map { it.name }.toSet(),
                codigosExistentes = productosSedeState.value.map { it.code }
                    .filter { it.isNotBlank() }.toSet()
            )
            mostrarImportarLista = true
        } else if (importarListaViewModel.hayBorrador()) {
            // Canceló el selector: se retoma la revisión guardada tal cual.
            mostrarImportarLista = true
        }
    }
    val importacionUiState by importarListaViewModel.uiState.collectAsStateWithLifecycle()
    var mostrarAuditorInventario by remember { mutableStateOf(false) }
    val universoAuditor = if (productosSedeState.value.isNotEmpty()) productosSedeState.value else uiState.productsList
    val reporteAuditor = remember(universoAuditor) { MotorAuditorInventario.auditar(universoAuditor) }
    val lotesVencidosCount = remember(productosSedeState.value) {
        com.app.administradorfarmadon.inventario.barridovencidos.logica
            .BarridoVencidosCalculadora.contarLotesVencidos(productosSedeState.value)
    }
    var mostrarTrasladosSheet by rememberSaveable { mutableStateOf(false) }
    var mostrarConteoSheet by rememberSaveable { mutableStateOf(false) }
    var conteoAplicando by remember { mutableStateOf(false) }
    var mostrarKardexSheet by rememberSaveable { mutableStateOf(false) }
    var mostrarEtiquetasSheet by rememberSaveable { mutableStateOf(false) }
    var mostrarBarridoSheet by rememberSaveable { mutableStateOf(false) }
    var barridoAplicando by remember { mutableStateOf(false) }
    var detalleTabInicial by rememberSaveable { mutableIntStateOf(0) }
    val mostrarConteo = com.app.administradorfarmadon.compartido.logica.PermisosSesion.operarDinero
    val mostrarTraslados = planPermiteMultiSede &&
        com.app.administradorfarmadon.compartido.logica.PermisosSesion.trasladarStock &&
        sucursalesDisponibles.count { it.activa } > 1
    // ViewModels secundarios se instancian bajo demanda (no al entrar a Inventario) para apertura instantánea.
    val trasladosViewModel: com.app.administradorfarmadon.inventario.traslados.logica.TrasladosViewModel? =
        if (mostrarTraslados) viewModel() else null
    val trasladosUiStateState = trasladosViewModel?.uiState?.collectAsStateWithLifecycle()
    val trasladosUiState = trasladosUiStateState?.value
    val focusRequesterBuscador = remember { FocusRequester() }

    val permiteMantenimiento = com.app.administradorfarmadon.compartido.logica.PuertaDueno
        .puedeOperarDinero(com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.rol)
    val hayOtrasSedes = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
        .hayOtrasSedesOperativas(planPermiteMultiSede, sucursalesDisponibles.count { it.activa })
    val puedeMostrarImportarCatalogo = permiteMantenimiento && puedeImportarCatalogo && hayOtrasSedes

    // Cualquier flujo superpuesto de pantalla completa en Inventario (ficha, conteo físico,
    // traslados, kardex, etiquetas o importación) ocupa sus propios controles en las esquinas;
    // avisamos al contenedor para ocultar elementos flotantes ajenos (R31/R32).
    val hayHojaSuperpuesta = selectedProductId != null ||
        (mostrarImportarCatalogo && puedeMostrarImportarCatalogo) ||
        (mostrarTrasladosSheet && mostrarTraslados) ||
        (mostrarConteoSheet && mostrarConteo) ||
        mostrarKardexSheet ||
        mostrarEtiquetasSheet ||
        (mostrarBarridoSheet && mostrarConteo)

    LaunchedEffect(hayHojaSuperpuesta) {
        onDetailStateChanged(hayHojaSuperpuesta)
    }
    DisposableEffect(Unit) {
        onDispose { onDetailStateChanged(false) }
    }

    // Modo Conteo Físico retirado de la tabla: cada producto se cuadra desde su
    // ficha ("Ajustar stock"), sin abrir las 50 filas ni mezclar tareas (R25).

    LaunchedEffect(productoIdInicial, abrirEnModoEntrada, volverACrearTrasEntrada, abrirAlertasInicial, abrirTrasladosInicial, mostrarTraslados) {
        if (!productoIdInicial.isNullOrBlank()) {
            selectedProductId = productoIdInicial
            modoEntradaDirecto = abrirEnModoEntrada
            accionesCreacionTrasEntrada = volverACrearTrasEntrada
            onConsumirNavegacionDirecta()
        } else if (abrirAlertasInicial) {
            isAlertasPanelOpen = true
            viewModel.cargarAlertasTodaLaSede()
            onConsumirNavegacionDirecta()
        } else if (abrirTrasladosInicial && mostrarTraslados) {
            mostrarTrasladosSheet = true
            onConsumirNavegacionDirecta()
        }
    }

    // Cierra el detalle y deja su ficha como verdad vigente: lo que se registró,
    // editó o eliminó dentro de él aparece al instante en la lista, en las
    // alertas y en las tarjetas de arriba (R14), sin esperar a un ON_RESUME que
    // esta capa nunca dispara. Cuesta UNA lectura puntual de esa ficha.
    fun cerrarDetalle() {
        val idCerrado = selectedProductId
        selectedProductId = null
        modoEntradaDirecto = false
        modoSalidaDirecto = false
        loteDirectoId = null
        accionesCreacionTrasEntrada = false
        PerfTracker.clearCache()
        if (!idCerrado.isNullOrBlank()) viewModel.sincronizarFichaDelDetalle(idCerrado)
    }

    val closeSidePanels = {
        viewModel.setFilterPanelOpen(false)
        isAlertasPanelOpen = false
        mostrarImportarCatalogo = false
        modoEntradaDirecto = false
        modoSalidaDirecto = false
        loteDirectoId = null
        PerfTracker.clearCache()
        if (selectedProductId != null) cerrarDetalle()
    }

    // BackHandler: teclado primero, luego detalle/alertas/filtros (anti-cierre accidental)
    val focusManagerInventario = LocalFocusManager.current
    val keyboardControllerInventario = LocalSoftwareKeyboardController.current
    val densityInventario = LocalDensity.current
    val isKeyboardVisibleInventario = WindowInsets.ime.getBottom(densityInventario) > 0
    val tecladoInventario = LocalVioraKeyboardController.current
    val tecladoVioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()

    LaunchedEffect(tecladoVioraHabilitado) {
        if (!tecladoVioraHabilitado) tecladoInventario?.cerrar()
    }

    val hayAlgoQueCerrarInventario = tecladoInventario?.visible == true ||
        isKeyboardVisibleInventario ||
        selectedProductId != null ||
        (mostrarConteoSheet && mostrarConteo) ||
        mostrarKardexSheet ||
        (mostrarTrasladosSheet && mostrarTraslados) ||
        mostrarEtiquetasSheet ||
        (mostrarBarridoSheet && mostrarConteo) ||
        isAlertasPanelOpen ||
        uiState.isFilterPanelOpen

    BackHandler(enabled = hayAlgoQueCerrarInventario) {
        when {
            tecladoInventario?.visible == true -> {
                tecladoInventario?.cerrar()
                focusManagerInventario.clearFocus(force = true)
            }
            isKeyboardVisibleInventario -> {
                keyboardControllerInventario?.hide()
                focusManagerInventario.clearFocus(force = true)
            }
            selectedProductId != null -> cerrarDetalle()
            mostrarConteoSheet && mostrarConteo -> {
                if (!conteoAplicando) mostrarConteoSheet = false
            }
            mostrarKardexSheet -> mostrarKardexSheet = false
            mostrarBarridoSheet && mostrarConteo -> {
                if (!barridoAplicando) mostrarBarridoSheet = false
            }
            mostrarTrasladosSheet && mostrarTraslados -> mostrarTrasladosSheet = false
            mostrarEtiquetasSheet -> mostrarEtiquetasSheet = false
            isAlertasPanelOpen -> isAlertasPanelOpen = false
            uiState.isFilterPanelOpen -> viewModel.setFilterPanelOpen(false)
        }
    }

    // Lista continua: se dibuja todo lo cargado y el scroll pide el
    // siguiente lote al acercarse al final (sin paginación por botones).
    val lazyListState = recordarEstadoListaInventario(totalVisible = listaVisible.size)
    LaunchedEffect(searchQuery, estadoTab, filterState, uiState.sortColumn, uiState.sortDirection) {
        if (lazyListState.firstVisibleItemIndex > 0) {
            lazyListState.scrollToItem(0)
        }
    }

    // Abre el detalle de un producto con contexto precargado (0ms) y todo panel cerrado.
    fun abrirDetalleProducto(p: PharmProduct, initialTab: Int = 0) {
        closeSidePanels()
        detalleTabInicial = initialTab
        selectedProductId = p.id
        val mapLotes = p.lotes.associateBy { it.loteId.ifBlank { it.numero } }
        val presList = if (p.salePrice > 0) {
            mutableListOf(
                com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto(
                    presentacionId = "principal",
                    nombre = p.presentation.ifBlank { "Unidad" },
                    precioventa = p.salePrice
                )
            )
        } else mutableListOf()

        PerfTracker.cachedDetailProduct = MoldeProductos(
            indice = p.id,
            nombre = p.name,
            codigo = p.code,
            categoriaPrincipal = p.category,
            empaque = p.empaque,
            precioCompra = p.purchasePrice,
            stockMinimoBase = p.minStock.toDouble(),
            requiereReceta = p.controlReceta,
            concentracion = p.concentration,
            contenido = p.content,
            ubicacion = p.ubicacion,
            clasificacionControl = p.clasificacionControl,
            proveedorBaseId = p.proveedorId,
            proveedorBaseNombre = p.proveedor,
            laboratorio = p.laboratorio,
            principiosActivos = p.principiosActivos,
            presentaciones = presList,
            lotes = mapLotes
        )
    }

    // Ficha viva de una alerta: primero lo que se ve en la tabla, luego la
    // página ya cargada, y si no, el universo completo de la sede en memoria (R25).
    fun productoDeAlerta(productId: String): PharmProduct? =
        listaVisible.firstOrNull { it.id == productId }
            ?: uiState.productsList.firstOrNull { it.id == productId }
            ?: productosSedeState.value.firstOrNull { it.id == productId }

    // Abre el detalle solo por id (la ficha no está en memoria): el detalle la
    // trae del servidor con su pestaña, y los modos arrancan limpios.
    fun abrirDetallePorId(productId: String, tabInicial: Int, loteNumero: String? = null) {
        viewModel.setFilterPanelOpen(false)
        isAlertasPanelOpen = false
        modoEntradaDirecto = false
        modoSalidaDirecto = false
        loteDirectoId = loteNumero?.trim()?.ifBlank { null }
        detalleTabInicial = tabInicial
        val p = productoDeAlerta(productId)
        if (p != null) {
            val mapLotes = p.lotes.associateBy { it.loteId.ifBlank { it.numero } }
            val presList = if (p.salePrice > 0) {
                mutableListOf(
                    com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto(
                        presentacionId = "principal",
                        nombre = p.presentation.ifBlank { "Unidad" },
                        precioventa = p.salePrice
                    )
                )
            } else mutableListOf()
            PerfTracker.cachedDetailProduct = MoldeProductos(
                indice = p.id,
                nombre = p.name,
                codigo = p.code,
                categoriaPrincipal = p.category,
                empaque = p.empaque,
                precioCompra = p.purchasePrice,
                stockMinimoBase = p.minStock.toDouble(),
                requiereReceta = p.controlReceta,
                concentracion = p.concentration,
                contenido = p.content,
                ubicacion = p.ubicacion,
                clasificacionControl = p.clasificacionControl,
                proveedorBaseId = p.proveedorId,
                proveedorBaseNombre = p.proveedor,
                laboratorio = p.laboratorio,
                principiosActivos = p.principiosActivos,
                presentaciones = presList,
                lotes = mapLotes
            )
        }
        selectedProductId = productId
    }

    /**
     * Abre la tarea con la que se resuelve una alerta, en un solo toque.
     *
     * La alerta ya dice qué hacer ([InventarioAlertasLogic.tareaDe]): registrar
     * la entrada que falta, retirar el lote vencido con ese lote ya elegido o
     * ajustar el precio. La persona deja de buscar la pestaña a mano.
     *
     * @param alerta Aviso tocado en el panel.
     */
    fun abrirTareaDeAlerta(alerta: InventarioAlertasLogic.AlertaProducto) {
        val tarea = InventarioAlertasLogic.tareaDe(alerta.tipo)
        val producto = productoDeAlerta(alerta.productId)
        if (producto != null) {
            // Cierra paneles y abre la ficha; la tarea se pide justo después.
            abrirDetalleProducto(producto, tarea.tabFicha)
        } else {
            abrirDetallePorId(alerta.productId, tarea.tabFicha)
        }
        when (tarea) {
            InventarioAlertasLogic.TareaAlerta.REGISTRAR_ENTRADA -> modoEntradaDirecto = true
            InventarioAlertasLogic.TareaAlerta.RETIRAR_LOTE -> {
                modoSalidaDirecto = true
                loteDirectoId = alerta.subclave.ifBlank { null }
            }
            else -> Unit
        }
    }

    /**
     * Qué se hace cuando la pistola lectora dispara un código y envía Enter.
     *
     * Si ese código es de UNA ficha de la sede, su detalle se abre solo: la
     * persona deja la pistola, mira la ficha y sigue con la siguiente caja sin
     * tocar la pantalla para buscar la fila. Si el código no es de nadie (o lo
     * comparten dos fichas), no se adivina: la lista y el estado vacío siguen
     * contando la verdad, y ahí se ofrece crear la ficha con ese mismo código.
     *
     * @param codigoCrudo Código tal como lo entregó el lector.
     */
    fun alEscanearCodigo(codigoCrudo: String) {
        val producto = viewModel.productoPorCodigoEscaneado(codigoCrudo)
        if (producto != null) {
            focusManagerInventario.clearFocus()
            abrirDetalleProducto(producto)
        }
    }

    // Sede desde la cabecera: la primera vez solo se registra (el ViewModel ya
    // escucha esa sede desde su init); un cambio de verdad cierra el detalle
    // abierto y reinicia búsqueda, filtros, lista y métricas (R1: la sede
    // anterior no deja nada pintado).
    // Reactivo (R1/R8): se escucha el flow para que un cambio de sede con la
    // pantalla abierta recargue; el valor crudo se resuelve al efectivo.
    val sedeCruda by SessionManager.sucursalFlow.collectAsStateWithLifecycle()
    val usuarioSesion by SessionManager.cajeroFlow.collectAsStateWithLifecycle()
    val currentSucursalId = sedeCruda.ifBlank { SessionManager.sucursalIdEfectiva }
    val currentFarmaciaId = SessionManager.clienteIdGarantizado
    val currentSucursalNombre = remember(sucursalesDisponibles, currentSucursalId) {
        sucursalesDisponibles.firstOrNull { it.id == currentSucursalId }?.nombre
            ?: SessionManager.sucursalNombre.ifBlank { "Sede actual" }
    }
    val trasladosPorRecibirCount = remember(trasladosUiState?.traslados, currentSucursalId) {
        trasladosUiState?.traslados.orEmpty().count {
            it.estado == com.app.administradorfarmadon.inventario.traslados.modelo.EstadoTraslado.EN_TRANSITO &&
                it.sucursalDestinoId == currentSucursalId
        }
    }
    LaunchedEffect(mostrarTraslados, currentFarmaciaId, currentSucursalId) {
        if (mostrarTraslados && currentFarmaciaId.isNotBlank() && currentSucursalId.isNotBlank()) {
            trasladosViewModel?.iniciarObservacion(currentFarmaciaId, currentSucursalId)
        }
    }
    var sedeAnterior by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(currentSucursalId, usuarioSesion) {
        if (currentSucursalId.isBlank()) return@LaunchedEffect
        // El VM puede venir de otra sesión (vive en la Activity). Se sincroniza
        // siempre; si ya soltó la sede vieja, el cambio de abajo no repite la carga.
        val yaSincronizado = viewModel.sincronizarContextoDeSesion()
        if (sedeAnterior.isNullOrBlank()) {
            // Una sola carga al entrar: el ViewModel ya pidió esta sede en su
            // init (o la acaba de sincronizar arriba).
            sedeAnterior = currentSucursalId
            return@LaunchedEffect
        }
        if (esCambioSede(sedeAnterior, currentSucursalId)) {
            sedeAnterior = currentSucursalId
            closeSidePanels()
            if (!yaSincronizado) viewModel.alCambiarSede()
            // Borradores de traslado nacieron con los productos y lotes de la sede anterior (R1).
            trasladosViewModel?.limpiarSesion()
            mostrarConteoSheet = false
        }
    }

    // Contrato de frescura: al VOLVER a primer plano se releen las marcas de
    // "alerta vista" y la foto de la sede (R8/R14). Al entrar NO se repite nada:
    // el ViewModel ya pidió esa foto y esas marcas en su init, y repetirlas aquí
    // cancelaba la lectura en curso para pedir lo mismo (tres lecturas por una
    // pantalla). Un observador recién registrado recibe el ON_RESUME del momento,
    // por eso solo se refresca cuando hubo una pausa real antes.
    val alertasLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(alertasLifecycleOwner) {
        var estuvoEnPausa = false
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> estuvoEnPausa = true
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> if (estuvoEnPausa) {
                    estuvoEnPausa = false
                    viewModel.refrescarAlertasLeidas()
                    viewModel.refrescarMetricasYAlertas()
                    viewModel.cargarEtiquetasPendientes()
                    viewModel.refrescarDisponibilidadImportacion()
                    // Lo creado/editado fuera (crear, detalle, otra terminal)
                    // entra en su posición sin recargar la lista completa.
                    viewModel.refrescarPrimeraPagina()
                }
                else -> Unit
            }
        }
        alertasLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { alertasLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val alertas by viewModel.alertas.collectAsStateWithLifecycle()
    // Tanda de etiquetas por reimprimir: se pide al abrir el panel de alertas.
    val etiquetasPendientes by viewModel.etiquetasPendientes.collectAsStateWithLifecycle()
    val unreadAlertIds by viewModel.unreadAlertIds.collectAsStateWithLifecycle()
    val unreadAlertsCount by viewModel.unreadAlertsCount.collectAsStateWithLifecycle()
    val readInfoMap by viewModel.readInfoMap.collectAsStateWithLifecycle()
    // Sin foto completa, las alertas son parciales: el panel lo avisa.
    val alertasActualizando by viewModel.estaCargandoAlertasGlobales.collectAsStateWithLifecycle()
    // Opciones de filtro con verdad de toda la sede (foto+fresco, no página parcial).
    val opcionesFiltros by viewModel.opcionesFiltros.collectAsStateWithLifecycle()

    // Carga continua: al acercarse al final de lo ya cargado se pide el
    // siguiente lote al ViewModel.
    LaunchedEffect(
        lazyListState,
        listaVisible.size,
        uiState.isLoadingMore,
        uiState.isLoading,
        uiState.endOfListReached,
        estadoTab,
        filterState,
        searchQuery
    ) {
        snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { ultimoIndice ->
                if (ultimoIndice != null &&
                    listaVisible.isNotEmpty() &&
                    ultimoIndice >= listaVisible.size - 3 &&
                    !uiState.isLoadingMore &&
                    !uiState.isLoading &&
                    !uiState.endOfListReached &&
                    !(filtrarSobreTodaLaSede(estadoTab, filterState, searchQuery.isNotBlank()) && opcionesFiltros.completas)
                ) {
                    viewModel.cargarMas()
                }
            }
    }

    fun abrirPanelAlertas() {
        viewModel.setFilterPanelOpen(false)
        // Las alertas y etiquetas ya se precargan al entrar a Inventario;
        // solo refresca si aún no completó o hubo error previo.
        if (!uiState.metricasCompletas || uiState.errorMetricas != null) {
            viewModel.cargarAlertasTodaLaSede()
            viewModel.cargarEtiquetasPendientes()
        }
        isAlertasPanelOpen = true
    }

    // Abrir el panel NO marca nada como visto: "visto" no es "atendido". La marca
    // de la sede avanza por fila al tocar su tarea, o en barrido consciente con el
    // botón "Marcar todas" del panel. Así ninguna otra tablet pierde su aviso solo
    // porque alguien abrió la campana de pasada.

    val productsList = uiState.productsList
    val isLoadingProducts = uiState.isLoading

    // Insignia con la fuente única de filtros: cada filtro cuenta una sola vez.
    val activeFiltersCount = remember(filterState) {        com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic.contarFiltrosActivos(filterState)
    }

    // Estados honestos de carga y búsqueda server-side
    val busquedaEstado = uiState.busquedaEstado
    val isBusquedaCargando = busquedaEstado is InventarioBusquedaEstado.Cargando
    // "Sin resultados" solo si de verdad no hay nada que mostrar: si la sede
    // recibe una ficha que coincide (por ejemplo la que se acaba de crear con
    // el código escaneado), la tabla la pinta aunque la última búsqueda haya
    // respondido "vacía" (R3/R14).
    val isBusquedaVacia =
        busquedaEstado is InventarioBusquedaEstado.BusquedaVacia && listaVisible.isEmpty()
    // Código escaneable que quedó en el buscador sin dueño: el estado vacío
    // ofrece crear la ficha con él ya escrito (la regla vive en logica).
    val codigoParaCrear = remember(searchQuery) { codigoEscaneableParaCrear(searchQuery) }
    val isCargandoInicial = isLoadingProducts && listaVisible.isEmpty() && !isBusquedaCargando
    val buscandoConResultados = isBusquedaCargando && listaVisible.isNotEmpty()
    val avisoCargaInicial = uiState.errorCargaInicial
    val pie = resolverPie(
        cargandoMas = uiState.isLoadingMore,
        buscandoConResultados = buscandoConResultados,
        errorCargarMas = uiState.errorCargarMas,
        errorCargaInicial = avisoCargaInicial,
        listaVacia = listaVisible.isEmpty()
    )

    // ── ESTRUCTURA PRINCIPAL (Apple Grouped Canvas) ──────────────────
    CompositionLocalProvider(LocalVioraKeyboardController provides tecladoInventario) {
    Box(modifier = Modifier.fillMaxSize().background(EstiloApple.fondoAgrupado)) {
        var bannerEscaneoCodigo by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(bannerEscaneoCodigo) {
            if (bannerEscaneoCodigo != null) {
                kotlinx.coroutines.delay(2400)
                bannerEscaneoCodigo = null
            }
        }

        // Escaneo manos libres en pantalla principal con pistola USB / Bluetooth:
        // Cero necesidad de tocar la pantalla o hacer clic en la caja de búsqueda (R14, R22).
        CapturaEscaneoHardware(
            habilitado = selectedProductId == null,
            onCodigoEscaneado = { codigo ->
                bannerEscaneoCodigo = codigo
                viewModel.onSearchQueryChanged(codigo)
                alEscanearCodigo(codigo)
            }
        )

        // Pill flotante elegante con animación Apple de confirmación visual inmediata
        AnimatedVisibility(
            visible = bannerEscaneoCodigo != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp)
                .zIndex(10f)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.5f)),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCodeScanner,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Código escaneado: ${bannerEscaneoCodigo ?: ""}",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        )
                    )
                }
            }
        }

        val boundsRef = remember { BoundsAnclaInventarioRef() }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { boundsRef.contenedor = it.boundsInRoot() }
        ) {
            val layoutState = rememberInventarioLayoutState(
                isDetailOpen = selectedProductId != null,
                isFilterPanelOpen = uiState.isFilterPanelOpen,
                screenWidth = maxWidth
            )
            val isCompactMode = layoutState.detailWidth > 10.dp

            Row(modifier = Modifier.fillMaxSize()) {
                // PANEL IZQUIERDO: INVENTARIO (MASTER)
                Column(modifier = Modifier.fillMaxSize()) {
                    // 1. FIXED TOP: HEADER + TOOLBAR (Alertas con badge, Catálogo explícito, Pestañas de triage)
                    InventarioHeaderToolbar(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { viewModel.onSearchQueryChanged(it) },
                        focusRequester = focusRequesterBuscador,
                        onSearchSubmit = { alEscanearCodigo(searchQuery) },
                        activeFiltersCount = activeFiltersCount,
                        onOpenFilters = {
                            isAlertasPanelOpen = false
                            viewModel.setFilterPanelOpen(true)
                        },
                        hayAlertasActivas = alertas.isNotEmpty(),
                        hayCriticas = alertas.any { it.severidad == InventarioAlertasLogic.Severidad.CRITICA },
                        unreadAlertsCount = unreadAlertsCount,
                        onOpenAlerts = { abrirPanelAlertas() },
                        onNavigateToCrearProducto = onNavigateToCrearProducto,
                        onAbrirSelectorParecido = {
                            if (productosSedeState.value.isNotEmpty()) {
                                mostrarSelectorParecido = true
                            }
                        },
                        onAbrirImportarLista = {
                            lanzadorImportacionDirecto.launch(arrayOf("*/*"))
                        },
                        hayProductosParaCopiar = productosSedeState.value.isNotEmpty(),
                        s = s,
                        puedeMantenimiento = permiteMantenimiento,
                        puedeImportarCatalogo = puedeMostrarImportarCatalogo,
                        onOpenImportarCatalogo = { mostrarImportarCatalogo = true },
                        estadoTab = estadoTab,
                        onSelectTab = { viewModel.seleccionarEstadoTab(it) },
                        totalProductosCount = uiState.totalProductsCount,
                        porReponerCount = uiState.porReponerCount,
                        porVencerCount = uiState.nearExpiryCount + uiState.expiredCount,
                        pausadosCount = (uiState.totalProductsCount - uiState.activeProductsCount).coerceAtLeast(0),
                        valorTotal = uiState.totalInventoryValue,
                        metricasCompletas = uiState.metricasCompletas,
                        monedaSimbolo = MonedaHelper.simboloMoneda(),
                        errorMetricas = uiState.errorMetricas,
                        onReintentarMetricas = { viewModel.reintentarMetricas() },
                        suppressSystemIme = tecladoVioraHabilitado,
                        onEnfocarConTecladoDigital = null,
                        onAlertasBounds = { boundsRef.alertas = it },
                        onFiltrosBounds = { boundsRef.filtros = it },
                        hallazgosAuditorCount = reporteAuditor.hallazgos.size,
                        onOpenAuditor = {
                            isAlertasPanelOpen = false
                            mostrarAuditorInventario = true
                        },
                        mostrarTraslados = mostrarTraslados,
                        trasladosPorRecibirCount = trasladosPorRecibirCount,
                        onOpenTraslados = {
                            trasladosViewModel?.limpiarMensajes()
                            mostrarTrasladosSheet = true
                        },
                        mostrarConteo = mostrarConteo,
                        onOpenConteo = {
                            mostrarConteoSheet = true
                        },
                        mostrarKardex = true,
                        onOpenKardex = {
                            mostrarKardexSheet = true
                        },
                        mostrarEtiquetas = true,
                        onOpenEtiquetas = {
                            mostrarEtiquetasSheet = true
                        },
                        mostrarReposicion = mostrarConteo,
                        onOpenReposicion = onNavigateToReposicionCompras,
                        mostrarBarrido = mostrarConteo,
                        lotesVencidosCount = if (mostrarConteo) lotesVencidosCount else 0,
                        onOpenBarrido = {
                            isAlertasPanelOpen = false
                            viewModel.setFilterPanelOpen(false)
                            mostrarBarridoSheet = true
                        }
                    )

                    TiraContextualInventarioApple(
                        visible = estadoTab == "POR_VENCER" && mostrarConteo && lotesVencidosCount > 0,
                        colorPunto = EstiloApple.rojo,
                        mensaje = if (lotesVencidosCount == 1) {
                            "1 lote vencido listo para retirar o gestionar con proveedor."
                        } else {
                            "$lotesVencidosCount lotes vencidos listos para retirar o gestionar con proveedor."
                        },
                        textoAccion = "Iniciar barrido",
                        onAccion = {
                            isAlertasPanelOpen = false
                            viewModel.setFilterPanelOpen(false)
                            mostrarBarridoSheet = true
                        }
                    )

                    TiraContextualInventarioApple(
                        visible = estadoTab == "POR_REPONER" && mostrarConteo && uiState.porReponerCount > 0,
                        colorPunto = EstiloApple.ambar,
                        mensaje = if (uiState.porReponerCount == 1) {
                            "1 producto con stock bajo o agotado listo para reponer."
                        } else {
                            "${uiState.porReponerCount} productos con stock bajo o agotado listos para reponer."
                        },
                        textoAccion = "Armar reposición",
                        onAccion = {
                            isAlertasPanelOpen = false
                            viewModel.setFilterPanelOpen(false)
                            onNavigateToReposicionCompras()
                        }
                    )

                    TiraContextualInventarioApple(
                        visible = importacionUiState.paso ==
                            com.app.administradorfarmadon.inventario
                                .inventariopantallaprincipal.logica.PasoImportarLista.REVISION &&
                            importacionUiState.filas.isNotEmpty() &&
                            !importacionUiState.terminado &&
                            !mostrarImportarLista,
                        colorPunto = EstiloApple.acento,
                        mensaje = if (importacionUiState.productosListos == 1) {
                            "Tienes una importación sin terminar: 1 producto de " +
                                "${importacionUiState.nombreArchivo} listo para importar."
                        } else {
                            "Tienes una importación sin terminar: " +
                                "${importacionUiState.productosListos} productos de " +
                                "${importacionUiState.nombreArchivo} listos para importar."
                        },
                        textoAccion = "Continuar",
                        onAccion = { mostrarImportarLista = true },
                        textoSecundario = "Descartar",
                        onSecundario = { importarListaViewModel.descartarBorrador() }
                    )

                    if (mostrarTraslados && trasladosPorRecibirCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(bottom = 8.dp)
                                .background(EstiloApple.acento.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (trasladosPorRecibirCount == 1) {
                                    "Tienes 1 traslado enviado hacia esta sede por confirmar."
                                } else {
                                    "Tienes $trasladosPorRecibirCount traslados enviados hacia esta sede por confirmar."
                                },
                                color = EstiloApple.textoTitulo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Revisar envío",
                                color = EstiloApple.acento,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .background(EstiloApple.fondoTarjeta, RoundedCornerShape(999.dp))
                                    .clickable {
                                        trasladosViewModel?.limpiarMensajes()
                                        trasladosViewModel?.seleccionarTab(
                                            com.app.administradorfarmadon.inventario.traslados.logica.TabTraslados.POR_RECIBIR
                                        )
                                        mostrarTrasladosSheet = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // 2. Tarjeta blanca con altura fija adaptada a la pantalla (7 productos por página) y barra anclada.
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 24.dp)
                            .padding(top = 4.dp, bottom = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            InventarioTableHeader(
                                cols = layoutState.cols,
                                s = s,
                                onToggleSort = { viewModel.toggleSort(it) },
                                columnaOrden = uiState.sortColumn,
                                direccionOrden = uiState.sortDirection
                            )

                            LazyColumn(
                                state = lazyListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(
                                    bottom = if (tecladoInventario?.visible == true) tecladoInventario?.reservaAlturaDp ?: ALTURA_DOCK_VIORA_DP else 0.dp
                                ),
                                verticalArrangement = Arrangement.Top,
                                flingBehavior = recuerdoFlingAppleSuave()
                            ) {
                                if (isBusquedaCargando && listaVisible.isEmpty()) {
                                    items(5) {
                                        ProductRowSkeleton(cols = layoutState.cols)
                                    }
                                } else if (busquedaEstado is InventarioBusquedaEstado.Error) {
                                    item(key = "busqueda_error") {
                                        AvisoErrorInventario(
                                            aviso = busquedaEstado.aviso,
                                            textoBoton = "Reintentar búsqueda",
                                            onReintentar = { viewModel.reintentarBusqueda() }
                                        )
                                    }
                                } else if (isBusquedaVacia) {
                                    item(key = "busqueda_vacia") {
                                        SinResultadosBusqueda(
                                            consulta = uiState.searchQuery,
                                            codigoParaCrear = codigoParaCrear,
                                            onCrearConCodigo = onNavigateToCrearProductoConCodigo
                                        )
                                    }
                                } else if (buscandoConResultados) {
                                    filasProductosInventario(
                                        productos = listaVisible,
                                        cols = layoutState.cols,
                                        s = s,
                                        isCompact = isCompactMode,
                                        selectedProductId = selectedProductId,
                                        onAbrir = { p -> abrirDetalleProducto(p) }
                                    )
                                } else if (isCargandoInicial) {
                                    items(4, key = { "skel_$it" }) {
                                        ProductRowSkeleton(cols = layoutState.cols, s = s)
                                    }
                                } else if (avisoCargaInicial != null && listaVisible.isEmpty()) {
                                    item(key = "carga_inicial_error") {
                                        AvisoErrorInventario(
                                            aviso = avisoCargaInicial,
                                            textoBoton = "Volver a cargar",
                                            onReintentar = { viewModel.refreshInventory() }
                                        )
                                    }
                                } else if (
                                    debeMostrarVacioInventario(
                                        listaVacia = listaVisible.isEmpty(),
                                        cargandoInicial = isCargandoInicial,
                                        busquedaCargando = isBusquedaCargando,
                                        hayErrorCarga = avisoCargaInicial != null
                                    )
                                ) {
                                    item(key = "empty") {
                                        EmptyInventarioState(
                                            hasFilters = activeFiltersCount > 0 || searchQuery.isNotBlank(),
                                            onClearFilters = {
                                                viewModel.clearAllFilters()
                                                viewModel.onSearchQueryChanged("")
                                                viewModel.seleccionarEstadoTab("TODOS")
                                            },
                                            onNavigateToCrearProducto = onNavigateToCrearProducto,
                                            onNavigateToImportarCatalogo = if (puedeMostrarImportarCatalogo) {
                                                { mostrarImportarCatalogo = true }
                                            } else {
                                                null
                                            },
                                            s = s,
                                            tab = estadoTab
                                        )
                                    }
                                } else {
                                    filasProductosInventario(
                                        productos = listaVisible,
                                        cols = layoutState.cols,
                                        s = s,
                                        isCompact = isCompactMode,
                                        selectedProductId = selectedProductId,
                                        onAbrir = { p -> abrirDetalleProducto(p) }
                                    )
                                }

                                // Pie honesto solo cuando hay carga o error en curso.
                                if (pie !is PieInventario.Oculto) {
                                    item(key = "infinite_footer") {
                                        when (pie) {
                                            is PieInventario.Error -> AvisoErrorPie(
                                                aviso = pie.error.aviso,
                                                onReintentar = {
                                                    if (pie.error.esDeCargaInicial) viewModel.refreshInventory()
                                                    else viewModel.cargarMas()
                                                }
                                            )
                                            PieInventario.Buscando -> FilaCargaPequena(texto = "Buscando…")
                                            PieInventario.CargandoMas -> InfiniteLoadingFooter(
                                                isLoadingMore = true,
                                                errorMessage = null
                                            )
                                            PieInventario.Oculto -> Unit
                                        }
                                    }
                                }
                            }

                            val hayMasPorCargar = !uiState.endOfListReached &&
                                !(filtrarSobreTodaLaSede(estadoTab, filterState, searchQuery.isNotBlank()) && opcionesFiltros.completas)
                            if (listaVisible.isNotEmpty()) {
                                HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(EstiloApple.fondoTarjeta)
                                        .padding(horizontal = 24.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Mostrando ${listaVisible.size} productos" +
                                            if (hayMasPorCargar) " · sigue cargando al bajar" else "",
                                        style = EstiloApple.auxiliar.copy(
                                            color = EstiloApple.textoSecundario,
                                            fontSize = 12.sp
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Totales de toda la foto (R3/R5): jamás parciales de lo visible.
                    // Sin foto completa, el banner espera (la cinta muestra "…").
                    if (filterState.estadoStock.contains("Vencido") && uiState.metricasCompletas) {
                        val countProds = uiState.expiredCount
                        val totalUnidades = uiState.expiredUnits
                        val totalPerdida = uiState.expiredLoss
                        val unidadesStr = if (totalUnidades % 1.0 == 0.0) totalUnidades.toLong().toString() else String.format(Locale.US, "%.1f", totalUnidades)
                        val perdidaStr = String.format(Locale.US, "%.2f", totalPerdida)
                        val moneda = MonedaHelper.simboloMoneda()

                        Surface(
                            color = FDColors.Error.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, FDColors.Error.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = s.padScreenH)
                                .padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = FDColors.Error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "$countProds productos · $unidadesStr unidades por retirar",
                                        style = FDType.BodySmall.copy(fontWeight = FontWeight.Bold, color = FDColors.TextPrimary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "$moneda $perdidaStr en mercadería vencida",
                                    style = FDType.BodySmall.copy(fontWeight = FontWeight.Black, color = FDColors.Error),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

            }

            // PANEL DERECHO: FILTROS (OVERLAY FLUIDO TABLET / DESKTOP FLOTANTE)
            if (uiState.isFilterPanelOpen) {
                // Telón transparente: cero oscurecimiento de la tabla de inventario, permite cerrar al tocar fuera
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { viewModel.setFilterPanelOpen(false) }
                )
            }

            // Tocar fuera del teclado digital iPadOS lo oculta al instante
            if (tecladoInventario?.visible == true) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(19f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            tecladoInventario?.cerrar()
                            focusManagerInventario.clearFocus(force = true)
                        }
                )
            }

            AnimatedVisibility(
                visible = uiState.isFilterPanelOpen,
                enter = fadeIn(tween(150)) + scaleIn(
                    tween(180),
                    initialScale = 0.94f,
                    transformOrigin = TransformOrigin(1f, 0f)
                ),
                exit = fadeOut(tween(120)) + scaleOut(
                    tween(140),
                    targetScale = 0.95f,
                    transformOrigin = TransformOrigin(1f, 0f)
                ),
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                val panelWidth = (maxWidth * 0.34f).coerceIn(330.dp, 380.dp)
                val topAncla = with(densityInventario) {
                    val c = boundsRef.contenedor
                    val b = boundsRef.filtros
                    if (c != null && b != null) ((b.bottom - c.top).toDp() + 8.dp).coerceAtLeast(16.dp)
                    else 124.dp
                }
                val endAncla = with(densityInventario) {
                    val c = boundsRef.contenedor
                    val b = boundsRef.filtros
                    if (c != null && b != null) (c.right - b.right).toDp().coerceIn(12.dp, maxWidth - panelWidth - 12.dp)
                    else 24.dp
                }
                val panelMaxHeight = (maxHeight - topAncla - 16.dp).coerceIn(220.dp, 520.dp)
                Box(
                    modifier = Modifier
                        .padding(top = topAncla, end = endAncla)
                        .width(panelWidth)
                        .wrapContentHeight()
                        .heightIn(max = panelMaxHeight)
                ) {
                    FilterSidePanel(
                        filterState = filterState,
                        products = productosSedeState.value,
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                            .shadow(
                                elevation = 16.dp,
                                shape = RoundedCornerShape(18.dp),
                                spotColor = Color.Black.copy(alpha = if (FDColors.isDark) 0.55f else 0.14f),
                                ambientColor = Color.Black.copy(alpha = if (FDColors.isDark) 0.4f else 0.08f)
                            ),
                        onClose = { viewModel.setFilterPanelOpen(false) },
                        onToggleEstadoStock = { viewModel.toggleEstadoStockFilter(it) },
                        onToggleClasificacion = { viewModel.toggleClasificacionFilter(it) },
                        onToggleCategoria = { viewModel.toggleCategoryFilter(it) },
                        onToggleProveedor = { viewModel.toggleProviderFilter(it) },
                        onPrecioMaxChanged = { viewModel.updateFilter { copy(precioMax = it) } },
                        onUbicacionChanged = { viewModel.updateFilter { copy(ubicacion = it) } },
                        onToggleSoloConLotes = { viewModel.updateFilter { copy(soloConLotes = !soloConLotes) } },
                        onToggleRequiereReceta = { viewModel.updateFilter { copy(requiereReceta = !requiereReceta) } },
                        onToggleSoloRefrigerados = { viewModel.updateFilter { copy(soloRefrigerados = !soloRefrigerados) } },
                        onToggleStockBajoMinimo = { viewModel.updateFilter { copy(stockBajoMinimo = !stockBajoMinimo) } },
                        onToggleSoloSinPrecio = { viewModel.updateFilter { copy(soloSinPrecio = !soloSinPrecio) } },
                        onToggleSoloAgotados = { viewModel.updateFilter { copy(soloAgotados = !soloAgotados) } },
                        onClearAll = { viewModel.clearAllFilters() },
                        ubicaciones = opcionesFiltros.ubicaciones,
                        categorias = opcionesFiltros.categorias,
                        proveedores = opcionesFiltros.proveedores,
                        opcionesCompletas = opcionesFiltros.completas,
                        opcionOrden = derivarOpcionOrden(uiState.sortColumn, uiState.sortDirection),
                        onSortSelected = { viewModel.onSortOptionSelected(it) }
                    )
                }
            }

            // PANEL ALERTAS (OVERLAY FLUIDO TABLET / DESKTOP FLOTANTE)
            if (isAlertasPanelOpen) {
                // Telón transparente: cero oscurecimiento de la tabla de inventario, permite cerrar al tocar fuera
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { isAlertasPanelOpen = false }
                )
            }

            AnimatedVisibility(
                visible = isAlertasPanelOpen,
                enter = fadeIn(tween(150)) + scaleIn(
                    tween(180),
                    initialScale = 0.94f,
                    transformOrigin = TransformOrigin(1f, 0f)
                ),
                exit = fadeOut(tween(120)) + scaleOut(
                    tween(140),
                    targetScale = 0.95f,
                    transformOrigin = TransformOrigin(1f, 0f)
                ),
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                val panelWidth = (maxWidth * 0.44f).coerceIn(420.dp, 490.dp)
                val topAncla = with(densityInventario) {
                    val c = boundsRef.contenedor
                    val b = boundsRef.alertas
                    if (c != null && b != null) ((b.bottom - c.top).toDp() + 8.dp).coerceAtLeast(16.dp)
                    else 124.dp
                }
                val endAncla = with(densityInventario) {
                    val c = boundsRef.contenedor
                    val b = boundsRef.alertas
                    if (c != null && b != null) (c.right - b.right).toDp().coerceIn(12.dp, maxWidth - panelWidth - 12.dp)
                    else 96.dp
                }
                val panelMaxHeight = (maxHeight - topAncla - 16.dp).coerceIn(220.dp, 520.dp)
                Box(
                    modifier = Modifier
                        .padding(top = topAncla, end = endAncla)
                        .width(panelWidth)
                        .wrapContentHeight()
                        .heightIn(max = panelMaxHeight)
                ) {
                    AlertasSidePanel(
                        alertas = alertas,
                        unreadAlertIds = unreadAlertIds,
                        readInfoMap = readInfoMap,
                        alertasActualizando = alertasActualizando,
                        errorAlertas = uiState.errorMetricas,
                        onReintentarAlertas = { viewModel.reintentarMetricas() },
                        errorVistos = uiState.errorVistos,
                        onReintentarVistos = { viewModel.reintentarVistos() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                            .shadow(
                                elevation = 16.dp,
                                shape = RoundedCornerShape(18.dp),
                                spotColor = Color.Black.copy(alpha = if (FDColors.isDark) 0.55f else 0.14f),
                                ambientColor = Color.Black.copy(alpha = if (FDColors.isDark) 0.4f else 0.08f)
                            ),
                        onClose = { isAlertasPanelOpen = false },
                        onProductClick = { alerta ->
                            // La pestaña sale de la MISMA regla que la tarea de la alerta.
                            val tabInicial = InventarioAlertasLogic.tareaDe(alerta.tipo).tabFicha
                            val producto = productoDeAlerta(alerta.productId)
                            if (producto != null) {
                                abrirDetalleProducto(producto, tabInicial)
                            } else {
                                abrirDetallePorId(alerta.productId, tabInicial)
                            }
                        },
                        onAccionAlerta = { alerta -> abrirTareaDeAlerta(alerta) },
                        onMarkAsRead = { viewModel.markAsRead(it.productId, it.tipo.name, it.mensaje, it.subclave) },
                        onMarcarTodasLasVistas = { viewModel.markAlertsAsRead() },
                        etiquetasPendientes = etiquetasPendientes,
                        onReintentarEtiquetas = { viewModel.cargarEtiquetasPendientes() },
                        onMarcarEtiquetasImpresas = { viewModel.marcarEtiquetasPendientesImpresas(it) },
                        lotesVencidosCount = if (mostrarConteo) lotesVencidosCount else 0,
                        onOpenBarrido = {
                            isAlertasPanelOpen = false
                            viewModel.setFilterPanelOpen(false)
                            mostrarBarridoSheet = true
                        }
                    )
                }
            }
        }

        // PANEL DETALLES: PANTALLA COMPLETA (overlay)
        if (selectedProductId != null) {
            val detailViewModel: ProductDetailViewModel = viewModel()
            val detailState = detailViewModel.uiState
            LaunchedEffect(detailState) {
                if (detailState is ProductDetailState.Success && detailState.isDeleted) {
                    closeSidePanels()
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FDColors.Background)
                    .despejarTecladoViora()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                ProductDetailScreen(
                    productId = selectedProductId!!,
                    initialTabIndex = detalleTabInicial,
                    modoEntradaInicial = modoEntradaDirecto,
                    modoSalidaInicial = modoSalidaDirecto,
                    mostrarAccionesCreacion = accionesCreacionTrasEntrada,
                    onCrearOtroProducto = {
                        closeSidePanels()
                        onNavigateToCrearProducto()
                    },
                    loteParaSalidaId = loteDirectoId,
                    onClose = { closeSidePanels() },
                    onEdit = { product -> onNavigateToEditarProducto(product.indice) },
                    onTabChanged = { detalleTabInicial = it },
                    onFocusModeChanged = onFocusModeChanged
                )
            }
        }

        if (mostrarSelectorParecido) {
            com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.DialogoSelectorParecido(
                productos = productosSedeState.value,
                onCerrar = { mostrarSelectorParecido = false },
                onElegir = { productoId ->
                    mostrarSelectorParecido = false
                    onNavigateToDuplicarProducto(productoId)
                }
            )
        }

        if (mostrarImportarLista) {
            com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.DialogoImportarLista(
                productos = productosSedeState.value,
                viewModel = importarListaViewModel,
                onCerrar = { mostrarImportarLista = false }
            )
        }

        if (mostrarAuditorInventario && selectedProductId == null) {
            BotAuditorInventarioSheet(
                productos = universoAuditor,
                reporte = reporteAuditor,
                onDismiss = {
                    mostrarAuditorInventario = false
                },
                onAbrirProducto = { pid, tab, loteNumero ->
                    abrirDetallePorId(pid, tab, loteNumero)
                },
                onCatalogoActualizado = {
                    viewModel.refreshInventory()
                }
            )
        }

        if (mostrarImportarCatalogo && puedeMostrarImportarCatalogo) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FDColors.Background)
                    .despejarTecladoViora()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                ImportarCatalogoScreen(
                    onClose = { mostrarImportarCatalogo = false },
                    onImported = {
                        mostrarImportarCatalogo = false
                        viewModel.refreshInventory()
                    }
                )
            }
        }

        if (mostrarTrasladosSheet && mostrarTraslados && trasladosViewModel != null && trasladosUiState != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.fondoAgrupado)
                    .despejarTecladoViora()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                com.app.administradorfarmadon.inventario.traslados.ui.TrasladosSheetApple(
                    uiState = trasladosUiState,
                    sucursalActualId = currentSucursalId,
                    sucursalActualNombre = currentSucursalNombre,
                    sucursales = sucursalesDisponibles,
                    productosOrigen = productosSedeState.value,
                    onSeleccionarTab = trasladosViewModel::seleccionarTab,
                    onSeleccionarDestino = trasladosViewModel::seleccionarDestino,
                    onBusquedaChange = trasladosViewModel::onBusquedaChange,
                    onAgregarProducto = trasladosViewModel::agregarProducto,
                    onCambiarLoteLinea = trasladosViewModel::cambiarLoteLinea,
                    onCambiarCantidadLinea = trasladosViewModel::cambiarCantidadLinea,
                    onAgregarOtroLote = trasladosViewModel::agregarOtroLote,
                    onQuitarLinea = trasladosViewModel::quitarLinea,
                    onNotaChange = trasladosViewModel::onNotaChange,
                    onEnviarTraslado = {
                        trasladosViewModel.enviarTraslado(
                            farmaciaId = currentFarmaciaId,
                            sucursalOrigenId = currentSucursalId,
                            sucursalOrigenNombre = currentSucursalNombre
                        )
                    },
                    onConfirmarRecepcion = { trasladoId ->
                        trasladosViewModel.confirmarRecepcion(
                            trasladoId = trasladoId,
                            farmaciaId = currentFarmaciaId,
                            sucursalDestinoId = currentSucursalId
                        )
                    },
                    onAnularTraslado = { trasladoId, precargarParaCorregir ->
                        trasladosViewModel.anularTraslado(
                            trasladoId = trasladoId,
                            farmaciaId = currentFarmaciaId,
                            sucursalOrigenId = currentSucursalId,
                            productosOrigen = productosSedeState.value,
                            precargarParaCorregir = precargarParaCorregir
                        )
                    },
                    onCerrar = { mostrarTrasladosSheet = false }
                )
            }
        }

        if (mostrarConteoSheet && mostrarConteo) {
            val conteoViewModel: com.app.administradorfarmadon.inventario.conteofisico.logica.ConteoFisicoViewModel = viewModel()
            val conteoUiState by conteoViewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(conteoUiState.aplicando) {
                conteoAplicando = conteoUiState.aplicando
            }
            LaunchedEffect(currentSucursalId) {
                if (conteoUiState.lineas.isEmpty()) {
                    conteoViewModel.seleccionarModo(
                        com.app.administradorfarmadon.inventario.conteofisico.logica.ModoConteoFisico.TODA_LA_SEDE,
                        productosSedeState.value
                    )
                }
            }
            DisposableEffect(Unit) {
                onDispose { conteoAplicando = false }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.fondoAgrupado)
                    .despejarTecladoViora()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                com.app.administradorfarmadon.inventario.conteofisico.ui.ConteoFisicoSheetApple(
                    uiState = conteoUiState,
                    sucursalActualNombre = currentSucursalNombre,
                    productosSede = productosSedeState.value,
                    onSeleccionarModo = { modo -> conteoViewModel.seleccionarModo(modo, productosSedeState.value) },
                    onSeleccionarFiltroGrupo = { grupo -> conteoViewModel.seleccionarFiltroGrupo(grupo, productosSedeState.value) },
                    onBusquedaChange = conteoViewModel::onBusquedaChange,
                    onEscanearOAgregar = conteoViewModel::escanearOAgregar,
                    onActualizarContado = conteoViewModel::actualizarContado,
                    onActualizarVencimiento = conteoViewModel::actualizarVencimiento,
                    onSeleccionarLote = conteoViewModel::seleccionarLote,
                    onMarcarCuadra = conteoViewModel::marcarCuadra,
                    onQuitarLinea = conteoViewModel::quitarLinea,
                    onMotivoChange = conteoViewModel::onMotivoChange,
                    onAplicarAjustes = {
                        conteoViewModel.aplicarAjustes(
                            farmaciaId = currentFarmaciaId,
                            sucursalId = currentSucursalId
                        )
                    },
                    onCerrar = { mostrarConteoSheet = false }
                )
            }
        }

        if (mostrarKardexSheet) {
            val kardexViewModel: com.app.administradorfarmadon.inventario.kardexglobal.logica.KardexGlobalViewModel = viewModel()
            val kardexUiState by kardexViewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(currentFarmaciaId, currentSucursalId) {
                kardexViewModel.cargarInicial(
                    farmaciaId = currentFarmaciaId,
                    sucursalId = currentSucursalId,
                    productosSede = productosSedeState.value
                )
            }
            val ctxKardex = androidx.compose.ui.platform.LocalContext.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.fondoAgrupado)
                    .despejarTecladoViora()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                com.app.administradorfarmadon.inventario.kardexglobal.ui.KardexGlobalSheetApple(
                    uiState = kardexUiState,
                    sucursalActualNombre = currentSucursalNombre,
                    mostrarTraslados = mostrarTraslados,
                    onBusquedaChange = kardexViewModel::onBusquedaChange,
                    onSeleccionarRango = { rango ->
                        kardexViewModel.seleccionarRango(
                            rango = rango,
                            farmaciaId = currentFarmaciaId,
                            sucursalId = currentSucursalId,
                            productosSede = productosSedeState.value
                        )
                    },
                    onSeleccionarCategoria = kardexViewModel::seleccionarCategoria,
                    onCargarMas = kardexViewModel::cargarMas,
                    onExportarKardex = {
                        kardexViewModel.exportarKardex(ctxKardex, currentSucursalNombre)
                    },
                    onExportarInventario = {
                        kardexViewModel.exportarInventario(
                            context = ctxKardex,
                            sucursalNombre = currentSucursalNombre,
                            productosSede = productosSedeState.value
                        )
                    },
                    onCerrar = { mostrarKardexSheet = false }
                )
            }
        }

        if (mostrarEtiquetasSheet) {
            val etiquetasViewModel: com.app.administradorfarmadon.inventario.etiquetasmasivas.logica.EtiquetasMasivasViewModel = viewModel()
            val etiquetasUiState by etiquetasViewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) {
                etiquetasViewModel.limpiarMensajes()
            }
            val ctxEtiquetas = androidx.compose.ui.platform.LocalContext.current
            val catalogoEtiquetas = remember(productosSedeState.value) {
                etiquetasViewModel.construirCatalogo(productosSedeState.value)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.fondoAgrupado)
                    .despejarTecladoViora()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                com.app.administradorfarmadon.inventario.etiquetasmasivas.ui.EtiquetasMasivasSheetApple(
                    uiState = etiquetasUiState,
                    sucursalActualNombre = currentSucursalNombre,
                    productosSede = productosSedeState.value,
                    catalogoItems = catalogoEtiquetas,
                    onBusquedaChange = etiquetasViewModel::onBusquedaChange,
                    onSeleccionarFiltro = etiquetasViewModel::seleccionarFiltro,
                    onToggleIncluirPrecio = etiquetasViewModel::toggleIncluirPrecio,
                    onAjustarCopias = etiquetasViewModel::ajustarCopias,
                    onSeleccionarPendientes = {
                        etiquetasViewModel.seleccionarConStock(productosSedeState.value)
                    },
                    onLimpiarSeleccion = etiquetasViewModel::limpiarSeleccion,
                    onImprimir = {
                        etiquetasViewModel.imprimir(ctxEtiquetas, productosSedeState.value)
                    },
                    onCerrar = { mostrarEtiquetasSheet = false }
                )
            }
        }

        if (mostrarBarridoSheet && mostrarConteo) {
            val barridoViewModel: com.app.administradorfarmadon.inventario.barridovencidos.logica.BarridoVencidosViewModel =
                viewModel()
            val barridoUiState by barridoViewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(barridoUiState.aplicando) {
                barridoAplicando = barridoUiState.aplicando
            }
            LaunchedEffect(Unit) {
                barridoViewModel.iniciar(productosSedeState.value)
            }
            DisposableEffect(Unit) {
                onDispose { barridoAplicando = false }
            }
            val ctxBarrido = androidx.compose.ui.platform.LocalContext.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.fondoAgrupado)
                    .despejarTecladoViora()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                com.app.administradorfarmadon.inventario.barridovencidos.ui.BarridoVencidosSheet(
                    uiState = barridoUiState,
                    sucursalNombre = currentSucursalNombre,
                    simboloMoneda = MonedaHelper.simboloMoneda(),
                    motivoBloqueo = barridoViewModel.motivoNoConfirmable(barridoUiState),
                    onToggleLinea = barridoViewModel::alternarLinea,
                    onSeleccionarVisibles = barridoViewModel::seleccionarVisibles,
                    onFijarGrupoFiltro = barridoViewModel::fijarGrupoFiltro,
                    onFijarDestino = barridoViewModel::fijarDestino,
                    onGuiaChange = barridoViewModel::fijarGuia,
                    onActaChange = barridoViewModel::fijarActa,
                    onFijarCompensacion = barridoViewModel::fijarCompensacion,
                    onFijarMotivoCuarentena = barridoViewModel::fijarMotivoCuarentena,
                    onConfirmar = {
                        barridoViewModel.aplicar(currentFarmaciaId, currentSucursalId)
                    },
                    onReintentar = barridoViewModel::reintentarPendientes,
                    onCerrarResultado = barridoViewModel::cerrarResultado,
                    onExportar = {
                        barridoViewModel.exportar(ctxBarrido, currentSucursalNombre)
                    },
                    onVerLote = { productoId, loteNumero ->
                        mostrarBarridoSheet = false
                        abrirDetallePorId(productoId, 0, loteNumero)
                    },
                    onCerrar = { mostrarBarridoSheet = false }
                )
            }
        }

    }
    }
}

/** Referencia mutable sin recomposición para anclas de paneles flotantes. */
private class BoundsAnclaInventarioRef(
    var contenedor: Rect? = null,
    var alertas: Rect? = null,
    var filtros: Rect? = null
)

/**
 * Aviso de error a pantalla completa: causa, siguiente paso y botón visible.
 *
 * Se usa cuando la carga inicial o una búsqueda fallan. La causa va en
 * palabras simples (dueño: TraductorErroresHumanos) y el reintento es un
 * botón que se ve, no un texto perdido.
 *
 * @param aviso Causa en palabras simples + siguiente paso.
 * @param textoBoton Texto del botón de reintento ("Volver a cargar").
 * @param onReintentar Qué pasa al tocar el botón.
 */
@Composable
private fun AvisoErrorInventario(
    aviso: TraductorErroresHumanos.AvisoHumano,
    textoBoton: String,
    onReintentar: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.ErrorOutline, null, tint = FDColors.Error, modifier = Modifier.size(40.dp))
            Text(aviso.causa, color = FDColors.TextPrimary, style = FDType.Body, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(aviso.siguientePaso, color = FDColors.TextSecondary, style = FDType.Caption)
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onReintentar,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FDColors.Primary,
                    contentColor = FDColors.PrimaryText
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(textoBoton, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Error compacto en el pie de la lista, con su botón de reintento.
 *
 * Aparece cuando falla traer más productos (o la carga inicial con lista en
 * pantalla): la lista que ya se ve no se pierde, el aviso vive en el pie.
 *
 * @param aviso Causa en palabras simples + siguiente paso.
 * @param onReintentar Qué pasa al tocar Reintentar.
 */
@Composable
private fun AvisoErrorPie(
    aviso: TraductorErroresHumanos.AvisoHumano,
    onReintentar: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(aviso.causa, style = FDType.Caption.copy(color = FDColors.TextSecondary, fontSize = 12.sp))
        Text(aviso.siguientePaso, style = FDType.Caption.copy(color = FDColors.TextTertiary, fontSize = 12.sp))
        Button(
            onClick = onReintentar,
            colors = ButtonDefaults.buttonColors(
                containerColor = FDColors.Primary,
                contentColor = FDColors.PrimaryText
            ),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text("Reintentar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Ruedita chica con texto para cargas que conservan la lista en pantalla.
 *
 * Se usa mientras una búsqueda viaja con resultados visibles: la persona ve
 * que algo pasa sin perder lo que ya encontró.
 *
 * @param texto Qué se está haciendo ("Buscando…").
 */
@Composable
private fun FilaCargaPequena(texto: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
    ) {
        CargaApple(size = 14.dp, strokeWidth = 2.dp, color = EstiloApple.acento)
        Text(texto, style = FDType.Caption.copy(color = FDColors.TextSecondary, fontSize = 12.sp))
    }
}

/**
 * Estado de la lista que sobrevive al giro de la tablet.
 *
 * Guarda la fila visible y su desplazamiento en cada movimiento; al girar, la
 * lista vuelve al mismo punto en vez de saltar al inicio. Si la lista
 * encogió, el índice se recorta a una fila que existe.
 *
 * @param totalVisible Filas que tiene la lista ahora.
 * @return Estado de la lista posicionado donde estaba la persona.
 */
@Composable
private fun recordarEstadoListaInventario(totalVisible: Int): LazyListState {
    var indiceGuardado by rememberSaveable { mutableIntStateOf(0) }
    val estado = rememberLazyListState(
        initialFirstVisibleItemIndex = resolverIndiceInicialLista(indiceGuardado, totalVisible)
    )
    LaunchedEffect(estado) {
        snapshotFlow { estado.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { indice ->
                indiceGuardado = indice
            }
    }
    return estado
}

/**
 * Filas de productos de la lista visible (una sola dueña del dibujo).
 *
 * La usan tanto la lista normal como la lista que se conserva mientras una
 * búsqueda viaja: un solo lugar dibuja las filas, sin copias.
 *
 * @param productos Filas visibles ya filtradas y ordenadas.
 * @param cols Anchos de columna según el espacio disponible.
 * @param s Medidas adaptativas de la pantalla.
 * @param isCompact true si un panel lateral está abierto.
 * @param selectedProductId Ficha abierta en detalle, si la hay.
 * @param onAbrir Qué pasa al tocar una fila.
 */
private fun LazyListScope.filasProductosInventario(
    productos: List<PharmProduct>,
    cols: InventoryColumns,
    s: MedidaAdaptativa,
    isCompact: Boolean,
    selectedProductId: String?,
    onAbrir: (PharmProduct) -> Unit
) {
    items(
        items = productos,
        key = { it.id },
        contentType = { "product_row" }
    ) { product ->
        ProductRow(
            product = product,
            s = s,
            cols = cols,
            isCompact = isCompact,
            isSelected = product.id == selectedProductId,
            onProductClick = onAbrir
        )
    }
}

@Composable
private fun TiraContextualInventarioApple(
    visible: Boolean,
    colorPunto: Color,
    mensaje: String,
    textoAccion: String,
    onAccion: () -> Unit,
    textoSecundario: String? = null,
    onSecundario: (() -> Unit)? = null
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(180)) + fadeIn(tween(180)),
        exit = shrinkVertically(tween(150)) + fadeOut(tween(150))
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(colorPunto)
                )
                Text(
                    text = mensaje,
                    color = EstiloApple.textoTitulo,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                if (textoSecundario != null && onSecundario != null) {
                    Text(
                        text = textoSecundario,
                        color = EstiloApple.textoSecundario,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable(onClick = onSecundario)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                Text(
                    text = textoAccion,
                    color = EstiloApple.acento,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(EstiloApple.acento.copy(alpha = 0.12f))
                        .clickable(onClick = onAccion)
                        .padding(horizontal = 13.dp, vertical = 6.dp)
                )
            }
        }
    }
}



