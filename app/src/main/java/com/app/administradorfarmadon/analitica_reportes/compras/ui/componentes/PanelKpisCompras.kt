package com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MetricKpiSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

@Composable
fun PanelKpisCompras(
    compras: ComprasAnalytics,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Fila de KPIs Principales de Compras
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricKpiSaaS(
                titulo = "TOTAL COMPRADO",
                valor = "${sim} %.2f".format(Locale.US, compras.comprasNetas),
                tag = "Mercadería Facturada",
                modifier = Modifier.weight(1.1f)
            )
            MetricKpiSaaS(
                titulo = "PAGADO REAL",
                valor = "${sim} %.2f".format(Locale.US, compras.totalPagadoProveedores),
                tag = "Contado + Abonos",
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "DEUDA PENDIENTE",
                valor = "${sim} %.2f".format(Locale.US, compras.deudaPendienteProveedores),
                tag = "Saldo por Liquidar",
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "COMPROBANTES",
                valor = "${compras.cantidadFacturasCompra}",
                tag = "Facturas y Boletas",
                modifier = Modifier.weight(0.9f)
            )
        }

        // Barra informativa de condición comercial pactada vs saldo pendiente
        Surface(
            color = FDColors.SurfaceElevated,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(0.6.dp, FDColors.Border.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Condición pactada: Contado ${sim} %.2f  ·  Crédito a plazos ${sim} %.2f".format(
                        Locale.US, compras.comprasContado, compras.comprasCredito
                    ),
                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    color = FDColors.TextSecondary
                )
                Text(
                    text = "Total Pagado: ${sim} %.2f  ·  Deuda Pendiente: ${sim} %.2f".format(
                        Locale.US, compras.totalPagadoProveedores, compras.deudaPendienteProveedores
                    ),
                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = if (compras.deudaPendienteProveedores > 0.01) FDColors.Warning else FDColors.Success
                )
            }
        }
    }
}
