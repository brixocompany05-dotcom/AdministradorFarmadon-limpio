package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.esCambioSede
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.filtrarSobreTodaLaSede
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverIndiceInicialLista
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverPie
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.ui.AlertasSidePanel
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.animacion.rememberInventarioLayoutState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.InventarioHeaderToolbar
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.SaaSBackground
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.paginacion.InfiniteLoadingFooter
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.EmptyInventarioState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.SinResultadosBusqueda
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.ProductRow
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.InventarioTableHeader
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.InventoryColumns
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.DialogosMantenimientoInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.InventarioTableFooter
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.ProductRowSkeleton
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CapturaEscaneoHardware
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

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
    onDetailStateChanged: (Boolean) -> Unit = {},
    onFocusModeChanged: (Boolean) -> Unit = {},
    productoIdInicial: String? = null,
    abrirEnModoEntrada: Boolean = false,
    volverACrearTrasEntrada: Boolean = false,
    onConsumirNavegacionDirecta: () -> Unit = {}
) {
    val s = recordarMedidaAdaptativa()

    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val estadoTab by viewModel.estadoTab.collectAsStateWithLifecycle()
    // Lista visible: el cálculo derivado mismo, sin copia en el estado (R25).
    val listaVisible by viewModel.listaVisible.collectAsStateWithLifecycle()
    // Universo completo de la sede: base de los conteos del panel de filtros y resolución inmediata de alertas (R25).
    val productosSede by viewModel.productosSede.collectAsStateWithLifecycle()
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
    // saveable: girar la tablet no cierra la ventana abierta; el proceso sigue
    // vivo en el ViewModel y al volver se ve el mismo avance.
    var mostrarMantenimientoCatalogo by rememberSaveable { mutableStateOf(false) }
    var mostrarMantenimientoCategorias by rememberSaveable { mutableStateOf(false) }
    var mostrarReparacionIdentidad by rememberSaveable { mutableStateOf(false) }
    var detalleTabInicial by rememberSaveable { mutableIntStateOf(0) }
    val focusRequesterBuscador = remember { FocusRequester() }

    val permiteMantenimiento = remember {
        com.app.administradorfarmadon.compartido.logica.PuertaDueno
            .puedeOperarDinero(com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.rol)
    }

    // Modo Conteo Físico retirado de la tabla: cada producto se cuadra desde su
    // ficha ("Ajustar stock"), sin abrir las 50 filas ni mezclar tareas (R25).

    LaunchedEffect(productoIdInicial, abrirEnModoEntrada, volverACrearTrasEntrada) {
        if (!productoIdInicial.isNullOrBlank()) {
            selectedProductId = productoIdInicial
            modoEntradaDirecto = abrirEnModoEntrada
            accionesCreacionTrasEntrada = volverACrearTrasEntrada
            onDetailStateChanged(true)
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
        onDetailStateChanged(false)
        PerfTracker.clearCache()
        if (!idCerrado.isNullOrBlank()) viewModel.sincronizarFichaDelDetalle(idCerrado)
    }

    val closeSidePanels = {
        viewModel.setFilterPanelOpen(false)
        isAlertasPanelOpen = false
        mostrarMantenimientoCatalogo = false
        mostrarMantenimientoCategorias = false
        mostrarReparacionIdentidad = false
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

    val hayAlgoQueCerrarInventario = isKeyboardVisibleInventario ||
        selectedProductId != null ||
        isAlertasPanelOpen ||
        mostrarMantenimientoCategorias ||
        mostrarReparacionIdentidad ||
        mostrarMantenimientoCatalogo ||
        uiState.isFilterPanelOpen

    BackHandler(enabled = hayAlgoQueCerrarInventario) {
        when {
            isKeyboardVisibleInventario -> {
                keyboardControllerInventario?.hide()
                focusManagerInventario.clearFocus(force = true)
            }
            selectedProductId != null -> cerrarDetalle()
            isAlertasPanelOpen -> isAlertasPanelOpen = false
            mostrarMantenimientoCategorias -> mostrarMantenimientoCategorias = false
            mostrarReparacionIdentidad -> mostrarReparacionIdentidad = false
            mostrarMantenimientoCatalogo -> mostrarMantenimientoCatalogo = false
            uiState.isFilterPanelOpen -> viewModel.setFilterPanelOpen(false)
        }
    }

    val lazyListState = recordarEstadoListaInventario(totalVisible = listaVisible.size)

    // Abre el detalle de un producto con contexto precargado (0ms) y todo panel cerrado.
    fun abrirDetalleProducto(p: PharmProduct, initialTab: Int = 0) {
        closeSidePanels()
        detalleTabInicial = initialTab
        selectedProductId = p.id
        PerfTracker.cachedDetailProduct = MoldeProductos(
            indice = p.id,
            nombre = p.name,
            codigo = p.code,
            categoriaPrincipal = p.category,
            empaque = p.empaque,
            stockMinimoBase = p.minStock.toDouble(),
            requiereReceta = p.controlReceta,
            concentracion = p.concentration,
            contenido = p.content,
            ubicacion = p.ubicacion,
            clasificacionControl = p.clasificacionControl,
            proveedorBaseId = p.proveedorId,
            proveedorBaseNombre = p.proveedor
        )
        onDetailStateChanged(true)
    }

    // Ficha viva de una alerta: primero lo que se ve en la tabla, luego la
    // página ya cargada, y si no, el universo completo de la sede en memoria (R25).
    fun productoDeAlerta(productId: String): PharmProduct? =
        listaVisible.firstOrNull { it.id == productId }
            ?: uiState.productsList.firstOrNull { it.id == productId }
            ?: productosSede.firstOrNull { it.id == productId }

    // Abre el detalle solo por id (la ficha no está en memoria): el detalle la
    // trae del servidor con su pestaña, y los modos arrancan limpios.
    fun abrirDetallePorId(productId: String, tabInicial: Int) {
        viewModel.setFilterPanelOpen(false)
        isAlertasPanelOpen = false
        modoEntradaDirecto = false
        modoSalidaDirecto = false
        loteDirectoId = null
        detalleTabInicial = tabInicial
        selectedProductId = productId
        onDetailStateChanged(true)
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
    val currentSucursalId = sedeCruda.ifBlank { SessionManager.sucursalIdEfectiva }
    var sedeAnterior by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(currentSucursalId) {
        if (currentSucursalId.isBlank()) return@LaunchedEffect
        if (sedeAnterior.isNullOrBlank()) {
            // Una sola carga al entrar: el ViewModel ya pidió esta sede en su
            // init. Repetirla aquí reiniciaba la escucha y volvía a leer todo.
            sedeAnterior = currentSucursalId
            return@LaunchedEffect
        }
        if (esCambioSede(sedeAnterior, currentSucursalId)) {
            sedeAnterior = currentSucursalId
            closeSidePanels()
            viewModel.alCambiarSede()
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
    // Universo completo de la sede ya observado arriba como SSOT para alertas y filtros (R25).
    // Organizador de categorías y verificación de identidad: estado y ejecución
    // viven en el ViewModel, así el giro de la tablet no corta el proceso.
    val catalogoCategorias by viewModel.catalogoCategorias.collectAsStateWithLifecycle()
    val errorCatalogoCategorias by viewModel.errorCatalogoCategorias.collectAsStateWithLifecycle()
    val operacionCategoria by viewModel.operacionCategoria.collectAsStateWithLifecycle()
    val estadoReparacionIdentidad by viewModel.estadoReparacionIdentidad.collectAsStateWithLifecycle()

    // Detección de fin de lista -> pide siguiente lote al ViewModel.
    // Cuando la tabla ya se resuelve sobre toda la sede (pestaña, filtros o
    // búsqueda escrita, con la foto completa) no hay nada más que traer: pedir
    // páginas solo gastaría lecturas de Firebase y encendería un "cargando" que
    // no aporta. La decisión la toma la MISMA regla que el ViewModel usa para
    // elegir el universo de la tabla (dueña única, F1).
    LaunchedEffect(
        lazyListState,
        listaVisible.size,
        uiState.isLoadingMore,
        uiState.endOfListReached,
        estadoTab,
        filterState,
        searchQuery
    ) {
        if (filtrarSobreTodaLaSede(estadoTab, filterState, searchQuery.isNotBlank()) && opcionesFiltros.completas) {
            return@LaunchedEffect
        }
        snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { lastIndex ->
                val total = listaVisible.size
                if (lastIndex != null && total > 0 && lastIndex >= total - 20 && !uiState.isLoadingMore && !uiState.isLoading && !uiState.endOfListReached) {
                    viewModel.cargarMas()
                }
            }
    }

    fun abrirPanelAlertas() {
        viewModel.setFilterPanelOpen(false)
        viewModel.cargarAlertasTodaLaSede()
        // La tanda de etiquetas por reimprimir se lee al abrir: es trabajo de la
        // mañana y se ofrece junto a las alertas, sin pedirla en cada entrada.
        viewModel.cargarEtiquetasPendientes()
        isAlertasPanelOpen = true
    }

    // Al abrir el centro de alertas/notificaciones, se marcan automáticamente como vistas
    // (experiencia profesional e higiénica estilo startup: Slack, Linear, GitHub, iOS Notification Center).
    // El badge se limpia de inmediato sin obligar a la persona a presionar un botón manual de "marcar como leído".
    LaunchedEffect(isAlertasPanelOpen, alertas) {
        if (isAlertasPanelOpen && alertas.isNotEmpty() && unreadAlertsCount > 0) {
            viewModel.markAlertsAsRead()
        }
    }

    val productsList = uiState.productsList
    val isLoadingProducts = uiState.isLoading

    // Insignia con la fuente única de filtros: cada filtro cuenta una sola vez.
    val activeFiltersCount = remember(filterState) {
        com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic.contarFiltrosActivos(filterState)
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

    val detailViewModel: ProductDetailViewModel = viewModel()
    val detailState = detailViewModel.uiState
    LaunchedEffect(detailState) {
        val st = detailState
        if (st is ProductDetailState.Success) {
            if (st.isDeleted) closeSidePanels()
        }
    }

    // ── ESTRUCTURA PRINCIPAL (Enterprise Dark) ──────────────────
    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding().background(SaaSBackground)) {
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
            habilitado = selectedProductId == null &&
                !mostrarMantenimientoCatalogo &&
                !mostrarMantenimientoCategorias &&
                !mostrarReparacionIdentidad,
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

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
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
                        s = s,
                        puedeMantenimiento = permiteMantenimiento,
                        onOpenMantenimiento = { mostrarMantenimientoCatalogo = true },
                        estadoTab = estadoTab,
                        onSelectTab = { viewModel.seleccionarEstadoTab(it) },
                        totalProductosCount = uiState.totalProductsCount,
                        porReponerCount = uiState.porReponerCount,
                        porVencerCount = uiState.nearExpiryCount + uiState.expiredCount,
                        pausadosCount = (uiState.totalProductsCount - uiState.activeProductsCount).coerceAtLeast(0)
                    )

                    // 2. TABLA INSET GROUPED (Hero principal estilo iPadOS Pro con Footer de métricas integrado)
                    Surface(
                        color = FDColors.Surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.8.dp, FDColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = s.padScreenH)
                            .padding(top = 8.dp, bottom = 12.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = lazyListState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.Top
                            ) {
                            stickyHeader(key = "table_header") {
                                InventarioTableHeader(
                                    cols = layoutState.cols,
                                    s = s,
                                    onToggleSort = { viewModel.toggleSort(it) },
                                    columnaOrden = uiState.sortColumn,
                                    direccionOrden = uiState.sortDirection
                                )
                            }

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
                                items(10) {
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

                            // Pie honesto: error con reintento, ruedita de búsqueda o carga de más.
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
                                    PieInventario.Oculto -> InfiniteLoadingFooter(
                                        isLoadingMore = false,
                                        errorMessage = null
                                    )
                                }
                            }
                        }

                        // Pie de estado de la tabla (Footer estilo macOS / iPadOS Pro)
                        InventarioTableFooter(
                            totalMostrados = listaVisible.size,
                            totalSede = uiState.totalProductsCount,
                            valorTotal = uiState.totalInventoryValue,
                            metricasCompletas = uiState.metricasCompletas,
                            sinStockCount = uiState.outOfStockCount,
                            porVencerCount = uiState.nearExpiryCount + uiState.expiredCount,
                            monedaSimbolo = MonedaHelper.simboloMoneda(),
                            errorMetricas = uiState.errorMetricas,
                            onReintentarMetricas = { viewModel.reintentarMetricas() }
                        )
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

            AnimatedVisibility(
                visible = uiState.isFilterPanelOpen,
                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                val panelWidth = (maxWidth * 0.35f).coerceIn(360.dp, 420.dp)
                Box(
                    modifier = Modifier
                        .width(panelWidth)
                        .fillMaxHeight()
                        .padding(end = 12.dp, top = 8.dp, bottom = 12.dp)
                ) {
                    FilterSidePanel(
                        filterState = filterState,
                        products = productosSede,
                        modifier = Modifier
                            .fillMaxSize()
                            .shadow(
                                elevation = 20.dp,
                                shape = RoundedCornerShape(20.dp),
                                spotColor = Color.Black.copy(alpha = if (FDColors.isDark) 0.7f else 0.25f),
                                ambientColor = Color.Black.copy(alpha = if (FDColors.isDark) 0.5f else 0.15f)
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
                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                val panelWidth = (maxWidth * 0.35f).coerceIn(360.dp, 420.dp)
                Box(
                    modifier = Modifier
                        .width(panelWidth)
                        .fillMaxHeight()
                        .padding(end = 12.dp, top = 8.dp, bottom = 12.dp)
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
                            .fillMaxSize()
                            .shadow(
                                elevation = 20.dp,
                                shape = RoundedCornerShape(20.dp),
                                spotColor = Color.Black.copy(alpha = if (FDColors.isDark) 0.7f else 0.25f),
                                ambientColor = Color.Black.copy(alpha = if (FDColors.isDark) 0.5f else 0.15f)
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
                        etiquetasPendientes = etiquetasPendientes,
                        onReintentarEtiquetas = { viewModel.cargarEtiquetasPendientes() },
                        onMarcarEtiquetasImpresas = { viewModel.marcarEtiquetasPendientesImpresas(it) }
                    )
                }
            }
        }

        // DIÁLOGOS ADMINISTRATIVOS DEL CATÁLOGO (solo dueño/encargado)
        DialogosMantenimientoInventario(
            mostrarCatalogo = mostrarMantenimientoCatalogo,
            onDismissCatalogo = { mostrarMantenimientoCatalogo = false },
            mostrarReparacionIdentidad = mostrarReparacionIdentidad,
            onDismissReparacionIdentidad = { mostrarReparacionIdentidad = false },
            estadoReparacion = estadoReparacionIdentidad,
            onIniciarReparacion = { viewModel.iniciarReparacionIdentidad() },
            onAbrirCategorias = {
                mostrarMantenimientoCatalogo = false
                mostrarMantenimientoCategorias = true
            },
            onAbrirIdentidad = {
                mostrarMantenimientoCatalogo = false
                // Cada apertura arranca limpia: el estado vive en el ViewModel.
                viewModel.reiniciarReparacionIdentidad()
                mostrarReparacionIdentidad = true
            }
        )

        // PANTALLA COMPLETA: ORGANIZADOR DE CATEGORÍAS (Overlay de pantalla completa, cero diálogo)
        if (mostrarMantenimientoCategorias) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FDColors.Background)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                PantallaMantenimientoCategorias(
                    onVolver = {
                        mostrarMantenimientoCategorias = false
                        // cargarPaginaInicial ya pide la foto completa de la sede:
                        // pedirla también aquí cancelaba esa lectura y leía doble.
                        viewModel.cargarPaginaInicial()
                    },
                    categorias = catalogoCategorias,
                    errorCarga = errorCatalogoCategorias,
                    operacion = operacionCategoria,
                    // Auto-descubrimiento con la verdad de TODA la sede (no solo la
                    // página cargada): una categoría escrita en un producto que aún
                    // no se ha bajado a ver también se registra en el diccionario.
                    categoriasEnMemoria = remember(productosSede) {
                        productosSede.map { it.category }.filter { it.isNotBlank() }.distinct()
                    },
                    onAbrir = { memorias -> viewModel.abrirMantenimientoCategorias(memorias) },
                    onCerrar = { viewModel.cerrarMantenimientoCategorias() },
                    onRenombrar = { origen, nuevoNombre -> viewModel.renombrarCategoria(origen, nuevoNombre) },
                    onFusionar = { origen, destino -> viewModel.fusionarCategorias(origen, destino) },
                    onContarProductos = { categoria -> viewModel.contarProductosDeCategoria(categoria) },
                    onReintentarOperacion = { viewModel.reintentarOperacionCategoria() },
                    onCerrarOperacion = { viewModel.cerrarOperacionCategoria() }
                )
            }
        }

        // PANEL DETALLES: PANTALLA COMPLETA (overlay)
        if (selectedProductId != null) {            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FDColors.Background)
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
    }
}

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
        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = FDColors.Primary)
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
    var desplazamientoGuardado by rememberSaveable { mutableIntStateOf(0) }
    val estado = rememberLazyListState(
        initialFirstVisibleItemIndex = resolverIndiceInicialLista(indiceGuardado, totalVisible),
        initialFirstVisibleItemScrollOffset = desplazamientoGuardado
    )
    LaunchedEffect(estado) {
        snapshotFlow { estado.firstVisibleItemIndex to estado.firstVisibleItemScrollOffset }
            .collect { (indice, desplazamiento) ->
                indiceGuardado = indice
                desplazamientoGuardado = desplazamiento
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
        Column(modifier = Modifier.fillMaxWidth()) {
            ProductRow(
                product = product, s = s, cols = cols, isCompact = isCompact,
                isSelected = product.id == selectedProductId,
                onProductClick = { p -> onAbrir(p) }
            )
        }
    }
}

