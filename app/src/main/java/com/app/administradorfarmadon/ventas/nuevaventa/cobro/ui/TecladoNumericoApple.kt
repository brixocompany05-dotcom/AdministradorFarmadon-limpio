package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Teclado Numérico Táctil Integrado estilo Apple (SSOT Padre-Hijos - Regla R25):
 *
 * Componente único y reutilizable para:
 * 1. Cobro en efectivo (con punto decimal y denominaciones).
 * 2. Tipeo de DNI / RUC en comprobantes (con autocierre inteligente y botón Listo).
 *
 * Características:
 * - Marco biselado Apple con relieve independiente para no confundir la vista.
 * - Vibración háptica suave en cada pulsación.
 * - Cero invocación al teclado virtual del sistema operativo Android.
 */
@Composable
fun TecladoNumericoApple(
    titulo: String = "TECLADO TÁCTIL",
    permiteDecimal: Boolean = true,
    textoAccionDerecha: String = "Borrar todo",
    onAccionDerecha: (() -> Unit)? = null,
    textoAccionSecundaria: String? = null,
    onAccionSecundaria: (() -> Unit)? = null,
    mostrarCabecera: Boolean = true,
    alturaTecla: androidx.compose.ui.unit.Dp = 30.dp,
    onTecla: (String) -> Unit,
    onBorrar: () -> Unit,
    onLimpiar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val vibrarSuave: () -> Unit = remember(haptic, view) {
        {
            try {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            } catch (_: Exception) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    Surface(
        color = if (FDColors.isDark) Color(0xFF1E1E20) else Color(0xFFF6F6F9),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Cabecera superior del teclado (opcional para ahorrar espacio en cobro directo)
            if (mostrarCabecera) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.acento)
                        )
                        Text(
                            text = titulo,
                            style = TextStyle(
                                fontFamily = InterPremium,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = EstiloApple.textoSecundario
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (textoAccionSecundaria != null && onAccionSecundaria != null) {
                            Text(
                                text = textoAccionSecundaria,
                                style = TextStyle(
                                    fontFamily = InterPremium,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.2).sp
                                ),
                                color = EstiloApple.rojo,
                                modifier = Modifier.clickable {
                                    vibrarSuave()
                                    onAccionSecundaria()
                                }
                            )
                        }

                        Text(
                            text = textoAccionDerecha,
                            style = TextStyle(
                                fontFamily = InterPremium,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = if (textoAccionDerecha.contains("Listo", ignoreCase = true)) EstiloApple.acento else EstiloApple.rojo,
                            modifier = Modifier.clickable {
                                vibrarSuave()
                                if (onAccionDerecha != null) {
                                    onAccionDerecha()
                                } else {
                                    onLimpiar()
                                }
                            }
                        )
                    }
                }
            }

            val filasTeclado = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf(if (permiteDecimal) "." else "CHECK", "0", "BACKSPACE")
            )

            filasTeclado.forEach { fila ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    fila.forEach { tecla ->
                        val esBackspace = tecla == "BACKSPACE"
                        val esCheck = tecla == "CHECK"

                        val containerColor = when {
                            esBackspace -> if (FDColors.isDark) Color(0xFF28282B) else Color(0xFFECECEF)
                            esCheck -> if (FDColors.isDark) Color(0xFF1E3A2F) else Color(0xFFE8F8EE)
                            else -> if (FDColors.isDark) Color(0xFF2A2A2D) else Color.White
                        }

                        Surface(
                            onClick = {
                                vibrarSuave()
                                when {
                                    esBackspace -> onBorrar()
                                    esCheck -> onAccionDerecha?.invoke()
                                    else -> onTecla(tecla)
                                }
                            },
                            color = containerColor,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                0.5.dp,
                                if (esCheck) EstiloApple.verde.copy(alpha = 0.5f) else EstiloApple.bordeTarjeta
                            ),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(alturaTecla)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                when {
                                    esBackspace -> {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = "Borrar",
                                            tint = EstiloApple.textoSecundario,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    esCheck -> {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Listo",
                                            tint = EstiloApple.verde,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = tecla,
                                            style = TextStyle(
                                                fontFamily = InterPremium,
                                                fontSize = if (tecla == ".") 20.sp else 17.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = (-0.3).sp
                                            ),
                                            color = EstiloApple.textoTitulo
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
}
