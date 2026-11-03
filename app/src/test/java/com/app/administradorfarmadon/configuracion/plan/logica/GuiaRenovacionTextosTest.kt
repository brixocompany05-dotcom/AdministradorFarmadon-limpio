package com.app.administradorfarmadon.configuracion.plan.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de los TEXTOS PUROS de la guía de renovación (R5). Sin Firebase ni Compose:
 * solo verifica que el mensaje que ve la persona sea claro, honesto y no presione.
 */
class GuiaRenovacionTextosTest {

    @Test
    fun `por vencer avisa con calma la fecha y los dias que faltan`() {
        val c = GuiaRenovacionTextos.contenido(
            estadoSuscripcion = "por_vencer",
            fechaFin = "31 de octubre, 2026",
            diasRestantes = 4
        )
        assertEquals("Tu ciclo está por vencer", c.titulo)
        assertTrue(c.detalle.contains("31 de octubre, 2026"))
        assertTrue(c.detalle.contains("quedan 4 días"))
    }

    @Test
    fun `un solo dia se escribe en singular`() {
        val c = GuiaRenovacionTextos.contenido("por_vencer", "31 de octubre, 2026", 1)
        assertTrue(c.detalle.contains("queda 1 día"))
    }

    @Test
    fun `vence hoy no inventa dias negativos`() {
        val c = GuiaRenovacionTextos.contenido("por_vencer", "31 de octubre, 2026", 0)
        assertTrue(c.detalle.contains("vence hoy"))
    }

    @Test
    fun `vencida explica que hay que renovar sin regañar`() {
        val c = GuiaRenovacionTextos.contenido("vencida", "31 de octubre, 2026", 0)
        assertEquals("Tu ciclo ya venció", c.titulo)
        assertTrue(c.detalle.contains("31 de octubre, 2026"))
    }

    @Test
    fun `sin fecha legible no deja el texto a medias`() {
        val c = GuiaRenovacionTextos.contenido("vencida", "", 0)
        assertEquals("Tu ciclo ya venció", c.titulo)
        assertTrue(c.detalle.isNotBlank())
        assertTrue(!c.detalle.contains("Venció el  "))
    }
}
