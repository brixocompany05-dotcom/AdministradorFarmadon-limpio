package com.app.administradorfarmadon.configuracion.sucursales.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fija la tabla de permiso del módulo Sedes y Sucursales.
 *
 * Solo el dueño parado en la Sede Principal gestiona sucursales, y el
 * motivo manda dueño primero: un colaborador en la Principal lee la causa
 * de su rol, no un cartel de sede que lo confunde.
 */
class PermisoSucursalesTest {

    @Test
    fun duenoEnPrincipal_tienePermisoSinCarteles() {
        assertTrue(PermisoSucursales.puedeGestionar(esDueno = true, esSedePrincipal = true))
        assertNull(PermisoSucursales.etiquetaBloqueo(esDueno = true, esSedePrincipal = true))
        assertNull(PermisoSucursales.mensajeBloqueo(esDueno = true, esSedePrincipal = true))
        assertNull(PermisoSucursales.mensajeDenegacion("borrar sucursales", esDueno = true, esSedePrincipal = true))
    }

    @Test
    fun colaboradorEnPrincipal_seBloqueaPorPermiso() {
        assertFalse(PermisoSucursales.puedeGestionar(esDueno = false, esSedePrincipal = true))
        assertEquals("Sin permiso", PermisoSucursales.etiquetaBloqueo(esDueno = false, esSedePrincipal = true))
        assertEquals(
            "El dueño de la farmacia no te habilitó la gestión de sucursales. Pídele que active «Sedes y sucursales» en tu perfil.",
            PermisoSucursales.mensajeBloqueo(esDueno = false, esSedePrincipal = true)
        )
        assertEquals(
            "Acceso denegado: no tienes permiso para borrar sucursales.",
            PermisoSucursales.mensajeDenegacion("borrar sucursales", esDueno = false, esSedePrincipal = true)
        )
    }

    @Test
    fun duenoEnOtraSede_seBloqueaPorSede() {
        assertFalse(PermisoSucursales.puedeGestionar(esDueno = true, esSedePrincipal = false))
        assertEquals("Solo Sede Principal", PermisoSucursales.etiquetaBloqueo(esDueno = true, esSedePrincipal = false))
        assertEquals(
            "Solo la sede principal puede gestionar sucursales. Desde otra sede el módulo queda oculto.",
            PermisoSucursales.mensajeBloqueo(esDueno = true, esSedePrincipal = false)
        )
        assertEquals(
            "Solo la sede principal puede borrar sucursales.",
            PermisoSucursales.mensajeDenegacion("borrar sucursales", esDueno = true, esSedePrincipal = false)
        )
    }

    @Test
    fun colaboradorEnOtraSede_elPermisoMandaPrimero() {
        assertFalse(PermisoSucursales.puedeGestionar(esDueno = false, esSedePrincipal = false))
        assertEquals("Sin permiso", PermisoSucursales.etiquetaBloqueo(esDueno = false, esSedePrincipal = false))
        assertTrue(
            PermisoSucursales.mensajeBloqueo(esDueno = false, esSedePrincipal = false)!!
                .startsWith("El dueño")
        )
    }
}
