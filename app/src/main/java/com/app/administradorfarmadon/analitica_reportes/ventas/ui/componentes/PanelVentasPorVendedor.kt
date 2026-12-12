package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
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
 * Panel de rendimiento comercial y ventas por cajero/vendedor (Enterprise SaaS 2026).
 *
 * @param ventasPorVendedor Montos netos cobrados por cajero/vendedor.
 * @param ticketsPorVendedor Cantidad de comprobantes emitidos por cajero.
 * @param totalNeto Monto neto total comercial.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelVentasPorVendedor(
    ventasPorVendedor: Map<String, Double>,
    ticketsPorVendedor: Map<String, Int>,
    totalNeto: Double,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    val vendedoresOrdenados = remember(ventasPorVendedor) {
        ventasPorVendedor.entries.sortedByDescending { it.value }
    }
    val maxVendedorMonto = remember(vendedoresOrdenados) {
        vendedoresOrdenados.firstOrNull()?.value ?: 1.0
    }

    TarjetaPanelAnalytics(modifier = modifier) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TituloPanelAnalytics(
                    modifier = Modifier.weight(1f),
                    texto = "Ventas por cajero",
                    icono = Icons.Default.Person,
                    colorIcono = EstiloApple.acento
                )
                Text(
                    text = if (ventasPorVendedor.size == 1) "1 activo" else "${ventasPorVendedor.size} activos",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }
            LineaFina()

            if (vendedoresOrdenados.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Sin datos de cajeros",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextTertiary
                    )
                }
            } else {
                val ordenados = remember(vendedoresOrdenados) { vendedoresOrdenados }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ordenados.take(MAXIMO_FILAS_ANALITICA).forEachIndexed { idx, entry ->
                        val vendedor = entry.key
                        val monto = entry.value
                        val tickets = ticketsPorVendedor[vendedor] ?: 0
                        val pct = if (totalNeto > 0.0) ((monto / totalNeto) * 100.0).coerceIn(0.0, 100.0) else 0.0
                        val ratioMax = (monto / maxVendedorMonto).coerceIn(0.0, 1.0).toFloat()

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Surface(
                                        color = if (idx == 0) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (idx == 0) EstiloApple.acento else FDColors.TextSecondary
                                            ),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = vendedor,
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = FDColors.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
                                progress = { ratioMax },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (idx == 0) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.6f),
                                trackColor = EstiloApple.fondoPista,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                        }
                    }

                    if (ordenados.size > MAXIMO_FILAS_ANALITICA) {
                        PieListaAcotada("y ${ordenados.size - MAXIMO_FILAS_ANALITICA} cajeros más")
                    }
                }
            }
    }
}
