package com.app.administradorfarmadon.ventas.devoluciones.seleccion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import java.util.Locale

/**
 * Fila interactiva para seleccionar un ítem a devolver, su condición física y cantidad.
 */
@Composable
fun FilaItemDevolucion(
    item: ItemVenta,
    simbolo: String,
    seleccionado: Boolean,
    cantidadElegida: Int,
    habilitado: Boolean,
    condicion: String = "",
    bloqueado: Boolean = false,
    onCondicion: (String) -> Unit = {},
    onToggle: (Boolean) -> Unit,
    onSumar: () -> Unit,
    onRestar: () -> Unit
) {
    Surface(
        color = if (seleccionado) FDColors.Primary.copy(alpha = 0.05f) else FDColors.Surface,
        shape = FDShapes.Small,
        border = BorderStroke(1.dp, if (seleccionado) FDColors.Primary.copy(alpha = 0.6f) else FDColors.Border.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Fila 1: Checkbox + Información del Producto (ancho completo)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = seleccionado,
                    onCheckedChange = onToggle,
                    enabled = habilitado && !bloqueado
                )

                Spacer(Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.nombreProducto,
                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                        color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Pres: ${item.presentacionNombre}",
                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (item.cantidadDevolvible > 0) "${item.cantidadDevolvible} disp. (vendidas: ${item.cantidad})" else "Totalmente devuelto",
                        style = FDType.Caption.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (item.cantidadDevolvible > 0) FDColors.Success else FDColors.Error
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Fila 2: El precio en una fila sola sin texto que lo acompañe
            Text(
                "$simbolo ${String.format(Locale.US, "%.2f", item.precioUnitario)}",
                style = FDType.Numeric.copy(fontSize = 13.sp, fontWeight = FontWeight.Black),
                color = FDColors.Primary,
                maxLines = 1,
                softWrap = false
            )

            // Controles cuando está seleccionado
            if (seleccionado) {
                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.2f))

                // Fila 3: Solo botones de cantidad (sin texto "CANTIDAD A DEVOLVER:")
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
                                Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            "$cantidadElegida",
                            style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Black),
                            color = FDColors.Primary,
                            modifier = Modifier.widthIn(min = 24.dp),
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            onClick = { if (cantidadElegida < item.cantidadDevolvible) onSumar() },
                            enabled = !bloqueado && cantidadElegida < item.cantidadDevolvible,
                            color = FDColors.Primary.copy(alpha = 0.1f),
                            shape = CircleShape,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = FDColors.Primary)
                            }
                        }
                    }

                    val subtotalItem = item.precioUnitario * cantidadElegida
                    Text(
                        "$simbolo ${String.format(Locale.US, "%.2f", subtotalItem)}",
                        style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Black),
                        color = FDColors.TextPrimary
                    )
                }

                // Fila 4: Selector plegable (Dropdown Menu) para el estado físico
                var expandidoState by remember { mutableStateOf(false) }

                Box(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    Surface(
                        onClick = { if (!bloqueado) expandidoState = true },
                        enabled = !bloqueado,
                        color = if (condicion.isBlank()) FDColors.ErrorSubtle.copy(alpha = 0.5f) else FDColors.InputBackground,
                        shape = FDShapes.Small,
                        border = BorderStroke(
                            1.dp,
                            if (condicion.isBlank()) FDColors.Error.copy(alpha = 0.6f) else FDColors.Border.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val etiquetaMostrar = CondicionDevolucion.etiquetas()[condicion] ?: "Seleccionar estado del producto *"
                            Text(
                                text = etiquetaMostrar,
                                style = FDType.Body.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = if (condicion.isNotBlank()) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (condicion.isBlank()) FDColors.Error else FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = if (condicion.isBlank()) FDColors.Error else FDColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = expandidoState,
                        onDismissRequest = { expandidoState = false },
                        containerColor = FDColors.Surface
                    ) {
                        CondicionDevolucion.etiquetas().forEach { (clave, etiqueta) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        etiqueta,
                                        style = FDType.Body.copy(fontSize = 12.sp),
                                        color = FDColors.TextPrimary
                                    )
                                },
                                trailingIcon = if (condicion == clave) {
                                    { Icon(Icons.Default.Check, null, tint = FDColors.Success, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    expandidoState = false
                                    onCondicion(clave)
                                }
                            )
                        }
                    }
                }

                if (!CondicionDevolucion.esAptaParaReventa(condicion) && condicion.isNotBlank()) {
                    Text(
                        "Va a merma con rastro (no vuelve al stock vendible).",
                        style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.Warning
                    )
                }
            }
        }
    }
}
