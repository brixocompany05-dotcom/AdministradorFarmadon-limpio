package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.formatearCantidadFactura
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Pestaña PRODUCTOS de una factura de compra bajo el estándar 2026
 * «Interfaz Táctil, Visual y Silenciosa» (`12-cerebro-diseno` §R31).
 *
 * - **Filas estructuradas sin tablas grises de ERP:** cada producto se muestra
 *   en una fila limpia con números tabulares (`tnum`), píldora gráfica de cantidad
 *   y presentación, lote/vencimiento sutil y subtotal a la derecha.
 * - **Pie de reconciliación silencioso:** solo aparece cuando hay varios productos,
 *   bonificaciones o diferencia con el total del papel.
 */
@Composable
fun SeccionProductosFacturados(
    factura: FacturaCompra,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    if (factura.items.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Sin productos en el comprobante",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = FDColors.TextTertiary
            )
        }
        return
    }

    val totalUnidades = factura.items.sumOf { it.cantidadTotal }
    val totalBonificacion = factura.items.sumOf { it.bonificacionGratis }
    val sumLineas = factura.items.sumOf { it.costoTotal }

    val mostrarPie = factura.items.size > 1 ||
        totalBonificacion > 0.001 ||
        (kotlin.math.abs(sumLineas - factura.totalPapel) > 0.01 && factura.totalPapel > 0.01)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        factura.items.forEachIndexed { indice, item ->
            FilaProductoFacturadoApple(
                item = item,
                itemsFactura = factura.items,
                ajustes = factura.ajustesFactura,
                simboloMoneda = simboloMoneda
            )
            if (indice < factura.items.lastIndex) {
                HorizontalDivider(
                    color = EstiloApple.separador.copy(alpha = 0.3f),
                    thickness = 0.5.dp
                )
            }
        }

        if (mostrarPie) {
            HorizontalDivider(
                color = EstiloApple.separador.copy(alpha = 0.35f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(top = 6.dp)
            )
            ResumenProductosFacturaApple(
                cantidadProductos = factura.items.size,
                totalUnidades = totalUnidades,
                mostrarUnidadesFisicas = factura.items.none { it.factorContenido > 0.0 },
                totalBonificacion = totalBonificacion,
                sumLineas = sumLineas,
                totalPapel = factura.totalPapel,
                simboloMoneda = simboloMoneda,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/**
 * Fila limpia de un ítem facturado: nombre en peso Semibold, píldora gráfica de
 * presentación + cantidad, metadatos de lote/vencimiento y precio unitario × subtotal tabular.
 */
@Composable
private fun FilaProductoFacturadoApple(
    item: ItemFacturaCompra,
    itemsFactura: List<ItemFacturaCompra>,
    ajustes: List<AjusteFactura>,
    simboloMoneda: String
) {
    val yaAjustada = CalculoFinancieroFactura.calcularUnidadesAjustadasDeLinea(item, itemsFactura, ajustes)
    val presentacionVisible = CalculoFinancieroFactura
        .nombrePresentacionVisible(item.empaque)
        .ifBlank { "unidad" }
    val usaPresentacion = item.factorContenido > 0.0 && item.cantidadComprada > 0.0
    val textoCantidad = if (usaPresentacion) {
        val nombrePres = if (kotlin.math.abs(item.cantidadComprada - 1.0) < 0.0001) {
            presentacionVisible.lowercase()
        } else {
            FormatoCantidadInventario.pluralizarUnidad(presentacionVisible).lowercase()
        }
        val contenido = item.cantidadComprada * item.factorContenido
        val unidadContenido = if (kotlin.math.abs(contenido - 1.0) < 0.0001) {
            item.unidadContenido.ifBlank { "und" }.lowercase()
        } else {
            FormatoCantidadInventario
                .pluralizarUnidad(item.unidadContenido.ifBlank { "und" })
                .lowercase()
        }
        "${formatearCantidadFactura(item.cantidadComprada)} $nombrePres" +
            " (${formatearCantidadFactura(contenido)} $unidadContenido)"
    } else {
        val cantBase = when {
            item.cantidadComprada > 0.0 -> item.cantidadComprada
            item.bonificacionGratis > 0.0 -> 0.0
            else -> item.cantidadTotal
        }
        val unidadPlural = if (kotlin.math.abs(cantBase - 1.0) < 0.0001) {
            presentacionVisible.lowercase()
        } else {
            FormatoCantidadInventario.pluralizarUnidad(presentacionVisible).lowercase()
        }
        "${formatearCantidadFactura(cantBase)} $unidadPlural"
    }
    val loteTexto = textoLoteProducto(item)
    val costoUnitarioVisible = when {
        usaPresentacion && item.cantidadComprada > 0.0 && item.costoTotal > 0.0 -> item.costoTotal / item.cantidadComprada
        item.costoUnitario > 0.0 -> item.costoUnitario
        item.cantidadTotal > 0.0 && item.costoTotal > 0.0 -> item.costoTotal / item.cantidadTotal
        else -> 0.0
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.productoNombre.ifBlank { "Producto sin nombre" },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = EstiloApple.fondoPista
                ) {
                    Text(
                        text = textoCantidad,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                if (item.bonificacionGratis > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = EstiloApple.fondoPista
                    ) {
                        Text(
                            text = "+${formatearCantidadFactura(item.bonificacionGratis)} regalo",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (yaAjustada > 0.001) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = EstiloApple.fondoPista
                    ) {
                        Text(
                            text = "−${formatearCantidadFactura(yaAjustada)} NC",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (loteTexto.isNotBlank()) {
                    Text(
                        text = loteTexto,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = formatoMontoProducto(simboloMoneda, item.costoTotal),
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextPrimary,
                maxLines = 1
            )
            Text(
                text = "${formatoMontoProducto(simboloMoneda, costoUnitarioVisible)} c/u",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextTertiary,
                maxLines = 1
            )
        }
    }
}

/** Pie de productos limpio con números tabulares. */
@Composable
private fun ResumenProductosFacturaApple(
    cantidadProductos: Int,
    totalUnidades: Double,
    mostrarUnidadesFisicas: Boolean,
    totalBonificacion: Double,
    sumLineas: Double,
    totalPapel: Double,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = (if (cantidadProductos == 1) "1 producto" else "$cantidadProductos productos") +
                    if (mostrarUnidadesFisicas) {
                        " · ${formatearCantidadFactura(totalUnidades)} und."
                    } else {
                        ""
                    },
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextSecondary
            )
            Text(
                text = "Subtotal ${formatoMontoProducto(simboloMoneda, sumLineas)}",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextPrimary
            )
        }
        if (totalBonificacion > 0.0) {
            Text(
                text = "+${formatearCantidadFactura(totalBonificacion)} und. de regalo sin costo",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextSecondary
            )
        }
        if (kotlin.math.abs(sumLineas - totalPapel) > 0.01 && totalPapel > 0.01) {
            Text(
                text = "Comprobante físico: ${formatoMontoProducto(simboloMoneda, totalPapel)}",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextTertiary
            )
        }
    }
}

/** Lote y vencimiento en una sola línea legible. */
private fun textoLoteProducto(item: ItemFacturaCompra): String = buildString {
    if (item.loteNumero.isNotBlank()) append("Lote ${item.loteNumero}")
    if (item.vencimiento.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append("Vence ${item.vencimiento}")
    }
}

/** Formato de dinero de productos. */
private fun formatoMontoProducto(simbolo: String, monto: Double): String =
    "$simbolo " + String.format(Locale.US, "%,.2f", monto)
