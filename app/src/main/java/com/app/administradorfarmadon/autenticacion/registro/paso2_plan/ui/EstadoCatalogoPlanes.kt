package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises

/**
 * FALLO DE LECTURA: la causa real + camino de recuperación.
 * Jamás se disfraza de "no hay planes publicados".
 */
@Composable
fun ErrorLecturaCatalogo(mensaje: String, onReintentar: () -> Unit, s: MedidaAdaptativa) {
    Column(
        modifier = Modifier.padding(s.gapXXLarge).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(s.gapMedium)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .alpha(0.9f),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Warning,
                null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(36.dp)
            )
        }
        Text(
            "No pudimos leer el catálogo de planes",
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            mensaje,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        BotonPastilla(
            texto = "Reintentar",
            onClick = onReintentar,
            principal = true,
            modifier = Modifier.heightIn(min = 44.dp)
        )
    }
}

/**
 * Catálogo vacío para el país: lienzo limpio estilo Apple con animación real en Canvas
 * y mensaje directo, sin tarjetas ni botones redundantes.
 */
@Composable
fun CatalogoVacio(
    paisNombre: String,
    s: MedidaAdaptativa
) {
    val paisEtiqueta = if (paisNombre.isBlank()) "tu país" else CatalogoPaises.nombreLegible(paisNombre)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        IlustracionCanvasPlanesVacio()

        Text(
            text = "Aún no hay planes disponibles para $paisEtiqueta",
            style = EstiloApple.cuerpo.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Se habilitarán pronto desde la central.",
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Ilustración Canvas animada de estilo Apple para el catálogo vacío de planes.
 *
 * Combina ondas concéntricas continuas, órbita de partículas y una tarjeta central
 * flotante con brillo diagonal suave.
 */
@Composable
private fun IlustracionCanvasPlanesVacio() {
    val transicion = rememberInfiniteTransition(label = "planesVacioCanvas")
    val flotacion by transicion.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flotacionTarjeta"
    )
    val faseOnda1 by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "faseOnda1"
    )
    val faseOrbita by transicion.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "faseOrbita"
    )
    val brilloX by transicion.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "brilloDiagonal"
    )

    val colorAcento = EstiloApple.acento
    val colorTurquesa = EstiloApple.turquesa
    val colorTarjeta = EstiloApple.fondoTarjeta
    val colorTarjetaSecundaria = EstiloApple.fondoPista
    val colorBorde = EstiloApple.bordeTarjeta
    val colorLinea = FDColors.TextTertiary

    Canvas(
        modifier = Modifier
            .width(240.dp)
            .height(160.dp)
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val floatPx = flotacion.dp.toPx()

        // Dos ondas concéntricas suaves en desfase
        listOf(faseOnda1, (faseOnda1 + 0.5f) % 1f).forEach { fase ->
            val radio = h * (0.24f + fase * 0.34f)
            val alfa = (1f - fase) * 0.22f
            drawCircle(
                color = colorAcento.copy(alpha = alfa),
                radius = radio,
                center = Offset(cx, cy),
                style = Stroke(width = 1.25.dp.toPx())
            )
        }

        // Halo suave central
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colorAcento.copy(alpha = 0.16f),
                    colorTurquesa.copy(alpha = 0.05f),
                    colorAcento.copy(alpha = 0f)
                ),
                center = Offset(cx, cy),
                radius = h * 0.45f
            ),
            radius = h * 0.45f,
            center = Offset(cx, cy)
        )

        // Partículas orbitales girando alrededor
        val rx = w * 0.36f
        val ry = h * 0.32f
        listOf(0f, (PI * 0.65).toFloat(), (PI * 1.35).toFloat()).forEachIndexed { idx, offset ->
            val ang = faseOrbita + offset
            val px = cx + cos(ang) * rx
            val py = cy + sin(ang) * ry
            val c = if (idx % 2 == 0) colorAcento else colorTurquesa
            drawCircle(
                color = c.copy(alpha = 0.55f),
                radius = (2.5f + idx * 0.5f).dp.toPx(),
                center = Offset(px, py)
            )
        }

        // Tarjetas laterales en profundidad
        val sideW = 64.dp.toPx()
        val sideH = 74.dp.toPx()
        val leftTop = Offset(cx - 76.dp.toPx(), cy - sideH / 2f - floatPx * 0.45f)
        val rightTop = Offset(cx + 12.dp.toPx(), cy - sideH / 2f - floatPx * 0.45f)
        listOf(leftTop, rightTop).forEach { topLeft ->
            drawRoundRect(
                color = colorTarjetaSecundaria.copy(alpha = 0.55f),
                topLeft = topLeft,
                size = Size(sideW, sideH),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
            )
            drawRoundRect(
                color = colorBorde.copy(alpha = 0.7f),
                topLeft = topLeft,
                size = Size(sideW, sideH),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Tarjeta central flotante con gradiente y brillo diagonal animado
        val mainW = 86.dp.toPx()
        val mainH = 104.dp.toPx()
        val mainTop = Offset(cx - mainW / 2f, cy - mainH / 2f + floatPx)
        val corner = CornerRadius(18.dp.toPx(), 18.dp.toPx())

        drawRoundRect(
            color = colorTarjeta,
            topLeft = mainTop,
            size = Size(mainW, mainH),
            cornerRadius = corner
        )

        val shimmerCenter = mainTop.x + mainW * brilloX
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    colorAcento.copy(alpha = 0f),
                    colorAcento.copy(alpha = 0.14f),
                    colorTurquesa.copy(alpha = 0.08f),
                    colorAcento.copy(alpha = 0f)
                ),
                start = Offset(shimmerCenter - 36.dp.toPx(), mainTop.y),
                end = Offset(shimmerCenter + 36.dp.toPx(), mainTop.y + mainH)
            ),
            topLeft = mainTop,
            size = Size(mainW, mainH),
            cornerRadius = corner
        )

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    colorAcento.copy(alpha = 0.65f),
                    colorTurquesa.copy(alpha = 0.35f)
                ),
                start = mainTop,
                end = Offset(mainTop.x + mainW, mainTop.y + mainH)
            ),
            topLeft = mainTop,
            size = Size(mainW, mainH),
            cornerRadius = corner,
            style = Stroke(width = 1.4.dp.toPx())
        )

        // Detalles minimalistas dentro de la tarjeta central
        val padX = mainTop.x + 14.dp.toPx()
        val lineW = mainW - 28.dp.toPx()
        drawRoundRect(
            color = colorAcento.copy(alpha = 0.85f),
            topLeft = Offset(padX, mainTop.y + 18.dp.toPx()),
            size = Size(lineW * 0.42f, 5.dp.toPx()),
            cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
        )
        drawRoundRect(
            color = colorLinea.copy(alpha = 0.38f),
            topLeft = Offset(padX, mainTop.y + 34.dp.toPx()),
            size = Size(lineW * 0.9f, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        drawRoundRect(
            color = colorLinea.copy(alpha = 0.24f),
            topLeft = Offset(padX, mainTop.y + 44.dp.toPx()),
            size = Size(lineW * 0.68f, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )

        // Cápsula inferior en la tarjeta central
        drawRoundRect(
            color = colorAcento.copy(alpha = 0.22f),
            topLeft = Offset(padX, mainTop.y + mainH - 26.dp.toPx()),
            size = Size(lineW, 12.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
    }
}
