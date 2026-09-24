package com.app.administradorfarmadon.ventas.devoluciones.seleccion.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.ventas.compartido.ui.POSSurfacePanel
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesUiState
import java.util.Locale

/**
 * PANEL 2 · "Qué Devuelve" (R1, R3, R6, R14).
 * Verbo: DEVOLVER.
 * Muestra únicamente los ítems de la venta seleccionada para elegir qué se devuelve,
 * sus cantidades (tope: devolvibles) y la condición obligatoria por ítem.
 */
@Composable
fun PanelSeleccionItemsDevolucion(
    uiState: DevolucionesUiState,
    simboloMoneda: String,
    onCondicionItem: (ItemVenta, String) -> Unit,
    onToggleItem: (ItemVenta, Boolean) -> Unit,
    onSumarCantidad: (ItemVenta, Int) -> Unit,
    onRestarCantidad: (ItemVenta, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ocupado = uiState.procesandoDevolucion || uiState.procesandoCambio

    POSSurfacePanel(
        titulo = "Qué Devuelve",
        modifier = modifier
    ) {
        val venta = uiState.ventaSeleccionada
        if (venta == null) {
            POSEmptyState(
                icono = Icons.AutoMirrored.Filled.AssignmentReturn,
                titulo = "Selecciona una Venta",
                subtitulo = "Busca por número de ticket en el panel izquierdo para seleccionar los productos a devolver."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(venta.items, key = { "${it.productoId}_${it.presentacionId}" }) { item ->
                    val clave = "${item.productoId}_${item.presentacionId}"
                    val cantElegida = uiState.itemsSeleccionados[clave] ?: 0
                    val estaSeleccionado = cantElegida > 0
                    val tieneStockDevolvible = item.cantidadDevolvible > 0

                    FilaItemDevolucion(
                        item = item,
                        simbolo = simboloMoneda,
                        seleccionado = estaSeleccionado,
                        cantidadElegida = cantElegida,
                        habilitado = tieneStockDevolvible,
                        bloqueado = ocupado,
                        condicion = uiState.condicionesPorItem[clave].orEmpty(),
                        onCondicion = { onCondicionItem(item, it) },
                        onToggle = { onToggleItem(item, it) },
                        onSumar = { onSumarCantidad(item, cantElegida + 1) },
                        onRestar = { onRestarCantidad(item, cantElegida - 1) }
                    )
                }
            }
        }
    }
}
