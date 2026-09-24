package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import org.junit.Assert.*
import org.junit.Test

/**
 * Freno anti-basura al crear categoría y utilidades de comparación.
 * Lo válido pasa; lo sospechoso se frena nombrando la existente.
 */
class ReglaCategoriaNuevaTest {

    private val diccionario = listOf(
        CategoriaProducto(id = "cremas", nombre = "Cremas"),
        CategoriaProducto(id = "antibioticos", nombre = "Antibióticos")
    )

    @Test
    fun `typo a 1-2 letras se frena con la sospechosa`() {
        assertEquals("Cremas", ReglaCategoriaNueva.cercanaA("Cremoz", diccionario)?.nombre)
    }

    @Test
    fun `la que se une sola no avisa`() {
        assertNull(ReglaCategoriaNueva.cercanaA("crema", diccionario))
        assertNull(ReglaCategoriaNueva.cercanaA("CREMAS", diccionario))
        assertNull(ReglaCategoriaNueva.cercanaA("Crémas", diccionario))
    }

    @Test
    fun `genuinamente nueva pasa`() {
        assertNull(ReglaCategoriaNueva.cercanaA("Caseros", diccionario))
        assertNull(ReglaCategoriaNueva.cercanaA("Xyz", diccionario))
    }

    @Test
    fun `corta no frena`() {
        assertNull(ReglaCategoriaNueva.cercanaA("Sol", diccionario))
    }

    @Test
    fun `distancia clasica`() {
        assertEquals(0, IdentidadProductoHelper.distancia("crema", "crema"))
        assertEquals(1, IdentidadProductoHelper.distancia("crema", "cremas"))
        assertEquals(2, IdentidadProductoHelper.distancia("cremoz", "cremas"))
    }
}
