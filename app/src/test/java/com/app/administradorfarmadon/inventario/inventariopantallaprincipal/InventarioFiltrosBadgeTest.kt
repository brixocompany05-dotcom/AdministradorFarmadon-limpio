package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterState
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Insignia de filtros: cada filtro cuenta una sola vez (R25).
 */
class InventarioFiltrosBadgeTest {

    @Test
    fun `sin filtros cuenta cero`() {
        assertEquals(0, InventarioFilterLogic.contarFiltrosActivos(InventarioFilterState()))
    }

    @Test
    fun `cada conjunto y opcion cuenta una vez`() {
        val filtros = InventarioFilterState(
            estadoStock = setOf("Stock bajo", "Vencido"),
            clasificacion = setOf("receta"),
            categorias = setOf("Analgésicos"),
            precioMax = 100f,
            ubicacion = "A1",
            soloConLotes = true,
            requiereReceta = true,
            soloRefrigerados = true,
            stockBajoMinimo = true,
            soloSinPrecio = true,
            soloAgotados = true
        )
        assertEquals(2 + 1 + 1 + 1 + 1 + 6, InventarioFilterLogic.contarFiltrosActivos(filtros))
    }

    @Test
    fun `categoria y uso no se duplican desde copias paralelas`() {
        val soloCategoria = InventarioFilterState(categorias = setOf("Analgésicos"))
        assertEquals(1, InventarioFilterLogic.contarFiltrosActivos(soloCategoria))
        val soloUso = InventarioFilterState(clasificacion = setOf("receta"))
        assertEquals(1, InventarioFilterLogic.contarFiltrosActivos(soloUso))
    }
}
