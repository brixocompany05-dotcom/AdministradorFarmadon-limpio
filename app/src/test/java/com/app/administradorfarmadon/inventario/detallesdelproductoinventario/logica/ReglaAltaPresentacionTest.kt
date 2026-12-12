package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresión del botón «Añadir presentación»: una sola alta a la vez y sin
 * fichas nuevas a medio completar.
 */
class ReglaAltaPresentacionTest {

    private fun presentacion(
        id: String = "nueva",
        nombre: String = "",
        empaque: String = "",
        cantidad: Double = 0.0,
        unidad: String = "",
        precio: Double = 0.0
    ) = PresentacionProducto(
        presentacionId = id,
        nombre = nombre,
        empaque = empaque,
        cantidad = cantidad,
        unidadMedida = unidad,
        precioventa = precio
    )

    @Test
    fun `una presentacion nueva vacia bloquea el alta`() {
        assertTrue(
            ReglaAltaPresentacion.hayPresentacionEnCreacion(
                presentaciones = listOf(presentacion()),
                presentacionesGuardadas = emptyList()
            )
        )
    }

    @Test
    fun `una presentacion nueva completa no bloquea el alta`() {
        assertFalse(
            ReglaAltaPresentacion.hayPresentacionEnCreacion(
                presentaciones = listOf(
                    presentacion(
                        nombre = "Blíster x 10 Tab",
                        empaque = "Blíster",
                        cantidad = 10.0,
                        unidad = "Tab",
                        precio = 1.5
                    )
                ),
                presentacionesGuardadas = emptyList()
            )
        )
    }

    @Test
    fun `una presentacion guardada no bloquea el alta`() {
        val guardada = presentacion(id = "guardada")
        assertFalse(
            ReglaAltaPresentacion.hayPresentacionEnCreacion(
                presentaciones = listOf(guardada),
                presentacionesGuardadas = listOf(guardada)
            )
        )
    }

    @Test
    fun `una nueva a medias bloquea aunque existan guardadas`() {
        val guardada = presentacion(id = "guardada")
        assertTrue(
            ReglaAltaPresentacion.hayPresentacionEnCreacion(
                presentaciones = listOf(guardada, presentacion(empaque = "Unidad")),
                presentacionesGuardadas = listOf(guardada)
            )
        )
    }
}
