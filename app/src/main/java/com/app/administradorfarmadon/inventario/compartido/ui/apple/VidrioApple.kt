package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Superficie de "vidrio" de 2026: la capa translúcida que flota sobre el
 * contenido.
 *
 * Es la receta de las barras flotantes de iPadOS: fondo translúcido, un
 * borde luminoso que simula el reflejo de la luz en el canto y una sombra
 * amplia y difusa que la despega del lienzo sin ruido.
 *
 * Dueño único de esta pieza: la usan la cabecera de Analítica y las barras
 * de acción, así que vive en el kit y no repetida en cada módulo.
 *
 * @param modifier Modificador del contenedor.
 * @param radio Radio de las esquinas.
 * @param contenido Contenido de la barra.
 */
@Composable
fun SuperficieVidrioApple(
    modifier: Modifier = Modifier,
    radio: Dp = EstiloApple.radioVidrio,
    contenido: @Composable RowScope.() -> Unit
) {
    Box(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(radio),
                ambientColor = EstiloApple.sombraSuave,
                spotColor = EstiloApple.sombraSuave
            )
            .clip(RoundedCornerShape(radio))
            .background(EstiloApple.fondoVidrio)
            .border(
                width = 0.5.dp,
                color = if (FDColors.isDark) FDColors.Border else EstiloApple.bordeVidrio,
                shape = RoundedCornerShape(radio)
            )
    ) {
        // Reflejo superior: la luz que cae sobre el canto del vidrio.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (FDColors.isDark) Color(0x1AFFFFFF) else Color(0xB3FFFFFF),
                            Color.Transparent
                        )
                    )
                )
        )
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            content = contenido
        )
    }
}
