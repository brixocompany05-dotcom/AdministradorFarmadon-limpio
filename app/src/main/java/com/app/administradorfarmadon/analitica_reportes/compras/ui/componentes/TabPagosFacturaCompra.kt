package com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import java.util.Locale

/**
 * Pestaña de historial de pagos, abonos y notas de crédito de una factura de compra (Enterprise SaaS 2026).
 *
 * @param factura Factura de compra inspeccionada.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun TabPagosFacturaCompra(
    factura: FacturaCompra,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val esContado = factura.esContado
    val sim = monedaSimbolo

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Tarjeta resumen de la condición comercial
        Surface(
            color = FDColors.SurfaceElevated,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CONDICIÓN DE COMPRA: ${factura.condicionPago.uppercase()}",
                        style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Black),
                        color = FDColors.TextPrimary
                    )
                    val venceStr = if (factura.fechaVencimientoPago.isNotBlank()) "Vence el: ${factura.fechaVencimientoPago}" else "Sin fecha de vencimiento fija"
                    Text(
                        text = if (esContado) "Pago inmediato cancelado al 100% en recepción de almacén." else venceStr,
                        style = FDType.BodySmall.copy(fontSize = 11.sp),
                        color = FDColors.TextSecondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (esContado) "CANCELADO" else "SALDO: ${sim} %.2f".format(Locale.US, factura.saldoPendienteReal),
                        style = FDType.Numeric.copy(fontSize = 13.sp, fontWeight = FontWeight.Black),
                        color = if (esContado || factura.esTotalmentePagada) FDColors.Success else FDColors.Warning
                    )
                }
            }
        }

        // Caso A: Factura al Contado
        if (esContado) {
            Surface(
                color = FDColors.Success.copy(alpha = 0.08f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(FDColors.Success.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = FDColors.Success,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Comprobante Cancelado al Contado",
                            style = FDType.Heading2.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Success
                        )
                        val fechaPago = factura.fechaEmision.ifBlank { factura.fechaRegistro }
                        val abonoContado = factura.abonos.firstOrNull()
                        val metodo = abonoContado?.metodoPago?.trim()?.ifBlank { null } ?: "Sin registro del método de pago"
                        val regPor = abonoContado?.usuarioNombre?.trim()?.ifBlank { null }
                            ?: factura.usuarioRegistroEmail.ifBlank { "Sin registro" }
                        Text(
                            text = "Registrado el $fechaPago · Método: $metodo · Asentado por: $regPor",
                            style = FDType.BodySmall.copy(fontSize = 11.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                    Text(
                        text = "${sim} %.2f".format(Locale.US, factura.totalPapel),
                        style = FDType.Numeric.copy(fontSize = 14.sp, fontWeight = FontWeight.Black),
                        color = FDColors.Success
                    )
                }
            }
        }

        // Caso B: Factura a Crédito — Historial de Abonos
        Text(
            text = "HISTORIAL DE ABONOS REGISTRADOS",
            style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextSecondary
        )

        if (factura.abonos.isEmpty() && !esContado) {
            Surface(
                color = FDColors.InputBackground.copy(alpha = 0.3f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "No se han registrado abonos todavía para esta factura.\nEl total de ${sim} %.2f se encuentra pendiente de liquidación.".format(Locale.US, factura.saldoPendienteReal),
                        style = FDType.BodySmall.copy(textAlign = TextAlign.Center),
                        color = FDColors.TextTertiary
                    )
                }
            }
        } else if (factura.abonos.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                factura.abonos.sortedByDescending { it.fechaMs }.forEach { abono ->
                    Surface(
                        color = if (abono.anulado) FDColors.Error.copy(alpha = 0.05f) else FDColors.InputBackground.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.8.dp, if (abono.anulado) FDColors.Error.copy(alpha = 0.3f) else FDColors.Border.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(FDColors.Success.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Payments,
                                            contentDescription = null,
                                            tint = FDColors.Success,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column {
                                        val opStr = if (abono.numeroOperacion.isNotBlank()) " · Op: ${abono.numeroOperacion}" else ""
                                        Text(
                                            text = "${abono.metodoPago.ifBlank { "Abono a Cuenta" }}$opStr",
                                            style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                            color = if (abono.anulado) FDColors.Error else FDColors.TextPrimary
                                        )
                                        val userStr = if (abono.usuarioNombre.isNotBlank()) " · Registrado por: ${abono.usuarioNombre}" else ""
                                        Text(
                                            text = "${abono.fechaLegible}$userStr",
                                            style = FDType.Caption.copy(fontSize = 10.sp),
                                            color = FDColors.TextTertiary
                                        )
                                    }
                                }
                                Text(
                                    text = "${sim} %.2f".format(Locale.US, abono.monto),
                                    style = FDType.Numeric.copy(fontSize = 13.sp, fontWeight = FontWeight.Black),
                                    color = if (abono.anulado) FDColors.Error else FDColors.Success
                                )
                            }
                            if (abono.notas.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Nota: ${abono.notas}",
                                    style = FDType.Caption.copy(fontSize = 10.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                            if (abono.pagos.size > 1) {
                                Spacer(Modifier.height(6.dp))
                                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f), thickness = 0.5.dp)
                                Spacer(Modifier.height(4.dp))
                                abono.pagos.forEach { p ->
                                    val numOpSub = if (p.numeroOperacion.isNotBlank()) " (Op: ${p.numeroOperacion})" else ""
                                    Text(
                                        text = "• ${p.metodoPago}$numOpSub: ${sim} %.2f".format(Locale.US, p.monto),
                                        style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                            if (abono.anulado) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "✖ ABONO ANULADO" + (if (abono.motivoAnulacion.isNotBlank()) ": ${abono.motivoAnulacion}" else ""),
                                    style = FDType.Label.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.Error
                                )
                            }
                        }
                    }
                }
            }
        }

        // Si tiene Notas de Crédito
        if (factura.ajustesFactura.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "NOTAS DE CRÉDITO APLICADAS",
                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextSecondary
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                factura.ajustesFactura.forEach { nc ->
                    Surface(
                        color = FDColors.Surface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.8.dp, FDColors.Border.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Nota de Crédito N° ${nc.numeroDocumento.ifBlank { "S/N" }}",
                                    style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    text = "Motivo: ${nc.motivo.ifBlank { "Ajuste documentado" }} · Fecha: ${nc.fechaLegible}",
                                    style = FDType.Caption.copy(fontSize = 10.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                            Text(
                                text = "- ${sim} %.2f".format(Locale.US, nc.monto),
                                style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.Warning
                            )
                        }
                    }
                }
            }
        }
    }
}
