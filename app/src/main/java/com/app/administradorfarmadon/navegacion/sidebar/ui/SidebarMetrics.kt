package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Medidas del panel lateral.
 *
 * Un solo lugar para el ancho del panel (expandido y contraído). La fila y el
 * panel se miden con la misma regla, así el icono queda siempre centrado al
 * contraer y nada se descuadra entre una pantalla y otra.
 */
internal object SidebarMetrics {

    /** Ancho del panel con las etiquetas visibles. */
    fun anchoExpandido(scale: Float): Dp =
        (280f * scale).coerceIn(268f, 318f).dp

    /** Ancho del panel solo con iconos. */
    fun anchoCompacto(scale: Float): Dp =
        (70f * scale).coerceIn(64f, 76f).dp

    /**
     * Margen interior del panel: la pastilla del ítem seleccionado nunca toca
     * el borde, como en iOS.
     */
    val insetPastilla: Dp = 8.dp
}
