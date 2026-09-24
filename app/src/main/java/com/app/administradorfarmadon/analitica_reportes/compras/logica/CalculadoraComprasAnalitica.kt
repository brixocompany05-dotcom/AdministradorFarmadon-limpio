package com.app.administradorfarmadon.analitica_reportes.compras.logica

import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra

/**
 * Calculadora pura y determinista para el módulo de Compras a Proveedores (R4, R8, R12).
 */
object CalculadoraComprasAnalitica {

    fun calcularCompras(facturasCompra: List<FacturaCompra>): ComprasAnalytics {
        val validas = facturasCompra.filter { f ->
            if (f.esAnulada) return@filter false
            val est = f.estadoPago.trim().uppercase()
            est != "CANCELADA" && est != "CANCELADO"
        }
        val comprasNetas = AnaliticaCalculadora.redondear2(validas.sumOf { it.totalEfectivo })
        val comprasContado = AnaliticaCalculadora.redondear2(validas.filter { it.esContado }.sumOf { it.totalEfectivo })
        val comprasCredito = AnaliticaCalculadora.redondear2(validas.filterNot { it.esContado }.sumOf { it.totalEfectivo })
        val totalPagado = AnaliticaCalculadora.redondear2(validas.sumOf { it.totalAbonadoReal })
        val deudaPendiente = AnaliticaCalculadora.redondear2(validas.sumOf { it.saldoPendienteReal })

        val porProveedor = mutableMapOf<String, Double>()
        for (f in validas) {
            val prov = f.proveedorNombre.trim().ifBlank { "SIN ESPECIFICAR" }
            porProveedor[prov] = AnaliticaCalculadora.redondear2((porProveedor[prov] ?: 0.0) + f.totalEfectivo)
        }

        val facturasOrdenadas = validas.sortedByDescending { f ->
            val fechaStr = f.fechaEmision.ifBlank { f.fechaRegistro }
            if (fechaStr.isBlank()) 0L
            else {
                try {
                    val partes = fechaStr.trim().split("/", "-")
                    if (partes.size == 3) {
                        if (fechaStr.contains("-") && partes[0].length == 4) {
                            partes[0].toLong() * 10000L + partes[1].toLong() * 100L + partes[2].toLong()
                        } else {
                            partes[2].toLong() * 10000L + partes[1].toLong() * 100L + partes[0].toLong()
                        }
                    } else 0L
                } catch (_: Exception) {
                    0L
                }
            }
        }

        return ComprasAnalytics(
            comprasNetas = comprasNetas,
            comprasContado = comprasContado,
            comprasCredito = comprasCredito,
            totalPagadoProveedores = totalPagado,
            deudaPendienteProveedores = deudaPendiente,
            cantidadFacturasCompra = validas.size,
            comprasPorProveedor = porProveedor,
            facturas = facturasOrdenadas
        )
    }
}
