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

        // Condición comercial pactada: es el dato que las tarjetas no muestran
        // (lo pagado y la deuda ya están arriba, no se repiten).
        Surface(
            color = EstiloApple.fondoPista,
            shape = RoundedCornerShape(EstiloApple.radioCampo),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Condición pactada",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
                Text(
                    text = "Contado ${sim} %.2f  ·  Crédito ${sim} %.2f".format(
                        Locale.US, compras.comprasContado, compras.comprasCredito
                    ),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    )
                )
            }
        }
    }
}
