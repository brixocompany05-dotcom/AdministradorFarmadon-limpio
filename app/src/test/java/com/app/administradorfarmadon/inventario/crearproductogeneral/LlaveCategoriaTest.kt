package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import org.junit.Assert.*
import org.junit.Test

/**
 * Llave de identidad de categoría: tildes, mayúsculas, espacios de sobra
 * y plural simple caen a la misma. Imposible duplicar por construcción.
 */
class LlaveCategoriaTest {

    @Test
    fun `tildes mayusculas y espacios caen a la misma llave`() {
        assertEquals("cremas", CatalogoEmpaques.llaveCategoria("Cremas"))
        assertEquals("cremas", CatalogoEmpaques.llaveCategoria("  CREMAS  "))
        assertEquals("cremas", CatalogoEmpaques.llaveCategoria("Crémas"))
        assertEquals("cremas", CatalogoEmpaques.llaveCategoria("  créMAS "))
    }

    @Test
    fun `singular y plural comparten candidatas`() {
        val dePlural = CatalogoEmpaques.llavesCandidatas("Cremas")
        assertTrue(dePlural.contains("cremas"))
        assertTrue(dePlural.contains("crema"))
        val deSingular = CatalogoEmpaques.llavesCandidatas("Crema")
        assertTrue(deSingular.contains("crema"))
        assertTrue(deSingular.contains("cremas"))
    }

    @Test
    fun `vacio no tiene candidatas`() {
        assertTrue(CatalogoEmpaques.llavesCandidatas("   ").isEmpty())
        assertEquals("", CatalogoEmpaques.llaveCategoria("   "))
    }

    @Test
    fun `nombres distintos no se mezclan`() {
        assertNotEquals(
            CatalogoEmpaques.llaveCategoria("Cremas"),
            CatalogoEmpaques.llaveCategoria("Jarabes")
        )
    }

    @Test
    fun `limpieza mantiene presentacion de 40`() {
        assertEquals("Antibióticos", CatalogoEmpaques.limpiarCategoria("  antibióticos  "))
        assertEquals(40, CatalogoEmpaques.limpiarCategoria("a".repeat(50)).length)
    }
}
