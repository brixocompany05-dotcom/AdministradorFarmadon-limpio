package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LimiteSidebarTeclado
import com.app.administradorfarmadon.navegacion.sidebar.datos.SidebarPrefs
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import compose.icons.FeatherIcons
import compose.icons.feathericons.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.navegacion.sidebar.modelo.ItemConfiguracionFijo
import com.app.administradorfarmadon.navegacion.sidebar.modelo.ItemLibroRecetasFijo
import com.app.administradorfarmadon.navegacion.sidebar.modelo.MODULOS_LIBRO_RECETAS
import com.app.administradorfarmadon.ventas.recetas.logica.PuertaLibroRecetas
import com.app.administradorfarmadon.navegacion.sidebar.modelo.SidebarItemData
import com.app.administradorfarmadon.navegacion.sidebar.modelo.esMismoModulo
import com.app.administradorfarmadon.navegacion.sidebar.modelo.quitarGemeloConfiguracion

@Composable
/**
 * Aviso honesto cuando el menú saldría vacío (ley anti-silencio).
 *
 * Se muestra en lugar de la lista cuando la carga terminó y nada quedó
 * visible. Cada causa trae su mensaje: plan sin herramientas (avisar a
 * BRIXO) o persona sin asignación (pedir al administrador). No ofrece
 * reintentar porque reintentar no arregla ninguna de las dos causas.
 * Contraído, muestra solo el icono de alerta (señal visible, sin texto cortado).
 *
 * @param isCollapsed Si el menú está contraído (solo iconos).
 * @param titulo Título según la causa.
 * @param mensaje Explicación y siguiente paso según la causa.
 * @param modifier Modificador externo opcional.
 */
private fun AvisoMenuVacio(
    isCollapsed: Boolean,
    titulo: String,
    mensaje: String,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = s.sm, vertical = s.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(s.xs)
    ) {
        Icon(
            imageVector = FeatherIcons.AlertCircle,
            contentDescription = null,
            tint = SidebarTheme.InactiveIcon,
            modifier = Modifier.size(s.iconSmall)
        )
        if (!isCollapsed) {
            Text(
                text = titulo,
                color = SidebarTheme.ActiveText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = mensaje,
                color = SidebarTheme.TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Pie fijo del menú: Libro de Recetas (solo si la puerta lo autoriza) y
 * Configuración, pinned sobre el pie.
 *
 * Configuración es la única opción que no viene del plan ni de la
 * asignación: siempre visible (hasta con plan vacío o sin asignación, donde
 * sirve de salida hacia Cerrar sesión).
 *
 * El Libro de Recetas vive fijo aquí —y no dentro del POS— porque una
 * inspección lo pide sin turno abierto ni hunting por pestañas: un toque
 * desde cualquier pantalla. Solo se pinta cuando [PuertaLibroRecetas]
 * autoriza a la persona; la pantalla vuelve a validar al abrir.
 *
 * @param currentRoute Ruta actual para marcar el seleccionado.
 * @param isCollapsed Si el menú está contraído (solo iconos).
 * @param onNavigate Avisa la ruta elegida.
 * @param modifier Modificador externo opcional.
 */
@Composable
private fun SeccionConfiguracionFija(
    currentRoute: String?,
    isCollapsed: Boolean,
    collapseProgressState: androidx.compose.runtime.State<Float>,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(
            color = SidebarTheme.Border.copy(alpha = 0.32f),
            thickness = s.separatorH
        )
        Column(modifier = Modifier.padding(horizontal = s.xs)) {
            if (PuertaLibroRecetas.puedeVerSesion()) {
                val rutaBase = currentRoute?.substringBefore('?')?.substringBefore('/').orEmpty()
                SidebarItem(
                    label = ItemLibroRecetasFijo.nombre,
                    icon = resolverIconoFeather(ItemLibroRecetasFijo.icono, ItemLibroRecetasFijo.modulo),
                    // Selección exacta: por familia «ventas» se encendería en
                    // todo el POS, y aquí solo va encendido dentro del Libro.
                    selected = rutaBase in MODULOS_LIBRO_RECETAS,
                    isCollapsed = isCollapsed,
                    collapseProgressState = collapseProgressState,
                    accentColor = resolverColorModulo(ItemLibroRecetasFijo.modulo),
                    onClick = { onNavigate(ItemLibroRecetasFijo.modulo) }
                )
            }
            SidebarItem(
                label = ItemConfiguracionFijo.nombre,
                icon = resolverIconoFeather(ItemConfiguracionFijo.icono, ItemConfiguracionFijo.modulo),
                selected = esMismoModulo(currentRoute, ItemConfiguracionFijo.modulo),
                isCollapsed = isCollapsed,
                collapseProgressState = collapseProgressState,
                accentColor = resolverColorModulo(ItemConfiguracionFijo.modulo),
                onClick = { onNavigate(ItemConfiguracionFijo.modulo) }
            )
        }
    }
}

/**
 * Menú lateral principal de la farmacia (cabecera, grupos, pie).
 *
 * Pinta los items resueltos por [SidebarViewModel]; mientras carga muestra
 * esqueletos, y si la carga termina sin nada resuelto muestra el aviso
 * honesto en lugar de un vacío mudo. Se contrae a solo iconos.
 *
 * @param currentRoute Ruta actual para marcar el seleccionado.
 * @param items Items resueltos a mostrar, agrupados por categoría.
 * @param isLoading Si aún está cargando (muestra esqueletos).
 * @param avisoMenuSinHerramientas Si debe mostrar el aviso de plan sin herramientas.
 * @param avisoMenuSinPermisos Si debe mostrar el aviso de persona sin asignación.
 * @param nombreFarmacia Nombre en la cabecera.
 * @param sucursalNombre Sede actual en la cabecera.
 * @param sucursalIdActual Código de la sede actual (el check se marca por código).
 * @param isDarkMode Tema oscuro activo.
 * @param esItinerante Si el usuario rota entre sedes.
 * @param planPermiteMultiSede Si el plan trae más de una sede.
 * @param sucursales Sedes para el selector de cabecera.
 * @param onCambiarSucursal Avisa el cambio de sede elegida.
 * @param onToggleTheme Avisa que se tocó el cambio de tema.
 * @param onNavigate Avisa la ruta elegida.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun FarmadonSidebar(
    currentRoute: String?,
    items: List<SidebarItemData>,
    isLoading: Boolean,
    avisoMenuSinHerramientas: Boolean = false,
    avisoMenuSinPermisos: Boolean = false,
    nombreFarmacia: String,
    sucursalNombre: String,
    sucursalIdActual: String = "",
    isDarkMode: Boolean,
    esItinerante: Boolean = false,
    planPermiteMultiSede: Boolean = true,
    sucursales: List<Sucursal> = emptyList(),
    onCambiarSucursal: (String, String) -> Unit = { _, _ -> },
    onToggleTheme: () -> Unit,
    onNavigate: (String) -> Unit,
    soporteNoLeidos: Int = 0,
    collapseProgressState: androidx.compose.runtime.State<Float>? = null,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    val isCollapsed by SidebarPrefs.isCollapsedFlow.collectAsState()
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val expandedWidth = remember(items, density) {
        SidebarMetrics.calcularAnchoExpandido(items, textMeasurer, density)
    }
    val compactWidth = SidebarMetrics.anchoCompacto(s.scaleFactor)

    // Progreso continuo (0f = expandido, 1f = compacto) sin recomponer por frame.
    val progresoInternoState = if (collapseProgressState == null) {
        animateFloatAsState(
            targetValue = if (isCollapsed) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 460f,
                visibilityThreshold = 0.001f
            ),
            label = "sidebar_colapso_progreso"
        )
    } else {
        collapseProgressState
    }

    DisposableEffect(Unit) {
        onDispose {
            LimiteSidebarTeclado.anchoSidebarPx = 0f
        }
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .layout { measurable, constraints ->
                val expandedPx = expandedWidth.roundToPx()
                val compactPx = compactWidth.roundToPx()
                val p = progresoInternoState.value.coerceIn(0f, 1f)
                val anchoActualPx = androidx.compose.ui.util.lerp(
                    expandedPx.toFloat(),
                    compactPx.toFloat(),
                    p
                ).toInt().coerceIn(constraints.minWidth, constraints.maxWidth)
                val placeable = measurable.measure(
                    constraints.copy(minWidth = anchoActualPx, maxWidth = anchoActualPx)
                )
                layout(anchoActualPx, placeable.height) {
                    placeable.placeRelative(0, 0)
                }
            }
            .onGloballyPositioned { coords ->
                LimiteSidebarTeclado.anchoSidebarPx =
                    coords.positionInWindow().x + coords.size.width.toFloat()
            }
            .clipToBounds()
            .background(SidebarTheme.Background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .consumeWindowInsets(WindowInsets.systemBars)
            .focusProperties { canFocus = false }
    ) {
        // Separador de pelo entre el panel y el contenido: una línea, no un
        // degradado (el panel es de un solo color).
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(s.borderWidth)
                .background(SidebarTheme.Border.copy(alpha = 0.55f))
        )
        // Un solo color de fondo para todo el panel: ni velos, ni degradados
        // que manchen la cabecera y atenúen los primeros ítems.
        Column(modifier = Modifier.fillMaxSize()) {
            SidebarHeader(
                nombreFarmacia = nombreFarmacia,
                sucursalNombre = sucursalNombre,
                sucursalIdActual = sucursalIdActual,
                isLoading = isLoading,
                esItinerante = esItinerante,
                planPermiteMultiSede = planPermiteMultiSede,
                sucursales = sucursales,
                isCollapsed = isCollapsed,
                collapseProgressState = progresoInternoState,
                onCambiarSucursal = onCambiarSucursal
            )

            HorizontalDivider(
                color = SidebarTheme.Border.copy(alpha = 0.32f),
                thickness = s.separatorH
            )

            if (isLoading) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = s.sm, horizontal = s.sm),
                    verticalArrangement = Arrangement.spacedBy(s.gapMedium)
                ) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .width(s.btnLargeH * 1.4f)
                                .height(s.textLabel.value.dp * 0.7f)
                                .clip(RoundedCornerShape(s.xs))
                                .background(SidebarTheme.Border.copy(alpha = 0.25f))
                        )
                        repeat(3) { SidebarItemSkeleton() }
                        Spacer(modifier = Modifier.height(s.xs))
                    }
                }
            } else if (avisoMenuSinHerramientas || avisoMenuSinPermisos) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (avisoMenuSinPermisos) {
                        AvisoMenuVacio(
                            isCollapsed = isCollapsed,
                            titulo = "Sin herramientas asignadas",
                            mensaje = "Tu usuario no tiene herramientas habilitadas. Pide a tu administrador que las asigne para poder trabajar."
                        )
                    } else {
                        AvisoMenuVacio(
                            isCollapsed = isCollapsed,
                            titulo = "Sin herramientas en tu plan",
                            mensaje = "Tu plan no trae herramientas asignadas. Avisa a BRIXO para que lo revise y puedas trabajar."
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = s.xs, horizontal = s.xs),
                    verticalArrangement = Arrangement.spacedBy((2f * s.scaleFactor).dp)
                ) {
                    val itemsSinGemelo = quitarGemeloConfiguracion(items)
                    val grouped = itemsSinGemelo.groupBy { it.categoria }
                    // Dentro del Libro manda su ítem fijo: ningún dinámico de
                    // la familia Ventas se enciende a la vez.
                    val rutaBaseActual = currentRoute?.substringBefore('?')?.substringBefore('/').orEmpty()
                    val enLibroRecetas = rutaBaseActual in MODULOS_LIBRO_RECETAS
                    grouped.forEach { (categoria, listItems) ->
                        val isGroupActive = !enLibroRecetas &&
                            listItems.any { esMismoModulo(currentRoute, it.modulo) }
                        SidebarGrupo(
                            label = categoria,
                            isActive = isGroupActive,
                            isCollapsed = isCollapsed
                        ) {
                            listItems.forEach { item ->
                                // El ítem sigue encendido dentro de sus
                                // subpantallas (crear o editar un producto no
                                // deja la marca de Inventario huérfana).
                                val isSelected = !enLibroRecetas &&
                                    esMismoModulo(currentRoute, item.modulo)
                                SidebarItem(
                                    label = item.nombre,
                                    icon = resolverIconoFeather(item.icono, item.modulo),
                                    selected = isSelected,
                                    isCollapsed = isCollapsed,
                                    collapseProgressState = progresoInternoState,
                                    accentColor = resolverColorModulo(item.modulo),
                                    badgeCount = if (item.modulo.lowercase().contains("soporte")) soporteNoLeidos else 0,
                                    onClick = { onNavigate(item.modulo) }
                                )
                            }
                        }
                    }
                }
            }

            if (!isLoading) {
                SeccionConfiguracionFija(
                    currentRoute = currentRoute,
                    isCollapsed = isCollapsed,
                    collapseProgressState = progresoInternoState,
                    onNavigate = onNavigate
                )
            }

            SidebarFooter(
                isDarkMode = isDarkMode,
                onToggleTheme = onToggleTheme,
                isCollapsed = isCollapsed,
                onToggleCollapse = { SidebarPrefs.toggle() }
            )
        }
    }
}

@Composable
private fun SidebarItemSkeleton() {
    val s = recordarMedidaAdaptativa()
    val infiniteTransition = rememberInfiniteTransition(label = "skeleton")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(s.btnMediumH)
            .padding(horizontal = s.xs, vertical = (2f * s.scaleFactor).dp)
            .clip(RoundedCornerShape((8f * s.scaleFactor).dp))
            .background(SidebarTheme.Border.copy(alpha = 0.12f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(s.iconSmall)
                .clip(CircleShape)
                .background(SidebarTheme.Border.copy(alpha = alpha))
        )
        Spacer(modifier = Modifier.width(s.gapSmall))
        Box(
            modifier = Modifier
                .width(s.btnLargeH * 1.6f)
                .height(s.textLabel.value.dp * 0.75f)
                .clip(RoundedCornerShape(s.xs))
                .background(SidebarTheme.Border.copy(alpha = alpha))
        )
    }
}

/**
 * Resuelve el icono del catálogo al estilo Feather del menú.
 *
 * BrixoPanel escribe nombres Material (`PointOfSale`, `Inventory2`...) en
 * `herramientas_plan.icono`; acá se traducen a su equivalente Feather. Si el
 * nombre viene vacío o desconocido, se intenta con el código del módulo; si
 * tampoco se reconoce, círculo neutro (nunca crash, nunca hueco raro).
 *
 * @param nombreIcono Nombre guardado en el catálogo (cualquier mayúscula).
 * @param modulo Código canónico del módulo, como respaldo.
 * @return Icono Feather listo para pintar.
 */
internal fun resolverIconoFeather(nombreIcono: String, modulo: String = ""): ImageVector =
    buscarIconoEnMapa(nombreIcono) ?: buscarIconoEnMapa(modulo) ?: FeatherIcons.Circle

/**
 * Busca un nombre en la tabla de iconos (Material del panel + llaves Feather
 * históricas). Devuelve null si no lo conoce, para que quien llama decida.
 *
 * @param nombre Nombre a buscar (cualquier mayúscula).
 * @return Icono encontrado, o null si no existe en la tabla.
 */
private fun buscarIconoEnMapa(nombre: String): ImageVector? {
    return when (nombre.lowercase()) {
        "box", "package", "inventario" -> IconosSidebarModernos.Inventario
        "shopping-cart", "cart", "ventas" -> IconosSidebarModernos.Ventas
        "truck", "compras", "proveedores" -> IconosSidebarModernos.Compras
        "users", "clientes" -> IconosSidebarModernos.Clientes
        "bar-chart", "bar-chart-2", "analitica", "reportes" -> IconosSidebarModernos.Reportes
        "file-text", "facturacion" -> IconosSidebarModernos.Facturacion
        "settings", "configuracion" -> IconosSidebarModernos.Ajustes
        "book-open", "libro_recetas" -> FeatherIcons.BookOpen
        "help-circle", "soporte" -> IconosSidebarModernos.Soporte
        "percent", "cupones" -> FeatherIcons.Percent
        "briefcase", "rrhh" -> FeatherIcons.Briefcase
        "tag", "precios" -> FeatherIcons.Tag
        "shield", "cumplimiento" -> FeatherIcons.Shield
        "key", "api" -> FeatherIcons.Key
        "cpu", "automatizaciones" -> FeatherIcons.Cpu
        "grid", "marketplace" -> FeatherIcons.Grid
        "database", "backups" -> FeatherIcons.Database
        "activity", "observabilidad" -> FeatherIcons.Activity
        "bot", "copiloto", "ia" -> FeatherIcons.Compass
        "qr-code", "qr" -> FeatherIcons.Maximize
        "folder", "documentos" -> FeatherIcons.Folder
        "video", "telemedicina" -> FeatherIcons.Video
        "credit-card", "pagos" -> FeatherIcons.CreditCard
        "award", "gamificacion" -> FeatherIcons.Award
        "star", "reputacion" -> FeatherIcons.Star
        "map-pin", "localizacion" -> FeatherIcons.MapPin
        "wifi-off", "offline" -> FeatherIcons.WifiOff
        "user-check", "onboarding" -> FeatherIcons.UserCheck
        "alert-circle", "farmacovigilancia" -> FeatherIcons.AlertCircle
        "file-plus", "magistrales" -> FeatherIcons.FilePlus
        "heart", "adherencia" -> FeatherIcons.Heart
        "camera", "ocr" -> FeatherIcons.Camera
        // Nombres Material que escribe BrixoPanel (MODULO_ICONOS + catálogo futuro).
        // "star" y "api" ya están arriba con el mismo destino.
        "pointofsale" -> IconosSidebarModernos.Ventas
        "inventory2" -> IconosSidebarModernos.Inventario
        "localshipping" -> IconosSidebarModernos.Compras
        "receiptlong" -> IconosSidebarModernos.Facturacion
        "groups" -> IconosSidebarModernos.Clientes
        "assessment" -> IconosSidebarModernos.Reportes
        "supportagent" -> IconosSidebarModernos.Soporte
        "manageaccounts" -> IconosSidebarModernos.Clientes
        "notificationsactive" -> FeatherIcons.Bell
        "autoawesomemotion" -> FeatherIcons.Cpu
        "insights" -> FeatherIcons.Activity
        "storefront" -> FeatherIcons.MapPin
        "backup" -> FeatherIcons.Database
        "monitorheart" -> FeatherIcons.Activity
        "smarttoy" -> FeatherIcons.Compass
        "psychology" -> FeatherIcons.Compass
        "accounttree" -> FeatherIcons.GitBranch
        "qrcodescanner" -> FeatherIcons.Maximize
        "description" -> FeatherIcons.FileText
        "videocam" -> FeatherIcons.Video
        "payment" -> FeatherIcons.CreditCard
        "emojievents" -> FeatherIcons.Award
        "badge" -> FeatherIcons.Award
        "accountbalance" -> FeatherIcons.Briefcase
        "devices" -> FeatherIcons.Smartphone
        "store" -> FeatherIcons.ShoppingBag
        "handshake" -> FeatherIcons.Users
        "public" -> FeatherIcons.Globe
        "verifieduser" -> FeatherIcons.Shield
        "cloudoff" -> FeatherIcons.WifiOff
        "rocketlaunch" -> FeatherIcons.TrendingUp
        "healthandsafety" -> FeatherIcons.Shield
        "palette" -> FeatherIcons.Droplet
        "headsetmic" -> FeatherIcons.Headphones
        "medication" -> FeatherIcons.PlusCircle
        "report" -> FeatherIcons.AlertTriangle
        "science" -> FeatherIcons.Droplet
        "lock" -> FeatherIcons.Lock
        "alarm" -> FeatherIcons.Clock
        "localoffer" -> FeatherIcons.Tag
        "documentscanner" -> FeatherIcons.Camera
        "calculate" -> FeatherIcons.Hash
        else -> null
    }
}

/** Color de acento estilo Apple iPadOS por módulo para romper la monotonía del panel. */
private fun resolverColorModulo(modulo: String): Color {
    val m = modulo.lowercase()
    return when {
        m.contains("venta") || m.contains("pos") || m.contains("caja") -> Color(0xFF34C759)
        m.contains("inventario") || m.contains("producto") || m.contains("stock") -> Color(0xFF007AFF)
        m.contains("compra") || m.contains("proveedor") -> Color(0xFF5856D6)
        m.contains("factur") || m.contains("comprobante") -> Color(0xFFAF52DE)
        m.contains("crm") || m.contains("cliente") || m.contains("fidel") -> Color(0xFFFF2D55)
        m.contains("analit") || m.contains("reporte") -> Color(0xFF30B0C7)
        m.contains("soporte") || m.contains("ayuda") -> Color(0xFFFF9500)
        m.contains("receta") -> Color(0xFFBF5AF2)
        m.contains("config") -> Color(0xFF64748B)
        else -> Color(0xFF007AFF)
    }
}
