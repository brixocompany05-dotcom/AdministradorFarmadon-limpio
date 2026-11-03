package com.app.administradorfarmadon.ventas.ventasdia.listado.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fila interactiva para la lista de Ventas del Día con diseño de tarjeta Apple Wallet (R18, R22).
 * Incluye:
 * - Cápsula de comprobante y monto destacado en números tabulares
 * - Cliente y hora del registro
 * - Chip visual con emoji del método de pago (📱 Yape / 💵 Efectivo / 💳 Tarjeta)
 * - Estado con punto de color suave (verde completada, rojo anulada)
 * - Borde activo en Azul Apple (#0071E3) al estar seleccionada
 */
@Composable
fun FilaVentaDia(
    venta: Venta,
    estaSeleccionada: Boolean,
    simboloMoneda: String,
    onClick: () -> Unit
) {
    val fmtHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val hora = if (venta.fechaHoraMs > 0) fmtHora.format(Date(venta.fechaHoraMs)) else "--:--"

    val (colorEstado, textoEstado) = when (venta.estado) {
        Venta.ESTADO_COMPLETADA -> Color(0xFF34C759) to "Completada"
        Venta.ESTADO_DEVOLUCION_PARCIAL -> Color(0xFFFF9F0A) to "Dev. parcial"
        Venta.ESTADO_DEVOLUCION_TOTAL -> Color(0xFFFF3B30) to "Dev. total"
        Venta.ESTADO_ANULADA -> Color(0xFFFF3B30) to "Anulada"
        else -> Color(0xFF8E8E93) to venta.estado
    }

    // Identificar el método de cobro predominante con su emoji
    val metodoPredominante = venta.pagos.firstOrNull()?.nombreMetodo?.lowercase(Locale.getDefault()) ?: "efectivo"
    val (emojiMetodo, labelMetodo, colorMetodo, fondoMetodo) = when {
        metodoPredominante.contains("yape") -> {
            Quad("📱", "Yape QR", Color(0xFF7A0C7B), if (FDColors.isDark) Color(0xFF2D0B2E) else Color(0xFFF9EBF9))
        }
        metodoPredominante.contains("tarjeta") || metodoPredominante.contains("pos") -> {
            Quad("💳", "Tarjeta", Color(0xFF0071E3), if (FDColors.isDark) Color(0xFF14243B) else Color(0xFFEBF5FF))
        }
        metodoPredominante.contains("plin") -> {
            Quad("📱", "Plin QR", Color(0xFF0091FF), if (FDColors.isDark) Color(0xFF14243B) else Color(0xFFEBF5FF))
        }
        else -> {
            Quad("💵", "Efectivo", Color(0xFF34C759), if (FDColors.isDark) Color(0xFF1A3320) else Color(0xFFE8F5E9))
        }
    }

    Surface(
        onClick = onClick,
        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (estaSeleccionada) 1.5.dp else 0.5.dp,
            color = if (estaSeleccionada) Color(0xFF0071E3) else (if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA))
        ),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // FILA SUPERIOR: Cápsula de comprobante + Monto total
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (FDColors.isDark) Color(0xFF242426) else Color(0xFFF5F5F7),
                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA))
                ) {
                    Text(
                        text = "${venta.tipoComprobante.uppercase()} ${venta.numeroCompleto}".trim(),
                        fontFamily = InterPremium,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp,
                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", venta.total)}",
                    fontFamily = InterPremium,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                )
            }

            // FILA MEDIA: Cliente + Hora
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = venta.cliente.nombre.ifBlank { "Consumidor Final" },
                    fontFamily = InterPremium,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Text(
                    text = hora,
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                )
            }

            HorizontalDivider(
                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFEBEBED),
                thickness = 0.5.dp
            )

            // FILA INFERIOR: Chip de método con emoji + Punto de estado
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Chip de método
                Surface(
                    shape = CircleShape,
                    color = fondoMetodo
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(text = emojiMetodo, fontSize = 10.sp)
                        Text(
                            text = labelMetodo,
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colorMetodo
                        )
                    }
                }

                // Estado con punto suave
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(colorEstado, CircleShape)
                    )
                    Text(
                        text = textoEstado,
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colorEstado
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
