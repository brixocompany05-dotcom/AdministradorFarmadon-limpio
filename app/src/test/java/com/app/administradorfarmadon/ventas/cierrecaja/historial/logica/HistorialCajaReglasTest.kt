package com.app.administradorfarmadon.ventas.cierrecaja.historial.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Garantiza que POS → Historial nunca abra una consulta sin filtro de cajero
 * (ni siquiera si el usuario tiene rol administrativo) y devuelva null si falta ID.
 */
class HistorialCajaReglasTest {

    @Test
    fun `devuelve el id limpio del cajero autenticado`() {
        assertEquals("cajero_ana", HistorialCajaReglas.idCajeroPermitidoEnPos("  cajero_ana  "))
    }

    @Test
    fun `retorna null cuando el id de sesion esta vacio o en blanco`() {
        assertNull(HistorialCajaReglas.idCajeroPermitidoEnPos(""))
        assertNull(HistorialCajaReglas.idCajeroPermitidoEnPos("   "))
    }
}
