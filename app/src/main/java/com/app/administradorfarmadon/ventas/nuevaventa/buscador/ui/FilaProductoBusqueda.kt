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
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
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
    val esMedicamento = remember(producto) {
        producto.principioActivo.isNotBlank() ||
            producto.requiereReceta ||
            producto.productoBase.tipoProducto.equals("MEDICAMENTO", ignoreCase = true)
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

    val nombreCompleto = remember(producto.nombre, presentacion.nombre, producto.laboratorio) {
        val base = if (presentacion.nombre.isNotBlank() && !producto.nombre.contains(presentacion.nombre, ignoreCase = true)) {
            "${producto.nombre} · ${presentacion.nombre}"
        } else {
            producto.nombre
        }
        listOf(base, producto.laboratorio.trim()).filter { it.isNotBlank() }.joinToString(" · ")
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Columna Izquierda: Avatar Apple + Nombre + Badges (Presentación, Categoría, Stock)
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
                    color = if (esMedicamento) Color(0xFFEFF6FF) else Color(0xFFF2F2F7),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (esMedicamento) Icons.Default.Medication else Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = if (esMedicamento) EstiloApple.acento else EstiloApple.grafito,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = nombreCompleto,
                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (presentacion.nombre.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = EstiloApple.acento.copy(alpha = 0.08f)
                            ) {
                                Text(
                                    text = presentacion.nombre,
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = EstiloApple.acento,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (producto.categoriaNombre.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = EstiloApple.fondoPista
                            ) {
                                Text(
                                    text = producto.categoriaNombre,
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = EstiloApple.textoSecundario,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = if (stockMaximo > 0) EstiloApple.verde.copy(alpha = 0.12f) else EstiloApple.rojo.copy(alpha = 0.1f)
                        ) {
                            Text(
                                text = "🟢 $stockTexto",
                                style = EstiloApple.auxiliar.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                color = if (stockMaximo > 0) EstiloApple.verde else EstiloApple.rojo,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Columna Derecha: Precio y Acción Apple (+ Agregar / Stepper)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", presentacion.precioventa)}",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        color = if (habilitadoParaAgregar) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                        fontWeight = FontWeight.Black
                    ),
                    modifier = Modifier.alpha(if (habilitadoParaAgregar) 1f else 0.55f)
                )

                if (habilitadoParaAgregar) {
                    // Botón Apple de Alta Velocidad [+ Agregar]
                    Surface(
                        onClick = {
                            if (puedeSumar) {
                                onSumar()
                            } else {
                                onBloqueoClick("Solo quedan $stockMaximo ${presentacion.nombre} disponibles en inventario.")
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = EstiloApple.acento,
                        shadowElevation = 2.dp,
                        modifier = Modifier.height(32.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 11.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (cantEnCarrito > 0) "Agregar ($cantEnCarrito)" else "Agregar",
                                style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = { onBloqueoClick(motivoBloqueo ?: "No disponible para la venta") },
                        color = EstiloApple.fondoPista,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                iconoBtn,
                                contentDescription = null,
                                tint = EstiloApple.grafito,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = textoBtn,
                                style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                color = EstiloApple.grafito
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
