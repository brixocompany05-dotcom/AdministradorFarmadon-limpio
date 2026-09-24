package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.BorderStroke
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

@Composable
fun PanelVentasPorVendedor(
    ventasPorVendedor: Map<String, Double>,
    ticketsPorVendedor: Map<String, Int>,
    totalNeto: Double,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    val scrollBlocker = rememberScrollPadreBloqueado()
    val vendedoresOrdenados = remember(ventasPorVendedor) {
        ventasPorVendedor.entries.sortedByDescending { it.value }
    }
    val maxVendedorMonto = remember(vendedoresOrdenados) {
        vendedoresOrdenados.firstOrNull()?.value ?: 1.0
    }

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
                    Icon(Icons.Default.Person, null, tint = FDColors.Primary, modifier = Modifier.size(16.dp))
                    Text("Cajeros / Vendedores", style = FDType.Heading2.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = FDColors.TextPrimary)
                }
                Text(
                    text = "[ ${ventasPorVendedor.size} activos ]",
                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Primary
                )
            }
            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

            if (vendedoresOrdenados.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Sin datos de vendedores", style = FDType.Caption, color = FDColors.TextTertiary)
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .nestedScroll(scrollBlocker)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    vendedoresOrdenados.forEachIndexed { idx, entry ->
                        val vendedor = entry.key
                        val monto = entry.value
                        val tickets = ticketsPorVendedor[vendedor] ?: 0
                        val pct = if (totalNeto > 0.0) ((monto / totalNeto) * 100.0).coerceIn(0.0, 100.0) else 0.0
                        val ratioMax = (monto / maxVendedorMonto).coerceIn(0.0, 1.0).toFloat()

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Surface(
                                        color = if (idx == 0) FDColors.Primary.copy(alpha = 0.15f) else FDColors.Border.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(3.dp)
                                    ) {
                                        Text(
                                            text = "#${idx + 1}",
                                            style = FDType.Caption.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                            color = if (idx == 0) FDColors.Primary else FDColors.TextSecondary,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = vendedor,
                                        style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${sim} %.2f (%d ops · %.0f%%)".format(Locale.US, monto, tickets, pct),
                                    style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.TextSecondary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratioMax },
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                color = if (idx == 0) FDColors.Primary else FDColors.Primary.copy(alpha = 0.65f),
                                trackColor = FDColors.Border.copy(alpha = 0.3f)
                            )
                        }
                    }
                }
            }
        }
    }
}
