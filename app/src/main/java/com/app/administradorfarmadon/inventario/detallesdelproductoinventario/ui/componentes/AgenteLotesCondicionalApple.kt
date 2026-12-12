package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AccionRecomendadaLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalisisGeminiLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.DiagnosticoLoteReal
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.TipoProblemaLote

private sealed interface EstadoAccionLote {
    data object Propuesta : EstadoAccionLote
    data class Ejecutando(val paso: String) : EstadoAccionLote
    data class Completado(val resumen: String) : EstadoAccionLote
}

/**
 * Asistente inteligente condicional de Lotes (2026 · Apple HIG + M3E):
 * solo aparece cuando hay un lote con problema real y ofrece acciones autónomas
 * en 1 toque (liberar a venta, dar de baja o priorizar salida FEFO).
 */
@Composable
internal fun AgenteLotesCondicionalApple(
    diagnostico: DiagnosticoLoteReal,
    analisisGemini: AnalisisGeminiLote?,
    analizando: Boolean,
    onLiberarLote: ((Result<Unit>) -> Unit) -> Unit,
    onDarDeBaja: ((Result<Unit>) -> Unit) -> Unit,
    onPriorizarLote: ((Result<Unit>) -> Unit) -> Unit,
    onAbrirDetalle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cAzul = EstiloApple.acento
    val cVioleta = Color(0xFF8B5CF6)
    val (etiquetaEstado, colorEstado) = when (diagnostico.tipo) {
        TipoProblemaLote.VENCIDO_CON_STOCK -> "Lote vencido" to EstiloApple.rojo
        TipoProblemaLote.EN_CUARENTENA -> "En cuarentena" to EstiloApple.ambar
        TipoProblemaLote.FEFO_DESALINEADO -> "Mejor orden" to EstiloApple.ambar
        TipoProblemaLote.RIESGO_SOBRANTE_PRONOSTICO -> "Puede sobrar" to EstiloApple.ambar
        TipoProblemaLote.POR_VENCER -> "Próximo a vencer" to EstiloApple.ambar
    }

    var estadoAccion by remember(diagnostico.loteObjetivo.numero, diagnostico.tipo) {
        mutableStateOf<EstadoAccionLote>(EstadoAccionLote.Propuesta)
    }
    var errorAccion by remember(diagnostico.loteObjetivo.numero, diagnostico.tipo) {
        mutableStateOf<String?>(null)
    }

    val ejecutando = estadoAccion is EstadoAccionLote.Ejecutando
    val activo = analizando || ejecutando

    val transicion = rememberInfiniteTransition(label = "agente_lotes")
    val pulso by transicion.animateFloat(
        initialValue = if (activo) 0.90f else 0.96f,
        targetValue = if (activo) 1.12f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (activo) 700 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lotes_pulso"
    )

    val faseOnda by transicion.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (activo) 950 else 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lotes_onda"
    )

    fun ejecutar(paso: String, exito: String, accion: ((Result<Unit>) -> Unit) -> Unit) {
        if (estadoAccion !is EstadoAccionLote.Propuesta) return
        errorAccion = null
        estadoAccion = EstadoAccionLote.Ejecutando(paso)
        accion { res ->
            if (res.isSuccess) {
                estadoAccion = EstadoAccionLote.Completado(exito)
            } else {
                estadoAccion = EstadoAccionLote.Propuesta
                errorAccion = res.exceptionOrNull()?.localizedMessage ?: "No se pudo completar la acción"
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedContent(
            targetState = estadoAccion,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "estado_lote_agente"
        ) { estado ->
            when (estado) {
                is EstadoAccionLote.Ejecutando -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CargaApple(size = 22.dp, strokeWidth = 2.4.dp, color = cAzul)
                        Text(
                            text = estado.paso,
                            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary
                        )
                    }
                }

                is EstadoAccionLote.Completado -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CheckmarkLoteCanvas(color = EstiloApple.verde, size = 28.dp)
                        Text(
                            text = estado.resumen,
                            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is EstadoAccionLote.Propuesta -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .graphicsLayer { scaleX = pulso; scaleY = pulso }
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(colorEstado.copy(alpha = 0.34f), cVioleta.copy(alpha = 0.14f), Color.Transparent)
                                        )
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(cAzul, cVioleta))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(colorEstado)
                                )
                                Text(
                                    text = if (analizando) "Analizando lote" else etiquetaEstado,
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    color = FDColors.TextSecondary,
                                    maxLines = 1
                                )
                            }

                            val titular = when {
                                analizando -> "Analizando situación del lote…"
                                else -> analisisGemini?.titularHumano ?: diagnostico.titularLocal
                            }
                            val sub = errorAccion ?: when {
                                analizando -> "Revisando motivo, vencimiento y origen real."
                                else -> analisisGemini?.explicacionSimple ?: diagnostico.detalleLocal
                            }
                            Text(
                                text = titular,
                                style = EstiloApple.tituloSeccion.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = sub,
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                color = if (errorAccion != null) EstiloApple.rojo else FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Onda fluida viva + acción única solo cuando el agente terminó de analizar
                        Canvas(
                            modifier = Modifier
                                .size(width = 58.dp, height = 18.dp)
                        ) {
                            val path = Path()
                            val midY = size.height / 2f
                            val pasos = 20
                            for (i in 0..pasos) {
                                val t = i.toFloat() / pasos
                                val x = t * size.width
                                val env = kotlin.math.sin(t * Math.PI).toFloat()
                                val amp = if (activo) 7.dp.toPx() else 4.dp.toPx()
                                val y = midY + kotlin.math.sin((t * 10f) - faseOnda) * amp * env
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(
                                path = path,
                                brush = Brush.horizontalGradient(listOf(cAzul.copy(alpha = 0.35f), cVioleta, colorEstado)),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        if (!analizando) {
                            when (diagnostico.accionRecomendada) {
                                AccionRecomendadaLote.LIBERAR_A_VENTA -> BotonAccionLote(
                                    texto = "Liberar a venta",
                                    color = cAzul,
                                    onClick = {
                                        ejecutar(
                                            paso = "Liberando lote para mostrador…",
                                            exito = "Listo · Lote liberado a venta",
                                            accion = onLiberarLote
                                        )
                                    }
                                )

                                AccionRecomendadaLote.DAR_DE_BAJA -> BotonAccionLote(
                                    texto = "Dar de baja",
                                    color = EstiloApple.rojo,
                                    onClick = {
                                        ejecutar(
                                            paso = "Retirando lote del inventario…",
                                            exito = "Listo · Lote dado de baja",
                                            accion = onDarDeBaja
                                        )
                                    }
                                )

                                AccionRecomendadaLote.DEVOLVER_PROVEEDOR -> BotonAccionLote(
                                    texto = "Devolver",
                                    color = cAzul,
                                    onClick = onAbrirDetalle
                                )

                                AccionRecomendadaLote.VENDER_PRIMERO -> BotonAccionLote(
                                    texto = "Vender primero",
                                    color = cAzul,
                                    onClick = {
                                        ejecutar(
                                            paso = "Priorizando salida en caja…",
                                            exito = "Listo · Lote puesto primero en venta",
                                            accion = onPriorizarLote
                                        )
                                    }
                                )

                                AccionRecomendadaLote.ABRIR_DETALLE -> BotonAccionLote(
                                    texto = "Ver detalle",
                                    color = cAzul,
                                    onClick = onAbrirDetalle
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, cAzul.copy(alpha = 0.28f), cVioleta.copy(alpha = 0.22f), Color.Transparent)
                    )
                )
        )
    }
}

@Composable
private fun BotonAccionLote(
    texto: String,
    color: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(50))
            .background(color)
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun CheckmarkLoteCanvas(
    color: Color,
    size: androidx.compose.ui.unit.Dp
) {
    var iniciado by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { iniciado = true }

    val escala by animateFloatAsState(
        targetValue = if (iniciado) 1f else 0.5f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "lote_check_escala"
    )
    val progreso by animateFloatAsState(
        targetValue = if (iniciado) 1f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "lote_check_trazo"
    )

    Canvas(
        modifier = Modifier
            .size(size)
            .graphicsLayer { scaleX = escala; scaleY = escala }
    ) {
        drawCircle(color = color.copy(alpha = 0.14f))
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * progreso,
            useCenter = false,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        val w = this.size.width
        val h = this.size.height
        val p1 = Offset(w * 0.28f, h * 0.52f)
        val p2 = Offset(w * 0.44f, h * 0.67f)
        val p3 = Offset(w * 0.73f, h * 0.36f)
        val path = Path().apply {
            moveTo(p1.x, p1.y)
            if (progreso <= 0.45f) {
                val seg = (progreso / 0.45f).coerceIn(0f, 1f)
                lineTo(p1.x + (p2.x - p1.x) * seg, p1.y + (p2.y - p1.y) * seg)
            } else {
                lineTo(p2.x, p2.y)
                val seg = ((progreso - 0.45f) / 0.55f).coerceIn(0f, 1f)
                lineTo(p2.x + (p3.x - p2.x) * seg, p2.y + (p3.y - p2.y) * seg)
            }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
