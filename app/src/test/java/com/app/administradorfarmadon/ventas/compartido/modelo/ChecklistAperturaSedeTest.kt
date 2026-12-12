package com.app.administradorfarmadon.ventas.compartido.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias de los mensajes de requisitos de apertura en Punto de Venta.
 */
class ChecklistAperturaSedeTest {

    @Test
    fun `cuando faltan emisor y metodos nombra ambos requisitos en lugar de un numero ambiguo`() {
        val checklist = ChecklistAperturaSede(
            emisorFiscalCompleto = false,
            metodosPagoConfigurados = false,
            cajaAbierta = true
        )
        val pendientes = checklist.obtenerItems().filter { !it.completado }
        val resumen = ChecklistAperturaSede.resumenPendientesBarra(pendientes)

        assertEquals(2, pendientes.size)
        assertFalse(checklist.todoListo)
        assertEquals("Para cobrar falta configurar: Emisor fiscal y Métodos de pago", resumen)
    }

    @Test
    fun `cuando falta solo un requisito lo indica por su nombre`() {
        val checklist = ChecklistAperturaSede(
            emisorFiscalCompleto = true,
            emisorRuc = "20123456789",
            metodosPagoConfigurados = false,
            cajaAbierta = true
        )
        val pendientes = checklist.obtenerItems().filter { !it.completado }
        val resumen = ChecklistAperturaSede.resumenPendientesBarra(pendientes)

        assertEquals(1, pendientes.size)
        assertEquals("Para cobrar falta configurar: Métodos de pago", resumen)
    }

    @Test
    fun `cuando faltan los tres requisitos los enumera todos con claridad`() {
        val checklist = ChecklistAperturaSede(
            emisorFiscalCompleto = false,
            metodosPagoConfigurados = false,
            cajaAbierta = false
        )
        val pendientes = checklist.obtenerItems().filter { !it.completado }
        val resumen = ChecklistAperturaSede.resumenPendientesBarra(pendientes)

        assertEquals(
            "Para cobrar falta configurar: Emisor fiscal, Métodos de pago y Abrir caja",
            resumen
        )
    }

    @Test
    fun `cuando no hay pendientes el resumen queda vacio`() {
        val checklist = ChecklistAperturaSede(
            emisorFiscalCompleto = true,
            metodosPagoConfigurados = true,
            cajaAbierta = true
        )
        val pendientes = checklist.obtenerItems().filter { !it.completado }

        assertTrue(pendientes.isEmpty())
        assertTrue(checklist.todoListo)
        assertEquals("", ChecklistAperturaSede.resumenPendientesBarra(pendientes))
    }
}
