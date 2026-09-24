package com.app.administradorfarmadon.analitica_reportes.ventas.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.EstadoVacioSaaS
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.PanelControlEquipo
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.PanelHorariosPunta
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.PanelKpisVentas
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.PanelMediosDePago
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.PanelVentasPorVendedor
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.TablaLibroDiarioVentas
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Submódulo: Ventas (Volumen Comercial, Comportamiento y Auditoría de Comprobantes).
 * Orquesta paneles de KPIs, Canales de Cobro, Horarios Punta, Vendedores, Control de Equipo y Libro Diario.
 */
@Composable
fun AnaliticaVentasSection(
    ventas: List<Venta>,
    devoluciones: List<DevolucionVenta>,
    metricas: MetricasVentas,
    periodo: String,
    sedeNombre: String = "Todas las sedes",
    s: MedidaAdaptativa,
    onVerDetalleVenta: (Venta) -> Unit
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── 1. KPIS DEL RITMO COMERCIAL (2x2 con aire) ──
        PanelKpisVentas(
            metricas = metricas,
            cantidadBoletas = boletas.size,
            cantidadFacturas = facturas.size
        )

        // ── 2. COMPORTAMIENTO COMERCIAL EN GRID AIREADO (2 arriba + 1 ancho abajo) ──
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(260.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PanelMediosDePago(
                    ventasPorMetodo = metricas.ventasPorMetodo,
                    ticketsPorMetodo = metricas.ticketsPorMetodo,
                    totalNeto = metricas.ventasNetas,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )

                PanelHorariosPunta(
                    ventasPorHora = ventasAnalytics.ventasPorHoraTurno,
                    ticketsPorHora = ventasAnalytics.ticketsPorHora,
                    totalNeto = metricas.ventasNetas,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            PanelVentasPorVendedor(
                ventasPorVendedor = ventasAnalytics.ventasPorVendedor,
                ticketsPorVendedor = ventasAnalytics.ticketsPorVendedor,
                totalNeto = metricas.ventasNetas,
                modifier = Modifier.fillMaxWidth().height(220.dp)
            )
        }

        // ── 2B. CONTROL DEL EQUIPO: DESCUENTOS, RECETAS Y DEVOLUCIONES ──
        PanelControlEquipo(
            ventas = ventas,
            devoluciones = devoluciones,
            periodo = periodo
        )

        // ── 3. AUDITORÍA DE COMPROBANTES: EL LIBRO DIARIO DE VENTAS ──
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
            onVerDetalleVenta = onVerDetalleVenta
        )
    }
}
