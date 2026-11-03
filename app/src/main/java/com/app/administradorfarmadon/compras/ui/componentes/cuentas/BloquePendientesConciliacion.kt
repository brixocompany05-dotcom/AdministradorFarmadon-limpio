package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.PendienteConciliacion
import com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

/**
 * Bloque "Pendientes de conciliar" (Fase 3, R3).
 * Lo que el sistema ya registró y nadie miraba, visible sin bloquear nada.
 * Solo existe para quien puede operar dinero; los demás no lo ven.
 */
@Composable
fun BloquePendientesConciliacion(
    pendientes: List<PendienteConciliacion>,
    simboloMoneda: String,
    revisionEnCursoFacturaId: String?,
    onVerFactura: (String) -> Unit,
    onMarcarRevisada: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = FDColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (pendientes.isEmpty()) "✓ Sin pendientes de conciliar"
                else "PENDIENTES DE CONCILIAR (${pendientes.size})",
                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp),
                color = if (pendientes.isEmpty()) FDColors.TextTertiary else FDColors.Warning
            )
            pendientes.forEachIndexed { idx, row ->
                if (idx > 0) {
                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)
                }
                FilaPendienteConciliacion(
                    row = row,
                    simboloMoneda = simboloMoneda,
                    marcando = revisionEnCursoFacturaId == row.factura.id,
                    onVerFactura = onVerFactura,
                    onMarcarRevisada = onMarcarRevisada
                )
            }
        }
    }
}

@Composable
private fun FilaPendienteConciliacion(
    row: PendienteConciliacion,
    simboloMoneda: String,
    marcando: Boolean,
    onVerFactura: (String) -> Unit,
    onMarcarRevisada: (String) -> Unit
) {
    val factura = row.factura
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "${factura.numeroFactura.ifBlank { "SIN N°" }} · ${factura.proveedorNombre.uppercase()}",
            style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextPrimary
        )
        if (row.sinTotalPapel) {
            Text(
                text = "Recibido $simboloMoneda " + String.format(Locale.US, "%.2f", row.recibido),
                style = FDType.BodySmall.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
            Text(
                text = "⚠ Nunca se registró el total del comprobante",
                style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                color = FDColors.Warning
            )
        } else {
            Text(
                text = "Recibido $simboloMoneda " + String.format(Locale.US, "%.2f", row.recibido) +
                    " · Papel $simboloMoneda " + String.format(Locale.US, "%.2f", factura.montoTotal),
                style = FDType.BodySmall.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
            if (row.exceso > 0.01) {
                Text(
                    text = "Entró de más $simboloMoneda " + String.format(Locale.US, "%.2f", row.exceso),
                    style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Warning
                )
            } else if (row.faltaPorRecibir > 0.01) {
                Text(
                    text = "Faltan $simboloMoneda " + String.format(Locale.US, "%.2f", row.faltaPorRecibir) + " por recibir",
                    style = FDType.BodySmall.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
        val causaEtiqueta = CausaDiferenciaPapel.etiqueta(row.causa)
        if (causaEtiqueta.isNotBlank()) {
            Text(
                text = "Causa: $causaEtiqueta",
                style = FDType.BodySmall.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary
            )
        } else if (!row.sinTotalPapel) {
            Text(
                text = "(sin causa: el pedido sigue abierto)",
                style = FDType.BodySmall.copy(fontSize = 11.sp),
                color = FDColors.TextTertiary
            )
        }
        if (row.detalle.isNotBlank()) {
            val autor = if (row.anotadoPor.isNotBlank()) " — ${row.anotadoPor}" else ""
            val fecha = if (row.fechaAnotado.isNotBlank()) " · ${row.fechaAnotado}" else ""
            Text(
                text = "\"${row.detalle}\"$autor$fecha",
                style = FDType.BodySmall.copy(fontSize = 11.sp),
                color = FDColors.TextTertiary
            )
        } else if (row.anotadoPor.isNotBlank()) {
            val fecha = if (row.fechaAnotado.isNotBlank()) " · ${row.fechaAnotado}" else ""
            Text(
                text = "Anotado por ${row.anotadoPor}$fecha",
                style = FDType.BodySmall.copy(fontSize = 11.sp),
                color = FDColors.TextTertiary
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { onVerFactura(factura.id) }) {
                Text("Ver", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
            }
            TextButton(
                onClick = { onMarcarRevisada(factura.id) },
                enabled = !marcando
            ) {
                Text(
                    if (marcando) "···" else "✓",
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
