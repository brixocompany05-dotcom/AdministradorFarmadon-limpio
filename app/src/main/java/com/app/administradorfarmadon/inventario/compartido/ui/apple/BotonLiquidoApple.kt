package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Botón líquido de iOS: una píldora de color con una **banda de luz que la
 * cruza despacio**, como la luz que se mueve sobre un material líquido.
 *
 * No usa ondas de Material: al presionarlo se hunde con una escala suave
 * (`escalaMinima`) y el brillo sigue su curso. Es la acción que tiene que
 * sentirse viva sin distraer.
 *
 * @param texto Texto del botón.
 * @param onClick Aviso al presionarlo.
 * @param modifier Modificador del contenedor.
 * @param colorAcento Color base de la píldora.
 * @param colorBrillo Color de la banda de luz.
 * @param escalaMinima Cuánto se hunde al presionarlo.
 * @param duracionCiclo Duración de un recorrido completo del brillo.
 * @param habilitado false si la acción no está disponible.
 * @param iconoFinal Icono discreto al final del texto (ej. flecha de avance).
 * @param cargando true si hay una operación en curso; muestra [CargaApple] dentro del botón.
 * @param textoCargando Texto mostrado mientras [cargando] es true.
 */
@Composable
fun BotonLiquidoApple(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colorAcento: Color = EstiloApple.acento,
    colorBrillo: Color = Color.White,
    escalaMinima: Float = 0.96f,
    duracionCiclo: Int = 3200,
    habilitado: Boolean = true,
    iconoFinal: ImageVector? = null,
    cargando: Boolean = false,
    textoCargando: String = "Entrando…"
) {
    val activo = habilitado && !cargando
    val transicion = rememberInfiniteTransition(label = "brilloLiquido")
    val recorrido by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(duracionCiclo, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "recorridoBrillo"
    )

    val interaccion = remember { MutableInteractionSource() }
    val presionado by interaccion.collectIsPressedAsState()
    val escala = if (presionado && activo) escalaMinima else 1f
    val colorContenido = if (activo || cargando) Color.White else EstiloApple.grisIcono

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .graphicsLayer {
                scaleX = escala
                scaleY = escala
            }
            .clip(RoundedCornerShape(50))
            .background(
                when {
                    cargando -> Brush.horizontalGradient(
                        listOf(
                            colorAcento.copy(alpha = 0.78f),
                            colorAcento.copy(alpha = 0.85f)
                        )
                    )
                    activo -> Brush.horizontalGradient(
                        listOf(
                            colorAcento.copy(alpha = 0.95f),
                            colorAcento
                        )
                    )
                    else -> Brush.horizontalGradient(
                        listOf(
                            EstiloApple.fondoPista,
                            EstiloApple.fondoPista
                        )
                    )
                }
            )
            // La banda de luz: un haz diagonal que recorre la píldora.
            .drawBehind {
                if (activo) {
                    val x = -size.width + recorrido * size.width * 2.2f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                colorBrillo.copy(alpha = 0.30f),
                                Color.Transparent
                            ),
                            start = androidx.compose.ui.geometry.Offset(x, 0f),
                            end = androidx.compose.ui.geometry.Offset(x + size.width * 0.45f, size.height)
                        )
                    )
                }
            }
            .clickable(
                enabled = activo,
                interactionSource = interaccion,
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (cargando) {
                CargaApple(
                    size = 18.dp,
                    strokeWidth = 2.dp,
                    color = Color.White
                )
            }
            Text(
                text = if (cargando) textoCargando else texto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorContenido
            )
            if (!cargando && iconoFinal != null) {
                Icon(
                    imageVector = iconoFinal,
                    contentDescription = null,
                    tint = colorContenido,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
