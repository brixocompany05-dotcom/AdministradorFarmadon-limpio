package com.app.administradorfarmadon.compartido.ui.texto

import org.junit.Assert.assertEquals
import org.junit.Test

class AutoAjusteTextoCampoTest {

    @Test
    fun `texto que cabe en el ancho conserva tamano base`() {
        val resultado = calcularTamanoTextoAjustadoSp(
            baseSp = 15f,
            minSp = 9.5f,
            anchoDisponiblePx = 200f,
            medirAnchoPx = { sp -> sp * 6f } // 90px <= 192px
        )
        assertEquals(15f, resultado, 0.001f)
    }

    @Test
    fun `texto largo en campo pequeno reduce al maximo tamano que cabe`() {
        val resultado = calcularTamanoTextoAjustadoSp(
            baseSp = 16f,
            minSp = 9.5f,
            anchoDisponiblePx = 128f, // anchoUtil = 120px
            medirAnchoPx = { sp -> sp * 10f } // 12.0sp -> 120px <= 120px
        )
        assertEquals(12f, resultado, 0.001f)
    }

    @Test
    fun `texto extremadamente largo respeta piso legible minimo`() {
        val resultado = calcularTamanoTextoAjustadoSp(
            baseSp = 14f,
            minSp = 9.5f,
            anchoDisponiblePx = 80f,
            medirAnchoPx = { sp -> sp * 20f } // incluso 9.5sp = 190px > 72px
        )
        assertEquals(9.5f, resultado, 0.001f)
    }

    @Test
    fun `sin ancho medido aun devuelve tamano base sin parpadeo`() {
        val resultado = calcularTamanoTextoAjustadoSp(
            baseSp = 13.5f,
            minSp = 9.5f,
            anchoDisponiblePx = 0f,
            medirAnchoPx = { 999f }
        )
        assertEquals(13.5f, resultado, 0.001f)
    }
}
