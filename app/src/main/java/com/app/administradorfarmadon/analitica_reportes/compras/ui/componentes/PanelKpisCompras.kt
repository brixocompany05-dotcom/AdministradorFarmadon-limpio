package com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MetricKpiSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

/**
 * Panel de métricas y KPIs clave de facturas de compras a proveedores (Enterprise SaaS 2026).
 *
 * @param compras Métricas consolidadas del módulo de compras.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelKpisCompras(
    compras: ComprasAnalytics,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Fila de KPIs Principales de Compras
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricKpiSaaS(
                titulo = "TOTAL COMPRADO",
                valor = "${sim} %.2f".format(Locale.US, compras.comprasNetas),
                tag = "Contado ${sim} %.2f · Crédito ${sim} %.2f".format(Locale.US, compras.comprasContado, compras.comprasCredito),
                modifier = Modifier.weight(1.15f)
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
                modifier = Modifier.weight(0.85f)
            )
        }
    }
}
