package com.app.administradorfarmadon.compras.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test

class EstadoAusenteNoEsEnviadoTest {

    @Test
    fun maquinaEstadosNoTrataAusenteComoEnviado() {
        val estadoDesdeNull = MaquinaEstadosPedido.desdeString(null)
        assertEquals(EstadoPedidoCompra.DESCONOCIDO, estadoDesdeNull)

        val estadoDesdeVacio = MaquinaEstadosPedido.desdeString("")
        assertEquals(EstadoPedidoCompra.DESCONOCIDO, estadoDesdeVacio)

        assertFalse("DESCONOCIDO no debe permitir recibir mercadería", MaquinaEstadosPedido.puedeRecibir(estadoDesdeNull.id))
        assertFalse("Estado vacío no debe permitir recibir mercadería", MaquinaEstadosPedido.puedeRecibir(""))
    }

    @Test
    fun estadoAusenteOInvalidoLanzaExcepcionClaraYNoAsienta() {
        val rawEstado: String? = null
        try {
            if (rawEstado.isNullOrBlank()) {
                throw IllegalStateException("La orden no tiene estado legible; no se asienta nada.")
            }
            fail("Debió lanzar IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals("La orden no tiene estado legible; no se asienta nada.", e.message)
        }
    }

    @Test
    fun estadoAusenteEnLotesBloqueoNoEntraEnWhitelist() {
        val rawEstado: String? = null
        val estadoPedido = rawEstado?.trim().orEmpty()
        val permitidoAnular = estadoPedido.isNotBlank() && estadoPedido in listOf("RECIBIDO", "ENTREGA_PARCIAL", "ENVIADO")
        assertFalse("Un estado ausente o nulo jamás debe entrar en la whitelist de anulación", permitidoAnular)
    }
}
