package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpcionesConClave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.Copy
import java.util.Locale

/**
 * Barra superior del inventario principal — Aire, plano y una sola acción.
 */
@Composable
fun InventarioHeaderToolbar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onSearchSubmit: () -> Unit,
    activeFiltersCount: Int,
    onOpenFilters: () -> Unit,
    hayAlertasActivas: Boolean,
    hayCriticas: Boolean = false,
    unreadAlertsCount: Int = 0,
    onOpenAlerts: () -> Unit,
    onNavigateToCrearProducto: () -> Unit,
    onAbrirSelectorParecido: () -> Unit = {},
    onAbrirImportarLista: () -> Unit = {},
    hayProductosParaCopiar: Boolean = true,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier,
    puedeMantenimiento: Boolean = false,
    puedeImportarCatalogo: Boolean = false,
    onOpenImportarCatalogo: () -> Unit = {},
    estadoTab: String = "TODOS",
    onSelectTab: (String) -> Unit = {},
    totalProductosCount: Int = 0,
    porReponerCount: Int = 0,
    porVencerCount: Int = 0,
    pausadosCount: Int = 0,
    valorTotal: Double = 0.0,
    metricasCompletas: Boolean = false,
    monedaSimbolo: String = "",
    errorMetricas: TraductorErroresHumanos.AvisoHumano? = null,
    onReintentarMetricas: () -> Unit = {},
    suppressSystemIme: Boolean = false,
    onEnfocarConTecladoDigital: (() -> Unit)? = null,
    onAlertasBounds: (Rect) -> Unit = {},
    onFiltrosBounds: (Rect) -> Unit = {},
    mostrarTraslados: Boolean = false,
    trasladosPorRecibirCount: Int = 0,
    onOpenTraslados: () -> Unit = {},
    mostrarConteo: Boolean = false,
    onOpenConteo: () -> Unit = {},
    mostrarKardex: Boolean = false,
    onOpenKardex: () -> Unit = {},
    mostrarEtiquetas: Boolean = false,
    onOpenEtiquetas: () -> Unit = {},
    mostrarReposicion: Boolean = false,
    onOpenReposicion: () -> Unit = {},
    mostrarBarrido: Boolean = false,
    lotesVencidosCount: Int = 0,
    onOpenBarrido: () -> Unit = {},
    hallazgosAuditorCount: Int = 0,
    onOpenAuditor: () -> Unit = {}
) {
    val fondoControlBarra = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE9ECF2)
    val formaControlBarra = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Fila 1: buscador + filtros juntos a la izquierda; alertas, operaciones y nuevo producto a la derecha.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BuscadorApple(
                    texto = searchQuery,
                    onTextoCambiado = onSearchQueryChange,
                    marcador = "Buscar producto o código",
                    onEnviar = onSearchSubmit,
                    focusRequester = focusRequester,
                    suppressSystemIme = suppressSystemIme,
                    onEnfocarConTecladoDigital = onEnfocarConTecladoDigital,
                    altoMin = 48.dp,
                    colorPista = fondoControlBarra,
                    forma = formaControlBarra,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(min = 160.dp, max = 420.dp)
                        .height(48.dp)
                )

                BotonIconoBarraApple(
                    icono = FiltroEmbudoAppleIcon,
                    descripcion = "Filtros",
                    conteo = if (activeFiltersCount > 0) activeFiltersCount else null,
                    colorInsignia = EstiloApple.acento,
                    mostrarPuntoSinConteo = false,
                    activo = activeFiltersCount > 0,
                    fondoInactivo = fondoControlBarra,
                    onClick = onOpenFilters,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        onFiltrosBounds(coords.boundsInRoot())
                    }
                )
            }

            BotonIconoBarraApple(
                icono = Icons.Rounded.AutoAwesome,
                descripcion = "Viora",
                conteo = if (hallazgosAuditorCount > 0) hallazgosAuditorCount else null,
                colorInsignia = EstiloApple.acento,
                mostrarPuntoSinConteo = false,
                activo = false,
                fondoInactivo = fondoControlBarra,
                onClick = onOpenAuditor
            )

            BotonIconoBarraApple(
                icono = CampanaAppleIcon,
                descripcion = "Alertas",
                conteo = if (unreadAlertsCount > 0) unreadAlertsCount else null,
                colorInsignia = when {
                    hayCriticas && unreadAlertsCount > 0 -> EstiloApple.rojo
                    unreadAlertsCount > 0 -> EstiloApple.acento
                    else -> EstiloApple.ambar
                },
                mostrarPuntoSinConteo = unreadAlertsCount == 0 && hayAlertasActivas,
                activo = false,
                fondoInactivo = fondoControlBarra,
                onClick = onOpenAlerts,
                modifier = Modifier.onGloballyPositioned { coords ->
                    onAlertasBounds(coords.boundsInRoot())
                }
            )

            val hayOperaciones = mostrarConteo || mostrarBarrido || mostrarTraslados || puedeImportarCatalogo || mostrarKardex || mostrarEtiquetas || mostrarReposicion
            if (hayOperaciones) {
                CapsulaOperacionesApple(
                    mostrarConteo = mostrarConteo,
                    onOpenConteo = onOpenConteo,
                    mostrarBarrido = mostrarBarrido,
                    lotesVencidosCount = lotesVencidosCount,
                    onOpenBarrido = onOpenBarrido,
                    mostrarTraslados = mostrarTraslados,
                    trasladosPorRecibirCount = trasladosPorRecibirCount,
                    onOpenTraslados = onOpenTraslados,
                    puedeImportarCatalogo = puedeImportarCatalogo,
                    onOpenImportarCatalogo = onOpenImportarCatalogo,
                    mostrarKardex = mostrarKardex,
                    onOpenKardex = onOpenKardex,
                    mostrarEtiquetas = mostrarEtiquetas,
                    onOpenEtiquetas = onOpenEtiquetas,
                    mostrarReposicion = mostrarReposicion,
                    porReponerCount = porReponerCount,
                    onOpenReposicion = onOpenReposicion,
                    fondoInactivo = fondoControlBarra
                )
            }

            // Acción principal: azul de acción, igual que en el POS.
            if (puedeMantenimiento) {
                val fondoSobrio = EstiloApple.acento
                val contenidoSobrio = Color.White
                var menuAbierto by remember { mutableStateOf(false) }
                Box {
                Surface(
                    shape = formaControlBarra,
                    color = fondoSobrio,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .height(48.dp)
                        .toqueApple(onClick = { menuAbierto = true })
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = contenidoSobrio,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Nuevo producto",
                            color = contenidoSobrio,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = FeatherIcons.ChevronDown,
                            contentDescription = null,
                            tint = contenidoSobrio,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                MenuOpcionesConClave(
                    expanded = menuAbierto,
                    onDismissRequest = { menuAbierto = false },
                    opciones = buildList {
                        add("desde_cero" to "Desde cero")
                        // Sin productos no hay parecido que elegir: no preguntar.
                        if (hayProductosParaCopiar) {
                            add("parecido" to "Parecido a uno existente")
                        }
                        add("importar" to "Importar lista")
                    },
                    seleccionado = "",
                    onSeleccion = { clave ->
                        menuAbierto = false
                        when (clave) {
                            "desde_cero" -> onNavigateToCrearProducto()
                            "parecido" -> onAbrirSelectorParecido()
                            "importar" -> onAbrirImportarLista()
                        }
                    }
                )
                }
            }
        }

        // Fila 2: pestañas de estado + costo total del inventario justo al lado.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            ControlSegmentadoTriageApple(
                estadoTab = if (estadoTab == "PAUSADO") "PAUSADOS" else estadoTab,
                onSelectTab = onSelectTab,
                totalProductosCount = totalProductosCount,
                porReponerCount = porReponerCount,
                porVencerCount = porVencerCount,
                pausadosCount = pausadosCount
            )

            Spacer(modifier = Modifier.weight(1f))

            if (errorMetricas != null && !metricasCompletas) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = errorMetricas.causa,
                        style = EstiloApple.auxiliar.copy(
                            color = FDColors.Error,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Reintentar",
                        style = EstiloApple.auxiliar.copy(
                            color = EstiloApple.acento,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.clickable { onReintentarMetricas() }
                    )
                }
            } else {
                val moneda = monedaSimbolo.ifBlank { MonedaHelper.simboloMoneda() }
                val textoValor = if (metricasCompletas) {
                    "$moneda " + String.format(Locale.US, "%.2f", valorTotal)
                } else {
                    "…"
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Costo inventario",
                        style = EstiloApple.auxiliar.copy(
                            color = EstiloApple.textoSecundario,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp
                        )
                    )
                    Text(
                        text = textoValor,
                        style = EstiloApple.cuerpo.copy(
                            color = EstiloApple.textoTitulo,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }
    }
}

/**
 * Ícono quieto de la cabecera: cuadrado de 40dp sobre pista gris sin texto.
 *
 * Vive para alertas, filtros y catálogo: mismo tamaño, mismo peso visual, cero
 * etiquetas que compitan con la primaria. La insignia muestra el conteo solo
 * cuando aporta (sin leer, con color de acento y rojo únicamente si es crítico).
 *
 * @param descripcion Accesibilidad del ícono y ayuda al tocar.
 * @param icono Glifo de trazo fino del tema.
 * @param onClick Aviso al tocar.
 * @param destacado true cuando el área está activa (filtros puestos).
 * @param badge Conteo a mostrar en insignia; null si no hay nada.
 * @param badgeCritico true para pintar la insignia en rojo de riesgo real.
 * @param badgeNeutro true para pintar la insignia en acento neutro.
 * @param puntoActivo true para un punto discreto cuando hay alertas ya vistas.
 */
/**
 * Cápsula discreta estilo iPadOS para utilidades de cabecera (Alertas y Filtros).
 *
 * Sin íconos Material ni badges flotando fuera del borde: todo vive dentro de
 * una píldora limpia con tipografía iOS y punto de estado integrado.
 */
private data class AccionMenuOperacionApple(
    val icono: ImageVector,
    val titulo: String,
    val subtitulo: String,
    val badgeCount: Int? = null,
    val badgeColor: Color = EstiloApple.acento,
    val onClick: () -> Unit
)

@Composable
private fun CapsulaOperacionesApple(
    mostrarConteo: Boolean,
    onOpenConteo: () -> Unit,
    mostrarBarrido: Boolean,
    lotesVencidosCount: Int,
    onOpenBarrido: () -> Unit,
    mostrarTraslados: Boolean,
    trasladosPorRecibirCount: Int,
    onOpenTraslados: () -> Unit,
    puedeImportarCatalogo: Boolean = false,
    onOpenImportarCatalogo: () -> Unit = {},
    mostrarKardex: Boolean,
    onOpenKardex: () -> Unit,
    mostrarEtiquetas: Boolean,
    onOpenEtiquetas: () -> Unit,
    mostrarReposicion: Boolean,
    porReponerCount: Int,
    onOpenReposicion: () -> Unit,
    fondoInactivo: Color = EstiloApple.fondoPista
) {
    var expandido by remember { mutableStateOf(false) }
    val giroChevron by animateFloatAsState(
        targetValue = if (expandido) 180f else 0f,
        animationSpec = tween(160),
        label = "giroChevronOperaciones"
    )
    val hayVencidosPendientes = mostrarBarrido && lotesVencidosCount > 0
    val hayTrasladosPendientes = mostrarTraslados && trasladosPorRecibirCount > 0

    val accionesMenu = buildList {
        if (mostrarConteo) {
            add(
                AccionMenuOperacionApple(
                    icono = Icons.Outlined.FactCheck,
                    titulo = "Conteo físico",
                    subtitulo = "Cuadrar estante con stock real",
                    onClick = onOpenConteo
                )
            )
        }
        if (mostrarBarrido) {
            add(
                AccionMenuOperacionApple(
                    icono = Icons.Outlined.EventBusy,
                    titulo = "Barrido de vencidos",
                    subtitulo = if (lotesVencidosCount > 0) {
                        "$lotesVencidosCount ${if (lotesVencidosCount == 1) "lote vencido" else "lotes vencidos"} por resolver"
                    } else {
                        "Retirar o canjear lotes caducados"
                    },
                    badgeCount = lotesVencidosCount.takeIf { it > 0 },
                    badgeColor = EstiloApple.rojo,
                    onClick = onOpenBarrido
                )
            )
        }
        if (mostrarTraslados) {
            add(
                AccionMenuOperacionApple(
                    icono = Icons.Outlined.LocalShipping,
                    titulo = "Traslados entre sedes",
                    subtitulo = "Enviar o recibir mercadería",
                    badgeCount = trasladosPorRecibirCount.takeIf { it > 0 },
                    onClick = onOpenTraslados
                )
            )
        }
        if (puedeImportarCatalogo) {
            add(
                AccionMenuOperacionApple(
                    icono = FeatherIcons.Copy,
                    titulo = "Traer catálogo de otra sede",
                    subtitulo = "Copiar los productos que falten aquí",
                    onClick = onOpenImportarCatalogo
                )
            )
        }
        if (mostrarKardex) {
            add(
                AccionMenuOperacionApple(
                    icono = Icons.Outlined.History,
                    titulo = "Kardex global y Excel",
                    subtitulo = if (mostrarTraslados) "Historial de sede y descarga CSV" else "Historial de movimientos y descarga CSV",
                    onClick = onOpenKardex
                )
            )
        }
        if (mostrarEtiquetas) {
            add(
                AccionMenuOperacionApple(
                    icono = Icons.Outlined.Print,
                    titulo = "Etiquetas masivas",
                    subtitulo = "Imprimir códigos de barras y precios",
                    onClick = onOpenEtiquetas
                )
            )
        }
        if (mostrarReposicion) {
            add(
                AccionMenuOperacionApple(
                    icono = Icons.Outlined.ShoppingCart,
                    titulo = "Reposición / Orden",
                    subtitulo = "Pedir productos por reponer",
                    badgeCount = porReponerCount.takeIf { it > 0 },
                    onClick = onOpenReposicion
                )
            )
        }
    }

    Box {
        Row(
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (expandido) EstiloApple.acento.copy(alpha = 0.14f) else fondoInactivo)
                .toqueApple { expandido = true }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (hayVencidosPendientes || hayTrasladosPendientes) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (hayVencidosPendientes) EstiloApple.rojo else EstiloApple.acento)
                )
            }
            Text(
                text = "Operaciones",
                color = if (expandido) EstiloApple.acento else EstiloApple.textoTitulo,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Abrir operaciones de inventario",
                tint = if (expandido) EstiloApple.acento else EstiloApple.textoSecundario,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = giroChevron }
            )
        }

        DropdownMenu(
            expanded = expandido,
            onDismissRequest = { expandido = false },
            containerColor = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.width(276.dp).padding(vertical = 4.dp)) {
                accionesMenu.forEachIndexed { indice, accion ->
                    if (indice > 0) {
                        HorizontalDivider(
                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                    ItemMenuOperacionApple(
                        icono = accion.icono,
                        titulo = accion.titulo,
                        subtitulo = accion.subtitulo,
                        badgeCount = accion.badgeCount,
                        badgeColor = accion.badgeColor,
                        onClick = {
                            expandido = false
                            accion.onClick()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ItemMenuOperacionApple(
    icono: ImageVector,
    titulo: String,
    subtitulo: String,
    badgeCount: Int?,
    badgeColor: Color = EstiloApple.acento,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toqueApple(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = EstiloApple.acento,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = titulo,
                color = EstiloApple.textoTitulo,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitulo,
                color = EstiloApple.textoSecundario,
                fontSize = 11.5.sp
            )
        }
        if (badgeCount != null && badgeCount > 0) {
            Text(
                text = badgeCount.toString(),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(badgeColor)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun BotonIconoBarraApple(
    icono: ImageVector,
    descripcion: String,
    conteo: Int?,
    colorInsignia: Color,
    mostrarPuntoSinConteo: Boolean,
    activo: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fondoInactivo: Color = EstiloApple.fondoPista
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (activo) EstiloApple.acento.copy(alpha = 0.14f) else fondoInactivo)
                .toqueApple(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = descripcion,
                tint = if (activo) EstiloApple.acento else EstiloApple.textoTitulo,
                modifier = Modifier.size(24.dp)
            )
        }

        if (conteo != null && conteo > 0) {
            Text(
                text = if (conteo > 99) "99+" else conteo.toString(),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .clip(CircleShape)
                    .background(colorInsignia)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        } else if (mostrarPuntoSinConteo) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colorInsignia)
            )
        }
    }
}

@Composable
private fun CapsulaUtilidadApple(
    etiqueta: String,
    conteo: Int?,
    colorPunto: Color?,
    activo: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = if (activo) EstiloApple.acento.copy(alpha = 0.12f) else EstiloApple.fondoTarjeta,
        border = BorderStroke(
            0.5.dp,
            if (activo) EstiloApple.acento.copy(alpha = 0.35f) else EstiloApple.bordeTarjeta
        ),
        shadowElevation = 0.dp,
        modifier = modifier
            .clip(CircleShape)
            .toqueApple(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (colorPunto != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(colorPunto, CircleShape)
                )
            }
            Text(
                text = etiqueta,
                color = if (activo) EstiloApple.acento else EstiloApple.textoTitulo,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            if (conteo != null && conteo > 0) {
                Text(
                    text = if (conteo > 99) "99+" else conteo.toString(),
                    color = colorPunto ?: EstiloApple.acento,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = EstiloApple.auxiliar.copy(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

/**
 * Control segmentado Apple para los cuatro estados del inventario.
 *
 * Pista gris redondeada con píldora blanca flotante para la pestaña activa y
 * conteo en acento azul iOS, idéntico al estándar Apple iPadOS.
 *
 * @param estadoTab Estado vigente ("TODOS", "POR_REPONER", "POR_VENCER", "PAUSADOS").
 * @param onSelectTab Aviso con la clave elegida.
 * @param totalProductosCount Todos los productos de la sede.
 * @param porReponerCount Productos por reponer.
 * @param porVencerCount Productos por vencer o vencidos.
 * @param pausadosCount Productos pausados.
 */
@Composable
private fun ControlSegmentadoTriageApple(
    estadoTab: String,
    onSelectTab: (String) -> Unit,
    totalProductosCount: Int,
    porReponerCount: Int,
    porVencerCount: Int,
    pausadosCount: Int
) {
    // Riel gris con píldora blanca en la activa (mismo lenguaje que el POS).
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(EstiloApple.fondoPista)
            .padding(3.dp)
    ) {
        SegmentoTriageApple(
            etiqueta = "Todos",
            conteo = totalProductosCount,
            activo = estadoTab == "TODOS",
            onClick = { onSelectTab("TODOS") }
        )
        SegmentoTriageApple(
            etiqueta = "Por reponer",
            conteo = porReponerCount,
            activo = estadoTab == "POR_REPONER",
            onClick = { onSelectTab("POR_REPONER") }
        )
        SegmentoTriageApple(
            etiqueta = "Por vencer / vencidos",
            conteo = porVencerCount,
            activo = estadoTab == "POR_VENCER",
            onClick = { onSelectTab("POR_VENCER") }
        )
        SegmentoTriageApple(
            etiqueta = "Pausados",
            conteo = pausadosCount,
            activo = estadoTab == "PAUSADOS",
            onClick = { onSelectTab("PAUSADOS") }
        )
    }
}

/**
 * Pestaña ligera de triage estilo Apple (cero masa visual de chips).
 */
@Composable
private fun SegmentoTriageApple(
    etiqueta: String,
    conteo: Int,
    activo: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (activo) EstiloApple.fondoTarjeta else Color.Transparent)
            .toqueApple(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = etiqueta,
            color = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
            fontSize = 13.5.sp,
            fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
        )
        if (conteo > 0) {
            Text(
                text = conteo.toString(),
                color = if (activo) EstiloApple.textoSecundario else EstiloApple.textoMuted,
                fontSize = 12.sp,
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal,
                style = EstiloApple.auxiliar.copy(fontFeatureSettings = "tnum")
            )
        }
    }
}
