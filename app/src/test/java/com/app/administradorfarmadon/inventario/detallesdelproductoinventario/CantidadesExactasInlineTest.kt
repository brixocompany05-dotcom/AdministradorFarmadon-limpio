package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.ui.aplicarPasoCantidad
import com.app.administradorfarmadon.inventario.compartido.ui.formatearCantidadDecimal
import com.app.administradorfarmadon.inventario.compartido.ui.minimoStepperDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Cuarentena y devolución operan cantidades exactas: 2.5 opera 2.5, sin
 * recortes a entero en el texto, el modo "Todo" ni el stepper parcial.
 */
class CantidadesExactasInlineTest {

    @Test
    fun `dos y medio opera dos y medio sin recorte`() {
        val texto = formatearCantidadDecimal(2.5)
        val operado = texto.replace(",", ".").toDoubleOrNull() ?: 0.0

        assertEquals("2.5", texto)
        assertEquals(2.5, operado, 0.001)
    }

    @Test
    fun `modo todo conserva el total fraccionado`() {
        val maxPermitido = 2.5
        val texto = formatearCantidadDecimal(maxPermitido)
        val operado = texto.replace(",", ".").toDoubleOrNull() ?: 0.0

        assertEquals(maxPermitido, operado, 0.001)
    }

    @Test
    fun `stepper parcial conserva la fraccion`() {
        assertEquals(1.5, aplicarPasoCantidad(2.5, 1.0, false, minimoStepperDecimal(2.5), 2.5), 0.001)
    }

    @Test
    fun `lote fraccionado menor a uno sigue operable`() {
        assertEquals(0.5, minimoStepperDecimal(0.5), 0.001)
        assertEquals("0.5", formatearCantidadDecimal(0.5))
    }
}
