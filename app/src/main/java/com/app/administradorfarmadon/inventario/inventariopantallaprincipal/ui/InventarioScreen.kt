package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SearchOff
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import java.util.Locale
import com.app.administradorfarmadon.inventario.compartido.logica.PerfTracker
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailState
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailViewModel
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.ProductDetailScreen
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioBusquedaEstado
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioViewModel
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.ui.AlertasSidePanel
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.animacion.rememberInventarioLayoutState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.InventarioHeaderToolbar
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.SaaSBackground
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.paginacion.InfiniteLoadingFooter
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.EmptyInventarioState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.InventarioTableHeader
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.ProductRow
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.ProductRowSkeleton

/**
 * Pantalla Principal de Inventario (Enterprise SaaS Tablet Horizontal).
 * Sigue la regla R6: UI limpia, desacoplada de la lógica y dividida en componentes modulares.
 *
 * Zoom fijo del módulo: todo Inventario se ve 15% más pequeño.
 * Un solo número (EscalaInventario). Fuera del módulo no cambia nada.
 */
const val EscalaInventario = 0.85f

/** Envuelve el contenido del módulo con el zoom fijo (una sola verdad). */
@Composable
fun ZoomInventario(content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val reducida = remember(base) {
        Density(density = base.density * EscalaInventario, fontScale = base.fontScale)
    }
    CompositionLocalProvider(LocalDensity provides reducida) { content() }
}
@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InventarioScreen(
    viewModel: InventarioViewModel = viewModel(),
    onNavigateToCrearProducto: () -> Unit = {},
    onNavigateToEditarProducto: (String) -> Unit = {},
    onDetailStateChanged: (Boolean) -> Unit = {},
    onFocusModeChanged: (Boolean) -> Unit = {},
    productoIdInicial: String? = null,
    abrirEnModoEntrada: Boolean = false,
    onConsumirNavegacionDirecta: () -> Unit = {}
) {
    val s = recordarMedidaAdaptativa()

    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val estadoTab by viewModel.estadoTab.collectAsStateWithLifecycle()
    val searchQuery = uiState.searchQuery

    var selectedProductId by rememberSaveable { mutableStateOf<String?>(null) }
    var modoEntradaDirecto by rememberSaveable { mutableStateOf(false) }
    var isAlertasPanelOpen by remember { mutableStateOf(false) }
    var mostrarMantenimientoCatalogo by remember { mutableStateOf(false) }
    var mostrarMantenimientoCategorias by remember { mutableStateOf(false) }
    var mostrarReparacionIdentidad by remember { mutableStateOf(false) }
    var detalleTabInicial by rememberSaveable { mutableIntStateOf(0) }
    val focusRequesterBuscador = remember { FocusRequester() }

    val permiteMantenimiento = remember {
        com.app.administradorfarmadon.compartido.logica.PuertaDueno
            .puedeOperarDinero(com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.rol)
    }

    LaunchedEffect(productoIdInicial, abrirEnModoEntrada) {
        if (!productoIdInicial.isNullOrBlank()) {
            selectedProductId = productoIdInicial
            modoEntradaDirecto = abrirEnModoEntrada
            onDetailStateChanged(true)
            onConsumirNavegacionDirecta()
        }
    }

    val closeSidePanels = {
        viewModel.setFilterPanelOpen(false)
        isAlertasPanelOpen = false
        mostrarMantenimientoCatalogo = false
        mostrarMantenimientoCategorias = false
        mostrarReparacionIdentidad = false
        modoEntradaDirecto = false
        PerfTracker.clearCache()
        if (selectedProductId != null) {
            selectedProductId = null
            onDetailStateChanged(false)
        }
    }

    // BackHandler: teclado primero, luego detalle/alertas/filtros (anti-cierre accidental)
    val focusManagerInventario = LocalFocusManager.current
    val keyboardControllerInventario = LocalSoftwareKeyboardController.current
    val densityInventario = LocalDensity.current
    val isKeyboardVisibleInventario = WindowInsets.ime.getBottom(densityInventario) > 0

    BackHandler(enabled = true) {
        when {
            isKeyboardVisibleInventario -> {
                keyboardControllerInventario?.hide()
                focusManagerInventario.clearFocus(force = true)
            }
            selectedProductId != null -> {
                selectedProductId = null
                modoEntradaDirecto = false
                onDetailStateChanged(false)
                PerfTracker.clearCache()
            }
            isAlertasPanelOpen -> isAlertasPanelOpen = false
            mostrarMantenimientoCategorias -> mostrarMantenimientoCategorias = false
            mostrarReparacionIdentidad -> mostrarReparacionIdentidad = false
            mostrarMantenimientoCatalogo -> mostrarMantenimientoCatalogo = false
            uiState.isFilterPanelOpen -> viewModel.setFilterPanelOpen(false)
            else -> Unit
        }
    }

    val lazyListState = rememberLazyListState()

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

    // Recarga reactiva si el usuario cambia de sede desde la cabecera
    val currentSucursalId = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.sucursalIdEfectiva
    LaunchedEffect(currentSucursalId) {
        if (currentSucursalId.isNotBlank()) {
            viewModel.cargarPaginaInicial()
        }
    }

    // Contrato de frescura: alertas leídas + métricas y alertas vivas de la sede al entrar o volver a primer plano (R8/R14)
    val alertasLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(alertasLifecycleOwner) {
        viewModel.refrescarAlertasLeidas()
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refrescarAlertasLeidas()
                viewModel.refrescarMetricasYAlertas()
            }
        }
        alertasLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { alertasLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Detección de fin de lista -> pide siguiente lote al ViewModel
    LaunchedEffect(lazyListState, uiState.pagedProducts.size, uiState.isLoadingMore, uiState.endOfListReached) {
        snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { lastIndex ->
                val total = uiState.pagedProducts.size
                if (lastIndex != null && total > 0 && lastIndex >= total - 20 && !uiState.isLoadingMore && !uiState.isLoading && !uiState.endOfListReached) {
                    viewModel.cargarMas()
                }
            }
    }

    val alertas by viewModel.alertas.collectAsStateWithLifecycle()
    val unreadAlertIds by viewModel.unreadAlertIds.collectAsStateWithLifecycle()
    val readInfoMap by viewModel.readInfoMap.collectAsStateWithLifecycle()

    fun abrirPanelAlertas() {
        viewModel.cargarAlertasTodaLaSede()
        isAlertasPanelOpen = true
    }

    val productsList = uiState.productsList
    val isLoadingProducts = uiState.isLoading

    val activeFiltersCount = remember(filterState, uiState) {
        uiState.selectedCategories.size + uiState.selectedUseCases.size +
            filterState.estadoStock.size + filterState.clasificacion.size + filterState.categorias.size +
            (if (filterState.vencimiento.isNotBlank()) 1 else 0) +
            (if (filterState.precioMax < Float.MAX_VALUE) 1 else 0) +
            (if (filterState.ubicacion.isNotBlank()) 1 else 0) +
            (if (filterState.soloConLotes) 1 else 0) +
            (if (filterState.requiereReceta) 1 else 0) +
            (if (filterState.soloRefrigerados) 1 else 0) +
            (if (filterState.stockBajoMinimo) 1 else 0)
    }

    // Estados honestos de carga y búsqueda server-side
    val busquedaEstado = uiState.busquedaEstado
    val isBusquedaCargando = busquedaEstado is InventarioBusquedaEstado.Cargando
    val isBusquedaVacia = busquedaEstado is InventarioBusquedaEstado.BusquedaVacia || busquedaEstado is InventarioBusquedaEstado.BusquedaVaciaAlias
    val isCargandoInicial = isLoadingProducts && uiState.pagedProducts.isEmpty() && !isBusquedaCargando

    val detailViewModel: ProductDetailViewModel = viewModel()
    val detailState = detailViewModel.uiState
    LaunchedEffect(detailState) {
        val st = detailState
        if (st is ProductDetailState.Success) {
            if (st.isDeleted) closeSidePanels()
        }
    }

    // ── ESTRUCTURA PRINCIPAL (Enterprise Dark) ──────────────────
    ZoomInventario {
    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding().background(SaaSBackground)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layoutState = rememberInventarioLayoutState(
                isDetailOpen = selectedProductId != null,
                isFilterPanelOpen = uiState.isFilterPanelOpen,
                screenWidth = maxWidth
            )
            val isCompactMode = layoutState.detailWidth > 10.dp || layoutState.filterWidth > 10.dp

            Row(modifier = Modifier.fillMaxSize()) {
                // PANEL IZQUIERDO: INVENTARIO (MASTER)
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // 1. FIXED TOP: HEADER + TOOLBAR
                    InventarioHeaderToolbar(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { viewModel.onSearchQueryChanged(it) },
                        focusRequester = focusRequesterBuscador,
                        onSearchSubmit = { focusManagerInventario.clearFocus() },
                        activeFiltersCount = activeFiltersCount,
                        onOpenFilters = { viewModel.setFilterPanelOpen(true) },
                        hayAlertasActivas = alertas.isNotEmpty(),
                        hayCriticas = alertas.any { it.severidad == InventarioAlertasLogic.Severidad.CRITICA },
                        onOpenAlerts = { abrirPanelAlertas() },
                        onNavigateToCrearProducto = onNavigateToCrearProducto,
                        s = s,
                        puedeMantenimiento = permiteMantenimiento,
                        onOpenMantenimiento = { mostrarMantenimientoCatalogo = true }
                    )

                    // 2. CINTA DE MÉTRICAS HUMANA SLIM (42dp de alto, Adaptativa al Tema Claro/Oscuro)
                    Surface(
                        color = FDColors.SurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, FDColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .padding(horizontal = s.padScreenH)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val totalValor = remember(uiState.pagedProducts) {
                                uiState.pagedProducts.sumOf { it.stockFisico * it.purchasePrice }
                            }
                            val totalPresentaciones = remember(uiState.pagedProducts) {
                                uiState.pagedProducts.sumOf { if (it.empaque.isNotBlank()) 2 else 1 }
                            }
                            val moneda = SessionManager.monedaSimbolo.ifBlank { "S/" }
                            val textoValor = "$moneda " + String.format(Locale.US, "%.2f", totalValor)

                            ItemMetricaHumana("Valor del inventario", textoValor, Modifier.weight(1.3f))
                            VerticalDivider(color = FDColors.Border, thickness = 1.dp, modifier = Modifier.height(20.dp))

                            ItemMetricaHumana("Productos", "${uiState.pagedProducts.size}", Modifier.weight(1f))
                            VerticalDivider(color = FDColors.Border, thickness = 1.dp, modifier = Modifier.height(20.dp))

                            ItemMetricaHumana("Presentaciones", "$totalPresentaciones", Modifier.weight(1.1f))
                            VerticalDivider(color = FDColors.Border, thickness = 1.dp, modifier = Modifier.height(20.dp))

                            ItemMetricaHumana("Sin stock", "${uiState.pagedProducts.count { it.stock <= 0 }}", Modifier.weight(1f))
                            VerticalDivider(color = FDColors.Border, thickness = 1.dp, modifier = Modifier.height(20.dp))

                            ItemMetricaHumana("Por agotarse", "${uiState.pagedProducts.count { it.stock in 1..it.minStock }}", Modifier.weight(1f))
                        }
                    }

                    // 3. SCROLLABLE MIDDLE: TABLA INSET GROUPED (iPadOS Style)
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
                        LazyColumn(
                            state = lazyListState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Top
                        ) {
                            stickyHeader(key = "table_header") {
                                InventarioTableHeader(
                                    cols = layoutState.cols,
                                    s = s,
                                    onToggleSort = { viewModel.toggleSort(it) }
                                )
                            }

                            if (isBusquedaCargando) {
                                items(5) {
                                    ProductRowSkeleton(cols = layoutState.cols)
                                }
                            } else if (busquedaEstado is InventarioBusquedaEstado.Error) {
                                item(key = "busqueda_error") {
                                    val msg = busquedaEstado.mensaje
                                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Icon(Icons.Default.ErrorOutline, null, tint = FDColors.Error, modifier = Modifier.size(40.dp))
                                            Text(msg, color = FDColors.TextPrimary, style = FDType.Body, fontSize = 14.sp)
                                            Text("Reintenta la búsqueda", color = FDColors.Primary, style = FDType.Label, modifier = Modifier.clickable { viewModel.reintentarBusqueda() })
                                        }
                                    }
                                }
                            } else if (isBusquedaVacia) {
                                item(key = "busqueda_vacia") {
                                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Default.SearchOff, null, tint = FDColors.TextTertiary, modifier = Modifier.size(36.dp))
                                            Text("Sin resultados para \"${uiState.searchQuery}\"", color = FDColors.TextPrimary, style = FDType.Body, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            Text("Prueba con otro nombre", color = FDColors.TextTertiary, style = FDType.Caption)
                                        }
                                    }
                                }
                            } else if (isCargandoInicial) {
                                items(10) {
                                    ProductRowSkeleton(cols = layoutState.cols)
                                }
                            } else if (uiState.pagedProducts.isEmpty()) {
                                item(key = "empty") {
                                    EmptyInventarioState(
                                        hasFilters = activeFiltersCount > 0,
                                        onClearFilters = {
                                            viewModel.clearAllFilters()
                                            viewModel.seleccionarEstadoTab("TODOS")
                                        },
                                        s = s,
                                        tab = estadoTab
                                    )
                                }
                            } else {
                                items(
                                    items = uiState.pagedProducts,
                                    key = { it.id },
                                    contentType = { "product_row" }
                                ) { product ->
                                    ProductRow(
                                        product = product, s = s, cols = layoutState.cols, isCompact = isCompactMode,
                                        isSelected = product.id == selectedProductId,
                                        onProductClick = { p -> abrirDetalleProducto(p) }
                                    )
                                }
                            }

                            // Footer silencioso
                            item(key = "infinite_footer") {
                                InfiniteLoadingFooter(
                                    isLoadingMore = uiState.isLoadingMore || uiState.isNextPageLoading,
                                    errorMessage = null
                                )
                            }
                        }
                    }
                }

                // PANEL DERECHO: FILTROS
                if (layoutState.filterWidth > 0.5.dp) {
                    val ubicacionesList = remember(productsList) { viewModel.getUbicaciones() }
                    val categoriasList = remember(productsList) { viewModel.getCategorias() }
                    val precioMaxDisponibleVal = remember(productsList) { viewModel.getPrecioMax() }
                    Box(modifier = Modifier.width(layoutState.filterWidth).fillMaxHeight()) {
                        FilterSidePanel(
                            filterState = filterState, products = productsList, modifier = Modifier.fillMaxSize(), onClose = { viewModel.setFilterPanelOpen(false) },
                            onToggleEstadoStock = { viewModel.toggleEstadoStockFilter(it) }, onToggleClasificacion = { viewModel.toggleClasificacionFilter(it) },
                            onToggleCategoria = { viewModel.toggleCategoryFilter(it) },
                            onVencimientoChanged = { viewModel.updateFilter { copy(vencimiento = it) } }, onPrecioMaxChanged = { viewModel.updateFilter { copy(precioMax = it) } },
                            onUbicacionChanged = { viewModel.updateFilter { copy(ubicacion = it) } }, onToggleSoloConLotes = { viewModel.updateFilter { copy(soloConLotes = !soloConLotes) } },
                            onToggleRequiereReceta = { viewModel.updateFilter { copy(requiereReceta = !requiereReceta) } }, onToggleSoloRefrigerados = { viewModel.updateFilter { copy(soloRefrigerados = !soloRefrigerados) } },
                            onToggleStockBajoMinimo = { viewModel.updateFilter { copy(stockBajoMinimo = !stockBajoMinimo) } }, onClearAll = { viewModel.clearAllFilters() },
                            onApply = { viewModel.setFilterPanelOpen(false) },
                            s = s,
                            ubicaciones = ubicacionesList, categorias = categoriasList, precioMaxDisponible = precioMaxDisponibleVal
                        )
                    }
                }
            }

            // PANEL ALERTAS (OVERLAY)
            if (isAlertasPanelOpen) {
                Box(modifier = Modifier.fillMaxSize().background(FDColors.Overlay).clickable { isAlertasPanelOpen = false })
                Box(modifier = Modifier.fillMaxSize().align(Alignment.CenterEnd), contentAlignment = Alignment.CenterEnd) {
                    AlertasSidePanel(
                        alertas = alertas, unreadAlertIds = unreadAlertIds, readInfoMap = readInfoMap,
                        modifier = Modifier.width(340.dp).fillMaxHeight(), onClose = { isAlertasPanelOpen = false },
                        onProductClick = { alerta ->
                            val tabInicial = when (alerta.tipo) {
                                InventarioAlertasLogic.TipoAlerta.MARGEN_BAJO -> 1
                                else -> 0
                            }
                            val producto = uiState.pagedProducts.firstOrNull { it.id == alerta.productId }
                                ?: uiState.productsList.firstOrNull { it.id == alerta.productId }
                            if (producto != null) {
                                abrirDetalleProducto(producto, tabInicial)
                            } else {
                                viewModel.setFilterPanelOpen(false)
                                isAlertasPanelOpen = false
                                detalleTabInicial = tabInicial
                                selectedProductId = alerta.productId
                                onDetailStateChanged(true)
                            }
                        },
                        onMarkAllAsRead = { viewModel.markAlertsAsRead() },
                        onMarkAsRead = { viewModel.markAsRead(it.productId, it.tipo.name, it.mensaje, it.subclave) }
                    )
                }
            }
        }

        // MANTENIMIENTO DEL CATÁLOGO (selector principal solo dueño/encargado)
        if (mostrarMantenimientoCatalogo) {
            DialogoMantenimientoCatalogo(
                onDismiss = { mostrarMantenimientoCatalogo = false },
                onAbrirCategorias = {
                    mostrarMantenimientoCatalogo = false
                    mostrarMantenimientoCategorias = true
                },
                onAbrirIdentidad = {
                    mostrarMantenimientoCatalogo = false
                    mostrarReparacionIdentidad = true
                }
            )
        }

        // MANTENIMIENTO DE CATEGORÍAS (diálogo sobre el contenido)
        if (mostrarMantenimientoCategorias) {
            DialogoMantenimientoCategorias(onDismiss = { mostrarMantenimientoCategorias = false })
        }

        // REPARACIÓN ÚNICA DE IDENTIDAD DEL CATÁLOGO (solo dueño/encargado)
        if (mostrarReparacionIdentidad) {
            DialogoReparacionIdentidad(onDismiss = { mostrarReparacionIdentidad = false })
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
                    onClose = { closeSidePanels() },
                    onEdit = { product -> onNavigateToEditarProducto(product.indice) },
                    onTabChanged = { detalleTabInicial = it },
                    onFocusModeChanged = onFocusModeChanged
                )
            }
        }
    }
    }
}

@Composable
private fun ItemMetricaHumana(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = etiqueta,
            style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = valor,
            style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Black),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
