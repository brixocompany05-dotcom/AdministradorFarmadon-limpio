package com.app.administradorfarmadon.analitica_reportes.caja.ui.componentes

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MetricKpiSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import java.util.Locale

/**
 * Panel de KPIs ejecutivos de sesiones de caja y arqueo de turnos (Enterprise SaaS 2026).
 *
 * @param metricas Métricas de ventas y cobros por método.
 * @param sesiones Lista de sesiones/turnos de caja del período.
 * @param movimientos Movimientos de ingresos/egresos de caja.
 * @param periodo Etiqueta legible del período.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelKpisCaja(
    metricas: MetricasVentas,
    sesiones: List<CajaSesion>,
    movimientos: List<MovimientoCaja>,
    periodo: String,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val cobrosNetos = metricas.ventasPorMetodo
    val totalEfectivo = cobrosNetos["EFECTIVO"] ?: (cobrosNetos["efectivo"] ?: 0.0)
    val totalDigital = cobrosNetos.filterKeys { it.uppercase(Locale.ROOT) != "EFECTIVO" }.values.sum()
    val totalEgresos = movimientos.filter { it.tipo.trim().lowercase(Locale.ROOT) == "egreso" || it.tipo.trim().lowercase(Locale.ROOT) == "retiro" }
        .sumOf { it.monto }
    val diferenciaTotal: Double = sesiones.sumOf { it.diferenciaEfectivo }
    val sim = monedaSimbolo

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MetricKpiSaaS(
            titulo = "SESIONES DE CAJA",
            valor = "${sesiones.size}",
            tag = "Turnos $periodo",
            icono = Icons.Default.PointOfSale,
            modifier = Modifier.weight(1f)
        )
        MetricKpiSaaS(
            titulo = "EFECTIVO COBRADO",
            valor = "${sim} %.2f".format(Locale.US, totalEfectivo),
            tag = "Gaveta en Mano",
            icono = Icons.Default.Paid,
            colorValor = FDColors.Success,
            modifier = Modifier.weight(1f)
        )
        MetricKpiSaaS(
            titulo = "DIGITAL & TARJETAS",
            valor = "${sim} %.2f".format(Locale.US, totalDigital),
            tag = "Bancos & Billeteras",
            icono = Icons.Default.CreditCard,
            colorValor = FDColors.Primary,
            modifier = Modifier.weight(1f)
        )
        MetricKpiSaaS(
            titulo = "DIFERENCIA ARQUEO",
            valor = "${sim} %.2f".format(Locale.US, diferenciaTotal),
            tag = if (kotlin.math.abs(diferenciaTotal) <= 0.01) "Caja Cuadrada" else "Con Descuadre",
            icono = Icons.Default.AccountBalanceWallet,
            colorValor = when {
                diferenciaTotal < -0.01 -> FDColors.Error
                diferenciaTotal > 0.01 -> FDColors.Warning
                else -> FDColors.Success
            },
            modifier = Modifier.weight(1f)
        )
    }
}
