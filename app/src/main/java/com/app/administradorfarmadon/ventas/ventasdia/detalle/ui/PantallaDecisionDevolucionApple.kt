package com.app.administradorfarmadon.ventas.ventasdia.detalle.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.ChevronRight
import java.util.Locale

private enum class PasoDecisionDevolucion {
    PRINCIPAL,
    TIPO_CAMBIO
}

/**
 * Pantalla de decisión visual estilo Apple + M3E al tocar "Devolver productos":
 * - Paso 1: "¿Qué hacemos hoy?" (Cambiar por otro | Devolver dinero)
 * - Paso 2 (si elige Cambiar): "¿Por qué producto lo cambiamos?" (Mismo producto | Producto diferente)
 */
@Composable
fun PantallaDecisionDevolucionApple(
    venta: Venta,
    simboloMoneda: String,
    onElegirCambioMismoProducto: () -> Unit,
    onElegirCambioProductoDiferente: () -> Unit,
    onElegirReembolso: () -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pasoActual by remember(venta.id) { mutableStateOf(PasoDecisionDevolucion.PRINCIPAL) }
    val tipoDoc = venta.tipoComprobante.trim().uppercase().ifBlank { "COMPROBANTE" }
    val totalTexto = "$simboloMoneda ${String.format(Locale.US, "%.2f", venta.total)}"

    Surface(
        color = EstiloApple.fondoTarjeta,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = {
                        if (pasoActual == PasoDecisionDevolucion.TIPO_CAMBIO) {
                            pasoActual = PasoDecisionDevolucion.PRINCIPAL
                        } else {
                            onVolver()
                        }
                    },
                    shape = CircleShape,
                    color = EstiloApple.fondoPista,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = FeatherIcons.ArrowLeft,
                            contentDescription = "Volver",
                            modifier = Modifier.size(18.dp),
                            tint = EstiloApple.textoTitulo
                        )
                    }
                }
                Text(
                    text = if (pasoActual == PasoDecisionDevolucion.TIPO_CAMBIO) {
                        "Volver a opciones"
                    } else {
                        "Volver a la boleta"
                    },
                    fontFamily = InterPremium,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = EstiloApple.textoSecundario
                )
            }

            AnimatedContent(
                targetState = pasoActual,
                transitionSpec = {
                    val avanza = targetState == PasoDecisionDevolucion.TIPO_CAMBIO
                    if (avanza) {
                        (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180)))
                            .togetherWith(slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(140)))
                    } else {
                        (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(180)))
                            .togetherWith(slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(140)))
                    }
                },
                label = "transicionPasoDecision",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { paso ->
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (paso == PasoDecisionDevolucion.PRINCIPAL) {
                        Text(
                            text = "¿Qué hacemos hoy?",
                            fontFamily = InterPremium,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoTitulo,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(10.dp))

                        Surface(
                            shape = CircleShape,
                            color = EstiloApple.fondoPista,
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                        ) {
                            Text(
                                text = "$tipoDoc ${venta.numeroCompleto} · $totalTexto",
                                fontFamily = InterPremium,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.textoSecundario,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(Modifier.height(30.dp))

                        Row(
                            modifier = Modifier
                                .widthIn(max = 660.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CartaDecisionVisual(
                                titulo = "Cambiar por otro",
                                etiqueta = "Cambio directo",
                                colorAcento = EstiloApple.acento,
                                onClick = { pasoActual = PasoDecisionDevolucion.TIPO_CAMBIO },
                                modifier = Modifier.weight(1f),
                                ilustracion = { IlustracionCambioProducto(colorAcento = EstiloApple.acento) }
                            )

                            CartaDecisionVisual(
                                titulo = "Devolver dinero",
                                etiqueta = "Reembolso",
                                colorAcento = EstiloApple.verde,
                                onClick = onElegirReembolso,
                                modifier = Modifier.weight(1f),
                                ilustracion = { IlustracionReembolsoDinero(colorAcento = EstiloApple.verde) }
                            )
                        }
                    } else {
                        // Paso 2: Sub-decisión con diseño horizontal distinto al Paso 1
                        Surface(
                            shape = CircleShape,
                            color = EstiloApple.acento.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "Cambiar por otro · $tipoDoc ${venta.numeroCompleto}",
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.acento,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        Text(
                            text = "¿Cómo será el cambio?",
                            fontFamily = InterPremium,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoTitulo,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(24.dp))

                        Column(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            FilaOpcionCambioApple(
                                titulo = "Mismo producto",
                                subtitulo = "Cambio 1 a 1 por otra unidad igual · S/ 0.00 en caja",
                                colorAcento = EstiloApple.acento,
                                onClick = onElegirCambioMismoProducto,
                                ilustracion = { IlustracionMismoProducto(colorAcento = EstiloApple.acento) }
                            )

                            FilaOpcionCambioApple(
                                titulo = "Producto diferente",
                                subtitulo = "Elige otro producto y ajusta la diferencia si aplica",
                                colorAcento = Color(0xFF5856D6),
                                onClick = onElegirCambioProductoDiferente,
                                ilustracion = { IlustracionProductoDiferente(colorAcento = Color(0xFF5856D6)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaOpcionCambioApple(
    titulo: String,
    subtitulo: String,
    colorAcento: Color,
    onClick: () -> Unit,
    ilustracion: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val presionado by interactionSource.collectIsPressedAsState()
    val escala by animateFloatAsState(
        targetValue = if (presionado) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 450f),
        label = "escalaFilaCambio"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(20.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(
            width = if (presionado) 1.5.dp else 0.8.dp,
            color = if (presionado) colorAcento else EstiloApple.bordeTarjeta
        ),
        shadowElevation = if (presionado) 2.dp else 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .graphicsLayer {
                scaleX = escala
                scaleY = escala
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 88.dp, height = 74.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colorAcento.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.graphicsLayer { scaleX = 0.56f; scaleY = 0.56f }) {
                    ilustracion()
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = titulo,
                    fontFamily = InterPremium,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitulo,
                    fontFamily = InterPremium,
                    fontSize = 12.5.sp,
                    color = EstiloApple.textoSecundario,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.ChevronRight,
                    contentDescription = null,
                    tint = colorAcento,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun CartaDecisionVisual(
    titulo: String,
    etiqueta: String,
    colorAcento: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ilustracion: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val presionado by interactionSource.collectIsPressedAsState()
    val escala by animateFloatAsState(
        targetValue = if (presionado) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 450f),
        label = "escalaCartaDecision"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(24.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(
            width = if (presionado) 1.5.dp else 0.8.dp,
            color = if (presionado) colorAcento else EstiloApple.bordeTarjeta
        ),
        shadowElevation = if (presionado) 2.dp else 8.dp,
        modifier = modifier
            .height(256.dp)
            .graphicsLayer {
                scaleX = escala
                scaleY = escala
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colorAcento.copy(alpha = 0.12f),
                                colorAcento.copy(alpha = 0.04f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                ilustracion()
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = titulo,
                    fontFamily = InterPremium,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    shape = CircleShape,
                    color = colorAcento.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = etiqueta,
                        fontFamily = InterPremium,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colorAcento,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun IlustracionCambioProducto(colorAcento: Color) {
    val transicion = rememberInfiniteTransition(label = "animCambio")
    val flotar by transicion.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flotarCambio"
    )
    val giro by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "giroCambio"
    )

    val colorCajaIzq = colorAcento
    val colorCajaDer = Color(0xFF5856D6)

    Canvas(modifier = Modifier.size(width = 164.dp, height = 104.dp)) {
        val w = size.width
        val h = size.height
        val desp = flotar * 3.dp.toPx()

        val boxW = 46.dp.toPx()
        val boxH = 54.dp.toPx()
        val leftX = w * 0.14f
        val leftY = (h - boxH) / 2f + desp
        drawRoundRect(
            color = colorCajaIzq.copy(alpha = 0.22f),
            topLeft = Offset(leftX, leftY),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(12.dp.toPx())
        )
        drawRoundRect(
            color = colorCajaIzq,
            topLeft = Offset(leftX, leftY),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
        drawRoundRect(
            color = colorCajaIzq.copy(alpha = 0.55f),
            topLeft = Offset(leftX + 10.dp.toPx(), leftY + 16.dp.toPx()),
            size = Size(boxW - 20.dp.toPx(), 6.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx())
        )

        val rightX = w * 0.86f - boxW
        val rightY = (h - boxH) / 2f - desp
        drawRoundRect(
            color = colorCajaDer.copy(alpha = 0.22f),
            topLeft = Offset(rightX, rightY),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(12.dp.toPx())
        )
        drawRoundRect(
            color = colorCajaDer,
            topLeft = Offset(rightX, rightY),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
        drawRoundRect(
            color = colorCajaDer.copy(alpha = 0.55f),
            topLeft = Offset(rightX + 10.dp.toPx(), rightY + 16.dp.toPx()),
            size = Size(boxW - 20.dp.toPx(), 6.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx())
        )

        val cx = w / 2f
        val cy = h / 2f
        val radio = 18.dp.toPx()
        drawCircle(
            color = Color.White,
            radius = radio,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = colorAcento.copy(alpha = 0.35f),
            radius = radio,
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx())
        )

        rotate(degrees = giro, pivot = Offset(cx, cy)) {
            val arcR = 9.dp.toPx()
            drawArc(
                color = colorAcento,
                startAngle = 20f,
                sweepAngle = 135f,
                useCenter = false,
                topLeft = Offset(cx - arcR, cy - arcR),
                size = Size(arcR * 2, arcR * 2),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = colorCajaDer,
                startAngle = 200f,
                sweepAngle = 135f,
                useCenter = false,
                topLeft = Offset(cx - arcR, cy - arcR),
                size = Size(arcR * 2, arcR * 2),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun IlustracionReembolsoDinero(colorAcento: Color) {
    val transicion = rememberInfiniteTransition(label = "animReembolso")
    val flotar by transicion.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flotarMoneda"
    )
    val brillo by transicion.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "brilloMoneda"
    )

    val colorMoneda = Color(0xFFFFB800)

    Canvas(modifier = Modifier.size(width = 164.dp, height = 104.dp)) {
        val w = size.width
        val h = size.height
        val desp = flotar * 4.dp.toPx()

        val ticketW = 54.dp.toPx()
        val ticketH = 66.dp.toPx()
        val tx = w * 0.20f
        val ty = (h - ticketH) / 2f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(tx, ty),
            size = Size(ticketW, ticketH),
            cornerRadius = CornerRadius(10.dp.toPx())
        )
        drawRoundRect(
            color = colorAcento.copy(alpha = 0.5f),
            topLeft = Offset(tx, ty),
            size = Size(ticketW, ticketH),
            cornerRadius = CornerRadius(10.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx())
        )
        repeat(3) { idx ->
            val ly = ty + 16.dp.toPx() + idx * 12.dp.toPx()
            val lw = if (idx == 2) ticketW * 0.45f else ticketW * 0.65f
            drawLine(
                color = colorAcento.copy(alpha = 0.45f),
                start = Offset(tx + 10.dp.toPx(), ly),
                end = Offset(tx + 10.dp.toPx() + lw, ly),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val mx = w * 0.68f
        val my = h * 0.48f + desp
        val radioMoneda = 22.dp.toPx()
        drawCircle(
            color = colorMoneda.copy(alpha = 0.22f * brillo),
            radius = radioMoneda + 6.dp.toPx(),
            center = Offset(mx, my)
        )
        drawCircle(
            color = colorMoneda,
            radius = radioMoneda,
            center = Offset(mx, my)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.7f),
            radius = radioMoneda - 5.dp.toPx(),
            center = Offset(mx, my),
            style = Stroke(width = 1.6.dp.toPx())
        )

        val arrowY = my + radioMoneda + 12.dp.toPx()
        val path = Path().apply {
            moveTo(tx + ticketW + 6.dp.toPx(), arrowY)
            lineTo(mx + 14.dp.toPx(), arrowY)
        }
        drawPath(
            path = path,
            color = colorAcento,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )

        val sx = mx + 24.dp.toPx()
        val sy = my - 24.dp.toPx()
        val sr = 5.dp.toPx() * brillo
        drawLine(
            color = colorAcento,
            start = Offset(sx - sr, sy),
            end = Offset(sx + sr, sy),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = colorAcento,
            start = Offset(sx, sy - sr),
            end = Offset(sx, sy + sr),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Escena animada: dos cajitas idénticas con signo "=" al centro (cambio 1 a 1 sin diferencia).
 */
@Composable
private fun IlustracionMismoProducto(colorAcento: Color) {
    val transicion = rememberInfiniteTransition(label = "animMismoProd")
    val pulso by transicion.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulsoMismo"
    )

    Canvas(modifier = Modifier.size(width = 164.dp, height = 104.dp)) {
        val w = size.width
        val h = size.height
        val boxW = 46.dp.toPx()
        val boxH = 54.dp.toPx()
        val topY = (h - boxH) / 2f

        listOf(w * 0.14f, w * 0.86f - boxW).forEach { bx ->
            drawRoundRect(
                color = colorAcento.copy(alpha = 0.20f),
                topLeft = Offset(bx, topY),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(12.dp.toPx())
            )
            drawRoundRect(
                color = colorAcento,
                topLeft = Offset(bx, topY),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = Stroke(width = 2.dp.toPx())
            )
            drawRoundRect(
                color = colorAcento.copy(alpha = 0.55f),
                topLeft = Offset(bx + 10.dp.toPx(), topY + 16.dp.toPx()),
                size = Size(boxW - 20.dp.toPx(), 6.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
        }

        val cx = w / 2f
        val cy = h / 2f
        val r = 16.dp.toPx() * pulso
        drawCircle(color = Color.White, radius = r, center = Offset(cx, cy))
        drawCircle(
            color = colorAcento,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.6.dp.toPx())
        )
        // Signo "=" limpio en el centro
        val lineW = 10.dp.toPx()
        drawLine(
            color = colorAcento,
            start = Offset(cx - lineW / 2f, cy - 3.dp.toPx()),
            end = Offset(cx + lineW / 2f, cy - 3.dp.toPx()),
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = colorAcento,
            start = Offset(cx - lineW / 2f, cy + 3.dp.toPx()),
            end = Offset(cx + lineW / 2f, cy + 3.dp.toPx()),
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Escena animada: caja pequeña cambiando por otra distinta más grande y moneda de diferencia.
 */
@Composable
private fun IlustracionProductoDiferente(colorAcento: Color) {
    val transicion = rememberInfiniteTransition(label = "animProdDif")
    val flotar by transicion.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flotarDif"
    )

    val colorOriginal = Color(0xFF007AFF)
    val colorMoneda = Color(0xFFFFB800)

    Canvas(modifier = Modifier.size(width = 164.dp, height = 104.dp)) {
        val w = size.width
        val h = size.height

        // Caja original (izquierda)
        val b1W = 40.dp.toPx()
        val b1H = 46.dp.toPx()
        val b1X = w * 0.14f
        val b1Y = (h - b1H) / 2f + 4.dp.toPx()
        drawRoundRect(
            color = colorOriginal.copy(alpha = 0.18f),
            topLeft = Offset(b1X, b1Y),
            size = Size(b1W, b1H),
            cornerRadius = CornerRadius(10.dp.toPx())
        )
        drawRoundRect(
            color = colorOriginal,
            topLeft = Offset(b1X, b1Y),
            size = Size(b1W, b1H),
            cornerRadius = CornerRadius(10.dp.toPx()),
            style = Stroke(width = 1.8.dp.toPx())
        )

        // Caja nueva diferente (derecha, distinta proporción y color)
        val b2W = 50.dp.toPx()
        val b2H = 60.dp.toPx()
        val b2X = w * 0.86f - b2W
        val b2Y = (h - b2H) / 2f - flotar * 3.dp.toPx()
        drawRoundRect(
            color = colorAcento.copy(alpha = 0.22f),
            topLeft = Offset(b2X, b2Y),
            size = Size(b2W, b2H),
            cornerRadius = CornerRadius(13.dp.toPx())
        )
        drawRoundRect(
            color = colorAcento,
            topLeft = Offset(b2X, b2Y),
            size = Size(b2W, b2H),
            cornerRadius = CornerRadius(13.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            color = colorAcento.copy(alpha = 0.45f),
            radius = 8.dp.toPx(),
            center = Offset(b2X + b2W / 2f, b2Y + b2H / 2f)
        )

        // Moneda flotante de diferencia arriba al centro
        val mx = w * 0.47f
        val my = h * 0.34f + flotar * 3.dp.toPx()
        drawCircle(
            color = colorMoneda,
            radius = 12.dp.toPx(),
            center = Offset(mx, my)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.7f),
            radius = 8.5.dp.toPx(),
            center = Offset(mx, my),
            style = Stroke(width = 1.4.dp.toPx())
        )

        // Flecha hacia el producto nuevo
        val ay = h * 0.65f
        drawLine(
            color = colorAcento,
            start = Offset(b1X + b1W + 6.dp.toPx(), ay),
            end = Offset(b2X - 6.dp.toPx(), ay),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}
