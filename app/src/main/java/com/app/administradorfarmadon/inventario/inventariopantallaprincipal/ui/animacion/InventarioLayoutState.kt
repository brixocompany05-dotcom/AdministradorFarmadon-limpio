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

    // ── COLUMNAS VISIBLES (se retiran de menos a más) ──
    val mostrarCodigo = anchoTabla >= 940.dp
    val mostrarMinimo = anchoTabla >= 790.dp
    val mostrarEmpaque = anchoTabla >= 660.dp

    // ── ANCHOS DE COLUMNAS DE TABLA ──
    // Con espacio de sobra se conservan las medidas originales; con poco
    // espacio, las columnas de apoyo se estrechan un poco para que el nombre
    // del producto siga siendo legible.
    val hayEspacio = anchoTabla >= 950.dp

    val cols = InventoryColumns(
        codigo = 110.dp,
        content = if (hayEspacio) 220.dp else 180.dp,
        stock = if (anchoTabla >= 700.dp) 140.dp else 125.dp,
        min = 120.dp,
        vence = 100.dp,
        mostrarCodigo = mostrarCodigo,
        mostrarEmpaque = mostrarEmpaque,
        mostrarMinimo = mostrarMinimo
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
