package com.app.administradorfarmadon.inventario.ajustesinventario

import com.app.administradorfarmadon.inventario.ajustesinventario.logica.cierreExitoVigente
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El cierre automático por éxito solo cierra la operación actual: un guardado
 * nuevo cancela el cierre viejo y nunca se cierra en pleno guardado.
 */
class AjusteInventarioCierreTest {

    @Test
    fun `cierra cuando el exito es de la operacion actual`() {
        assertTrue(cierreExitoVigente(selloProgramado = 3, selloActual = 3, exito = true, procesando = false))
    }

    @Test
    fun `no cierra si un guardado nuevo cancelo el cierre viejo`() {
        assertFalse(cierreExitoVigente(selloProgramado = 3, selloActual = 4, exito = true, procesando = false))
    }

    @Test
    fun `no cierra mientras hay un guardado en curso`() {
        assertFalse(cierreExitoVigente(selloProgramado = 3, selloActual = 3, exito = true, procesando = true))
    }

    @Test
    fun `no cierra si el exito ya no esta en pantalla`() {
        assertFalse(cierreExitoVigente(selloProgramado = 3, selloActual = 3, exito = false, procesando = false))
    }
}
