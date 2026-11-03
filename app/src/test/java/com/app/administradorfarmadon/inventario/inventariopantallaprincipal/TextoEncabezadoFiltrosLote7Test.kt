package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.textoConteoProductos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.textoEncabezadoFiltros
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Textos honestos del panel de filtros.
 *
 * Fija dos cosas que la persona de la farmacia nota de inmediato:
 * 1. El encabezado dice cuántos productos pasan el filtro sobre la MISMA base
 *    que cuenta la tabla (la sede completa, o lo cargado mientras la sede
 *    viaja) y nunca afirma una sede que todavía no conoce.
 * 2. Los conteos hablan como persona: "1 producto", nunca "1 productos".
 */
class TextoEncabezadoFiltrosLote7Test {

    @Test
    fun conSedeCompleta_diceFiltradosDeLaSede() {
        assertEquals("3 de 10 en tu sede", textoEncabezadoFiltros(3, 10, deTodaLaSede = true))
    }

    @Test
    fun sinFiltro_diceTodosLosDeLaSede() {
        assertEquals("10 de 10 en tu sede", textoEncabezadoFiltros(10, 10, deTodaLaSede = true))
    }

    @Test
    fun mientrasLaSedeViaja_avisaQueSonParciales() {
        assertEquals(
            "3 de 10 cargados por ahora",
            textoEncabezadoFiltros(3, 10, deTodaLaSede = false)
        )
        assertTrue(textoEncabezadoFiltros(0, 5, deTodaLaSede = false).contains("por ahora"))
    }

    @Test
    fun sinNadaCargado_noMienteConCeros() {
        assertEquals("Nada en tu sede todavía", textoEncabezadoFiltros(0, 0, deTodaLaSede = true))
        assertEquals("Cargando tu sede…", textoEncabezadoFiltros(0, 0, deTodaLaSede = false))
    }

    @Test
    fun conteoHablaComoPersona() {
        assertEquals("Ningún producto", textoConteoProductos(0))
        assertEquals("1 producto", textoConteoProductos(1))
        assertEquals("12 productos", textoConteoProductos(12))
    }
}
