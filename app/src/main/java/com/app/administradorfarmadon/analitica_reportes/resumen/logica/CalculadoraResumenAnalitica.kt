package com.app.administradorfarmadon.analitica_reportes.resumen.logica

import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.ResumenAnalytics
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Calculadora pura y determinista para el módulo de Resumen Ejecutivo.
 *
 * @deprecated Superada por el pipeline de cálculo consolidado centralizado en
 * [com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaConsolidador].
 * Se mantiene por compatibilidad histórica sin romper referencias existentes (R4, R6).
 */
@Deprecated(
    message = "Superada por el cálculo consolidado en AnaliticaConsolidador",
    level = DeprecationLevel.WARNING
)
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
