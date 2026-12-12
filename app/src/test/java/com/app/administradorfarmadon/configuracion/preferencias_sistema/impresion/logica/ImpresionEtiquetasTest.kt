package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Verifica que el control de etiquetas impresas cuente solo lo que la
 * impresora aceptó, separado por presentación y sin inflar un fallo parcial.
 */
class ImpresionEtiquetasTest {

    private fun pedido(presentacionId: String) = ImpresionEtiquetas.Pedido(
        titulo = "Producto ($presentacionId)",
        codigo = "FMD-1",
        precioVenta = 1.0,
        presentacionId = presentacionId
    )

    @Test
    fun `trabajo completo suma todas las etiquetas por presentacion`() {
        val pedidos = listOf(
            pedido("caja"),
            pedido("caja"),
            pedido("blister")
        )

        val conteo = ImpresionEtiquetas.conteosEnviados(pedidos, pedidos.size)

        assertEquals(mapOf("caja" to 2, "blister" to 1), conteo)
    }

    @Test
    fun `fallo parcial solo suma las etiquetas que la impresora acepto`() {
        val pedidos = listOf(
            pedido("caja"),
            pedido("caja"),
            pedido("blister")
        )

        val conteo = ImpresionEtiquetas.conteosEnviados(pedidos, enviadas = 2)

        assertEquals(mapOf("caja" to 2), conteo)
    }

    @Test
    fun `sin etiquetas enviadas no suma nada`() {
        val pedidos = listOf(pedido("caja"))

        val conteo = ImpresionEtiquetas.conteosEnviados(pedidos, enviadas = 0)

        assertEquals(emptyMap<String, Int>(), conteo)
    }

    @Test
    fun `pedidos sin presentacion no entran al conteo`() {
        val pedidos = listOf(
            pedido("caja"),
            pedido("")
        )

        val conteo = ImpresionEtiquetas.conteosEnviados(pedidos, pedidos.size)

        assertEquals(mapOf("caja" to 1), conteo)
    }
}
