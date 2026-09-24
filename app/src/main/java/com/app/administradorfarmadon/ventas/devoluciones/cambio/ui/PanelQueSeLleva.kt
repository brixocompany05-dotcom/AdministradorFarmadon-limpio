package com.app.administradorfarmadon.ventas.devoluciones.cambio.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.ventas.compartido.ui.POSSurfacePanel
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesUiState

/**
 * PANEL 3 · "Qué Se Lleva" (solo modo Cambio).
 * Verbo: LLEVAR.
 * Envoltorio delgado que encapsula [POSSurfacePanel] y [SeccionQueSeLleva] (R1, R3, R6).
 */
@Composable
fun PanelQueSeLleva(
    uiState: DevolucionesUiState,
    simboloMoneda: String,
    onBusquedaCambioChange: (String) -> Unit,
    onTogglePresentaciones: (String) -> Unit,
    onAgregarItemNuevo: (MoldeProductos, PresentacionProducto) -> Unit,
    onSetCantidadNuevo: (String, String, Int) -> Unit,
    onQuitarItemNuevo: (String, String) -> Unit,
    onToggleRecetaNuevo: (String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    POSSurfacePanel(
        titulo = "Qué Se Lleva",
        modifier = modifier
    ) {
        if (uiState.ventaSeleccionada == null && uiState.cambioPendiente == null) {
            POSEmptyState(
                icono = Icons.Default.AddShoppingCart,
                titulo = "Selecciona una Venta",
                subtitulo = "Elige primero una venta para gestionar los productos del cambio."
            )
        } else {
            SeccionQueSeLleva(
                uiState = uiState,
                simbolo = simboloMoneda,
                onBusquedaCambioChange = onBusquedaCambioChange,
                onTogglePresentaciones = onTogglePresentaciones,
                onAgregarItemNuevo = onAgregarItemNuevo,
                onSetCantidadNuevo = onSetCantidadNuevo,
                onQuitarItemNuevo = onQuitarItemNuevo,
                onToggleRecetaNuevo = onToggleRecetaNuevo
            )
        }
    }
}
