package com.app.administradorfarmadon.analitica_reportes.rentabilidad.logica

import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.EstadoResultadoNegocio
import com.app.administradorfarmadon.analitica_reportes.modelo.MargenProductoItem
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.analitica_reportes.modelo.RentabilidadAnalytics
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Calculadora pura y determinista para el módulo de Rentabilidad y Margen Real (R4, R8, R12).
 */
object CalculadoraRentabilidadAnalitica {

    fun calcularRentabilidad(
        ventas: Collection<Venta>,
        devoluciones: Collection<DevolucionVenta>
    ): RentabilidadAnalytics {
        val m = AnaliticaCalculadora.calcular(ventas, devoluciones)
        val noAnuladas = ventas.filter { it.estado != Venta.ESTADO_ANULADA }

        val prodVentas = mutableMapOf<String, Double>()
        val prodCosto = mutableMapOf<String, Double>()
        val prodNombres = mutableMapOf<String, String>()
        val prodPresentaciones = mutableMapOf<String, String>()
        val prodUnidadesVendidas = mutableMapOf<String, Int>()
        val prodUnidadesDevueltas = mutableMapOf<String, Int>()

        for (v in noAnuladas) {
            val factorDesc = if (v.subtotal > 0.0) (v.total / v.subtotal).coerceIn(0.0, 1.0) else 1.0
            for (it in v.items) {
                val pid = it.productoId.trim().ifBlank { "SIN_ID_${it.nombreProducto.trim().ifBlank { "SIN_NOMBRE" }}" }
                val pres = it.presentacionNombre.trim()
                val key = if (pres.isNotBlank()) "${pid}__${pres}" else pid
                val nombreConPres = if (pres.isNotBlank()) "${it.nombreProducto.trim()} ($pres)" else it.nombreProducto.trim()
                if (prodNombres[key].isNullOrBlank()) prodNombres[key] = nombreConPres.ifBlank { "Producto sin nombre" }
                if (prodPresentaciones[key].isNullOrBlank()) prodPresentaciones[key] = pres
                prodVentas[key] = AnaliticaCalculadora.redondear2((prodVentas[key] ?: 0.0) + it.subtotal * factorDesc)
                prodCosto[key] = AnaliticaCalculadora.redondear2((prodCosto[key] ?: 0.0) + it.costoTotalReal)
                prodUnidadesVendidas[key] = (prodUnidadesVendidas[key] ?: 0) + it.cantidad
            }
        }
        // Restar devoluciones del período por producto y presentación para que Σ productos == neto central (sin pérdida).
        for (d in devoluciones) {
            for (it in d.items) {
                val pid = it.productoId.trim().ifBlank { "SIN_ID_${it.nombreProducto.trim().ifBlank { "SIN_NOMBRE" }}" }
                val pres = it.presentacionNombre.trim()
                val key = if (pres.isNotBlank()) "${pid}__${pres}" else pid
                val nombreConPres = if (pres.isNotBlank()) "${it.nombreProducto.trim()} ($pres)" else it.nombreProducto.trim()
                if (prodNombres[key].isNullOrBlank()) prodNombres[key] = nombreConPres.ifBlank { "Producto sin nombre" }
                if (prodPresentaciones[key].isNullOrBlank()) prodPresentaciones[key] = pres
                prodVentas[key] = AnaliticaCalculadora.redondear2((prodVentas[key] ?: 0.0) - it.monto)
                // La venta se devuelve siempre (se resta de ventas), pero el
                // costo solo vuelve al inventario si el producto es APTO.
                // En merma el costo sigue siendo COGS y no se resta dos veces.
                if (CondicionDevolucion.esAptaParaReventa(it.condicion)) {
                    prodCosto[key] = AnaliticaCalculadora.redondear2((prodCosto[key] ?: 0.0) - it.montoCosto)
                }
                prodUnidadesDevueltas[key] = (prodUnidadesDevueltas[key] ?: 0) + it.cantidad
            }
        }

        val listaProductos = prodVentas.keys.map { key ->
            val vNet = AnaliticaCalculadora.redondear2(prodVentas[key] ?: 0.0)
            val cNet = AnaliticaCalculadora.redondear2(prodCosto[key] ?: 0.0)
            val util = AnaliticaCalculadora.redondear2(vNet - cNet)
            val margen = if (vNet > 0.0) AnaliticaCalculadora.redondear2((util / vNet) * 100.0) else 0.0
            MargenProductoItem(
                productoId = key,
                nombre = prodNombres[key] ?: key,
                presentacion = prodPresentaciones[key] ?: "",
                unidadesVendidas = prodUnidadesVendidas[key] ?: 0,
                unidadesDevueltas = prodUnidadesDevueltas[key] ?: 0,
                ventasNetas = vNet,
                costoNeto = cNet,
                utilidad = util,
                margenPorcentaje = margen,
                esEstimado = cNet <= 0.0
            )
        }

        val candidatosConCosto = listaProductos.filter { !it.esEstimado && it.ventasNetas > 0 }

        // 1. Mayor Margen (% descendente)
        val topMargen = candidatosConCosto.sortedByDescending { it.margenPorcentaje }.take(5)
        val idsEnTop = topMargen.map { it.productoId }.toSet()

        // 2. Mayor Ganancia en Dinero (+S/ descendente)
        val topDinero = candidatosConCosto.sortedByDescending { it.utilidad }.take(5)

        // 3. Menor Margen / Ajustado (sin solapar el top de margen, con margen positivo)
        val bajoMargen = candidatosConCosto
            .filter { it.productoId !in idsEnTop && it.utilidad >= 0.0 }
            .sortedBy { it.margenPorcentaje }
            .take(5)

        // 4. Productos con Pérdida (utilidad negativa: venta por debajo de costo o devoluciones)
        val conPerdida = listaProductos.filter { it.esPerdida }.sortedBy { it.utilidad }

        // 5. Todos los productos vendidos en el período ordenados por utilidad
        val todosValidos = listaProductos.filter { it.ventasNetas > 0 || it.esPerdida }.sortedByDescending { it.utilidad }

        return RentabilidadAnalytics(
            utilidadBruta = m.utilidadBruta,
            margenGeneral = m.margenBruto,
            costoVentasCogs = m.costoNeto,
            tieneCostosEstimados = m.tieneCostosEstimados,
            porcentajeSinCostoCongelado = m.porcentajeSinCostoCongelado,
            cantidadVentasSinCosto = m.cantidadVentasSinCosto,
            productosMayorMargen = topMargen,
            productosMayorGananciaDinero = topDinero,
            productosMenorMargen = bajoMargen,
            productosConPerdida = conPerdida,
            todosLosProductos = todosValidos
        )
    }

    fun calcularEstadoResultadoNegocio(
        metricas: MetricasVentas,
        gastosOperativos: Double,
        diferenciaCaja: Double = 0.0
    ): EstadoResultadoNegocio {
        val faltante = if (diferenciaCaja < -0.01) kotlin.math.abs(diferenciaCaja) else 0.0
        val utilidadNeta = AnaliticaCalculadora.redondear2(metricas.utilidadBruta - gastosOperativos - faltante)
        val margenNeto = if (metricas.ventasNetas > 0.0) {
            AnaliticaCalculadora.redondear2((utilidadNeta / metricas.ventasNetas) * 100.0)
        } else 0.0

        return EstadoResultadoNegocio(
            ventasNetas = metricas.ventasNetas,
            costoVentasCogs = metricas.costoNeto,
            utilidadBruta = metricas.utilidadBruta,
            margenBruto = metricas.margenBruto,
            gastosOperativos = AnaliticaCalculadora.redondear2(gastosOperativos),
            faltanteCaja = AnaliticaCalculadora.redondear2(faltante),
            utilidadNeta = utilidadNeta,
            margenNeto = margenNeto,
            tieneCostosEstimados = metricas.tieneCostosEstimados
        )
    }
}
