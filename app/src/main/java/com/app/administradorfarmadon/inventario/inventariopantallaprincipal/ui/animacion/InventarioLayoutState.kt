package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.animacion

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.InventoryColumns

/**
 * Gestión de Layout Enterprise SaaS 2026 — INSTANT RESPONSE.
 * Columnas de tabla de Inventario: NOMBRE | CONTENIDO | STOCK ACTUAL | STOCK MÍNIMO
 */
@Composable
fun rememberInventarioLayoutState(
    isDetailOpen: Boolean,
    isFilterPanelOpen: Boolean,
    screenWidth: Dp
): InventarioLayoutState {
    
    // ── ANCHOS DE PANELES LATERALES (INSTANTÁNEOS · SIMÉTRICOS Y RESPIRADOS) ──
    val detailWidth = if (isDetailOpen) (screenWidth * 0.35f).coerceIn(360.dp, 520.dp) else 0.dp
    val filterWidth = if (isFilterPanelOpen) (screenWidth * 0.30f).coerceIn(320.dp, 400.dp) else 0.dp

    // Progreso binario (0 o 1)
    val detailProgress = if (isDetailOpen) 1f else 0f

    // ── ANCHOS DE COLUMNAS DE TABLA ──
    val contentWidth = if (isDetailOpen) 160.dp else 220.dp
    val stockWidth   = if (isDetailOpen) 110.dp else 140.dp
    val minWidth     = if (isDetailOpen) 110.dp else 140.dp

    val cols = InventoryColumns(
        content = contentWidth,
        stock = stockWidth,
        min = minWidth
    )
    
    return InventarioLayoutState(
        detailProgress = detailProgress,
        detailWidth = detailWidth,
        filterWidth = filterWidth,
        cols = cols
    )
}

data class InventarioLayoutState(
    val detailProgress: Float,
    val detailWidth: Dp,
    val filterWidth: Dp,
    val cols: InventoryColumns
)
