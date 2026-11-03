package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Aviso al salir: mira TODOS los campos. Salir con cualquier dato (aunque
 * sea solo categoría, envase o un toggle) debe avisar.
 */
class CrearProductoUiStateTest {

    @Test
    fun estadoVacio_noTieneDatosSinGuardar() {
        assertFalse(CrearProductoUiState().tieneDatosSinGuardar)
    }

    @Test
    fun soloNombre_tieneDatosSinGuardar() {
        assertTrue(CrearProductoUiState(nombre = "Panadol").tieneDatosSinGuardar)
    }

    @Test
    fun soloCategoria_tieneDatosSinGuardar() {
        assertTrue(CrearProductoUiState(categoriaNombre = "Analgésicos").tieneDatosSinGuardar)
    }

    @Test
    fun soloEnvase_tieneDatosSinGuardar() {
        assertTrue(CrearProductoUiState(empaque = "Caja").tieneDatosSinGuardar)
    }

    @Test
    fun soloToggleReceta_tieneDatosSinGuardar() {
        assertTrue(CrearProductoUiState(requiereReceta = true).tieneDatosSinGuardar)
    }

    @Test
    fun soloProveedor_tieneDatosSinGuardar() {
        assertTrue(CrearProductoUiState(proveedorNombre = "Química").tieneDatosSinGuardar)
    }

    @Test
    fun banderas_vivenEnElEstado_conReposoSeguro() {
        val state = CrearProductoUiState()
        assertNull(state.advertenciaCategoriaPara)
        assertFalse(state.permitirParecidoPendiente)
    }

    @Test
    fun `el primer pendiente es el nombre, sin obligar a elegir el tipo`() {
        assertEquals("Nombre", CrearProductoUiState().camposPendientes.first())
        assertFalse(CrearProductoUiState().esMedicamento)
    }

    @Test
    fun `un medicamento sin condicion de venta queda pendiente`() {
        val estado = CrearProductoUiState(
            nombre = "Azitromicina",
            categoriaNombre = "Antibióticos",
            principioActivo = "Azitromicina",
            concentracionFarmaceutica = "500 mg",
            formaFarmaceutica = "Tableta",
            laboratorio = "Genfar",
            registroSanitario = "EE-01234",
            empaque = "Caja",
            cantidadContenido = "10",
            unidadMedida = "Tab",
            condicionComercial = "GENERICO"
        )
        assertTrue(estado.esMedicamento)
        assertEquals("Condición de venta", estado.camposPendientes.last())
        assertFalse(estado.listoParaGuardar)
    }

    @Test
    fun `condicion elegida completa la ficha`() {
        val estado = CrearProductoUiState(
            nombre = "Azitromicina",
            categoriaNombre = "Antibióticos",
            principioActivo = "Azitromicina",
            concentracionFarmaceutica = "500 mg",
            formaFarmaceutica = "Tableta",
            laboratorio = "Genfar",
            registroSanitario = "EE-01234",
            empaque = "Caja",
            cantidadContenido = "10",
            unidadMedida = "Tab",
            clasificacionControl = "ANTIBIOTICO",
            condicionComercial = "GENERICO",
            requiereReceta = true
        )
        assertTrue(estado.esMedicamento)
        assertTrue(estado.camposPendientes.isEmpty())
        assertTrue(estado.listoParaGuardar)
    }
}
