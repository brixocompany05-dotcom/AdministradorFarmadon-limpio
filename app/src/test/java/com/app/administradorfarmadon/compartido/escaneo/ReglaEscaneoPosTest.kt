package com.app.administradorfarmadon.compartido.escaneo

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regla de carga directa en POS: qué pasa con un código escaneado.
 *
 * El cajero siempre debe saber si el producto entró, si no hay stock, si está
 * vencido o si el código no existe en la sede. Nunca un error genérico.
 */
class ReglaEscaneoPosTest {

    @Test
    fun `un codigo con stock vendible entra al carrito`() {
        val resultado = ReglaEscaneoPos.decidir(
            codigo = "7751234",
            encontrado = true,
            nombreProducto = "Paracetamol 500 mg",
            presentacionId = "pres-1",
            stockVendible = 12,
            hayLotesVencidos = false
        )

        assertEquals(MotivoEscaneoPos.AGREGADO, resultado.motivo)
        assertEquals("Paracetamol 500 mg", resultado.nombreProducto)
        assertEquals("pres-1", resultado.presentacionId)
    }

    @Test
    fun `un producto sin existencias se reporta como sin stock`() {
        val resultado = ReglaEscaneoPos.decidir(
            codigo = "7751234",
            encontrado = true,
            nombreProducto = "Paracetamol 500 mg",
            presentacionId = "pres-1",
            stockVendible = 0,
            hayLotesVencidos = false
        )

        assertEquals(MotivoEscaneoPos.SIN_STOCK, resultado.motivo)
        assertEquals("Paracetamol 500 mg", resultado.nombreProducto)
    }

    @Test
    fun `un producto con existencias vencidas se reporta como lote vencido`() {
        val resultado = ReglaEscaneoPos.decidir(
            codigo = "7751234",
            encontrado = true,
            nombreProducto = "Paracetamol 500 mg",
            presentacionId = "pres-1",
            stockVendible = 0,
            hayLotesVencidos = true
        )

        assertEquals(MotivoEscaneoPos.LOTE_VENCIDO, resultado.motivo)
    }

    @Test
    fun `un codigo que nadie tiene se reporta como no encontrado`() {
        val resultado = ReglaEscaneoPos.decidir(
            codigo = "0000000",
            encontrado = false
        )

        assertEquals(MotivoEscaneoPos.NO_ENCONTRADO, resultado.motivo)
        assertEquals("0000000", resultado.codigo)
    }
}
