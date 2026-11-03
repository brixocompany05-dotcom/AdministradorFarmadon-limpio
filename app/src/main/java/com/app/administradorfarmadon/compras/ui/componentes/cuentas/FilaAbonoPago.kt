package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.pagos.logica.EtiquetaMetodoPago
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.AbonoFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura
import java.util.Locale

/**
 * Fila visual que detalla un abono registrado a una factura, incluyendo soporte
 * completo a pagos mixtos (múltiples medios de pago en un solo abono).
 */
@Composable
fun FilaAbonoPago(
    abono: AbonoFactura,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()

    Surface(
        color = if (abono.anulado) FDColors.Error.copy(alpha = 0.05f) else FDColors.Surface,
        shape = FDShapes.Small,
        border = BorderStroke(
            s.borderWidth * 0.6f,
            if (abono.anulado) FDColors.Error.copy(alpha = 0.35f) else FDColors.Border
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s.gapSmall),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(s.iconMedium)
                            .clip(CircleShape)
                            .background(FDColors.Success.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Payments,
                            contentDescription = null,
                            tint = FDColors.Success,
                            modifier = Modifier.size(s.iconSmall * 0.88f)
                        )
                    }
                    Column {
                        val metodoNombre = EtiquetaMetodoPago.nombreCorto(abono.metodoPago).ifBlank { "Sin método" }
                        val operacionTexto = if (abono.numeroOperacion.isNotBlank()) " · Op. ${abono.numeroOperacion}" else ""
                        Text(
                            text = "$metodoNombre$operacionTexto",
                            style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = abono.fechaLegible,
                            style = FDType.BodySmall.copy(fontSize = 11.sp),
                            color = FDColors.TextTertiary
                        )
                        val responsable = abono.usuarioNombre.ifBlank { abono.usuarioEmail }
                        if (responsable.isNotBlank()) {
                            Text(
                                text = "Registró: $responsable",
                                style = FDType.Caption.copy(fontSize = 9.5.sp),
                                color = FDColors.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (abono.notas.isNotBlank()) {
                            Text(
                                text = abono.notas,
                                style = FDType.BodySmall.copy(fontSize = 10.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Text(
                    text = "$simboloMoneda " + String.format(Locale.US, "%,.2f", abono.monto),
                    style = FDType.Numeric.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Black),
                    color = if (abono.anulado) FDColors.Error else FDColors.TextPrimary
                )
            }

            if (abono.anulado) {
                val motivoTexto = if (abono.motivoAnulacion.isNotBlank()) " · ${abono.motivoAnulacion}" else ""
                val responsableTexto = if (abono.anuladoPorNombre.isNotBlank()) " · ${abono.anuladoPorNombre}" else ""
                Text(
                    text = "ABONO ANULADO$motivoTexto$responsableTexto",
                    style = FDType.Label.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.Error,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            // Desglose de Pago Mixto (cuando se abonó en varios métodos de pago)
            if (abono.pagos.size > 1) {
                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f), thickness = s.separatorH * 0.7f)
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    abono.pagos.forEach { pago ->
                        val metodoSub = EtiquetaMetodoPago.nombreCorto(pago.metodoPago).ifBlank { "Sin método" }
                        val opSub = if (pago.numeroOperacion.isNotBlank()) " · Op. ${pago.numeroOperacion}" else ""
                        Text(
                            text = "$metodoSub · $simboloMoneda " + String.format(Locale.US, "%,.2f", pago.monto) + opSub,
                            style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Fila visual para mostrar una nota de crédito o ajuste registrado sobre la factura.
 */
@Composable
fun FilaNotaCreditoAjuste(
    ajuste: AjusteFactura,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()

    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Small,
        border = BorderStroke(s.borderWidth * 0.6f, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "N° ${ajuste.numeroDocumento.ifBlank { "Sin N°" }}",
                    style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                )
                Text(
                    text = "- $simboloMoneda " + String.format(Locale.US, "%,.2f", ajuste.monto),
                    style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.Warning
                )
            }
            Text(
                text = ajuste.motivo.ifBlank { "Ajuste por nota de crédito" },
                style = FDType.BodySmall.copy(fontSize = 10.5.sp),
                color = FDColors.TextSecondary
            )
            if (ajuste.productoNombre.isNotBlank() || ajuste.cantidad > 0.0) {
                val cantTexto = if (ajuste.cantidad > 0.0) " (${if (ajuste.cantidad % 1.0 == 0.0) ajuste.cantidad.toInt().toString() else String.format(Locale.US, "%.2f", ajuste.cantidad)} un.)" else ""
                val loteTexto = if (ajuste.loteNumero.isNotBlank()) " · Lote: ${ajuste.loteNumero}" else ""
                Text(
                    text = "Afecta: ${ajuste.productoNombre.ifBlank { "Ítem facturado" }}$cantTexto$loteTexto",
                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.Primary
                )
            }
            val usuarioTexto = if (ajuste.usuarioNombre.isNotBlank()) " · ${ajuste.usuarioNombre}" else ""
            Text(
                text = (ajuste.fechaLegible.ifBlank { "—" }) + usuarioTexto,
                style = FDType.Caption.copy(fontSize = 10.sp),
                color = FDColors.TextTertiary
            )
        }
    }
}
