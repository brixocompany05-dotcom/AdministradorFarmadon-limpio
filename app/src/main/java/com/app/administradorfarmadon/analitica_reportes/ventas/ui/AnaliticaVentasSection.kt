package com.app.administradorfarmadon.analitica_reportes.ventas.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.EstadoVacioSaaS
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.PanelHorariosPunta
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.PanelMediosDePago
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.PanelVentasPorVendedor
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.TablaLibroDiarioVentas
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.util.Locale

/**
 * Submódulo: Ventas.
 * Diseño Maestro-Detalle en 2 columnas sin pestañas dobles ni KPIs repetitivos:
 * - Izquierda: Libro diario de comprobantes listo para buscar, filtrar y abrir constancia.
 * - Derecha: Total cobrado neto, métodos de cobro, horas punta y cajeros.
 */
@Composable
fun AnaliticaVentasSection(
    ventas: List<Venta>,
    devoluciones: List<DevolucionVenta>,
    metricas: MetricasVentas,
    periodo: String,
    sedeNombre: String = "",
    s: MedidaAdaptativa,
    onVerDetalleVenta: (Venta) -> Unit,
    monedaSimbolo: String = "S/"
) {
    if (ventas.isEmpty() && devoluciones.isEmpty()) {
        EstadoVacioSaaS(
            titulo = "Sin ventas en este período",
            subtitulo = "No se registran comprobantes cobrados para las fechas seleccionadas en $periodo."
        )
        return
    }

    val ventasAnalytics = remember(ventas, devoluciones) {
        AnaliticaCalculadora.calcularVentas(ventas, devoluciones)
    }

    val totalEmitidos = ventas.size
    val boletas = remember(ventas) {
        ventas.filter { it.tipoComprobante.contains("BOLETA", ignoreCase = true) || it.serie.startsWith("B", ignoreCase = true) }
    }
    val facturas = remember(ventas) {
        ventas.filter { it.tipoComprobante.contains("FACTURA", ignoreCase = true) || it.serie.startsWith("F", ignoreCase = true) }
    }
    val conDevolucion = remember(ventas) {
        ventas.filter {
            it.estado == Venta.ESTADO_DEVOLUCION_PARCIAL ||
                it.estado == Venta.ESTADO_DEVOLUCION_TOTAL ||
                it.totalDevueltoProrrateado > 0.0 ||
                it.totalDevuelto > 0.0
        }
    }
    val anulados = remember(ventas) {
        ventas.filter { it.estado == Venta.ESTADO_ANULADA }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= 820.dp) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                // ── COLUMNA IZQUIERDA: LIBRO DIARIO DIRECTO ──
                TablaLibroDiarioVentas(
                    ventas = ventas,
                    periodo = periodo,
                    totalEmitidos = totalEmitidos,
                    boletasCount = boletas.size,
                    facturasCount = facturas.size,
                    conDevolucionCount = conDevolucion.size,
                    anuladosCount = anulados.size,
                    boletas = boletas,
                    facturas = facturas,
                    conDevolucion = conDevolucion,
                    anulados = anulados,
                    onVerDetalleVenta = onVerDetalleVenta,
                    monedaSimbolo = monedaSimbolo,
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                )

                // ── COLUMNA DERECHA: RESUMEN LIMPIO SIN REPETICIONES ──
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TarjetaTotalCobradoVentas(
                        metricas = metricas,
                        sim = monedaSimbolo
                    )

                    PanelMediosDePago(
                        ventasPorMetodo = metricas.ventasPorMetodo,
                        ticketsPorMetodo = metricas.ticketsPorMetodo,
                        totalNeto = metricas.ventasNetas,
                        monedaSimbolo = monedaSimbolo,
                        modifier = Modifier.fillMaxWidth()
                    )

                    PanelHorariosPunta(
                        ventasPorHora = ventasAnalytics.ventasPorHoraTurno,
                        ticketsPorHora = ventasAnalytics.ticketsPorHora,
                        totalNeto = metricas.ventasNetas,
                        monedaSimbolo = monedaSimbolo,
                        modifier = Modifier.fillMaxWidth()
                    )

                    PanelVentasPorVendedor(
                        ventasPorVendedor = ventasAnalytics.ventasPorVendedor,
                        ticketsPorVendedor = ventasAnalytics.ticketsPorVendedor,
                        totalNeto = metricas.ventasNetas,
                        monedaSimbolo = monedaSimbolo,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TarjetaTotalCobradoVentas(
                    metricas = metricas,
                    sim = monedaSimbolo
                )
                TablaLibroDiarioVentas(
                    ventas = ventas,
                    periodo = periodo,
                    totalEmitidos = totalEmitidos,
                    boletasCount = boletas.size,
                    facturasCount = facturas.size,
                    conDevolucionCount = conDevolucion.size,
                    anuladosCount = anulados.size,
                    boletas = boletas,
                    facturas = facturas,
                    conDevolucion = conDevolucion,
                    anulados = anulados,
                    onVerDetalleVenta = onVerDetalleVenta,
                    monedaSimbolo = monedaSimbolo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                )
                PanelMediosDePago(
                    ventasPorMetodo = metricas.ventasPorMetodo,
                    ticketsPorMetodo = metricas.ticketsPorMetodo,
                    totalNeto = metricas.ventasNetas,
                    monedaSimbolo = monedaSimbolo,
                    modifier = Modifier.fillMaxWidth()
                )
                PanelHorariosPunta(
                    ventasPorHora = ventasAnalytics.ventasPorHoraTurno,
                    ticketsPorHora = ventasAnalytics.ticketsPorHora,
                    totalNeto = metricas.ventasNetas,
                    monedaSimbolo = monedaSimbolo,
                    modifier = Modifier.fillMaxWidth()
                )
                PanelVentasPorVendedor(
                    ventasPorVendedor = ventasAnalytics.ventasPorVendedor,
                    ticketsPorVendedor = ventasAnalytics.ticketsPorVendedor,
                    totalNeto = metricas.ventasNetas,
                    monedaSimbolo = monedaSimbolo,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TarjetaTotalCobradoVentas(
    metricas: MetricasVentas,
    sim: String
) {
    val opsTexto = if (metricas.cantidadTransacciones == 1) "1 venta cobrada" else "${metricas.cantidadTransacciones} ventas cobradas"
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "TOTAL COBRADO",
                    style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp, letterSpacing = 0.4.sp),
                    color = EstiloApple.textoMuted
                )
                Text(
                    text = "$sim %.2f".format(Locale.US, metricas.ventasNetas),
                    style = EstiloApple.cifra.copy(
                        fontSize = 26.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoTitulo
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = opsTexto,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoTitulo
                )
                Text(
                    text = "Ticket prom. $sim %.2f".format(Locale.US, metricas.ticketPromedio),
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoMuted
                )
            }
        }
    }
}
