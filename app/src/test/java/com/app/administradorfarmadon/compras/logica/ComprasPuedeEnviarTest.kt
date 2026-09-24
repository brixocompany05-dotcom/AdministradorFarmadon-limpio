package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.puedeEnviarPedido
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Llama a la función REAL del modelo (puedeEnviarPedido), que es la misma que
 * usa el botón en ReposicionDetalleProveedor. Si la UI deja de usarla, este
 * test ya no protege — pero mientras la use, morirá si la regla se rompe.
 */
class ComprasPuedeEnviarTest {

    @Test
    fun colaConOperacionesPendientesDeshabilitaEnviar() {
        assertFalse(
            "No se debe permitir enviar pedido mientras hay operaciones en cola o vuelo",
            puedeEnviarPedido(tieneItems = true, enviandoPedido = false, tieneTrabajoPendiente = true)
        )
    }

    @Test
    fun colaVaciaYConItemsHabilitaEnviar() {
        assertTrue(
            "Con ítems y sin operaciones pendientes, debe permitir enviar",
            puedeEnviarPedido(tieneItems = true, enviandoPedido = false, tieneTrabajoPendiente = false)
        )
    }

    @Test
    fun carritoSinItemsNoPermiteEnviar() {
        assertFalse(
            "Sin ítems no se debe permitir enviar",
            puedeEnviarPedido(tieneItems = false, enviandoPedido = false, tieneTrabajoPendiente = false)
        )
    }

    @Test
    fun mientrasSeEnviaNoSePuedeVolverAEnviar() {
        assertFalse(
            "Con el candado de envío activo no se permite reenviar",
            puedeEnviarPedido(tieneItems = true, enviandoPedido = true, tieneTrabajoPendiente = false)
        )
    }
}
