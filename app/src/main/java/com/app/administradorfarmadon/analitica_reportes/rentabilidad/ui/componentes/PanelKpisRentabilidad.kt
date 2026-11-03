package com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MetricKpiSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.RentabilidadAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

/**
 * Panel de KPIs ejecutivos de rentabilidad, márgenes brutos y productos a pérdida (Enterprise SaaS 2026).
 *
 * @param rentabilidad Métricas consolidadas de rentabilidad y costos de venta.
 * @param tieneCostosEstimados Banderín de advertencia si existen ventas con costo estimado.
 * @param onVerPerdidas Callback para filtrar la tabla por productos con pérdida.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelKpisRentabilidad(
    rentabilidad: RentabilidadAnalytics,
    tieneCostosEstimados: Boolean,
    onVerPerdidas: () -> Unit,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Banner honesto si hay ventas con costo estimado (🟡 X% sin costo congelado)
        if (tieneCostosEstimados || rentabilidad.tieneCostosEstimados) {
            Surface(
                color = FDColors.WarningSubtle,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.WarningAmber, null, tint = FDColors.Warning, modifier = Modifier.size(20.dp))
                    val textoEstimado = if (rentabilidad.porcentajeSinCostoCongelado > 0.0) {
                        "Margen estimado: el %.1f%% de las ventas (%d ventas) se registró sin costo congelado al vender. El margen real puede variar.".format(
                            Locale.US,
                            rentabilidad.porcentajeSinCostoCongelado,
                            rentabilidad.cantidadVentasSinCosto
                        )
                    } else {
                        "Margen estimado: se detectaron ventas sin costo asignado al momento de la venta. El margen real puede variar."
                    }
                    Text(
                        text = textoEstimado,
                        style = FDType.BodySmall.copy(fontWeight = FontWeight.Medium),
                        color = FDColors.TextPrimary
                    )
                }
            }
        }

        // Alerta si hay productos con pérdida
        if (rentabilidad.productosConPerdida.isNotEmpty()) {
            Surface(
                color = FDColors.ErrorSubtle,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.TrendingDown, null, tint = FDColors.Error, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "ALERTA FINANCIERA: ${rentabilidad.productosConPerdida.size} producto(s) con margen negativo (pérdida)",
                            style = FDType.BodySmall.copy(fontWeight = FontWeight.Bold),
                            color = FDColors.Error
                        )
                        Text(
                            text = "Se vendieron por debajo de su costo de adquisición o las devoluciones superaron la facturación del período. Revise precios de venta o notas de crédito.",
                            style = FDType.Caption.copy(fontSize = 10.5.sp),
                            color = FDColors.TextPrimary
                        )
                    }
                    OutlinedButton(
                        onClick = onVerPerdidas,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, FDColors.Error),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = FDColors.Error),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Ver Pérdidas [ ${rentabilidad.productosConPerdida.size} ]", style = FDType.Caption.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        // KPIs Centrales
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricKpiSaaS(
                titulo = "UTILIDAD BRUTA",
                valor = "${sim} %.2f".format(Locale.US, rentabilidad.utilidadBruta),
                tag = "Total Ganancia Neta",
                colorValor = if (rentabilidad.utilidadBruta >= 0.0) FDColors.Primary else FDColors.Error,
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "MARGEN GENERAL",
                valor = "%.1f%%".format(Locale.US, rentabilidad.margenGeneral),
                tag = "Retorno Neto sobre Ventas",
                colorValor = if (rentabilidad.margenGeneral >= 25.0) FDColors.Success else FDColors.Warning,
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "COSTO DE LO VENDIDO (COGS)",
                valor = "${sim} %.2f".format(Locale.US, rentabilidad.costoVentasCogs),
                tag = "Costo Real al Vender",
                modifier = Modifier.weight(1f)
            )
        }
    }
}
