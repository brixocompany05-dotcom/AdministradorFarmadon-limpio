package com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.VentaSuspendida
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import java.util.Locale

@Composable
fun DialogoConflictoReanudacion(
    ventaSuspendida: VentaSuspendida,
    itemsCarritoActual: Int,
    totalCarritoActual: Double,
    simboloMoneda: String,
    estaProcesando: Boolean = false,
    onDismiss: () -> Unit,
    onVaciarYReanudar: () -> Unit,
    onAnadirACarrito: () -> Unit
) {
    POSSideSheet(
        visible = true,
        onClose = { if (!estaProcesando) onDismiss() },
        cerrable = !estaProcesando,
        titulo = "Reanudar Venta en Espera",
        subtitulo = "Ya tienes productos en el carrito actual",
        ancho = 560.dp,
        acciones = {
            TextButton(
                onClick = onDismiss,
                enabled = !estaProcesando,
                modifier = Modifier.weight(1f)
            ) {
                Text("Volver", style = FDType.Label.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp), color = if (estaProcesando) FDColors.TextTertiary else FDColors.TextSecondary)
            }
        },
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Resumen comparativo
                Surface(
                    color = FDColors.InputBackground,
                    shape = FDShapes.Small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("EN EL CARRITO HOY", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.TextTertiary)
                            Spacer(Modifier.height(2.dp))
                            Text("$itemsCarritoActual productos", style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp), color = FDColors.TextPrimary)
                            Text("$simboloMoneda ${String.format(Locale.US, "%.2f", totalCarritoActual)}", style = FDType.Numeric.copy(fontSize = 12.sp), color = FDColors.TextSecondary)
                        }
                        Box(modifier = Modifier.width(1.dp).height(40.dp).background(FDColors.Border))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("VENTA PAUSADA", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.TextTertiary)
                            Spacer(Modifier.height(2.dp))
                            Text("${ventaSuspendida.items.size} productos", style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp), color = FDColors.TextPrimary)
                            Text("$simboloMoneda ${String.format(Locale.US, "%.2f", ventaSuspendida.total)}", style = FDType.Numeric.copy(fontSize = 12.sp), color = FDColors.TextSecondary)
                        }
                    }
                }

                Text(
                    "¿Cómo deseas continuar con esta venta?",
                    style = FDType.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                    color = FDColors.TextPrimary
                )

                // Opción A: Vaciar y Reanudar
                Surface(
                    onClick = { if (!estaProcesando) onVaciarYReanudar() },
                    shape = FDShapes.Small,
                    color = FDColors.Surface,
                    border = BorderStroke(1.dp, FDColors.Border),
                    enabled = !estaProcesando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(FDColors.Error.copy(alpha = 0.1f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = FDColors.Error, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "DESCARTAR EL CARRITO ACTUAL Y REANUDAR",
                                style = FDType.Body.copy(fontWeight = FontWeight.Black, fontSize = 13.sp),
                                color = if (estaProcesando) FDColors.Error.copy(alpha = 0.4f) else FDColors.Error
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Borra los $itemsCarritoActual productos que tienes ahora y carga la venta pausada.",
                                style = FDType.Caption.copy(fontSize = 11.sp),
                                color = if (estaProcesando) FDColors.TextTertiary else FDColors.TextSecondary
                            )
                        }
                    }
                }

                // Opción B: Añadir al carrito actual
                Surface(
                    onClick = { if (!estaProcesando) onAnadirACarrito() },
                    shape = FDShapes.Small,
                    color = FDColors.Surface,
                    border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.4f)),
                    enabled = !estaProcesando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(FDColors.Primary.copy(alpha = 0.1f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = null, tint = FDColors.Primary, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "AÑADIR A LA VENTA ACTUAL",
                                style = FDType.Body.copy(fontWeight = FontWeight.Black, fontSize = 13.sp),
                                color = if (estaProcesando) FDColors.Primary.copy(alpha = 0.4f) else FDColors.Primary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Une los productos de la venta pausada sumándolos al carrito actual.",
                                style = FDType.Caption.copy(fontSize = 11.sp),
                                color = if (estaProcesando) FDColors.TextTertiary else FDColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    )
}
