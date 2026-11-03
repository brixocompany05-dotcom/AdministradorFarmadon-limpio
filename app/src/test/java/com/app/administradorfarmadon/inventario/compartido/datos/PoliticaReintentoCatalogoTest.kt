package com.app.administradorfarmadon.inventario.compartido.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Política de reconexión de catálogos: espera creciente con tope y solo los
 * errores de acceso son definitivos. Nada de esto depende de Firebase.
 */
class PoliticaReintentoCatalogoTest {

    @Test
    fun `la espera crece y tiene tope`() {
        assertEquals(1_000L, PoliticaReintentoCatalogo.esperaMs(0))
        assertEquals(2_000L, PoliticaReintentoCatalogo.esperaMs(1))
        assertEquals(4_000L, PoliticaReintentoCatalogo.esperaMs(2))
        assertEquals(30_000L, PoliticaReintentoCatalogo.esperaMs(5))
        assertEquals(30_000L, PoliticaReintentoCatalogo.esperaMs(99))
    }

    @Test
    fun `solo permiso sesion e indice son definitivos`() {
        assertTrue(PoliticaReintentoCatalogo.esDefinitivo("PERMISSION_DENIED"))
        assertTrue(PoliticaReintentoCatalogo.esDefinitivo("UNAUTHENTICATED"))
        assertTrue(PoliticaReintentoCatalogo.esDefinitivo("FAILED_PRECONDITION"))
        assertFalse(PoliticaReintentoCatalogo.esDefinitivo("UNAVAILABLE"))
        assertFalse(PoliticaReintentoCatalogo.esDefinitivo("DEADLINE_EXCEEDED"))
        assertFalse(PoliticaReintentoCatalogo.esDefinitivo(null))
    }
}
