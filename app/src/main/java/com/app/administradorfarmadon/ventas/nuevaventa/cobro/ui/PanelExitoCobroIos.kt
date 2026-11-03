package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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

/**
 * Panel de éxito post-cobro estilo Apple iPadOS / Apple Pay (R18, R22).
 * Diseñado con responsabilidades modulares (Reglas R4 y R23):
 * - Checkmark elástico con física de resorte (spring)
 * - Hero de monto con tipografía Apple inmaculada
 * - Recibo digital tipo Apple Wallet con estado de impresión en vivo
 * - Botonera ergonómica sin el '+' con contraste certificado
 */
@Composable
fun PanelExitoCobroIos(
    venta: Venta,
    simboloMoneda: String,
    imprimiendoTicket: Boolean = false,
    errorImpresion: String? = null,
    mensajeImpresion: String? = null,
    onNuevaVenta: () -> Unit,
    onVerVenta: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val circleScale = remember { Animatable(0.2f) }
    val circleAlpha = remember { Animatable(0f) }
    val pulseScale = remember { Animatable(0.8f) }
    val pulseAlpha = remember { Animatable(0.45f) }
    val checkProgress = remember { Animatable(0f) }
    val contentAlpha = remember { Animatable(0f) }
    val contentSlide = remember { Animatable(22f) }

    LaunchedEffect(venta.id) {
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
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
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

            Spacer(Modifier.weight(1f))

            // 3. Botonera de acción principal y secundaria
            BotoneraAccionSiguienteVenta(
                onNuevaVenta = onNuevaVenta,
                onVerVenta = onVerVenta,
                imprimiendoTicket = imprimiendoTicket
            )
        }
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
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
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

/**
 * Botonera de acciones: Iniciar siguiente venta (cápsula 48dp sin '+') y detalle secundario
 */
@Composable
private fun BotoneraAccionSiguienteVenta(
    onNuevaVenta: () -> Unit,
    onVerVenta: (() -> Unit)?,
    imprimiendoTicket: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onNuevaVenta,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF000000),
                contentColor = if (FDColors.isDark) Color(0xFF000000) else Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text(
                text = "Iniciar siguiente venta",
                fontFamily = InterPremium,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
        }

        // Botón secundario discreto
        if (onVerVenta != null && !imprimiendoTicket) {
            Surface(
                onClick = onVerVenta,
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Ver detalle en Ventas del día",
                        fontFamily = InterPremium,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                    )
                }
            }
        }
    }
}
