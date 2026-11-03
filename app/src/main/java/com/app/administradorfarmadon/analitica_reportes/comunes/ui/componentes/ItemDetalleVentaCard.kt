package com.app.administradorfarmadon.analitica_reportes.comunes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.util.Locale

/**
 * Tarjeta individual para una línea de producto vendida,
 * mostrando cantidades, lotes consumidos, costo histórico y subtotales.
 */
@Composable
fun ItemDetalleVentaCard(
    item: ItemVenta,
    simV: String,
    estadoVenta: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.3f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = "${item.cantidad}x ${item.nombreProducto}",
                        style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    if (item.cantidadDevuelta > 0) {
                        Surface(
                            color = FDColors.Warning.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "Devuelto: ${item.cantidadDevuelta} u",
                                style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.Warning,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${simV} %.2f".format(Locale.US, item.subtotal),
                    style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                    color = if (estadoVenta == Venta.ESTADO_ANULADA) FDColors.TextTertiary else FDColors.Primary
                )
            }

            val costoStr = if (item.costoTotalReal > 0.0) {
                "Costo real de compra de la línea: ${simV} %.2f".format(Locale.US, item.costoTotalReal)
            } else {
                "Costo histórico no registrado (Venta previa al módulo)"
            }
            Text(costoStr, style = FDType.Caption, color = FDColors.TextSecondary)

            if (item.lotesConsumidos.isNotEmpty()) {
                Text(
                    text = "Lotes descontados de inventario:",
                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextTertiary
                )
                item.lotesConsumidos.forEach { lc ->
                    Text(
                        text = " • Lote ${lc.loteNumero} | Descontado: ${lc.cantidadFisica} u | Costo unitario real: ${simV} %.2f".format(
                            Locale.US,
                            lc.costoUnitarioReal
                        ),
                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }
    }
}
