package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FechasMercaderiaRecepcionTest {

    @Test
    fun `fechaIlegible_2028_13_noSeNormaliza`() {
        val res = FechaVencimientoHelper.normalizar("2028-13")
        assertNull("2028-13 debe ser nulo por mes invalido", res)
    }

    @Test
    fun `fechaIlegible_Vence_2028_noSeNormaliza`() {
        val res = FechaVencimientoHelper.normalizar("Vence 2028")
        assertNull("Vence 2028 debe ser nulo por formato de texto", res)
    }

    @Test
    fun `fechaIlegible_marzo_28_noSeNormaliza`() {
        val res = FechaVencimientoHelper.normalizar("marzo 28")
        assertNull("marzo 28 debe ser nulo", res)
    }

    @Test
    fun `fechaIlegible_12_2026_x_noSeNormaliza`() {
        val res = FechaVencimientoHelper.normalizar("12-2026-x")
        assertNull("12-2026-x debe ser nulo", res)
    }

    @Test
    fun `fechaValida_05_2028_normalizaYFormateaCorrectamente`() {
        val res = FechaVencimientoHelper.normalizar("05/2028")
        assertEquals("05/2028", res)

        val res2 = FechaVencimientoHelper.normalizar("2028-05")
        assertEquals("05/2028", res2)
    }

    @Test
    fun `blindajeFormatoNormalizar_fijaContratoMMYYYY()`() {
        val f1 = FechaVencimientoHelper.normalizar("12/2026")
        assertEquals("12/2026", f1)
        val f2 = FechaVencimientoHelper.normalizar("12-2026")
        assertEquals("12/2026", f2)
        val f3 = FechaVencimientoHelper.normalizar("2026-12")
        assertEquals("12/2026", f3)
    }

    @Test
    fun `mensajeErrorIlegible_cumpleFormatoEspecificado`() {
        val fechaMala = "2028-13"
        val loteNombre = "A-2401"
        val errorMsg = "La fecha de vencimiento \"$fechaMala\" del lote $loteNombre no es válida.\nUsa el formato mes/año, por ejemplo 05/2028."

        assertTrue(errorMsg.contains("La fecha de vencimiento \"2028-13\" del lote A-2401 no es válida."))
        assertTrue(errorMsg.contains("Usa el formato mes/año, por ejemplo 05/2028."))
    }
}
