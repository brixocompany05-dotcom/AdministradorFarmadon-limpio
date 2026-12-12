package com.app.administradorfarmadon.compras.recepcion.logica

import com.app.administradorfarmadon.compras.datos.PedidoCompra
import com.app.administradorfarmadon.compras.logica.ItemPedidoCompra
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado.ResultadoEscaneoRecepcion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Recepción de Pedidos: qué pasa con un código escaneado.
 *
 * CASO A: el código coincide de forma inequívoca con un producto del pedido y
 * se asigna SOLO a ese ítem (actualización inmutable por id).
 *
 * CASO B: el código no coincide con nada; no se sobrescribe ningún ítem y se
 * pide elegir a qué producto y a qué lote se asigna.
 */
class RecepcionEscaneoCodigoBarrasTest {

    private fun pedidoConDosItems(codigoPrimero: String = "7750001", codigoSegundo: String = "7750002") =
        PedidoCompra(
            id = "pedido-1",
            proveedorId = "prov-1",
            items = listOf(
                ItemPedidoCompra(
                    productoId = "prod-1",
                    productoNombre = "Paracetamol 500mg",
                    presentacion = "Caja x 100",
                    codigo = codigoPrimero,
                    cantidad = 10,
                    precioCompra = 25.0
                ),
                ItemPedidoCompra(
                    productoId = "prod-2",
                    productoNombre = "Amoxicilina 500mg",
                    presentacion = "Caja x 100",
                    codigo = codigoSegundo,
                    cantidad = 6,
                    precioCompra = 30.0
                )
            )
        )

    @Test
    fun `caso A el codigo se asigna solo al item que coincide`() {
        val estado = RecepcionMercaderiaEstado(pedido = pedidoConDosItems())

        val resultado = estado.procesarCodigoEscaneado("7750001")

        assertTrue(
            "El escaneo debe resolverse como código asignado",
            resultado is ResultadoEscaneoRecepcion.CodigoAsignado
        )
        assertEquals("7750001", estado.codigoBarrasAsignadoDe("prod-1"))
        assertEquals("", estado.codigoBarrasAsignadoDe("prod-2"))
        assertEquals(listOf("prod-1"), estado.codigosAsignados.map { it.productoId })
    }

    @Test
    fun `caso A los demas items quedan intactos`() {
        val estado = RecepcionMercaderiaEstado(pedido = pedidoConDosItems())
        estado.items[1].cantidadRecibir = "2"
        estado.items[1].loteNumero = "LOTE-2"
        estado.items[1].costoUnitario = "30.00"

        estado.procesarCodigoEscaneado("7750001")

        assertEquals("2", estado.items[1].cantidadRecibir)
        assertEquals("LOTE-2", estado.items[1].loteNumero)
        assertEquals("30.00", estado.items[1].costoUnitario)
        assertEquals("", estado.items[1].codigoBarrasAsignado)
        assertEquals(
            "La lista de ítems no se reordena",
            listOf("prod-1", "prod-2"),
            estado.items.map { it.productoId }
        )
    }

    @Test
    fun `caso B un codigo sin coincidencia no sobrescribe ningun item`() {
        val estado = RecepcionMercaderiaEstado(pedido = pedidoConDosItems())
        estado.items[0].cantidadRecibir = "3"
        estado.items[1].cantidadRecibir = "1"

        val resultado = estado.procesarCodigoEscaneado("LOTE-NUEVO-9")

        assertTrue(
            "Sin coincidencia se debe pedir producto y lote",
            resultado is ResultadoEscaneoRecepcion.RequiereElegirProductoParaCodigo
        )
        assertEquals("3", estado.items[0].cantidadRecibir)
        assertEquals("1", estado.items[1].cantidadRecibir)
        assertEquals("", estado.items[0].loteNumero)
        assertEquals("", estado.items[1].loteNumero)
        assertTrue("No debe quedar ningún código asignado", estado.codigosAsignados.isEmpty())
    }

    @Test
    fun `un codigo ambiguo no se asigna a ciegas`() {
        val estado = RecepcionMercaderiaEstado(
            pedido = pedidoConDosItems(codigoPrimero = "7750001", codigoSegundo = "7750001")
        )

        val resultado = estado.procesarCodigoEscaneado("7750001")

        assertTrue(
            "Con dos ítems del mismo código se debe preguntar",
            resultado is ResultadoEscaneoRecepcion.RequiereElegirProductoParaCodigo
        )
        assertTrue(estado.codigosAsignados.isEmpty())
        assertEquals("", estado.items[0].cantidadRecibir)
        assertEquals("", estado.items[1].cantidadRecibir)
    }

    @Test
    fun `la eleccion manual asigna el codigo solo al item y al lote elegidos`() {
        val estado = RecepcionMercaderiaEstado(pedido = pedidoConDosItems())
        estado.items[0].cantidadRecibir = "4"
        estado.items[0].costoUnitario = "25.00"

        val asignado = estado.asignarCodigoBarrasConLote("prod-2", "LOTE-99", "LOTE-NUEVO-9")

        assertTrue(asignado)
        assertEquals("LOTE-NUEVO-9", estado.codigoBarrasAsignadoDe("prod-2"))
        assertEquals("", estado.codigoBarrasAsignadoDe("prod-1"))
        assertEquals("LOTE-99", estado.items[1].loteNumero)
        assertEquals("LOTE-99", estado.codigosAsignados.first().loteNumero)
        assertEquals("4", estado.items[0].cantidadRecibir)
        assertEquals("", estado.items[0].loteNumero)
        assertEquals("", estado.items[0].codigoBarrasAsignado)
    }

    @Test
    fun `el codigo asignado viaja al acta de recepcion`() {
        val estado = RecepcionMercaderiaEstado(pedido = pedidoConDosItems())
        estado.asignarCodigoBarrasConLote("prod-1", "LOTE-11", "7750001")
        estado.items[0].cantidadRecibir = "2"
        estado.items[0].vencimiento = "12/2028"
        estado.items[0].costoUnitario = "25.00"

        val items = estado.construirItemsAAsentar()

        assertNotNull("El acta debe construirse", items)
        assertEquals(
            "7750001",
            items!!.first { it.productoId == "prod-1" }.codigoBarras
        )
    }
}
