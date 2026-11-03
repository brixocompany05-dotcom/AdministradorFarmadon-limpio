package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper

/**
 * Totales de la cinta de métricas con los predicados únicos (R25).
 *
 * Cada total cuenta con la misma regla que promete el botón y aplica el
 * filtro: tocar un total filtra exactamente lo contado.
 */
class InventoryMetricsCalculator {

    fun calculateTotalValue(products: List<PharmProduct>): Double {
        return products.sumOf { it.totalValue }
    }

    fun calculateOutOfStockCount(products: List<PharmProduct>): Int {
        return products.count { InventarioFilterLogic.esAgotado(it) }
    }

    fun calculateLowStockCount(products: List<PharmProduct>): Int {
        return products.count { InventarioFilterLogic.esStockBajo(it) }
    }

    /**
     * Cuántos productos piden reposición (misma regla que la pestaña).
     *
     * Incluye lo que se va a agotar por demanda real aunque esté por encima del
     * mínimo fijo: la pestaña y su número no pueden contar distinto (F1).
     *
     * @param products Universo vivo de la sede.
     * @return Cantidad de productos a reponer.
     */
    fun calculatePorReponerCount(products: List<PharmProduct>): Int {
        return products.count { InventarioFilterLogic.esPorReponer(it) }
    }

    fun calculateNearExpiryCount(products: List<PharmProduct>): Int {
        val hoy = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
        return products.count { InventarioFilterLogic.esPorVencer(it, hoy) }
    }

    fun calculateExpiredCount(products: List<PharmProduct>): Int {
        return products.count { InventarioFilterLogic.esVencido(it) }
    }

    /**
     * Unidades vencidas por retirar en toda la foto (R3/R5).
     *
     * Suma lo por retirar solo de los vencidos (mismo conjunto que
     * [calculateExpiredCount]): el banner jamás totaliza lo visible.
     *
     * @param products Foto completa de la sede.
     * @return Unidades por retirar.
     */
    fun calculateExpiredUnits(products: List<PharmProduct>): Double {
        return products.filter { InventarioFilterLogic.esVencido(it) }.sumOf { it.cantidadPorRetirar() }
    }

    /**
     * Pérdida en mercadería vencida de toda la foto (R3/R5).
     *
     * Valúa lo por retirar al precio de compra, en la dueña del cálculo:
     * la pantalla solo formatea, nunca multiplica dinero.
     *
     * @param products Foto completa de la sede.
     * @return Pérdida total valuada.
     */
    fun calculateExpiredLoss(products: List<PharmProduct>): Double {
        return products.filter { InventarioFilterLogic.esVencido(it) }.sumOf { it.cantidadPorRetirar() * it.purchasePrice }
    }

    fun calculateIllegibleDateCount(products: List<PharmProduct>): Int {
        return products.count { p ->
            p.stockFechaIlegible > 0.001 || p.lotes.any { FechaVencimientoHelper.clasificarLote(it.vencimiento) == EstadoVencimientoLote.FECHA_ILEGIBLE }
        }
    }

    fun calculatePresentationsCount(products: List<PharmProduct>): Int {
        return products.sumOf { if (it.presentaciones.isNotEmpty()) it.presentaciones.size else 1 }
    }

    fun calculateActiveProductsCount(products: List<PharmProduct>): Int {
        return products.count { it.activo }
    }
}
