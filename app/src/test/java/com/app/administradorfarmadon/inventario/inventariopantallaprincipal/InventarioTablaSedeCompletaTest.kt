package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.coincideBusquedaLocal
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.filtrarSobreTodaLaSede
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.reemplazandoSiExiste
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regla única de qué universo alimenta la tabla de inventario.
 *
 * Sin pestaña ni filtros manda la página cargada (la paginación sigue viva).
 * Con una pestaña distinta de TODOS o con cualquier filtro activo manda la sede
 * completa: la pestaña "Por reponer" y una categoría como "Jarabes" no pueden
 * quedarse en las primeras 50 fichas por orden alfabético.
 */
class InventarioTablaSedeCompletaTest {

    private fun producto(
        id: String,
        nombre: String,
        categoria: String = "Analgésicos",
        stock: Int = 10,
        minStock: Int = 0
    ) = PharmProduct(
        id = id,
        name = nombre,
        presentation = "Caja x 10",
        code = "775$id",
        category = categoria,
        stock = stock,
        stockFisico = stock.toDouble(),
        minStock = minStock,
        expiryDate = "—",
        status = "Disponible",
        purchasePrice = 1.0
    )

    @Test
    fun todosSinFiltros_usaLaPaginaCargada() {
        assertFalse(filtrarSobreTodaLaSede("TODOS", InventarioFilterState()))
    }

    @Test
    fun unaPestanaDistintaDeTodos_usaLaSedeCompleta() {
        assertTrue(filtrarSobreTodaLaSede("POR_REPONER", InventarioFilterState()))
        assertTrue(filtrarSobreTodaLaSede("POR_VENCER", InventarioFilterState()))
        assertTrue(filtrarSobreTodaLaSede("PAUSADOS", InventarioFilterState()))
    }

    @Test
    fun unFiltroDelPanel_usaLaSedeCompleta() {
        assertTrue(filtrarSobreTodaLaSede("TODOS", InventarioFilterState(categorias = setOf("Jarabes"))))
        assertTrue(filtrarSobreTodaLaSede("TODOS", InventarioFilterState(estadoStock = setOf("Agotado"))))
        assertTrue(filtrarSobreTodaLaSede("TODOS", InventarioFilterState(ubicacion = "Estante A")))
        assertTrue(filtrarSobreTodaLaSede("TODOS", InventarioFilterState(precioMax = 10f)))
    }

    @Test
    fun hayFiltrosActivos_derivaDelContadorUnico() {
        assertFalse(InventarioFilterLogic.hayFiltrosActivos(InventarioFilterState()))
        assertTrue(InventarioFilterLogic.hayFiltrosActivos(InventarioFilterState(soloRefrigerados = true)))
    }

    /**
     * La escena del buscador: con texto escrito manda la sede entera, para que
     * una coincidencia por ubicación, lote o palabra intermedia que vive más
     * abajo del puesto 50 también se encuentre.
     */
    @Test
    fun conBusquedaEscrita_usaLaSedeCompleta() {
        assertTrue(filtrarSobreTodaLaSede("TODOS", InventarioFilterState(), hayBusqueda = true))
        assertFalse(filtrarSobreTodaLaSede("TODOS", InventarioFilterState(), hayBusqueda = false))
    }

    /**
     * La escena del reporte: buscar "Estante 4" encuentra el producto que vive
     * fuera de la primera página porque la coincidencia se calcula sobre la sede.
     */
    @Test
    fun coincidenciaEnUbicacionFueraDeLaPagina_seEncuentraEnLaSede() {
        val pagina = listOf(producto("A1", "Acetaminofén"))
        val sede = pagina + listOf(
            producto("M1", "Mucolítico", categoria = "Jarabes").copy(ubicacion = "Estante 4")
        )
        val filtros = InventarioFilterState()

        val fuente = if (filtrarSobreTodaLaSede("TODOS", filtros, hayBusqueda = "Estante 4".isNotBlank())) sede else pagina
        val encontrados = fuente.filter { coincideBusquedaLocal(it, "estante 4") }

        assertEquals(listOf("M1"), encontrados.map { it.id })
    }

    /**
     * La escena del reporte: la categoría de una ficha que vive más abajo de la
     * primera página aparece en el filtro y en la tabla cuando manda la sede.
     */
    @Test
    fun categoriaFueraDeLaPagina_apareceCuandoMandaLaSede() {
        val pagina = listOf(producto("A1", "Acetaminofén"))
        val sede = pagina + listOf(producto("M1", "Mucolítico", categoria = "Jarabes"))
        val filtros = InventarioFilterState(categorias = setOf("Jarabes"))

        val fuente = if (filtrarSobreTodaLaSede("TODOS", filtros)) sede else pagina
        val tabla = InventarioFilterLogic.applyFilters(fuente, filtros)

        assertEquals(listOf("M1"), tabla.map { it.id })
        assertTrue(InventarioFilterLogic.getCategorias(sede).contains("Jarabes"))
    }

    @Test
    fun laPestanaPorReponer_cuentaLaSedeEnteraNoLaPagina() {
        val pagina = listOf(producto("A1", "Acetaminofén", stock = 10))
        val agotadosDeLaSede = pagina + listOf(
            producto("M1", "Mucolítico", stock = 0),
            producto("P1", "Paracetamol", stock = 0)
        )

        val fuente = if (filtrarSobreTodaLaSede("POR_REPONER", InventarioFilterState())) {
            agotadosDeLaSede
        } else {
            pagina
        }
        val porReponer = fuente.filter {
            InventarioFilterLogic.esStockBajo(it) || InventarioFilterLogic.esAgotado(it)
        }

        assertEquals(2, porReponer.size)
    }

    /**
     * La escena del detalle: al cerrarlo se relee esa ficha y se deja como
     * verdad donde ya estaba; nunca se inventa una fila que la paginación no
     * había traído.
     */
    @Test
    fun laFichaReleidaAlCerrarElDetalle_reemplazaSoloLaQueYaEstaba() {
        val pagina = listOf(producto("A1", "Acetaminofén", stock = 0))
        val fresca = producto("A1", "Acetaminofén", stock = 30)
        val fueraDeLaLista = producto("Z9", "Zinc", stock = 5)

        assertEquals(listOf(30), pagina.reemplazandoSiExiste(fresca).map { it.stock })
        assertEquals(pagina, pagina.reemplazandoSiExiste(fueraDeLaLista))
    }
}
