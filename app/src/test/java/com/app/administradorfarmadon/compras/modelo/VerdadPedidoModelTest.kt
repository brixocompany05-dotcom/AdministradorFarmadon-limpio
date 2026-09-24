package com.app.administradorfarmadon.compras.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la VERDAD del pedido (cajones separados).
 * Llaman a las funciones de producción, no a copias dentro del test.
 */
class VerdadPedidoModelTest {

    // ── esAnulacion / esEntregaFisica (N1) ──

    @Test
    fun `ANULACION_SIN_DEVOLUCION no es entrega fisica`() {
        val acta = RecepcionEntrega(tipo = "ANULACION_SIN_DEVOLUCION", motivo = "solo deuda")
        assertTrue(acta.esAnulacion)
        assertFalse(acta.esEntregaFisica)
    }

    @Test
    fun `ANULACION con devolucion no es entrega fisica`() {
        val acta = RecepcionEntrega(tipo = "ANULACION", conDevolucion = true)
        assertTrue(acta.esAnulacion)
        assertFalse(acta.esEntregaFisica)
    }

    @Test
    fun `RECEPCION si es entrega fisica`() {
        val acta = RecepcionEntrega(tipo = "RECEPCION")
        assertFalse(acta.esAnulacion)
        assertTrue(acta.esEntregaFisica)
    }

    @Test
    fun `totalEntregasFisicas ignora actas de anulacion de ambos tipos`() {
        val pedido = PedidoCompra(
            recepciones = listOf(
                RecepcionEntrega(id = "1", tipo = "RECEPCION"),
                RecepcionEntrega(id = "2", tipo = "ANULACION"),
                RecepcionEntrega(id = "3", tipo = "ANULACION_SIN_DEVOLUCION")
            )
        )
        assertEquals(1, pedido.totalEntregasFisicas)
        assertEquals(1, pedido.recepcionesFisicas.size)
    }

    // ── pagadoDevueltoAlCerrar (N3/N5): regalo primero, entero, sin truncar a cero ──

    @Test
    fun `devolver todo reabre solo lo pagado`() {
        // 8 pagadas + 2 regalo, se devuelven 10 → se reabren 8 (las 2 de regalo primero)
        assertEquals(8, pagadoDevueltoAlCerrar(pagadoLinea = 8, regaloLinea = 2, unidadesQueSeDevuelven = 10))
    }

    @Test
    fun `devolver solo el regalo no reabre lo pagado`() {
        // 8 pagadas + 2 regalo, se devuelven 2 → esas 2 eran regalo → 0 pagadas reabiertas
        assertEquals(0, pagadoDevueltoAlCerrar(pagadoLinea = 8, regaloLinea = 2, unidadesQueSeDevuelven = 2))
    }

    @Test
    fun `devolver mas que el regalo reabre lo pagado que sobra`() {
        // 8 pagadas + 2 regalo, se devuelven 5 → 2 regalo + 3 pagadas
        assertEquals(3, pagadoDevueltoAlCerrar(pagadoLinea = 8, regaloLinea = 2, unidadesQueSeDevuelven = 5))
    }

    @Test
    fun `sin regalo se reabre directo lo pagado sin truncar a cero`() {
        // 1 pagada + 4 regalo NO aplica; caso 1 pagada sola, se devuelve 1
        assertEquals(1, pagadoDevueltoAlCerrar(pagadoLinea = 1, regaloLinea = 0, unidadesQueSeDevuelven = 1))
        // Caso que truncaba a 0 con la proporción vieja: 1 pagada + 4 regalo, devolver 2
        // → 2 van al regalo (hay 4) → 0 pagadas. Correcto: el regalo no reabre.
        assertEquals(0, pagadoDevueltoAlCerrar(pagadoLinea = 1, regaloLinea = 4, unidadesQueSeDevuelven = 2))
    }

    @Test
    fun `nunca se reabre mas de lo pagado`() {
        assertEquals(8, pagadoDevueltoAlCerrar(pagadoLinea = 8, regaloLinea = 0, unidadesQueSeDevuelven = 100))
    }

    @Test
    fun `devolver cero o negativo no reabre nada`() {
        assertEquals(0, pagadoDevueltoAlCerrar(pagadoLinea = 8, regaloLinea = 2, unidadesQueSeDevuelven = 0))
        assertEquals(0, pagadoDevueltoAlCerrar(pagadoLinea = 8, regaloLinea = 2, unidadesQueSeDevuelven = -3))
    }

    // ── Costo congelado por tramos (N2) ──

    @Test
    fun `subtotal por tramos no pisa lo ya recibido`() {
        // 6 recibidas congeladas a S/5 (30) y 4 pendientes a S/8 (32) → 62
        val linea = ItemPedidoCompra(
            productoId = "p",
            precioCompra = 8.0,
            cantidad = 10,
            cantidadRecibida = 6,
            totalCostoRecibido = 30.0
        )
        assertEquals(32.0, linea.totalCostoPendiente, 0.001)
        assertEquals(30.0, linea.totalCostoRecibido, 0.001)
        assertEquals(62.0, linea.subtotal, 0.001)
    }

    @Test
    fun `subtotal sin nada recibido usa precio actual`() {
        val linea = ItemPedidoCompra(precioCompra = 5.0, cantidad = 10, cantidadRecibida = 0)
        assertEquals(50.0, linea.subtotal, 0.001)
    }

    @Test
    fun `ingresar congela costo de lo pagado`() {
        val despues1 = totalCostoRecibidoTrasIngreso(0.0, unidadesPagadasHoy = 6, precioCompraLinea = 5.0)
        assertEquals(30.0, despues1, 0.001)
        // el regalo (0 pagadas) no mueve el costo
        val despuesRegalo = totalCostoRecibidoTrasIngreso(despues1, unidadesPagadasHoy = 0, precioCompraLinea = 5.0)
        assertEquals(30.0, despuesRegalo, 0.001)
    }

    @Test
    fun `devolver baja el costo congelado al precio medio sin dejarlo negativo`() {
        // 6 recibidas = 30 de costo. Se devuelve la mitad pagada (3) → queda 15.
        val despues = totalCostoRecibidoTrasDevolucion(30.0, cantidadRecibidaPrevia = 6, pagadoDevuelto = 3)
        assertEquals(15.0, despues, 0.001)
        // devolver más de lo recibido no deja el acumulado en negativo
        val cero = totalCostoRecibidoTrasDevolucion(30.0, cantidadRecibidaPrevia = 6, pagadoDevuelto = 100)
        assertEquals(0.0, cero, 0.001)
    }

    // ── MODELO PROFESIONAL: la historia no se reescribe ──

    @Test
    fun `pedido RECIBIDO no se reabre al devolver la historia queda sellada`() {
        val items = listOf(ItemPedidoCompra(productoId = "p", cantidad = 10, cantidadRecibida = 10))
        // Aunque devuelvan todo, el sello RECIBIDO se mantiene
        val itemsTrasDevolver = listOf(ItemPedidoCompra(productoId = "p", cantidad = 10, cantidadRecibida = 0))
        assertEquals("RECIBIDO", estadoTrasDevolucion("RECIBIDO", itemsTrasDevolver))
        assertEquals("RECIBIDO", estadoTrasDevolucion("RECIBIDO", items))
    }

    @Test
    fun `pedido CANCELADO y CERRADO CON AJUSTE tampoco se reabren`() {
        val items = listOf(ItemPedidoCompra(productoId = "p", cantidad = 10, cantidadRecibida = 0))
        assertEquals("CANCELADO", estadoTrasDevolucion("CANCELADO", items))
        assertEquals("COMPLETADA_AJUSTE", estadoTrasDevolucion("COMPLETADA_AJUSTE", items))
    }

    @Test
    fun `pedido abierto si puede seguir faltando mas tras una devolucion`() {
        // 8 recibidas de 10 → ENTREGA_PARCIAL. Devuelven 3 → 5 recibidas → sigue parcial.
        val parcial = listOf(ItemPedidoCompra(productoId = "p", cantidad = 10, cantidadRecibida = 5))
        assertEquals("ENTREGA_PARCIAL", estadoTrasDevolucion("ENTREGA_PARCIAL", parcial))

        // Devuelven todo lo recibido → vuelve a ENVIADO (sigue faltando las 10)
        val vacio = listOf(ItemPedidoCompra(productoId = "p", cantidad = 10, cantidadRecibida = 0))
        assertEquals("ENVIADO", estadoTrasDevolucion("ENTREGA_PARCIAL", vacio))

        // Con lo que queda ya está completo → RECIBIDO
        val completo = listOf(ItemPedidoCompra(productoId = "p", cantidad = 4, cantidadRecibida = 4))
        assertEquals("RECIBIDO", estadoTrasDevolucion("ENTREGA_PARCIAL", completo))
    }

    @Test
    fun `los terminales no transicionan y los abiertos si dentro de su grafo`() {
        assertTrue(esEstadoTerminalPedido("RECIBIDO"))
        assertTrue(esEstadoTerminalPedido("COMPLETADA_AJUSTE"))
        assertTrue(esEstadoTerminalPedido("CANCELADO"))
        assertFalse(esEstadoTerminalPedido("ENVIADO"))
        assertFalse(esEstadoTerminalPedido("ENTREGA_PARCIAL"))

        assertFalse(puedeTransicionarPedido("RECIBIDO", "ENVIADO"))
        assertFalse(puedeTransicionarPedido("CANCELADO", "ENTREGA_PARCIAL"))
        // El grafo: de parcial se puede volver a ENVIADO si se devolvió todo lo recibido
        assertTrue(puedeTransicionarPedido("ENTREGA_PARCIAL", "ENVIADO"))
        assertTrue(puedeTransicionarPedido("ENTREGA_PARCIAL", "RECIBIDO"))
        assertTrue(puedeTransicionarPedido("ENVIADO", "ENTREGA_PARCIAL"))
    }

    // ── Desglose del aviso "ya está en camino" ──

    @Test
    fun `el aviso en camino desglosa por orden y proveedor`() {
        val pedidos = listOf(
            PedidoCompra(
                id = "1",
                numeroOrden = "ORD-A",
                proveedorNombre = "Droguería Alfa",
                estado = "ENVIADO",
                items = listOf(ItemPedidoCompra(productoId = "p", cantidad = 10, cantidadRecibida = 0))
            ),
            PedidoCompra(
                id = "2",
                numeroOrden = "ORD-B",
                proveedorNombre = "Droguería Beta",
                estado = "ENTREGA_PARCIAL",
                items = listOf(ItemPedidoCompra(productoId = "p", cantidad = 5, cantidadRecibida = 2))
            ),
            // Línea ya completa (saldo 0): no debe aparecer en el aviso
            PedidoCompra(
                id = "3",
                numeroOrden = "ORD-C",
                proveedorNombre = "Droguería Gamma",
                estado = "ENVIADO",
                items = listOf(ItemPedidoCompra(productoId = "p", cantidad = 8, cantidadRecibida = 8))
            )
        )
        val enCamino = com.app.administradorfarmadon.compras.logica.pedidosEnCaminoPorProducto(pedidos)
        val info = enCamino["p"]
        org.junit.Assert.assertNotNull(info)
        // 10 de Alfa + 3 de Beta (5 pedidas - 2 recibidas) = 13
        assertEquals(13, info!!.unidades)
        assertEquals(2, info.detalle.size)
        val alfa = info.detalle.first { it.numeroOrden == "ORD-A" }
        val beta = info.detalle.first { it.numeroOrden == "ORD-B" }
        assertEquals("Droguería Alfa", alfa.proveedorNombre)
        assertEquals(10, alfa.unidadesPendientes)
        assertEquals("Droguería Beta", beta.proveedorNombre)
        assertEquals(3, beta.unidadesPendientes)
        // La orden completa (ORD-C) no aparece
        assertFalse(info.detalle.any { it.numeroOrden == "ORD-C" })
    }

    // ── Historial: fechas y filtros (F2: la regla vive en logica y se prueba) ──

    @Test
    fun `fecha valida rechaza imposibles del calendario`() {
        assertTrue(com.app.administradorfarmadon.compras.logica.fechaEsValida("12/03/2026"))
        assertFalse(com.app.administradorfarmadon.compras.logica.fechaEsValida("32/13/2020"))
        assertFalse(com.app.administradorfarmadon.compras.logica.fechaEsValida("31/02/2026"))
        assertFalse(com.app.administradorfarmadon.compras.logica.fechaEsValida("basura"))
        // Vacía no es una fecha (en el formulario se trata como "opcional" aparte)
        assertFalse(com.app.administradorfarmadon.compras.logica.fechaEsValida(""))
    }

    @Test
    fun `parsear fecha basura no se traga el fallo`() {
        val fallos = mutableListOf<String>()
        val ms = com.app.administradorfarmadon.compras.logica.parsearFechaPedido(
            "esto no es fecha", java.util.TimeZone.getTimeZone("UTC"), fallos
        )
        assertEquals(0L, ms)
        assertEquals(1, fallos.size)
    }

    @Test
    fun `el filtro de hoy no mete un pedido viejo solo porque tuvo nota hoy`() {
        val zona = java.util.TimeZone.getTimeZone("UTC")
        val hoy = System.currentTimeMillis()
        val hace8Meses = hoy - 240L * 24 * 60 * 60 * 1000
        val pedidoViejoConNotaHoy = PedidoCompra(
            id = "viejo",
            fechaEmisionMs = hace8Meses,
            estado = "RECIBIDO",
            items = listOf(ItemPedidoCompra(productoId = "p", cantidad = 1, cantidadRecibida = 1))
        )
        val fechas = com.app.administradorfarmadon.compras.logica.fechasParaFiltroPedido(pedidoViejoConNotaHoy, zona)
        val enHoy = com.app.administradorfarmadon.compras.logica.coincideFechaHistorial(
            timestamps = fechas,
            filtro = "HOY",
            hoyInicioMs = hoy - 60_000,
            hoyFinMs = hoy + 60_000,
            semanaInicioMs = hoy - 7L * 24 * 60 * 60 * 1000,
            anioActual = 2000,
            mesActual = 0,
            anioSel = null,
            mesSel = null,
            zona = zona
        )
        assertFalse("Un pedido emitido hace 8 meses NO debe salir en Hoy", enHoy)
    }

    @Test
    fun `los conteos de filtros salen del mismo conjunto que la lista`() {
        val pedidos = listOf(
            PedidoCompra(id = "1", estado = "RECIBIDO"),
            PedidoCompra(id = "2", estado = "RECIBIDO"),
            PedidoCompra(id = "3", estado = "ENTREGA_PARCIAL"),
            PedidoCompra(id = "4", estado = "DESCONOCIDO")
        )
        val conteos = com.app.administradorfarmadon.compras.logica.conteosEstadoHistorial(pedidos)
        assertEquals(4, conteos["TODOS"])
        assertEquals(2, conteos["RECIBIDOS"])
        assertEquals(1, conteos["PARCIALES"])
        // Los badges cuadran con lo que se lista al elegir cada filtro
        assertEquals(pedidos.count { it.estado == "RECIBIDO" }, conteos["RECIBIDOS"])
    }
}
