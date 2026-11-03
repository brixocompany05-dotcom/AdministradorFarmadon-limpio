package com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.logica.PosNavState
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.ui.FDSearchField
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.ventas.compartido.ui.TecladoTactilPadre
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
    onCambiarPresentacionDirecto: ((productoId: String, presentacionIdActual: String, nuevaPresentacionId: String) -> Unit)? = null,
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
    val keyboardController = LocalSoftwareKeyboardController.current
    val tecladoTactilVisible = PosNavState.tecladoTactilVisible

    DisposableEffect(Unit) {
        onDispose {
            PosNavState.tecladoTactilVisible = false
        }
    }

    // Animación suave de parpadeo del cursor Apple (500ms inverso)
    val infiniteTransition = rememberInfiniteTransition(label = "cursorBuscador")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlphaBuscador"
    )

    LaunchedEffect(mostrarResultadosBusqueda) {
        if (!mostrarResultadosBusqueda && uiState.busquedaTexto.isBlank()) {
            PosNavState.tecladoTactilVisible = false
        }
    }

    val ocultarBuscadorAlTocar = Modifier.pointerInput(mostrarResultadosBusqueda, tecladoTactilVisible) {
        if (!mostrarResultadosBusqueda && !tecladoTactilVisible) return@pointerInput
        awaitEachGesture {
            awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
            onMostrarResultadosBusquedaChange(false)
            PosNavState.tecladoTactilVisible = false
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxHeight()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Barra Superior de Búsqueda Apple (Top Toolbar prominente y diferenciada del carrito)
                Surface(
                    color = if (FDColors.isDark) Color(0xFF1E1E20) else Color(0xFFF7F7FA),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Surface(
                            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (uiState.busquedaTexto.isNotBlank() || tecladoTactilVisible) EstiloApple.acento else EstiloApple.bordeTarjeta
                            ),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .onPreviewKeyEvent { evento ->
                                    if (evento.type == KeyEventType.KeyDown && evento.key == Key.Escape) {
                                        onMostrarResultadosBusquedaChange(false)
                                        PosNavState.tecladoTactilVisible = false
                                        focusManager.clearFocus()
                                        true
                                    } else false
                                }
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                                        keyboardController?.hide()
                                        PosNavState.tecladoTactilVisible = true
                                        if (uiState.busquedaTexto.isNotBlank()) {
                                            onMostrarResultadosBusquedaChange(true)
                                        }
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Buscar",
                                    tint = if (uiState.busquedaTexto.isNotBlank() || tecladoTactilVisible) EstiloApple.acento else EstiloApple.textoSecundario,
                                    modifier = Modifier.size(20.dp)
                                )

                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    // Visualización de texto y cursor Apple estrictamente letra por letra
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (uiState.busquedaTexto.isEmpty()) {
                                            Text(
                                                text = "Buscar producto por nombre o código de barras...",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = EstiloApple.textoSecundario
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (tecladoTactilVisible) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(start = 2.dp)
                                                        .width(2.dp)
                                                        .height(18.dp)
                                                        .background(
                                                            color = EstiloApple.acento.copy(alpha = cursorAlpha),
                                                            shape = RoundedCornerShape(1.dp)
                                                        )
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = uiState.busquedaTexto,
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = EstiloApple.textoTitulo
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (tecladoTactilVisible) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(start = 2.dp)
                                                        .width(2.dp)
                                                        .height(18.dp)
                                                        .background(
                                                            color = EstiloApple.acento.copy(alpha = cursorAlpha),
                                                            shape = RoundedCornerShape(1.dp)
                                                        )
                                                )
                                            }
                                        }
                                    }

                                    // Receptor invisible para pistolas físicas de código de barras y teclado externo
                                    BasicTextField(
                                        value = uiState.busquedaTexto,
                                        onValueChange = {
                                            onBusquedaChange(it)
                                            onMostrarResultadosBusquedaChange(it.isNotBlank())
                                        },
                                        readOnly = true, // Bloquea el teclado nativo Android para que nunca tape los resultados
                                        enabled = !bloqueoMostrador,
                                        singleLine = true,
                                        cursorBrush = SolidColor(Color.Transparent),
                                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                                        modifier = Modifier
                                            .size(1.dp)
                                            .alpha(0f)
                                            .focusRequester(focusRequesterBuscador)
                                            .onPreviewKeyEvent { evento ->
                                                if (evento.type == KeyEventType.KeyDown) {
                                                    if (evento.key == Key.Enter || evento.key == Key.NumPadEnter) {
                                                        if (uiState.busquedaTexto.isNotBlank()) {
                                                            onEjecutarBusquedaInmediata()
                                                        } else if (uiState.carrito.isNotEmpty()) {
                                                            onAbrirOverlayCobro()
                                                        }
                                                        true
                                                    } else if (evento.key == Key.Escape) {
                                                        onMostrarResultadosBusquedaChange(false)
                                                        PosNavState.tecladoTactilVisible = false
                                                        focusManager.clearFocus()
                                                        true
                                                    } else if (evento.key == Key.Backspace) {
                                                        if (uiState.busquedaTexto.isNotEmpty()) {
                                                            val nuevo = uiState.busquedaTexto.dropLast(1)
                                                            onBusquedaChange(nuevo)
                                                            if (nuevo.isBlank()) onMostrarResultadosBusquedaChange(false)
                                                        }
                                                        true
                                                    } else {
                                                        val unicode = evento.nativeKeyEvent.unicodeChar
                                                        if (unicode >= 32) {
                                                            val char = unicode.toChar().toString()
                                                            onBusquedaChange(uiState.busquedaTexto + char)
                                                            onMostrarResultadosBusquedaChange(true)
                                                            true
                                                        } else false
                                                    }
                                                } else false
                                            }
                                    )
                                }

                                if (uiState.buscando) {
                                    CircularProgressIndicator(
                                        color = EstiloApple.acento,
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else if (uiState.busquedaTexto.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            onLimpiarBusqueda()
                                            onMostrarResultadosBusquedaChange(false)
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Cancel,
                                            contentDescription = "Limpiar búsqueda",
                                            tint = EstiloApple.textoMuted,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }

                                // Botón ergonómico de apertura / cierre del teclado táctil ⌨
                                Surface(
                                    onClick = {
                                        PosNavState.tecladoTactilVisible = !PosNavState.tecladoTactilVisible
                                        keyboardController?.hide()
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (tecladoTactilVisible) EstiloApple.acento else (if (FDColors.isDark) Color(0xFF26262B) else Color(0xFFE5E5EA)),
                                    border = BorderStroke(0.5.dp, if (tecladoTactilVisible) EstiloApple.acento else EstiloApple.bordeTarjeta),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "⌨",
                                            fontSize = 15.sp,
                                            color = if (tecladoTactilVisible) Color.White else EstiloApple.textoSecundario
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                // Lista de Ítems en Carrito con transición fluida Apple
                Box(modifier = Modifier.weight(1f).then(ocultarBuscadorAlTocar)) {
                    AnimatedContent(
                        targetState = uiState.carrito.isEmpty(),
                        transitionSpec = {
                            if (targetState) {
                                (fadeIn(animationSpec = androidx.compose.animation.core.tween(240)) + scaleIn(animationSpec = androidx.compose.animation.core.tween(240, delayMillis = 40), initialScale = 0.94f))
                                    .togetherWith(fadeOut(animationSpec = androidx.compose.animation.core.tween(180)) + slideOutVertically(animationSpec = androidx.compose.animation.core.tween(180)) { it / 4 })
                            } else {
                                (fadeIn(animationSpec = androidx.compose.animation.core.tween(240)) + slideInVertically(animationSpec = androidx.compose.animation.core.tween(240)) { -it / 6 })
                                    .togetherWith(fadeOut(animationSpec = androidx.compose.animation.core.tween(160)))
                            }
                        },
                        label = "AnimacionCarritoApple"
                    ) { carritoVacio ->
                        if (carritoVacio) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = EstiloApple.fondoPista,
                                    modifier = Modifier.size(72.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.ShoppingCart,
                                            contentDescription = null,
                                            tint = EstiloApple.grafito,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "Mostrador listo para vender",
                                    style = FDType.Body.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.TextPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Busca productos por nombre o pistolea el código de barras para agregarlos al carrito.",
                                    style = FDType.Body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                    color = FDColors.TextSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.widthIn(max = 320.dp)
                                )
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = EstiloApple.fondoPista
                                    ) {
                                        Text(
                                            text = "⚡ Escaneo directo activo",
                                            style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                            color = EstiloApple.grafito,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = EstiloApple.fondoPista
                                    ) {
                                        Text(
                                            text = "⌨️ F10 Buscar",
                                            style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                            color = EstiloApple.grafito,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 4.dp)
                            ) {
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
                                            presentacionesDisponibles = uiState.presentacionesPorProducto[item.productoId] ?: emptyList(),
                                            onSumar = { onSumarItemCarrito(item) },
                                            onRestar = { onRestarItemCarrito(item) },
                                            onClickCantidad = { onClickCantidadCarrito(item) },
                                            onSolicitarCambiarPresentacion = {
                                                if (disp is DisponibilidadItemCarrito.PresentacionAgotada) {
                                                    onCambiarPresentacionCarrito(item, disp.sugerencias)
                                                }
                                            },
                                            onCambiarPresentacionDirecta = { nuevaPresId ->
                                                onCambiarPresentacionDirecto?.invoke(item.productoId, item.presentacionId, nuevaPresId)
                                            },
                                            onEliminar = { onEliminarItemCarrito(item) },
                                            onDismissAlerta = onLimpiarAlertaProducto,
                                            onToggleReceta = { ver -> onToggleRecetaCarrito(item, ver) }
                                        )
                                        if (index < uiState.carrito.size - 1) {
                                            HorizontalDivider(
                                                color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f),
                                                thickness = 0.5.dp,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Aviso de ítem retirado con botón DESHACER estilo Apple
                AnimatedVisibility(
                    visible = uiState.itemEliminadoParaDeshacer != null,
                    enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(200)) + slideInVertically(animationSpec = androidx.compose.animation.core.tween(240)) { it },
                    exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(160)) + slideOutVertically(animationSpec = androidx.compose.animation.core.tween(180)) { it }
                ) {
                    uiState.itemEliminadoParaDeshacer?.let { itemElim ->
                        Surface(
                            color = EstiloApple.fondoTarjeta,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(EstiloApple.ambar.copy(alpha = 0.14f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            tint = EstiloApple.ambar,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = "Se quitó ${itemElim.nombreProducto} (${itemElim.presentacionNombre.ifBlank { itemElim.empaque.ifBlank { "Unidad" } }})",
                                        style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        onClick = onDeshacerEliminarItem,
                                        shape = RoundedCornerShape(8.dp),
                                        color = EstiloApple.acento.copy(alpha = 0.12f),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Text(
                                                "Deshacer",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = EstiloApple.acento
                                                )
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onDescartarDeshacerItem,
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Cerrar aviso",
                                            tint = EstiloApple.grisIcono,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer Panel Izquierdo: Acciones de Gestión de Carrito (Píldoras Apple)
                if (!bloqueoMostrador) {
                    Surface(
                        color = EstiloApple.fondoPista.copy(alpha = 0.4f),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(ocultarBuscadorAlTocar)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Durante una operación o una venta en verificación no se
                            // toca la canasta: evita vaciar la evidencia (R9/R22).
                            val footerBloqueado =
                                uiState.suspendiendoVenta ||
                                    uiState.reanudandoVentaId != null ||
                                    uiState.vaciandoCarrito ||
                                    uiState.procesandoCobro ||
                                    uiState.ventaEnDuda

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = onSuspenderVenta,
                                    enabled = uiState.carrito.isNotEmpty() && !footerBloqueado,
                                    shape = RoundedCornerShape(9.dp),
                                    color = EstiloApple.fondoPista,
                                    border = BorderStroke(0.5.dp, if (uiState.suspendiendoVenta) EstiloApple.ambar else EstiloApple.bordeTarjeta),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.height(38.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        if (uiState.suspendiendoVenta) {
                                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = EstiloApple.ambar)
                                            Text(
                                                "Pausando...",
                                                color = EstiloApple.ambar,
                                                style = TextStyle(
                                                    fontFamily = InterPremium,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = (-0.2).sp
                                                )
                                            )
                                        } else {
                                            Icon(
                                                Icons.Default.PauseCircle,
                                                null,
                                                modifier = Modifier.size(16.dp),
                                                tint = if (uiState.carrito.isNotEmpty() && !footerBloqueado) EstiloApple.ambar else FDColors.TextTertiary
                                            )
                                            Text(
                                                "Suspender",
                                                style = TextStyle(
                                                    fontFamily = InterPremium,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = (-0.2).sp
                                                ),
                                                color = if (uiState.carrito.isNotEmpty() && !footerBloqueado) FDColors.TextPrimary else FDColors.TextTertiary
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = onAbrirSheetSuspendidas,
                                    enabled = !footerBloqueado,
                                    shape = RoundedCornerShape(9.dp),
                                    color = EstiloApple.fondoPista,
                                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.height(38.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ListAlt,
                                            null,
                                            modifier = Modifier.size(16.dp),
                                            tint = FDColors.TextSecondary
                                        )
                                        Text(
                                            "Suspendidas (${uiState.ventasSuspendidasVisibles.size})",
                                            style = TextStyle(
                                                fontFamily = InterPremium,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = (-0.2).sp
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                    }
                                }
                            }

                            val vaciarHabilitado = uiState.carrito.isNotEmpty() && !footerBloqueado
                            Surface(
                                onClick = onSolicitarVaciarCarrito,
                                enabled = vaciarHabilitado,
                                shape = RoundedCornerShape(9.dp),
                                color = if (vaciarHabilitado) EstiloApple.rojo.copy(alpha = 0.08f) else EstiloApple.fondoPista,
                                border = BorderStroke(0.5.dp, if (vaciarHabilitado) EstiloApple.rojo.copy(alpha = 0.35f) else EstiloApple.bordeTarjeta),
                                shadowElevation = 0.dp,
                                modifier = Modifier.height(38.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DeleteSweep,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (vaciarHabilitado) EstiloApple.rojo else FDColors.TextTertiary
                                    )
                                    Text(
                                        "Vaciar",
                                        style = TextStyle(
                                            fontFamily = InterPremium,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = (-0.2).sp
                                        ),
                                        color = if (vaciarHabilitado) EstiloApple.rojo else FDColors.TextTertiary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Desplegable Flotante de Resultados de Búsqueda (Sin resultados)
            if (!bloqueoMostrador && mostrarResultadosBusqueda && uiState.busquedaTexto.isNotBlank() &&
                uiState.busquedaSinResultados && uiState.resultadosBusqueda.isEmpty() && !uiState.buscando
            ) {
                Surface(
                    color = FDColors.SurfaceElevated,
                    border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.6f)),
                    shape = FDShapes.Medium,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .padding(top = 58.dp)
                        .padding(bottom = if (tecladoTactilVisible) 290.dp else 16.dp)
                        .fillMaxWidth()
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

            // Feedback visual inmediato mientras consulta el catálogo / inventario
            if (!bloqueoMostrador && mostrarResultadosBusqueda && uiState.busquedaTexto.isNotBlank() && uiState.buscando && uiState.resultadosBusqueda.isEmpty()) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .padding(top = 58.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = EstiloApple.acento,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Buscando '${uiState.busquedaTexto.trim()}' en inventario...",
                            fontFamily = InterPremium,
                            fontSize = 13.sp,
                            color = EstiloApple.textoSecundario
                        )
                    }
                }
            }

            // Desplegable con resultados encontrados en inventario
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
                                    cantidad = 1.0,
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
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .padding(top = 58.dp)
                        .padding(bottom = if (tecladoTactilVisible) 290.dp else 16.dp)
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EstiloApple.fondoPista.copy(alpha = 0.6f))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (itemsBusqueda.size == 1) "1 medicamento encontrado" else "${itemsBusqueda.size} medicamentos encontrados",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EstiloApple.textoSecundario,
                                        letterSpacing = 0.4.sp
                                    )
                                )
                                if (uiState.busquedaTruncada && uiState.resultadosBusqueda.isNotEmpty()) {
                                    Text(
                                        text = "Escribe más letras para afinar.",
                                        style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, color = EstiloApple.ambar)
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    onMostrarResultadosBusquedaChange(false)
                                    onLimpiarBusqueda()
                                    focusManager.clearFocus()
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = EstiloApple.fondoTarjeta,
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = EstiloApple.acento
                                    )
                                    Text(
                                        "Cerrar",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EstiloApple.acento
                                        )
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                        val scrollResultadosState = rememberLazyListState()
                        LaunchedEffect(scrollResultadosState.isScrollInProgress) {
                            if (scrollResultadosState.isScrollInProgress && tecladoTactilVisible) {
                                PosNavState.tecladoTactilVisible = false
                            }
                        }

                        LazyColumn(
                            state = scrollResultadosState,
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
                                    onSumar = {
                                        onSumarItemBuscador(prod, pres)
                                        onLimpiarBusqueda()
                                        onMostrarResultadosBusquedaChange(false)
                                        PosNavState.tecladoTactilVisible = false
                                        try {
                                            focusRequesterBuscador.requestFocus()
                                        } catch (_: Exception) {}
                                    },
                                    onRestar = { onRestarItemBuscador(prod, pres) },
                                    onClickCantidad = { onClickCantidadBuscador(prod, pres) },
                                    onBloqueoClick = { motivo -> onBloqueoBuscadorClick(motivo, prod, pres) },
                                    onDismissAlerta = onLimpiarAlertaProducto
                                )
                                if (index < itemsBusqueda.size - 1) {
                                    HorizontalDivider(
                                        color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f),
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ─────────────────────────────────────────────────────────────
            // TECLADO TÁCTIL PADRE DOCK INFERIOR (R18, R22, R25)
            // ─────────────────────────────────────────────────────────────
            AnimatedVisibility(
                visible = tecladoTactilVisible && !bloqueoMostrador,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                ) { it } + fadeIn(animationSpec = tween(180)),
                exit = slideOutVertically(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                ) { it } + fadeOut(animationSpec = tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Surface(
                    color = if (FDColors.isDark) Color(0xFF16161A) else Color(0xFFEBEBF0),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 18.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        // Barra superior sutil del teclado táctil con título y botón cerrar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "⌨  Teclado de Búsqueda",
                                fontFamily = InterPremium,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = EstiloApple.textoSecundario
                            )
                            Surface(
                                onClick = { PosNavState.tecladoTactilVisible = false },
                                shape = RoundedCornerShape(6.dp),
                                color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFDCDCE2),
                                modifier = Modifier.height(24.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "▾ Ocultar",
                                        fontFamily = InterPremium,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EstiloApple.textoSecundario
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        TecladoTactilPadre(
                            onCaracter = { char ->
                                onBusquedaChange(uiState.busquedaTexto + char)
                                onMostrarResultadosBusquedaChange(true)
                            },
                            onBorrar = {
                                if (uiState.busquedaTexto.isNotEmpty()) {
                                    val nuevo = uiState.busquedaTexto.dropLast(1)
                                    onBusquedaChange(nuevo)
                                    if (nuevo.isBlank()) {
                                        onMostrarResultadosBusquedaChange(false)
                                    }
                                }
                            },
                            onLimpiar = {
                                onLimpiarBusqueda()
                                onMostrarResultadosBusquedaChange(false)
                            },
                            onOcultar = {
                                PosNavState.tecladoTactilVisible = false
                            }
                        )
                    }
                }
            }
        }
    }
}
