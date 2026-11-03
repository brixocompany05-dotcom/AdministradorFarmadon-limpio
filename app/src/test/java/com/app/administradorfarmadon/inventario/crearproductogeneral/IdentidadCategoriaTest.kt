package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadCategoria
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadCategoria.Resolucion
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Identidad de categorías: una sola responsabilidad.
 *
 * La misma se une (sin preguntar), la parecida se pregunta y la nueva nace.
 * Todo puro: no toca Firebase ni la pantalla.
 */
class IdentidadCategoriaTest {

    private val cremas = listOf(
        CategoriaProducto(id = "cremas", nombre = "Cremas"),
        CategoriaProducto(id = "antibioticos", nombre = "Antibióticos")
    )

    private val reales = listOf(
        CategoriaProducto(id = "crema-dental", nombre = "Crema Dental"),
        CategoriaProducto(id = "cuidado-personal", nombre = "Cuidado Personal"),
        CategoriaProducto(id = "ortopedia", nombre = "Ortopedia"),
        CategoriaProducto(id = "pies", nombre = "Pies")
    )

    @Test
    fun `tildes mayusculas signos y espacios caen a la misma clave`() {
        assertEquals("crema-dental", IdentidadCategoria.clave("Crémas   Dental!"))
        assertEquals("crema-dental", IdentidadCategoria.clave("CREMA DENTAL"))
    }

    @Test
    fun `plural en cada palabra no crea categorias distintas`() {
        assertEquals(
            IdentidadCategoria.clave("Crema Dental"),
            IdentidadCategoria.clave("Cremas Dentales")
        )
        assertEquals(
            IdentidadCategoria.clave("Cuidado Personal"),
            IdentidadCategoria.clave("Cuidados Personales")
        )
    }

    @Test
    fun `palabras sin peso no cambian la identidad`() {
        assertEquals(
            IdentidadCategoria.clave("Cuidado de la Piel"),
            IdentidadCategoria.clave("Cuidado Piel")
        )
    }

    @Test
    fun `palabras que no son plural se respetan`() {
        assertEquals("dosis", IdentidadCategoria.clave("Dosis"))
        assertEquals("caries", IdentidadCategoria.clave("Caries"))
        assertEquals("virus", IdentidadCategoria.clave("Virus"))
    }

    @Test
    fun `el separador no cambia la identidad`() {
        assertTrue(
            IdentidadCategoria.esLaMismaClave(
                IdentidadCategoria.clave("Anti inflamatorio"),
                IdentidadCategoria.clave("Antiinflamatorio")
            )
        )
        assertFalse(
            IdentidadCategoria.esLaMismaClave(
                IdentidadCategoria.clave("Crema dental"),
                IdentidadCategoria.clave("Crema facial")
            )
        )
    }

    @Test
    fun `la misma categoria se une sin preguntar`() {
        assertEquals("Crema Dental", existente("Cremas Dentales", reales))
        assertEquals("Cuidado Personal", existente("Cuidados Personales", reales))
        assertEquals("Cremas", existente("crema", cremas))
        assertEquals("Cremas", existente("Crémas", cremas))
    }

    @Test
    fun `typo de una letra se pregunta`() {
        assertNull(existente("Ortopédica", reales))
        assertEquals("Ortopedia", parecida("Ortopédica", reales))
    }

    @Test
    fun `categoria corta parecida no se mezcla`() {
        assertNull(existente("Piel", reales))
        assertEquals("Pies", parecida("Piel", reales))
    }

    @Test
    fun `genuinamente nueva no se une ni se pregunta`() {
        assertTrue(IdentidadCategoria.resolver("Caseros", cremas) is Resolucion.Nueva)
        assertTrue(IdentidadCategoria.resolver("Xyz", cremas) is Resolucion.Nueva)
        assertTrue(IdentidadCategoria.resolver("Sol", cremas) is Resolucion.Nueva)
        assertTrue(IdentidadCategoria.resolver("", cremas) is Resolucion.Nueva)
    }

    @Test
    fun `la cercana no compite con el nombre exacto`() {
        assertEquals("Cremas", existente("Cremas", cremas))
        assertNull(parecida("Cremas", cremas))
    }

    @Test
    fun `typo a dos letras se frena con la sospechosa`() {
        assertEquals("Cremas", parecida("Cremoz", cremas))
    }

    @Test
    fun `transposicion cuenta como un solo error`() {
        assertEquals(1, IdentidadProductoHelper.distanciaDamerau("crema", "cerma"))
        assertEquals(2, IdentidadProductoHelper.distancia("crema", "cerma"))
    }

    private fun existente(nombre: String, diccionario: List<CategoriaProducto>): String? =
        (IdentidadCategoria.resolver(nombre, diccionario) as? Resolucion.Existente)?.categoria?.nombre

    private fun parecida(nombre: String, diccionario: List<CategoriaProducto>): String? =
        (IdentidadCategoria.resolver(nombre, diccionario) as? Resolucion.Parecida)?.categoria?.nombre
}
