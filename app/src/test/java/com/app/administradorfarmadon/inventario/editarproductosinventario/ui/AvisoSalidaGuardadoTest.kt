package com.app.administradorfarmadon.inventario.editarproductosinventario.ui

import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EstadoGuardadoEdicion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AvisoSalidaGuardadoTest {

    @Test
    fun `salir durante el guardado avisa`() {
        assertTrue(debeAvisarSalidaDuranteGuardado(EstadoGuardadoEdicion.GUARDANDO))
    }

    @Test
    fun `salir en reposo exito o error no muestra este aviso`() {
        assertFalse(debeAvisarSalidaDuranteGuardado(EstadoGuardadoEdicion.IDLE))
        assertFalse(debeAvisarSalidaDuranteGuardado(EstadoGuardadoEdicion.EXITO))
        assertFalse(debeAvisarSalidaDuranteGuardado(EstadoGuardadoEdicion.ERROR))
    }
}
