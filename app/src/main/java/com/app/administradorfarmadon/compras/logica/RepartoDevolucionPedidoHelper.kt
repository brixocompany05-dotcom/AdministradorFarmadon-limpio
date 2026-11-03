package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.esEstadoTerminalPedido
import com.app.administradorfarmadon.compras.modelo.estadoTrasDevolucion

/**
 * Resultado puro del reparto de una devolución sobre un ítem de orden de compra (R1, R2, R14).
 */
data class DetalleRepartoDevolucion(
    val nuevaCantidadRecibida: Int,
    val nuevaCantidadRegalada: Int,
    val nuevoTotalCostoRecibido: Double,
    val unidadesPagadasDevueltas: Int,
    val unidadesRegaladasDevueltas: Int,
    val unidadesTotalesDevueltas: Int,
    val huboCambio: Boolean
)

/**
 * Resultado de aplicar una devolución sobre el conjunto completo de ítems de una orden de compra.
 */
data class ResultadoDevolucionOrden(
    val itemsActualizadosMap: List<Map<String, Any>>,
    val itemsActualizadosModelo: List<ItemPedidoCompra>,
    val nuevoTotalInversion: Double,
    val nuevoEstadoPedido: String,
    val totalUnidadesDevueltas: Int,
    val huboCambio: Boolean
)

object RepartoDevolucionPedidoHelper {

    /**
     * Aplica la regla pura de devolución sobre una línea:
     * 1. Separar regalo de pagado.
     * 2. Devolver PRIMERO las unidades regaladas (nunca tuvieron costo ni contaron para saldo pagado).
     * 3. Reabrir únicamente las unidades pagadas (solo estas descuentan costo y reabren saldo del pedido).
     * 4. Descontar cantidadRecibida, cantidadRegalada y totalCostoRecibido de forma coherente.
     */
    fun calcularRepartoItem(
        cantidadRecibidaPrevia: Int,
        cantidadRegaladaPrevia: Int,
        totalCostoRecibidoPrevio: Double,
        precioCompraFallback: Double,
        unidadesADevolver: Int
    ): DetalleRepartoDevolucion {
        val maxDevoluble = cantidadRecibidaPrevia.coerceAtLeast(0) + cantidadRegaladaPrevia.coerceAtLeast(0)
        val totalADevolver = unidadesADevolver.coerceIn(0, maxDevoluble)
        if (totalADevolver <= 0) {
            return DetalleRepartoDevolucion(
                nuevaCantidadRecibida = cantidadRecibidaPrevia,
                nuevaCantidadRegalada = cantidadRegaladaPrevia,
                nuevoTotalCostoRecibido = CalculoFinancieroFactura.redondear2(totalCostoRecibidoPrevio),
                unidadesPagadasDevueltas = 0,
                unidadesRegaladasDevueltas = 0,
                unidadesTotalesDevueltas = 0,
                huboCambio = false
            )
        }

        // 1. Devolver PRIMERO las unidades de regalo (nunca costaron ni cerraron deuda pagada)
        val regaloDisponible = cantidadRegaladaPrevia.coerceAtLeast(0)
        val regaloDevuelto = minOf(totalADevolver, regaloDisponible)
        val nuevaRegalada = regaloDisponible - regaloDevuelto

        // 2. Las unidades restantes descuentan de las unidades pagadas (reabriendo saldo del pedido)
        val pagadoADevolver = totalADevolver - regaloDevuelto
        val pagadoDisponible = cantidadRecibidaPrevia.coerceAtLeast(0)
        val pagadoDevuelto = minOf(pagadoADevolver, pagadoDisponible)
        val nuevaRecibida = pagadoDisponible - pagadoDevuelto

        // 3. Descontar costo: solo lo pagado reduce el totalCostoRecibido
        val nuevoCosto = if (pagadoDevuelto > 0 && pagadoDisponible > 0 && totalCostoRecibidoPrevio > 0.0) {
            val costoUnitarioPagado = totalCostoRecibidoPrevio / pagadoDisponible
            (totalCostoRecibidoPrevio - costoUnitarioPagado * pagadoDevuelto).coerceAtLeast(0.0)
        } else if (nuevaRecibida == 0) {
            0.0
        } else {
            totalCostoRecibidoPrevio
        }

        return DetalleRepartoDevolucion(
            nuevaCantidadRecibida = nuevaRecibida,
            nuevaCantidadRegalada = nuevaRegalada,
            nuevoTotalCostoRecibido = CalculoFinancieroFactura.redondear2(nuevoCosto),
            unidadesPagadasDevueltas = pagadoDevuelto,
            unidadesRegaladasDevueltas = regaloDevuelto,
            unidadesTotalesDevueltas = regaloDevuelto + pagadoDevuelto,
            huboCambio = true
        )
    }

    /**
     * Aplica la devolución sobre la lista de ítems de una orden (representados como Map<String, Any> de Firestore),
     * recalculando totalInversion y el estado del pedido mediante un único flujo consistente.
     */
    fun aplicarDevolucionEnOrden(
        itemsRaw: List<Map<String, Any>>,
        productoIdDevolver: String,
        unidadesADevolver: Int,
        estadoActualPedido: String
    ): ResultadoDevolucionOrden {
        if (unidadesADevolver <= 0 || itemsRaw.isEmpty() || esEstadoTerminalPedido(estadoActualPedido)) {
            val modeloList = itemsRaw.map { mapearItemRawAModelo(it) }
            val inversionActual = calcularTotalInversion(modeloList)
            return ResultadoDevolucionOrden(
                itemsActualizadosMap = itemsRaw,
                itemsActualizadosModelo = modeloList,
                nuevoTotalInversion = inversionActual,
                nuevoEstadoPedido = estadoActualPedido,
                totalUnidadesDevueltas = 0,
                huboCambio = false
            )
        }

        var unidadesRestantes = unidadesADevolver
        var huboCambioTotal = false
        val itemsMapNuevos = mutableListOf<Map<String, Any>>()

        for (raw in itemsRaw) {
            val m = raw.toMutableMap()
            val prodId = m["productoId"] as? String ?: ""
            if (prodId == productoIdDevolver && unidadesRestantes > 0) {
                val recibida = (m["cantidadRecibida"] as? Number)?.toInt() ?: 0
                val regalada = (m["cantidadRegalada"] as? Number)?.toInt() ?: 0
                val costoPrev = (m["totalCostoRecibido"] as? Number)?.toDouble() ?: 0.0
                val precio = (m["precioCompra"] as? Number)?.toDouble() ?: 0.0

                val reparto = calcularRepartoItem(
                    cantidadRecibidaPrevia = recibida,
                    cantidadRegaladaPrevia = regalada,
                    totalCostoRecibidoPrevio = costoPrev,
                    precioCompraFallback = precio,
                    unidadesADevolver = unidadesRestantes
                )

                if (reparto.huboCambio) {
                    m["cantidadRecibida"] = reparto.nuevaCantidadRecibida
                    m["cantidadRegalada"] = reparto.nuevaCantidadRegalada
                    m["totalCostoRecibido"] = reparto.nuevoTotalCostoRecibido
                    unidadesRestantes -= reparto.unidadesTotalesDevueltas
                    huboCambioTotal = true
                }
            }
            itemsMapNuevos.add(m)
        }

        val modeloList = itemsMapNuevos.map { mapearItemRawAModelo(it) }
        val nuevoTotalInversion = calcularTotalInversion(modeloList)
        val nuevoEstado = estadoTrasDevolucion(estadoActual = estadoActualPedido, items = modeloList)

        return ResultadoDevolucionOrden(
            itemsActualizadosMap = itemsMapNuevos,
            itemsActualizadosModelo = modeloList,
            nuevoTotalInversion = nuevoTotalInversion,
            nuevoEstadoPedido = nuevoEstado,
            totalUnidadesDevueltas = unidadesADevolver - unidadesRestantes,
            huboCambio = huboCambioTotal
        )
    }

    private fun mapearItemRawAModelo(m: Map<String, Any>): ItemPedidoCompra =
        ItemPedidoCompra(
            productoId = m["productoId"] as? String ?: "",
            cantidad = (m["cantidad"] as? Number)?.toInt() ?: 0,
            cantidadRecibida = (m["cantidadRecibida"] as? Number)?.toInt() ?: 0,
            precioCompra = (m["precioCompra"] as? Number)?.toDouble() ?: 0.0,
            totalCostoRecibido = (m["totalCostoRecibido"] as? Number)?.toDouble() ?: 0.0,
            cantidadRegalada = (m["cantidadRegalada"] as? Number)?.toInt() ?: 0
        )

    private fun calcularTotalInversion(items: List<ItemPedidoCompra>): Double {
        val total = items.sumOf { item ->
            val costoRecibido = item.totalCostoRecibido
            val pendiente = (item.cantidad - item.cantidadRecibida).coerceAtLeast(0)
            costoRecibido + pendiente * item.precioCompra
        }
        return CalculoFinancieroFactura.redondear2(total)
    }
}
