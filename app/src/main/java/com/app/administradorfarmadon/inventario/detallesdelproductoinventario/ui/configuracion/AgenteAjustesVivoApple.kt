package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalisisGeminiProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PerfilAdaptativoProducto
import kotlin.math.abs
import kotlin.math.sin

/**
 * Doctor de Inventario en Vivo (2026): diseño editorial abierto sin caja/card Android.
 *
 * Vive directamente sobre el lienzo con pulso vivo (orbe + onda clínica animada)
 * y al tocarlo despliega el diagnóstico inmersivo donde Gemini decide y ajusta.
 */
@Composable
internal fun AgenteAjustesVivoApple(
    unidad: String,
    stockMinimoActual: Double,
    diasVencimientoActual: Int,
    perfilLocal: PerfilAdaptativoProducto?,
    analisisGemini: AnalisisGeminiProducto?,
    analizando: Boolean,
    aplicandoAjuste: Boolean = false,
    errorGemini: String?,
    isGuardando: Boolean,
    onAbrirDiagnostico: () -> Unit,
    onAplicarRecomendacion: (AnalisisGeminiProducto) -> Unit,
    modifier: Modifier = Modifier
) {
    val transicion = rememberInfiniteTransition(label = "doctor_vivo")
    val pulso by transicion.animateFloat(
        initialValue = if (analizando) 0.90f else 0.96f,
        targetValue = if (analizando) 1.12f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (analizando) 750 else 1900,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "doctor_pulso"
    )
    val faseOnda by transicion.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (analizando) 1100 else 2600,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "doctor_onda"
    )

    val cAzul = EstiloApple.acento
    val cVioleta = Color(0xFF8B5CF6)
    val cSalud = when {
        perfilLocal == null -> cAzul
        perfilLocal.indiceSalud >= 80 -> EstiloApple.verde
        perfilLocal.indiceSalud >= 55 -> EstiloApple.ambar
        else -> EstiloApple.rojo
    }

    val unidadSingular = unidad.trim().ifBlank { "Unidad" }.lowercase()
    val unidadPlural = FormatoCantidadInventario.pluralizarUnidad(unidadSingular).lowercase()
    val hayCambioPropuesto = analisisGemini != null && (
        abs(analisisGemini.stockMinimoSugerido - stockMinimoActual) > 0.001 ||
            analisisGemini.diasAlertaSugeridos != diasVencimientoActual
        )
    val todoSano = !analizando &&
        !hayCambioPropuesto &&
        (analisisGemini?.sugerenciaUbicacion.isNullOrBlank()) &&
        (analisisGemini?.sugerenciaMostrador.isNullOrBlank())
    val configuracionLista = !analizando && !hayCambioPropuesto && analisisGemini != null

    val estadoTexto = when {
        analizando -> "Revisando"
        hayCambioPropuesto -> "Ajuste sugerido"
        configuracionLista && !todoSano -> "Falta asignar anaquel"
        configuracionLista -> "Todo en orden"
        else -> null
    }
    val colorEstado = when {
        analizando -> cAzul
        hayCambioPropuesto -> EstiloApple.ambar
        configuracionLista && !todoSano -> EstiloApple.ambar
        configuracionLista -> EstiloApple.verde
        else -> cSalud
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onAbrirDiagnostico
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Orbe vivo del Doctor (sin contenedor cuadrado)
            Box(
                modifier = Modifier.size(52.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .graphicsLayer {
                            scaleX = pulso
                            scaleY = pulso
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    cVioleta.copy(alpha = 0.34f),
                                    cAzul.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(cAzul, cVioleta))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Doctor de inventario",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Diagnóstico editorial abierto
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colorEstado)
                    )
                    Text(
                        text = if (analizando) "Doctor de inventario · revisando" else "Doctor de inventario · Gemini Flash",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        ),
                        color = FDColors.TextSecondary,
                        maxLines = 1
                    )
                    if (estadoTexto != null) {
                        Text(
                            text = "· $estadoTexto",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colorEstado,
                            maxLines = 1
                        )
                    }
                }

                AnimatedContent(
                    targetState = Triple(analizando, analisisGemini, errorGemini),
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "doctor_diagnostico"
                ) { (cargando, ia, err) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val titular = when {
                            cargando -> "Revisando rotación, lotes FEFO y movimientos…"
                            ia != null -> ia.diagnosticoHumano
                            else -> perfilLocal?.resumenEjecutivo ?: "Toca para iniciar revisión inteligente"
                        }
                        val subtitulo = when {
                            cargando -> "El doctor ajustará lo necesario al terminar."
                            ia != null -> ia.razonamientoDatos
                            err != null -> err
                            else -> "Toca aquí para abrir el diagnóstico en vivo."
                        }
                        Text(
                            text = titular,
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitulo,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Onda de pulso clínica en vivo + Acción limpia
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .width(82.dp)
                        .height(20.dp)
                ) {
                    val path = Path()
                    val midY = size.height / 2f
                    val pasos = 28
                    for (i in 0..pasos) {
                        val t = i.toFloat() / pasos
                        val x = t * size.width
                        val env = sin(t * Math.PI).toFloat()
                        val amp = if (analizando) 8.dp.toPx() else 4.5.dp.toPx()
                        val y = midY + sin((t * 10f) - faseOnda) * amp * env
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(listOf(cAzul.copy(alpha = 0.35f), cVioleta, cSalud)),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                if (hayCambioPropuesto && analisisGemini != null && !analizando) {
                    val cambiaMinimo = abs(analisisGemini.stockMinimoSugerido - stockMinimoActual) > 0.001
                    val cambiaDias = analisisGemini.diasAlertaSugeridos != diasVencimientoActual
                    val minTxt = formatearCantidadAgente(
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
                            .clickable(enabled = !isGuardando) { onAplicarRecomendacion(analisisGemini) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Aplicar ($partesAplicar)",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                } else if (analizando) {
                    Text(
                        text = "Revisando…",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        color = cAzul,
                        maxLines = 1
                    )
                }
            }
        }

        // Línea luminosa (cuando aplica ajuste emite pulso de energía hacia las tarjetas)
        val grosorLinea = if (aplicandoAjuste) 3.dp else 1.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(grosorLinea)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            cAzul.copy(alpha = if (aplicandoAjuste) 0.90f else 0.35f),
                            cVioleta.copy(alpha = if (aplicandoAjuste) 0.85f else 0.30f),
                            if (aplicandoAjuste) EstiloApple.verde.copy(alpha = 0.85f) else Color.Transparent,
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

/**
 * Envuelve cualquier tarjeta de Ajustes para iluminarla y mostrar un pulpo animado
 * con herramienta trabajando únicamente cuando el Doctor IA está editando esa tarjeta.
 */
@Composable
internal fun MarcoCardTrabajandoDoctorApple(
    trabajando: Boolean,
    modifier: Modifier = Modifier,
    contenido: @Composable () -> Unit
) {
    if (!trabajando) {
        Box(modifier = modifier) { contenido() }
        return
    }

    val inf = rememberInfiniteTransition(label = "pulpo_card")
    val faseTentaculos by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tentaculos"
    )
    val giroHerramienta by inf.animateFloat(
        initialValue = -16f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 380, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "herramienta"
    )

    val cAcento = EstiloApple.acento
    val cVioleta = Color(0xFF8B5CF6)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = 2.dp,
                brush = Brush.linearGradient(listOf(cAcento, cVioleta, EstiloApple.verde)),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        contenido()

        AnimatedVisibility(
            visible = true,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(cAcento)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Pulpo animado dibujado en Canvas
                Canvas(modifier = Modifier.size(20.dp)) {
                    val cx = size.width * 0.45f
                    val cy = size.height * 0.42f
                    val r = size.minDimension * 0.25f
                    drawCircle(color = Color.White, radius = r, center = Offset(cx, cy))
                    // 4 tentáculos ondulando
                    val offsets = listOf(-0.26f, -0.09f, 0.09f, 0.26f)
                    offsets.forEachIndexed { idx, ox ->
                        val startX = cx + size.width * ox
                        val startY = cy + r * 0.65f
                        val wave = sin(faseTentaculos + idx * 1.1f) * 2.4.dp.toPx()
                        drawLine(
                            color = Color.White,
                            start = Offset(startX, startY),
                            end = Offset(startX + wave, size.height * 0.92f),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.Build,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(13.dp)
                        .graphicsLayer { rotationZ = giroHerramienta }
                )
                Text(
                    text = "Ajustando…",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}

private fun formatearCantidadAgente(valor: Double, singular: String, plural: String): String {
    val n = kotlin.math.round(valor).toInt()
    val u = if (n == 1) singular else plural
    return "$n $u"
}
