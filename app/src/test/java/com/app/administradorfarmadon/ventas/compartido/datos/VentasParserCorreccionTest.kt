package com.app.administradorfarmadon.ventas.compartido.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * El parser lee los 4 campos del vínculo de corrección: sin esto, el
 * historial nunca sabría qué comprobante reemplazó a cuál (R25).
 */
class VentasParserCorreccionTest {

    @Test
    fun parseVenta_conVinculoCorreccion_leeLosCuatroCampos() {
        val rawData = mapOf<String, Any>(
            "numeroCompleto" to "B001-000023",
            "tipoComprobante" to "BOLETA",
            "reemplazaAId" to "v_original",
            "reemplazaANumero" to "B001-000020",
            "reemplazadaPorId" to "v_corregida",
            "reemplazadaPorNumero" to "B001-000025"
        )

        val venta = VentasParser.parseVenta("v_corregida", rawData)

        assertNotNull(venta)
        assertEquals("v_original", venta?.reemplazaAId)
        assertEquals("B001-000020", venta?.reemplazaANumero)
        assertEquals("v_corregida", venta?.reemplazadaPorId)
        assertEquals("B001-000025", venta?.reemplazadaPorNumero)
    }

    @Test
    fun parseVenta_sinVinculoCamposVaciosPorDefecto() {
        val venta = VentasParser.parseVenta("v_simple", mapOf("numeroCompleto" to "B001-000024"))

        assertNotNull(venta)
        assertEquals("", venta?.reemplazaAId)
        assertEquals("", venta?.reemplazaANumero)
        assertEquals("", venta?.reemplazadaPorId)
        assertEquals("", venta?.reemplazadaPorNumero)
    }
}
