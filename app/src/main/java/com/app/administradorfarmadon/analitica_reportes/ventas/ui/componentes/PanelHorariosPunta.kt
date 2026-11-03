package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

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
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MAXIMO_FILAS_ANALITICA
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.PieListaAcotada
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TarjetaPanelAnalytics
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TituloPanelAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import java.util.Locale

/**
 * Panel de análisis de horarios punta y concentración horaria de transacciones (Enterprise SaaS 2026).
 *
 * @param ventasPorHora Montos netos cobrados por hora del día.
 * @param ticketsPorHora Cantidad de tickets por hora del día.
 * @param totalNeto Monto neto total vendido.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelHorariosPunta(
    ventasPorHora: Map<Int, Double>,
    ticketsPorHora: Map<Int, Int>,
    totalNeto: Double,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    val horasActivas = remember(ventasPorHora) {
        ventasPorHora.filter { it.value > 0.0 }.entries.sortedByDescending { it.value }
    }
    val horaPicoEntry = horasActivas.firstOrNull()
    val maxMontoHora = horaPicoEntry?.value ?: 1.0

    val horaPicoTag = if (horaPicoEntry != null) {
        val h = horaPicoEntry.key
        "🔥 %02d:00 - %02d:00 (%d ops)".format(Locale.US, h, (h + 1) % 24, ticketsPorHora[h] ?: 0)
    } else "Sin concentración"

    TarjetaPanelAnalytics(modifier = modifier) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TituloPanelAnalytics(
                    modifier = Modifier.weight(1f),
                    texto = "Horas de mayor demanda",
                    icono = Icons.Default.Schedule,
                    colorIcono = EstiloApple.verde
                )
                Text(
                    text = horaPicoTag,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.verde
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LineaFina()

            if (horasActivas.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Sin horas con actividad",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextTertiary
                    )
                }
            } else {
                val ordenados = remember(horasActivas) { horasActivas }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ordenados.take(MAXIMO_FILAS_ANALITICA).forEachIndexed { idx, entry ->
                        val h = entry.key
                        val monto = entry.value
                        val tickets = ticketsPorHora[h] ?: 0
                        val pct = if (totalNeto > 0.0) ((monto / totalNeto) * 100.0).coerceIn(0.0, 100.0) else 0.0
                        val ratioPico = (monto / maxMontoHora).coerceIn(0.0, 1.0).toFloat()
                        val franjaStr = "%02d:00 - %02d:00".format(Locale.US, h, (h + 1) % 24)

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = if (idx == 0) EstiloApple.verde.copy(alpha = 0.14f) else EstiloApple.fondoPista,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (idx == 0) EstiloApple.verde else FDColors.TextSecondary
                                            ),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = franjaStr,
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = FDColors.TextPrimary
                                        )
                                    )
                                }
                                Text(
                                    text = "${sim} %.2f (%d ops · %.0f%%)".format(Locale.US, monto, tickets, pct),
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FDColors.TextSecondary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratioPico },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (idx == 0) EstiloApple.verde else EstiloApple.verde.copy(alpha = 0.6f),
                                trackColor = EstiloApple.fondoPista,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                        }
                    }

                    if (ordenados.size > MAXIMO_FILAS_ANALITICA) {
                        PieListaAcotada("y ${ordenados.size - MAXIMO_FILAS_ANALITICA} horas más con actividad")
                    }
                }
            }
    }
}
