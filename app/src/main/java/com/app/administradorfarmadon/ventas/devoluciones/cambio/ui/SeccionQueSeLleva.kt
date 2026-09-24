package com.app.administradorfarmadon.ventas.devoluciones.cambio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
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
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.ui.FDSearchField
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ReglaCambioPos
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesUiState
import java.util.Locale

/**
 * Sección interactiva que busca en inventario a precio vivo de HOY y lista los productos que el cliente se lleva.
 * Rige: stock vendible real por ReglaCambioPos, alturas acotadas con desplazamiento, sin weights artificiales.
 */
@Composable
fun SeccionQueSeLleva(
    uiState: DevolucionesUiState,
    simbolo: String,
    onBusquedaCambioChange: (String) -> Unit,
    onTogglePresentaciones: (String) -> Unit,
    onAgregarItemNuevo: (MoldeProductos, PresentacionProducto) -> Unit,
    onSetCantidadNuevo: (String, String, Int) -> Unit,
    onQuitarItemNuevo: (String, String) -> Unit,
    onToggleRecetaNuevo: (String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ocupado = uiState.procesandoDevolucion || uiState.procesandoCambio
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FDSearchField(
            busqueda = uiState.busquedaCambio,
            onBusquedaChange = onBusquedaCambioChange,
            placeholder = "Buscar producto...",
            enabled = !ocupado,
            modifier = Modifier.fillMaxWidth()
        )

        if (uiState.itemsNuevos.isEmpty() && uiState.busquedaCambio.isBlank()) {
            Surface(
                color = FDColors.InputBackground.copy(alpha = 0.5f),
                shape = FDShapes.Small,
                border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Si el cliente no se lleva nada, deja esta columna vacía y confirma la devolución.",
                        style = FDType.Caption.copy(fontSize = 11.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }

        if (uiState.buscandoCambio) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            }
        } else if (uiState.busquedaCambio.isNotBlank() && uiState.resultadosCambio.isEmpty()) {
            Surface(
                color = FDColors.InputBackground.copy(alpha = 0.4f),
                shape = FDShapes.Small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No se encontraron productos coincidentes para '${uiState.busquedaCambio.trim()}'.",
                    style = FDType.Caption.copy(fontSize = 11.sp),
                    color = FDColors.TextTertiary,
                    modifier = Modifier.padding(10.dp)
                )
            }
        } else if (uiState.resultadosCambio.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(uiState.resultadosCambio, key = { it.indice }) { prod ->
                    val expandido = uiState.presentacionesExpandidas.contains(prod.indice)
                    val presUnica = prod.presentaciones.size == 1

                    if (presUnica) {
                        val pres = prod.presentaciones.first()
                        val eval = ReglaCambioPos.evaluar(prod, pres, simbolo)
                        val sePuede = eval.sePuedeAgregar && !ocupado

                        Surface(
                            onClick = { onAgregarItemNuevo(prod, pres) },
                            enabled = sePuede,
                            color = if (sePuede) FDColors.InputBackground.copy(alpha = 0.6f) else FDColors.InputBackground.copy(alpha = 0.25f),
                            shape = FDShapes.Small,
                            border = BorderStroke(0.5.dp, if (sePuede) FDColors.Border.copy(alpha = 0.4f) else FDColors.Border.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    tint = if (sePuede) FDColors.Primary else FDColors.TextTertiary.copy(alpha = 0.5f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        prod.nombre,
                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                        color = if (sePuede) FDColors.TextPrimary else FDColors.TextTertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val textoStock = if (eval.stockVendible == Int.MAX_VALUE) "Stock disponible" else "Stock: ${eval.stockVendible}"
                                        Text(
                                            textoStock,
                                            style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = if (eval.stockVendible > 0) FDColors.Success else FDColors.Error
                                        )
                                        if (eval.motivoInsignia != null) {
                                            Surface(
                                                color = FDColors.ErrorSubtle,
                                                shape = FDShapes.XSmall
                                            ) {
                                                Text(
                                                    eval.motivoInsignia,
                                                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                                                    color = FDColors.Error,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    "$simbolo ${String.format(Locale.US, "%.2f", pres.precioventa)}",
                                    style = FDType.Numeric.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = if (sePuede) FDColors.Primary else FDColors.TextTertiary
                                )
                            }
                        }
                    } else {
                        // Multi-presentación
                        Column {
                            Surface(
                                onClick = { onTogglePresentaciones(prod.indice) },
                                enabled = !ocupado,
                                color = FDColors.InputBackground.copy(alpha = 0.6f),
                                shape = FDShapes.Small,
                                border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        if (expandido) Icons.Default.ExpandLess else Icons.Default.Add,
                                        contentDescription = null,
                                        tint = FDColors.Primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        prod.nombre,
                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        "${prod.presentaciones.size} pres.",
                                        style = FDType.Caption.copy(fontSize = 10.sp),
                                        color = FDColors.TextTertiary
                                    )
                                }
                            }
                            if (expandido) {
                                prod.presentaciones.forEach { pres ->
                                    val eval = ReglaCambioPos.evaluar(prod, pres, simbolo)
                                    val sePuede = eval.sePuedeAgregar && !ocupado

                                    Surface(
                                        onClick = { onAgregarItemNuevo(prod, pres) },
                                        enabled = sePuede,
                                        color = if (sePuede) FDColors.Surface else FDColors.InputBackground.copy(alpha = 0.25f),
                                        shape = FDShapes.Small,
                                        border = BorderStroke(0.5.dp, if (sePuede) FDColors.Border.copy(alpha = 0.3f) else FDColors.Border.copy(alpha = 0.15f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, top = 2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    pres.nombre,
                                                    style = FDType.Body.copy(fontSize = 12.sp),
                                                    color = if (sePuede) FDColors.TextPrimary else FDColors.TextTertiary
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    val textoStock = if (eval.stockVendible == Int.MAX_VALUE) "Stock disponible" else "Stock: ${eval.stockVendible}"
                                                    Text(
                                                        textoStock,
                                                        style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                        color = if (eval.stockVendible > 0) FDColors.Success else FDColors.Error
                                                    )
                                                    if (eval.motivoInsignia != null) {
                                                        Surface(
                                                            color = FDColors.ErrorSubtle,
                                                            shape = FDShapes.XSmall
                                                        ) {
                                                            Text(
                                                                eval.motivoInsignia,
                                                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                                                                color = FDColors.Error,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Text(
                                                "$simbolo ${String.format(Locale.US, "%.2f", pres.precioventa)}",
                                                style = FDType.Numeric.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                                color = if (sePuede) FDColors.Primary else FDColors.TextTertiary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (uiState.busquedaCambioTruncada) {
                Text(
                    "Hay más resultados: afina la búsqueda.",
                    style = FDType.Caption.copy(fontSize = 10.sp),
                    color = FDColors.TextTertiary
                )
            }
        }

        if (uiState.itemsNuevos.isNotEmpty()) {
            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))
            Text(
                "ELEGIDOS (${uiState.itemsNuevos.size})",
                style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                color = FDColors.TextTertiary
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(uiState.itemsNuevos, key = { "${it.productoId}_${it.presentacionId}" }) { nuevo ->
                    FilaItemNuevo(
                        item = nuevo,
                        simbolo = simbolo,
                        bloqueado = ocupado,
                        onSumar = { onSetCantidadNuevo(nuevo.productoId, nuevo.presentacionId, nuevo.cantidad + 1) },
                        onRestar = { onSetCantidadNuevo(nuevo.productoId, nuevo.presentacionId, nuevo.cantidad - 1) },
                        onQuitar = { onQuitarItemNuevo(nuevo.productoId, nuevo.presentacionId) },
                        onReceta = { onToggleRecetaNuevo(nuevo.productoId, nuevo.presentacionId, it) }
                    )
                }
            }
        }
    }
}
