package com.app.administradorfarmadon.inventario.ajustesinventario

import com.app.administradorfarmadon.inventario.ajustesinventario.ui.mensajeVolverDuranteGuardado
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.puedeVolverDuranteOperacion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Volver durante un guardado no pasa en silencio: se bloquea y avisa que hay
 * que esperar a que termine.
 */
class WorkspaceVolverTest {

    @Test
    fun `volver libre sin operacion en curso`() {
        assertTrue(puedeVolverDuranteOperacion(procesando = false, exito = false))
    }

    @Test
    fun `volver bloqueado durante guardado o exito`() {
        assertFalse(puedeVolverDuranteOperacion(procesando = true, exito = false))
        assertFalse(puedeVolverDuranteOperacion(procesando = false, exito = true))
        assertFalse(puedeVolverDuranteOperacion(procesando = true, exito = true))
    }

    @Test
    fun `aviso explica que hay que esperar`() {
        val aviso = mensajeVolverDuranteGuardado()

        assertTrue(aviso.isNotBlank())
        assertTrue(aviso.contains("guardado"))
    }
}
