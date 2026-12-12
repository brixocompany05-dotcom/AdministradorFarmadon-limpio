package com.app.administradorfarmadon.autenticacion.compartido.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Splash cinematográfico de VIORA (diseñado en Figma y renderizado a 120fps en GPU).
 *
 * - Empieza con el isotipo "V" ya visible para enlazar sin parpadeos con el splash del sistema.
 * - Pre-asigna rutas y pinceles en `remember` para evitar pausas de GC durante el arranque.
 */
@Composable
fun SplashVioraCinematico(
    modifier: Modifier = Modifier,
    iniciarCompletado: Boolean = false
) {
    val valorInicial = if (iniciarCompletado) 1f else 0f
    val haloProgreso = remember(iniciarCompletado) { Animatable(if (iniciarCompletado) 1f else 0.35f) }
    val arcoProgreso = remember(iniciarCompletado) { Animatable(valorInicial) }
    val cruzEscala = remember(iniciarCompletado) { Animatable(valorInicial) }
    val lineaProgreso = remember(iniciarCompletado) { Animatable(valorInicial) }
    val subtituloProgreso = remember(iniciarCompletado) { Animatable(valorInicial) }

    val letras = remember { listOf("V", "I", "O", "R", "A") }
    val letrasAlpha = remember(iniciarCompletado) { letras.map { Animatable(valorInicial) } }
    val letrasDesplazamientoY = remember(iniciarCompletado) {
        letras.mapIndexed { index, _ ->
            Animatable(if (iniciarCompletado) 0f else if (index == 0) 14f else -88f)
        }
    }
    val letrasEscala = remember(iniciarCompletado) {
        letras.mapIndexed { index, _ ->
            Animatable(if (iniciarCompletado) 1f else if (index == 0) 1.18f else 0.94f)
        }
    }

    val pulsoInfinito = rememberInfiniteTransition(label = "haloPulsoViora")
    val pulsoBrillo by pulsoInfinito.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulsoBrillo"
    )

    // Pre-asignación de pinceles y rutas vectoriales (cero allocaciones por frame).
    val fondoBrush = remember {
        Brush.radialGradient(
            colors = listOf(
                Color(0xFF0E1836),
                Color(0xFF070B17),
                Color(0xFF04060D)
            ),
            radius = 1200f
        )
    }
    val haloBrush = remember {
        Brush.radialGradient(
            colors = listOf(
                Color(0x470D6BFF),
                Color(0x140D6BFF),
                Color.Transparent
            )
        )
    }
    val lineaBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFF409CFF),
                Color.Transparent
            )
        )
    }
    val brazoIzq = remember {
        Path().apply {
            moveTo(88f, 136f)
            lineTo(163f, 136f)
            lineTo(254f, 338f)
            lineTo(224f, 408f)
            close()
        }
    }
    val brazoDer = remember {
        Path().apply {
            moveTo(310f, 136f)
            lineTo(385f, 136f)
            lineTo(264f, 408f)
            lineTo(224f, 408f)
            close()
        }
    }
    val prismaAzul = remember {
        Path().apply {
            moveTo(348f, 136f)
            lineTo(385f, 136f)
            lineTo(264f, 408f)
            lineTo(224f, 408f)
            lineTo(254f, 338f)
            lineTo(267f, 367f)
            close()
        }
    }
    val arcoCompleto = remember {
        Path().apply {
            moveTo(270f, 88f)
            cubicTo(355f, 88f, 424f, 156f, 424f, 239f)
        }
    }
    val arcoParcial = remember { Path() }
    val pathMeasure = remember { PathMeasure().apply { setPath(arcoCompleto, false) } }
    val strokeArco = remember { Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round) }

    LaunchedEffect(iniciarCompletado) {
        if (iniciarCompletado) return@LaunchedEffect
        // Breve respiro inicial para que el primer cuadro ya esté estable tras el splash del sistema.
        delay(120L)

        // 1. Halo ambiental suave
        launch {
            haloProgreso.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
            )
        }

        // 2. Trazo orbital y símbolo "+"
        launch {
            arcoProgreso.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
            cruzEscala.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.76f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }

        // 3. Entrada cinematográfica de VIORA: V firme al centro, luego I-O-R-A cayendo del cielo
        launch {
            delay(320L)
            letras.indices.forEach { idx ->
                launch {
                    delay(idx * 145L)
                    launch {
                        letrasAlpha[idx].animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 240, easing = LinearEasing)
                        )
                    }
                    launch {
                        letrasEscala[idx].animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.84f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                    letrasDesplazamientoY[idx].animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.80f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        }

        // 4. Horizonte luminoso + BY BRIXO
        launch {
            delay(1180L)
            lineaProgreso.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(1340L)
            subtituloProgreso.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(fondoBrush),
        contentAlignment = Alignment.Center
    ) {
        // Halo ambiental zafiro
        Canvas(
            modifier = Modifier
                .size(420.dp)
                .graphicsLayer {
                    val escala = (0.78f + 0.22f * haloProgreso.value) * pulsoBrillo
                    scaleX = escala
                    scaleY = escala
                    alpha = haloProgreso.value
                }
        ) {
            drawCircle(brush = haloBrush)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Isotipo vectorial exacto del diseño Figma (siempre visible desde t=0, cero parpadeo)
            Canvas(modifier = Modifier.size(144.dp)) {
                val factor = size.minDimension / 512f
                withTransform({
                    scale(scaleX = factor, scaleY = factor, pivot = Offset.Zero)
                }) {
                    drawPath(path = brazoIzq, color = Color.White)
                    drawPath(path = brazoDer, color = Color.White)
                    drawPath(path = prismaAzul, color = Color(0xFF0057FF))

                    val progresoArco = arcoProgreso.value
                    if (progresoArco > 0.005f) {
                        arcoParcial.reset()
                        pathMeasure.getSegment(0f, pathMeasure.length * progresoArco, arcoParcial, true)
                        drawPath(
                            path = arcoParcial,
                            color = Color(0xFF1A6BFF),
                            style = strokeArco
                        )
                    }

                    val sCruz = cruzEscala.value
                    if (sCruz > 0.01f) {
                        withTransform({
                            scale(scaleX = sCruz, scaleY = sCruz, pivot = Offset(424f, 272f))
                        }) {
                            drawLine(
                                color = Color(0xFF1A6BFF),
                                start = Offset(424f, 258f),
                                end = Offset(424f, 286f),
                                strokeWidth = 9f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = Color(0xFF1A6BFF),
                                start = Offset(410f, 272f),
                                end = Offset(438f, 272f),
                                strokeWidth = 9f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Wordmark VIORA con entrada cinematográfica letra por letra
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                letras.forEachIndexed { idx, letra ->
                    Text(
                        text = letra,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF5F8FF),
                        modifier = Modifier.graphicsLayer {
                            alpha = letrasAlpha[idx].value
                            translationY = letrasDesplazamientoY[idx].value.dp.toPx()
                            scaleX = letrasEscala[idx].value
                            scaleY = letrasEscala[idx].value
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Horizonte luminoso
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .graphicsLayer {
                        scaleX = lineaProgreso.value
                        alpha = lineaProgreso.value
                    }
                    .background(lineaBrush)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Firma BY BRIXO
            Text(
                text = "BY BRIXO",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 7.sp,
                color = Color(0xFFAEC2E6).copy(alpha = 0.80f),
                modifier = Modifier.graphicsLayer {
                    alpha = subtituloProgreso.value
                    translationY = (1f - subtituloProgreso.value) * 10.dp.toPx()
                }
            )
        }
    }
}
