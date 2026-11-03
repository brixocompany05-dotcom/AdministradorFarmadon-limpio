package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Pruebas unitarias para el ordenamiento y resolución del lote a consumir (R25, F2, F10).
 *
 * Garantiza que:
 * 1. El lote a consumir siempre se posicione de PRIMERO en la lista de lotes.
 * 2. Un lote agotado o vencido antiguo sin stock jamás le quite el puesto #1 al lote vendible en dispensación.
 * 3. La prioridad manual fije al lote de primero, y al quitarla el lote FEFO retome el primer lugar.
 */
class ProductDetailOrdenLotesTest {

    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val hoy = LocalDate.now()

    private fun crearLote(
        id: String,
        numero: String,
        diasOffset: Long,
        cantidad: Double,
        cantidadBloqueada: Double = 0.0
    ): LoteProducto {
        val fecha = hoy.plusDays(diasOffset).format(fmt)
        return LoteProducto(
            loteId = id,
            numero = numero,
            vencimiento = fecha,
            cantidad = cantidad,
            cantidadBloqueada = cantidadBloqueada
        )
    }

    @Test
    fun `lote a consumir en FEFO automatico se posiciona de primero sobre lotes vencidos o agotados`() {
        val loteAgotadoViejo = crearLote("L-VIEJO", "L001", diasOffset = -180, cantidad = 0.0)
        val loteVencidoSinVenta = crearLote("L-VENCIDO", "L002", diasOffset = -30, cantidad = 0.0)
        val loteFefoVendible1 = crearLote("L-FEFO-1", "L003", diasOffset = 15, cantidad = 20.0)
        val loteFefoVendible2 = crearLote("L-FEFO-2", "L004", diasOffset = 60, cantidad = 50.0)

        val lotes = listOf(loteAgotadoViejo, loteFefoVendible2, loteVencidoSinVenta, loteFefoVendible1)

        val ordenados = ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = lotes,
            prioridadId = "",
            fefoAutomatico = true
        )

        // El lote a consumir activo (FEFO con stock) DEBE ser el puesto #1
        assertEquals("El lote vendible más próximo debe estar de primero", "L-FEFO-1", ordenados[0].loteId)
        assertEquals("El siguiente lote vendible debe estar de segundo", "L-FEFO-2", ordenados[1].loteId)
    }

    @Test
    fun `lote prioritario manual se posiciona de primero sobre lote FEFO`() {
        val loteFefo = crearLote("L-FEFO", "L001", diasOffset = 10, cantidad = 30.0)
        val lotePrioritario = crearLote("L-PRIORITARIO", "L002", diasOffset = 90, cantidad = 15.0)
        val loteTercero = crearLote("L-3", "L003", diasOffset = 120, cantidad = 40.0)

        val lotes = listOf(loteFefo, lotePrioritario, loteTercero)

        val ordenados = ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = lotes,
            prioridadId = "L-PRIORITARIO",
            fefoAutomatico = false
        )

        assertEquals("El lote asignado como prioritario debe estar de primero", "L-PRIORITARIO", ordenados[0].loteId)
        assertEquals("El lote FEFO debe estar de segundo", "L-FEFO", ordenados[1].loteId)
        assertEquals("El lote más lejano debe estar de tercero", "L-3", ordenados[2].loteId)
    }

    @Test
    fun `al restablecer a FEFO automatico el lote mas proximo vuelve al puesto 1`() {
        val loteFefo = crearLote("L-FEFO", "L001", diasOffset = 10, cantidad = 30.0)
        val loteAnteriorPrioridad = crearLote("L-EX-PRIORITARIO", "L002", diasOffset = 90, cantidad = 15.0)

        val lotes = listOf(loteAnteriorPrioridad, loteFefo)

        val ordenados = ProductDetailMapper.ordenarLotesParaConsumo(
            lotes = lotes,
            prioridadId = "",
            fefoAutomatico = true
        )

        assertEquals("Al volver a FEFO, L-FEFO debe volver al puesto 1", "L-FEFO", ordenados[0].loteId)
        assertEquals("L-EX-PRIORITARIO pasa a la segunda posición", "L-EX-PRIORITARIO", ordenados[1].loteId)
    }
}
