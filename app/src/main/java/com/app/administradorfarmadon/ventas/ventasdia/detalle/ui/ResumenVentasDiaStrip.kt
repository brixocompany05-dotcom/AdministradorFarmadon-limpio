package com.app.administradorfarmadon.ventas.ventasdia.detalle.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.ui.DatoStrip
import java.util.Locale

/**
 * Tira ejecutiva de auditoría y métricas del día (Neto, Brutas, Operaciones, Ticket Promedio, Descuentos y Reembolsos).
 */
@Composable
fun ResumenVentasDiaStrip(
    neto: Double,
    brutas: Double,
    operaciones: Int,
    ticketPromedio: Double,
    descuentos: Double,
    reembolsos: Double,
    notasConDevolucion: Int,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    fun dinero(v: Double) = "$simboloMoneda ${String.format(Locale.US, "%.2f", v)}"

    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Medium,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. VENTAS NETAS (Métrica principal)
            Column(modifier = Modifier.weight(1.3f)) {
                Text(
                    dinero(neto),
                    style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Black, color = FDColors.Primary),
                    maxLines = 1
                )
                Text(
                    "VENTAS NETAS",
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
            }

            DivisorStrip()

            // 2. BRUTAS
            DatoStrip(
                valor = dinero(brutas),
                etiqueta = "BRUTAS",
                modifier = Modifier.weight(1.2f).padding(start = 8.dp)
            )

            DivisorStrip()

            // 3. OPERACIONES
            DatoStrip(
                valor = "$operaciones",
                etiqueta = "OPERACIONES",
                modifier = Modifier.weight(1f).padding(start = 8.dp)
            )

            DivisorStrip()

            // 4. TICKET PROM.
            DatoStrip(
                valor = dinero(ticketPromedio),
                etiqueta = "TICKET PROM.",
                modifier = Modifier.weight(1.2f).padding(start = 8.dp)
            )

            DivisorStrip()

            // 5. DESCUENTOS
            DatoStrip(
                valor = dinero(descuentos),
                etiqueta = "DESCUENTOS",
                modifier = Modifier.weight(1.1f).padding(start = 8.dp)
            )

            DivisorStrip()

            // 6. REEMBOLSOS
            DatoStrip(
                valor = dinero(reembolsos),
                etiqueta = "REEMBOLSOS ($notasConDevolucion)",
                modifier = Modifier.weight(1.3f).padding(start = 8.dp)
            )
        }
    }
}

@Composable
fun DivisorStrip() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(FDColors.Border.copy(alpha = 0.5f))
    )
}
