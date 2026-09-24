package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

@Composable
fun PanelHorariosPunta(
    ventasPorHora: Map<Int, Double>,
    ticketsPorHora: Map<Int, Int>,
    totalNeto: Double,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    val scrollBlocker = rememberScrollPadreBloqueado()
    val horasActivas = remember(ventasPorHora) {
        ventasPorHora.filter { it.value > 0.0 }.entries.sortedByDescending { it.value }
    }
    val horaPicoEntry = horasActivas.firstOrNull()
    val maxMontoHora = horaPicoEntry?.value ?: 1.0

    val horaPicoTag = if (horaPicoEntry != null) {
        val h = horaPicoEntry.key
        "🔥 %02d:00 - %02d:00 (%d ops)".format(Locale.US, h, (h + 1) % 24, ticketsPorHora[h] ?: 0)
    } else "Sin concentración"

    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Schedule, null, tint = FDColors.Success, modifier = Modifier.size(16.dp))
                    Text("Horas de Mayor Demanda", style = FDType.Heading2.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = FDColors.TextPrimary)
                }
                Text(
                    text = horaPicoTag,
                    style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Success,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

            if (horasActivas.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Sin horas con actividad", style = FDType.Caption, color = FDColors.TextTertiary)
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .nestedScroll(scrollBlocker)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    horasActivas.forEachIndexed { idx, entry ->
                        val h = entry.key
                        val monto = entry.value
                        val tickets = ticketsPorHora[h] ?: 0
                        val pct = if (totalNeto > 0.0) ((monto / totalNeto) * 100.0).coerceIn(0.0, 100.0) else 0.0
                        val ratioPico = (monto / maxMontoHora).coerceIn(0.0, 1.0).toFloat()
                        val franjaStr = "%02d:00 - %02d:00".format(Locale.US, h, (h + 1) % 24)

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        color = if (idx == 0) FDColors.Success.copy(alpha = 0.15f) else FDColors.Border.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(3.dp)
                                    ) {
                                        Text(
                                            text = "#${idx + 1}",
                                            style = FDType.Caption.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                            color = if (idx == 0) FDColors.Success else FDColors.TextSecondary,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = franjaStr,
                                        style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                        color = FDColors.TextPrimary
                                    )
                                }
                                Text(
                                    text = "${sim} %.2f (%d ops · %.0f%%)".format(Locale.US, monto, tickets, pct),
                                    style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.TextSecondary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratioPico },
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                color = if (idx == 0) FDColors.Success else FDColors.Success.copy(alpha = 0.65f),
                                trackColor = FDColors.Border.copy(alpha = 0.3f)
                            )
                        }
                    }
                }
            }
        }
    }
}
