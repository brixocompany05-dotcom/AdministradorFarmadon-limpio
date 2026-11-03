package com.app.administradorfarmadon.sesion.logica

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pruebas del nombre de origen del diálogo de cambio de sede (JVM puro).
 *
 * Fija la regresión del itinerante parado en una sede que se borra: como la
 * sede ya no está en la lista, el diálogo debe usar el nombre que la sesión
 * tenía antes de moverse, no el destino que la pisa después.
 */
class NombreOrigenCambioSedeTest {

    @Test
    fun `sedeEnLista UsaElNombreVivo`() {
        assertEquals(
            "Sucursal Norte",
            SesionViewModel.nombreOrigenCambioSede("Sucursal Norte", "Sede Principal")
        )
    }

    @Test
    fun `sedeBorrada UsaElNombrePrevioDeLaSesion`() {
        // La sede borrada no está en la lista (null): se usa el nombre previo.
        assertEquals(
            "Sucursal Norte",
            SesionViewModel.nombreOrigenCambioSede(null, "Sucursal Norte")
        )
    }

    @Test
    fun `nombreEnListaVacio UsaElNombrePrevioDeLaSesion`() {
        assertEquals(
            "Sucursal Norte",
            SesionViewModel.nombreOrigenCambioSede("  ", "Sucursal Norte")
        )
    }

    @Test
    fun `ambosVacios DevuelveVacioParaTextoGenerico`() {
        // Sin nombres no se inventa ninguno: la fábrica usa texto genérico.
        assertEquals("", SesionViewModel.nombreOrigenCambioSede(null, ""))
    }
}
