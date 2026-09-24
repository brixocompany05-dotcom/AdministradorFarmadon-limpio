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

@Composable
fun PanelKpisVentas(
    metricas: MetricasVentas,
    cantidadBoletas: Int,
    cantidadFacturas: Int,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricKpiSaaS(
                titulo = "VENTAS NETAS",
                valor = "${sim} %.2f".format(Locale.US, metricas.ventasNetas),
                tag = "Total Cobrado Real",
                colorValor = FDColors.Primary,
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "VENTAS BRUTAS",
                valor = "${sim} %.2f".format(Locale.US, metricas.ventasBrutas),
                tag = if (metricas.devoluciones > 0.0) "-${sim} %.2f dev.".format(Locale.US, metricas.devoluciones) else "Sin devoluciones",
                colorValor = FDColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricKpiSaaS(
                titulo = "TICKET PROMEDIO",
                valor = "${sim} %.2f".format(Locale.US, metricas.ticketPromedio),
                tag = "Gasto Promedio / Cliente",
                colorValor = FDColors.Success,
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "COMPROBANTES COBRADOS",
                valor = "${metricas.cantidadTransacciones} ops",
                tag = "$cantidadBoletas Boletas · $cantidadFacturas Facturas",
                modifier = Modifier.weight(1f)
            )
        }
    }
}
