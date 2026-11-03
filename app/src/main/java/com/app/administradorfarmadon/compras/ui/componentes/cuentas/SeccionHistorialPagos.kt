package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra

/**
 * Sección que detalla los pagos, abonos y notas de crédito aplicados a la factura.
 */
@Composable
fun SeccionHistorialPagos(
    factura: FacturaCompra,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    val esContado = factura.esContado
    val esPagada = factura.esTotalmentePagada

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // ── HISTORIAL DE ABONOS ──
        Column(verticalArrangement = Arrangement.spacedBy(s.gapSmall)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "PAGOS Y ABONOS",
                    style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp),
                    color = FDColors.TextTertiary
                )
                Text(
                    text = "Abonado ${simboloMoneda} " + String.format(java.util.Locale.US, "%,.2f", factura.totalAbonadoReal),
                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Success
                )
            }

            if (factura.abonos.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(s.gapSmall * 0.8f)) {
                    factura.abonos.sortedByDescending { it.fechaMs }.forEach { abono ->
                        FilaAbonoPago(abono = abono, simboloMoneda = simboloMoneda)
                    }
                }
            } else if (esContado && esPagada) {
                Surface(
                    color = FDColors.SuccessSubtle,
                    shape = FDShapes.Small,
                    border = BorderStroke(s.borderWidth * 0.8f, FDColors.Success.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(s.padCard * 0.65f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(s.gapSmall)
                    ) {
                        Icon(Icons.Default.Verified, null, tint = FDColors.Success, modifier = Modifier.size(s.iconSmall))
                        Text(
                            text = "Pago al contado registrado el ${factura.fechaRegistro} por el monto total de la factura.",
                            style = FDType.BodySmall.copy(fontSize = 11.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            } else if (factura.montoPagado > 0.01) {
                Surface(
                    color = FDColors.SuccessSubtle,
                    shape = FDShapes.Small,
                    border = BorderStroke(s.borderWidth * 0.8f, FDColors.Success.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(s.padCard * 0.65f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(s.gapSmall)
                    ) {
                        Icon(Icons.Default.Verified, null, tint = FDColors.Success, modifier = Modifier.size(s.iconSmall))
                        Text(
                            text = "Pago histórico registrado por $simboloMoneda " +
                                String.format(java.util.Locale.US, "%,.2f", factura.montoPagado) +
                                ". No tiene desglose de método de pago.",
                            style = FDType.BodySmall.copy(fontSize = 11.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .background(FDColors.TextPrimary.copy(alpha = 0.02f), FDShapes.Small)
                        .border(1.dp, FDColors.Border.copy(alpha = 0.3f), FDShapes.Small),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No se han registrado pagos todavía.",
                        style = FDType.BodySmall,
                        color = FDColors.TextTertiary
                    )
                }
            }
        }

        // ── NOTAS DE CRÉDITO Y AJUSTES ──
        // Una sola sección con su total; si no hay notas NO se dibuja (cero ruido).
        if (factura.ajustesFactura.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(s.gapSmall)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NOTAS DE CRÉDITO",
                        style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp),
                        color = FDColors.TextTertiary
                    )
                    Text(
                        text = "- $simboloMoneda " + String.format(java.util.Locale.US, "%.2f", factura.totalAjustes),
                        style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.Warning
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(s.gapSmall * 0.8f)) {
                    factura.ajustesFactura.sortedByDescending { it.fechaMs }.forEach { ajuste ->
                        FilaNotaCreditoAjuste(ajuste = ajuste, simboloMoneda = simboloMoneda)
                    }
                }
            }
        }
    }
}
