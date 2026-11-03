package com.app.administradorfarmadon.compras.ui.componentes.historial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.logica.calcularTotalesDetalleOrden
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualDetalle
import com.app.administradorfarmadon.compras.logica.fechasParaFiltroPedido
import com.app.administradorfarmadon.compras.logica.fechaVisiblePedido
import com.app.administradorfarmadon.compras.logica.montoPrincipalHistorial
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Tarjeta de una orden de compra en la lista del historial.
 *
 * R25: el monto y la etiqueta de estado salen de las mismas funciones canónicas
 * que usa el detalle ([calcularTotalesDetalleOrden] y
 * [clasificarEstadoVisualDetalle]); así la lista y el detalle nunca muestran
 * cifras distintas para la misma orden.
 *
 * @param pedido Orden concluida del historial.
 * @param simboloMoneda Símbolo de la moneda del negocio.
 * @param seleccionado Resalta la tarjeta cuya orden se está consultando.
 * @param onClick Abre o cierra el detalle de la orden.
 */
@Composable
fun TarjetaOrdenHistorial(
    pedido: PedidoCompra,
    simboloMoneda: String,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totales = remember(pedido) { calcularTotalesDetalleOrden(pedido) }
    val visual = remember(pedido, totales) { clasificarEstadoVisualDetalle(pedido, totales) }
    val colorEstado = when (pedido.estado) {
        "RECIBIDO" -> if (visual.tieneDeuda) EstiloApple.ambar else EstiloApple.verde
        "COMPLETADA_AJUSTE" -> if (visual.tieneDeuda) EstiloApple.ambar else EstiloApple.verde
        "CANCELADO" -> EstiloApple.rojo
        else -> EstiloApple.rojo
    }

    // Un solo monto y su concepto, derivados del detalle canónico.
    val montoVisible = remember(pedido, totales) { montoPrincipalHistorial(pedido, totales) }

    val zonaLima = ZonaComercial.horaria()
    val sinTimestamps = remember(pedido) { fechasParaFiltroPedido(pedido, zonaLima).isEmpty() }
    val fecha = remember(pedido) { fechaVisiblePedido(pedido) }

    val unidadesPedidas = remember(pedido.items) { pedido.items.sumOf { it.cantidad } }
    val unidadesDevueltas = remember(pedido.recepciones) { pedido.recepciones.sumOf { it.unidadesDevueltas } }
    val hayDevolucion = remember(pedido.recepciones) {
        pedido.recepciones.any { it.esAnulacion || it.esDevolucion }
    }
    val estadoTexto = visual.etiquetaBadge.trim().lowercase()
        .replaceFirstChar { it.uppercase() }
        .ifBlank { "Sin estado" }

    Surface(
        color = if (seleccionado) {
            EstiloApple.acento.copy(alpha = 0.07f)
        } else {
            EstiloApple.fondoTarjeta
        },
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(
            width = 0.5.dp,
            color = if (seleccionado) {
                EstiloApple.acento.copy(alpha = 0.35f)
            } else {
                FDColors.Border
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                selected = seleccionado
                stateDescription = if (seleccionado) "Orden seleccionada" else "Orden no seleccionada"
            }
            .toqueApple(enabled = true, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // 1. Proveedor y estado
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pedido.proveedorNombre.trim().ifBlank { "Proveedor sin nombre" },
                        style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val rucCorto = pedido.proveedorRuc.trim().takeIf { it.isNotBlank() }
                    val idCorto = pedido.proveedorId.trim().takeIf { it.isNotBlank() }?.takeLast(6)
                    if (rucCorto != null || idCorto != null) {
                        Text(
                            text = buildString {
                                if (rucCorto != null) append("RUC $rucCorto")
                                if (rucCorto != null && idCorto != null) append(" · ")
                                if (idCorto != null) append("ID $idCorto")
                            },
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                InsigniaCapsula(
                    texto = estadoTexto,
                    color = colorEstado
                )
            }

            // 2. Número de orden y fecha
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Orden ${pedido.numeroOrden.ifBlank { "S/N" }}",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = if (seleccionado) EstiloApple.acento else FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = fecha,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = if (sinTimestamps) EstiloApple.ambar else FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 3. Contenido y monto
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (pedido.estado == "CANCELADO") {
                        "${pedido.items.size} productos · no entró mercadería"
                    } else {
                        "${pedido.items.size} productos · $unidadesPedidas und."
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Column(horizontalAlignment = Alignment.End) {
                    val monto = montoVisible.monto
                    if (monto != null) {
                        Text(
                            text = "$simboloMoneda ${String.format(Locale.US, "%,.2f", monto)}",
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = montoVisible.concepto,
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1
                        )
                    } else {
                        Text(
                            text = montoVisible.concepto,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            color = FDColors.TextTertiary,
                            maxLines = 1
                        )
                    }
                }
            }

            // 4. Desvíos: solo cuando hay algo que explicar.
            if (pedido.estado == "COMPLETADA_AJUSTE" &&
                pedido.totalUnidadesRecibidas < unidadesPedidas
            ) {
                Text(
                    text = "Llegó ${pedido.totalUnidadesRecibidas} de $unidadesPedidas · el resto no vino",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    color = EstiloApple.ambar,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (hayDevolucion) {
                Text(
                    text = if (unidadesDevueltas > 0) {
                        "Se devolvieron $unidadesDevueltas und."
                    } else {
                        "Factura anulada"
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    color = EstiloApple.ambar,
                    maxLines = 1
                )
            }
        }
    }
}
