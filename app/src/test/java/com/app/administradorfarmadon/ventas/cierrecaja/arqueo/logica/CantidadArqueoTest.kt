package com.app.administradorfarmadon.ventas.cierrecaja.arqueo.logica

import org.junit.Assert.assertEquals
import org.junit.Test

class CantidadArqueoTest {

    @Test
    fun `vacio vale cero`() {
        assertEquals(0, CalculadoraArqueoPos.parsearCantidadArqueo(""))
    }

    @Test
    fun `numero directo se coloca en un toque`() {
        assertEquals(15, CalculadoraArqueoPos.parsearCantidadArqueo("15"))
    }

    @Test
    fun `ceros de mas se ignoran`() {
        assertEquals(7, CalculadoraArqueoPos.parsearCantidadArqueo("007"))
    }

    @Test
    fun `solo digitos entram sin letras ni puntos`() {
        assertEquals(12, CalculadoraArqueoPos.parsearCantidadArqueo("a1.2"))
    }

    @Test
    fun `mas de cuatro digitos queda en tope`() {
        assertEquals(9999, CalculadoraArqueoPos.parsearCantidadArqueo("12345"))
    }
}
