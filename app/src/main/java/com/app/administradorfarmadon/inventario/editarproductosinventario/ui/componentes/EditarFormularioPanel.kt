package com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState

/**
 * Panel del formulario continuo de edición de producto.
 *
 * Compone las tres secciones modulares Inset Grouped estilo Apple:
 * 1. Identificación y Categoría (Nombre, Categoría con Popover, Laboratorio y Proveedor).
 * 2. Presentación y Código (Empaque, Contenido, Unidad con candado físico por stock y código de barras).
 * 3. Políticas y Cuidados (Venta fraccionable, Medicamento, Concentración canónica, Forma, Condición de venta, Cadena de frío).
 *
 * Sigue el estándar Apple HIG idéntico al de Crear Producto (R13).
 */
@Composable
fun EditarFormularioPanel(
    state: EditarProductoUiState,
    onNombreChange: (String) -> Unit,
    onLaboratorioChange: (String) -> Unit = {},
    onPrincipioActivoChange: (String) -> Unit,
    onLimpiarPrincipioActivoPrincipal: () -> Unit = {},
    onPrincipioActivoGlobalSelected: (PrincipioActivoGlobal) -> Unit,
    onAgregarPrincipioActivo: (PrincipioActivoGlobal) -> Unit,
    onQuitarPrincipioAdicional: (Int) -> Unit,
    onConcentracionAdicionalChange: (Int, String) -> Unit,
    onConcentracionAdicionalValorChange: (Int, String) -> Unit = { _, _ -> },
    onConcentracionAdicionalUnidadChange: (Int, String) -> Unit = { _, _ -> },
    onCrearPrincipioActivoGlobal: (String, Boolean, Boolean) -> Unit,
    onConcentracionFarmaceuticaChange: (String) -> Unit,
    onConcentracionDosisValorChange: (String) -> Unit = {},
    onConcentracionDosisUnidadChange: (String) -> Unit = {},
    onFormaFarmaceuticaChange: (String) -> Unit,
    onRegistroSanitarioChange: (String) -> Unit,
    onCondicionComercialChange: (String) -> Unit = {},
    onCondicionVentaChange: (CondicionVenta) -> Unit = {},
    onCategoriaChange: (String) -> Unit,
    onProveedorChange: (String, String) -> Unit = { _, _ -> },
    onEmpaqueChange: (String) -> Unit,
    onCantidadContenidoChange: (String) -> Unit,
    onUnidadMedidaChange: (String) -> Unit,
    onCodigoBarrasChange: (String) -> Unit,
    onRequiereRecetaChange: (Boolean) -> Unit,
    onEsRefrigeradoChange: (Boolean) -> Unit,
    onPermiteFraccionarChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Sección 1: Identificación y Clasificación
        SeccionIdentificacionEditarApple(
            state = state,
            onNombreChange = onNombreChange,
            onLaboratorioChange = onLaboratorioChange,
            onCategoriaChange = onCategoriaChange,
            onProveedorChange = onProveedorChange
        )

        // Sección 2: Presentación y Código (con protección si tiene stock/Kardex)
        SeccionPresentacionFisicaEditarApple(
            state = state,
            onEmpaqueChange = onEmpaqueChange,
            onCantidadContenidoChange = onCantidadContenidoChange,
            onUnidadMedidaChange = onUnidadMedidaChange,
            onCodigoBarrasChange = onCodigoBarrasChange
        )

        // Sección 3: Políticas y Cuidados Sanitarios
        SeccionVentaCuidadoEditarApple(
            state = state,
            onPrincipioActivoChange = onPrincipioActivoChange,
            onLimpiarPrincipioActivoPrincipal = onLimpiarPrincipioActivoPrincipal,
            onPrincipioActivoGlobalSelected = onPrincipioActivoGlobalSelected,
            onAgregarPrincipioActivo = onAgregarPrincipioActivo,
            onQuitarPrincipioAdicional = onQuitarPrincipioAdicional,
            onConcentracionAdicionalChange = onConcentracionAdicionalChange,
            onConcentracionAdicionalValorChange = onConcentracionAdicionalValorChange,
            onConcentracionAdicionalUnidadChange = onConcentracionAdicionalUnidadChange,
            onCrearPrincipioActivoGlobal = onCrearPrincipioActivoGlobal,
            onConcentracionFarmaceuticaChange = onConcentracionFarmaceuticaChange,
            onConcentracionDosisValorChange = onConcentracionDosisValorChange,
            onConcentracionDosisUnidadChange = onConcentracionDosisUnidadChange,
            onFormaFarmaceuticaChange = onFormaFarmaceuticaChange,
            onRegistroSanitarioChange = onRegistroSanitarioChange,
            onCondicionComercialChange = onCondicionComercialChange,
            onCondicionVentaChange = onCondicionVentaChange,
            onRequiereRecetaChange = onRequiereRecetaChange,
            onEsRefrigeradoChange = onEsRefrigeradoChange,
            onPermiteFraccionarChange = onPermiteFraccionarChange
        )
    }
}
