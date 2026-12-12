package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Verifica que la valorización del inventario salga de cada lote y su costo,
 * nunca del último precio de compra aplicado a todo el stock.
 */
class ValorInventarioHelperTest {

    private fun lote(cantidad: Double, costo: Double, bloqueada: Double = 0.0) = LoteProducto(
        numero = "LOTE",
        cantidad = cantidad,
        cantidadBloqueada = bloqueada,
        costoCompraUnitario = costo
    )

    @Test
    fun lotesConCostosDistintosSumanSuPropioValor() {
        val valor = ValorInventarioHelper.valorDeLotes(
            listOf(
                lote(cantidad = 5.0, costo = 0.0),
                lote(cantidad = 20.0, costo = 4.0)
            )
        )

        assertEquals(80.0, valor, 0.001)
    }

    @Test
    fun elStockBloqueadoTambienVale() {
        val valor = ValorInventarioHelper.valorDeLotes(
            listOf(lote(cantidad = 10.0, costo = 2.5, bloqueada = 2.0))
        )

        assertEquals(30.0, valor, 0.001)
    }

    @Test
    fun sinLotesElValorEsCero() {
        assertEquals(0.0, ValorInventarioHelper.valorDeLotes(emptyList()), 0.001)
    }

    @Test
    fun elMapaDeLotesUsaLaMismaRegla() {
        val valor = ValorInventarioHelper.valorDeLotes(
            mapOf(
                "LOT-1" to lote(cantidad = 3.0, costo = 10.0),
                "LOT-2" to lote(cantidad = 2.0, costo = 10.0)
            )
        )

        assertEquals(50.0, valor, 0.001)
    }

    @Test
    fun elCapitalVendibleExcluyeMuestrasYNoCuentaBloqueados() {
        val vendible = lote(cantidad = 10.0, costo = 2.0, bloqueada = 2.0)
        val muestra = lote(cantidad = 2.0, costo = 1.0).copy(noValorizado = true)

        val valor = ValorInventarioHelper.valorDeLotesVendibles(
            listOf(vendible, muestra)
        )

        // 10 vendibles × 2.00 = 20.00: ni la muestra ni lo bloqueado inflan
        // el capital que se compara contra el valor de mostrador.
        assertEquals(20.0, valor, 0.001)
    }

    @Test
    fun elCapitalVendibleExcluyeLotesVencidos() {
        val vigente = lote(cantidad = 4.0, costo = 2.5)
        val vencido = lote(cantidad = 6.0, costo = 2.5).copy(vencimiento = "01/2020")

        val valor = ValorInventarioHelper.valorDeLotesVendibles(
            listOf(vigente, vencido)
        )

        assertEquals(10.0, valor, 0.001)
    }

    @Test
    fun elMapaDeLotesVendiblesUsaLaMismaRegla() {
        val valor = ValorInventarioHelper.valorDeLotesVendibles(
            mapOf(
                "LOT-1" to lote(cantidad = 3.0, costo = 10.0),
                "LOT-2" to lote(cantidad = 2.0, costo = 10.0).copy(noValorizado = true)
            )
        )

        assertEquals(30.0, valor, 0.001)
    }
}
