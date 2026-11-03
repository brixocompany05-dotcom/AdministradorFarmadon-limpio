package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.textoProgresoMovimiento
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Progreso "van N de M" de renombrar y unir categorías (lote 7).
 *
 * Fija el texto único que pintan ambos diálogos mientras mueven productos por
 * tandas; sin total aún, lo dice sin inventar números.
 */
class ProgresoMovimientoLote7Test {

    @Test
    fun aLaMitad_diceVanNdeM() {
        assertEquals("Van 3 de 10 productos", textoProgresoMovimiento(hechos = 3, total = 10))
    }

    @Test
    fun completo_diceVanTotalDeTotal() {
        assertEquals("Van 10 de 10 productos", textoProgresoMovimiento(hechos = 10, total = 10))
    }

    @Test
    fun sinTotal_noInventaNumeros() {
        assertEquals("Moviendo productos…", textoProgresoMovimiento(hechos = 0, total = 0))
    }
}
