package com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import java.util.Locale
import kotlin.math.abs

/**
 * Diálogo de confirmación de cierre estilo Apple (index.html):
 * - Modal centrado con esquinas redondeadas de 18dp
 * - Encabezado limpio con pregunta y texto explicativo
 * - Tarjeta inset con Total contado, Esperado y Diferencia
 * - Botones Apple: "Volver" secundario y "Confirmar cierre" azul primario
 */
@Composable
fun DialogoConfirmarCierre(
    simboloMoneda: String = "S/",
    esperado: Double,
    contado: Double,
    diferencia: Double,
    observaciones: String,
    procesando: Boolean,
    error: String?,
    ventasEnPausa: Int = 0,
    sesionId: String = "1042",
    cajaNombre: String = "A1",
    onDismiss: () -> Unit,
    onConfirmar: () -> Unit
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    val puedeConfirmar = !procesando && ventasEnPausa == 0

    Dialog(
        onDismissRequest = { if (!procesando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)),
            shadowElevation = 0.dp,
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(0.92f)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // TÍTULO Y LEAD
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "¿Cerrar el turno #${sesionId.takeLast(4).ifBlank { "1042" }}?",
                        fontFamily = InterPremium,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp,
                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                    )
                    Text(
                        text = "Se cerrará la caja $cajaNombre con el conteo actual. No podrás registrar ventas hasta abrir un turno nuevo.",
                        fontFamily = InterPremium,
                        fontSize = 13.5.sp,
                        color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
                        lineHeight = 18.sp
                    )
                }

                // ADVERTENCIA DE VENTAS EN PAUSA
                if (ventasEnPausa > 0) {
                    Surface(
                        color = if (FDColors.isDark) Color(0xFF332000) else Color(0xFFFFF9E6),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.5.dp, Color(0xFFFF9500).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tienes $ventasEnPausa venta${if (ventasEnPausa == 1) "" else "s"} en pausa. Resuélvela${if (ventasEnPausa == 1) "" else "s"} en Nueva Venta antes de cerrar.",
                            fontFamily = InterPremium,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFB45309),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // ERROR EN CASO DE FALLO
                if (error != null) {
                    Surface(
                        color = if (FDColors.isDark) Color(0xFF330B0B) else Color(0xFFFFF0F0),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.5.dp, Color(0xFFFF3B30).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = error,
                            fontFamily = InterPremium,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFFF3B30),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // TARJETA DE RESUMEN DEL DIÁLOGO (dialog-summary)
                Surface(
                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE8E8ED)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilaDialogoResumen(
                            label = "Total contado",
                            valor = formatearMoneda(contado)
                        )
                        FilaDialogoResumen(
                            label = "Esperado en gaveta",
                            valor = formatearMoneda(esperado)
                        )
                        val colorDif = when {
                            abs(diferencia) < 0.01 -> if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF34C759)
                            diferencia < 0 -> if (FDColors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
                            else -> if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFFF9500)
                        }
                        FilaDialogoResumen(
                            label = "Diferencia",
                            valor = if (diferencia == 0.0) formatearMoneda(0.0) else (if (diferencia < 0) "−" else "+") + formatearMoneda(abs(diferencia)),
                            valorColor = colorDif,
                            esBold = true
                        )
                    }
                }

                // NOTA SI HAY OBSERVACIONES
                if (observaciones.isNotBlank()) {
                    Text(
                        text = "Observación: \"$observaciones\"",
                        fontFamily = InterPremium,
                        fontSize = 12.sp,
                        color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                    )
                }

                Spacer(Modifier.height(4.dp))

                // BOTONES DE ACCIÓN (dialog-actions)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !procesando,
                        shape = CircleShape,
                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                        ),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text(
                            text = "Volver",
                            fontFamily = InterPremium,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(Modifier.width(10.dp))

                    Button(
                        onClick = onConfirmar,
                        enabled = puedeConfirmar,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0071E3),
                            disabledContainerColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
                            contentColor = Color.White,
                            disabledContentColor = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                        ),
                        modifier = Modifier.height(42.dp)
                    ) {
                        if (procesando) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Confirmando...",
                                fontFamily = InterPremium,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = "Confirmar cierre",
                                fontFamily = InterPremium,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaDialogoResumen(
    label: String,
    valor: String,
    valorColor: Color? = null,
    esBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = InterPremium,
            fontSize = 13.5.sp,
            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
        )
        Text(
            text = valor,
            fontFamily = InterPremium,
            fontSize = 14.sp,
            fontWeight = if (esBold) FontWeight.SemiBold else FontWeight.Medium,
            color = valorColor ?: (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F))
        )
    }
}
