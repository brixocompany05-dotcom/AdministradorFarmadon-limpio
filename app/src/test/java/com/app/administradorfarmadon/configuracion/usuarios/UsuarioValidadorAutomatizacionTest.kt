package com.app.administradorfarmadon.configuracion.usuarios

import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuarioValidador
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias de automatizaciones de alta rápida para Personal.
 */
class UsuarioValidadorAutomatizacionTest {

    @Test
    fun `sugiere correo limpio sin acentos ni espacios desde el nombre completo`() {
        assertEquals(
            "maria.lopez@gmail.com",
            UsuarioValidador.sugerirCorreoDesdeNombre("María José López")
        )
        assertEquals(
            "carlos@icloud.com",
            UsuarioValidador.sugerirCorreoDesdeNombre("  Carlos  ", "@icloud.com")
        )
        assertEquals("", UsuarioValidador.sugerirCorreoDesdeNombre("   "))
    }

    @Test
    fun `genera clave facil valida de al menos 6 caracteres para crear en un toque`() {
        val clave = UsuarioValidador.generarClaveFacil("Lucía Fernández")
        assertTrue("Clave esperada >= 6 caracteres, fue: $clave", clave.length >= 6)
        assertNull(UsuarioValidador.validarPasswordCreacion(clave))

        val claveSinNombre = UsuarioValidador.generarClaveFacil("")
        assertTrue(claveSinNombre.length >= 6)
        assertNull(UsuarioValidador.validarPasswordCreacion(claveSinNombre))
    }
}
