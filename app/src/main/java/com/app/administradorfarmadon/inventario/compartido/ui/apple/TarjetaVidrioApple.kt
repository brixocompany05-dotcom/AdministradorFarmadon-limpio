package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Tarjeta de vidrio: la superficie translúcida de iOS 26 aplicada a una ficha.
 *
 * Es el vidrio de [SuperficieVidrioApple] en vertical: fondo translúcido, un
 * **borde de luz** en el canto superior (la luz que cae sobre el vidrio) y un
 * **brillo diagonal** que cruza la tarjeta. Con el borde de acento animado, la
 * tarjeta respira al seleccionarse en vez de cambiar de golpe.
 *
 * @param modifier Modificador del contenedor.
 * @param radio Radio de las esquinas.
 * @param colorFondo Color base de la superficie.
 * @param colorBorde Color del borde de la tarjeta.
 * @param grosorBorde Grosor del borde (animable desde fuera).
 * @param elevacion Elevación de la sombra.
 * @param colorSombra Color de la sombra proyectada.
 * @param brillo true para dibujar el reflejo diagonal de la luz.
 * @param contenido Contenido de la tarjeta.
 */
@Composable
fun TarjetaVidrioApple(
    modifier: Modifier = Modifier,
    radio: Dp = EstiloApple.radioTarjeta,
    colorFondo: Color = EstiloApple.fondoTarjeta,
    colorBorde: Color = FDColors.Border,
    grosorBorde: Dp = 0.5.dp,
    elevacion: Dp = 0.dp,
    colorSombra: Color = EstiloApple.sombraSuave,
    brillo: Boolean = true,
    contenido: @Composable ColumnScope.() -> Unit
) {
    val forma: Shape = RoundedCornerShape(radio)

    Box(
        modifier = modifier
            .shadow(
                elevation = elevacion,
                shape = forma,
                ambientColor = colorSombra,
                spotColor = colorSombra
            )
            .clip(forma)
            .background(colorFondo)
            .border(BorderStroke(grosorBorde, colorBorde), forma)
    ) {
        // Borde de luz: el canto superior del vidrio que capta la luz.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            if (FDColors.isDark) Color(0x40FFFFFF) else Color(0xB3FFFFFF),
                            Color.Transparent
                        )
                    )
                )
        )

        // Reflejo diagonal: la luz que cruza la superficie.
        if (brillo) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.10f),
                                    Color.Transparent
                                ),
                                start = androidx.compose.ui.geometry.Offset(
                                    size.width * 0.15f,
                                    0f
                                ),
                                end = androidx.compose.ui.geometry.Offset(
                                    size.width * 0.85f,
                                    size.height
                                )
                            )
                        )
                    }
            )
        }

        Column(content = contenido)
    }
}
