package com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.EscenaVisualTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.PasoTutorial
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.Play
import compose.icons.feathericons.RotateCcw
import compose.icons.feathericons.Volume2
import compose.icons.feathericons.VolumeX
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Reproductor visual silencioso, fluido y ligero (R31 / R34):
 * - Cero bloques de texto cambiantes debajo del video: toda la acción se ve dentro de la pantalla real.
 * - Inicia en pausa; arranca con Play dentro del video, permite pausar tocando y finaliza sin bucle infinito.
 * - Frecuencia por hitos clave (~1.0s por latido) para evitar recomposiciones pesadas manteniendo animación fluida en GPU.
 */
@Composable
fun ReproductorTutorialAnimado(
    tutorialId: String,
    escena: EscenaVisualTutorial,
    pasos: List<PasoTutorial>,
    modifier: Modifier = Modifier
) {
    if (pasos.isEmpty()) return

    var pasoActual by remember(tutorialId) { mutableIntStateOf(0) }
    var reproduciendo by remember(tutorialId) { mutableStateOf(false) }
    var finalizado by remember(tutorialId) { mutableStateOf(false) }
    var fasePaso by remember(tutorialId) { mutableIntStateOf(0) }
    var toqueActivado by remember(tutorialId) { mutableStateOf(false) }

    var volumen by remember { mutableFloatStateOf(0.45f) }
    var silenciado by remember { mutableStateOf(false) }

    val audioScope = rememberCoroutineScope()
    val musicaPlayer = remember { MusicaSuaveTutorialPlayer() }

    LaunchedEffect(tutorialId, reproduciendo) {
        if (reproduciendo) {
            musicaPlayer.iniciar(audioScope, volumen = volumen, mute = silenciado)
        } else {
            musicaPlayer.detener()
        }
    }

    LaunchedEffect(volumen, silenciado) {
        musicaPlayer.aplicarVolumen(volumen, silenciado)
    }

    DisposableEffect(Unit) {
        onDispose {
            musicaPlayer.detener()
        }
    }

    // 4 hitos por paso (~3.4 s por paso): reduce 90% las recomposiciones sin perder detalle en pantalla
    LaunchedEffect(tutorialId, pasoActual, reproduciendo) {
        if (!reproduciendo) {
            toqueActivado = finalizado
            fasePaso = if (finalizado) 4 else 3
            return@LaunchedEffect
        }
        toqueActivado = false
        fasePaso = 0
        for (hito in 1..4) {
            delay(850)
            fasePaso = hito
            if (hito == 2) toqueActivado = true
        }
        if (pasoActual < pasos.lastIndex) {
            pasoActual += 1
        } else {
            reproduciendo = false
            finalizado = true
        }
    }

    val progresoCuantizado = when {
        finalizado -> 1f
        !reproduciendo -> 0.78f
        else -> (fasePaso / 4f).coerceIn(0f, 1f)
    }

    fun alternarVideo() {
        when {
            reproduciendo -> {
                reproduciendo = false
            }
            finalizado -> {
                pasoActual = 0
                finalizado = false
                fasePaso = 0
                reproduciendo = true
            }
            else -> {
                reproduciendo = true
            }
        }
    }

    val objetivos = remember(escena) { objetivosPunteroPara(escena) }
    val objetivoActual = objetivos.getOrElse(pasoActual) { ObjetivoPuntero(0.5f, 0.5f) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cabecera mínima: puntos discretos arriba a la izquierda + control de volumen a la derecha
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(start = 2.dp)
            ) {
                pasos.forEachIndexed { idx, _ ->
                    val activo = idx == pasoActual
                    Box(
                        modifier = Modifier
                            .size(width = if (activo) 20.dp else 7.dp, height = 7.dp)
                            .clip(CircleShape)
                            .background(
                                if (activo) EstiloApple.textoTitulo else EstiloApple.textoMuted.copy(alpha = 0.45f)
                            )
                    )
                }
            }

            ControlVolumenApplePill(
                volumen = volumen,
                silenciado = silenciado,
                onToggleMute = { silenciado = !silenciado },
                onVolumenCambio = { nuevo ->
                    volumen = nuevo.coerceIn(0f, 1f)
                    if (volumen > 0f && silenciado) silenciado = false
                    if (volumen == 0f) silenciado = true
                }
            )
        }

        // Lienzo único limpio y amplio de la pantalla real sin texto distractor debajo
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(478.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(EstiloApple.fondoAgrupado)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { alternarVideo() }
        ) {
            val density = LocalDensity.current
            val stageWidthPx = with(density) { maxWidth.toPx() }
            val stageHeightPx = with(density) { maxHeight.toPx() }

            PantallaDemoMiniatura(
                escena = escena,
                pasoActual = pasoActual,
                toqueActivado = toqueActivado,
                progresoPaso = progresoCuantizado
            )

            val animX by animateFloatAsState(
                targetValue = objetivoActual.x,
                animationSpec = tween(520, easing = FastOutSlowInEasing),
                label = "pointerX"
            )
            val animY by animateFloatAsState(
                targetValue = objetivoActual.y,
                animationSpec = tween(520, easing = FastOutSlowInEasing),
                label = "pointerY"
            )

            PunteroTapSolo(
                xPx = (stageWidthPx * animX).roundToInt(),
                yPx = (stageHeightPx * animY).roundToInt(),
                toqueActivado = toqueActivado,
                animarPulso = reproduciendo
            )

            // Controles Play / Continuar / Ver de nuevo únicamente dentro del mismo video
            Box(modifier = Modifier.align(Alignment.Center)) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !reproduciendo,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(150))
                ) {
                    Surface(
                        onClick = { alternarVideo() },
                        shape = CircleShape,
                        color = Color(0xCC111216),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        shadowElevation = 10.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = if (finalizado) 20.dp else 18.dp,
                                vertical = 13.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (finalizado) FeatherIcons.RotateCcw else FeatherIcons.Play,
                                contentDescription = if (finalizado) "Ver de nuevo" else "Reproducir tutorial",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (finalizado) "Ver de nuevo" else if (pasoActual > 0) "Continuar" else "Reproducir",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Únicamente la línea fina de avance total animada de forma aislada
        BarraProgresoTutorial(
            pasoActual = pasoActual,
            totalPasos = pasos.size,
            reproduciendo = reproduciendo,
            finalizado = finalizado
        )
    }
}

@Composable
private fun BarraProgresoTutorial(
    pasoActual: Int,
    totalPasos: Int,
    reproduciendo: Boolean,
    finalizado: Boolean
) {
    val objetivo = when {
        finalizado -> 1f
        !reproduciendo && pasoActual == 0 -> 0.02f
        !reproduciendo -> (pasoActual.toFloat() / totalPasos.toFloat()).coerceIn(0.02f, 1f)
        else -> ((pasoActual + 1).toFloat() / totalPasos.toFloat()).coerceIn(0.02f, 1f)
    }
    val anchoAnimado by animateFloatAsState(
        targetValue = objetivo,
        animationSpec = tween(
            durationMillis = if (reproduciendo) 3300 else 220,
            easing = LinearEasing
        ),
        label = "progresoTutorial"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(EstiloApple.fondoPista)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(anchoAnimado)
                .clip(CircleShape)
                .background(EstiloApple.textoTitulo.copy(alpha = 0.72f))
        )
    }
}

/**
 * Selector Apple de volumen: presionar el altavoz silencia/activa y deslizar la barra
 * sube o baja la música suave en tiempo real.
 */
@Composable
private fun ControlVolumenApplePill(
    volumen: Float,
    silenciado: Boolean,
    onToggleMute: () -> Unit,
    onVolumenCambio: (Float) -> Unit
) {
    val nivelVisual = if (silenciado) 0f else volumen.coerceIn(0f, 1f)

    Surface(
        shape = CircleShape,
        color = EstiloApple.fondoPista
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable { onToggleMute() }
                    .semantics { contentDescription = if (silenciado) "Activar sonido" else "Silenciar música" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (silenciado || volumen == 0f) FeatherIcons.VolumeX else FeatherIcons.Volume2,
                    contentDescription = if (silenciado) "Silenciado" else "Volumen",
                    tint = if (silenciado || volumen == 0f) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                    modifier = Modifier.size(14.dp)
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .width(84.dp)
                    .height(20.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onVolumenCambio(frac)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onVolumenCambio(frac)
                        }
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoTarjeta)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(nivelVisual)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (silenciado) EstiloApple.textoMuted else EstiloApple.textoTitulo)
                )
                val desplazamientoX = ((maxWidth - 11.dp) * nivelVisual).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .offset(x = desplazamientoX)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.textoTitulo)
                )
            }
        }
    }
}

@Composable
private fun PunteroTapSolo(
    xPx: Int,
    yPx: Int,
    toqueActivado: Boolean,
    animarPulso: Boolean
) {
    val pulso = if (animarPulso) {
        val inf = rememberInfiniteTransition(label = "tapPulse")
        val animado by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulseRadius"
        )
        animado
    } else {
        0.25f
    }

    val density = LocalDensity.current
    val haloPx = with(density) { 26.dp.roundToPx() }
    val colorOnda = EstiloApple.acento

    Box(
        modifier = Modifier
            .offset { IntOffset(xPx - haloPx, yPx - haloPx) }
            .size(52.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centro = Offset(size.width / 2f, size.height / 2f)
            val radioOnda = 10.dp.toPx() + (14.dp.toPx() * pulso)
            val alphaOnda = (1f - pulso) * if (toqueActivado) 0.55f else 0.35f

            drawCircle(
                color = colorOnda.copy(alpha = alphaOnda),
                radius = radioOnda,
                center = centro
            )
            drawCircle(
                color = colorOnda.copy(alpha = 0.90f),
                radius = 5.5.dp.toPx(),
                center = centro
            )

            val x = centro.x + 1.dp.toPx()
            val y = centro.y + 1.dp.toPx()
            val arrow = Path().apply {
                moveTo(x, y)
                lineTo(x, y + 17.dp.toPx())
                lineTo(x + 4.5.dp.toPx(), y + 13.dp.toPx())
                lineTo(x + 11.5.dp.toPx(), y + 13.5.dp.toPx())
                close()
            }
            drawPath(
                path = arrow,
                color = Color(0xFF1D1D1F),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = arrow,
                color = Color.White
            )
        }
    }
}
