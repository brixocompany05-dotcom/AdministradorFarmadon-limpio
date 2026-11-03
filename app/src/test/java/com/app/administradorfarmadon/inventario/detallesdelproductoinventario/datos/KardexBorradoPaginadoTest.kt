package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lectura del historial por páginas para el borrado (ALTA kardex).
 *
 * Regla que protege: el borrado lee TODO el historial por páginas acotadas —
 * ninguna página se salta— y acumula el conteo exacto, la bandera de ventas
 * (una vez encendida jamás se apaga) y las facturas vivas sin repetir.
 */
class KardexBorradoPaginadoTest {

    @Test
    fun `factura prefiere numero y cae a referencia`() {
        assertEquals("F-1", facturaVivaDeMovimiento("F-1", "R-9"))
        assertEquals("R-9", facturaVivaDeMovimiento(null, "R-9"))
        assertEquals("R-9", facturaVivaDeMovimiento("  ", "R-9"))
    }

    @Test
    fun `factura ignora blancos y comodines`() {
        assertNull(facturaVivaDeMovimiento(null, null))
        assertNull(facturaVivaDeMovimiento("  ", ""))
        assertNull(facturaVivaDeMovimiento("S/C", "—"))
        assertNull(facturaVivaDeMovimiento("—", "S/C"))
        assertEquals("R-1", facturaVivaDeMovimiento("S/C", "R-1"))
    }

    @Test
    fun `paginas suman total exacto y juntan facturas sin repetir`() {
        val trasPrimera = acumularPaginaKardexBorrado(
            AcumuladoKardexBorrado(),
            listOf(
                RenglonKardexBorrado("INGRESO", "F-1", null),
                RenglonKardexBorrado("INGRESO", "F-1", null)
            )
        )
        val trasSegunda = acumularPaginaKardexBorrado(
            trasPrimera,
            listOf(RenglonKardexBorrado("AJUSTE", null, "R-2"))
        )

        assertEquals(2, trasPrimera.total)
        assertEquals(3, trasSegunda.total)
        assertEquals(setOf("F-1", "R-2"), trasSegunda.facturasNumeros)
        assertFalse(trasSegunda.tieneVentas)
    }

    @Test
    fun `venta en cualquier pagina frena y nunca se apaga`() {
        val trasPrimera = acumularPaginaKardexBorrado(
            AcumuladoKardexBorrado(),
            listOf(RenglonKardexBorrado("VENTA_MOSTRADOR", null, null))
        )
        val trasSegunda = acumularPaginaKardexBorrado(
            trasPrimera,
            listOf(RenglonKardexBorrado("INGRESO", "F-1", null))
        )

        assertTrue(trasPrimera.tieneVentas)
        assertTrue(trasSegunda.tieneVentas)
        assertEquals(2, trasSegunda.total)
    }

    @Test
    fun `pagina vacia deja el acumulado igual`() {
        val antes = AcumuladoKardexBorrado(total = 5, tieneVentas = true, facturasNumeros = setOf("F-1"))

        assertEquals(antes, acumularPaginaKardexBorrado(antes, emptyList()))
    }
}
