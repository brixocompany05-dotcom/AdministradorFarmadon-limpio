package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventoryMetricsCalculator
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Totales de vencidos de toda la foto (R3/R5): el banner muestra unidades
 * y pérdida calculadas en la dueña, jamás parciales de lo visible.
 */
class MetricaVencidosVerdadTest {

    private val calc = InventoryMetricsCalculator()

    private fun ficha(stockPorRetirar: Double = 0.0, precioCompra: Double = 0.0) =
        PharmProduct(
            id = "t", name = "T", presentation = "P", code = "C", category = "C",
            stock = 10, minStock = 0, expiryDate = "—", status = "Disponible",
            stockPorRetirar = stockPorRetirar, purchasePrice = precioCompra
        )

    @Test
    fun unidades_cuentanLoPorRetirarDeTodaLaFoto() {
        val lista = listOf(ficha(stockPorRetirar = 2.0), ficha(), ficha(stockPorRetirar = 1.5))

        assertEquals(3.5, calc.calculateExpiredUnits(lista), 0.0)
        assertEquals(0.0, calc.calculateExpiredUnits(listOf(ficha())), 0.0)
    }

    @Test
    fun perdida_multiplicaUnidadesPorPrecioDeTodaLaFoto() {
        val lista = listOf(
            ficha(stockPorRetirar = 2.0, precioCompra = 10.0),
            ficha(),
            ficha(stockPorRetirar = 1.0, precioCompra = 5.0)
        )

        assertEquals(25.0, calc.calculateExpiredLoss(lista), 0.0)
        assertEquals(0.0, calc.calculateExpiredLoss(listOf(ficha())), 0.0)
    }
}
