package com.app.administradorfarmadon.organizacion.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogoPaisesMonedaTest {

    @Test
    fun monedaDe_Espana_devuelveEUR_y_simboloEuro() {
        val (moneda, simbolo) = CatalogoPaises.monedaDe("ES")
        assertEquals("EUR", moneda)
        assertEquals("€", simbolo)
    }

    @Test
    fun todosLosPaisesDelCatalogo_tienenSimboloNoVacio() {
        val paises = CatalogoPaises.todos()
        assertEquals(7, paises.size)
        for (pais in paises) {
            assertTrue("Símbolo de ${pais.iso} no debe ser vacío", pais.simboloMoneda.isNotBlank())
            assertTrue("Moneda ISO de ${pais.iso} no debe ser vacía", pais.monedaIso.isNotBlank())
        }
    }

    @Test
    fun monedaDe_paisDesconocido_devuelveVacioHonesto() {
        val (moneda, simbolo) = CatalogoPaises.monedaDe("XX")
        assertEquals("", moneda)
        assertEquals("", simbolo)
    }

    @Test
    fun monedaDe_coincideConLaMonedaDelPaisElegido() {
        for (pais in CatalogoPaises.todos()) {
            val (moneda, simbolo) = CatalogoPaises.monedaDe(pais.iso)
            assertEquals(pais.monedaIso, moneda)
            assertEquals(pais.simboloMoneda, simbolo)
        }
    }
}
