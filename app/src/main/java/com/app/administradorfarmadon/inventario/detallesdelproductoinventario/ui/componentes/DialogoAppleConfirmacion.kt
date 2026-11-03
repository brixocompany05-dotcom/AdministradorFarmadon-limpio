package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

/**
 * Diálogo modal de confirmación con estética Apple (iOS / iPadOS HIG).
 *
 * Presenta una silueta esbelta con esquinas de 22dp, borde hairline translúcido, badge de icono
 * en squircle suave y botones de acción tipo píldora de alta diferenciación ergonómica.
 * Reemplaza el AlertDialog estándar de Material Design por una experiencia enterprise de alta gama.
 *
 * @param titulo Título de la acción en tipografía SF/Inter destacada.
 * @param mensaje Descripción clara y humana del impacto de la acción.
 * @param detalleAdicional Nota contextual opcional dentro de una cápsula sutil.
 * @param textoConfirmar Etiqueta del botón de confirmación (ej: "Descartar cambios").
 * @param textoCancelar Etiqueta del botón de cancelación (ej: "Continuar editando").
 * @param esDestructivo true si la acción descarta o borra datos (botón rojo); false si es confirmación constructiva.
 * @param icono Vector de icono a mostrar en la cabecera del diálogo.
 * @param onConfirmar Callback ejecutado al confirmar la acción.
 * @param onCancelar Callback ejecutado al cancelar o descartar el diálogo.
 */
@Composable
fun DialogoAppleConfirmacion(
    titulo: String,
    mensaje: String,
    detalleAdicional: String? = null,
    textoConfirmar: String = "Descartar cambios",
    textoCancelar: String = "Continuar editando",
    esDestructivo: Boolean = true,
    icono: ImageVector = Icons.Outlined.DeleteOutline,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit
) {
    val isDark = FDColors.isDark
    val accentColor = if (esDestructivo) Color(0xFFFF3B30) else FDColors.Primary
    val accentSubtle = if (esDestructivo) Color(0xFFFF3B30).copy(alpha = 0.12f) else FDColors.Primary.copy(alpha = 0.12f)

    Dialog(
        onDismissRequest = onCancelar,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isDark) 0.70f else 0.45f))
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 320.dp, max = 360.dp)
                    .clip(RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = if (isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF),
                border = BorderStroke(
                    0.5.dp,
                    if (isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)
                ),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Badge de icono estilo Apple Squircle
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(accentSubtle)
                            .border(0.5.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icono,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    // Título y Mensaje con tipografía Inter/Apple
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = titulo,
                            style = TextStyle(
                                fontFamily = InterPremium,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                letterSpacing = (-0.3).sp,
                                color = FDColors.TextPrimary
                            ),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = mensaje,
                            style = TextStyle(
                                fontFamily = InterPremium,
                                fontWeight = FontWeight.Normal,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = FDColors.TextSecondary
                            ),
                            textAlign = TextAlign.Center
                        )
                    }

                    // Cápsula de detalle contextual (opcional)
                    if (detalleAdicional != null) {
                        Surface(
                            color = if (isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.5.dp, if (isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = detalleAdicional,
                                style = TextStyle(
                                    fontFamily = InterPremium,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FDColors.TextTertiary
                                ),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Botones de acción estilo Apple HIG
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Acción principal destacada (Píldora roja destructiva o acento constructivo)
                        Button(
                            onClick = onConfirmar,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (esDestructivo) Color(0xFFFF3B30) else FDColors.Primary,
                                contentColor = if (esDestructivo) Color.White else FDColors.PrimaryText
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 2.dp)
                        ) {
                            Text(
                                text = textoConfirmar,
                                style = TextStyle(
                                    fontFamily = InterPremium,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    letterSpacing = (-0.2).sp
                                )
                            )
                        }

                        // Acción secundaria suave (Píldora neutra Apple)
                        Surface(
                            onClick = onCancelar,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                            border = BorderStroke(0.5.dp, if (isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA))
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = textoCancelar,
                                    style = TextStyle(
                                        fontFamily = InterPremium,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.5.sp,
                                        letterSpacing = (-0.2).sp,
                                        color = FDColors.TextPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
