package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import org.junit.Assert.*
import org.junit.Test

/**
 * Decisiones de la reparación de identidad: nada se escribe a ciegas.
 * La ficha borrada no resucita y el candado vivo ajeno no se pisa ni se borra.
 */
class ReparacionIdentidadDecisionTest {

    @Test
    fun `ficha borrada no resucita`() {
        assertFalse(ReparacionIdentidadRepository.debeEscribirFicha(false, null, false, "clave"))
    }

    @Test
    fun `ficha que otro ya dejo bien no se pisa`() {
        assertFalse(ReparacionIdentidadRepository.debeEscribirFicha(true, "clave", true, "clave"))
    }

    @Test
    fun `ficha viva sin huella si se escribe`() {
        assertTrue(ReparacionIdentidadRepository.debeEscribirFicha(true, null, false, "clave"))
        assertTrue(ReparacionIdentidadRepository.debeEscribirFicha(true, "vieja", false, "clave"))
    }

    @Test
    fun `candado libre o propio si se toma`() {
        assertTrue(ReparacionIdentidadRepository.debeTomarIndice(false, null, "yo", false))
        assertTrue(ReparacionIdentidadRepository.debeTomarIndice(true, null, "yo", false))
        assertTrue(ReparacionIdentidadRepository.debeTomarIndice(true, "yo", "yo", true))
    }

    @Test
    fun `candado ajeno vivo no se pisa y muerto si se toma`() {
        assertFalse(ReparacionIdentidadRepository.debeTomarIndice(true, "otro", "yo", true))
        assertTrue(ReparacionIdentidadRepository.debeTomarIndice(true, "otro", "yo", false))
    }

    @Test
    fun `indice ausente no se borra y legacy si`() {
        assertFalse(ReparacionIdentidadRepository.debeBorrarIndice(true, false, "x", false))
        assertTrue(ReparacionIdentidadRepository.debeBorrarIndice(false, true, "x", true))
    }

    @Test
    fun `candado sin duenio se libera y con duenio vivo no`() {
        assertTrue(ReparacionIdentidadRepository.debeBorrarIndice(true, true, null, false))
        assertFalse(ReparacionIdentidadRepository.debeBorrarIndice(true, true, "vivo", true))
        assertTrue(ReparacionIdentidadRepository.debeBorrarIndice(true, true, "muerto", false))
    }
}
