package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.confirmarEliminacionPresentacion
import org.junit.Assert.assertEquals
import org.junit.Test

class EliminacionPresentacionTest {

    private fun presentacion(nombre: String) = PresentacionProducto(
        presentacionId = "id-$nombre",
        nombre = nombre,
        empaque = "Caja",
        cantidad = 10.0,
        unidadMedida = "Tab",
        precioventa = 5.0
    )

    @Test
    fun `confirmar quita solo la elegida y baja la seleccion un lugar`() {
        val lista = listOf(presentacion("Base"), presentacion("Media"), presentacion("Suelta"))

        val (nueva, seleccionado) = confirmarEliminacionPresentacion(lista, 1, 1)

        assertEquals(listOf("Base", "Suelta"), nueva.map { it.nombre })
        assertEquals(0, seleccionado)
    }

    @Test
    fun `quitar la primera deja la seleccion en el primero`() {
        val lista = listOf(presentacion("Base"), presentacion("Suelta"))

        val (nueva, seleccionado) = confirmarEliminacionPresentacion(lista, 0, 0)

        assertEquals(listOf("Suelta"), nueva.map { it.nombre })
        assertEquals(0, seleccionado)
    }

    @Test
    fun `quitar la ultima mueve la seleccion a la anterior`() {
        val lista = listOf(presentacion("Base"), presentacion("Media"), presentacion("Suelta"))

        val (nueva, seleccionado) = confirmarEliminacionPresentacion(lista, 2, 2)

        assertEquals(listOf("Base", "Media"), nueva.map { it.nombre })
        assertEquals(1, seleccionado)
    }

    @Test
    fun `la lista original queda intacta`() {
        val lista = listOf(presentacion("Base"), presentacion("Suelta"))

        confirmarEliminacionPresentacion(lista, 0, 0)

        assertEquals(2, lista.size)
    }
}
