package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El envase manda: su lista no depende de la unidad, la unidad sí depende del
 * envase y, si la unidad que había deja de servir, se limpia para que la
 * persona elija. Sin avisos nuevos ni unidades auto-elegidas.
 */
class ReglaSeleccionPresentacionTest {

    @Test
    fun `el envase no se filtra por la unidad`() {
        val estado = CrearProductoUiState(empaque = "Caja", unidadMedida = "Tab")

        assertEquals(CatalogoEmpaques.EMPAQUES_VALIDOS.size, estado.empaquesCompatiblesFicha.size)
        assertTrue(estado.empaquesCompatiblesFicha.contains("Botella"))
        assertTrue(estado.empaquesCompatiblesFicha.contains("Tubo"))
    }

    @Test
    fun `la unidad si se filtra por el envase`() {
        val estado = CrearProductoUiState(empaque = "Botella")

        assertTrue(estado.unidadesContenidoCompatiblesFicha.contains("ml"))
        assertFalse(estado.unidadesContenidoCompatiblesFicha.contains("Tab"))
    }

    @Test
    fun `al cambiar de envase se conserva la unidad que sigue sirviendo`() {
        val compatibles = ReglaSeleccionPresentacion.unidadesCompatibles(
            empaque = "Frasco",
            esMedicamento = false,
            formaFarmaceutica = ""
        )

        assertEquals("Tab", ReglaSeleccionPresentacion.unidadQueQueda("Tab", "ml", compatibles))
    }

    @Test
    fun `si la unidad actual no sirve se limpia`() {
        val compatibles = ReglaSeleccionPresentacion.unidadesCompatibles(
            empaque = "Botella",
            esMedicamento = false,
            formaFarmaceutica = ""
        )

        assertEquals("", ReglaSeleccionPresentacion.unidadQueQueda("Tab", "ml", compatibles))
    }

    @Test
    fun `sin unidad previa se usa la sugerida`() {
        val compatibles = ReglaSeleccionPresentacion.unidadesCompatibles(
            empaque = "Botella",
            esMedicamento = false,
            formaFarmaceutica = ""
        )

        assertEquals("ml", ReglaSeleccionPresentacion.unidadQueQueda("", "ml", compatibles))
    }

    @Test
    fun `sin unidad previa y sugerencia invalida queda vacia`() {
        val compatibles = ReglaSeleccionPresentacion.unidadesCompatibles(
            empaque = "Botella",
            esMedicamento = false,
            formaFarmaceutica = ""
        )

        assertEquals("", ReglaSeleccionPresentacion.unidadQueQueda("", "Tab", compatibles))
    }

    @Test
    fun `el medicamento respeta su forma farmaceutica`() {
        val estadoBotella = CrearProductoUiState(
            principioActivo = "Amoxicilina",
            formaFarmaceutica = "Jarabe",
            empaque = "Botella",
            unidadMedida = "ml"
        )

        assertTrue(estadoBotella.empaquesCompatiblesFicha.contains("Botella"))
        assertFalse(estadoBotella.empaquesCompatiblesFicha.contains("Tubo"))
        assertTrue(estadoBotella.unidadesContenidoCompatiblesFicha.contains("ml"))
        assertFalse(estadoBotella.unidadesContenidoCompatiblesFicha.contains("Tab"))

        // Caja para jarabe cuenta piezas (Und), nunca ml sueltos ni tabletas.
        val estadoCaja = estadoBotella.copy(empaque = "Caja")
        assertTrue(estadoCaja.unidadesContenidoCompatiblesFicha.contains("Und"))
        assertFalse(estadoCaja.unidadesContenidoCompatiblesFicha.contains("ml"))
        assertFalse(estadoCaja.unidadesContenidoCompatiblesFicha.contains("Tab"))
    }
}
