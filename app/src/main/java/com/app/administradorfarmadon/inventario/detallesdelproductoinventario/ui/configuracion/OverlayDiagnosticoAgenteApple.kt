package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalisisGeminiProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PerfilAdaptativoProducto
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Experiencia inmersiva a pantalla completa estilo Apple Intelligence (2026)
 * cuando la persona toca el Agente Inteligente en Ajustes.
 *
 * Muestra un aura luminosa animada en los bordes de la pantalla, un orbe orbital GPU
 * y el progreso en vivo del diagnóstico sobre rotación EWMA, lotes FEFO y Gemini Flash.
 */
@Composable
internal fun OverlayDiagnosticoAgenteApple(
    visible: Boolean,
    nombreProducto: String,
    unidad: String,
    stockMinimoActual: Double,
    diasVencimientoActual: Int,
    perfilLocal: PerfilAdaptativoProducto?,
    analisisGemini: AnalisisGeminiProducto?,
    analizando: Boolean,
    errorGemini: String?,
    isGuardando: Boolean,
    onCerrar: () -> Unit,
    onReanalizar: () -> Unit,
    onAplicarRecomendacion: (AnalisisGeminiProducto) -> Unit
) {
    if (!visible) return

    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val infinito = rememberInfiniteTransition(label = "diagnostico_fullscreen")
        val rotacionAurora by infinito.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (analizando) 3200 else 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aurora"
        )
        val pulsoOrbe by infinito.animateFloat(
            initialValue = if (analizando) 0.90f else 0.96f,
            targetValue = if (analizando) 1.12f else 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (analizando) 900 else 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orbe"
        )
        val ondaRadar by infinito.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radar"
        )

        var pasoVisual by remember(visible, analizando) { mutableIntStateOf(if (analizando) 0 else 4) }
        LaunchedEffect(visible, analizando) {
            if (analizando) {
                pasoVisual = 1
                delay(420)
                pasoVisual = 2
                delay(420)
                pasoVisual = 3
                delay(420)
                pasoVisual = 4
            } else {
                pasoVisual = 4
            }
        }

        val saludAnimada = remember { Animatable(0f) }
        val objetivoSalud = (perfilLocal?.indiceSalud ?: 85).toFloat()
        LaunchedEffect(analizando, objetivoSalud) {
            if (!analizando) {
                saludAnimada.animateTo(
                    targetValue = objetivoSalud,
                    animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
                )
            }
        }

        val cAzul = EstiloApple.acento
        val cVioleta = Color(0xFF8B5CF6)
        val cCian = Color(0xFF06B6D4)
        val cVerde = EstiloApple.verde

        val unidadSingular = unidad.trim().ifBlank { "Unidad" }.lowercase()
        val unidadPlural = FormatoCantidadInventario.pluralizarUnidad(unidadSingular).lowercase()

        val hayCambioPropuesto = analisisGemini != null && (
            abs(analisisGemini.stockMinimoSugerido - stockMinimoActual) > 0.001 ||
                analisisGemini.diasAlertaSugeridos != diasVencimientoActual
            )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCerrar
                ),
            contentAlignment = Alignment.Center
        ) {
            // Aura luminosa alineada a los bordes de la pantalla (sin líneas diagonales)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val fase = Math.toRadians(rotacionAurora.toDouble())
                val dx = (kotlin.math.cos(fase) * size.width * 0.35).toFloat()
                val dy = (kotlin.math.sin(fase) * size.height * 0.35).toFloat()
                val brushBorde = Brush.linearGradient(
                    colors = listOf(cAzul.copy(alpha = 0.75f), cVioleta.copy(alpha = 0.68f), cCian.copy(alpha = 0.65f), cVerde.copy(alpha = 0.55f)),
                    start = Offset(center.x - dx, center.y - dy),
                    end = Offset(center.x + dx, center.y + dy)
                )
                drawRoundRect(
                    brush = brushBorde,
                    topLeft = Offset(8.dp.toPx(), 8.dp.toPx()),
                    size = Size(size.width - 16.dp.toPx(), size.height - 16.dp.toPx()),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                    style = Stroke(width = if (analizando) 8.dp.toPx() else 4.dp.toPx())
                )
            }

            // Tarjeta central flotante
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(260)) + scaleIn(initialScale = 0.94f, animationSpec = tween(280)),
                exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f)
            ) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // Barra superior con botón cerrar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (analizando) cAzul else cVerde)
                                )
                                Text(
                                    text = if (analizando) "DIAGNÓSTICO EN VIVO" else "DIAGNÓSTICO COMPLETADO",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = FDColors.TextSecondary
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .clickable { onCerrar() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cerrar",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Orbe central animado + Medidor de salud
                        Box(
                            modifier = Modifier.size(132.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val c = center
                                // Onda expansiva radar cuando analiza
                                if (analizando) {
                                    drawCircle(
                                        color = cAzul.copy(alpha = (1f - ondaRadar) * 0.35f),
                                        radius = (size.minDimension * 0.28f) + (ondaRadar * size.minDimension * 0.22f),
                                        center = c,
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }

                                // Anillo orbital rotatorio
                                rotate(rotacionAurora, pivot = c) {
                                    drawArc(
                                        brush = Brush.sweepGradient(
                                            listOf(cAzul, cVioleta, cCian, Color.Transparent, cAzul)
                                        ),
                                        startAngle = 0f,
                                        sweepAngle = 290f,
                                        useCenter = false,
                                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                                        topLeft = Offset(10.dp.toPx(), 10.dp.toPx()),
                                        size = Size(size.width - 20.dp.toPx(), size.height - 20.dp.toPx())
                                    )
                                }

                                // Anillo de salud cuando terminó
                                if (!analizando && perfilLocal != null) {
                                    val colorSalud = when {
                                        perfilLocal.indiceSalud >= 80 -> cVerde
                                        perfilLocal.indiceSalud >= 55 -> EstiloApple.ambar
                                        else -> EstiloApple.rojo
                                    }
                                    drawArc(
                                        color = colorSalud,
                                        startAngle = -90f,
                                        sweepAngle = 360f * (saludAnimada.value / 100f),
                                        useCenter = false,
                                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                                        topLeft = Offset(20.dp.toPx(), 20.dp.toPx()),
                                        size = Size(size.width - 40.dp.toPx(), size.height - 40.dp.toPx())
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .graphicsLayer {
                                        scaleX = pulsoOrbe
                                        scaleY = pulsoOrbe
                                    }
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(cAzul, cVioleta))),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!analizando && perfilLocal != null) {
                                    Text(
                                        text = "${saludAnimada.value.toInt()}",
                                        style = EstiloApple.tituloSeccion.copy(
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }

                        // Nombre del producto + Diagnóstico
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = nombreProducto,
                                style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = when {
                                    analizando -> "Analizando tu producto con Gemini Flash…"
                                    analisisGemini != null -> analisisGemini.diagnosticoHumano
                                    errorGemini != null -> perfilLocal?.resumenEjecutivo ?: errorGemini
                                    else -> perfilLocal?.resumenEjecutivo ?: "Listo para revisar"
                                },
                                style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                color = FDColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            if (!analizando) {
                                Text(
                                    text = analisisGemini?.razonamientoDatos ?: (errorGemini ?: ""),
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                    color = FDColors.TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Etapas de análisis en vivo
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(EstiloApple.fondoPista)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilaEtapaDiagnostico(
                                titulo = "Ritmo de ventas y riesgo de quiebre",
                                completada = pasoVisual >= 1,
                                detalle = perfilLocal?.let {
                                    val alMes = kotlin.math.round(it.velocidadAdaptativaDiaria * 30.0).toInt()
                                    val nivelProteccion = when {
                                        it.riesgoQuiebre >= 0.7 -> "Agotado / crítico"
                                        it.riesgoQuiebre >= 0.3 -> "Protección alta"
                                        else -> "Cobertura normal"
                                    }
                                    if (alMes > 0) "~$alMes/mes · $nivelProteccion" else nivelProteccion
                                }
                            )
                            FilaEtapaDiagnostico(
                                titulo = "Revisión de lotes próximos a vencer",
                                completada = pasoVisual >= 2,
                                detalle = if ((perfilLocal?.riesgoVencimiento ?: 0.0) > 0.0) "Riesgo detectado" else "Sin riesgo próximo"
                            )
                            FilaEtapaDiagnostico(
                                titulo = "Ajustes, mermas y stock detenido",
                                completada = pasoVisual >= 3,
                                detalle = if ((perfilLocal?.riesgoInmovilizado ?: 0.0) >= 0.7) "Stock detenido" else "Flujo normal"
                            )
                            FilaEtapaDiagnostico(
                                titulo = "Criterio inteligente Gemini Flash",
                                completada = !analizando && (analisisGemini != null || errorGemini != null),
                                detalle = if (analisisGemini != null) "Listo" else if (errorGemini != null) "Modo local" else null
                            )
                            if (!analizando && analisisGemini != null) {
                                if (analisisGemini.sugerenciaUbicacion.isNotBlank()) {
                                    FilaEtapaDiagnostico(
                                        titulo = "Ubicación en botica",
                                        completada = true,
                                        detalle = analisisGemini.sugerenciaUbicacion
                                    )
                                }
                                if (analisisGemini.sugerenciaMostrador.isNotBlank()) {
                                    FilaEtapaDiagnostico(
                                        titulo = "Visibilidad en mostrador",
                                        completada = true,
                                        detalle = analisisGemini.sugerenciaMostrador
                                    )
                                }
                            }
                        }

                        // Botones de cierre / aplicación
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!analizando) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(EstiloApple.fondoPista)
                                        .border(0.8.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                                        .clickable(enabled = !isGuardando) { onReanalizar() }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Volver a evaluar",
                                        style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
                                        color = FDColors.TextPrimary
                                    )
                                }
                            }

                            if (hayCambioPropuesto && analisisGemini != null && !analizando) {
                                val cambiaMinimo = abs(analisisGemini.stockMinimoSugerido - stockMinimoActual) > 0.001
                                val cambiaDias = analisisGemini.diasAlertaSugeridos != diasVencimientoActual
                                val minTxt = formatearCantidadOverlay(
                                    analisisGemini.stockMinimoSugerido,
                                    unidadSingular,
                                    unidadPlural
                                )
                                val partesAplicar = listOfNotNull(
                                    if (cambiaMinimo) minTxt else null,
                                    if (cambiaDias) "${analisisGemini.diasAlertaSugeridos} d" else null
                                ).joinToString(" · ")
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(cAzul)
                                        .clickable(enabled = !isGuardando) {
                                            onAplicarRecomendacion(analisisGemini)
                                            onCerrar()
                                        }
                                        .padding(horizontal = 18.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Aplicar ($partesAplicar)",
                                        style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(cAzul)
                                        .clickable { onCerrar() }
                                        .padding(horizontal = 20.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = if (analizando) "Seguir en segundo plano" else "Entendido",
                                        style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaEtapaDiagnostico(
    titulo: String,
    completada: Boolean,
    detalle: String?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (completada) EstiloApple.verde else FDColors.TextTertiary.copy(alpha = 0.4f),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = titulo,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = if (completada) FDColors.TextPrimary else FDColors.TextTertiary,
            modifier = Modifier.weight(1f)
        )
        if (!detalle.isNullOrBlank() && completada) {
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                color = FDColors.TextSecondary
            )
        }
    }
}

private fun formatearCantidadOverlay(valor: Double, singular: String, plural: String): String {
    val n = kotlin.math.round(valor).toInt()
    val u = if (n == 1) singular else plural
    return "$n $u"
}
