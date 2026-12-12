package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.LoteConsumido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CondicionSugeridaDevolucionTest {

    @Test
    fun loteVencido_fuerzaMerma() {
        val item = ItemVenta(
            lotesConsumidos = listOf(LoteConsumido(loteNumero = "LOT-1", vencimiento = "01/2020"))
        )

        assertTrue(item.tieneLoteVencido())
        assertEquals(CondicionDevolucion.DANADA, item.condicionSugeridaDevolucion())
    }

    @Test
    fun loteVigente_proponeApto() {
        val item = ItemVenta(
            lotesConsumidos = listOf(LoteConsumido(loteNumero = "LOT-2", vencimiento = "12/2099"))
        )

        assertFalse(item.tieneLoteVencido())
        assertEquals(CondicionDevolucion.APTA, item.condicionSugeridaDevolucion())
    }

    @Test
    fun sinLotes_proponeApto() {
        val item = ItemVenta()

        assertFalse(item.tieneLoteVencido())
        assertEquals(CondicionDevolucion.APTA, item.condicionSugeridaDevolucion())
    }
}
