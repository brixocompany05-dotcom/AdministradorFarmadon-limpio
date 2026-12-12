package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.navegacion.sidebar.modelo.ItemConfiguracionFijo
import com.app.administradorfarmadon.navegacion.sidebar.modelo.ItemLibroRecetasFijo
import com.app.administradorfarmadon.navegacion.sidebar.modelo.SidebarItemData

/**
 * Medidas del panel lateral.
 *
 * Un solo lugar para el ancho del panel (expandido y contraído). La fila y el
 * panel se miden con la misma regla, así el icono queda siempre centrado al
 * contraer y nada se descuadra entre una pantalla y otra.
 */
internal object SidebarMetrics {

    /** Ancho del panel con las etiquetas visibles (estándar 212dp del prototipo). */
    fun anchoExpandido(scale: Float): Dp =
        (212f * scale).coerceIn(204f, 226f).dp

    /** Ancho dinámico ajustado al texto más largo visible del menú. */
    fun calcularAnchoExpandido(
        items: List<SidebarItemData>,
        textMeasurer: TextMeasurer,
        density: Density
    ): Dp {
        val etiquetasVisibles = (items.map { it.nombre } + ItemConfiguracionFijo.nombre + ItemLibroRecetasFijo.nombre).distinct()
        val estiloMedicion = TextStyle(
            fontFamily = InterPremium,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.5.sp,
            letterSpacing = (-0.2).sp
        )
        val anchoTextoMaxPx = etiquetasVisibles.maxOfOrNull { etiqueta ->
            textMeasurer.measure(text = etiqueta, style = estiloMedicion).size.width
        } ?: 0
        val anchoTextoDp = with(density) { anchoTextoMaxPx.toDp() }
        val anchoCalculado = anchoTextoDp + 20.dp + 16.dp + 20.dp + 18.dp + 12.dp + 16.dp
        return anchoCalculado.coerceIn(228.dp, 290.dp)
    }

    /** Ancho del panel solo con iconos (72dp). */
    fun anchoCompacto(scale: Float): Dp =
        (72f * scale).coerceIn(68f, 76f).dp

    /**
     * Margen interior del panel: la pastilla del ítem seleccionado nunca toca
     * el borde, como en iOS.
     */
    val insetPastilla: Dp = 8.dp
}
