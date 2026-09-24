package com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.GloboAlertaFlotante
import java.util.Locale

/**
 * Fila de ítem en el carrito con altura fija, uniforme y sobria (Enterprise SaaS).
 * Elimina distorsiones verticales, acordeones y colores alarmistas; ofrece acciones directas
 * de cambio de presentación en modal centrado cuando no hay existencias físicas.
 */
@Composable
fun FilaCarritoItem(
    item: ItemVenta,
    disponibilidad: DisponibilidadItemCarrito,
    simbolo: String,
    alertaFlotante: String? = null,
    alertaTimestamp: Long = 0L,
    onSumar: () -> Unit,
    onRestar: () -> Unit,
    onClickCantidad: () -> Unit,
    onSolicitarCambiarPresentacion: () -> Unit,
    onEliminar: () -> Unit,
    onDismissAlerta: () -> Unit = {},
    onToggleReceta: (Boolean) -> Unit = {}
) {
    val partesTrazabilidad = remember(item.loteSugerido, item.loteVencimientoSugerido, item.ubicacionAnaquel) {
        val lista = mutableListOf<String>()
        if (item.loteSugerido.isNotBlank()) {
            lista.add("Lote ${item.loteSugerido.trim()}")
        }
        if (item.loteVencimientoSugerido.isNotBlank()) {
            lista.add("Vence ${item.loteVencimientoSugerido.trim()}")
        }
        val estante = item.ubicacionAnaquel
            .replace(Regex("^(anaquel:?|estante:?)\\s*", RegexOption.IGNORE_CASE), "")
            .trim()
        if (estante.isNotBlank()) {
            lista.add("Estante $estante")
        }
        lista
    }

    val textoTrazabilidad = remember(partesTrazabilidad) {
        if (partesTrazabilidad.isNotEmpty()) {
            partesTrazabilidad.joinToString("  ·  ")
        } else {
            "Lote y estante por asignar"
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Fila 1: Nombre del producto + Botón Quitar discreto
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buildString {
                        append(item.nombreProducto)
                        if (item.presentacionNombre.isNotBlank() && !item.nombreProducto.contains(item.presentacionNombre, ignoreCase = true)) {
                            append(" · ")
                            append(item.presentacionNombre)
                        }
                    },
                    style = FDType.Body.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onEliminar,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Quitar del carrito",
                        modifier = Modifier.size(16.dp),
                        tint = FDColors.TextTertiary
                    )
                }
            }

            // Fila 2: Cuadro de Trazabilidad Unificado: Lote · Vence · Estante + Receta Neutral
            Surface(
                color = FDColors.InputBackground.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = FDColors.Primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = textoTrazabilidad,
                            style = FDType.Caption.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = FDColors.TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (item.requiereReceta) {
                        val verificada = item.recetaVerificada
                        Surface(
                            onClick = { onToggleReceta(!verificada) },
                            color = if (verificada) FDColors.Success.copy(alpha = 0.14f) else FDColors.Warning.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (verificada) FDColors.Success.copy(alpha = 0.45f) else FDColors.Warning.copy(alpha = 0.45f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    if (verificada) Icons.Default.CheckCircle else Icons.Default.MedicalServices,
                                    contentDescription = if (verificada) "Receta verificada, toca para quitar la marca" else "Toca para marcar receta verificada",
                                    tint = if (verificada) FDColors.Success else FDColors.Warning,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (verificada) "Verificada" else "Ver receta",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (verificada) FDColors.Success else FDColors.Warning
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Fila 3: Controles de cantidad o Acción de sustitución según Disponibilidad
            when (disponibilidad) {
                is DisponibilidadItemCarrito.PresentacionAgotada -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = FDColors.InputBackground.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "Sin stock",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FDColors.TextSecondary
                                    ),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }

                            OutlinedButton(
                                onClick = onSolicitarCambiarPresentacion,
                                shape = FDShapes.Small,
                                border = BorderStroke(1.dp, FDColors.BorderStrong),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = FDColors.TextPrimary),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Icon(
                                    Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Cambiar presentación",
                                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        Text(
                            text = "—",
                            style = FDType.Numeric.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = FDColors.TextTertiary
                        )
                    }
                }

                is DisponibilidadItemCarrito.ProductoAgotado -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = FDColors.InputBackground.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "Agotado en farmacia",
                                style = FDType.Caption.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FDColors.TextSecondary
                                ),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }

                        OutlinedButton(
                            onClick = onEliminar,
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, FDColors.BorderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = FDColors.TextSecondary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(
                                "Retirar",
                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                is DisponibilidadItemCarrito.Disponible -> {
                    val maxStock = disponibilidad.stockDisponible
                    val puedeSumar = item.cantidad < maxStock

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Stepper: −  [cantidad]  +
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Botón Menos [ − ]
                            Surface(
                                onClick = onRestar,
                                shape = CircleShape,
                                color = FDColors.SurfaceElevated,
                                border = BorderStroke(1.dp, FDColors.Border),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Remove,
                                        contentDescription = "Disminuir",
                                        tint = FDColors.TextPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            // Cantidad numérica (clic para escribir)
                            Surface(
                                onClick = onClickCantidad,
                                shape = RoundedCornerShape(8.dp),
                                color = FDColors.InputBackground.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .height(34.dp)
                                    .widthIn(min = 40.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Text(
                                        text = "${item.cantidad}",
                                        style = FDType.Numeric.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Black
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                }
                            }

                            // Botón Más [ + ]
                            Surface(
                                onClick = onSumar,
                                enabled = puedeSumar,
                                shape = CircleShape,
                                color = if (puedeSumar) FDColors.Primary else FDColors.InputBackground.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    1.dp,
                                    if (puedeSumar) FDColors.Primary else FDColors.Border.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = "Aumentar",
                                        tint = if (puedeSumar) Color.White else FDColors.TextTertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            if (maxStock != Int.MAX_VALUE) {
                                Text(
                                    text = "Stock: $maxStock",
                                    style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary, fontWeight = FontWeight.Medium)
                                )
                            } else if (item.cantidad > 1) {
                                Text(
                                    text = "($simbolo ${String.format(Locale.US, "%.2f", item.precioUnitario)} c/u)",
                                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextTertiary)
                                )
                            }
                        }

                        // Subtotal a la derecha
                        Text(
                            text = "$simbolo ${String.format(Locale.US, "%.2f", item.subtotal)}",
                            style = FDType.Numeric.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = FDColors.TextPrimary
                        )
                    }
                }
            }
        }

        if (alertaFlotante != null) {
            GloboAlertaFlotante(
                mensaje = alertaFlotante,
                timestamp = alertaTimestamp,
                onDismiss = onDismissAlerta,
                alignment = Alignment.BottomStart,
                offset = IntOffset(x = 16, y = 4)
            )
        }
    }
}
