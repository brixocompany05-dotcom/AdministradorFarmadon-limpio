package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa

@Composable
fun VinculoElectricoBrixo(
    yInicio: Float,
    yFin: Float,
    colorBase: Color,
    colorEnergia: Color,
    s: MedidaAdaptativa = recordarMedidaAdaptativa()
) {
    val infiniteTransition = rememberInfiniteTransition(label = "Energia")
    val fasePulso by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Pulso"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val startY = yInicio - 64.dp.toPx()
        val endY = yFin - 64.dp.toPx()
        val path = Path().apply {
            moveTo(0f, startY)
            cubicTo(width * 0.4f, startY, width * 0.6f, endY, width, endY)
        }
        drawPath(
            path = path,
            color = colorBase.copy(alpha = 0.3f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        val pathMeasure = PathMeasure()
        pathMeasure.setPath(path, false)
        val totalLength = pathMeasure.length
        val segmentLength = 40.dp.toPx()
        val offset = fasePulso * (totalLength + segmentLength) - segmentLength
        val segmentPath = Path()
        pathMeasure.getSegment(
            startDistance = offset.coerceAtLeast(0f),
            stopDistance = (offset + segmentLength).coerceAtMost(totalLength),
            destination = segmentPath
        )
        drawPath(
            path = segmentPath,
            brush = Brush.horizontalGradient(
                colors = listOf(colorEnergia.copy(alpha = 0f), colorEnergia, colorEnergia.copy(alpha = 0f)),
                startX = offset.coerceAtLeast(0f),
                endX = (offset + segmentLength).coerceAtMost(totalLength)
            ),
            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = segmentPath,
            color = colorEnergia.copy(alpha = 0.2f),
            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
