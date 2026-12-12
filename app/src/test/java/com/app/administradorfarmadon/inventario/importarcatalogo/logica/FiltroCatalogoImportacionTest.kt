package com.app.administradorfarmadon.inventario.importarcatalogo.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Búsqueda y filtro de la lista importable, sin Firebase ni Compose. */
class FiltroCatalogoImportacionTest {

    private fun item(
        id: String,
        nombre: String,
        categoria: String,
        codigo: String = "",
        laboratorio: String = ""
    ) = ProductoImportacionPreview(
        origenId = id,
        nombre = nombre,
        presentacion = "Caja x 10 Tab",
        categoria = categoria,
        codigo = codigo,
        laboratorio = laboratorio,
        precioVenta = 10.0,
        estado = EstadoProductoImportacion.NUEVO
    )

    private val items = listOf(
        item("1", "Paracetamol 500 mg", "Analgésicos", "111", "Genfar"),
        item("2", "Amoxicilina 500 mg", "Antibióticos", "222", "Genfar"),
        item("3", "Alcohol 70", "Insumos", "333", "Brixo")
    )

    @Test
    fun `busca por nombre sin importar tildes ni mayusculas`() {
        val resultado = FiltroCatalogoImportacion.filtrar(items, "ANALGESICOS", null)
        assertEquals(listOf("1"), resultado.map { it.origenId })
    }

    @Test
    fun `busca por codigo y laboratorio`() {
        assertEquals(
            listOf("2"),
            FiltroCatalogoImportacion.filtrar(items, "222", null).map { it.origenId }
        )
        assertEquals(
            listOf("3"),
            FiltroCatalogoImportacion.filtrar(items, "brixo", null).map { it.origenId }
        )
    }

    @Test
    fun `filtra por categoria y conserva el orden`() {
        val resultado = FiltroCatalogoImportacion.filtrar(items, "", "Antibióticos")
        assertEquals(listOf("2"), resultado.map { it.origenId })
    }

    @Test
    fun `categorias salen sin repetir y ordenadas`() {
        val categorias = FiltroCatalogoImportacion.categorias(items)
        assertEquals(listOf("Analgésicos", "Antibióticos", "Insumos"), categorias)
    }

    @Test
    fun `sin coincidencias devuelve lista vacia`() {
        assertTrue(FiltroCatalogoImportacion.filtrar(items, "no existe", null).isEmpty())
    }
}
