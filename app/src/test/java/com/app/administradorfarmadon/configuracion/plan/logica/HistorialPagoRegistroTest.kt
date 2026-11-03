package com.app.administradorfarmadon.configuracion.plan.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Pruebas de la REGLA PURA del historial de pagos (R5, R9, R18). Sin Firebase ni Compose:
 * verifica que cada hecho tenga un solo nombre por dato, que el mes se identifique de forma
 * estable y que el ticket sea el hilo que une los hechos del mismo pago.
 */
class HistorialPagoRegistroTest {

    private val tzLima = TimeZone.getTimeZone("America/Lima")

    private fun ms(dia: Int, mes: Int = Calendar.OCTOBER): Long {
        val cal = Calendar.getInstance(tzLima)
        cal.set(2026, mes, dia, 12, 0, 0)
        return cal.timeInMillis
    }

    @Test
    fun `el mes cubierto se identifica de forma estable`() {
        assertEquals("2026-10", HistorialPagoRegistro.mesCubierto(ms(5)))
        assertEquals("2026-11", HistorialPagoRegistro.mesCubierto(ms(5, Calendar.NOVEMBER)))
    }

    @Test
    fun `sin fecha legible no inventa un mes`() {
        assertEquals("", HistorialPagoRegistro.mesCubierto(0L))
    }

    @Test
    fun `el hecho tiene un solo nombre por dato y todos los campos clave`() {
        val hecho = HistorialPagoRegistro.armarHecho(
            ticket = "ticket-abc",
            mesCubierto = "2026-10",
            monto = 40.0,
            estado = HistorialPagoRegistro.EstadoPago.REPORTADO,
            actor = HistorialPagoRegistro.Actor.FARMACIA,
            detalle = "Comprobante reportado por la farmacia."
        )
        assertEquals("ticket-abc", hecho["ticket"])
        assertEquals("2026-10", hecho["mesCubierto"])
        assertEquals(40.0, hecho["monto"])
        assertEquals(HistorialPagoRegistro.EstadoPago.REPORTADO, hecho["estado"])
        assertEquals(HistorialPagoRegistro.Actor.FARMACIA, hecho["actor"])
        assertTrue(hecho.containsKey("fecha"))
    }

    @Test
    fun `los actores son la farmacia y brixo y no se confunden`() {
        assertNotEquals(HistorialPagoRegistro.Actor.FARMACIA, HistorialPagoRegistro.Actor.BRIXO)
    }

    @Test
    fun `el rechazo lleva el motivo de brixo`() {
        val hecho = HistorialPagoRegistro.armarHecho(
            ticket = "ticket-xyz",
            mesCubierto = "2026-10",
            monto = 40.0,
            estado = HistorialPagoRegistro.EstadoPago.RECHAZADO,
            actor = HistorialPagoRegistro.Actor.BRIXO,
            detalle = "Comprobante rechazado.",
            motivo = "El número de operación no coincide."
        )
        assertEquals("El número de operación no coincide.", hecho["motivo"])
        assertEquals(HistorialPagoRegistro.Actor.BRIXO, hecho["actor"])
    }

    @Test
    fun `el hecho lleva banco y numero de operacion para el historial`() {
        val hecho = HistorialPagoRegistro.armarHecho(
            ticket = "ticket-sub",
            mesCubierto = "2026-10",
            monto = 40.0,
            estado = HistorialPagoRegistro.EstadoPago.SUBSANADA,
            actor = HistorialPagoRegistro.Actor.FARMACIA,
            detalle = "La farmacia corrigió su comprobante.",
            banco = "BCP",
            numeroOperacion = "123456"
        )
        assertEquals("BCP", hecho["banco"])
        assertEquals("123456", hecho["numeroOperacion"])
        assertEquals(HistorialPagoRegistro.EstadoPago.SUBSANADA, hecho["estado"])
    }
}
