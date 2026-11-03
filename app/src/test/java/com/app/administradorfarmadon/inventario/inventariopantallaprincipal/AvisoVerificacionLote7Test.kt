package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.avisoFalloVerificacion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Aviso humano cuando la verificación del catálogo falla (lote 7).
 *
 * Fija que la falla hable en lenguaje de persona con su siguiente paso, y que
 * ningún texto crudo en inglés llegue a la pantalla.
 */
class AvisoVerificacionLote7Test {

    @Test
    fun permisoDenegado_pideAlAdministrador() {
        val aviso = avisoFalloVerificacion(Exception("PERMISSION_DENIED: Missing or insufficient permissions"))

        assertTrue(aviso.contains("No tienes permiso para verificar tu catálogo."))
        assertTrue(aviso.contains("Pide a tu administrador que revise tu acceso."))
        assertFalse(aviso.contains("PERMISSION_DENIED"))
    }

    @Test
    fun sinConexion_pideRevisarInternet() {
        val aviso = avisoFalloVerificacion(Exception("Client is offline"))

        assertTrue(aviso.contains("Se perdió la conexión con la nube."))
        assertFalse(aviso.contains("offline"))
    }

    @Test
    fun falloNulo_daAvisoGenerico() {
        val aviso = avisoFalloVerificacion(null)

        assertTrue(aviso.contains("No se pudo verificar tu catálogo."))
        assertTrue(aviso.contains("Reintentar"))
    }
}
