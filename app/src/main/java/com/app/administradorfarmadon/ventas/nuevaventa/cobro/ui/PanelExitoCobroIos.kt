package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.PrintDisabled
import androidx.compose.material3.*
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.sqrt

private val IosSystemGreen = Color(0xFF34C759)

private enum class EtapaPostCobro {
    TICKET,
    FINAL_FELIZ
}

/**
 * Panel de éxito post-cobro estilo Apple iPadOS / Apple Pay (R18, R22).
 * Secuencia fluida tras despachar el producto:
 * 1. Etapa de comprobante: si hay impresora funcionando, anima "Generando ticket...";
 *    si no hay impresora o falla la conexión, muestra "Sin impresora conectada".
 * 2. Final feliz: checkmark elástico verde esmeralda, monto y recibo Wallet, y
 *    retorno automático al mostrador listo para la siguiente venta.
 */
@Composable
fun PanelExitoCobroIos(
    venta: Venta,
    simboloMoneda: String,
    imprimiendoTicket: Boolean = false,
    errorImpresion: String? = null,
    mensajeImpresion: String? = null,
    tieneImpresoraConectada: Boolean = true,
    onNuevaVenta: () -> Unit,
    modifier: Modifier = Modifier
) {
    var etapa by remember(venta.id) { mutableStateOf(EtapaPostCobro.TICKET) }
    val imprimiendoActual by rememberUpdatedState(imprimiendoTicket)
    val errorActual by rememberUpdatedState(errorImpresion)

    val circleScale = remember(venta.id) { Animatable(0.2f) }
    val circleAlpha = remember(venta.id) { Animatable(0f) }
    val pulseScale = remember(venta.id) { Animatable(0.8f) }
    val pulseAlpha = remember(venta.id) { Animatable(0.45f) }
    val checkProgress = remember(venta.id) { Animatable(0f) }
    val contentAlpha = remember(venta.id) { Animatable(0f) }
    val contentSlide = remember(venta.id) { Animatable(22f) }

    var yaCerro by remember(venta.id) { mutableStateOf(false) }
    fun cerrarUnaVez() {
        if (!yaCerro) {
            yaCerro = true
            onNuevaVenta()
        }
    }

    LaunchedEffect(venta.id) {
        // Acto 1: solo mientras la impresora trabaja de verdad (sin mínimos fijos).
        var transcurrido = 0L
        while (imprimiendoActual && transcurrido < 2400L) {
            delay(100)
            transcurrido += 100L
        }
        if (transcurrido == 0L) {
            // Sin impresora o ya terminó al entrar: beat corto para leer el aviso.
            delay(600L)
        }

        // Acto 2: Final feliz
        etapa = EtapaPostCobro.FINAL_FELIZ

        // 1. Entrada con rebote elástico (Apple Spring)
        launch { circleAlpha.animateTo(1f, tween(160)) }
        launch {
            circleScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f)
            )
        }
        // 2. Onda de pulso expansivo alrededor del círculo
        launch {
            delay(80)
            pulseScale.animateTo(1.4f, tween(550, easing = LinearOutSlowInEasing))
        }
        launch {
            delay(80)
            pulseAlpha.animateTo(0f, tween(550, easing = LinearOutSlowInEasing))
        }
        // 3. Trazo progresivo del Checkmark
        launch {
            delay(170)
            checkProgress.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        }
        // 4. Aparición y deslizamiento suave del contenido textual
        launch {
            delay(220)
            launch { contentAlpha.animateTo(1f, tween(280)) }
            launch {
                contentSlide.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.75f, stiffness = 320f)
                )
            }
        }

        // 5. Retorno al mostrador: a los 600ms o al primer toque, lo que llegue antes.
        delay(600)
        cerrarUnaVez()
    }

    val sinConexionImpresora = errorImpresion == "pendiente" ||
        (!imprimiendoTicket && !tieneImpresoraConectada && mensajeImpresion == null)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable { cerrarUnaVez() }
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = etapa,
            transitionSpec = {
                (fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.94f))
                    .togetherWith(fadeOut(tween(180)))
            },
            label = "EtapaPostCobro"
        ) { etapaActual ->
            if (etapaActual == EtapaPostCobro.TICKET) {
                if (sinConexionImpresora) {
                    EscenaImpresoraSinConexion()
                } else {
                    EscenaGenerandoTicketAnimada()
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Spacer(Modifier.weight(0.5f))

                    // 1. Checkmark animado Apple
                    BadgeCheckmarkApple(
                        circleScale = circleScale.value,
                        circleAlpha = circleAlpha.value,
                        pulseScale = pulseScale.value,
                        pulseAlpha = pulseAlpha.value,
                        checkProgress = checkProgress.value
                    )

                    Spacer(Modifier.height(16.dp))

                    // 2. Detalles, hero y recibo digital Wallet
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = contentAlpha.value
                                translationY = contentSlide.value
                            }
                    ) {
                        HeroDetalleVentaExitosa(
                            venta = venta,
                            simboloMoneda = simboloMoneda
                        )

                        Spacer(Modifier.height(16.dp))

                        TarjetaReciboAppleWallet(
                            venta = venta,
                            imprimiendoTicket = imprimiendoTicket,
                            errorImpresion = errorImpresion,
                            mensajeImpresion = mensajeImpresion
                        )
                    }

                    Spacer(Modifier.weight(0.5f))
                }
            }
        }
    }
}

/**
 * Escena animada cuando la impresora está conectada y generando el ticket:
 * impresora térmica con tira de papel saliendo suavemente hacia abajo.
 */
@Composable
private fun EscenaGenerandoTicketAnimada() {
    val transition = rememberInfiniteTransition(label = "generando_ticket")
    val progresoPapel by transition.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "progreso_papel"
    )
    val appleBlue = Color(0xFF0071E3)
    val fondoCuerpo = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    val fondoPapel = if (FDColors.isDark) Color(0xFFF8FAFC) else Color.White

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(96.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            // Ranura superior de impresora
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = fondoCuerpo,
                border = BorderStroke(1.dp, appleBlue.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Print,
                        contentDescription = null,
                        tint = appleBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(IosSystemGreen, CircleShape)
                    )
                }
            }

            // Papel del ticket saliendo desde la ranura (dibujado 100% en fase Draw sin relayout)
            Canvas(
                modifier = Modifier
                    .padding(top = 34.dp)
                    .width(56.dp)
                    .height(58.dp)
            ) {
                val paperH = (18.dp + (38.dp * progresoPapel)).toPx().coerceAtMost(size.height)
                val radiusPx = 8.dp.toPx()
                drawRoundRect(
                    color = fondoPapel,
                    topLeft = Offset.Zero,
                    size = androidx.compose.ui.geometry.Size(size.width, paperH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radiusPx, radiusPx)
                )
                drawRoundRect(
                    color = Color(0xFFD1D1D6),
                    topLeft = Offset.Zero,
                    size = androidx.compose.ui.geometry.Size(size.width, paperH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radiusPx, radiusPx),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx())
                )

                val padX = 8.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val lineH = 3.dp.toPx()
                val lineRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())

                drawRoundRect(
                    color = appleBlue.copy(alpha = 0.7f),
                    topLeft = Offset(padX, 9.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(usableW * 0.75f, lineH),
                    cornerRadius = lineRadius
                )
                if (progresoPapel > 0.35f) {
                    drawRoundRect(
                        color = Color(0xFFAEAEB2),
                        topLeft = Offset(padX, 17.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(usableW * 0.9f, 2.5.dp.toPx()),
                        cornerRadius = lineRadius
                    )
                }
                if (progresoPapel > 0.65f) {
                    drawRoundRect(
                        color = Color(0xFFC7C7CC),
                        topLeft = Offset(padX, 25.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(usableW * 0.58f, 2.5.dp.toPx()),
                        cornerRadius = lineRadius
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = "Generando ticket...",
            fontFamily = InterPremium,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.3).sp,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Imprimiendo comprobante en caja",
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
        )
    }
}

/**
 * Escena amigable con vida propia cuando no hay impresora conectada:
 * impresorita térmica ilustrada respirando suavemente con ojitos dormidos,
 * LED ámbar parpadeando y burbuja de desconexión flotando antes del final feliz.
 */
@Composable
private fun EscenaImpresoraSinConexion() {
    val transition = rememberInfiniteTransition(label = "sin_impresora_viva")
    val flotarY by transition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flotar_impresora"
    )
    val balanceo by transition.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "balanceo_impresora"
    )
    val pulsoLed by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulso_led"
    )

    val isDark = FDColors.isDark
    val colorAviso = Color(0xFFFF9F0A)
    val cuerpoImpresora = if (isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    val bordeImpresora = if (isDark) Color(0xFF48484A) else Color(0xFFD1D1D6)
    val caraColor = if (isDark) Color(0xFFE5E5EA) else Color(0xFF3A3A3C)
    val bandejaColor = if (isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)
    val sombraColor = colorAviso.copy(alpha = if (isDark) 0.22f else 0.14f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(
            modifier = Modifier
                .width(140.dp)
                .height(110.dp)
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f + 4.dp.toPx() + flotarY.dp.toPx()

            // Sombra suave debajo de la impresorita
            val shadowScale = 1f - ((3f - flotarY) / 18f).coerceIn(0f, 0.2f)
            drawOval(
                color = sombraColor,
                topLeft = Offset(cx - 38.dp.toPx() * shadowScale, h - 10.dp.toPx()),
                size = Size(76.dp.toPx() * shadowScale, 6.dp.toPx())
            )

            val bodyW = 82.dp.toPx()
            val bodyH = 52.dp.toPx()
            val bodyLeft = cx - bodyW / 2f
            val bodyTop = cy - bodyH / 2f

            rotate(degrees = balanceo, pivot = Offset(cx, cy)) {
                // Bandeja superior de papel (vacía / en reposo)
                val trayW = 50.dp.toPx()
                val trayH = 14.dp.toPx()
                drawRoundRect(
                    color = bandejaColor,
                    topLeft = Offset(cx - trayW / 2f, bodyTop - 10.dp.toPx()),
                    size = Size(trayW, trayH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )

                // Cuerpo redondeado de la impresora
                drawRoundRect(
                    color = cuerpoImpresora,
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
                drawRoundRect(
                    color = bordeImpresora,
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(width = 1.6.dp.toPx())
                )

                // Ranura frontal inferior
                drawRoundRect(
                    color = bordeImpresora.copy(alpha = 0.7f),
                    topLeft = Offset(cx - 26.dp.toPx(), bodyTop + bodyH - 12.dp.toPx()),
                    size = Size(52.dp.toPx(), 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )

                // Ojitos cerrados amigables (impresora descansando / desconectada)
                val eyeY = bodyTop + 20.dp.toPx()
                val eyeW = 10.dp.toPx()
                val eyeH = 6.dp.toPx()
                drawArc(
                    color = caraColor,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(cx - 17.dp.toPx() - eyeW / 2f, eyeY),
                    size = Size(eyeW, eyeH),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = caraColor,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(cx + 17.dp.toPx() - eyeW / 2f, eyeY),
                    size = Size(eyeW, eyeH),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Boquita sutil amigable
                drawArc(
                    color = caraColor.copy(alpha = 0.7f),
                    startAngle = 20f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx - 5.dp.toPx(), eyeY + 6.dp.toPx()),
                    size = Size(10.dp.toPx(), 5.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )

                // LED ámbar respirando en la esquina superior derecha
                drawCircle(
                    color = colorAviso.copy(alpha = pulsoLed * 0.3f),
                    radius = 6.dp.toPx(),
                    center = Offset(bodyLeft + bodyW - 12.dp.toPx(), bodyTop + 11.dp.toPx())
                )
                drawCircle(
                    color = colorAviso.copy(alpha = 0.45f + pulsoLed * 0.55f),
                    radius = 3.2.dp.toPx(),
                    center = Offset(bodyLeft + bodyW - 12.dp.toPx(), bodyTop + 11.dp.toPx())
                )
            }

            // Burbuja flotante de "sin conexión" arriba a la derecha con vida propia
            val badgeCenter = Offset(
                cx + bodyW / 2f + 4.dp.toPx(),
                bodyTop - 4.dp.toPx() - flotarY.dp.toPx() * 0.7f
            )
            drawCircle(
                color = colorAviso,
                radius = 12.dp.toPx(),
                center = badgeCenter
            )
            // Icono de rayo / corte limpio dentro de la burbuja
            val xOff = 4.dp.toPx()
            drawLine(
                color = Color.White,
                start = Offset(badgeCenter.x - xOff, badgeCenter.y - xOff),
                end = Offset(badgeCenter.x + xOff, badgeCenter.y + xOff),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = Offset(badgeCenter.x + xOff, badgeCenter.y - xOff),
                end = Offset(badgeCenter.x - xOff, badgeCenter.y + xOff),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Sin impresora conectada",
            fontFamily = InterPremium,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.3).sp,
            color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Venta guardada; puedes reimprimir en Ventas del día",
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            color = if (isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
        )
    }
}

/**
 * Insignia animada con círculo esmeralda, onda de dispersión y checkmark vectorial
 */
@Composable
private fun BadgeCheckmarkApple(
    circleScale: Float,
    circleAlpha: Float,
    pulseScale: Float,
    pulseAlpha: Float,
    checkProgress: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(80.dp),
        contentAlignment = Alignment.Center
    ) {
        // Onda de dispersión etérea
        Box(
            modifier = Modifier
                .size(80.dp)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                    alpha = pulseAlpha
                }
                .background(IosSystemGreen, CircleShape)
        )

        // Círculo sólido Apple System Green
        Box(
            modifier = Modifier
                .size(72.dp)
                .graphicsLayer {
                    scaleX = circleScale
                    scaleY = circleScale
                    alpha = circleAlpha
                }
                .background(IosSystemGreen, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(72.dp)) {
                val w = size.width
                val h = size.height

                val p0 = Offset(w * 0.28f, h * 0.52f)
                val p1 = Offset(w * 0.44f, h * 0.68f)
                val p2 = Offset(w * 0.72f, h * 0.36f)

                val d1x = p1.x - p0.x
                val d1y = p1.y - p0.y
                val len1 = sqrt(d1x * d1x + d1y * d1y)

                val d2x = p2.x - p1.x
                val d2y = p2.y - p1.y
                val len2 = sqrt(d2x * d2x + d2y * d2y)

                val totalLen = len1 + len2
                val frac1 = len1 / totalLen

                if (checkProgress > 0f) {
                    val strokeWidthPx = 4.2.dp.toPx()
                    if (checkProgress <= frac1) {
                        val t = checkProgress / frac1
                        val curr = Offset(p0.x + d1x * t, p0.y + d1y * t)
                        drawLine(
                            color = Color.White,
                            start = p0,
                            end = curr,
                            strokeWidth = strokeWidthPx,
                            cap = StrokeCap.Round
                        )
                    } else {
                        drawLine(
                            color = Color.White,
                            start = p0,
                            end = p1,
                            strokeWidth = strokeWidthPx,
                            cap = StrokeCap.Round
                        )
                        val t = (checkProgress - frac1) / (1f - frac1)
                        val curr = Offset(p1.x + d2x * t, p1.y + d2y * t)
                        drawLine(
                            color = Color.White,
                            start = p1,
                            end = curr,
                            strokeWidth = strokeWidthPx,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

/**
 * Encabezado de éxito con título, píldora de comprobante y hero de monto
 */
@Composable
private fun HeroDetalleVentaExitosa(
    venta: Venta,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = "¡Cobro Completado!",
            fontFamily = InterPremium,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            letterSpacing = (-0.4).sp,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )

        Spacer(Modifier.height(5.dp))

        // Cápsula limpia del número de comprobante
        Surface(
            shape = CircleShape,
            color = if (FDColors.isDark) Color(0xFF222224) else Color(0xFFF5F5F7),
            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA))
        ) {
            Text(
                text = "${venta.tipoComprobante.uppercase()} ${venta.numeroCompleto}".trim(),
                fontFamily = InterPremium,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }

        Spacer(Modifier.height(14.dp))

        // Hero del Monto Total
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = simboloMoneda,
                fontFamily = InterPremium,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B),
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Text(
                text = String.format(Locale.US, "%.2f", venta.total),
                fontFamily = InterPremium,
                fontSize = 35.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
            )
        }
    }
}

/**
 * Tarjeta de recibo digital estilo Apple Wallet con detalles y estado de impresora
 */
@Composable
private fun TarjetaReciboAppleWallet(
    venta: Venta,
    imprimiendoTicket: Boolean,
    errorImpresion: String?,
    mensajeImpresion: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (FDColors.isDark) Color(0xFF222224) else Color(0xFFFAFAFC),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cliente",
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
                )
                Text(
                    text = venta.cliente.nombre.ifBlank { "Consumidor Final" },
                    fontFamily = InterPremium,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val metodoTexto = if (venta.pagos.isNotEmpty()) {
                venta.pagos.joinToString(", ") { it.nombreMetodo }
            } else "Contado"

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Forma de pago",
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
                )
                Text(
                    text = metodoTexto,
                    fontFamily = InterPremium,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                )
            }

            HorizontalDivider(
                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED),
                thickness = 0.5.dp
            )

            // Estado de la Impresión (Limpio y discreto con punto verde esmeralda)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                when {
                    imprimiendoTicket -> {
                        CargaApple(
                            size = 12.dp,
                            strokeWidth = 1.8.dp,
                            color = Color(0xFF0071E3)
                        )
                        Text(
                            text = "Enviando comprobante a la impresora…",
                            fontFamily = InterPremium,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                        )
                    }
                    errorImpresion == "pendiente" -> {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                        )
                        Text(
                            text = "No salió el papel. Comprobante guardado en Ventas del día.",
                            fontFamily = InterPremium,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                        )
                    }
                    mensajeImpresion == "enviado" -> {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(IosSystemGreen, CircleShape)
                        )
                        Text(
                            text = "Enviado a la impresora. Confirma que salió el papel.",
                            fontFamily = InterPremium,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = IosSystemGreen
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(IosSystemGreen, CircleShape)
                        )
                        Text(
                            text = "Ticket impreso en caja",
                            fontFamily = InterPremium,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IosSystemGreen
                        )
                    }
                }
            }
        }
    }
}


