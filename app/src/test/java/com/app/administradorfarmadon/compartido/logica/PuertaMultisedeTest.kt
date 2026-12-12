package com.app.administradorfarmadon.compartido.logica

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias de la regla única de visibilidad multi-sede en UI ([PuertaMultisede.hayOtrasSedesOperativas]).
 *
 * Verifica ambas compuertas exigidas por Farmadon:
 * 1. El plan contratado debe permitir más de una sede.
 * 2. Deben existir más de una sede activa real en la farmacia.
 */
class PuertaMultisedeTest {

    @Test
    fun `plan de 1 sede nunca muestra opciones de otra sede aunque existan sedes`() {
        assertFalse(PuertaMultisede.hayOtrasSedesOperativas(planPermiteMultiSede = false, cantidadSedesActivas = 0))
        assertFalse(PuertaMultisede.hayOtrasSedesOperativas(planPermiteMultiSede = false, cantidadSedesActivas = 1))
        assertFalse(PuertaMultisede.hayOtrasSedesOperativas(planPermiteMultiSede = false, cantidadSedesActivas = 3))
    }

    @Test
    fun `plan multisede con cero o una sede activa tampoco muestra opciones de otra sede`() {
        assertFalse(PuertaMultisede.hayOtrasSedesOperativas(planPermiteMultiSede = true, cantidadSedesActivas = 0))
        assertFalse(PuertaMultisede.hayOtrasSedesOperativas(planPermiteMultiSede = true, cantidadSedesActivas = 1))
    }

    @Test
    fun `plan multisede con dos o mas sedes activas habilita las opciones entre sedes`() {
        assertTrue(PuertaMultisede.hayOtrasSedesOperativas(planPermiteMultiSede = true, cantidadSedesActivas = 2))
        assertTrue(PuertaMultisede.hayOtrasSedesOperativas(planPermiteMultiSede = true, cantidadSedesActivas = 5))
    }

    @Test
    fun `permiso de sede respeta topeContratado del plan`() {
        assertFalse(PermisoSede.permiteMultiSede(null))
        assertFalse(PermisoSede.permiteMultiSede(mapOf("maxSucursalesAlContratar" to 1L)))
        assertTrue(PermisoSede.permiteMultiSede(mapOf("maxSucursalesAlContratar" to 2L)))
    }
}
