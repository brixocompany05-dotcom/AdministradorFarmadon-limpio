package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MetricKpiSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import java.util.Locale

/**
 * Panel de KPIs ejecutivos de ventas en una sola fila en tablet (4 columnas) o 2x2 en compacto.
 */
@Composable
fun PanelKpisVentas(
    metricas: MetricasVentas,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    val tagBrutas = if (metricas.devoluciones > 0.0) {
        "−${sim} %.2f devoluciones".format(Locale.US, metricas.devoluciones)
    } else {
        "Sin devoluciones"
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth >= 820.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricKpiSaaS(
                    titulo = "Ventas netas",
                    valor = "${sim} %.2f".format(Locale.US, metricas.ventasNetas),
                    tag = "Cobrado real",
                    modifier = Modifier.weight(1f)
                )
                MetricKpiSaaS(
                    titulo = "Ventas brutas",
                    valor = "${sim} %.2f".format(Locale.US, metricas.ventasBrutas),
                    tag = tagBrutas,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiSaaS(
                    titulo = "Ticket promedio",
                    valor = "${sim} %.2f".format(Locale.US, metricas.ticketPromedio),
                    tag = "Por operación",
                    modifier = Modifier.weight(1f)
                )
                MetricKpiSaaS(
                    titulo = "Comprobantes",
                    valor = "${metricas.cantidadTransacciones}",
                    tag = "Operaciones del período",
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricKpiSaaS(
                        titulo = "Ventas netas",
                        valor = "${sim} %.2f".format(Locale.US, metricas.ventasNetas),
                        tag = "Cobrado real",
                        modifier = Modifier.weight(1f)
                    )
                    MetricKpiSaaS(
                        titulo = "Ventas brutas",
                        valor = "${sim} %.2f".format(Locale.US, metricas.ventasBrutas),
                        tag = tagBrutas,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricKpiSaaS(
                        titulo = "Ticket promedio",
                        valor = "${sim} %.2f".format(Locale.US, metricas.ticketPromedio),
                        tag = "Por operación",
                        modifier = Modifier.weight(1f)
                    )
                    MetricKpiSaaS(
                        titulo = "Comprobantes",
                        valor = "${metricas.cantidadTransacciones}",
                        tag = "Operaciones del período",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
