package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidadorPrevioIngresoTest {

    private fun itemValido() = ItemRecepcionEntrega(
        productoId = "p1",
        productoNombre = "Paracetamol",
        loteNumero = "L001",
        vencimiento = "05/2028",
        cantidadComprada = 10,
        cantidadTotal = 10.0,
        costoUnitarioReal = 1.5,
        costoTotalReal = 15.0
    )

    private fun validar(items: List<ItemRecepcionEntrega> = listOf(itemValido()), ahoraMs: Long = 1_700_000_000_000L) =
        ValidadorPrevioIngreso.validar(
            numFacturaLimpio = "F001-1",
            fechaEmisionPapel = "",
            itemsConIngreso = items,
            montoPagadoEnRecepcion = 0.0,
            pagosRecepcion = emptyList(),
            saldoAFavorUsado = 0.0,
            ahoraMs = ahoraMs
        )

    @Test
    fun `recepcion sana no frena`() {
        assertNull(validar())
    }

    @Test
    fun `sin unidades frena`() {
        val msg = validar(items = emptyList())
        assertTrue(msg!!.contains("No llegaron unidades"))
    }

    @Test
    fun `lote en blanco frena`() {
        val msg = validar(items = listOf(itemValido().copy(loteNumero = " ")))
        assertTrue(msg!!.contains("lote para"))
    }

    @Test
    fun `costo en cero con compra frena`() {
        val msg = validar(items = listOf(itemValido().copy(costoUnitarioReal = 0.0, costoTotalReal = 0.0)))
        assertTrue(msg!!.contains("costo unitario real"))
    }

    @Test
    fun `vencimiento vencido frena`() {
        val msg = validar(items = listOf(itemValido().copy(vencimiento = "01/2020")))
        assertTrue(msg!!.contains("vencida"))
    }

    @Test
    fun `lote repetido entre productos frena`() {
        val otro = itemValido().copy(productoId = "p2", productoNombre = "Ibuprofeno")
        val msg = validar(items = listOf(itemValido(), otro))
        assertTrue(msg!!.contains("Conflicto de lote"))
    }

    @Test
    fun `sin papel con pago frena`() {
        val msg = ValidadorPrevioIngreso.validar(
            numFacturaLimpio = "S/C",
            fechaEmisionPapel = "",
            itemsConIngreso = listOf(itemValido()),
            montoPagadoEnRecepcion = 5.0,
            pagosRecepcion = emptyList(),
            saldoAFavorUsado = 0.0,
            ahoraMs = 1_700_000_000_000L
        )
        assertTrue(msg!!.contains("sin comprobante"))
    }

    @Test
    fun `fecha papel futura frena`() {
        val msg = ValidadorPrevioIngreso.validar(
            numFacturaLimpio = "F001-1",
            fechaEmisionPapel = "01/01/2030",
            itemsConIngreso = listOf(itemValido()),
            montoPagadoEnRecepcion = 0.0,
            pagosRecepcion = emptyList(),
            saldoAFavorUsado = 0.0,
            ahoraMs = 1_700_000_000_000L
        )
        assertTrue(msg!!.contains("no puede ser posterior"))
    }

    @Test
    fun `fecha papel mal escrita frena`() {
        val msg = ValidadorPrevioIngreso.validar(
            numFacturaLimpio = "F001-1",
            fechaEmisionPapel = "ayer",
            itemsConIngreso = listOf(itemValido()),
            montoPagadoEnRecepcion = 0.0,
            pagosRecepcion = emptyList(),
            saldoAFavorUsado = 0.0,
            ahoraMs = 1_700_000_000_000L
        )
        assertEquals("La fecha de emisión 'ayer' debe tener formato válido dd/MM/yyyy.", msg)
    }
}