package com.app.administradorfarmadon.navegacion.sidebar.logica

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ley anti-silencio del menú (R19/F6).
 *
 * Clava cuándo el menú debe mostrar su aviso honesto en lugar de un vacío
 * mudo: catálogo existente + cero resueltos. Un menú vacío sin aviso dejó a
 * una farmacia sin trabajar tras su aprobación (incidencia grave): esta ley
 * impide que ese silencio vuelva, sea cual sea la causa futura.
 *
 * Segunda ley: si el plan trae herramientas pero la asignación de la persona
 * las oculta todas, el aviso es el de "sin asignación" (culpa de nadie es
 * del plan): cada causa con su mensaje y su siguiente paso.
 */
class AvisoMenuSinHerramientasTest {

    @Test
    fun catalogoConNadaResuelto_avisa() {
        assertTrue(debeAvisarMenuSinHerramientas(catalogoTotal = 8, itemsResueltos = 0))
    }

    @Test
    fun catalogoConAlgoResuelto_noAvisa() {
        assertFalse(debeAvisarMenuSinHerramientas(catalogoTotal = 8, itemsResueltos = 5))
    }

    @Test
    fun sinCatalogo_noAvisa() {
        // Sin catálogo manda la vía de carga (esqueleto + timeout + snackbar).
        assertFalse(debeAvisarMenuSinHerramientas(catalogoTotal = 0, itemsResueltos = 0))
    }

    @Test
    fun planConTodoOcultoPorAsignacion_avisaSinPermisos() {
        assertTrue(debeAvisarMenuSinPermisos(resueltosPlan = 5, visiblesFinal = 0))
    }

    @Test
    fun planConAlgoVisible_noAvisaSinPermisos() {
        assertFalse(debeAvisarMenuSinPermisos(resueltosPlan = 5, visiblesFinal = 2))
    }

    @Test
    fun planVacio_noAvisaSinPermisos() {
        // Plan vacío manda el aviso de plan, no este.
        assertFalse(debeAvisarMenuSinPermisos(resueltosPlan = 0, visiblesFinal = 0))
    }
}
