package com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.calcularStockMaximoPresentacion
import com.app.administradorfarmadon.inventario.compartido.modelo.stockFisicoTotalUnidades
import com.app.administradorfarmadon.inventario.compartido.modelo.validarDisponibilidadVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.GloboAlertaFlotante
import java.util.Locale

@Composable
fun FilaProductoBusqueda(
    producto: MoldeProductos,
    presentacion: PresentacionProducto,
    simboloMoneda: String,
    carrito: List<ItemVenta>,
    alertaFlotante: String? = null,
    alertaTimestamp: Long = 0L,
    onSumar: () -> Unit,
    onRestar: () -> Unit,
    onClickCantidad: () -> Unit,
    onBloqueoClick: (String) -> Unit,
    onDismissAlerta: () -> Unit = {}
) {
    val stockMaximo = remember(producto, presentacion.presentacionId) {
        producto.calcularStockMaximoPresentacion(presentacion.presentacionId)
    }
    val stockFisicoTotal = producto.stockFisicoTotalUnidades
    val estaActivo = producto.activo
    val tienePrecioValido = presentacion.precioventa > 0.0
    val validacion = producto.validarDisponibilidadVenta(presentacion)
    val tieneStockSuficiente = validacion.first && stockMaximo > 0
    val motivoFallo = validacion.second
    val habilitadoParaAgregar = estaActivo && tienePrecioValido && tieneStockSuficiente
    val cantEnCarrito = carrito.firstOrNull { it.productoId == producto.indice && it.presentacionId == presentacion.presentacionId }?.cantidad ?: 0
    val puedeSumar = habilitadoParaAgregar && (cantEnCarrito < stockMaximo)

    val (iconoBtn, textoBtn, motivoBloqueo) = when {
        !estaActivo -> Triple(
            Icons.Default.Block,
            "DESACTIVADO",
            "El producto '${producto.nombre}' fue desactivado en inventario y no se puede vender."
        )
        !tienePrecioValido -> Triple(
            Icons.Default.Info,
            "SIN PRECIO",
            "La presentación '${presentacion.nombre}' tiene precio $simboloMoneda 0.00. Configura su precio antes de vender."
        )
        !tieneStockSuficiente -> when {
            stockMaximo <= 0 && stockFisicoTotal <= 0 -> Triple(
                Icons.Default.Block,
                "SIN STOCK",
                "El producto '${producto.nombre}' no cuenta con existencias en farmacia."
            )
            motivoFallo?.contains("costo", ignoreCase = true) == true -> Triple(
                Icons.AutoMirrored.Filled.ReceiptLong,
                "SIN COSTO",
                motivoFallo
            )
            motivoFallo?.contains("vencido", ignoreCase = true) == true -> Triple(
                Icons.Default.EventBusy,
                "VENCIDO",
                motivoFallo
            )
            else -> Triple(
                Icons.Default.RemoveShoppingCart,
                "INSUFICIENTE",
                motivoFallo ?: "Stock insuficiente para esta presentación."
            )
        }
        else -> Triple(Icons.Default.Add, "", null)
    }

    val nombreCompleto = remember(producto.nombre, presentacion.nombre) {
        if (presentacion.nombre.isNotBlank() && !producto.nombre.contains(presentacion.nombre, ignoreCase = true)) {
            "${producto.nombre} · ${presentacion.nombre}"
        } else {
            producto.nombre
        }
    }

    val (stockTexto, stockColor) = when {
        stockMaximo > 0 -> {
            val etiqueta = if (stockMaximo == Int.MAX_VALUE) {
                "Stock disponible"
            } else if (cantEnCarrito >= stockMaximo) {
                "Stock: $stockMaximo (en canasta)"
            } else {
                "Stock: $stockMaximo disp."
            }
            etiqueta to FDColors.Success
        }
        stockFisicoTotal > 0 -> "Stock: ${stockFisicoTotal.toInt()} (no vendible)" to FDColors.TextTertiary
        else -> "Sin stock" to FDColors.TextTertiary
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Columna Izquierda: Icono + Nombre Completo + Subtítulo (Categoría y Stock)
            // Si no está apto para vender se ve apagado desde antes de tocarlo (R15):
            // nada parece disponible para después rechazarlo. El toque solo explica el porqué.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (habilitadoParaAgregar) 1f else 0.55f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        if (habilitadoParaAgregar) {
                            if (cantEnCarrito < stockMaximo) {
                                onSumar()
                            } else {
                                onBloqueoClick("Solo quedan $stockMaximo ${presentacion.nombre} disponibles en inventario.")
                            }
                        } else {
                            onBloqueoClick(motivoBloqueo ?: "No disponible para la venta")
                        }
                    }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                Surface(
                    color = if (cantEnCarrito > 0) FDColors.Primary.copy(alpha = 0.12f) else FDColors.InputBackground.copy(alpha = 0.5f),
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Sell,
                            contentDescription = null,
                            tint = if (cantEnCarrito > 0) FDColors.Primary else FDColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = nombreCompleto,
                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (producto.categoriaNombre.isNotBlank()) {
                            Text(
                                text = producto.categoriaNombre,
                                style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
                            )
                            Text(
                                text = "·",
                                style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextTertiary)
                            )
                        }
                        Text(
                            text = stockTexto,
                            style = FDType.Caption.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                            color = stockColor
                        )
                    }
                }
            }

            // Columna Derecha: Precio y Stepper (+ / -)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", presentacion.precioventa)}",
                    style = FDType.Numeric.copy(
                        fontSize = 14.sp,
                        color = if (habilitadoParaAgregar) FDColors.Primary else FDColors.TextTertiary,
                        fontWeight = FontWeight.Black
                    ),
                    modifier = Modifier.alpha(if (habilitadoParaAgregar) 1f else 0.55f)
                )

                if (habilitadoParaAgregar) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Botón Menos [ − ]
                        Surface(
                            onClick = onRestar,
                            enabled = cantEnCarrito > 0,
                            shape = CircleShape,
                            color = if (cantEnCarrito > 0) FDColors.SurfaceElevated else FDColors.InputBackground.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, if (cantEnCarrito > 0) FDColors.Border else FDColors.Border.copy(alpha = 0.25f)),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Remove,
                                    contentDescription = "Disminuir",
                                    tint = if (cantEnCarrito > 0) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.35f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        // Cantidad numérica (clic para escribir directo)
                        Surface(
                            onClick = onClickCantidad,
                            shape = RoundedCornerShape(8.dp),
                            color = FDColors.InputBackground.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, if (cantEnCarrito > 0) FDColors.Primary.copy(alpha = 0.6f) else FDColors.Border.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .height(32.dp)
                                .widthIn(min = 36.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = "$cantEnCarrito",
                                    style = FDType.Numeric.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (cantEnCarrito > 0) FDColors.Primary else FDColors.TextSecondary
                                    )
                                )
                            }
                        }

                        // Botón Más [ + ]
                        Surface(
                            onClick = {
                                if (puedeSumar) {
                                    onSumar()
                                } else {
                                    onBloqueoClick("Solo quedan $stockMaximo ${presentacion.nombre} disponibles en inventario.")
                                }
                            },
                            enabled = puedeSumar,
                            shape = CircleShape,
                            color = if (puedeSumar) FDColors.Primary else FDColors.InputBackground.copy(alpha = 0.5f),
                            border = BorderStroke(
                                1.dp,
                                if (puedeSumar) FDColors.Primary else FDColors.Border.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = "Aumentar",
                                    tint = if (puedeSumar) Color.White else FDColors.TextTertiary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = { onBloqueoClick(motivoBloqueo ?: "No disponible para la venta") },
                        color = FDColors.Border.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                iconoBtn,
                                contentDescription = null,
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = textoBtn,
                                style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        if (alertaFlotante != null) {
            GloboAlertaFlotante(
                mensaje = alertaFlotante,
                timestamp = alertaTimestamp,
                onDismiss = onDismissAlerta,
                alignment = Alignment.BottomEnd,
                offset = IntOffset(x = -12, y = 4)
            )
        }
    }
}
