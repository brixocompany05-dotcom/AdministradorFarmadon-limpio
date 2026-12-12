package com.app.administradorfarmadon.sesion.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pantalla completa de transición entre sedes (R31 · R32).
 *
 * Reemplaza el aviso flotante por una experiencia vivida: fondo profundo,
 * burbujas que ascienden, el sello Viora y el nombre de la sede destino.
 * Mientras está visible, la sede nueva empieza a cargar por detrás; así la
 * persona no ve el salto brusco de listas, contadores ni inventario.
 *
 * @param sedeNombre Nombre de la sede a la que se está cambiando.
 * @param esperandoDatos true mientras la sesión o el menú todavía se están
 *   preparando; la animación espera un poco más antes de retirarse.
 * @param onTerminado Se llama una sola vez, después de la salida animada.
 */
@Composable
fun CambioSedeOverlay(
    sedeNombre: String,
    esperandoDatos: Boolean,
    onTerminado: () -> Unit
) {
    val esperando by rememberUpdatedState(esperandoDatos)
    var saliendo by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val inicio = System.currentTimeMillis()
        // Breve pausa para que la transición sea limpia y ágil sin hacer esperar de más.
        delay(650)
        while (esperando && System.currentTimeMillis() - inicio < 4_500) {
            delay(100)
        }
        delay(200)
        saliendo = true
    }

    LaunchedEffect(saliendo) {
        if (saliendo) {
            delay(280)
            onTerminado()
        }
    }

    BackHandler(enabled = true) { /* La transición es breve: no se interrumpe a medias. */ }

    AnimatedVisibility(
        visible = !saliendo,
        enter = androidx.compose.animation.EnterTransition.None,
        exit = fadeOut(tween(260)) + scaleOut(tween(260), targetScale = 1.01f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(100f)
                .semantics {
                    contentDescription = "Cambiando a la sede $sedeNombre"
                }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF06080E),
                            Color(0xFF0A1020),
                            Color(0xFF070A12)
                        )
                    )
                )
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            BurbujasViora()

            // Luz ambiental detrás del sello.
            Box(
                modifier = Modifier
                    .size(360.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF0A84FF).copy(alpha = 0.16f),
                                Color(0xFF7C5CFF).copy(alpha = 0.06f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                SelloViora()
                Spacer(Modifier.height(26.dp))
                Text(
                    text = "CAMBIANDO A LA SEDE",
                    color = Color.White.copy(alpha = 0.52f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 3.2.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = sedeNombre,
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Preparando inventario, caja y catálogo…",
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(34.dp))
                PuntosDeEspera()
            }
        }
    }
}

/**
 * Sello Viora: una «V» de trazo fino dentro de una cápsula de vidrio.
 * No usa una imagen externa para no depender de un archivo que puede faltar.
 */
@Composable
private fun SelloViora() {
    val transicion = rememberInfiniteTransition(label = "selloViora")
    val pulso by transicion.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(2_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulsoSelloViora"
    )

    Box(
        modifier = Modifier
            .size(108.dp)
            .graphicsLayer {
                scaleX = pulso
                scaleY = pulso
            }
            .clip(RoundedCornerShape(32.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.18f),
                shape = RoundedCornerShape(32.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(54.dp)) {
            val trazo = 7.dp.toPx()
            val pincel = Brush.linearGradient(
                colors = listOf(Color.White, Color(0xFF64D2FF))
            )
            drawLine(
                brush = pincel,
                start = Offset(size.width * 0.16f, size.height * 0.18f),
                end = Offset(size.width * 0.50f, size.height * 0.84f),
                strokeWidth = trazo,
                cap = StrokeCap.Round
            )
            drawLine(
                brush = pincel,
                start = Offset(size.width * 0.50f, size.height * 0.84f),
                end = Offset(size.width * 0.84f, size.height * 0.18f),
                strokeWidth = trazo,
                cap = StrokeCap.Round
            )
        }
    }

    Spacer(Modifier.height(18.dp))

    Text(
        text = "VIORA",
        color = Color.White,
        fontSize = 25.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 8.sp
    )
}

/** Burbujas suaves que ascienden con deriva lateral, sin recargar la pantalla. */
@Composable
private fun BurbujasViora() {
    val transicion = rememberInfiniteTransition(label = "burbujasViora")
    val tiempo by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tiempoBurbujas"
    )

    val colores = remember {
        listOf(
            Color(0xFF0A84FF),
            Color(0xFF64D2FF),
            Color(0xFF7C5CFF),
            Color.White
        )
    }
    val burbujas = remember {
        List(22) { indice ->
            BurbujaViora(
                x = Random.nextFloat(),
                velocidad = 0.55f + Random.nextFloat() * 0.75f,
                amplitud = 0.015f + Random.nextFloat() * 0.055f,
                radio = 0.025f + Random.nextFloat() * 0.095f,
                alfa = 0.07f + Random.nextFloat() * 0.14f,
                fase = Random.nextFloat(),
                color = colores[indice % colores.size]
            )
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        burbujas.forEach { burbuja ->
            val ciclo = (burbuja.fase + tiempo * burbuja.velocidad) % 1f
            val y = size.height * (1.10f - ciclo * 1.22f)
            val deriva = sin((tiempo * 2f * PI.toFloat() + burbuja.fase * 2f * PI.toFloat()))
            val x = size.width * burbuja.x + deriva * burbuja.amplitud * size.width
            val radio = burbuja.radio * size.minDimension
            val vida = sin((ciclo * PI.toFloat())).coerceAtLeast(0f)
            val alfa = burbuja.alfa * (0.25f + 0.75f * vida)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        burbuja.color.copy(alpha = alfa),
                        burbuja.color.copy(alpha = alfa * 0.35f),
                        Color.Transparent
                    ),
                    center = Offset(x, y),
                    radius = radio
                ),
                radius = radio,
                center = Offset(x, y)
            )
        }
    }
}

/** Tres puntos que respiran en secuencia, sin usar progreso de Material. */
@Composable
private fun PuntosDeEspera() {
    val transicion = rememberInfiniteTransition(label = "puntosEspera")
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        repeat(3) { indice ->
            val alfa by transicion.animateFloat(
                initialValue = 0.22f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 900,
                        delayMillis = indice * 170,
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "puntoEspera$indice"
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = alfa))
            )
        }
    }
}

/**
 * Burbuja inmutable: posición base, velocidad, deriva, tamaño, transparencia y color.
 */
private data class BurbujaViora(
    val x: Float,
    val velocidad: Float,
    val amplitud: Float,
    val radio: Float,
    val alfa: Float,
    val fase: Float,
    val color: Color
)
