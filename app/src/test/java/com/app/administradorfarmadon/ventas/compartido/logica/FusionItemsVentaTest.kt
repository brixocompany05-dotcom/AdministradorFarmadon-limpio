package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class FusionItemsVentaTest {

    @Test
    fun `conserva campos desconocidos o futuros del mapa crudo y actualiza cantidadDevuelta`() {
        val rawItem = mapOf<String, Any>(
            "productoId" to "p1",
            "presentacionId" to "pr1",
            "cantidadDevuelta" to 0,
            "campoFuturoInventado" to "valor_futuro_importante",
            "unidadesPorPresentacion" to 0.5
        )
        val itemActualizado = ItemVenta(
            productoId = "p1",
            presentacionId = "pr1",
            cantidadDevuelta = 2
        )

        val resultado = FusionItemsVenta.actualizarCantidadDevuelta(
            listOf(rawItem),
            listOf(itemActualizado)
        )

        assertEquals(1, resultado.size)
        val f = resultado[0]
        assertEquals(2, f["cantidadDevuelta"])
        assertEquals("valor_futuro_importante", f["campoFuturoInventado"])
        assertEquals(0.5, f["unidadesPorPresentacion"])
    }

    @Test
    fun `conserva unidadesPorPresentacion existente sin borrarlo`() {
        val rawItem = mapOf<String, Any>(
            "productoId" to "p1",
            "presentacionId" to "pr1",
            "cantidad" to 5,
            "cantidadDevuelta" to 0,
            "unidadesPorPresentacion" to 0.25
        )
        val itemActualizado = ItemVenta(
            productoId = "p1",
            presentacionId = "pr1",
            cantidad = 5,
            cantidadDevuelta = 1,
            unidadesPorPresentacion = 0.25
        )

        val resultado = FusionItemsVenta.actualizarCantidadDevuelta(
            listOf(rawItem),
            listOf(itemActualizado)
        )

        assertEquals(1, resultado.size)
        assertEquals(0.25, resultado[0]["unidadesPorPresentacion"])
        assertEquals(1, resultado[0]["cantidadDevuelta"])
    }

    @Test
    fun `sin rawItems proyecta todos los campos del modelo`() {
        val itemActualizado = ItemVenta(
            productoId = "p1",
            nombreProducto = "Paracetamol",
            presentacionId = "pr1",
            presentacionNombre = "Caja",
            cantidad = 2,
            precioUnitario = 10.0,
            subtotal = 20.0,
            cantidadDevuelta = 1,
            unidadesPorPresentacion = 1.0
        )

        val resultado = FusionItemsVenta.actualizarCantidadDevuelta(
            null,
            listOf(itemActualizado)
        )

        assertEquals(1, resultado.size)
        val f = resultado[0]
        assertEquals("p1", f["productoId"])
        assertEquals("pr1", f["presentacionId"])
        assertEquals(1, f["cantidadDevuelta"])
        assertEquals(1.0, f["unidadesPorPresentacion"])
        assertNotNull(f["lotesConsumidos"])
    }

    @Test
    fun `no pierde items no devueltos`() {
        val rawItem1 = mapOf<String, Any>(
            "productoId" to "p1",
            "presentacionId" to "pr1",
            "cantidadDevuelta" to 0
        )
        val rawItem2 = mapOf<String, Any>(
            "productoId" to "p2",
            "presentacionId" to "pr2",
            "cantidadDevuelta" to 0
        )

        val item1Actualizado = ItemVenta(productoId = "p1", presentacionId = "pr1", cantidadDevuelta = 1)
        val item2SinCambio = ItemVenta(productoId = "p2", presentacionId = "pr2", cantidadDevuelta = 0)

        val resultado = FusionItemsVenta.actualizarCantidadDevuelta(
            listOf(rawItem1, rawItem2),
            listOf(item1Actualizado, item2SinCambio)
        )

        assertEquals(2, resultado.size)
        assertEquals(1, resultado[0]["cantidadDevuelta"])
        assertEquals(0, resultado[1]["cantidadDevuelta"])
    }
}
