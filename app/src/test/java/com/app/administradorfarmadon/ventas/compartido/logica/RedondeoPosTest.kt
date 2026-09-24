package com.app.administradorfarmadon.ventas.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedondeoPosTest {

    @Test
    fun `12,30 no cambia cuando aplica redondeo`() {
        val res = RedondeoPos.calcular(12.30, aplica = true)
        assertEquals(12.30, res.totalRedondeado, 0.0001)
        assertEquals(0.00, res.ajuste, 0.0001)
        assertTrue(res.aplica)
    }

    @Test
    fun `12,34 redondea hacia abajo a 12,30 con ajuste negativo`() {
        val res = RedondeoPos.calcular(12.34, aplica = true)
        assertEquals(12.30, res.totalRedondeado, 0.0001)
        assertEquals(-0.04, res.ajuste, 0.0001)
        assertTrue(res.aplica)
    }

    @Test
    fun `12,35 redondea hacia arriba a 12,40 con ajuste positivo`() {
        val res = RedondeoPos.calcular(12.35, aplica = true)
        assertEquals(12.40, res.totalRedondeado, 0.0001)
        assertEquals(0.05, res.ajuste, 0.0001)
        assertTrue(res.aplica)
    }

    @Test
    fun `12,36 redondea hacia arriba a 12,40 con ajuste positivo`() {
        val res = RedondeoPos.calcular(12.36, aplica = true)
        assertEquals(12.40, res.totalRedondeado, 0.0001)
        assertEquals(0.04, res.ajuste, 0.0001)
        assertTrue(res.aplica)
    }

    @Test
    fun `cuando aplica es false el monto no se redondea`() {
        val res = RedondeoPos.calcular(12.34, aplica = false)
        assertEquals(12.34, res.totalRedondeado, 0.0001)
        assertEquals(0.00, res.ajuste, 0.0001)
        assertFalse(res.aplica)
    }

    @Test
    fun `monto menor a 0,05 nunca redondea a cero si base es mayor a cero`() {
        val res = RedondeoPos.calcular(0.04, aplica = true)
        assertEquals(0.10, res.totalRedondeado, 0.0001)
        assertEquals(0.06, res.ajuste, 0.0001)
        assertTrue(res.aplica)
    }

    @Test
    fun `monto cero o negativo da cero sin error`() {
        val resCero = RedondeoPos.calcular(0.0, aplica = true)
        assertEquals(0.0, resCero.totalRedondeado, 0.0001)
        assertEquals(0.0, resCero.ajuste, 0.0001)

        val resNeg = RedondeoPos.calcular(-5.0, aplica = true)
        assertEquals(0.0, resNeg.totalRedondeado, 0.0001)
        assertEquals(0.0, resNeg.ajuste, 0.0001)
    }
}
