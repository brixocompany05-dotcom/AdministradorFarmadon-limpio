package com.app.administradorfarmadon.analitica_reportes.resumen.logica

import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.ResumenAnalytics
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Calculadora pura y determinista para el módulo de Resumen Ejecutivo (R4, R8, R12).
 */
object CalculadoraResumenAnalitica {

    fun calcularResumen(
        ventas: Collection<Venta>,
        devoluciones: Collection<DevolucionVenta>
    ): ResumenAnalytics {
        val m = AnaliticaCalculadora.calcular(ventas, devoluciones)
        return ResumenAnalytics(
            ventasNetas = m.ventasNetas,
            ventasBrutas = m.ventasBrutas,
            totalDevoluciones = m.devoluciones,
            costoNeto = m.costoNeto,
            utilidadBruta = m.utilidadBruta,
            margenBruto = m.margenBruto,
            igvTotal = m.igvTotal,
            cantidadTransacciones = m.cantidadTransacciones,
            ticketPromedio = m.ticketPromedio,
            tieneCostosEstimados = m.tieneCostosEstimados
        )
    }
}
