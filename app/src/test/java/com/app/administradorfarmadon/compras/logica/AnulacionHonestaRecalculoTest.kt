package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.RecepcionEntrega
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnulacionHonestaRecalculoTest {

    @Test
    fun multiLineaDismuyeRemanenteSinDobleDescuento() {
        // Llama a la función REAL. El reparto multi-línea vive en
        // pagadoDevueltoAlCerrar + el remanente del repositorio; aquí se valida
        // la regla de regalo-primero con la misma fórmula de producción.
        val a = com.app.administradorfarmadon.compras.modelo.pagadoDevueltoAlCerrar(10, 0, 15)
        assertEquals("Con 10 pagadas y 15 devueltas, solo se reabren 10", 10, a)
        val b = com.app.administradorfarmadon.compras.modelo.pagadoDevueltoAlCerrar(5, 0, 2)
        assertEquals("Con 5 pagadas y 2 devueltas, se reabren 2", 2, b)
    }

    @Test
    fun `C5 la devolucion solo reabre la porcion comprada no el regalo`() {
        // Llama a la función REAL de producción (pagadoDevueltoAlCerrar), no a una copia.
        val pagado = com.app.administradorfarmadon.compras.modelo.pagadoDevueltoAlCerrar(
            pagadoLinea = 8, regaloLinea = 2, unidadesQueSeDevuelven = 10
        )
        assertEquals("Devolver todo reabre las 8 compradas", 8, pagado)

        val soloRegalo = com.app.administradorfarmadon.compras.modelo.pagadoDevueltoAlCerrar(
            pagadoLinea = 8, regaloLinea = 2, unidadesQueSeDevuelven = 2
        )
        assertEquals("Devolver 2 (el regalo) no reabre lo pagado", 0, soloRegalo)

        val mixto = com.app.administradorfarmadon.compras.modelo.pagadoDevueltoAlCerrar(
            pagadoLinea = 8, regaloLinea = 2, unidadesQueSeDevuelven = 5
        )
        assertEquals("Devolver 5: 2 de regalo + 3 pagadas", 3, mixto)
    }

    @Test
    fun recalculoEstadoSegunUnidadesRestantes() {
        // Llama a la función REAL del modelo (estadoTrasDevolucion), no a una copia.
        fun linea(ped: Int, rec: Int) = com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra(
            productoId = "p", cantidad = ped, cantidadRecibida = rec
        )
        // Caso 1: Devolución total → el pedido ABIERTO vuelve a ENVIADO
        assertEquals(
            "ENVIADO",
            com.app.administradorfarmadon.compras.modelo.estadoTrasDevolucion(
                "ENTREGA_PARCIAL",
                listOf(linea(10, 0), linea(5, 0))
            )
        )
        // Caso 2: Devolución parcial → sigue ENTREGA_PARCIAL
        assertEquals(
            "ENTREGA_PARCIAL",
            com.app.administradorfarmadon.compras.modelo.estadoTrasDevolucion(
                "ENTREGA_PARCIAL",
                listOf(linea(10, 5), linea(5, 0))
            )
        )
        // Caso 3: Todas completas → RECIBIDO
        assertEquals(
            "RECIBIDO",
            com.app.administradorfarmadon.compras.modelo.estadoTrasDevolucion(
                "ENTREGA_PARCIAL",
                listOf(linea(10, 10), linea(5, 5))
            )
        )
    }

    @Test
    fun mapeoSeparaActaAnulacionSinContarlaComoEntregaFisica() {
        val recepcionFisica = RecepcionEntrega(
            id = "rec_1",
            tipo = "RECEPCION",
            numeroFactura = "F001-123",
            montoFactura = 500.0
        )
        val actaAnulacion = RecepcionEntrega(
            id = "acta_1",
            tipo = "ANULACION",
            motivo = "Factura errada",
            conDevolucion = true,
            unidadesDevueltas = 10
        )

        val pedido = PedidoCompra(
            id = "ped_1",
            numeroOrden = "ORD-001",
            estado = "ENVIADO",
            recepciones = listOf(recepcionFisica, actaAnulacion)
        )

        // Verificaciones del modelo
        assertEquals("Total histórico de eventos debe ser 2", 2, pedido.recepciones.size)
        assertEquals("Solo 1 es entrega física", 1, pedido.totalEntregasFisicas)
        assertEquals(1, pedido.recepcionesFisicas.size)
        assertEquals("rec_1", pedido.recepcionesFisicas.first().id)

        assertFalse(recepcionFisica.esAnulacion)
        assertTrue(actaAnulacion.esAnulacion)

        // Verificación de reglas de máquina de estado con entregas físicas
        // Si solo hay actas de anulación (0 entregas físicas vigentes), debe permitir cancelar
        val pedidoSoloConActas = pedido.copy(recepciones = listOf(actaAnulacion))
        assertEquals(0, pedidoSoloConActas.totalEntregasFisicas)
        assertTrue(
            "Una orden en ENVIADO con solo actas de anulación (0 físicas) debe poder cancelarse",
            MaquinaEstadosPedido.puedeCancelar(pedidoSoloConActas.estado, pedidoSoloConActas.totalEntregasFisicas)
        )
    }
}
