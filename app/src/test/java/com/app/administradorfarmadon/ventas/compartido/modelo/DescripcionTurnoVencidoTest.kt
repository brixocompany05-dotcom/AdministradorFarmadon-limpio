package com.app.administradorfarmadon.ventas.compartido.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.app.administradorfarmadon.ventas.compartido.logica.descripcionTurnoVencido
import java.util.Calendar
import java.util.TimeZone

/**
 * La fecha contable del turno vencido es la de SU día de apertura (decisión
 * del dueño 2026-09-07). Este test cubre el mensaje humano de la lámina
 * guiada: ayer / hace dos días / fecha larga.
 */
class DescripcionTurnoVencidoTest {

    private val tzLima: TimeZone = TimeZone.getTimeZone("America/Lima")

    private fun haceDias(n: Int): Long {
        val cal = Calendar.getInstance(tzLima)
        cal.add(Calendar.DAY_OF_YEAR, -n)
        return cal.timeInMillis
    }

    @Test
    fun `turno de hoy no tiene descripcion de vencido`() {
        val caja = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            aperturaMs = System.currentTimeMillis()
        )
        assertEquals("", caja.descripcionTurnoVencido(System.currentTimeMillis()))
    }

    @Test
    fun `turno de ayer dice de ayer con fecha corta`() {
        val ahora = System.currentTimeMillis()
        val caja = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            aperturaMs = haceDias(1)
        )
        val desc = caja.descripcionTurnoVencido(ahora)
        assertTrue("Esperaba 'de ayer' en: $desc", desc.startsWith("de ayer ("))
        assertTrue(desc.contains(caja.fechaAperturaLegible()))
    }

    @Test
    fun `turno de hace dos dias dice hace dos dias con fecha larga`() {
        val ahora = System.currentTimeMillis()
        val caja = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            aperturaMs = haceDias(2)
        )
        val desc = caja.descripcionTurnoVencido(ahora)
        assertTrue("Esperaba 'hace dos días' en: $desc", desc.startsWith("de hace dos días ("))
        assertTrue(desc.contains(caja.fechaAperturaLarga()))
    }

    @Test
    fun `turno de hace cinco dias dice del mas fecha larga`() {
        val ahora = System.currentTimeMillis()
        val caja = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            aperturaMs = haceDias(5)
        )
        val desc = caja.descripcionTurnoVencido(ahora)
        assertTrue("Esperaba 'del ...' en: $desc", desc.startsWith("del "))
        assertTrue(desc.contains(caja.fechaAperturaLarga()))
    }

    @Test
    fun `fecha larga trae dia de semana dia y mes en espanol`() {
        val caja = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            aperturaMs = haceDias(9)
        )
        val larga = caja.fechaAperturaLarga()
        // Formato "jueves 29 de agosto": contiene " de " y no está vacía.
        assertTrue("Fecha larga inesperada: $larga", larga.contains(" de "))
    }
}
