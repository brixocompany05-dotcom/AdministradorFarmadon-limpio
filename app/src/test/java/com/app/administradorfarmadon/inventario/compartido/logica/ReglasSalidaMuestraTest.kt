package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la salida de una muestra.
 *
 * La muestra no se vende: se entrega gratis, con destino y responsable. La
 * regla es la misma para la pantalla, el comando y el servidor.
 */
class ReglasSalidaMuestraTest {

    @Test
    fun `una entrega a profesional exige el nombre de quien la recibe`() {
        val sinNombre = ReglasSalidaMuestra.validar(
            destino = ReglasSalidaMuestra.PROFESIONAL,
            destinatario = "  ",
            cantidad = 1.0,
            disponible = 5.0
        )
        assertTrue("Sin nombre no se puede entregar a un profesional", sinNombre.isFailure)

        val conNombre = ReglasSalidaMuestra.validar(
            destino = ReglasSalidaMuestra.PROFESIONAL,
            destinatario = "Dra. Pérez",
            cantidad = 1.0,
            disponible = 5.0
        )
        assertTrue("Con nombre la entrega es válida", conNombre.isSuccess)
    }

    @Test
    fun `el uso interno no exige nombre y es valido`() {
        val resultado = ReglasSalidaMuestra.validar(
            destino = ReglasSalidaMuestra.USO_INTERNO,
            destinatario = "",
            cantidad = 1.0,
            disponible = 5.0
        )

        assertTrue(resultado.isSuccess)
    }

    @Test
    fun `un destino inventado no se acepta`() {
        val resultado = ReglasSalidaMuestra.validar(
            destino = "PACIENTE",
            destinatario = "Juan",
            cantidad = 1.0,
            disponible = 5.0
        )

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull()?.message.orEmpty().contains("a dónde va"))
    }

    @Test
    fun `no se puede entregar mas de lo que hay en el lote`() {
        val resultado = ReglasSalidaMuestra.validar(
            destino = ReglasSalidaMuestra.USO_INTERNO,
            destinatario = "",
            cantidad = 6.0,
            disponible = 5.0
        )

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull()?.message.orEmpty().contains("5"))
    }

    @Test
    fun `la cantidad cero no es una entrega`() {
        val resultado = ReglasSalidaMuestra.validar(
            destino = ReglasSalidaMuestra.USO_INTERNO,
            destinatario = "",
            cantidad = 0.0,
            disponible = 5.0
        )

        assertTrue(resultado.isFailure)
    }

    @Test
    fun `el valor referencial usa el costo del producto y redondea`() {
        assertEquals(7.5, ReglasSalidaMuestra.valorReferencial(3.0, 2.5), 0.001)
        assertEquals(0.0, ReglasSalidaMuestra.valorReferencial(1.0, 0.0), 0.001)
        assertEquals(0.0, ReglasSalidaMuestra.valorReferencial(1.0, -3.0), 0.001)
    }

    @Test
    fun `los destinos oficiales no incluyen entrega directa a paciente`() {
        assertFalse(
            "La muestra médica no se entrega al público como venta directa",
            ReglasSalidaMuestra.destinos.any { it.tipo == "PACIENTE" }
        )
    }

    @Test
    fun `la etiqueta del destino se escribe en palabras de persona`() {
        assertEquals("Uso interno", ReglasSalidaMuestra.etiquetaDestino("USO_INTERNO"))
        assertEquals("Profesional de salud", ReglasSalidaMuestra.etiquetaDestino("PROFESIONAL"))
        assertEquals("Devolución", ReglasSalidaMuestra.etiquetaDestino("DEVOLUCION_PROVEEDOR"))
        assertEquals("Descarte", ReglasSalidaMuestra.etiquetaDestino(ReglasSalidaMuestra.DESCARTE))
    }

    @Test
    fun `el descarte de muestra no exige nombre ni valor`() {
        val resultado = ReglasSalidaMuestra.validar(
            destino = ReglasSalidaMuestra.DESCARTE,
            destinatario = "",
            cantidad = 1.0,
            disponible = 5.0
        )

        assertTrue("El descarte no pide nombre de profesional", resultado.isSuccess)
        assertEquals(0.0, ReglasSalidaMuestra.valorReferencial(0.0, 4.0), 0.001)
    }
}
