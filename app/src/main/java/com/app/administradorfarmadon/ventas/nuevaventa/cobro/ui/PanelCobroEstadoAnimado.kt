package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * Panel de estado durante el despacho de la venta.
 * Escena animada moderna, amistosa y profesional estilo juego de mostrador:
 * - Bolsa/paquete de farmacia ilustrado deslizándose con rebote alegre sobre la pista
 * - Estelas de movimiento, destellos suaves y barra de progreso luminosa
 * - Tipografía serena y píldora limpia con el cobro en curso
 */
@Composable
fun PanelProcesandoCobro(
    monto: Double = 0.0,
    metodo: String = "",
    simboloMoneda: String = "S/"
) {
    val transition = rememberInfiniteTransition(label = "despacho_juego_flow")

    // Avance fluido del paquete a lo largo de la pista (0f -> 1f)
    val progresoViaje by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "progreso_viaje"
    )

    // Pulso de destellos / estrellas
    val pulsoBrillo by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulso_brillo"
    )

    // Pulso del punto de estado en vivo
    val dotAlpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    val appleBlue = Color(0xFF0071E3)
    val mintGreen = Color(0xFF34C759)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            // 1. Escena animada estilo juego moderno de despacho
            EscenaDespachoJuego(
                progresoViaje = progresoViaje,
                pulsoBrillo = pulsoBrillo,
                appleBlue = appleBlue,
                mintGreen = mintGreen
            )

            Spacer(Modifier.height(20.dp))

            // 2. Tipografía amigable y profesional
            Text(
                text = "Despachando producto...",
                fontFamily = InterPremium,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "Empacando tu pedido y actualizando el inventario",
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Normal,
                color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(Modifier.height(18.dp))

            // 3. Píldora limpia con resumen del cobro
            PildoraEtapaCobro(
                dotAlpha = dotAlpha,
                appleBlue = appleBlue,
                monto = monto,
                metodo = metodo,
                simboloMoneda = simboloMoneda
            )
        }
    }
}

/**
 * Escena vectorial 60fps de despacho estilo juego moderno:
 * una bolsa de farmacia alegre con asa y cruz médica avanza con rebote suave,
 * estelas de velocidad, destellos y barra de progreso azul-verde.
 */
@Composable
private fun EscenaDespachoJuego(
    progresoViaje: Float,
    pulsoBrillo: Float,
    appleBlue: Color,
    mintGreen: Color,
    modifier: Modifier = Modifier
) {
    val isDark = FDColors.isDark
    val pistaFondo = if (isDark) Color(0xFF2C2C2E) else Color(0xFFE9EEF5)
    val bolsaColor = if (isDark) Color(0xFF1E3A5F) else Color(0xFFEAF3FF)
    val bolsaBorde = appleBlue
    val sombraColor = appleBlue.copy(alpha = if (isDark) 0.28f else 0.16f)
    val barraBrush = androidx.compose.runtime.remember(appleBlue, mintGreen) {
        Brush.horizontalGradient(listOf(appleBlue, mintGreen))
    }

    Canvas(
        modifier = modifier
            .width(220.dp)
            .height(104.dp)
    ) {
        val w = size.width
        val h = size.height

        // Pista / banda inferior con relleno progresivo tipo juego
        val trackLeft = 20.dp.toPx()
        val trackRight = w - 20.dp.toPx()
        val trackWidth = trackRight - trackLeft
        val trackY = h - 18.dp.toPx()
        val trackHeight = 7.dp.toPx()

        drawRoundRect(
            color = pistaFondo,
            topLeft = Offset(trackLeft, trackY),
            size = Size(trackWidth, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
        )

        val fillWidth = (trackWidth * progresoViaje).coerceAtLeast(trackHeight)
        drawRoundRect(
            brush = barraBrush,
            topLeft = Offset(trackLeft, trackY),
            size = Size(fillWidth, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
        )

        // Posición X y rebote vertical alegre del paquete
        val bagW = 46.dp.toPx()
        val bagH = 44.dp.toPx()
        val startX = trackLeft + 6.dp.toPx()
        val endX = trackRight - bagW - 6.dp.toPx()
        val bagX = startX + (endX - startX) * progresoViaje

        val bounceWave = sin(progresoViaje * PI * 4.0).toFloat()
        val hopY = kotlin.math.abs(bounceWave) * 7.dp.toPx()
        val bagBottomY = trackY - 8.dp.toPx() - hopY
        val bagTopY = bagBottomY - bagH

        // Sombra en la pista que se encoge cuando la bolsa salta
        val shadowScale = 1f - (hopY / 24.dp.toPx()).coerceIn(0f, 0.35f)
        drawOval(
            color = sombraColor,
            topLeft = Offset(
                bagX + bagW * (1f - shadowScale) / 2f,
                trackY - 5.dp.toPx()
            ),
            size = Size(bagW * shadowScale, 4.dp.toPx())
        )

        // Estelas de velocidad detrás de la bolsa
        val trailAlpha = (1f - kotlin.math.abs(progresoViaje - 0.5f) * 1.4f).coerceIn(0.25f, 0.85f)
        listOf(0.28f to 22.dp.toPx(), 0.54f to 14.dp.toPx(), 0.78f to 18.dp.toPx()).forEach { (relY, len) ->
            val lineY = bagTopY + bagH * relY
            val lineStart = (bagX - 8.dp.toPx() - len).coerceAtLeast(trackLeft)
            val lineEnd = (bagX - 6.dp.toPx()).coerceAtLeast(lineStart)
            if (lineEnd > lineStart) {
                drawLine(
                    color = appleBlue.copy(alpha = trailAlpha * 0.55f),
                    start = Offset(lineStart, lineY),
                    end = Offset(lineEnd, lineY),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Ligera inclinación alegre hacia adelante al avanzar
        val tilt = -5f + bounceWave * 3f
        val bagCenter = Offset(bagX + bagW / 2f, bagTopY + bagH / 2f)

        rotate(degrees = tilt, pivot = bagCenter) {
            // Asa superior de la bolsa
            val handleW = 18.dp.toPx()
            val handleH = 11.dp.toPx()
            drawArc(
                color = bolsaBorde,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(bagCenter.x - handleW / 2f, bagTopY - handleH * 0.65f),
                size = Size(handleW, handleH),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Cuerpo de la bolsa de farmacia
            drawRoundRect(
                color = bolsaColor,
                topLeft = Offset(bagX, bagTopY),
                size = Size(bagW, bagH),
                cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx())
            )
            drawRoundRect(
                color = bolsaBorde,
                topLeft = Offset(bagX, bagTopY),
                size = Size(bagW, bagH),
                cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
                style = Stroke(width = 2.2.dp.toPx())
            )

            // Cruz médica amigable en el centro de la bolsa
            val crossSize = 14.dp.toPx()
            val crossThick = 4.2.dp.toPx()
            drawRoundRect(
                color = mintGreen,
                topLeft = Offset(bagCenter.x - crossThick / 2f, bagCenter.y - crossSize / 2f),
                size = Size(crossThick, crossSize),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            drawRoundRect(
                color = mintGreen,
                topLeft = Offset(bagCenter.x - crossSize / 2f, bagCenter.y - crossThick / 2f),
                size = Size(crossSize, crossThick),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }

        // Destellos amigables (estrellitas de juego) arriba a la derecha
        val sparkleX = bagX + bagW + 10.dp.toPx()
        val sparkleY = bagTopY + 4.dp.toPx()
        if (sparkleX < trackRight + 6.dp.toPx()) {
            val sRadius = (3.dp + (pulsoBrillo * 2.5f).dp).toPx()
            drawCircle(
                color = mintGreen.copy(alpha = 0.35f + pulsoBrillo * 0.55f),
                radius = sRadius,
                center = Offset(sparkleX, sparkleY)
            )
            drawCircle(
                color = appleBlue.copy(alpha = 0.25f + (1f - pulsoBrillo) * 0.55f),
                radius = sRadius * 0.7f,
                center = Offset(sparkleX + 10.dp.toPx(), sparkleY + 12.dp.toPx())
            )
        }
    }
}

/**
 * Píldora sutil con micro-estado, punto pulsante y monto en curso
 */
@Composable
private fun PildoraEtapaCobro(
    dotAlpha: Float,
    appleBlue: Color,
    monto: Double,
    metodo: String,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = if (FDColors.isDark) Color(0xFF222224) else Color(0xFFF5F5F7),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = dotAlpha }
                    .background(
                        color = appleBlue,
                        shape = CircleShape
                    )
            )
            val resumen = if (monto > 0.0) {
                val metodoTxt = if (metodo.isNotBlank()) " · $metodo" else ""
                "$simboloMoneda ${String.format(Locale.US, "%.2f", monto)}$metodoTxt"
            } else {
                "Despacho en curso"
            }
            Text(
                text = resumen,
                fontFamily = InterPremium,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (FDColors.isDark) Color(0xFFD4D4D8) else Color(0xFF3A3A3C)
            )
        }
    }
}
