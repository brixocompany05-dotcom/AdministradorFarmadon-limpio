package com.app.administradorfarmadon.analitica_reportes.compras.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compras.ui.componentes.cuentas.rotuloYColorEstadoFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import java.util.Locale

/**
 * Constancia profesional de Factura de Compra (Apple HIG 2026).
 *
 * Diseño limpio en 2 columnas legible en modo claro y oscuro:
 * - Izquierda: lista perezosa (`LazyColumn`) con productos, lote, vencimiento y costo.
 * - Derecha: datos del proveedor, condición, estado, total, abonado y saldo pendiente.
 */
@Composable
fun DialogoDetalleFacturaCompra(
    factura: FacturaCompra,
    onDismiss: () -> Unit,
    monedaSimbolo: String = "S/"
) {
    val sim = monedaSimbolo
    val (textoEstado, _) = rotuloYColorEstadoFactura(factura)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .heightIn(max = 600.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── 1. CABECERA ──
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
                            text = "${factura.tipoDoc} ${factura.numeroFactura.ifBlank { factura.id.take(8) }}",
                            style = EstiloApple.tituloGrande.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = EstiloApple.textoTitulo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = EstiloApple.fondoPista,
                            border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta)
                        ) {
                            Text(
                                text = textoEstado,
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = EstiloApple.textoSecundario
                                ),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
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

                // ── 2. CUERPO EN 2 COLUMNAS ──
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
                            PanelProductosFacturaCompra(
                                items = factura.items,
                                sim = sim,
                                modifier = Modifier
                                    .weight(1.15f)
                                    .heightIn(max = 420.dp)
                            )
                            PanelResumenFacturaCompra(
                                factura = factura,
                                sim = sim,
                                onDismiss = onDismiss,
                                modifier = Modifier.weight(0.85f)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PanelProductosFacturaCompra(
                                items = factura.items,
                                sim = sim,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                            )
                            PanelResumenFacturaCompra(
                                factura = factura,
                                sim = sim,
                                onDismiss = onDismiss,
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
private fun PanelProductosFacturaCompra(
    items: List<ItemFacturaCompra>,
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
                    text = "Total",
                    style = EstiloApple.tituloColumna.copy(textAlign = TextAlign.End),
                    modifier = Modifier.width(84.dp)
                )
            }

            LineaFina()

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sin productos registrados en esta factura",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                        color = EstiloApple.textoMuted
                    )
                }
            } else {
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
                                    text = item.productoNombre.ifBlank { "Producto" },
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = EstiloApple.textoTitulo,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val loteInfo = buildString {
                                    if (item.loteNumero.isNotBlank()) append("Lote ${item.loteNumero} · ")
                                    if (item.vencimiento.isNotBlank()) append("Vence ${item.vencimiento} · ")
                                    append("C.U. $sim ${"%.2f".format(Locale.US, item.costoUnitario)}")
                                }
                                Text(
                                    text = loteInfo,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 11.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = EstiloApple.textoMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${item.cantidadComprada.toInt()}",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontFeatureSettings = "tnum",
                                    textAlign = TextAlign.Center
                                ),
                                color = EstiloApple.textoSecundario,
                                modifier = Modifier.width(48.dp)
                            )
                            Text(
                                text = "$sim ${"%.2f".format(Locale.US, item.costoTotal)}",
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
}

@Composable
private fun PanelResumenFacturaCompra(
    factura: FacturaCompra,
    sim: String,
    onDismiss: () -> Unit,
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
                DatoFactura("Proveedor", factura.proveedorNombre.ifBlank { "Proveedor" })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DatoFactura(
                        etiqueta = "Emisión",
                        valor = factura.fechaEmision.ifBlank { factura.fechaRegistro.ifBlank { "—" } },
                        modifier = Modifier.weight(1f)
                    )
                    DatoFactura(
                        etiqueta = "Condición",
                        valor = if (factura.esContado) "Contado" else "Crédito",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilaMontoFactura("Total factura", "$sim ${"%.2f".format(Locale.US, factura.montoTotal)}")
            if (factura.totalAbonadoReal > 0.0) {
                FilaMontoFactura("Pagado / abonado", "$sim ${"%.2f".format(Locale.US, factura.totalAbonadoReal)}")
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
                    text = if (factura.saldoPendienteReal > 0.01) "Saldo pendiente" else "Total pagado",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 15.sp),
                    color = EstiloApple.textoTitulo
                )
                Text(
                    text = if (factura.saldoPendienteReal > 0.01) {
                        "$sim ${"%.2f".format(Locale.US, factura.saldoPendienteReal)}"
                    } else {
                        "$sim ${"%.2f".format(Locale.US, factura.montoTotal)}"
                    },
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
                onClick = onDismiss,
                principal = false
            )
        }
    }
}

@Composable
private fun DatoFactura(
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
private fun FilaMontoFactura(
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
            color = EstiloApple.textoTitulo
        )
    }
}
