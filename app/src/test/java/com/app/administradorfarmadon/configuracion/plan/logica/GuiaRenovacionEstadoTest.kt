package com.app.administradorfarmadon.configuracion.plan.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la REGLA PURA de la guía de renovación (R5, R9, R19). Sin Firebase ni Compose:
 * verifica que se comporte como una notificación que se lee una vez y no reaparece, y que el
 * acuse por ciclo no se confunda entre meses ni entre estados.
 */
class GuiaRenovacionEstadoTest {

    @Test
    fun `se muestra dentro de la ventana de renovacion y sin atender`() {
        assertTrue(
            GuiaRenovacionEstado.debeMostrarse(
                estadoSuscripcion = "por_vencer",
                hayPagoEnRevision = false,
                yaAtendidaEnCiclo = false
            )
        )
    }

    @Test
    fun `no se muestra cuando ya se atendio en este ciclo`() {
        assertFalse(
            GuiaRenovacionEstado.debeMostrarse(
                estadoSuscripcion = "por_vencer",
                hayPagoEnRevision = false,
                yaAtendidaEnCiclo = true
            )
        )
    }

    @Test
    fun `no se muestra cuando ya hay un pago en revision`() {
        // No se pide dos veces lo mismo: si el negocio ya reportó, la guía se aparta.
        assertFalse(
            GuiaRenovacionEstado.debeMostrarse(
                estadoSuscripcion = "por_vencer",
                hayPagoEnRevision = true,
                yaAtendidaEnCiclo = false
            )
        )
    }

    @Test
    fun `no se muestra fuera de la ventana de renovacion`() {
        assertFalse(
            GuiaRenovacionEstado.debeMostrarse(
                estadoSuscripcion = "activa",
                hayPagoEnRevision = false,
                yaAtendidaEnCiclo = false
            )
        )
    }

    @Test
    fun `vencida tambien muestra la guia para poder renovar`() {
        assertTrue(
            GuiaRenovacionEstado.debeMostrarse(
                estadoSuscripcion = "vencida",
                hayPagoEnRevision = false,
                yaAtendidaEnCiclo = false
            )
        )
    }

    @Test
    fun `el acuse cambia al renovar para que la guia vuelva a nacer`() {
        val acuseOctubre = GuiaRenovacionEstado.idAcuse(fechaFin = "31 de octubre, 2026", fechaFinMs = 1_798_000_000_000L)
        val acuseNoviembre = GuiaRenovacionEstado.idAcuse(fechaFin = "30 de noviembre, 2026", fechaFinMs = 1_800_000_000_000L)
        // Mes distinto => identidad distinta => el acuse viejo no tapa la guía nueva.
        assertNotEquals(acuseOctubre, acuseNoviembre)
    }

    @Test
    fun `el mismo ciclo siempre da el mismo acuse estable`() {
        val a = GuiaRenovacionEstado.idAcuse(fechaFin = "31 de octubre, 2026", fechaFinMs = 1_798_000_000_000L)
        val b = GuiaRenovacionEstado.idAcuse(fechaFin = "31 de octubre, 2026", fechaFinMs = 1_798_000_000_000L)
        assertEquals(a, b)
    }

    @Test
    fun `sin fecha legible no inventa un acuse`() {
        // Sin identidad no hay acuse: mejor no mostrar que guardar una marca ambigua.
        assertEquals("", GuiaRenovacionEstado.idAcuse(fechaFin = "", fechaFinMs = 0L))
    }
}
