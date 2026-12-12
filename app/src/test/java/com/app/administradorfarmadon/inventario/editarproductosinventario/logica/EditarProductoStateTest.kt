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

    @Test
    fun `no se puede guardar sin la ficha cargada`() {
        val state = EditarProductoUiState(
            nombre = "Producto",
            categoriaNombre = "Insumos",
            empaque = "Caja",
            cantidadContenido = "10",
            unidadMedida = "Tab"
        )
        assertFalse(
            "Sin la ficha del servidor no se puede pisar el producto",
            state.listoParaGuardar
        )
    }

    @Test
    fun `corregir un campo apaga el aviso de reintento`() {
        val state = EditarProductoUiState(
            baselineSnapshot = ProductoFichaSnapshot(nombre = "Producto"),
            estadoGuardado = EstadoGuardadoEdicion.ERROR,
            mensajeErrorGuardado = "Se perdió la conexión con la nube.",
            errorReintentable = true
        )
        val limpio = state.limpiarEstadoGuardado()
        assertFalse(limpio.errorReintentable)
        assertNull(limpio.mensajeErrorGuardado)
    }

    @Test
    fun `un error de carga no se borra al empezar a escribir`() {
        val state = EditarProductoUiState(
            estadoGuardado = EstadoGuardadoEdicion.ERROR,
            mensajeErrorGuardado = "No se pudo cargar la ficha.",
            errorReintentable = true
        )
        val editado = state.limpiarEstadoGuardado()
        assertEquals(EstadoGuardadoEdicion.ERROR, editado.estadoGuardado)
        assertEquals("No se pudo cargar la ficha.", editado.mensajeErrorGuardado)
        assertTrue(editado.errorReintentable)
    }

    @Test
    fun `modo medicamento manda aunque no haya datos clinicos`() {
        val state = EditarProductoUiState(tipoProducto = "MEDICAMENTO")
        assertTrue("La isla y el formulario deben seguir el modo elegido", state.modoMedicamento)
        assertFalse("Todavía no hay datos clínicos reales", state.esMedicamento)
    }

    @Test
    fun `datos clinicos residuales no se esconden como general`() {
        val state = EditarProductoUiState(
            tipoProducto = "GENERAL",
            principioActivo = "Amoxicilina"
        )
        assertTrue(
            "Si hay datos clínicos, se muestran como medicamento para poder corregirlos",
            state.modoMedicamento
        )
        assertTrue(state.esMedicamento)
    }

    @Test
    fun `ficha medica vacia exige el principio activo`() {
        // El medicamento nace con lo esencial: concentración, forma,
        // laboratorio y registro sanitario son opcionales y no bloquean;
        // sin principio activo la ficha médica no tiene identidad.
        val state = EditarProductoUiState(
            tipoProducto = "MEDICAMENTO",
            nombre = "Producto",
            categoriaNombre = "Insumos",
            empaque = "Caja",
            cantidadContenido = "10",
            unidadMedida = "Tab"
        )
        assertTrue("Principio activo" in state.camposPendientes)
        assertFalse("Concentración" in state.camposPendientes)
        assertFalse("Forma farmacéutica" in state.camposPendientes)
        assertFalse(state.listoParaGuardar)
    }

    @Test
    fun `el boton dice sin cambios cuando no hay cambios`() {
        val state = EditarProductoUiState(
            baselineSnapshot = ProductoFichaSnapshot(nombre = "Producto"),
            nombre = "Producto"
        )
        assertEquals("Sin cambios pendientes", state.textoBotonGuardar)
    }

    @Test
    fun `el candado distingue existencias de historial`() {
        val conStock = EditarProductoUiState(stockDocFisico = 3.0)
        assertTrue(
            "Con stock debe decir existencias y la cantidad",
            conStock.motivoBloqueoPresentacion.orEmpty().contains("existencias (3)")
        )
        val conHistorial = EditarProductoUiState(
            tieneHistorialFisico = true,
            stockDocFisico = 0.0
        )
        assertTrue(
            "Sin stock pero con historial no debe decir existencias (0)",
            conHistorial.motivoBloqueoPresentacion.orEmpty().contains("historial de movimientos")
        )
        assertTrue(
            "La ficha clínica también explica el historial",
            conHistorial.motivoBloqueoClinico.orEmpty().contains("historial de movimientos")
        )
    }

    @Test
    fun `una ficha medica antigua incompleta se puede reparar`() {
        val incompleta = EditarProductoUiState(
            tipoProducto = "MEDICAMENTO",
            tieneHistorialFisico = true,
            baselineSnapshot = ProductoFichaSnapshot(
                nombre = "Panadol",
                principioActivo = "",
                concentracionFarmaceutica = "",
                formaFarmaceutica = "",
                laboratorio = "",
                registroSanitario = "",
                condicionComercial = ""
            )
        )
        assertTrue(
            "Una ficha vieja sin datos clínicos debe poder completarse",
            incompleta.fichaClinicaPorCompletar
        )

        val completa = incompleta.copy(
            baselineSnapshot = ProductoFichaSnapshot(
                nombre = "Panadol",
                principioActivo = "Paracetamol",
                concentracionFarmaceutica = "500 mg",
                formaFarmaceutica = "Tableta",
                laboratorio = "Genfar",
                registroSanitario = "EE-1",
                clasificacionControl = "VENTA_LIBRE",
                condicionComercial = "GENERICO"
            )
        )
        assertFalse(
            "Una ficha completa queda protegida y no se repara",
            completa.fichaClinicaPorCompletar
        )
    }
}
