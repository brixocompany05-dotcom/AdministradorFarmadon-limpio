package com.app.administradorfarmadon.compras.recepcion.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Asignación de códigos de barras en la Recepción de Pedidos.
 *
 * Reglas que la prueba deja fijadas:
 * - Un código que matchea un solo producto se asigna a ese producto y a nadie más.
 * - Un código que nadie tiene no se asigna a ningún lado por adivinanza.
 * - Actualizar un ítem jamás toca, reordena ni pisa los demás.
 */
class AsignacionCodigoBarrasRecepcionTest {

    private val codigosDelPedido = mapOf(
        "prod-1" to listOf("7751234", "FMD-001"),
        "prod-2" to listOf("7759999")
    )

    @Test
    fun `un codigo que matchea un solo producto devuelve ese producto`() {
        val productoId = AsignacionCodigoBarrasRecepcion.productoUnicoPorCodigo(
            codigosPorProducto = codigosDelPedido,
            codigo = "7751234"
        )

        assertEquals("prod-1", productoId)
    }

    @Test
    fun `un codigo ambiguo no devuelve ningun producto`() {
        val productoId = AsignacionCodigoBarrasRecepcion.productoUnicoPorCodigo(
            codigosPorProducto = mapOf(
                "prod-1" to listOf("7751234"),
                "prod-2" to listOf("7751234")
            ),
            codigo = "7751234"
        )

        assertNull(productoId)
    }

    @Test
    fun `un codigo que nadie tiene no devuelve ningun producto`() {
        val productoId = AsignacionCodigoBarrasRecepcion.productoUnicoPorCodigo(
            codigosPorProducto = codigosDelPedido,
            codigo = "0000000"
        )

        assertNull(productoId)
    }

    @Test
    fun `el codigo se normaliza antes de comparar`() {
        val productoId = AsignacionCodigoBarrasRecepcion.productoUnicoPorCodigo(
            codigosPorProducto = codigosDelPedido,
            codigo = " 7751234 "
        )

        assertEquals("prod-1", productoId)
    }

    @Test
    fun `asignar un codigo deja intactos los demas items`() {
        val previas = listOf(
            CodigoBarrasAsignado("prod-2", "LOTE-B", "7759999")
        )

        val resultado = AsignacionCodigoBarrasRecepcion.asignar(
            asignaciones = previas,
            productoId = "prod-1",
            loteNumero = "LOTE-A",
            codigo = " 7751234 "
        )

        assertEquals(2, resultado.size)
        assertEquals("7751234", AsignacionCodigoBarrasRecepcion.codigoDe(resultado, "prod-1"))
        assertEquals("7759999", AsignacionCodigoBarrasRecepcion.codigoDe(resultado, "prod-2"))
        assertEquals("LOTE-B", resultado.first { it.productoId == "prod-2" }.loteNumero)
    }

    @Test
    fun `reasignar un codigo de un producto no toca el codigo de otro`() {
        val previas = listOf(
            CodigoBarrasAsignado("prod-1", "LOTE-A", "1111111"),
            CodigoBarrasAsignado("prod-2", "LOTE-B", "7759999")
        )

        val resultado = AsignacionCodigoBarrasRecepcion.asignar(
            asignaciones = previas,
            productoId = "prod-1",
            loteNumero = "LOTE-A2",
            codigo = "2222222"
        )

        assertEquals(2, resultado.size)
        assertEquals("2222222", AsignacionCodigoBarrasRecepcion.codigoDe(resultado, "prod-1"))
        assertEquals("LOTE-A2", resultado.first { it.productoId == "prod-1" }.loteNumero)
        assertEquals("7759999", AsignacionCodigoBarrasRecepcion.codigoDe(resultado, "prod-2"))
    }

    @Test
    fun `quitar un codigo deja intactos los demas`() {
        val previas = listOf(
            CodigoBarrasAsignado("prod-1", "LOTE-A", "1111111"),
            CodigoBarrasAsignado("prod-2", "LOTE-B", "7759999")
        )

        val resultado = AsignacionCodigoBarrasRecepcion.quitar(previas, "prod-1")

        assertEquals(1, resultado.size)
        assertEquals("prod-2", resultado.first().productoId)
        assertNull(AsignacionCodigoBarrasRecepcion.codigoDe(resultado, "prod-1"))
    }

    @Test
    fun `un codigo vacio no se asigna`() {
        val previas = listOf(CodigoBarrasAsignado("prod-2", "LOTE-B", "7759999"))

        val resultado = AsignacionCodigoBarrasRecepcion.asignar(previas, "prod-1", "LOTE-A", "   ")

        assertTrue(resultado === previas)
    }
}
