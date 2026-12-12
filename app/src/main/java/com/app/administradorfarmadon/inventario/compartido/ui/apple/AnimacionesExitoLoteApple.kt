package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tipo de acción de lote/stock para elegir una animación única que represente
 * exactamente lo que ocurrió antes de regresar automáticamente a la ficha.
 */
enum class TipoAnimacionAccionLote(
    val titulo: String,
    val subtituloDefault: String,
    val colorBase: Color
) {
    RETENER_UNIDADES(
        titulo = "¡Unidades retenidas!",
        subtituloDefault = "Apartadas del mostrador en cuarentena",
        colorBase = Color(0xFFFF9F0A)
    ),
    SACAR_STOCK(
        titulo = "¡Stock retirado!",
        subtituloDefault = "Descontado del lote y registrado en Kardex",
        colorBase = Color(0xFF0A84FF)
    ),
    AJUSTAR_CONTEO(
        titulo = "¡Conteo cuadrado!",
        subtituloDefault = "Inventario físico sincronizado",
        colorBase = Color(0xFF30D158)
    ),
    RETIRAR_LOTE(
        titulo = "¡Lote bloqueado en POS!",
        subtituloDefault = "Retiro sanitario aplicado en farmacia",
        colorBase = Color(0xFFFF453A)
    ),
    RESOLVER_LIBERAR(
        titulo = "¡De vuelta en mostrador!",
        subtituloDefault = "Unidades liberadas para venta en caja",
        colorBase = Color(0xFF30D158)
    ),
    RESOLVER_PROVEEDOR(
        titulo = "¡Enviado al proveedor!",
        subtituloDefault = "Salida registrada y reclamo abierto en ficha",
        colorBase = Color(0xFF0A84FF)
    ),
    ENVIO_REEMBOLSO(
        titulo = "¡Enviado para reembolso!",
        subtituloDefault = "Stock devuelto y reclamo de dinero abierto",
        colorBase = Color(0xFF30D158)
    ),
    RESOLVER_REEMBOLSO(
        titulo = "¡Reembolso registrado!",
        subtituloDefault = "Dinero ingresado y reclamo cerrado",
        colorBase = Color(0xFF30D158)
    ),
    RESOLVER_BAJA(
        titulo = "¡Baja registrada!",
        subtituloDefault = "Merma descontada con su costo real",
        colorBase = Color(0xFFFF453A)
    ),
    CREAR_PRESENTACION(
        titulo = "¡Presentación creada!",
        subtituloDefault = "Lista para vender en mostrador",
        colorBase = Color(0xFF0A84FF)
    ),
    INGRESAR_STOCK(
        titulo = "¡Stock ingresado!",
        subtituloDefault = "Existencias y Kardex actualizados",
        colorBase = Color(0xFF30D158)
    )
}

/**
 * Overlay de confirmación animada a 120fps en GPU para las 4 acciones de lote/stock.
 * Muestra la animación distintiva durante ~1.15s y luego llama [onAnimacionTerminada]
 * para regresar automáticamente atrás sin dejar al usuario atrapado.
 */
@Composable
fun OverlayExitoAccionLote(
    visible: Boolean,
    tipo: TipoAnimacionAccionLote,
    detalle: String = tipo.subtituloDefault,
    modifier: Modifier = Modifier,
    onAnimacionTerminada: () -> Unit = {}
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(180)),
        modifier = modifier
    ) {
        val progresoPrincipal = remember(visible, tipo) { Animatable(0f) }
        val progresoOnda = remember(visible, tipo) { Animatable(0f) }
        val progresoTexto = remember(visible, tipo) { Animatable(0f) }

        LaunchedEffect(visible, tipo) {
            if (!visible) return@LaunchedEffect
            launch {
                progresoOnda.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
                )
            }
            launch {
                progresoPrincipal.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.68f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                delay(180L)
                progresoTexto.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                )
            }
            delay(1150L)
            onAnimacionTerminada()
        }

        Box(
            modifier = Modifier
                .background(EstiloApple.fondoTarjeta.copy(alpha = 0.96f))
                .pointerInput(Unit) { detectTapGestures { } },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                Canvas(modifier = Modifier.size(128.dp)) {
                    val c = center
                    val rMax = size.minDimension * 0.46f
                    val p = progresoPrincipal.value.coerceIn(0f, 1.25f)
                    val onda = progresoOnda.value.coerceIn(0f, 1f)
                    val acento = tipo.colorBase

                    // Onda expansiva concéntrica
                    if (onda > 0.01f && onda < 0.99f) {
                        drawCircle(
                            color = acento.copy(alpha = (1f - onda) * 0.35f),
                            radius = rMax * (0.55f + 0.55f * onda),
                            center = c,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }

                    // Fondo suave circular
                    drawCircle(
                        color = acento.copy(alpha = 0.12f),
                        radius = rMax * 0.78f * p.coerceAtMost(1f),
                        center = c
                    )

                    when (tipo) {
                        TipoAnimacionAccionLote.RETENER_UNIDADES -> {
                            // Candado que se cierra hacia abajo
                            val cierre = p.coerceIn(0f, 1f)
                            val arcTopOffset = (1f - cierre) * -14.dp.toPx()
                            val bodyW = 46.dp.toPx()
                            val bodyH = 34.dp.toPx()
                            val bodyLeft = c.x - bodyW / 2f
                            val bodyTop = c.y - 2.dp.toPx()

                            drawArc(
                                color = acento,
                                startAngle = 180f,
                                sweepAngle = 180f,
                                useCenter = false,
                                topLeft = Offset(c.x - 15.dp.toPx(), bodyTop - 22.dp.toPx() + arcTopOffset),
                                size = Size(30.dp.toPx(), 32.dp.toPx()),
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawRoundRect(
                                color = acento,
                                topLeft = Offset(bodyLeft, bodyTop),
                                size = Size(bodyW, bodyH),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )
                            // Check blanco dentro del candado
                            val checkPath = Path().apply {
                                moveTo(c.x - 9.dp.toPx(), bodyTop + bodyH * 0.52f)
                                lineTo(c.x - 2.dp.toPx(), bodyTop + bodyH * 0.68f)
                                lineTo(c.x + 10.dp.toPx(), bodyTop + bodyH * 0.36f)
                            }
                            drawPath(
                                path = checkPath,
                                color = Color.White.copy(alpha = cierre),
                                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        TipoAnimacionAccionLote.SACAR_STOCK -> {
                            // Caja + flecha lanzándose hacia arriba y derecha
                            val t = p.coerceIn(0f, 1f)
                            val boxSize = 42.dp.toPx()
                            drawRoundRect(
                                color = acento.copy(alpha = 0.22f),
                                topLeft = Offset(c.x - boxSize * 0.62f, c.y - boxSize * 0.35f),
                                size = Size(boxSize, boxSize * 0.85f),
                                cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                            )
                            drawRoundRect(
                                color = acento,
                                topLeft = Offset(c.x - boxSize * 0.62f, c.y - boxSize * 0.35f),
                                size = Size(boxSize, boxSize * 0.85f),
                                cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                                style = Stroke(width = 3.dp.toPx())
                            )
                            val dx = t * 14.dp.toPx()
                            val dy = -t * 14.dp.toPx()
                            val start = Offset(c.x - 4.dp.toPx() + dx * 0.3f, c.y + 4.dp.toPx() + dy * 0.3f)
                            val tip = Offset(c.x + 18.dp.toPx() + dx, c.y - 18.dp.toPx() + dy)
                            drawLine(
                                color = acento,
                                start = start,
                                end = tip,
                                strokeWidth = 4.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            val head = Path().apply {
                                moveTo(tip.x - 13.dp.toPx(), tip.y)
                                lineTo(tip.x, tip.y)
                                lineTo(tip.x, tip.y + 13.dp.toPx())
                            }
                            drawPath(
                                path = head,
                                color = acento,
                                style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        TipoAnimacionAccionLote.AJUSTAR_CONTEO -> {
                            // Balanza que se nivela a 0° y muestra check esmeralda
                            val t = p.coerceIn(0f, 1f)
                            val angulo = (1f - t) * -14f
                            drawLine(
                                color = acento,
                                start = Offset(c.x, c.y - 18.dp.toPx()),
                                end = Offset(c.x, c.y + 22.dp.toPx()),
                                strokeWidth = 4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = acento,
                                start = Offset(c.x - 16.dp.toPx(), c.y + 22.dp.toPx()),
                                end = Offset(c.x + 16.dp.toPx(), c.y + 22.dp.toPx()),
                                strokeWidth = 4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            rotate(degrees = angulo, pivot = Offset(c.x, c.y - 10.dp.toPx())) {
                                drawLine(
                                    color = acento,
                                    start = Offset(c.x - 28.dp.toPx(), c.y - 10.dp.toPx()),
                                    end = Offset(c.x + 28.dp.toPx(), c.y - 10.dp.toPx()),
                                    strokeWidth = 4.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawCircle(
                                    color = acento,
                                    radius = 6.dp.toPx(),
                                    center = Offset(c.x - 26.dp.toPx(), c.y + 2.dp.toPx())
                                )
                                drawCircle(
                                    color = acento,
                                    radius = 6.dp.toPx(),
                                    center = Offset(c.x + 26.dp.toPx(), c.y + 2.dp.toPx())
                                )
                            }
                        }

                        TipoAnimacionAccionLote.RETIRAR_LOTE -> {
                            // Sello sanitario octogonal / escudo que cae y bloquea en POS
                            val escalaSello = 1.38f - 0.38f * p.coerceIn(0f, 1.1f)
                            withTransform({
                                scale(scaleX = escalaSello, scaleY = escalaSello, pivot = c)
                            }) {
                                val r = 28.dp.toPx()
                                drawCircle(
                                    color = acento,
                                    radius = r,
                                    center = c,
                                    style = Stroke(width = 4.5.dp.toPx())
                                )
                                drawLine(
                                    color = acento,
                                    start = Offset(c.x - r * 0.62f, c.y - r * 0.62f),
                                    end = Offset(c.x + r * 0.62f, c.y + r * 0.62f),
                                    strokeWidth = 4.5.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        TipoAnimacionAccionLote.RESOLVER_LIBERAR -> {
                            // Candado que se abre hacia arriba en verde esmeralda + check
                            val apertura = p.coerceIn(0f, 1f)
                            val arcLift = apertura * -10.dp.toPx()
                            val bodyW = 44.dp.toPx()
                            val bodyH = 32.dp.toPx()
                            val bodyLeft = c.x - bodyW / 2f
                            val bodyTop = c.y - 1.dp.toPx()

                            drawArc(
                                color = acento,
                                startAngle = 180f,
                                sweepAngle = 160f,
                                useCenter = false,
                                topLeft = Offset(c.x - 14.dp.toPx(), bodyTop - 22.dp.toPx() + arcLift),
                                size = Size(28.dp.toPx(), 30.dp.toPx()),
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawRoundRect(
                                color = acento,
                                topLeft = Offset(bodyLeft, bodyTop),
                                size = Size(bodyW, bodyH),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )
                            val checkPath = Path().apply {
                                moveTo(c.x - 9.dp.toPx(), bodyTop + bodyH * 0.52f)
                                lineTo(c.x - 2.dp.toPx(), bodyTop + bodyH * 0.68f)
                                lineTo(c.x + 10.dp.toPx(), bodyTop + bodyH * 0.36f)
                            }
                            drawPath(
                                path = checkPath,
                                color = Color.White.copy(alpha = apertura),
                                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        TipoAnimacionAccionLote.RESOLVER_PROVEEDOR -> {
                            // Paquete saliendo en ruta hacia el proveedor
                            val t = p.coerceIn(0f, 1f)
                            val offsetX = (t - 0.5f) * 20.dp.toPx()
                            drawRoundRect(
                                color = acento,
                                topLeft = Offset(c.x - 22.dp.toPx() + offsetX, c.y - 16.dp.toPx()),
                                size = Size(44.dp.toPx(), 32.dp.toPx()),
                                cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                                style = Stroke(width = 3.5.dp.toPx())
                            )
                            val arrowEnd = Offset(c.x + 30.dp.toPx() + offsetX * 0.4f, c.y)
                            drawLine(
                                color = acento,
                                start = Offset(c.x - 10.dp.toPx() + offsetX, c.y),
                                end = arrowEnd,
                                strokeWidth = 4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            val head = Path().apply {
                                moveTo(arrowEnd.x - 9.dp.toPx(), arrowEnd.y - 8.dp.toPx())
                                lineTo(arrowEnd.x, arrowEnd.y)
                                lineTo(arrowEnd.x - 9.dp.toPx(), arrowEnd.y + 8.dp.toPx())
                            }
                            drawPath(
                                path = head,
                                color = acento,
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        TipoAnimacionAccionLote.ENVIO_REEMBOLSO,
                        TipoAnimacionAccionLote.RESOLVER_REEMBOLSO -> {
                            // Moneda esmeralda que rebota suavemente con signo de dinero ($)
                            val t = p.coerceIn(0f, 1f)
                            val radioMoneda = 27.dp.toPx() * t
                            drawCircle(
                                color = acento.copy(alpha = 0.16f),
                                radius = radioMoneda,
                                center = c
                            )
                            drawCircle(
                                color = acento,
                                radius = radioMoneda,
                                center = c,
                                style = Stroke(width = 3.8.dp.toPx())
                            )
                            // Barra vertical del signo $
                            drawLine(
                                color = acento.copy(alpha = t),
                                start = Offset(c.x, c.y - 16.dp.toPx()),
                                end = Offset(c.x, c.y + 16.dp.toPx()),
                                strokeWidth = 3.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            // Curva S del signo $
                            val dollarPath = Path().apply {
                                moveTo(c.x + 8.dp.toPx(), c.y - 7.5.dp.toPx())
                                cubicTo(
                                    c.x + 6.dp.toPx(), c.y - 12.5.dp.toPx(),
                                    c.x - 9.dp.toPx(), c.y - 12.dp.toPx(),
                                    c.x - 8.dp.toPx(), c.y - 4.5.dp.toPx()
                                )
                                cubicTo(
                                    c.x - 7.5.dp.toPx(), c.y + 1.dp.toPx(),
                                    c.x + 8.5.dp.toPx(), c.y - 0.5.dp.toPx(),
                                    c.x + 8.5.dp.toPx(), c.y + 5.5.dp.toPx()
                                )
                                cubicTo(
                                    c.x + 8.5.dp.toPx(), c.y + 12.5.dp.toPx(),
                                    c.x - 6.dp.toPx(), c.y + 12.5.dp.toPx(),
                                    c.x - 8.5.dp.toPx(), c.y + 7.dp.toPx()
                                )
                            }
                            drawPath(
                                path = dollarPath,
                                color = acento.copy(alpha = t),
                                style = Stroke(width = 3.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        TipoAnimacionAccionLote.RESOLVER_BAJA -> {
                            // Check limpio dentro de escudo/bandeja de baja confirmada
                            val t = p.coerceIn(0f, 1f)
                            drawCircle(
                                color = acento,
                                radius = 26.dp.toPx() * t,
                                center = c,
                                style = Stroke(width = 4.dp.toPx())
                            )
                            val checkPath = Path().apply {
                                moveTo(c.x - 11.dp.toPx(), c.y + 1.dp.toPx())
                                lineTo(c.x - 3.dp.toPx(), c.y + 9.dp.toPx())
                                lineTo(c.x + 12.dp.toPx(), c.y - 8.dp.toPx())
                            }
                            drawPath(
                                path = checkPath,
                                color = acento.copy(alpha = t),
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        TipoAnimacionAccionLote.CREAR_PRESENTACION -> {
                            // Etiqueta de precio / presentación que salta y muestra check limpio
                            val t = p.coerceIn(0f, 1f)
                            val w = 48.dp.toPx() * t
                            val h = 34.dp.toPx() * t
                            drawRoundRect(
                                color = acento.copy(alpha = 0.16f),
                                topLeft = Offset(c.x - w / 2f, c.y - h / 2f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )
                            drawRoundRect(
                                color = acento,
                                topLeft = Offset(c.x - w / 2f, c.y - h / 2f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                style = Stroke(width = 3.5.dp.toPx())
                            )
                            val checkPath = Path().apply {
                                moveTo(c.x - 10.dp.toPx(), c.y + 1.dp.toPx())
                                lineTo(c.x - 2.dp.toPx(), c.y + 8.dp.toPx())
                                lineTo(c.x + 11.dp.toPx(), c.y - 7.dp.toPx())
                            }
                            drawPath(
                                path = checkPath,
                                color = acento.copy(alpha = t),
                                style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        TipoAnimacionAccionLote.INGRESAR_STOCK -> {
                            // Caja esmeralda recibiendo unidades con flecha hacia abajo y check feliz
                            val t = p.coerceIn(0f, 1f)
                            val boxSize = 44.dp.toPx()
                            drawRoundRect(
                                color = acento.copy(alpha = 0.16f),
                                topLeft = Offset(c.x - boxSize / 2f, c.y - boxSize * 0.25f),
                                size = Size(boxSize, boxSize * 0.80f),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )
                            drawRoundRect(
                                color = acento,
                                topLeft = Offset(c.x - boxSize / 2f, c.y - boxSize * 0.25f),
                                size = Size(boxSize, boxSize * 0.80f),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                style = Stroke(width = 3.4.dp.toPx())
                            )
                            val dy = (1f - t) * -14.dp.toPx()
                            val arrowTip = Offset(c.x, c.y + 8.dp.toPx() + dy)
                            drawLine(
                                color = acento,
                                start = Offset(c.x, c.y - 22.dp.toPx() + dy),
                                end = arrowTip,
                                strokeWidth = 4.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            val head = Path().apply {
                                moveTo(arrowTip.x - 9.dp.toPx(), arrowTip.y - 8.dp.toPx())
                                lineTo(arrowTip.x, arrowTip.y)
                                lineTo(arrowTip.x + 9.dp.toPx(), arrowTip.y - 8.dp.toPx())
                            }
                            drawPath(
                                path = head,
                                color = acento,
                                style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = tipo.titulo,
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer {
                        alpha = progresoTexto.value
                        translationY = (1f - progresoTexto.value) * 10.dp.toPx()
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = detalle,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer {
                        alpha = progresoTexto.value
                        translationY = (1f - progresoTexto.value) * 10.dp.toPx()
                    }
                )
            }
        }
    }
}
