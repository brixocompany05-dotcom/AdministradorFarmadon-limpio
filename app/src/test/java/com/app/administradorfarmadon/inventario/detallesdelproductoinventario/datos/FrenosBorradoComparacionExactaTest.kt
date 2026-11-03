package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Frenos de borrado con comparación exacta (crítica 4).
 *
 * Regla que protege: los frenos de borrado (pedidos, carrito, ventas
 * suspendidas) usan una sola dueña pura que vale igual en el aviso temprano y
 * en la verdad final dentro del candado. El carrito compara con igualdad
 * exacta: un código que apenas contiene al id como pedazo jamás frena un
 * borrado sano.
 */
class FrenosBorradoComparacionExactaTest {

    @Test
    fun `pedido con saldo pendiente frena el borrado`() {
        val items = listOf(
            mapOf("productoId" to "p1", "cantidad" to 5, "cantidadRecibida" to 2)
        )

        assertTrue(pedidoPendienteFrenaBorrado(items, "p1"))
    }

    @Test
    fun `pedido completo no frena el borrado`() {
        val items = listOf(
            mapOf("productoId" to "p1", "cantidad" to 5, "cantidadRecibida" to 5)
        )

        assertFalse(pedidoPendienteFrenaBorrado(items, "p1"))
    }

    @Test
    fun `pedido de otro producto no frena el borrado`() {
        val items = listOf(
            mapOf("productoId" to "otro", "cantidad" to 5, "cantidadRecibida" to 0)
        )

        assertFalse(pedidoPendienteFrenaBorrado(items, "p1"))
    }

    @Test
    fun `pedido sin renglones no frena el borrado`() {
        assertFalse(pedidoPendienteFrenaBorrado(null, "p1"))
        assertFalse(pedidoPendienteFrenaBorrado(emptyList(), "p1"))
        assertFalse(
            pedidoPendienteFrenaBorrado(
                listOf(mapOf("productoId" to "p1", "cantidad" to 5)),
                "  "
            )
        )
    }

    @Test
    fun `venta suspendida con el producto frena el borrado`() {
        val items = listOf(mapOf("productoId" to "p1"))

        assertTrue(ventaSuspendidaFrenaBorrado(items, "p1"))
    }

    @Test
    fun `venta suspendida sin el producto no frena el borrado`() {
        val items = listOf(mapOf("productoId" to "otro"))

        assertFalse(ventaSuspendidaFrenaBorrado(items, "p1"))
        assertFalse(ventaSuspendidaFrenaBorrado(null, "p1"))
        assertFalse(ventaSuspendidaFrenaBorrado(emptyList(), "p1"))
    }

    @Test
    fun `carrito con la clave exacta frena el borrado`() {
        val datos = mapOf("items" to mapOf("p1" to mapOf("cantidad" to 2)))

        assertTrue(carritoContieneProductoExacto(datos, "p1"))
    }

    @Test
    fun `carrito no frena cuando el id es apenas un pedazo de otra clave`() {
        // Regresión F5: antes el toString().contains() frenaba aquí.
        val datos = mapOf("items" to mapOf("p1-extra" to mapOf("cantidad" to 2)))

        assertFalse(carritoContieneProductoExacto(datos, "p1"))
    }

    @Test
    fun `carrito no frena cuando el id es apenas un pedazo de otro texto`() {
        val datos = mapOf(
            "items" to mapOf("otro" to mapOf("cantidad" to 2)),
            "nota" to "reponer ref-p1 pronto"
        )

        assertFalse(carritoContieneProductoExacto(datos, "p1"))
    }

    @Test
    fun `carrito frena con valor exacto aunque no este en items`() {
        val datos = mapOf(
            "items" to mapOf("otro" to mapOf("cantidad" to 2)),
            "ultimoProducto" to "p1"
        )

        assertTrue(carritoContieneProductoExacto(datos, "p1"))
    }

    @Test
    fun `carrito frena con productoId exacto en mapa anidado`() {
        val datos = mapOf(
            "items" to mapOf("otro" to mapOf("cantidad" to 2)),
            "pendientes" to listOf(mapOf("productoId" to "p1", "cantidad" to 1))
        )

        assertTrue(carritoContieneProductoExacto(datos, "p1"))
    }

    @Test
    fun `carrito sin datos no frena el borrado`() {
        assertFalse(carritoContieneProductoExacto(null, "p1"))
        assertFalse(carritoContieneProductoExacto(emptyMap(), "p1"))
        assertFalse(carritoContieneProductoExacto(mapOf("items" to mapOf("p1" to 1)), "  "))
    }

    @Test
    fun `valor exacto distingue igualdad de parecido`() {
        assertTrue(valorEsProductoExacto("p1", "p1"))
        assertFalse(valorEsProductoExacto("p1-extra", "p1"))
        assertFalse(valorEsProductoExacto(123, "p1"))
        assertFalse(valorEsProductoExacto(null, "p1"))
        assertTrue(valorEsProductoExacto(mapOf("productoId" to "p1"), "p1"))
        assertTrue(valorEsProductoExacto(listOf(listOf("p1")), "p1"))
    }
}
