package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.PresentacionSugeridaIa
import org.junit.Assert.*
import org.junit.Test

/**
 * Filtro anti-invento de presentaciones: solo deja pasar lo coherente
 * (envase y unidad del catálogo, que combinan, cantidad mayor a cero),
 * quita repetidas y corta en el máximo.
 */
class FiltroSugerenciaPresentacionTest {

    @Test
    fun `coherentes pasan y se normalizan`() {
        val res = FiltroSugerenciaPresentacion.filtrar(
            listOf(PresentacionSugeridaIa("botella", "1,5", "litros"))
        )
        assertEquals(1, res.size)
        assertEquals("Botella", res[0].empaque)
        assertEquals("1.5", res[0].cantidadContenido)
        assertEquals("L", res[0].unidadMedida)
    }

    @Test
    fun `incoherentes no pasan`() {
        val res = FiltroSugerenciaPresentacion.filtrar(
            listOf(
                PresentacionSugeridaIa("Xyz", "600", "ml"),
                PresentacionSugeridaIa("Botella", "600", "zzz"),
                PresentacionSugeridaIa("Botella", "0", "ml"),
                PresentacionSugeridaIa("Botella", "", "ml"),
                PresentacionSugeridaIa("Botella", "mucho", "ml")
            )
        )
        assertTrue(res.isEmpty())
    }

    @Test
    fun `envase y unidad que no combinan no pasan`() {
        val res = FiltroSugerenciaPresentacion.filtrar(
            listOf(PresentacionSugeridaIa("Botella", "100", "Tab"))
        )
        assertTrue(res.isEmpty())
    }

    @Test
    fun `combinacion que el formulario no puede sostener no se ofrece`() {
        // "Frasco" pertenece a la familia de líquidos (ml, L, Got): con "Und"
        // la pareja no sostiene una presentación y el formulario la rechaza.
        // Por eso la ayuda no debe ofrecerla.
        val res = FiltroSugerenciaPresentacion.filtrar(
            listOf(PresentacionSugeridaIa("Frasco", "10", "Und"))
        )
        assertTrue(res.isEmpty())
    }

    @Test
    fun `combinacion del catalogo que si se sostiene se ofrece`() {
        // "Bolsa" con "Und" sí es una presentación válida del catálogo
        // (Insumos / Conteo Unitario): la ayuda la ofrece sin miedo.
        val res = FiltroSugerenciaPresentacion.filtrar(
            listOf(PresentacionSugeridaIa("Bolsa", "50", "Und"))
        )
        assertEquals(1, res.size)
        assertEquals("Bolsa", res[0].empaque)
        assertEquals("Und", res[0].unidadMedida)
    }

    @Test
    fun `repetidas salen una sola vez y se corta en el maximo`() {
        val res = FiltroSugerenciaPresentacion.filtrar(
            listOf(
                PresentacionSugeridaIa("Botella", "600", "ml"),
                PresentacionSugeridaIa("botella", "600", "ML"),
                PresentacionSugeridaIa("Caja", "100", "Tab"),
                PresentacionSugeridaIa("Blíster", "10", "Tab"),
                PresentacionSugeridaIa("Sobre", "5", "Sob")
            )
        )
        assertEquals(FiltroSugerenciaPresentacion.MAX_SUGERENCIAS, res.size)
        assertEquals("Botella · 600 ml", res[0].textoVisible())
    }
}
