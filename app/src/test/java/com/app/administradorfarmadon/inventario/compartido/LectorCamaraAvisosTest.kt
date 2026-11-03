package com.app.administradorfarmadon.inventario.compartido

import com.app.administradorfarmadon.inventario.compartido.ui.debeMostrarExplicacionPermiso
import com.app.administradorfarmadon.inventario.compartido.ui.mensajeErrorCamara
import com.app.administradorfarmadon.inventario.compartido.ui.mensajePermisoCamaraComoActivar
import com.app.administradorfarmadon.inventario.compartido.ui.mensajePermisoCamaraParaQue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La cámara nunca falla en silencio: permiso negado explica para qué la usa y
 * cómo activarla; falla al abrir muestra aviso en vez de negro mudo.
 */
class LectorCamaraAvisosTest {

    @Test
    fun `explicacion solo cuando el permiso fue negado`() {
        assertTrue(debeMostrarExplicacionPermiso(tienePermiso = false, denegado = true))
        assertFalse(debeMostrarExplicacionPermiso(tienePermiso = true, denegado = true))
        assertFalse(debeMostrarExplicacionPermiso(tienePermiso = false, denegado = false))
        assertFalse(debeMostrarExplicacionPermiso(tienePermiso = true, denegado = false))
    }

    @Test
    fun `explicacion dice para que y como activar`() {
        assertTrue(mensajePermisoCamaraParaQue().contains("código"))
        assertTrue(mensajePermisoCamaraComoActivar().contains("Ajustes"))
    }

    @Test
    fun `falla al abrir muestra aviso con siguiente paso`() {
        val aviso = mensajeErrorCamara()

        assertTrue(aviso.isNotBlank())
        assertTrue(aviso.contains("cámara"))
    }
}
