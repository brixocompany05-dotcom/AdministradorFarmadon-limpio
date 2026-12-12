package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.LaboratorioGlobal
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del selector de catálogo con el valor y la lista separados.
 *
 * El criterio que se protege aquí es la honestidad del catálogo: si la nube
 * no entregó la lista, la pantalla no puede vestirse de "catálogo vacío"
 * (R28/F6), y si la entregó vacía de verdad, tampoco puede quedarse girando
 * como si estuviera cargando.
 */
class EstadoCatalogoProductoTest {

    @Test
    fun `el catalogo de laboratorios entrega los nombres reales`() {
        val estado = CrearProductoUiState(
            estadoLaboratoriosGlobales = EstadoCatalogo.Disponible(
                items = listOf(LaboratorioGlobal(id = "lab-genfar", nombre = "Genfar")),
                sincronizando = false
            )
        )
        val disponible = estado.estadoLaboratoriosEnTexto as EstadoCatalogo.Disponible
        assertEquals(listOf("Genfar"), disponible.items)
    }

    @Test
    fun `el catalogo sin acceso conserva la causa real`() {
        val causa = "No tienes permiso para ver los laboratorios de esta farmacia."
        val estado = CrearProductoUiState(
            estadoLaboratoriosGlobales = EstadoCatalogo.SinAcceso(causa)
        )
        val sinAcceso = estado.estadoLaboratoriosEnTexto as EstadoCatalogo.SinAcceso
        assertEquals(causa, sinAcceso.mensaje)
    }

    @Test
    fun `un catalogo vacio confirmado no se disfraza de cargando`() {
        val estado = CrearProductoUiState(
            estadoLaboratoriosGlobales = EstadoCatalogo.Disponible(items = emptyList(), sincronizando = false)
        )
        assertFalse(estado.estadoLaboratoriosEnTexto.muestraEsqueleto())
    }

    @Test
    fun `un catalogo que aun sincroniza si se anuncia como espera`() {
        val estado = CrearProductoUiState(
            estadoLaboratoriosGlobales = EstadoCatalogo.Disponible(items = emptyList(), sincronizando = true)
        )
        assertTrue(estado.estadoLaboratoriosEnTexto.muestraEsqueleto())
    }

    @Test
    fun `normalización exacta de forma farmaceutica acepta coincidencias de catalogo`() {
        val formaElegida = com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico.normalizarForma("capsula")
        assertEquals("CAPSULA", formaElegida)
    }

    @Test
    fun `normalización exacta de forma farmaceutica rechaza texto desconocido`() {
        val formaElegida = com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico.normalizarForma("invalido_xyz")
        assertEquals("", formaElegida)
    }
}
