package com.app.administradorfarmadon.suscripcion.nucleo

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la regla única "¿este comprobante es mío?".
 *
 * La usan el aviso flotante y el cuadro de reporte: si discreparan, uno
 * celebraría lo que el otro oculta. Pura JVM, sin Firebase ni Android.
 */
class ValidadorPropiedadComprobanteTest {

    @Test
    fun `correos iguales es mio`() {
        assertTrue(ValidadorPropiedadComprobante.esMio("caja@farmacia.pe", "caja@farmacia.pe"))
    }

    @Test
    fun `ignora mayusculas y espacios`() {
        assertTrue(ValidadorPropiedadComprobante.esMio("  CAJA@farmacia.pe ", "caja@FARMACIA.pe"))
    }

    @Test
    fun `correos distintos no es mio`() {
        assertFalse(ValidadorPropiedadComprobante.esMio("caja@farmacia.pe", "dueno@farmacia.pe"))
    }

    @Test
    fun `sin alguno de los correos no es mio`() {
        assertFalse(ValidadorPropiedadComprobante.esMio("", "caja@farmacia.pe"))
        assertFalse(ValidadorPropiedadComprobante.esMio("caja@farmacia.pe", ""))
        assertFalse(ValidadorPropiedadComprobante.esMio("", ""))
    }
}
