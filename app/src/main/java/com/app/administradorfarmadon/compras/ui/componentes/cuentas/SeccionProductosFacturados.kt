package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.formatearCantidadFactura
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import java.util.Locale

/**
 * Sección PRODUCTOS de una factura de compra (R3).
 *
 * Tabla en detalle ancho y tarjetas en detalle angosto. Las cantidades
 * fraccionarias no se truncan y el pie reconcilia la suma de líneas con el
 * total del documento y aclara las bonificaciones.
 */
@Composable
fun SeccionProductosFacturados(
    factura: FacturaCompra,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()

    if (factura.items.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Sin productos en el documento.",
                style = FDType.BodySmall,
                color = FDColors.TextTertiary
            )
        }
        return
    }

    val totalUnidades = factura.items.sumOf { it.cantidadTotal }
    val totalBonificacion = factura.items.sumOf { it.bonificacionGratis }
    val sumLineas = factura.items.sumOf { it.costoTotal }
    val totalAjustadas = factura.items.sumOf { item ->
        CalculoFinancieroFactura.calcularUnidadesAjustadasDeLinea(item, factura.items, factura.ajustesFactura)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s.gapSmall)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "PRODUCTOS FACTURADOS (${factura.items.size})",
                style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp),
                color = FDColors.TextTertiary
            )
            Text(
                text = "${formatearCantidadFactura(totalUnidades)} und. en total",
                style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextTertiary
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 500.dp) {
                TablaProductosFactura(
                    items = factura.items,
                    ajustes = factura.ajustesFactura,
                    simboloMoneda = simboloMoneda
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    factura.items.forEach { item ->
                        TarjetaProductoFactura(
                            item = item,
                            itemsFactura = factura.items,
                            ajustes = factura.ajustesFactura,
                            simboloMoneda = simboloMoneda
                        )
                    }
                }
            }
        }

        ResumenProductosFactura(
            cantidadProductos = factura.items.size,
            totalUnidades = totalUnidades,
            totalBonificacion = totalBonificacion,
            totalAjustadas = totalAjustadas,
            sumLineas = sumLineas,
            totalPapel = factura.totalPapel,
            simboloMoneda = simboloMoneda
        )
    }
}

/** Tabla de productos para detalles anchos. */
@Composable
private fun TablaProductosFactura(
    items: List<ItemFacturaCompra>,
    ajustes: List<AjusteFactura>,
    simboloMoneda: String
) {
    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Small,
        border = BorderStroke(0.7.dp, FDColors.Border)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DESCRIPCIÓN / LOTE",
                    style = FDType.Label.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextTertiary,
                    modifier = Modifier.weight(1.7f)
                )
                Text(
                    text = "CANT.",
                    style = FDType.Label.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.7f)
                )
                Text(
                    text = "P. UNIT",
                    style = FDType.Label.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextTertiary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.9f)
                )
                Text(
                    text = "SUBTOTAL",
                    style = FDType.Label.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextTertiary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.9f)
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = FDColors.Border.copy(alpha = 0.5f))
            items.forEachIndexed { indice, item ->
                FilaTablaProducto(
                    item = item,
                    itemsFactura = items,
                    ajustes = ajustes,
                    simboloMoneda = simboloMoneda
                )
                if (indice < items.lastIndex) {
                    HorizontalDivider(thickness = 0.5.dp, color = FDColors.Border.copy(alpha = 0.25f))
                }
            }
        }
    }
}

/** Una fila de la tabla: descripción/lote, cantidad, precio y subtotal. */
@Composable
private fun FilaTablaProducto(
    item: ItemFacturaCompra,
    itemsFactura: List<ItemFacturaCompra>,
    ajustes: List<AjusteFactura>,
    simboloMoneda: String
) {
    val yaAjustada = CalculoFinancieroFactura.calcularUnidadesAjustadasDeLinea(item, itemsFactura, ajustes)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.7f)) {
                Text(
                    text = item.productoNombre.ifBlank { "Producto sin nombre" },
                    style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = textoLoteProducto(item),
                    style = FDType.Caption.copy(fontSize = 9.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                modifier = Modifier.weight(0.7f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = formatearCantidadFactura(item.cantidadTotal),
                    style = FDType.Numeric.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextPrimary,
                    maxLines = 1
                )
                if (item.bonificacionGratis > 0.0) {
                    Text(
                        text = "+${formatearCantidadFactura(item.bonificacionGratis)} bonif.",
                        style = FDType.Caption.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.Success,
                        maxLines = 1
                    )
                }
                if (yaAjustada > 0.001) {
                    Text(
                        text = "-${formatearCantidadFactura(yaAjustada)} NC",
                        style = FDType.Caption.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.Error,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = formatoMontoProducto(simboloMoneda, item.costoUnitario),
                style = FDType.Numeric.copy(fontSize = 10.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.weight(0.9f)
            )
            Text(
                text = formatoMontoProducto(simboloMoneda, item.costoTotal),
                style = FDType.Numeric.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.weight(0.9f)
            )
        }
    }
}

/** Tarjeta de producto para detalles angostos. */
@Composable
private fun TarjetaProductoFactura(
    item: ItemFacturaCompra,
    itemsFactura: List<ItemFacturaCompra>,
    ajustes: List<AjusteFactura>,
    simboloMoneda: String
) {
    val yaAjustada = CalculoFinancieroFactura.calcularUnidadesAjustadasDeLinea(item, itemsFactura, ajustes)

    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.7.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = item.productoNombre.ifBlank { "Producto sin nombre" },
                style = FDType.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = textoLoteProducto(item),
                style = FDType.Caption.copy(fontSize = 9.5.sp),
                color = FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${formatearCantidadFactura(item.cantidadTotal)} und.",
                    style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${formatoMontoProducto(simboloMoneda, item.costoUnitario)} c/u",
                    style = FDType.Caption.copy(fontSize = 10.5.sp),
                    color = FDColors.TextSecondary
                )
                Text(
                    text = formatoMontoProducto(simboloMoneda, item.costoTotal),
                    style = FDType.Numeric.copy(fontSize = 12.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextPrimary,
                    maxLines = 1
                )
            }
            if (item.bonificacionGratis > 0.0) {
                Text(
                    text = "+${formatearCantidadFactura(item.bonificacionGratis)} bonificación (no se cobra)",
                    style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Success
                )
            }
            if (yaAjustada > 0.001) {
                Text(
                    text = "-${formatearCantidadFactura(yaAjustada)} und. acreditadas por Nota de Crédito",
                    style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Error
                )
            }
        }
    }
}

/** Pie de productos: conteos, suma de líneas y reconciliación con el papel. */
@Composable
private fun ResumenProductosFactura(
    cantidadProductos: Int,
    totalUnidades: Double,
    totalBonificacion: Double,
    totalAjustadas: Double = 0.0,
    sumLineas: Double,
    totalPapel: Double,
    simboloMoneda: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$cantidadProductos productos · ${formatearCantidadFactura(totalUnidades)} und.",
                style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextSecondary
            )
            Text(
                text = "Suma de líneas ${formatoMontoProducto(simboloMoneda, sumLineas)}",
                style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
        }
        if (totalBonificacion > 0.0) {
            Text(
                text = "Incluye ${formatearCantidadFactura(totalBonificacion)} und. de bonificación: no se cobran y no suman al subtotal.",
                style = FDType.Caption.copy(fontSize = 9.5.sp),
                color = FDColors.Success
            )
        }
        if (totalAjustadas > 0.001) {
            Text(
                text = "Se descontaron ${formatearCantidadFactura(totalAjustadas)} und. por Notas de Crédito registradas.",
                style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.Error
            )
        }
        if (kotlin.math.abs(sumLineas - totalPapel) > 0.01 && totalPapel > 0.01) {
            Text(
                text = "El total del documento es ${formatoMontoProducto(simboloMoneda, totalPapel)}; la diferencia con la suma de líneas puede venir de ajustes del proveedor o redondeos.",
                style = FDType.Caption.copy(fontSize = 9.5.sp),
                color = FDColors.TextTertiary
            )
        }
    }
}

/** Lote, vencimiento y empaque en una sola línea legible. */
private fun textoLoteProducto(item: ItemFacturaCompra): String = buildString {
    if (item.loteNumero.isNotBlank()) append("Lote ${item.loteNumero}")
    if (item.vencimiento.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append("Vence ${item.vencimiento}")
    }
    if (item.empaque.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append(item.empaque)
    }
}

/** Formato de dinero de productos. */
private fun formatoMontoProducto(simbolo: String, monto: Double): String =
    "$simbolo " + String.format(Locale.US, "%,.2f", monto)
