package com.app.administradorfarmadon.ventas.devoluciones.cambio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemCambioNuevo
import java.util.Locale

/**
 * Fila interactiva para el producto nuevo seleccionado en un cambio.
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
    Surface(
        color = FDColors.Primary.copy(alpha = 0.05f),
        shape = FDShapes.Small,
        border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Top Row: Product Title & Quitar Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.nombreProducto,
                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${item.presentacionNombre} · P.U. $simbolo ${String.format(Locale.US, "%.2f", item.precioUnitario)}",
                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = onQuitar, enabled = !bloqueado, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp), tint = FDColors.TextTertiary)
                }
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.2f))

            // Middle Row: Quantity Selector & Subtotal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onRestar,
                        enabled = !bloqueado,
                        color = FDColors.InputBackground,
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Remove, null, modifier = Modifier.size(12.dp))
                        }
                    }
                    Text(
                        "${item.cantidad}",
                        style = FDType.Numeric.copy(fontSize = 14.sp, fontWeight = FontWeight.Black),
                        color = FDColors.Primary,
                        modifier = Modifier.widthIn(min = 20.dp),
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        onClick = onSumar,
                        enabled = !bloqueado,
                        color = FDColors.Primary.copy(alpha = 0.1f),
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(12.dp), tint = FDColors.Primary)
                        }
                    }
                }

                Text(
                    "$simbolo ${String.format(Locale.US, "%.2f", item.subtotal)}",
                    style = FDType.Numeric.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Bottom Row (if prescription required)
            if (item.requiereReceta) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Checkbox(checked = item.recetaVerificada, onCheckedChange = onReceta, enabled = !bloqueado)
                    Text(
                        "Receta verificada",
                        style = FDType.Caption.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (item.recetaVerificada) FDColors.Success else FDColors.Warning
                        )
                    )
                }
            }
        }
    }
}
