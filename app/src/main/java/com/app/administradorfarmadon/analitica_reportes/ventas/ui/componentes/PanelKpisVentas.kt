package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MetricKpiSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import java.util.Locale

/**
 * Panel de KPIs ejecutivos de ventas y facturación comercial (Enterprise SaaS 2026).
 *
 * @param metricas Métricas consolidadas de ventas.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelKpisVentas(
    metricas: MetricasVentas,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricKpiSaaS(
                titulo = "Ventas netas",
                valor = "${sim} %.2f".format(Locale.US, metricas.ventasNetas),
                tag = "Total cobrado real",
                colorValor = FDColors.Primary,
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "Ventas brutas",
                valor = "${sim} %.2f".format(Locale.US, metricas.ventasBrutas),
                tag = if (metricas.devoluciones > 0.0) {
                    "−${sim} %.2f en devoluciones".format(Locale.US, metricas.devoluciones)
                } else {
                    "Sin devoluciones"
                },
                esPositivo = metricas.devoluciones <= 0.0,
                colorValor = FDColors.TextPrimary,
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
                tag = "Gasto promedio por operación",
                colorValor = FDColors.Success,
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "Comprobantes cobrados",
                valor = "${metricas.cantidadTransacciones} ops",
                tag = "Emitidos en el período",
                modifier = Modifier.weight(1f)
            )
        }
    }
}
