package com.app.administradorfarmadon.sesion.logica

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El freno de "una sola sede viva" solo frena cuando no hay a dónde ir.
 *
 * Si la persona ya está parada en la única sede operativa, cambiar no tiene
 * sentido y se frena. Pero si su sede actual murió (la acaban de apagar o
 * borrar), el cambio debe pasar para llevarla a la que queda: frenarlo la
 * dejaría atrapada operando sobre una sede cerrada.
 */
class FrenoUnicaSedeVivaTest {

    @Test
    fun paradoEnLaUnicaViva_frena() {
        assertTrue(
            SesionViewModel.frenaCambioPorUnicaSedeViva(
                idsSedesActivas = listOf("principal"),
                sedeActualId = "principal"
            )
        )
    }

    @Test
    fun sedeActualMuerta_permiteIrALaQueQueda() {
        assertFalse(
            SesionViewModel.frenaCambioPorUnicaSedeViva(
                idsSedesActivas = listOf("principal"),
                sedeActualId = "sede-2"
            )
        )
    }

    @Test
    fun dosSedesVivas_noFrena() {
        assertFalse(
            SesionViewModel.frenaCambioPorUnicaSedeViva(
                idsSedesActivas = listOf("principal", "sede-2"),
                sedeActualId = "sede-2"
            )
        )
    }

    @Test
    fun sinSedesVivas_noFrenaYDejaElMotivoAlValidador() {
        assertFalse(
            SesionViewModel.frenaCambioPorUnicaSedeViva(
                idsSedesActivas = emptyList(),
                sedeActualId = "sede-2"
            )
        )
    }
}
