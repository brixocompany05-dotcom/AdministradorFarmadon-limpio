package com.app.administradorfarmadon.ventas.cierrecaja.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Faltantes y gaveta en cero advierten sin bloquear el cierre del turno. */
class ReglaArqueoCierreTest {

    @Test
    fun `cerrar con faltante o conteo en cero nunca bloquea`() {
        assertFalse(ReglaArqueoCierre.bloqueoPorConteo(totalContado = 0.0, esperado = 120.0))
        assertFalse(ReglaArqueoCierre.bloqueoPorConteo(totalContado = 80.0, esperado = 120.0))
        assertFalse(ReglaArqueoCierre.bloqueoPorConteo(totalContado = 120.0, esperado = 120.0))
    }

    @Test
    fun `evaluarFaltante calcula monto exacto cuando falta dinero`() {
        assertEquals(35.50, ReglaArqueoCierre.evaluarFaltante(totalContado = 64.50, esperado = 100.0), 0.001)
        assertEquals(120.0, ReglaArqueoCierre.evaluarFaltante(totalContado = 0.0, esperado = 120.0), 0.001)
        assertEquals(0.0, ReglaArqueoCierre.evaluarFaltante(totalContado = 120.0, esperado = 120.0), 0.001)
        assertEquals(0.0, ReglaArqueoCierre.evaluarFaltante(totalContado = 130.0, esperado = 120.0), 0.001)
    }

    @Test
    fun `hayDiferencia ignora redondeos menores a un centavo`() {
        assertFalse(ReglaArqueoCierre.hayDiferencia(totalContado = 0.0, esperado = 0.005))
        assertTrue(ReglaArqueoCierre.hayDiferencia(totalContado = 99.0, esperado = 100.0))
    }
}
