package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Indicador de carga ÚNICO del sistema (estilo Apple, no Material).
 *
 * Anillo sutil con un arco redondeado que gira en loop suave, como la
 * actividad de iOS: pista tenue + arco del color de acción. Reemplaza a
 * los indicadores Material, que rompen la identidad Apple/iPad.
 *
 * Úsalo en TODA espera breve (guardando, sincronizando, consultando).
 * Para cargas de página completa prefiere el esqueleto o el progreso
 * determinista del panel correspondiente.
 *
 * @param modifier Modificador externo (alineación, padding, etc.). No fija tamaño: usa [size].
 * @param size Diámetro del anillo (por defecto 20.dp).
 * @param strokeWidth Grosor del trazo (por defecto 2.dp).
 * @param color Color del arco (por defecto el azul de acción de iOS).
 */
@Composable
fun CargaApple(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    strokeWidth: Dp = 2.dp,
    color: Color = EstiloApple.acento
) {
    val transicion = rememberInfiniteTransition(label = "cargaAppleGiro")
    val angulo by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing)
        ),
        label = "cargaAppleAngulo"
    )

    Canvas(modifier = modifier.size(size)) {
        val trazo = strokeWidth.toPx()
        val diametro = this.size.minDimension - trazo
        val radio = diametro / 2f
        val centro = Offset(this.size.width / 2f, this.size.height / 2f)
        val estiloPista = Stroke(width = trazo)

        // Pista tenue (equivalente a systemFill de iOS): da contexto sin gritar.
        drawCircle(
            color = color.copy(alpha = 0.16f),
            radius = radio,
            center = centro,
            style = estiloPista
        )
        // Arco principal: ~80°, con extremos redondeados como el spinner de iOS.
        drawArc(
            color = color,
            startAngle = angulo,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = Offset(centro.x - radio, centro.y - radio),
            size = androidx.compose.ui.geometry.Size(diametro, diametro),
            style = Stroke(width = trazo, cap = StrokeCap.Round)
        )
    }
}
