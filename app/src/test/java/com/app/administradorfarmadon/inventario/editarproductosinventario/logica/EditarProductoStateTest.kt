package com.app.administradorfarmadon.inventario.editarproductosinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.ProductoFichaSnapshot
import org.junit.Assert.*
import org.junit.Test

class EditarProductoStateTest {

    @Test
    fun `isAnyFieldChanged detecta cambio en nombre`() {
        val original = MoldeProductos(
            nombre = "Paracetamol 500mg"
        )
        // La pantalla real siempre carga con su instantánea base (ViewModel):
        // el test la replica en vez de omitirla.
        val state = EditarProductoUiState(
            originalProduct = original,
            baselineSnapshot = ProductoFichaSnapshot(nombre = "Paracetamol 500mg"),
            nombre = "Paracetamol Forte 500mg"
        )
        assertTrue(state.isAnyFieldChanged)
    }

    @Test
    fun `isAnyFieldChanged devuelve false cuando no hay cambios`() {
        val original = MoldeProductos(
            nombre = "Ibuprofeno 400mg",
            categoriaNombre = "Analgésicos",
            empaque = "Caja"
        )
        val state = EditarProductoUiState(
            originalProduct = original,
            baselineSnapshot = ProductoFichaSnapshot(
                nombre = "Ibuprofeno 400mg",
                categoriaNombre = "Analgésicos",
                empaque = "Caja"
            ),
            nombre = "Ibuprofeno 400mg",
            categoriaNombre = "Analgésicos",
            empaque = "Caja"
        )
        assertFalse(state.isAnyFieldChanged)
    }

    @Test
    fun `esMedicamento solo por sus campos sin tipo`() {
        val stateConPrincipio = EditarProductoUiState(
            principioActivo = "Amoxicilina"
        )
        assertTrue(stateConPrincipio.esMedicamento)

        val stateRefrigerado = EditarProductoUiState(
            esRefrigerado = true
        )
        assertTrue(stateRefrigerado.esMedicamento)

        val stateMostrador = EditarProductoUiState(
            nombre = "Sprite"
        )
        assertFalse(stateMostrador.esMedicamento)
    }

    @Test
    fun `hasStockOrHistory es true cuando tieneHistorialFisico es true aunque stock sea 0 y lotes vacios`() {
        val original = MoldeProductos(
            nombre = "Amoxicilina 500mg"
        )
        val state = EditarProductoUiState(
            originalProduct = original,
            tieneHistorialFisico = true,
            stockDocFisico = 0.0
        )
        assertTrue("Debe bloquear identidad si tieneHistorialFisico es true aun con stock 0", state.hasStockOrHistory)
    }

    @Test
    fun `hasStockOrHistory es false cuando es producto nuevo sin historial ni stock`() {
        val original = MoldeProductos(
            nombre = "Producto Nuevo"
        )
        val state = EditarProductoUiState(
            originalProduct = original,
            tieneHistorialFisico = false,
            stockDocFisico = 0.0
        )
        assertFalse("Debe permitir edición si no tiene historial ni stock", state.hasStockOrHistory)
    }
}
