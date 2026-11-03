package com.app.administradorfarmadon.analitica_reportes.resumen.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.DesgloseLineaFinanciera
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.DineroYCajaAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.EstadoResultadoNegocio
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import java.util.Locale
import kotlin.math.abs

/**
 * Balance Financiero del Negocio: Estado de Resultados Económico (P&L) y
 * Flujo de Gaveta, con el aspecto de iOS.
 *
 * Es una tarjeta blanca con borde de pelo: el rótulo del bloque en gris, los
 * conceptos separados por líneas de pelo y la ganancia neta destacada en una
 * ficha de color (verde si ganó, roja si perdió).
 *
 * @param metricas Métricas comerciales de ventas netas.
 * @param estadoResultado Estado de resultados consolidado (COGS, márgenes, gastos).
 * @param dineroYCaja Auditoría y conciliación de gavetas de caja.
 * @param compras Métricas de compras a proveedores.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelEstadoResultados(
    metricas: MetricasVentas,
    estadoResultado: EstadoResultadoNegocio,
    dineroYCaja: DineroYCajaAnalytics,
    compras: ComprasAnalytics,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    val gananciaPositiva = estadoResultado.utilidadNeta >= 0.0

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // ── Rótulo del bloque ──
            Text(
                text = "Balance financiero del período",
                style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp)
            )
            Text(
                text = "Ingresos netos, costos históricos de mercadería y deducciones reales del negocio.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary
            )

            Spacer(modifier = Modifier.padding(top = 2.dp))
            LineaFina()

            DesgloseLineaFinanciera("Ventas netas de mostrador", "${sim} %.2f".format(Locale.US, metricas.ventasNetas), FDColors.TextPrimary)
            DesgloseLineaFinanciera("Costo de mercadería vendida (COGS)", "− ${sim} %.2f".format(Locale.US, estadoResultado.costoVentasCogs), FDColors.TextSecondary)
            DesgloseLineaFinanciera("Ganancia comercial bruta", "= ${sim} %.2f (%.1f%%)".format(Locale.US, estadoResultado.utilidadBruta, estadoResultado.margenBruto), FDColors.TextPrimary, esDestacada = true)

            if (estadoResultado.gastosOperativos > 0.0) {
                DesgloseLineaFinanciera("Gastos operativos y retiros de gaveta", "− ${sim} %.2f".format(Locale.US, estadoResultado.gastosOperativos), FDColors.TextSecondary)
            }
            if (estadoResultado.faltanteCaja > 0.0) {
                DesgloseLineaFinanciera("Pérdida por faltante de dinero en gaveta", "− ${sim} %.2f".format(Locale.US, estadoResultado.faltanteCaja), EstiloApple.rojo)
            }

            Spacer(modifier = Modifier.padding(top = 2.dp))
            LineaFina()

            // ── Ganancia neta: la cifra que resume el período ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(EstiloApple.radioCampo))
                    .background(
                        if (gananciaPositiva) {
                            EstiloApple.verde.copy(alpha = 0.10f)
                        } else {
                            EstiloApple.rojo.copy(alpha = 0.10f)
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                DesgloseLineaFinanciera(
                    if (estadoResultado.tieneCostosEstimados) "Ganancia neta (estimada)" else "Ganancia neta real",
                    "= ${sim} %.2f".format(Locale.US, estadoResultado.utilidadNeta),
                    if (gananciaPositiva) EstiloApple.verde else EstiloApple.rojo,
                    esDestacada = true
                )
            }

            Spacer(modifier = Modifier.padding(top = 4.dp))
            LineaFina()

            // ── Control de flujo de efectivo ──
            Text(
                text = "Control de flujo de efectivo y arqueos",
                style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                modifier = Modifier.padding(top = 6.dp)
            )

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
                if (dineroYCaja.diferenciaCajaTotal < -0.01) EstiloApple.rojo else FDColors.TextPrimary,
                esDestacada = true
            )
        }
    }
}
