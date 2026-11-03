package com.app.administradorfarmadon.configuracion.usuarios.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/**
 * Freno de la puerta de acceso: una ficha dada de baja no se suspende ni se
 * reactiva por el interruptor; solo vuelve guardando desde Recontratar.
 */
class UsuarioEstadoHandlerTest {

    @Test
    fun exigirFichaActiva_fichaDadaDeBaja_frenaConGuia() {
        try {
            UsuarioEstadoHandler.exigirFichaActiva(true)
            fail("Debió frenar la ficha dada de baja")
        } catch (e: IllegalArgumentException) {
            assertEquals(
                "Esta ficha está dada de baja. Guárdala desde Recontratar para reactivarla.",
                e.message
            )
        }
    }

    @Test
    fun exigirFichaActiva_fichaActiva_dejaPasar() {
        UsuarioEstadoHandler.exigirFichaActiva(false)
        UsuarioEstadoHandler.exigirFichaActiva(null)
    }
}
