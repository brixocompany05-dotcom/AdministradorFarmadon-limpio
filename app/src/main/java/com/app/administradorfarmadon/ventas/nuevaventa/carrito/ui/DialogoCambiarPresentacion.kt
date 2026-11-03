package com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import com.app.administradorfarmadon.ventas.nuevaventa.logica.SugerenciaPresentacion
import java.util.Locale

/**
 * Diálogo espacioso y cómodo para seleccionar una presentación alternativa cuando la elegida previamente se queda sin stock físico.
 */
@Composable
fun DialogoCambiarPresentacion(
    item: ItemVenta,
    sugerencias: List<SugerenciaPresentacion>,
    simboloMoneda: String,
    onDismiss: () -> Unit,
    onSeleccionar: (String) -> Unit
) {
    var seleccionadaId by remember { mutableStateOf(sugerencias.firstOrNull()?.presentacionId ?: "") }

    POSSideSheet(
        visible = true,
        onClose = onDismiss,
        titulo = "Cambiar Presentación",
        subtitulo = "${item.nombreProducto} • Previa: ${item.presentacionNombre} (Sin stock)",
        ancho = 560.dp,
        acciones = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                shape = FDShapes.Small,
                border = BorderStroke(1.dp, FDColors.Border)
            ) {
                Text("Cancelar", color = FDColors.TextSecondary)
            }

            Button(
                onClick = {
                    if (seleccionadaId.isNotBlank()) {
                        onSeleccionar(seleccionadaId)
                    }
                },
                enabled = seleccionadaId.isNotBlank(),
                modifier = Modifier
                    .weight(1.5f)
                    .height(42.dp),
                shape = FDShapes.Small,
                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
            ) {
                Text(
                    "Cambiar presentación",
                    style = FDType.Label.copy(fontWeight = FontWeight.Black)
                )
            }
        },
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "Selecciona una de las presentaciones disponibles con stock en farmacia:",
                    style = FDType.Caption.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    sugerencias.forEach { sug ->
                        val estaSeleccionada = sug.presentacionId == seleccionadaId
                        Surface(
                            onClick = { seleccionadaId = sug.presentacionId },
                            shape = FDShapes.Small,
                            color = if (estaSeleccionada) FDColors.SurfaceElevated else FDColors.Surface,
                            border = BorderStroke(
                                if (estaSeleccionada) 1.5.dp else 1.dp,
                                if (estaSeleccionada) FDColors.Primary else FDColors.Border
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    RadioButton(
                                        selected = estaSeleccionada,
                                        onClick = { seleccionadaId = sug.presentacionId },
                                        colors = RadioButtonDefaults.colors(
                                            selectedColor = FDColors.Primary,
                                            unselectedColor = FDColors.TextTertiary
                                        ),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = sug.nombre,
                                            style = FDType.Body.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = if (estaSeleccionada) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                        Text(
                                            text = "Stock disponible: ${sug.stockDisponible} unidades",
                                            style = FDType.Caption.copy(fontSize = 11.5.sp),
                                            color = FDColors.TextSecondary
                                        )
                                    }
                                }

                                Text(
                                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", sug.precioVenta)}",
                                    style = FDType.Numeric.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Black
                                    ),
                                    color = FDColors.TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}
