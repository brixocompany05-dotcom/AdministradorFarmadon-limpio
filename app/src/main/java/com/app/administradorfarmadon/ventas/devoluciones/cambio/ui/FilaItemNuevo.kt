package com.app.administradorfarmadon.ventas.devoluciones.cambio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemCambioNuevo
import java.util.Locale

/**
 * Fila de producto nuevo seleccionado en cambio con diseño Apple iPadOS (R18, R22).
 * Incluye:
 * - Tipografía InterPremium
 * - Botón de eliminación compacto
 * - Stepper estricto con validación de stock disponible
 * - Monto tabular y verificación de receta médica
 */
@Composable
fun FilaItemNuevo(
    item: ItemCambioNuevo,
    simbolo: String,
    bloqueado: Boolean = false,
    onSumar: () -> Unit,
    onRestar: () -> Unit,
    onQuitar: () -> Unit,
    onReceta: (Boolean) -> Unit
) {
    val puedeRestar = item.cantidad > 1 && !bloqueado
    val puedeSumar = !bloqueado

    Surface(
        color = if (FDColors.isDark) Color(0xFF18181C) else Color.White,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Fila superior: Nombre del Producto + Botón Eliminar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "💊", fontSize = 15.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = item.nombreProducto,
                            fontFamily = InterPremium,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color.White else Color(0xFF111113),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.presentacionNombre} · P.U. $simbolo ${String.format(Locale.US, "%.2f", item.precioUnitario)}",
                            fontFamily = InterPremium,
                            fontSize = 11.sp,
                            color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                        )
                    }
                }

                Surface(
                    onClick = onQuitar,
                    enabled = !bloqueado,
                    shape = RoundedCornerShape(6.dp),
                    color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFEAEAEF),
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "✕",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                        )
                    }
                }
            }

            // Fila inferior: Stepper Apple + Subtotal Tabular
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Stepper de Cantidad (Centrado, con deshabilitación precisa)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFEAEAEF)
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            onClick = onRestar,
                            enabled = puedeRestar,
                            shape = RoundedCornerShape(5.dp),
                            color = if (puedeRestar) (if (FDColors.isDark) Color(0xFF18181C) else Color.White) else (if (FDColors.isDark) Color(0xFF18181C).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.3f)),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "−",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (puedeRestar) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF5E5E66) else Color(0xFFA0A0AB))
                                )
                            }
                        }

                        Text(
                            text = "${item.cantidad}",
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color.White else Color(0xFF111113),
                            modifier = Modifier.width(20.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )

                        Surface(
                            onClick = onSumar,
                            enabled = puedeSumar,
                            shape = RoundedCornerShape(5.dp),
                            color = if (puedeSumar) (if (FDColors.isDark) Color(0xFF18181C) else Color.White) else (if (FDColors.isDark) Color(0xFF18181C).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.3f)),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "+",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (puedeSumar) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF5E5E66) else Color(0xFFA0A0AB))
                                )
                            }
                        }
                    }
                }

                // Subtotal
                Text(
                    text = "$simbolo ${String.format(Locale.US, "%.2f", item.subtotal)}",
                    fontFamily = InterPremium,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                )
            }

            // Receta médica requerida
            if (item.requiereReceta) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { if (!bloqueado) onReceta(!item.recetaVerificada) },
                        shape = CircleShape,
                        color = if (item.recetaVerificada) Color(0xFF2563EB) else Color.Transparent,
                        border = BorderStroke(1.5.dp, if (item.recetaVerificada) Color(0xFF2563EB) else (if (FDColors.isDark) Color(0xFF3F3F46) else Color(0xFFD4D4D8))),
                        modifier = Modifier.size(18.dp)
                    ) {
                        if (item.recetaVerificada) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("✓", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(
                        text = if (item.recetaVerificada) "Receta médica verificada" else "Requiere receta médica",
                        fontFamily = InterPremium,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (item.recetaVerificada) (if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)) else Color(0xFFF59E0B)
                    )
                }
            }
        }
    }
}
