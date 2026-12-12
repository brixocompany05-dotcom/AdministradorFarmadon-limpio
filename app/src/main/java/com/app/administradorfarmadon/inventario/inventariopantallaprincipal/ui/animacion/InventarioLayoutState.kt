package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.animacion

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.InventoryColumns

/**
 * Gestión de Layout Enterprise SaaS 2026 — INSTANT RESPONSE.
 *
 * Las medidas de la tabla dependen del ancho REAL del contenido (la pantalla
 * menos el menú lateral), no de un ancho fijo:
 * - En tablet grande la tabla respira con todas sus columnas.
 * - En tablet chica se retiran las columnas de apoyo de menos a más
 *   (Código → Mínimo → Empaque) y las que quedan se estrechan un poco.
 *
 * La regla que manda: el NOMBRE del producto, el STOCK y el VENCIMIENTO
 * —lo que el farmacéutico lee al escanear— nunca se aprietan ni desaparecen.
 */
@Composable
fun rememberInventarioLayoutState(
    isDetailOpen: Boolean,
    isFilterPanelOpen: Boolean,
    screenWidth: Dp
): InventarioLayoutState {

    // ── ANCHOS DE PANELES LATERALES (INSTANTÁNEOS · SIMÉTRICOS Y RESPIRADOS) ──
    val detailWidth = if (isDetailOpen) (screenWidth * 0.35f).coerceIn(360.dp, 520.dp) else 0.dp
    // El panel de filtros ahora es un overlay lateral flotante sobre el inventario: no empuja ni deforma la tabla.
    val filterWidth = 0.dp

    // Progreso binario (0 o 1)
    val detailProgress = if (isDetailOpen) 1f else 0f

    // ── ANCHO REAL DEL CONTENIDO PARA LA TABLA ──
    // La ficha del producto se abre como pantalla aparte: la tabla conserva
    // siempre todo el ancho del contenido de la app.
    val anchoTabla = screenWidth.coerceAtLeast(1.dp)

    // ── COLUMNAS VISIBLES (PRODUCTO | STOCK | MÍN. | VENCE) ──
    val mostrarCodigo = false
    val mostrarMinimo = anchoTabla >= 740.dp

    // ── ANCHOS DE COLUMNAS DE TABLA ──
    val hayEspacio = anchoTabla >= 950.dp

    val cols = InventoryColumns(
        codigo = if (hayEspacio) 135.dp else 115.dp,
        precio = if (hayEspacio) 124.dp else 108.dp,
        stock = if (anchoTabla >= 700.dp) 145.dp else 125.dp,
        min = 104.dp,
        vence = 115.dp,
        mostrarCodigo = mostrarCodigo,
        mostrarPrecio = anchoTabla >= 700.dp,
        mostrarMinimo = mostrarMinimo,
        mostrarVence = true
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
