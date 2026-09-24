package com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.ui.FDSearchField
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui.FilaProductoBusqueda
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import com.app.administradorfarmadon.ventas.nuevaventa.logica.OrigenAlertaProducto
import com.app.administradorfarmadon.ventas.nuevaventa.logica.SugerenciaPresentacion

/**
 * Panel Izquierdo (60%): Buscador de productos con sugerencias inteligentes en vivo,
 * Carrito de compras con control de recetas y acciones de suspensión/vaciado.
 */
@Composable
fun PanelCarritoPos(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    bloqueoMostrador: Boolean,
    esTurnoVencido: Boolean,
    esCajaCerrada: Boolean,
    focusRequesterBuscador: FocusRequester,
    mostrarResultadosBusqueda: Boolean,
    onMostrarResultadosBusquedaChange: (Boolean) -> Unit,
    onBusquedaChange: (String) -> Unit,
    onEjecutarBusquedaInmediata: () -> Unit,
    onAbrirOverlayCobro: () -> Unit,
    onAbrirCamara: () -> Unit,
    onLimpiarBusqueda: () -> Unit,
    onSumarItemCarrito: (ItemVenta) -> Unit,
    onRestarItemCarrito: (ItemVenta) -> Unit,
    onClickCantidadCarrito: (ItemVenta) -> Unit,
    onCambiarPresentacionCarrito: (ItemVenta, List<SugerenciaPresentacion>) -> Unit,
    onEliminarItemCarrito: (ItemVenta) -> Unit,
    onToggleRecetaCarrito: (ItemVenta, Boolean) -> Unit,
    onDeshacerEliminarItem: () -> Unit,
    onDescartarDeshacerItem: () -> Unit,
    onLimpiarAlertaProducto: () -> Unit,
    onSumarItemBuscador: (MoldeProductos, PresentacionProducto) -> Unit,
    onRestarItemBuscador: (MoldeProductos, PresentacionProducto) -> Unit,
    onClickCantidadBuscador: (MoldeProductos, PresentacionProducto) -> Unit,
    onBloqueoBuscadorClick: (String, MoldeProductos, PresentacionProducto) -> Unit,
    onSuspenderVenta: () -> Unit,
    onAbrirSheetSuspendidas: () -> Unit,
    onSolicitarVaciarCarrito: () -> Unit,
    onNavigateCierreCaja: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    val ocultarBuscadorAlTocar = Modifier.pointerInput(mostrarResultadosBusqueda) {
        if (!mostrarResultadosBusqueda) return@pointerInput
        awaitEachGesture {
            awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
            onMostrarResultadosBusquedaChange(false)
            // El lector sigue mandando al buscador: el foco vuelve solo, sin clic extra.
            try { focusRequesterBuscador.requestFocus() } catch (_: Exception) {}
        }
    }

    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Medium,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier.fillMaxHeight()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Buscador de Productos con Foco Permanente y Enter Inmediato
                FDSearchField(
                    busqueda = uiState.busquedaTexto,
                    onBusquedaChange = {
                        onBusquedaChange(it)
                        onMostrarResultadosBusquedaChange(it.isNotBlank())
                    },
                    enabled = !bloqueoMostrador,
                    placeholder = "Buscar producto por nombre o código de barras...",
                    focusRequester = focusRequesterBuscador,
                    onEnterPressed = {
                        if (uiState.busquedaTexto.isNotBlank()) {
                            onEjecutarBusquedaInmediata()
                        } else if (uiState.carrito.isNotEmpty()) {
                            onAbrirOverlayCobro()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .onPreviewKeyEvent { evento ->
                            // Esc cierra la lista (gesto estándar, no es atajo): vuelve al carrito limpio.
                            if (evento.type == KeyEventType.KeyDown && evento.key == Key.Escape) {
                                onMostrarResultadosBusquedaChange(false)
                                focusManager.clearFocus()
                                true
                            } else false
                        }
                        .pointerInput(uiState.busquedaTexto, uiState.resultadosBusqueda) {
                            awaitEachGesture {
                                awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                                if (uiState.busquedaTexto.isNotBlank() && uiState.resultadosBusqueda.isNotEmpty()) {
                                    onMostrarResultadosBusquedaChange(true)
                                }
                            }
                        },
                    trailingContent = {
                        if (uiState.buscando) {
                            CircularProgressIndicator(
                                color = FDColors.Primary,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            IconButton(
                                onClick = { if (!bloqueoMostrador) onAbrirCamara() },
                                enabled = !bloqueoMostrador
                            ) {
                                Icon(
                                    Icons.Default.PhotoCamera,
                                    "Escanear con cámara",
                                    tint = if (!bloqueoMostrador) FDColors.Primary else FDColors.TextTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                )

                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

                // Lista de Ítems en Carrito
                Box(modifier = Modifier.weight(1f).then(ocultarBuscadorAlTocar)) {
                    if (uiState.carrito.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            POSEmptyState(
                                icono = Icons.Default.ShoppingCart,
                                titulo = "Carrito Vacío",
                                subtitulo = "Busca productos por nombre o escanea con el lector/cámara para agregarlos al carrito."
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Cabecera del Carrito
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "CARRITO",
                                    style = FDType.Label.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.5.sp,
                                        letterSpacing = 1.sp
                                    ),
                                    color = FDColors.TextSecondary
                                )
                                Text(
                                    text = buildString {
                                        append("${uiState.totalItems} ${if (uiState.totalItems == 1) "producto" else "productos"}")
                                        if (uiState.requiereReceta) {
                                            append(" · receta ${uiState.recetaVerificados}/${uiState.recetaRequeridos}")
                                        }
                                    },
                                    style = FDType.Caption.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (uiState.requiereReceta && !uiState.recetaTodoVerificado) FDColors.Warning else FDColors.TextTertiary
                                    )
                                )
                            }
                            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 1.dp)

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                itemsIndexed(
                                    items = uiState.carrito,
                                    key = { _, item -> "${item.productoId}_${item.presentacionId}" }
                                ) { index, item ->
                                    val clave = "${item.productoId}_${item.presentacionId}"
                                    val disp = uiState.mapaDisponibilidad[clave] ?: DisponibilidadItemCarrito.Disponible()
                                    val alerta = uiState.alertaItemProducto
                                    val alertaItem = if (
                                        alerta != null &&
                                        alerta.productoId == item.productoId &&
                                        alerta.presentacionId == item.presentacionId &&
                                        alerta.origen == OrigenAlertaProducto.CARRITO
                                    ) {
                                        alerta
                                    } else null

                                    FilaCarritoItem(
                                        item = item,
                                        disponibilidad = disp,
                                        simbolo = simboloMoneda,
                                        alertaFlotante = alertaItem?.mensaje,
                                        alertaTimestamp = alertaItem?.timestamp ?: 0L,
                                        onSumar = { onSumarItemCarrito(item) },
                                        onRestar = { onRestarItemCarrito(item) },
                                        onClickCantidad = { onClickCantidadCarrito(item) },
                                        onSolicitarCambiarPresentacion = {
                                            if (disp is DisponibilidadItemCarrito.PresentacionAgotada) {
                                                onCambiarPresentacionCarrito(item, disp.sugerencias)
                                            }
                                        },
                                        onEliminar = { onEliminarItemCarrito(item) },
                                        onDismissAlerta = onLimpiarAlertaProducto,
                                        onToggleReceta = { ver -> onToggleRecetaCarrito(item, ver) }
                                    )
                                    if (index < uiState.carrito.size - 1) {
                                        HorizontalDivider(
                                            color = FDColors.Border.copy(alpha = 0.4f),
                                            thickness = 1.dp,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Aviso de ítem retirado con botón DESHACER
                AnimatedVisibility(
                    visible = uiState.itemEliminadoParaDeshacer != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    uiState.itemEliminadoParaDeshacer?.let { itemElim ->
                        Surface(
                            color = FDColors.SurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.4f)),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = FDColors.Warning,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Se quitó ${itemElim.nombreProducto} (${itemElim.presentacionNombre.ifBlank { itemElim.empaque.ifBlank { "Unidad" } }})",
                                        style = FDType.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    TextButton(
                                        onClick = onDeshacerEliminarItem,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = null,
                                            tint = FDColors.Primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "DESHACER",
                                            style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.Primary
                                        )
                                    }
                                    IconButton(
                                        onClick = onDescartarDeshacerItem,
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Cerrar aviso",
                                            tint = FDColors.TextTertiary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer Panel Izquierdo: Acciones de Gestión de Carrito
                if (!bloqueoMostrador) {
                    Surface(
                        color = FDColors.InputBackground.copy(alpha = 0.3f),
                        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(ocultarBuscadorAlTocar)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val operacionFooterEnCurso = uiState.suspendiendoVenta || uiState.reanudandoVentaId != null || uiState.vaciandoCarrito || uiState.procesandoCobro

                            OutlinedButton(
                                onClick = onSuspenderVenta,
                                enabled = uiState.carrito.isNotEmpty() && !operacionFooterEnCurso,
                                modifier = Modifier.height(42.dp),
                                shape = FDShapes.Small,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    disabledContentColor = if (uiState.suspendiendoVenta) FDColors.Primary else FDColors.TextTertiary
                                ),
                                border = BorderStroke(1.dp, if (uiState.suspendiendoVenta) FDColors.Primary else FDColors.Border)
                            ) {
                                if (uiState.suspendiendoVenta) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FDColors.Primary)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pausando...", color = FDColors.Primary, style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                } else {
                                    Icon(Icons.Default.PauseCircle, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Suspender", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                }
                            }

                            OutlinedButton(
                                onClick = onAbrirSheetSuspendidas,
                                enabled = !operacionFooterEnCurso,
                                modifier = Modifier.height(42.dp),
                                shape = FDShapes.Small,
                                border = BorderStroke(1.dp, FDColors.Border)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ListAlt, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Suspendidas (${uiState.ventasSuspendidas.size})", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                            }

                            OutlinedButton(
                                onClick = onSolicitarVaciarCarrito,
                                enabled = uiState.carrito.isNotEmpty() && !operacionFooterEnCurso,
                                modifier = Modifier.height(42.dp),
                                shape = FDShapes.Small,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = FDColors.TextPrimary,
                                    disabledContentColor = FDColors.TextTertiary
                                ),
                                border = BorderStroke(1.dp, FDColors.Border)
                            ) {
                                Icon(
                                    Icons.Default.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (uiState.carrito.isNotEmpty() && !operacionFooterEnCurso) FDColors.TextPrimary else FDColors.TextTertiary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Vaciar", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }

            // Desplegable Flotante de Resultados de Búsqueda
            if (!bloqueoMostrador && mostrarResultadosBusqueda && uiState.busquedaTexto.isNotBlank() &&
                uiState.busquedaSinResultados && uiState.resultadosBusqueda.isEmpty() && !uiState.buscando
            ) {
                Surface(
                    color = FDColors.SurfaceElevated,
                    border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.6f)),
                    shape = FDShapes.Medium,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(top = 60.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Sin resultados para '${uiState.busquedaTexto.trim()}'. Revisa el nombre o el código.",
                            style = FDType.Body.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                onMostrarResultadosBusquedaChange(false)
                                onLimpiarBusqueda()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text(
                                "Cerrar",
                                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FDColors.Primary)
                            )
                        }
                    }
                }
            }
            if (!bloqueoMostrador && mostrarResultadosBusqueda && uiState.busquedaTexto.isNotBlank() && uiState.resultadosBusqueda.isNotEmpty()) {
                val itemsBusqueda = remember(uiState.resultadosBusqueda) {
                    uiState.resultadosBusqueda.flatMap { prod ->
                        val presentaciones = if (prod.presentaciones.isNotEmpty()) {
                            prod.presentaciones
                        } else {
                            listOf(
                                PresentacionProducto(
                                    presentacionId = "PRES_PRINCIPAL",
                                    nombre = prod.empaque.ifBlank { "Unidad" },
                                    empaque = prod.empaque.ifBlank { "Unidad" },
                                    cantidad = 1,
                                    unidadMedida = prod.unidadBase.ifBlank { "unidad" },
                                    precioventa = prod.precioVenta,
                                    codigoBarras = prod.codigo
                                )
                            )
                        }
                        presentaciones.map { pres -> prod to pres }
                    }
                }

                Surface(
                    color = FDColors.SurfaceElevated,
                    border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.6f)),
                    shape = FDShapes.Medium,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .padding(horizontal = 14.dp)
                        .padding(top = 60.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(FDColors.InputBackground.copy(alpha = 0.6f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (itemsBusqueda.size == 1) "1 resultado" else "${itemsBusqueda.size} resultados",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FDColors.TextSecondary
                                    )
                                )
                                if (uiState.busquedaTruncada && uiState.resultadosBusqueda.isNotEmpty()) {
                                    Text(
                                        text = "Escribe más letras para afinar.",
                                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                                        color = FDColors.Warning
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    onMostrarResultadosBusquedaChange(false)
                                    onLimpiarBusqueda()
                                    focusManager.clearFocus()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = FDColors.Primary
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Cerrar",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FDColors.Primary
                                    )
                                )
                            }
                        }
                        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                        ) {
                            itemsIndexed(itemsBusqueda, key = { _, (prod, pres) -> "${prod.indice}_${pres.presentacionId}" }) { index, (prod, pres) ->
                                val alerta = uiState.alertaItemProducto
                                val alertaItem = if (
                                    alerta != null &&
                                    alerta.productoId == prod.indice &&
                                    alerta.presentacionId == pres.presentacionId &&
                                    alerta.origen == OrigenAlertaProducto.BUSCADOR
                                ) {
                                    alerta
                                } else null

                                FilaProductoBusqueda(
                                    producto = prod,
                                    presentacion = pres,
                                    simboloMoneda = simboloMoneda,
                                    carrito = uiState.carrito,
                                    alertaFlotante = alertaItem?.mensaje,
                                    alertaTimestamp = alertaItem?.timestamp ?: 0L,
                                    onSumar = { onSumarItemBuscador(prod, pres) },
                                    onRestar = { onRestarItemBuscador(prod, pres) },
                                    onClickCantidad = { onClickCantidadBuscador(prod, pres) },
                                    onBloqueoClick = { motivo -> onBloqueoBuscadorClick(motivo, prod, pres) },
                                    onDismissAlerta = onLimpiarAlertaProducto
                                )
                                if (index < itemsBusqueda.size - 1) {
                                    HorizontalDivider(
                                        color = FDColors.Border.copy(alpha = 0.35f),
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
