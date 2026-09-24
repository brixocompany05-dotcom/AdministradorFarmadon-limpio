package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.*
import org.junit.Test

/**
 * Identidad real del producto: gemelos jamás, legítimos siempre.
 * Formatos escritos distinto son el mismo; dosis, envase o nombre
 * distinto son productos diferentes.
 */
class IdentidadProductoHelperTest {

    @Test
    fun `formatos escritos distinto son la misma identidad`() {
        val a = IdentidadProductoHelper.claveIdentidad("Coca-Cola 1.5L", "Botella", "1.5", "L")
        val b = IdentidadProductoHelper.claveIdentidad("coca cola 1,50 l", "botella", "1.50", "litro")
        assertEquals(a, b)
    }

    @Test
    fun `espacio entre numero y unidad no crea gemelos`() {
        val a = IdentidadProductoHelper.claveIdentidad("Paracetamol 500mg", "Caja", "500", "mg")
        val b = IdentidadProductoHelper.claveIdentidad("Paracetamol 500 mg", "Caja", "500", "mg")
        assertEquals(a, b)
    }

    @Test
    fun `dosis distinta NO es gemelo`() {
        assertNotEquals(
            IdentidadProductoHelper.claveIdentidad("Ibuprofeno 400mg", "Caja", "400", "mg"),
            IdentidadProductoHelper.claveIdentidad("Ibuprofeno 600mg", "Caja", "600", "mg")
        )
    }

    @Test
    fun `envase distinto NO es gemelo`() {
        assertNotEquals(
            IdentidadProductoHelper.claveIdentidad("Paracetamol 500mg", "Caja", "500", "mg"),
            IdentidadProductoHelper.claveIdentidad("Paracetamol 500mg", "Blíster", "500", "mg")
        )
    }

    @Test
    fun `marca distinta NO es gemelo`() {
        assertFalse(
            IdentidadProductoHelper.esMismoProducto(
                "Crema Nivea", "Pote", "100", "g",
                "Crema Pond's", "Pote", "100", "g"
            )
        )
    }

    @Test
    fun `typo en la primera palabra con misma presentacion SI es gemelo`() {
        assertTrue(
            IdentidadProductoHelper.esMismoProducto(
                "Amoxisilina 500mg", "Caja", "500", "mg",
                "Amoxicilina 500mg", "Caja", "500", "mg"
            )
        )
    }

    @Test
    fun `typo con dosis distinta NO es gemelo`() {
        assertFalse(
            IdentidadProductoHelper.esMismoProducto(
                "Amoxisilina 500mg", "Caja", "500", "mg",
                "Amoxicilina 600mg", "Caja", "600", "mg"
            )
        )
    }

    @Test
    fun `vitamina c y d no se confunden`() {
        assertFalse(
            IdentidadProductoHelper.esMismoProducto(
                "Vitamina C 500mg", "Caja", "500", "mg",
                "Vitamina D 500mg", "Caja", "500", "mg"
            )
        )
    }

    @Test
    fun `medida de respaldo sirve cuando faltan campos (productos viejos)`() {
        val a = IdentidadProductoHelper.claveIdentidad("Paracetamol", "Caja", "", "", "500 mg")
        val b = IdentidadProductoHelper.claveIdentidad("paracetamol", "caja", "500", "mg")
        assertEquals(a, b)
    }

    // ── Red difusa determinística (typos de 1 letra garantizados) ───

    @Test
    fun `claves difusas encuentran typo en la primera letra`() {
        val escritas = IdentidadProductoHelper.clavesFuzzy("Emoxicilina 500mg")
        val guardadas = IdentidadProductoHelper.clavesFuzzy("Amoxicilina 500mg")
        assertTrue(escritas.any { it in guardadas })
    }

    @Test
    fun `claves difusas encuentran typo en medio y al final`() {
        val base = IdentidadProductoHelper.clavesFuzzy("Amoxicilina")
        assertTrue(IdentidadProductoHelper.clavesFuzzy("Amoxocilina").any { it in base })
        assertTrue(IdentidadProductoHelper.clavesFuzzy("Amoxicilinx").any { it in base })
    }

    @Test
    fun `claves difusas encuentran typo de dos letras (aviso garantizado)`() {
        val escritas = IdentidadProductoHelper.clavesFuzzy("Amoxisilina 500mg")
        val guardadas = IdentidadProductoHelper.clavesFuzzy("Amoxicilona 500mg")
        assertTrue(escritas.any { it in guardadas })
    }

    @Test
    fun `un nombre enorme no deja sin red a las demas palabras`() {
        val nombreEnorme = "a".repeat(60) + " paracetamol"
        val claves = IdentidadProductoHelper.clavesFuzzy(nombreEnorme)
        assertTrue("La segunda palabra debe estar completa", claves.contains("paracetamol"))
        assertTrue("Su typo de 1 letra también debe estar", claves.contains("aracetamol"))
        assertTrue("El tope se respeta", claves.size <= 1200)
    }

    @Test
    fun `claves difusas no cruzan productos distintos`() {
        val amoxi = IdentidadProductoHelper.clavesFuzzy("Amoxicilina")
        val ibu = IdentidadProductoHelper.clavesFuzzy("Ibuprofeno")
        val comunes = amoxi.intersect(ibu.toSet())
        assertTrue(comunes.isEmpty())
    }

    @Test
    fun `claves difusas normalizan tildes y mayusculas`() {
        val a = IdentidadProductoHelper.clavesFuzzy("Amoxicilina 500mg")
        val b = IdentidadProductoHelper.clavesFuzzy("  AMOXICILINA  500 MG ")
        assertTrue(b.all { it in a })
    }

    // ── Clasificación única (bloqueo vs aviso vs libre) ─────────────

    @Test
    fun `clasifica igual cuando la clave canonica coincide`() {
        assertEquals(
            IdentidadProductoHelper.ClaseIdentidad.IGUAL,
            IdentidadProductoHelper.clasificar(
                "Paracetamol 500mg", "Caja", "500", "mg", "",
                "Paracetamol 500 mg", "Caja", "500", "mg", ""
            )
        )
    }

    @Test
    fun `clasifica typo leve con una letra de diferencia`() {
        assertEquals(
            IdentidadProductoHelper.ClaseIdentidad.TYPO_LEVE,
            IdentidadProductoHelper.clasificar(
                "Amoxisilina 500mg", "Caja", "500", "mg", "",
                "Amoxicilina 500mg", "Caja", "500", "mg", ""
            )
        )
    }

    @Test
    fun `solo la clave exacta bloquea`() {
        assertTrue(IdentidadProductoHelper.esBloqueante(IdentidadProductoHelper.ClaseIdentidad.IGUAL))
    }

    @Test
    fun `typo leve ya no bloquea y pregunta con la verdad a la vista`() {
        val clase = IdentidadProductoHelper.clasificar(
            "Amoxisilina 500mg", "Caja", "500", "mg", "",
            "Amoxicilina 500mg", "Caja", "500", "mg", ""
        )
        assertEquals(IdentidadProductoHelper.ClaseIdentidad.TYPO_LEVE, clase)
        assertFalse(IdentidadProductoHelper.esBloqueante(clase))
    }

    @Test
    fun `clasifica typo fuerte con dos letras de diferencia (aviso, no bloqueo)`() {
        val clase = IdentidadProductoHelper.clasificar(
            "Amoxisilina 500mg", "Caja", "500", "mg", "",
            "Amoxicilona 500mg", "Caja", "500", "mg", ""
        )
        assertEquals(IdentidadProductoHelper.ClaseIdentidad.TYPO_FUERTE, clase)
        assertFalse(IdentidadProductoHelper.esBloqueante(clase))
    }

    @Test
    fun `clasifica distinto cuando cambia la presentacion`() {
        assertEquals(
            IdentidadProductoHelper.ClaseIdentidad.DISTINTO,
            IdentidadProductoHelper.clasificar(
                "Coca Cola 500ml", "Botella", "500", "ml", "",
                "Coca Cola 1.5L", "Botella", "1.5", "L", ""
            )
        )
    }

    @Test
    fun `clasifica distinto cuando cambia el nombre`() {
        assertEquals(
            IdentidadProductoHelper.ClaseIdentidad.DISTINTO,
            IdentidadProductoHelper.clasificar(
                "Ibuprofeno 500mg", "Caja", "500", "mg", "",
                "Paracetamol 500mg", "Caja", "500", "mg", ""
            )
        )
    }

    @Test
    fun `mejor coincidencia prioriza el bloqueo sobre el aviso`() {
        val aviso = com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar(
            id = "a", nombre = "Amoxicilona 500mg", empaque = "Caja", contenido = "500", unidad = "mg"
        )
        val bloqueo = com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar(
            id = "b", nombre = "Amoxicilina 500 mg", empaque = "Caja", contenido = "500", unidad = "mg"
        )
        val mejor = IdentidadProductoHelper.mejorCoincidencia(
            nombre = "Amoxicilina 500mg", empaque = "Caja", contenido = "500", unidad = "mg", medida = "",
            candidatos = listOf(aviso, bloqueo)
        )
        assertEquals("b", mejor?.similar?.id)
        assertEquals(IdentidadProductoHelper.ClaseIdentidad.IGUAL, mejor?.clase)
    }

    // ── Presentación visible del mensaje de candado ─────────────────

    @Test
    fun `presentacion visible muestra envase y contenido guardados`() {
        val similar = com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar(
            id = "p1", nombre = "Coca Cola 1.5L", empaque = "Botella", contenido = "1.5", unidad = "L"
        )
        assertEquals("Botella · 1.5 L", similar.presentacionVisible())
    }

    @Test
    fun `presentacion visible usa medida de respaldo en productos viejos`() {
        val similar = com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar(
            id = "p2", nombre = "Paracetamol", empaque = "", contenido = "", unidad = "", medida = "500 mg"
        )
        assertEquals("500 mg", similar.presentacionVisible())
    }

    @Test
    fun `mensaje de candado muestra nombre y presentacion tal como existe`() {
        val similar = com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar(
            id = "p3", nombre = "Amoxicilina 500mg", empaque = "Caja", contenido = "500", unidad = "mg"
        )
        val mensaje = IdentidadProductoHelper.gemeloMensaje(similar)
        assertTrue(mensaje.contains("Amoxicilina 500mg"))
        assertTrue(mensaje.contains("Caja · 500 mg"))
    }
}
