package com.app.administradorfarmadon.analitica_reportes.resumen.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.EstadoVacioSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.AlertaVerdadNegocio
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.DineroYCajaAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.EstadoResultadoNegocio
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.analitica_reportes.resumen.ui.componentes.PanelEstadoResultados
import com.app.administradorfarmadon.analitica_reportes.resumen.ui.componentes.TarjetaResumenEjecutiva
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import java.util.Locale
import kotlin.math.abs

/**
 * Submódulo: Resumen General Ejecutivo (Balance Financiero, P&L y Control de Caja).
 * Orquesta encabezado, alertas del negocio, tarjetas ejecutivas y balance de resultados.
 */
@Composable
fun AnaliticaResumenSection(
    metricas: MetricasVentas,
    estadoResultado: EstadoResultadoNegocio = EstadoResultadoNegocio(),
    dineroYCaja: DineroYCajaAnalytics = DineroYCajaAnalytics(),
    alertasVerdad: List<AlertaVerdadNegocio> = emptyList(),
    compras: ComprasAnalytics = ComprasAnalytics(),
    periodo: String,
    sedeNombre: String = "Todas las sedes",
    s: MedidaAdaptativa,
    esVacio: Boolean,
    onNavegarSubSeccion: (String) -> Unit = {}
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── ENCABEZADO EJECUTIVO ──────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Resumen General",
                    style = FDType.Heading1.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Período: $periodo · Sede: $sedeNombre",
                    style = FDType.Caption.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }
        }

        // ── BANNER DE ALERTAS SOBRIAS DE LA VERDAD ────────────────────────────
        if (alertasVerdad.isNotEmpty()) {
            Surface(
                color = FDColors.Surface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    alertasVerdad.forEach { alerta ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (alerta.severidad == "ERROR") Icons.Default.ErrorOutline else Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = if (alerta.severidad == "ERROR") FDColors.Error else FDColors.Warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${alerta.titulo}:",
                                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = if (alerta.severidad == "ERROR") FDColors.Error else FDColors.TextPrimary
                            )
                            Text(
                                text = alerta.descripcion,
                                style = FDType.Caption.copy(fontSize = 11.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (esVacio) {
            EstadoVacioSaaS(
                titulo = "Sin movimientos en este período",
                subtitulo = "No se registraron ventas, cobros, compras ni aperturas de caja en $periodo para $sedeNombre."
            )
        } else {
            // ── 4 TARJETAS EN GRID 2x2 CON AIRE (héroes arriba, secundarias abajo) ──
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Ganancia Real (héroe destacada)
                    TarjetaResumenEjecutiva(
                        titulo = if (estadoResultado.tieneCostosEstimados) "GANANCIA NETA (ESTIMADA)" else "GANANCIA NETA REAL",
                        monto = "${sim} %.2f".format(Locale.US, estadoResultado.utilidadNeta),
                        subtitulo = "Margen neto: %.1f%%".format(Locale.US, estadoResultado.margenNeto),
                        tag = if (estadoResultado.utilidadNeta >= 0.0) "Neto positivo" else "Déficit",
                        icono = Icons.Default.AttachMoney,
                        destacado = true,
                        esNegativo = estadoResultado.utilidadNeta < 0.0,
                        modifier = Modifier.weight(1f)
                    )

                    // 2. Ventas Totales (héroe)
                    TarjetaResumenEjecutiva(
                        titulo = "VENTAS COBRADAS",
                        monto = "${sim} %.2f".format(Locale.US, metricas.ventasNetas),
                        subtitulo = "${metricas.cantidadTransacciones} operaciones",
                        tag = "Ticket ${sim} %.2f".format(Locale.US, metricas.ticketPromedio),
                        icono = Icons.Default.TrendingUp,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 3. Compras Realizadas
                    TarjetaResumenEjecutiva(
                        titulo = "COMPRAS FACTURADAS",
                        monto = "${sim} %.2f".format(Locale.US, compras.comprasNetas),
                        subtitulo = "${compras.cantidadFacturasCompra} facturas",
                        tag = "Contado ${sim} %.2f".format(Locale.US, compras.comprasContado),
                        icono = Icons.Default.LocalShipping,
                        modifier = Modifier.weight(1f)
                    )

                    // 4. Dinero en Caja
                    val subCaja = when {
                        dineroYCaja.diferenciaCajaTotal < -0.01 -> "Faltante: -${sim} %.2f".format(Locale.US, abs(dineroYCaja.diferenciaCajaTotal))
                        dineroYCaja.diferenciaCajaTotal > 0.01 -> "Sobrante: +${sim} %.2f".format(Locale.US, dineroYCaja.diferenciaCajaTotal)
                        dineroYCaja.cantidadTurnosCerrados == 0 -> "Sin arqueos cerrados aún"
                        else -> "Gavetas cuadradas"
                    }
                    TarjetaResumenEjecutiva(
                        titulo = "DINERO EN CAJA",
                        monto = "${sim} %.2f".format(Locale.US, dineroYCaja.cajaEsperadaTotal),
                        subtitulo = subCaja,
                        tag = "${dineroYCaja.cantidadTurnosCerrados} turnos",
                        icono = Icons.Default.PointOfSale,
                        esNegativo = dineroYCaja.diferenciaCajaTotal < -0.01,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // ── BALANCE FINANCIERO DEL PERÍODO (P&L REAL Y CONTROL DE GAVETA) ──
            PanelEstadoResultados(
                metricas = metricas,
                estadoResultado = estadoResultado,
                dineroYCaja = dineroYCaja,
                compras = compras
            )
        }
    }
}
