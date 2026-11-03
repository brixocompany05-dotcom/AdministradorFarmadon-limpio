package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.IconoVacio
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla.iconoParaCaso
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Icono correcto por caso de lista vacía (lote 7).
 *
 * Fija que cada pestaña vacía festeje con su icono propio y que los filtros
 * sin resultados no se confundan con el inventario vacío.
 */
class IconoVacioLote7Test {

    @Test
    fun porReponerVacia_festejaStockAlDia() {
        assertEquals(IconoVacio.TODO_AL_DIA, iconoParaCaso(hasFilters = false, tab = "POR_REPONER"))
    }

    @Test
    fun porVencerVacia_festejaSinAlertas() {
        assertEquals(IconoVacio.SIN_ALERTAS, iconoParaCaso(hasFilters = false, tab = "POR_VENCER"))
    }

    @Test
    fun pausadosVacia_muestraSinPausados() {
        assertEquals(IconoVacio.SIN_PAUSADOS, iconoParaCaso(hasFilters = false, tab = "PAUSADOS"))
    }

    @Test
    fun conFiltros_muestraSinResultados() {
        assertEquals(IconoVacio.SIN_RESULTADOS, iconoParaCaso(hasFilters = true, tab = "TODOS"))
    }

    @Test
    fun sinFiltros_muestraVacio() {
        assertEquals(IconoVacio.VACIO, iconoParaCaso(hasFilters = false, tab = "TODOS"))
    }

    @Test
    fun pestana_mandaSobreFiltros() {
        assertEquals(IconoVacio.TODO_AL_DIA, iconoParaCaso(hasFilters = true, tab = "POR_REPONER"))
    }
}
