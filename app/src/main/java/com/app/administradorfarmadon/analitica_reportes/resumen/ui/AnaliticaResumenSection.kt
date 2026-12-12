package com.app.administradorfarmadon.analitica_reportes.resumen.ui

import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.EstadoVacioSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.AlertaVerdadNegocio
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.DineroYCajaAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.EstadoResultadoNegocio
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.analitica_reportes.resumen.ui.componentes.PanelEstadoResultados
import com.app.administradorfarmadon.analitica_reportes.resumen.ui.componentes.TarjetaResumenEjecutiva
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale
import kotlin.math.abs

/**
 * Submódulo: Resumen General Ejecutivo (Balance Financiero, P&L y Control de Caja).
 * Orquesta encabezado, alertas del negocio, tarjetas ejecutivas y balance de resultados.
 *
 * @param metricas Métricas comerciales de ventas netas.
 * @param estadoResultado Estado de resultados consolidado.
 * @param dineroYCaja Datos de arqueos y gavetas de caja.
 * @param alertasVerdad Alertas honestas sobre inconsistencias en datos.
 * @param compras Métricas del módulo de compras.
 * @param periodo Etiqueta legible del período.
 * @param sedeNombre Sede en visualización.
 * @param s Medidas adaptativas.
 * @param esVacio Indica si no hay movimientos en el período.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param onNavegarSubSeccion Callback para navegación interna entre submódulos.
 */
@Composable
fun AnaliticaResumenSection(
    metricas: MetricasVentas,
    estadoResultado: EstadoResultadoNegocio = EstadoResultadoNegocio(),
    dineroYCaja: DineroYCajaAnalytics = DineroYCajaAnalytics(),
    alertasVerdad: List<AlertaVerdadNegocio> = emptyList(),
    compras: ComprasAnalytics = ComprasAnalytics(),
    inventario: InventarioAnalytics = InventarioAnalytics(),
    periodo: String,
    sedeNombre: String = "",
    s: MedidaAdaptativa,
    esVacio: Boolean,
    monedaSimbolo: String = "S/",
    onNavegarSubSeccion: (String) -> Unit = {}
) {
    val sim = monedaSimbolo
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── AVISOS DE LA VERDAD (iOS: banda con tinte, sin recuadro) ──────────────
        if (alertasVerdad.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                alertasVerdad.forEach { alerta ->
                    val colorAlerta = if (alerta.severidad == "ERROR") EstiloApple.rojo else EstiloApple.ambar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorAlerta.copy(alpha = 0.10f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (alerta.severidad == "ERROR") Icons.Default.ErrorOutline else Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = colorAlerta,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = alerta.titulo,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FDColors.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = alerta.descripcion,
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 2,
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
                subtitulo = if (sedeNombre.isNotBlank()) {
                    "No se registraron ventas, cobros, compras ni aperturas de caja en $periodo para $sedeNombre."
                } else {
                    "No se registraron ventas, cobros, compras ni aperturas de caja en $periodo."
                }
            )
        } else {
            val subCaja = when {
                dineroYCaja.diferenciaCajaTotal < -0.01 -> "Faltante: -${sim} %.2f".format(Locale.US, abs(dineroYCaja.diferenciaCajaTotal))
                dineroYCaja.diferenciaCajaTotal > 0.01 -> "Sobrante: +${sim} %.2f".format(Locale.US, dineroYCaja.diferenciaCajaTotal)
                dineroYCaja.cantidadTurnosCerrados == 0 -> "Sin arqueos cerrados"
                else -> "Gavetas cuadradas"
            }

            val textoOps = if (metricas.cantidadTransacciones == 1) "1 operación" else "${metricas.cantidadTransacciones} operaciones"
            val textoFacts = if (compras.cantidadFacturasCompra == 1) "1 factura" else "${compras.cantidadFacturasCompra} facturas"
            val textoTurnos = if (dineroYCaja.cantidadTurnosCerrados == 1) "1 turno" else "${dineroYCaja.cantidadTurnosCerrados} turnos"

            // ── 4 TARJETAS KPI COMPACTAS (4 en fila en tablet, 2x2 en compacto) ──
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= 820.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TarjetaResumenEjecutiva(
                            titulo = if (estadoResultado.tieneCostosEstimados) "Ganancia (est.)" else "Ganancia neta",
                            monto = "${sim} %.2f".format(Locale.US, estadoResultado.utilidadNeta),
                            subtitulo = "Margen %.1f%%".format(Locale.US, estadoResultado.margenNeto),
                            tag = if (estadoResultado.utilidadNeta >= 0.0) "Positiva" else "Déficit",
                            icono = Icons.Default.AttachMoney,
                            destacado = true,
                            esNegativo = estadoResultado.utilidadNeta < 0.0,
                            modifier = Modifier.weight(1f)
                        )
                        TarjetaResumenEjecutiva(
                            titulo = "Ventas",
                            monto = "${sim} %.2f".format(Locale.US, metricas.ventasNetas),
                            subtitulo = textoOps,
                            tag = "Ticket ${sim} %.2f".format(Locale.US, metricas.ticketPromedio),
                            icono = Icons.Default.TrendingUp,
                            modifier = Modifier.weight(1f)
                        )
                        TarjetaResumenEjecutiva(
                            titulo = "Compras",
                            monto = "${sim} %.2f".format(Locale.US, compras.comprasNetas),
                            subtitulo = textoFacts,
                            tag = "Deuda ${sim} %.2f".format(Locale.US, compras.deudaPendienteProveedores),
                            icono = Icons.Default.LocalShipping,
                            modifier = Modifier.weight(1f)
                        )
                        TarjetaResumenEjecutiva(
                            titulo = "Caja",
                            monto = "${sim} %.2f".format(Locale.US, dineroYCaja.cajaEsperadaTotal),
                            subtitulo = subCaja,
                            tag = textoTurnos,
                            icono = Icons.Default.PointOfSale,
                            esNegativo = dineroYCaja.diferenciaCajaTotal < -0.01,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TarjetaResumenEjecutiva(
                                titulo = if (estadoResultado.tieneCostosEstimados) "Ganancia (est.)" else "Ganancia neta",
                                monto = "${sim} %.2f".format(Locale.US, estadoResultado.utilidadNeta),
                                subtitulo = "Margen %.1f%%".format(Locale.US, estadoResultado.margenNeto),
                                tag = if (estadoResultado.utilidadNeta >= 0.0) "Positiva" else "Déficit",
                                icono = Icons.Default.AttachMoney,
                                destacado = true,
                                esNegativo = estadoResultado.utilidadNeta < 0.0,
                                modifier = Modifier.weight(1f)
                            )
                            TarjetaResumenEjecutiva(
                                titulo = "Ventas",
                                monto = "${sim} %.2f".format(Locale.US, metricas.ventasNetas),
                                subtitulo = textoOps,
                                tag = "Ticket ${sim} %.2f".format(Locale.US, metricas.ticketPromedio),
                                icono = Icons.Default.TrendingUp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TarjetaResumenEjecutiva(
                                titulo = "Compras",
                                monto = "${sim} %.2f".format(Locale.US, compras.comprasNetas),
                                subtitulo = textoFacts,
                                tag = "Deuda ${sim} %.2f".format(Locale.US, compras.deudaPendienteProveedores),
                                icono = Icons.Default.LocalShipping,
                                modifier = Modifier.weight(1f)
                            )
                            TarjetaResumenEjecutiva(
                                titulo = "Caja",
                                monto = "${sim} %.2f".format(Locale.US, dineroYCaja.cajaEsperadaTotal),
                                subtitulo = subCaja,
                                tag = textoTurnos,
                                icono = Icons.Default.PointOfSale,
                                esNegativo = dineroYCaja.diferenciaCajaTotal < -0.01,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // ── PULSO CONECTADO DE LA FARMACIA (Resultados + Operación por módulo) ──
            PanelEstadoResultados(
                metricas = metricas,
                estadoResultado = estadoResultado,
                dineroYCaja = dineroYCaja,
                compras = compras,
                inventario = inventario,
                monedaSimbolo = monedaSimbolo,
                onNavegarSubSeccion = onNavegarSubSeccion
            )
        }
    }
}
