package com.app.administradorfarmadon.ventas.cierrecaja.apertura.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.*
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.clicRepetibleAlMantener
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

/**
 * Tarjeta Única de Apertura de Turno estilo Apple iPadOS Puro (R18, R24, R25, R29).
 * - Diseño Premium Apple Cash: Cero cajas grises anidadas ni marcos de calculadora toscos.
 * - Monto Flotante Heroico: La cifra S/ 0.00 flota limpia con presencia tipográfica y cursor pulsante.
 * - Teclado Táctil Fluido estilo Passcode de iPad: Teclas squircles táctiles con respuesta háptica.
 * - Un solo paso directo: El cajero digita y presiona "Abrir Turno" en azul Apple (#0071E3).
 */
@Composable
fun PanelAperturaTurnoApple(
    simboloMoneda: String,
    procesando: Boolean,
    onConfirmar: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val vibrarSuave: () -> Unit = remember(view) {
        {
            try {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            } catch (_: Exception) {}
        }
    }

    var bufferMonto by remember { mutableStateOf("0") }
    val tecladoEnPantallaHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit, tecladoEnPantallaHabilitado) {
        kotlinx.coroutines.delay(80)
        try { focusRequester.requestFocus() } catch (_: Exception) {}
    }

    fun aplicarTecla(tecla: String) {
        vibrarSuave()
        when (tecla) {
            "BACKSPACE" -> {
                bufferMonto = if (bufferMonto.length > 1) {
                    bufferMonto.dropLast(1)
                } else {
                    "0"
                }
            }
            "." -> {
                if (!bufferMonto.contains(".")) {
                    bufferMonto = if (bufferMonto.isEmpty()) "0." else "$bufferMonto."
                }
            }
            else -> {
                if (bufferMonto == "0") {
                    bufferMonto = tecla
                } else if (bufferMonto.contains(".")) {
                    val partes = bufferMonto.split(".")
                    if ((partes.getOrNull(1)?.length ?: 0) < 2) {
                        bufferMonto += tecla
                    }
                } else if (bufferMonto.length < 6) {
                    bufferMonto += tecla
                }
            }
        }
    }

    val montoDisplay = remember(bufferMonto) {
        if (!bufferMonto.contains(".")) {
            "$bufferMonto.00"
        } else {
            val partes = bufferMonto.split(".")
            val dec = partes.getOrElse(1) { "" }
            when (dec.length) {
                0 -> "${partes[0]}."
                1 -> "${partes[0]}.${dec}0"
                else -> bufferMonto
            }
        }
    }

    val fondoParsed = remember(bufferMonto) {
        bufferMonto.toDoubleOrNull() ?: 0.0
    }
    val fondoValido = fondoParsed >= 0.0

    // Animación de parpadeo suave del cursor
    val cursorTransition = rememberInfiniteTransition(label = "cursor")
    val cursorAlpha by cursorTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )

    Surface(
        modifier = modifier
            .widthIn(max = 390.dp)
            .fillMaxWidth()
            .heightIn(max = 720.dp)
            .padding(horizontal = 16.dp, vertical = 20.dp)
            .focusRequester(focusRequester)
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                try { focusRequester.requestFocus() } catch (_: Exception) {}
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && !procesando) {
                    val unicode = event.nativeKeyEvent.unicodeChar
                    when (event.key) {
                        Key.Zero, Key.NumPad0 -> { aplicarTecla("0"); true }
                        Key.One, Key.NumPad1 -> { aplicarTecla("1"); true }
                        Key.Two, Key.NumPad2 -> { aplicarTecla("2"); true }
                        Key.Three, Key.NumPad3 -> { aplicarTecla("3"); true }
                        Key.Four, Key.NumPad4 -> { aplicarTecla("4"); true }
                        Key.Five, Key.NumPad5 -> { aplicarTecla("5"); true }
                        Key.Six, Key.NumPad6 -> { aplicarTecla("6"); true }
                        Key.Seven, Key.NumPad7 -> { aplicarTecla("7"); true }
                        Key.Eight, Key.NumPad8 -> { aplicarTecla("8"); true }
                        Key.Nine, Key.NumPad9 -> { aplicarTecla("9"); true }
                        Key.Period, Key.NumPadDot, Key.Comma -> { aplicarTecla("."); true }
                        Key.Backspace -> { aplicarTecla("BACKSPACE"); true }
                        Key.Delete -> { bufferMonto = "0"; true }
                        Key.Enter, Key.NumPadEnter -> {
                            if (fondoValido) onConfirmar(fondoParsed)
                            true
                        }
                        else -> when {
                            unicode in '0'.code..'9'.code -> {
                                aplicarTecla(unicode.toChar().toString())
                                true
                            }
                            unicode == '.'.code || unicode == ','.code -> {
                                aplicarTecla(".")
                                true
                            }
                            else -> false
                        }
                    }
                } else false
            },
        shape = RoundedCornerShape(32.dp),
        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)),
        shadowElevation = 20.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, end = 16.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                BotonGuiaDirecta(tutorialId = "caja_abrir_turno")
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            // 1. Icono Glyph Apple Resplandeciente
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF0071E3),
                shadowElevation = 8.dp,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.VpnKey,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 2. Título y Subtítulo con Tipografía San Francisco / Inter Pura
            Text(
                text = "Apertura de Turno",
                fontFamily = InterPremium,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = if (FDColors.isDark) Color.White else Color(0xFF1D1D1F),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Fondo inicial en efectivo para iniciar el día",
                fontFamily = InterPremium,
                fontSize = 12.sp,
                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
                textAlign = TextAlign.Center
            )

            // 3. Monto Heroico Flotante estilo Apple Cash (Cero Cajas Anidadas)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(top = 18.dp, bottom = 22.dp)
            ) {
                Text(
                    text = simboloMoneda,
                    fontFamily = InterPremium,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF8E8E93),
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = montoDisplay,
                    fontFamily = InterPremium,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp,
                    color = if (FDColors.isDark) Color.White else Color(0xFF1D1D1F)
                )
                Spacer(Modifier.width(4.dp))
                // Cursor azul Apple
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(34.dp)
                        .background(Color(0xFF0071E3).copy(alpha = cursorAlpha), CircleShape)
                )
            }

            // 4. Teclado Numérico Fluido estilo Passcode de iPad (se oculta si el usuario desactivó el teclado en pantalla)
            if (tecladoEnPantallaHabilitado) {
                val filasTeclas = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf(".", "0", "BACKSPACE")
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    filasTeclas.forEach { fila ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            fila.forEach { tecla ->
                                val esBackspace = tecla == "BACKSPACE"
                                val modInteraccionTecla = if (esBackspace) {
                                    Modifier.clicRepetibleAlMantener(habilitado = !procesando) {
                                        aplicarTecla(tecla)
                                    }
                                } else {
                                    Modifier.clickable(enabled = !procesando) {
                                        aplicarTecla(tecla)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .then(modInteraccionTecla)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (esBackspace) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = "Borrar",
                                                tint = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else if (tecla == ".") {
                                            Text(
                                                text = "·",
                                                fontFamily = InterPremium,
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (FDColors.isDark) Color.White else Color(0xFF1D1D1F)
                                            )
                                        } else {
                                            Text(
                                                text = tecla,
                                                fontFamily = InterPremium,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (FDColors.isDark) Color.White else Color(0xFF1D1D1F)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Digita el monto con tu teclado físico",
                    fontFamily = InterPremium,
                    fontSize = 12.sp,
                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            }

            HorizontalDivider(
                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
                thickness = 0.5.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = { onConfirmar(fondoParsed) },
                    enabled = !procesando && fondoValido,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0071E3),
                        disabledContainerColor = Color(0xFF0071E3).copy(alpha = 0.4f)
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 4.dp,
                        pressedElevation = 0.dp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    if (procesando) {
                        CargaApple(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            size = 18.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Abriendo...",
                            fontFamily = InterPremium,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Abrir Turno",
                                fontFamily = InterPremium,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
