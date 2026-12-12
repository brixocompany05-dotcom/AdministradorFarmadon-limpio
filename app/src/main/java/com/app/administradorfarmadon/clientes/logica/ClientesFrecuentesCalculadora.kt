package com.app.administradorfarmadon.clientes.logica

import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlin.math.round

/**
 * Resumen de un cliente frecuente calculado desde sus compras reales en la sede.
 */
data class ClienteFrecuenteResumen(
    val documento: String,
    val tipoDocumento: String,
    val nombre: String,
    val telefono: String,
    val puntos: Long,
    val comprasCount: Int,
    val totalComprado: Double,
    val ultimaCompraMs: Long,
    val productoHabitual: String,
    val comprasProductoHabitual: Int
)

/**
 * Calculadora pura JVM de Clientes Frecuentes (cero Firestore ni UI).
 *
 * Toma el directorio vigente y las ventas reales recientes para responder
 * claramente quién compra más en la farmacia, cuánto acumula y qué lleva seguido.
 */
object ClientesFrecuentesCalculadora {

    fun calcular(
        directorio: List<ClienteFarmacia>,
        ventas: List<Venta>
    ): List<ClienteFrecuenteResumen> {
        val clientePorDoc = directorio.associateBy { soloDigitos(it.numeroDocumento) }

        val ventasValidasPorDoc = mutableMapOf<String, MutableList<Venta>>()
        for (venta in ventas) {
            if (venta.estado == Venta.ESTADO_ANULADA || venta.estado == Venta.ESTADO_DEVOLUCION_TOTAL) {
                continue
            }
            if (!venta.cliente.esReal) continue
            val docDigitos = soloDigitos(venta.cliente.numeroDocumento)
            if (docDigitos.isBlank()) continue
            ventasValidasPorDoc.getOrPut(docDigitos) { mutableListOf() }.add(venta)
        }

        return ventasValidasPorDoc.entries.mapNotNull { (docDigitos, ventasCliente) ->
            val ficha = clientePorDoc[docDigitos]
            val ultimaVenta = ventasCliente.maxByOrNull { it.fechaHoraMs }
            val nombre = ficha?.nombre?.ifBlank { null }
                ?: ultimaVenta?.cliente?.nombre?.ifBlank { null }
                ?: return@mapNotNull null

            val totalGastado = round(ventasCliente.sumOf { it.totalNetoComprobante } * 100.0) / 100.0

            // Producto habitual: el que apareció en más visitas/comprobantes distintos
            val conteoPorProducto = mutableMapOf<String, Int>()
            for (v in ventasCliente) {
                val productosEnVisita = v.items
                    .map { it.nombreProducto.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                for (prod in productosEnVisita) {
                    conteoPorProducto[prod] = (conteoPorProducto[prod] ?: 0) + 1
                }
            }
            val topProd = conteoPorProducto.entries.maxByOrNull { it.value }

            ClienteFrecuenteResumen(
                documento = ficha?.numeroDocumento ?: ultimaVenta?.cliente?.numeroDocumento.orEmpty(),
                tipoDocumento = ficha?.tipoDocumento ?: ultimaVenta?.cliente?.tipoDocumento ?: "DNI",
                nombre = nombre,
                telefono = ficha?.telefono.orEmpty(),
                puntos = ficha?.puntos ?: 0L,
                comprasCount = ventasCliente.size,
                totalComprado = totalGastado,
                ultimaCompraMs = ultimaVenta?.fechaHoraMs ?: 0L,
                productoHabitual = topProd?.key.orEmpty(),
                comprasProductoHabitual = topProd?.value ?: 0
            )
        }.sortedWith(
            compareByDescending<ClienteFrecuenteResumen> { it.comprasCount }
                .thenByDescending { it.totalComprado }
                .thenByDescending { it.ultimaCompraMs }
        )
    }

    private fun soloDigitos(texto: String): String = texto.filter { it.isDigit() }
}
