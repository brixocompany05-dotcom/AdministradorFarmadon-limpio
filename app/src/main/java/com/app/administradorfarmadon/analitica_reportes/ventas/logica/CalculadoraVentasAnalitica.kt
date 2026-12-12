package com.app.administradorfarmadon.analitica_reportes.ventas.logica

import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.VentasAnalytics
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.util.Calendar

/**
 * Calculadora pura y determinista para el módulo de Ventas y Horarios (R4, R8, R12).
 */
object CalculadoraVentasAnalitica {

    fun calcularVentas(
        ventas: Collection<Venta>,
        devoluciones: Collection<DevolucionVenta>
    ): VentasAnalytics {
        val m = AnaliticaCalculadora.calcular(ventas, devoluciones)
        val noAnuladas = ventas.filter { it.estado != Venta.ESTADO_ANULADA }
        val devsByVentaId = devoluciones.groupBy { it.ventaId }

        val ventasPorHora = mutableMapOf<Int, Double>()
        val ticketsPorHora = mutableMapOf<Int, Int>()
        val ventasPorVendedor = mutableMapOf<String, Double>()
        val ticketsPorVendedor = mutableMapOf<String, Int>()
        val cal = Calendar.getInstance(AnaliticaCalculadora.TIMEZONE_LIMA)

        for (v in noAnuladas) {
            val montoDev = devsByVentaId[v.id]?.sumOf { it.montoReembolso } ?: 0.0
            val netoVenta = (v.total - montoDev).coerceAtLeast(0.0)
            if (netoVenta <= 0.0) continue

            if (v.fechaHoraMs > 0) {
                cal.timeInMillis = v.fechaHoraMs
                val hora = cal.get(Calendar.HOUR_OF_DAY)
                ventasPorHora[hora] = AnaliticaCalculadora.redondear2((ventasPorHora[hora] ?: 0.0) + netoVenta)
                ticketsPorHora[hora] = (ticketsPorHora[hora] ?: 0) + 1
            }
            val vendedor = v.cajeroNombre.trim().ifBlank { "SIN_ESPECIFICAR" }
            ventasPorVendedor[vendedor] = AnaliticaCalculadora.redondear2((ventasPorVendedor[vendedor] ?: 0.0) + netoVenta)
            ticketsPorVendedor[vendedor] = (ticketsPorVendedor[vendedor] ?: 0) + 1
        }

        val totalEfectivos = noAnuladas.count { it.estado != Venta.ESTADO_DEVOLUCION_TOTAL }

        return VentasAnalytics(
            totalDocumentos = ventas.size,
            totalDocumentosEfectivos = totalEfectivos,
            ventasNetas = m.ventasNetas,
            ventasBrutas = m.ventasBrutas,
            devoluciones = m.devoluciones,
            ticketPromedio = m.ticketPromedio,
            ventasPorHoraTurno = ventasPorHora,
            ticketsPorHora = ticketsPorHora,
            ventasPorVendedor = ventasPorVendedor,
            ticketsPorVendedor = ticketsPorVendedor
        )
    }
}
