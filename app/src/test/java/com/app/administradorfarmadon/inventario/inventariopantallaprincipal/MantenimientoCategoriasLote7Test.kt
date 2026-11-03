package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.avisoFalloDiccionario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.textoConteoCategoria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Conteos de categorías con fallo visible y aviso humano (lote 7).
 *
 * Fija que el fallo de conteo se diga abiertamente ("No se pudo contar") en
 * vez de quedar en puntos para siempre, y que la falla de carga hable en
 * lenguaje de persona, sin texto crudo en inglés.
 */
class MantenimientoCategoriasLote7Test {

    @Test
    fun fallo_diceNoSePudoContar() {
        assertEquals("No se pudo contar", textoConteoCategoria(conteo = null, fallo = true))
    }

    @Test
    fun fallo_mandaAunqueHayaNumeroViejo() {
        assertEquals("No se pudo contar", textoConteoCategoria(conteo = 5, fallo = true))
    }

    @Test
    fun cargando_muestraPuntos() {
        assertEquals("… productos", textoConteoCategoria(conteo = null, fallo = false))
    }

    @Test
    fun contado_muestraNumero() {
        assertEquals("7 productos", textoConteoCategoria(conteo = 7, fallo = false))
    }

    @Test
    fun falloDiccionario_hablaDePersona() {
        val aviso = avisoFalloDiccionario(Exception("UNAVAILABLE: The service is currently unavailable"))

        assertTrue(aviso.contains("Se perdió la conexión con la nube."))
        assertFalse(aviso.contains("UNAVAILABLE"))
    }

    @Test
    fun falloDiccionarioNulo_pideReintentar() {
        val aviso = avisoFalloDiccionario(null)

        assertTrue(aviso.contains("cargar tu diccionario de categorías"))
        assertTrue(aviso.contains("Reintentar"))
    }
}
