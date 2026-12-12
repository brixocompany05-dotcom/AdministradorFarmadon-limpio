package com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MetricKpiSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Panel de 4 KPIs ejecutivos de Inventario en una fila en tablet (o 2x2 en compacto):
 * Capital en stock, Sin movimiento, Por reponer y Por vencer (≤90d).
 */
@Composable
fun PanelKpisInventario(
    inventario: InventarioAnalytics,
    monedaSimbolo: String = "S/",
    sedeNombre: String = "Sede activa",
    periodo: String = "Período actual",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    val lotesPorVencer = inventario.detalleVencidosYa +
        inventario.detalleVencimientos30d +
        inventario.detalleVencimientos90d
    val valorPorVencer = lotesPorVencer.sumOf { it.valorLoteTotal }
    val tagVencer = when (lotesPorVencer.size) {
        0 -> "Sin lotes próximos"
        1 -> "1 lote por revisar"
        else -> "${lotesPorVencer.size} lotes por revisar"
    }
    val tagInmovilizado = when (inventario.detalleInmovilizados.size) {
        0 -> "Todo con rotación"
        1 -> "1 producto sin ventas"
        else -> "${inventario.detalleInmovilizados.size} productos sin ventas"
    }
    val tagQuiebres = when (inventario.cantidadQuiebresStock) {
        0 -> "Stock cubierto"
        1 -> "1 producto con stock bajo"
        else -> "${inventario.cantidadQuiebresStock} productos con stock bajo"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 820.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricKpiSaaS(
                        titulo = "Capital en stock",
                        valor = "${sim} %.2f".format(Locale.US, inventario.valorInventarioTotal),
                        tag = "${inventario.tasaRotacionPorcentaje.toInt()}% en rotación",
                        modifier = Modifier.weight(1f)
                    )
                    MetricKpiSaaS(
                        titulo = "Sin movimiento",
                        valor = "${sim} %.2f".format(Locale.US, inventario.capitalInmovilizado),
                        tag = tagInmovilizado,
                        modifier = Modifier.weight(1f)
                    )
                    MetricKpiSaaS(
                        titulo = "Por reponer",
                        valor = "${sim} %.2f".format(Locale.US, inventario.capitalRiesgoQuiebre),
                        tag = tagQuiebres,
                        esPositivo = inventario.cantidadQuiebresStock == 0,
                        modifier = Modifier.weight(1f)
                    )
                    MetricKpiSaaS(
                        titulo = "Por vencer (≤90d)",
                        valor = "${sim} %.2f".format(Locale.US, valorPorVencer),
                        tag = tagVencer,
                        esPositivo = inventario.detalleVencidosYa.isEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricKpiSaaS(
                            titulo = "Capital en stock",
                            valor = "${sim} %.2f".format(Locale.US, inventario.valorInventarioTotal),
                            tag = "${inventario.tasaRotacionPorcentaje.toInt()}% en rotación",
                            modifier = Modifier.weight(1f)
                        )
                        MetricKpiSaaS(
                            titulo = "Sin movimiento",
                            valor = "${sim} %.2f".format(Locale.US, inventario.capitalInmovilizado),
                            tag = tagInmovilizado,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricKpiSaaS(
                            titulo = "Por reponer",
                            valor = "${sim} %.2f".format(Locale.US, inventario.capitalRiesgoQuiebre),
                            tag = tagQuiebres,
                            esPositivo = inventario.cantidadQuiebresStock == 0,
                            modifier = Modifier.weight(1f)
                        )
                        MetricKpiSaaS(
                            titulo = "Por vencer (≤90d)",
                            valor = "${sim} %.2f".format(Locale.US, valorPorVencer),
                            tag = tagVencer,
                            esPositivo = inventario.detalleVencidosYa.isEmpty(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (inventario.productosSinCostoDefinido > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.ambar.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${inventario.productosSinCostoDefinido} producto(s) tienen stock físico pero costo $sim 0.00; no suman al valorizado hasta registrar su costo.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = EstiloApple.textoTitulo
                )
            }
        }
    }
}
