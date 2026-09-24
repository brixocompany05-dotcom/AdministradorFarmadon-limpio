package com.app.administradorfarmadon.analitica_reportes.resumen.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.DesgloseLineaFinanciera
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.DineroYCajaAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.EstadoResultadoNegocio
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale
import kotlin.math.abs

/** Balance Financiero del Negocio: Estado de Resultados Económico y Flujo de Gaveta. */
@Composable
fun PanelEstadoResultados(
    metricas: MetricasVentas,
    estadoResultado: EstadoResultadoNegocio,
    dineroYCaja: DineroYCajaAnalytics,
    compras: ComprasAnalytics,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "BALANCE FINANCIERO DEL PERÍODO (P&L REAL)",
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Ingresos netos, costos históricos de mercadería y deducciones reales del negocio",
                    style = FDType.Caption.copy(fontSize = 10.sp),
                    color = FDColors.TextSecondary
                )
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.35f))

            DesgloseLineaFinanciera("Ventas netas de mostrador", "${sim} %.2f".format(Locale.US, metricas.ventasNetas), FDColors.TextPrimary)
            DesgloseLineaFinanciera("Costo de mercadería vendida (COGS)", "− ${sim} %.2f".format(Locale.US, estadoResultado.costoVentasCogs), FDColors.TextSecondary)
            DesgloseLineaFinanciera("Ganancia comercial bruta", "= ${sim} %.2f (%.1f%%)".format(Locale.US, estadoResultado.utilidadBruta, estadoResultado.margenBruto), FDColors.TextPrimary, esDestacada = true)

            if (estadoResultado.gastosOperativos > 0.0) {
                DesgloseLineaFinanciera("Gastos operativos y retiros de gaveta", "− ${sim} %.2f".format(Locale.US, estadoResultado.gastosOperativos), FDColors.TextSecondary)
            }
            if (estadoResultado.faltanteCaja > 0.0) {
                DesgloseLineaFinanciera("Pérdida por faltante de dinero en gaveta", "− ${sim} %.2f".format(Locale.US, estadoResultado.faltanteCaja), FDColors.Error)
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.35f))

            Surface(
                color = if (estadoResultado.utilidadNeta >= 0.0) FDColors.Primary.copy(alpha = 0.08f) else FDColors.Error.copy(alpha = 0.08f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                    DesgloseLineaFinanciera(
                        if (estadoResultado.tieneCostosEstimados) "GANANCIA NETA (ESTIMADA)" else "GANANCIA NETA REAL",
                        "= ${sim} %.2f".format(Locale.US, estadoResultado.utilidadNeta),
                        if (estadoResultado.utilidadNeta >= 0.0) FDColors.Primary else FDColors.Error,
                        esDestacada = true
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.35f))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "CONTROL DE FLUJO DE EFECTIVO Y ARQUEOS",
                    style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextSecondary
                )
            }

            DesgloseLineaFinanciera(
                "Compras de mercadería a proveedores",
                "${sim} %.2f (Contado: ${sim} %.2f · Crédito: ${sim} %.2f)".format(Locale.US, compras.comprasNetas, compras.comprasContado, compras.comprasCredito),
                FDColors.TextSecondary
            )
            DesgloseLineaFinanciera("Fondo inicial entregado a cajas", "${sim} %.2f".format(Locale.US, dineroYCaja.aperturasTotal), FDColors.TextSecondary)
            DesgloseLineaFinanciera("Efectivo total esperado en gavetas", "${sim} %.2f".format(Locale.US, dineroYCaja.cajaEsperadaTotal), FDColors.TextPrimary)
            DesgloseLineaFinanciera("Efectivo contado físicamente en cierres", "${sim} %.2f".format(Locale.US, dineroYCaja.cajaContadaTotal), FDColors.TextPrimary)

            val difTexto = when {
                dineroYCaja.diferenciaCajaTotal < -0.01 -> "-${sim} %.2f (Faltante en gavetas)".format(Locale.US, abs(dineroYCaja.diferenciaCajaTotal))
                dineroYCaja.diferenciaCajaTotal > 0.01 -> "+${sim} %.2f (Sobrante en gavetas)".format(Locale.US, dineroYCaja.diferenciaCajaTotal)
                dineroYCaja.cantidadTurnosCerrados == 0 -> "Sin arqueos cerrados en el período"
                else -> "${sim} 0.00 (Cuadrada exacta)"
            }
            DesgloseLineaFinanciera(
                "Diferencia neta en arqueos",
                difTexto,
                if (dineroYCaja.diferenciaCajaTotal < -0.01) FDColors.Error else FDColors.TextPrimary,
                esDestacada = true
            )
        }
    }
}
