package com.app.administradorfarmadon.analitica_reportes.comunes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Constancia de venta profesional (Apple HIG 2026).
 *
 * En tablet usa un diseño de 2 columnas sin empujar los totales:
 * - Izquierda: lista perezosa (`LazyColumn`) con todos los productos vendidos.
 * - Derecha: datos de operación, forma de pago (sin repetir el monto único) y total neto fijo.
 */
@Composable
fun DialogoDetalleVenta(
    venta: Venta,
    devoluciones: List<DevolucionVenta> = emptyList(),
    monedaSimbolo: String = venta.simbolo.ifBlank { "S/" },
    onCerrar: () -> Unit
) {
    val fmtFecha = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US) }
    val fechaEmisionTexto = if (venta.fechaHoraMs > 0L) fmtFecha.format(Date(venta.fechaHoraMs)) else venta.diaClave
    val sim = venta.simbolo.ifBlank { monedaSimbolo }
    val netoVenta = if (venta.estado == Venta.ESTADO_ANULADA) 0.0 else (venta.total - venta.totalDevueltoProrrateado).coerceAtLeast(0.0)
    val pagosActivos = remember(venta.pagos) { venta.pagos.filter { it.monto > 0.0 } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onCerrar
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 16.dp,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 820.dp)
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── 1. CABECERA DE CONSTANCIA ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = venta.numeroCompleto.ifBlank { venta.id.take(8) },
                            style = EstiloApple.tituloGrande.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = EstiloApple.textoTitulo
                        )
                        BadgeEstadoVenta(venta.estado)
                        Text(
                            text = "· ${venta.tipoComprobante}",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                            color = EstiloApple.textoMuted
                        )
                    }
                    IconButton(
                        onClick = onCerrar,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar",
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                LineaFina()

                // ── 2. CUERPO EN 2 COLUMNAS (PRODUCTOS LAZY A LA IZQUIERDA, RESUMEN FIJO A LA DERECHA) ──
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                ) {
                    if (maxWidth >= 600.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            PanelProductosConstancia(
                                items = venta.items,
                                sim = sim,
                                modifier = Modifier
                                    .weight(1.15f)
                                    .heightIn(max = 400.dp)
                            )

                            PanelResumenConstancia(
                                venta = venta,
                                fechaEmisionTexto = fechaEmisionTexto,
                                pagosActivos = pagosActivos,
                                netoVenta = netoVenta,
                                sim = sim,
                                onCerrar = onCerrar,
                                modifier = Modifier.weight(0.85f)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PanelProductosConstancia(
                                items = venta.items,
                                sim = sim,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                            )
                            PanelResumenConstancia(
                                venta = venta,
                                fechaEmisionTexto = fechaEmisionTexto,
                                pagosActivos = pagosActivos,
                                netoVenta = netoVenta,
                                sim = sim,
                                onCerrar = onCerrar,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelProductosConstancia(
    items: List<ItemVenta>,
    sim: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoPista,
        border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Productos (${items.size})",
                    style = EstiloApple.tituloColumna.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Cant.",
                    style = EstiloApple.tituloColumna.copy(textAlign = TextAlign.Center),
                    modifier = Modifier.width(48.dp)
                )
                Text(
                    text = "Importe",
                    style = EstiloApple.tituloColumna.copy(textAlign = TextAlign.End),
                    modifier = Modifier.width(84.dp)
                )
            }

            LineaFina()

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(items) { idx, item ->
                    if (idx > 0) LineaFina()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = item.nombreProducto,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = EstiloApple.textoTitulo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "P.U. $sim ${"%.2f".format(Locale.US, item.precioUnitario)}",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = EstiloApple.textoMuted
                            )
                        }
                        Text(
                            text = "${item.cantidad}",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.sp,
                                fontFeatureSettings = "tnum",
                                textAlign = TextAlign.Center
                            ),
                            color = EstiloApple.textoSecundario,
                            modifier = Modifier.width(48.dp)
                        )
                        Text(
                            text = "$sim ${"%.2f".format(Locale.US, item.subtotal)}",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                textAlign = TextAlign.End
                            ),
                            color = EstiloApple.textoTitulo,
                            modifier = Modifier.width(84.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelResumenConstancia(
    venta: Venta,
    fechaEmisionTexto: String,
    pagosActivos: List<com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta>,
    netoVenta: Double,
    sim: String,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoPista,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DatoConstancia("Fecha", fechaEmisionTexto, Modifier.weight(1f))
                    DatoConstancia("Cajero", venta.cajeroNombre.ifBlank { "Cajero" }, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DatoConstancia("Cliente", venta.cliente.nombre.ifBlank { "Consumidor Final" }, Modifier.weight(1f))
                    val docCliente = if (venta.cliente.numeroDocumento.isNotBlank()) {
                        "${venta.cliente.tipoDocumento} ${venta.cliente.numeroDocumento}"
                    } else {
                        "Sin documento"
                    }
                    DatoConstancia("Documento", docCliente, Modifier.weight(1f))
                }

                if (venta.estado == Venta.ESTADO_ANULADA && venta.anulacionMotivo.isNotBlank()) {
                    LineaFina()
                    Text(
                        text = "Motivo anulación: ${venta.anulacionMotivo}",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                        color = EstiloApple.textoSecundario
                    )
                } else if ((venta.totalDevueltoProrrateado > 0.0 || venta.devolucionMotivo.isNotBlank()) &&
                    venta.estado != Venta.ESTADO_ANULADA
                ) {
                    LineaFina()
                    Text(
                        text = if (venta.devolucionMotivo.isNotBlank()) {
                            "Devolución: ${venta.devolucionMotivo}"
                        } else {
                            "Devolución registrada"
                        },
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                        color = EstiloApple.textoSecundario
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (venta.descuento > 0.0) {
                FilaResumenConstancia("Descuento", "− $sim ${"%.2f".format(Locale.US, venta.descuento)}")
            }
            if (venta.totalDevueltoProrrateado > 0.0) {
                FilaResumenConstancia("Devuelto", "− $sim ${"%.2f".format(Locale.US, venta.totalDevueltoProrrateado)}")
            }

            // Si hay un solo medio de pago, solo mostramos el nombre para no repetir el monto del Total
            if (pagosActivos.size == 1) {
                val p = pagosActivos.first()
                FilaResumenConstancia("Medio de pago", p.nombreMetodo.ifBlank { p.tipoId })
            } else if (pagosActivos.size > 1) {
                pagosActivos.forEach { p ->
                    FilaResumenConstancia(
                        p.nombreMetodo.ifBlank { p.tipoId },
                        "$sim ${"%.2f".format(Locale.US, p.monto)}"
                    )
                }
            }

            LineaFina()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (venta.estado == Venta.ESTADO_ANULADA) "Total anulado" else "Total neto",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 15.sp),
                    color = EstiloApple.textoTitulo
                )
                Text(
                    text = "$sim ${"%.2f".format(Locale.US, netoVenta)}",
                    style = EstiloApple.tituloGrande.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoTitulo
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            BotonPastilla(
                texto = "Cerrar",
                onClick = onCerrar,
                principal = false
            )
        }
    }
}

@Composable
private fun DatoConstancia(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
            color = EstiloApple.textoMuted
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = EstiloApple.textoTitulo,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FilaResumenConstancia(
    etiqueta: String,
    valor: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
            color = EstiloApple.textoSecundario
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = EstiloApple.textoTitulo,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
