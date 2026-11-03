package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Marca de etiqueta: solo se quita el aviso impreso (ALTA etiqueta).
 *
 * Regla que protege: al marcar como impreso, la puerta canónica quita de los
 * pendientes únicamente los avisos que esta terminal vio impresos. Un aviso de
 * otra presentación —quizá creado por otra terminal en el medio— sobrevive
 * intacto. Con nada impreso (impresión manual) los avisos no se tocan.
 */
class EtiquetasImpresasAvisoPropioTest {

    private fun aviso(id: String, nombre: String, precio: Double): Map<String, Any?> =
        mapOf("presentacionId" to id, "nombre" to nombre, "precio" to precio, "cantidad" to 1)

    @Test
    fun `nada impreso no toca los avisos`() {
        val restantes = pendientesEtiquetaTrasImpresion(
            pendientesLista = listOf(aviso("p1", "Caja", 12.5)),
            simplePresentacionId = "p1",
            simplePrecio = 12.5,
            simpleDetalle = "Caja (S/ 12.50)",
            impresasIds = emptyList(),
            monedaSimbolo = "S/"
        )

        assertNull(restantes)
    }

    @Test
    fun `ids en blanco no tocan los avisos`() {
        val restantes = pendientesEtiquetaTrasImpresion(
            pendientesLista = listOf(aviso("p1", "Caja", 12.5)),
            simplePresentacionId = "p1",
            simplePrecio = 12.5,
            simpleDetalle = "Caja",
            impresasIds = listOf("  ", ""),
            monedaSimbolo = "S/"
        )

        assertNull(restantes)
    }

    @Test
    fun `quita solo el impreso y conserva el aviso ajeno`() {
        val restantes = pendientesEtiquetaTrasImpresion(
            pendientesLista = listOf(
                aviso("p1", "Caja", 12.5),
                aviso("p2", "Blíster", 2.0)
            ),
            simplePresentacionId = "p1",
            simplePrecio = 12.5,
            simpleDetalle = "viejo",
            impresasIds = listOf("p1"),
            monedaSimbolo = "S/"
        )

        assertNotNull(restantes)
        assertTrue(restantes!!.hayPendientes)
        assertEquals(1, restantes.lista.size)
        assertEquals("p2", restantes.lista.first()["presentacionId"])
        assertEquals("p2", restantes.presentacionId)
        assertEquals(2.0, restantes.precio, 0.001)
        assertTrue(restantes.detalle.contains("Blíster"))
        assertFalse(restantes.detalle.contains("Caja"))
    }

    @Test
    fun `todo impreso limpia pendientes`() {
        val restantes = pendientesEtiquetaTrasImpresion(
            pendientesLista = listOf(aviso("p1", "Caja", 12.5)),
            simplePresentacionId = "p1",
            simplePrecio = 12.5,
            simpleDetalle = "Caja (S/ 12.50)",
            impresasIds = listOf("p1"),
            monedaSimbolo = "S/"
        )

        assertNotNull(restantes)
        assertFalse(restantes!!.hayPendientes)
        assertTrue(restantes.lista.isEmpty())
        assertEquals("", restantes.detalle)
        assertEquals("", restantes.presentacionId)
        assertEquals(0.0, restantes.precio, 0.001)
    }

    @Test
    fun `aviso simple no impreso se conserva tal cual`() {
        val restantes = pendientesEtiquetaTrasImpresion(
            pendientesLista = null,
            simplePresentacionId = "p9",
            simplePrecio = 5.0,
            simpleDetalle = "Código actualizado a 123",
            impresasIds = listOf("p1"),
            monedaSimbolo = "S/"
        )

        assertNotNull(restantes)
        assertTrue(restantes!!.hayPendientes)
        assertEquals("p9", restantes.presentacionId)
        assertEquals(5.0, restantes.precio, 0.001)
        assertEquals("Código actualizado a 123", restantes.detalle)
    }

    @Test
    fun `aviso simple impreso se limpia`() {
        val restantes = pendientesEtiquetaTrasImpresion(
            pendientesLista = emptyList(),
            simplePresentacionId = "p1",
            simplePrecio = 12.5,
            simpleDetalle = "Caja",
            impresasIds = listOf("p1"),
            monedaSimbolo = "S/"
        )

        assertNotNull(restantes)
        assertFalse(restantes!!.hayPendientes)
        assertEquals("", restantes.presentacionId)
    }

    @Test
    fun `la comparacion es exacta y no por pedazo`() {
        val restantes = pendientesEtiquetaTrasImpresion(
            pendientesLista = listOf(aviso("p1-extra", "Caja grande", 20.0)),
            simplePresentacionId = "p1-extra",
            simplePrecio = 20.0,
            simpleDetalle = "viejo",
            impresasIds = listOf("p1"),
            monedaSimbolo = "S/"
        )

        assertNotNull(restantes)
        assertTrue(restantes!!.hayPendientes)
        assertEquals("p1-extra", restantes.lista.first()["presentacionId"])
    }

    @Test
    fun `el detalle reconstruido usa la moneda y dos decimales`() {
        val restantes = pendientesEtiquetaTrasImpresion(
            pendientesLista = listOf(
                aviso("p1", "Caja", 12.5),
                aviso("p2", "Blíster", 2.0)
            ),
            simplePresentacionId = "p1",
            simplePrecio = 12.5,
            simpleDetalle = "viejo",
            impresasIds = listOf("p2"),
            monedaSimbolo = "S/"
        )

        assertNotNull(restantes)
        assertEquals("Caja (S/ 12.50)", restantes!!.detalle)
    }
}
