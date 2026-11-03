package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Piezas de paginación del historial bajo demanda (§6.2).
 * Puras, sin Firestore: ningún dato toca Firestore real (R11).
 */
class PaginacionHistorialTest {

    private fun pedido(id: String, fechaMs: Long) = PedidoCompra(id = id, fechaEmisionMs = fechaMs)

    @Test
    fun `centinela recorta y avisa cuando llega mas del limite`() {
        val lista = (1..51).map { pedido("p$it", it.toLong()) }
        val (visibles, hayMas) = aplicarCentinela(lista, 50)
        assertEquals(50, visibles.size)
        assertTrue(hayMas)
    }

    @Test
    fun `centinela no avisa con exactamente el limite`() {
        val lista = (1..50).map { pedido("p$it", it.toLong()) }
        val (visibles, hayMas) = aplicarCentinela(lista, 50)
        assertEquals(50, visibles.size)
        assertFalse(hayMas)
    }

    @Test
    fun `centinela con limite 0 devuelve vacio`() {
        val (visibles, hayMas) = aplicarCentinela(listOf(pedido("p1", 1L)), 0)
        assertTrue(visibles.isEmpty())
        assertFalse(hayMas)
    }

    @Test
    fun `cursor se crea con fecha y ids del borde`() {
        val cursor = CursorPedidos(fechaMs = 100L, idsVistosEnBorde = setOf("a", "b"))
        assertEquals(100L, cursor.fechaMs)
        assertEquals(setOf("a", "b"), cursor.idsVistosEnBorde)
    }

    @Test
    fun `avanzarCursor con pagina vacia devuelve null`() {
        val cursor = CursorPedidos(fechaMs = 100L, idsVistosEnBorde = setOf("a"))
        assertNull(avanzarCursor(cursor, emptyList()))
    }

    @Test
    fun `avanzarCursor acumula ids cuando el borde no cambia`() {
        val cursor = CursorPedidos(fechaMs = 100L, idsVistosEnBorde = setOf("a"))
        val pagina = listOf(pedido("b", 100L), pedido("c", 90L))
        val siguiente = avanzarCursor(cursor, pagina)
        // El borde de la página nueva es 90 (último), distinto de 100: reemplaza.
        assertEquals(90L, siguiente!!.fechaMs)
        assertEquals(setOf("c"), siguiente.idsVistosEnBorde)
    }

    @Test
    fun `avanzarCursor suma ids con empate en el mismo borde`() {
        val cursor = CursorPedidos(fechaMs = 100L, idsVistosEnBorde = setOf("a"))
        val pagina = listOf(pedido("b", 100L), pedido("c", 100L))
        val siguiente = avanzarCursor(cursor, pagina)
        assertEquals(100L, siguiente!!.fechaMs)
        assertEquals(setOf("a", "b", "c"), siguiente.idsVistosEnBorde)
    }

    @Test
    fun `avanzarCursor reemplaza con fecha nueva`() {
        val cursor = CursorPedidos(fechaMs = 200L, idsVistosEnBorde = setOf("x"))
        val pagina = listOf(pedido("y", 150L))
        val siguiente = avanzarCursor(cursor, pagina)
        assertEquals(150L, siguiente!!.fechaMs)
        assertEquals(setOf("y"), siguiente.idsVistosEnBorde)
    }

    @Test
    fun `ordenDeterminista desempata por id`() {
        val lista = listOf(pedido("b", 100L), pedido("a", 100L), pedido("c", 200L))
        val ordenada = ordenDeterminista(lista)
        assertEquals(listOf("c", "a", "b"), ordenada.map { it.id })
    }
}
