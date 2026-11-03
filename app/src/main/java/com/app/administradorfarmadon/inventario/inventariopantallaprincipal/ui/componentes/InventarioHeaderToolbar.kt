package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.SaaSBackground

/**
 * Barra de herramientas de Inventario — Estándar Nativo Apple iPadOS Pro.
 *
 * Arquitectura de dos filas limpias y estables (R18, R22):
 * 1. Fila de herramientas: Buscador con escáner + Botones de acción con ancho garantizado
 *    (Alertas, Filtros, Catálogo, + Nuevo producto), que NUNCA se aplastan ni se cortan.
 * 2. Fila de triage: Control segmentado Apple holgado (Todos, Por reponer, Por vencer, Pausados)
 *    sin textos truncados por elipsis (...).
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
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier,
    puedeMantenimiento: Boolean = false,
    onOpenMantenimiento: () -> Unit = {},
    estadoTab: String = "TODOS",
    onSelectTab: (String) -> Unit = {},
    totalProductosCount: Int = 0,
    porReponerCount: Int = 0,
    porVencerCount: Int = 0,
    pausadosCount: Int = 0
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SaaSBackground)
            .drawBehind {
                val lineY = size.height - s.separatorH.toPx()
                drawLine(
                    color = FDColors.Border,
                    start = Offset(0f, lineY),
                    end = Offset(size.width, lineY),
                    strokeWidth = s.separatorH.toPx()
                )
            }
            .padding(horizontal = s.padScreenH)
            .padding(top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ── 1. FILA DE HERRAMIENTAS Y ACCIONES (NUNCA SE APLASTAN) ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Buscador integrado con ancho desahogado
            BuscadorApple(
                texto = searchQuery,
                onTextoCambiado = onSearchQueryChange,
                marcador = "Buscar producto o código…",
                onEnviar = onSearchSubmit,
                focusRequester = focusRequester,
                modifier = Modifier.widthIn(min = 200.dp, max = 340.dp)
            )

            // Espaciador flexible que absorbe el ancho sin mover los botones
            Spacer(modifier = Modifier.weight(1f))

            // Botón Alertas (Neutral Apple + badge numérico)
            BotonAccionApple(
                emoji = "🔔",
                texto = "Alertas",
                onClick = onOpenAlerts,
                badge = if (unreadAlertsCount > 0) unreadAlertsCount else null,
                badgeCritico = hayCriticas,
                puntoActivo = hayAlertasActivas && unreadAlertsCount == 0
            )

            // Botón Filtros (Ícono lógico de filtros)
            BotonAccionApple(
                icono = Icons.Default.FilterList,
                texto = if (activeFiltersCount > 0) "Filtros ($activeFiltersCount)" else "Filtros",
                onClick = onOpenFilters,
                destacado = activeFiltersCount > 0
            )

            // Botón Catálogo (Administradores)
            if (puedeMantenimiento) {
                BotonAccionApple(
                    icono = Icons.Outlined.Category,
                    texto = "Catálogo",
                    onClick = onOpenMantenimiento
                )
            }

            // Botón Principal: Nuevo producto (Azul Apple oficial, ancho completo y protegido)
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(EstiloApple.acento)
                    .toqueApple(onClick = onNavigateToCrearProducto)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "＋",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Nuevo producto",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // ── 2. FILA DE TRIAGE: CONTROL SEGMENTADO APPLE (ESPACIOSO Y COMPLETO) ──
        val segmentos = listOf(
            SegmentoApple(
                clave = "TODOS",
                etiqueta = "Todos",
                conteo = totalProductosCount
            ),
            SegmentoApple(
                clave = "POR_REPONER",
                etiqueta = "Por reponer",
                conteo = porReponerCount,
                colorAlerta = if (porReponerCount > 0) FDColors.Warning else null
            ),
            SegmentoApple(
                clave = "POR_VENCER",
                etiqueta = "Por vencer",
                conteo = porVencerCount,
                colorAlerta = if (porVencerCount > 0) FDColors.Error else null
            ),
            SegmentoApple(
                clave = "PAUSADOS",
                etiqueta = "Pausados",
                conteo = pausadosCount
            )
        )

        SegmentoAppleControl(
            segmentos = segmentos,
            seleccionado = if (estadoTab == "PAUSADO") "PAUSADOS" else estadoTab,
            onSeleccion = onSelectTab,
            modifier = Modifier.widthIn(min = 440.dp, max = 520.dp)
        )
    }
}

/**
 * Botón tipo pastilla Apple unificado con fondo gris suave neutral.
 * Evita la sobrecarga de colores contrastantes en la barra superior.
 */
@Composable
private fun BotonAccionApple(
    texto: String,
    onClick: () -> Unit,
    emoji: String? = null,
    icono: ImageVector? = null,
    destacado: Boolean = false,
    badge: Int? = null,
    badgeCritico: Boolean = false,
    puntoActivo: Boolean = false
) {
    val fondo = if (destacado) EstiloApple.acento.copy(alpha = 0.10f) else EstiloApple.fondoPista
    val colorTexto = if (destacado) EstiloApple.acento else FDColors.TextPrimary

    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(fondo)
            .toqueApple(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (emoji != null) {
            Text(text = emoji, fontSize = 14.sp)
        } else if (icono != null) {
            Icon(
                imageVector = icono,
                contentDescription = texto,
                tint = if (destacado) EstiloApple.acento else FDColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }

        Text(
            text = texto,
            color = colorTexto,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )

        if (badge != null && badge > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (badgeCritico) FDColors.Error else FDColors.Warning)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = badge.toString(),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (puntoActivo) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(FDColors.Warning, CircleShape)
            )
        }
    }
}
