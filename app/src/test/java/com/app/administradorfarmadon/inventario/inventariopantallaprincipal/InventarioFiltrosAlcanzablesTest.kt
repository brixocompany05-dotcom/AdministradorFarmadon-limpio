package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.precioComoTexto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Filtros que el panel sí puede activar (categoría, precio y opciones).
 *
 * Antes, estas reglas existían en el estado y en la lógica pero ningún control
 * de pantalla las alcanzaba: quedaban como ramas muertas. Aquí se prueban como
 * reglas de verdad, con la misma dueño que usa la pantalla.
 */
class InventarioFiltrosAlcanzablesTest {

    private fun producto(
        id: String,
        nombre: String,
        categoria: String = "Antibióticos",
        categorias: List<String> = emptyList(),
        stock: Int = 10,
        stockFisico: Double = 10.0,
        minStock: Int = 0,
        precioCompra: Double = 0.0,
        precioVenta: Double = 10.0,
        status: String = "Disponible",
        lotes: List<LoteProducto> = emptyList(),
        requiereRefrigeracion: Boolean = false,
        controlReceta: Boolean = false
    ) = PharmProduct(
        id = id,
        name = nombre,
        presentation = "Caja x 10",
        code = "775$id",
        category = categoria,
        categories = categorias,
        stock = stock,
        stockFisico = stockFisico,
        minStock = minStock,
        expiryDate = "—",
        status = status,
        purchasePrice = precioCompra,
        salePrice = precioVenta,
        lotes = lotes,
        requiereRefrigeracion = requiereRefrigeracion,
        controlReceta = controlReceta
    )

    @Test
    fun `varias categorias se pueden filtrar a la vez`() {
        val lista = listOf(
            producto("1", "Amoxicilina", categoria = "Antibióticos"),
            producto("2", "Ibuprofeno", categoria = "Analgésicos"),
            producto("3", "Paracetamol", categoria = "Antibióticos")
        )

        val filtrada = InventarioFilterLogic.applyFilters(
            lista,
            InventarioFilterState(categorias = setOf("Antibióticos", "Analgésicos"))
        )

        assertEquals(3, filtrada.size)
    }

    @Test
    fun `una categoria compuesta del producto tambien cuenta`() {
        val lista = listOf(
            producto("1", "Amoxicilina", categoria = "Antibióticos,Antibióticos pediatricos"),
            producto("2", "Ibuprofeno", categoria = "Analgésicos")
        )

        val filtrada = InventarioFilterLogic.applyFilters(
            lista,
            InventarioFilterState(categorias = setOf("Antibióticos"))
        )

        assertEquals(1, filtrada.size)
        assertEquals("Amoxicilina", filtrada.first().name)
    }

    @Test
    fun `las categorias del panel salen de toda la sede y no de la pagina`() {
        val universo = listOf(
            producto("1", "Amoxicilina", categoria = "Antibióticos"),
            producto("2", "Ibuprofeno", categoria = "Analgésicos", categorias = listOf("Genéricos"))
        )

        val categorias = InventarioFilterLogic.getCategorias(universo)

        assertTrue(categorias.contains("Antibióticos"))
        assertTrue(categorias.contains("Analgésicos"))
        assertTrue(categorias.contains("Genéricos"))
    }

    @Test
    fun `el filtro por precio maximo deja pasar lo que esta dentro`() {
        val lista = listOf(
            producto("1", "Barato", precioCompra = 10.0),
            producto("2", "Caro", precioCompra = 500.0)
        )

        val filtrada = InventarioFilterLogic.applyFilters(
            lista,
            InventarioFilterState(precioMax = 100f)
        )

        assertEquals(1, filtrada.size)
        assertEquals("Barato", filtrada.first().name)
    }

    @Test
    fun `sin limite de precio no se filtra nada`() {
        val lista = listOf(
            producto("1", "Barato", precioCompra = 10.0),
            producto("2", "Caro", precioCompra = 500.0)
        )

        val filtrada = InventarioFilterLogic.applyFilters(lista, InventarioFilterState())

        assertEquals(2, filtrada.size)
    }

    @Test
    fun `el campo de precio no inventa un numero que nadie escribio`() {
        assertEquals("", precioComoTexto(Float.MAX_VALUE))
        assertEquals("100.00", precioComoTexto(100f))
    }

    @Test
    fun `solo con lotes cuenta los productos con mercaderia en lote`() {
        val conLote = producto(
            "1", "Con lote",
            lotes = listOf(LoteProducto(loteId = "l1", numero = "L1", vencimiento = "—", cantidad = 5.0))
        )
        val sinLote = producto("2", "Sin lote")

        assertTrue(InventarioFilterLogic.esConLotes(conLote))
        assertFalse(InventarioFilterLogic.esConLotes(sinLote))

        val filtrada = InventarioFilterLogic.applyFilters(
            listOf(conLote, sinLote),
            InventarioFilterState(soloConLotes = true)
        )
        assertEquals(1, filtrada.size)
        assertEquals("Con lote", filtrada.first().name)
    }

    @Test
    fun `stock bajo el minimo solo cuenta los que tienen minimo fijado`() {
        val bajoMinimo = producto("1", "Bajo", stock = 2, stockFisico = 2.0, minStock = 5)
        val sinMinimo = producto("2", "Sin minimo", stock = 1, stockFisico = 1.0, minStock = 0)

        assertTrue(InventarioFilterLogic.esStockBajoMinimo(bajoMinimo))
        assertFalse(InventarioFilterLogic.esStockBajoMinimo(sinMinimo))

        val filtrada = InventarioFilterLogic.applyFilters(
            listOf(bajoMinimo, sinMinimo),
            InventarioFilterState(stockBajoMinimo = true)
        )
        assertEquals(1, filtrada.size)
        assertEquals("Bajo", filtrada.first().name)
    }

    @Test
    fun `solo refrigerados y solo con receta usan la misma regla del panel`() {
        val refrigerado = producto("1", "Vacuna", requiereRefrigeracion = true)
        val conReceta = producto("2", "Antibiotico", controlReceta = true)
        val normal = producto("3", "Jabon")

        val soloFrio = InventarioFilterLogic.applyFilters(
            listOf(refrigerado, conReceta, normal),
            InventarioFilterState(soloRefrigerados = true)
        )
        assertEquals(1, soloFrio.size)
        assertEquals("Vacuna", soloFrio.first().name)

        val soloReceta = InventarioFilterLogic.applyFilters(
            listOf(refrigerado, conReceta, normal),
            InventarioFilterState(requiereReceta = true)
        )
        assertEquals(1, soloReceta.size)
        assertEquals("Antibiotico", soloReceta.first().name)
    }

    @Test
    fun `solo sin precio y solo agotados aislan exactamente esos casos`() {
        val sinPrecio = producto("1", "Nuevo sin precio", precioVenta = 0.0, stock = 8, stockFisico = 8.0)
        val agotado = producto("2", "Agotado con precio", precioVenta = 15.0, stock = 0, stockFisico = 0.0, status = "Agotado")
        val stockBajo = producto("3", "Bajo con precio", precioVenta = 12.0, stock = 2, stockFisico = 2.0, minStock = 5)

        val filtradosSinPrecio = InventarioFilterLogic.applyFilters(
            listOf(sinPrecio, agotado, stockBajo),
            InventarioFilterState(soloSinPrecio = true)
        )
        assertEquals(listOf("Nuevo sin precio"), filtradosSinPrecio.map { it.name })

        val filtradosAgotados = InventarioFilterLogic.applyFilters(
            listOf(sinPrecio, agotado, stockBajo),
            InventarioFilterState(soloAgotados = true)
        )
        assertEquals(listOf("Agotado con precio"), filtradosAgotados.map { it.name })
    }
}
