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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import java.util.Locale

/**
 * Panel de estado durante el cobro con animación de actividad estilo Apple iPadOS / Apple Pay.
 * Diseñado bajo arquitectura modular y mantenible (Reglas R4 y R23):
 * - Anillo de actividad de doble arco fluido y resplandor respiratorio sutil.
 * - Tipografía serena InterPremium (cero mayúsculas agresivas de Android).
 * - Micro-indicador de etapa en vivo y etiqueta limpia del monto en proceso.
 */
@Composable
fun PanelProcesandoCobro(
    monto: Double = 0.0,
    metodo: String = "",
    simboloMoneda: String = "S/"
) {
    val infiniteTransition = rememberInfiniteTransition(label = "apple_activity_flow")

    // Rotación del arco principal (sentido horario fluido)
    val rotacionPrincipal by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotacion_arco_principal"
    )

    // Rotación del arco secundario interior (sentido antihorario más pausado)
    val rotacionSecundaria by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotacion_arco_secundario"
    )

    // Efecto respiratorio de halo exterior (breathing glow)
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )

    val haloAlpha by infiniteTransition.animateFloat(
        initialValue = 0.20f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )

    // Pulso del punto de estado en vivo
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    val appleBlue = Color(0xFF0071E3)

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
            // 1. Anillo de actividad Apple
            AnilloActividadApple(
                rotacionPrincipal = rotacionPrincipal,
                rotacionSecundaria = rotacionSecundaria,
                haloScale = haloScale,
                haloAlpha = haloAlpha,
                appleBlue = appleBlue
            )

            Spacer(Modifier.height(22.dp))

            // 2. Tipografía serena Apple
            Text(
                text = "Procesando cobro seguro...",
                fontFamily = InterPremium,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "Verificando transacción y registrando comprobante en el servidor",
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Normal,
                color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(Modifier.height(18.dp))

            // 3. Píldora de micro-indicador de etapa en vivo
            PildoraEtapaCobro(
                dotAlpha = dotAlpha,
                appleBlue = appleBlue
            )

            // 4. Monto y método en curso si se dispone
            if (monto > 0.0) {
                Spacer(Modifier.height(12.dp))
                val metodoTexto = if (metodo.isNotBlank()) " ($metodo)" else ""
                Text(
                    text = "Cobro en curso: $simboloMoneda ${String.format(Locale.US, "%.2f", monto)}$metodoTexto",
                    fontFamily = InterPremium,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                )
            }
        }
    }
}

/**
 * Anillo de actividad Apple con doble arco independiente y halo respiratorio
 */
@Composable
private fun AnilloActividadApple(
    rotacionPrincipal: Float,
    rotacionSecundaria: Float,
    haloScale: Float,
    haloAlpha: Float,
    appleBlue: Color,
    modifier: Modifier = Modifier
) {
    val pistaColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)

    Box(
        modifier = modifier.size(92.dp),
        contentAlignment = Alignment.Center
    ) {
        // Resplandor exterior respiratorio
        Box(
            modifier = Modifier
                .size(86.dp)
                .scale(haloScale)
                .background(
                    color = appleBlue.copy(alpha = haloAlpha * 0.22f),
                    shape = CircleShape
                )
        )

        // Canvas de los dos arcos Apple
        Canvas(modifier = Modifier.size(76.dp)) {
            val strokeTrackPx = 2.dp.toPx()
            val strokeArcPx = 3.dp.toPx()
            val strokeSecPx = 2.dp.toPx()

            // Pista sutil de fondo
            drawCircle(
                color = pistaColor,
                radius = (size.minDimension - strokeArcPx) / 2f,
                style = Stroke(width = strokeTrackPx)
            )

            // Arco exterior principal Apple Blue (110 grados)
            drawArc(
                color = appleBlue,
                startAngle = rotacionPrincipal,
                sweepAngle = 110f,
                useCenter = false,
                style = Stroke(width = strokeArcPx, cap = StrokeCap.Round)
            )

            // Arco interior secundario translúcido (130 grados inverso)
            val insetSec = 9.dp.toPx()
            val sizeSec = Size(size.width - insetSec * 2, size.height - insetSec * 2)
            drawArc(
                color = appleBlue.copy(alpha = 0.50f),
                startAngle = rotacionSecundaria,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(insetSec, insetSec),
                size = sizeSec,
                style = Stroke(width = strokeSecPx, cap = StrokeCap.Round)
            )
        }

        // Núcleo central con icono sutil de seguridad
        Surface(
            shape = CircleShape,
            color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
            shadowElevation = 0.dp,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = appleBlue,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

/**
 * Píldora sutil con micro-estado y punto pulsante en vivo
 */
@Composable
private fun PildoraEtapaCobro(
    dotAlpha: Float,
    appleBlue: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = if (FDColors.isDark) Color(0xFF222224) else Color(0xFFF5F5F7),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(appleBlue.copy(alpha = dotAlpha), CircleShape)
            )

            Text(
                text = "Conectando con la nube...",
                fontFamily = InterPremium,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.1.sp,
                color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
            )
        }
    }
}
