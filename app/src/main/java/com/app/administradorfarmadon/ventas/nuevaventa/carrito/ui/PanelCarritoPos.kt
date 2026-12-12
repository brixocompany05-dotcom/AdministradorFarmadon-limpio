package com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui

import androidx.compose.ui.res.painterResource
import com.app.administradorfarmadon.R
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.escaneo.ProtectorCampoEscanerHid
import com.app.administradorfarmadon.compartido.escaneo.ReglasEscanerHid
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.ventas.compartido.logica.PosNavState
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.ui.FDSearchField
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.BuscadorEquivalentesPos
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.presentacionesParaCajaDeProducto
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui.FilaProductoBusqueda
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui.FilaResultadoBuscador
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui.GrupoProductoBusqueda
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.AlertaDuplicidadTerapeuticaPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import com.app.administradorfarmadon.ventas.nuevaventa.logica.OrigenAlertaProducto
import com.app.administradorfarmadon.ventas.nuevaventa.logica.CoordinadorBusquedaPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.SugerenciaPresentacion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    onLimpiarBusqueda: () -> Unit,
    onSumarItemCarrito: (ItemVenta) -> Unit,
    onRestarItemCarrito: (ItemVenta) -> Unit,
    onClickCantidadCarrito: (ItemVenta) -> Unit,
    onCambiarPresentacionCarrito: (ItemVenta, List<SugerenciaPresentacion>) -> Unit,
    onCambiarPresentacionDirecto: ((productoId: String, presentacionIdActual: String, nuevaPresentacionId: String) -> Unit)? = null,
    onCambiarLoteCarrito: ((productoId: String, presentacionIdActual: String, loteNumero: String) -> Unit)? = null,
    onEliminarItemCarrito: (ItemVenta) -> Unit,
    onDeshacerEliminarItem: () -> Unit,
    onDescartarDeshacerItem: () -> Unit,
    onDeshacerVaciarCarrito: () -> Unit = {},
    onDescartarDeshacerVaciar: () -> Unit = {},
    onLimpiarAlertaProducto: () -> Unit,
    onSumarItemBuscador: (MoldeProductos, PresentacionProducto) -> Unit,
    onRestarItemBuscador: (MoldeProductos, PresentacionProducto) -> Unit,
    onClickCantidadBuscador: (MoldeProductos, PresentacionProducto) -> Unit,
    onBloqueoBuscadorClick: (String, MoldeProductos, PresentacionProducto) -> Unit,
    onVerEquivalentesBuscador: (MoldeProductos) -> Unit = {},
    onVerEquivalentesCarrito: (ItemVenta) -> Unit = {},
    onAnotarFaltanteBuscador: (MoldeProductos) -> Unit = {},
    onAnotarFaltanteNoEncontrado: (String) -> Unit = {},
    onSuspenderVenta: () -> Unit,
    onAbrirSheetSuspendidas: () -> Unit,
    onSolicitarVaciarCarrito: () -> Unit,
    onNavigateCierreCaja: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val tecladoPos = LocalVioraKeyboardController.current
    val tecladoEnPantallaPreferido by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val busquedaTextoActual by rememberUpdatedState(uiState.busquedaTexto)
    LaunchedEffect(tecladoEnPantallaPreferido) {
        if (!tecladoEnPantallaPreferido && tecladoPos?.sesionActiva?.idCampo == "pos_buscar_producto") {
            tecladoPos.cerrar()
        }
    }
    LaunchedEffect(uiState.busquedaTexto) {
        tecladoPos?.sincronizarSiActivo("pos_buscar_producto", uiState.busquedaTexto)
    }
    val tecladoTactilVisible = (tecladoPos?.sesionActiva?.idCampo == "pos_buscar_producto" && tecladoPos.visible) && tecladoEnPantallaPreferido
    // Cursor también con teclado físico: depende del foco real del campo (R3).
    var campoBuscadorEnfocado by remember { mutableStateOf(false) }

    // Filas de la búsqueda actual: presentación suelta directa, o grupo padre cuando
    // el producto tiene varias presentaciones vendibles (BRIXO: cero filas repetidas).
    val filasBusqueda = remember(uiState.resultadosBusqueda) {
        uiState.resultadosBusqueda.flatMap { prod ->
            val presentaciones = presentacionesParaCajaDeProducto(prod)
            if (presentaciones.size <= 1) {
                presentaciones.map { FilaResultadoBuscador.Directa(prod, it) }
            } else {
                listOf(FilaResultadoBuscador.Grupo(prod, presentaciones))
            }
        }
    }
    // Vista plana (producto + presentación) para el Enter con resultado único y el contador.
    val itemsBusqueda = remember(filasBusqueda) {
        filasBusqueda.flatMap { fila ->
            when (fila) {
                is FilaResultadoBuscador.Directa -> listOf(fila.producto to fila.presentacion)
                is FilaResultadoBuscador.Grupo -> fila.presentaciones.map { fila.producto to it }
            }
        }
    }

    // Enter (físico o táctil): con un único resultado lo agrega al instante (R33).
    val ejecutarEnterBuscador: () -> Unit = {
        val unico = itemsBusqueda.singleOrNull()
        if (unico != null && !uiState.buscando) {
            onSumarItemBuscador(unico.first, unico.second)
            if (!UxPrefs.mantenerResultadosTrasAgregar) {
                onLimpiarBusqueda()
                onMostrarResultadosBusquedaChange(false)
                tecladoPos?.cerrar()
                PosNavState.tecladoTactilVisible = false
            }
            try { focusRequesterBuscador.requestFocus() } catch (_: Exception) {}
        } else {
            onEjecutarBusquedaInmediata()
        }
    }

    val abrirBuscadorTeclado: () -> Unit = {
        if (tecladoEnPantallaPreferido) {
            tecladoPos?.abrirCampo(
                idCampo = "pos_buscar_producto",
                etiqueta = "Buscar producto",
                valorActual = uiState.busquedaTexto,
                modo = ModoTecladoViora.ALFANUMERICO,
                placeholder = "Nombre, principio activo o código...",
                alCambiarValor = { nuevo ->
                    onBusquedaChange(nuevo)
                    onMostrarResultadosBusquedaChange(nuevo.isNotBlank())
                },
                alListo = {
                    ejecutarEnterBuscador()
                    tecladoPos?.cerrar()
                }
            )
            PosNavState.tecladoTactilVisible = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            PosNavState.tecladoTactilVisible = false
        }
    }

    LaunchedEffect(mostrarResultadosBusqueda) {
        if (!mostrarResultadosBusqueda && uiState.busquedaTexto.isBlank()) {
            PosNavState.tecladoTactilVisible = false
        }
    }

    // Tras cobrar o vaciar (transicion a carrito vacio), el buscador queda
    // listo para la siguiente busqueda sin clic (R33). Solo en la transicion:
    // al entrar se respeta la preferencia personal de foco.
    var carritoEraVacio by remember { mutableStateOf(uiState.carrito.isEmpty()) }
    LaunchedEffect(uiState.carrito.isEmpty()) {
        val vacioAhora = uiState.carrito.isEmpty()
        if (vacioAhora && !carritoEraVacio && !bloqueoMostrador) {
            try { focusRequesterBuscador.requestFocus() } catch (_: Exception) {}
        }
        carritoEraVacio = vacioAhora
    }

    val ocultarBuscadorAlTocar = Modifier.pointerInput(mostrarResultadosBusqueda, tecladoTactilVisible) {
        if (!mostrarResultadosBusqueda && !tecladoTactilVisible) return@pointerInput
        awaitEachGesture {
            awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
            if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
            onMostrarResultadosBusquedaChange(false)
            PosNavState.tecladoTactilVisible = false
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioPanel),
        shadowElevation = EstiloApple.elevacionPanel,
        modifier = modifier.fillMaxHeight()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Barra Superior de Búsqueda Apple (Top Toolbar prominente y diferenciada del carrito)
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        BarraBuscadorPos(
                            busquedaTexto = uiState.busquedaTexto,
                            buscando = uiState.buscando,
                            bloqueoMostrador = bloqueoMostrador,
                            tecladoEnPantallaPreferido = tecladoEnPantallaPreferido,
                            tecladoTactilVisible = tecladoTactilVisible,
                            campoBuscadorEnfocado = campoBuscadorEnfocado,
                            focusRequesterBuscador = focusRequesterBuscador,
                            onCampoBuscadorEnfocadoChange = { campoBuscadorEnfocado = it },
                            onBusquedaChange = onBusquedaChange,
                            onLimpiarBusqueda = onLimpiarBusqueda,
                            onMostrarResultadosBusquedaChange = onMostrarResultadosBusquedaChange,
                            onEjecutarEnter = ejecutarEnterBuscador,
                            onAbrirTecladoTactil = {
                                try { focusRequesterBuscador.requestFocus() } catch (_: Exception) {}
                                keyboardController?.hide()
                                if (tecladoEnPantallaPreferido) {
                                    abrirBuscadorTeclado()
                                }
                                if (busquedaTextoActual.isNotBlank()) {
                                    onMostrarResultadosBusquedaChange(true)
                                }
                            },
                            onEscapePressed = {
                                onMostrarResultadosBusquedaChange(false)
                                tecladoPos?.cerrar()
                                PosNavState.tecladoTactilVisible = false
                                focusManager.clearFocus()
                            }
                        )
                    }
                }

                HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                // Aviso clínico del carrito (acoplado bajo la barra de búsqueda y separado visualmente de los ítems)
                BannerDuplicidadTerapeuticaPos(
                    alertas = uiState.alertasDuplicidadTerapeutica
                )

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
                                    shape = RoundedCornerShape(24.dp),
                                    color = EstiloApple.fondoPista,
                                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                    modifier = Modifier.size(76.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_pos_vender),
                                            contentDescription = null,
                                            tint = EstiloApple.textoSecundario,
                                            modifier = Modifier.size(48.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    text = "Listo para vender",
                                    style = TextStyle(
                                        fontFamily = InterPremium,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.3).sp
                                    ),
                                    color = if (FDColors.isDark) Color.White else EstiloApple.textoTitulo
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(Color(0xFF34C759), CircleShape)
                                    )
                                    Text(
                                        text = "Escáner activo",
                                        style = TextStyle(
                                            fontFamily = InterPremium,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = EstiloApple.textoSecundario
                                        )
                                    )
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
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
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

                                        // Callbacks estables por fila: el scroll no se traba
                                        // al recomponerse por tecleos del buscador.
                                        val itemActual by rememberUpdatedState(item)
                                        val estadoDisp = rememberUpdatedState(disp)
                                        val onSumarEstable: () -> Unit = remember(clave) { { onSumarItemCarrito(itemActual) } }
                                        val onRestarEstable: () -> Unit = remember(clave) { { onRestarItemCarrito(itemActual) } }
                                        val onClickCantidadEstable: () -> Unit = remember(clave) { { onClickCantidadCarrito(itemActual) } }
                                        val onPresentacionEstable: () -> Unit = remember(clave) { { val d = estadoDisp.value; if (d is DisponibilidadItemCarrito.PresentacionAgotada) { onCambiarPresentacionCarrito(itemActual, d.sugerencias) } } }
                                        val onPresentacionDirectaEstable: ((String) -> Unit)? = remember(clave) { { nuevaPresId -> onCambiarPresentacionDirecto?.invoke(itemActual.productoId, itemActual.presentacionId, nuevaPresId) } }
                                        val onCambiarLoteEstable: ((String) -> Unit)? = remember(clave) { onCambiarLoteCarrito?.let { cb -> { loteNum -> cb(itemActual.productoId, itemActual.presentacionId, loteNum) } } }
                                        val onEliminarEstable: () -> Unit = remember(clave) { { onEliminarItemCarrito(itemActual) } }
                                        val onDescartarAlertaEstable: () -> Unit = remember(clave) { { onLimpiarAlertaProducto() } }
                                        val esClinicoCarrito = uiState.formulasClinicasPorProducto[item.productoId]?.isNotBlank() == true
                                        val onVerEquivalentesCarritoEstable: (() -> Unit)? = if (esClinicoCarrito) {
                                            remember(clave) { { onVerEquivalentesCarrito(itemActual) } }
                                        } else null
                                        FilaCarritoItem(
                                            item = item,
                                            disponibilidad = disp,
                                            simbolo = simboloMoneda,
                                            alertaFlotante = alertaItem?.mensaje,
                                            alertaTimestamp = alertaItem?.timestamp ?: 0L,
                                            presentacionesDisponibles = uiState.presentacionesPorProducto[item.productoId] ?: emptyList(),
                                            lotesDisponibles = uiState.lotesPorProducto[item.productoId] ?: emptyList(),
                                            onCambiarLote = onCambiarLoteEstable,
                                            onSumar = onSumarEstable,
                                            onRestar = onRestarEstable,
                                            onClickCantidad = onClickCantidadEstable,
                                            onSolicitarCambiarPresentacion = onPresentacionEstable,
                                            onCambiarPresentacionDirecta = onPresentacionDirectaEstable,
                                            onVerEquivalentes = onVerEquivalentesCarritoEstable,
                                            onEliminar = onEliminarEstable,
                                            onDismissAlerta = onDescartarAlertaEstable
                                        )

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
                                        shape = RoundedCornerShape(12.dp),
                                        color = EstiloApple.acento.copy(alpha = 0.12f),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Text(
                                                "Deshacer",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 13.sp,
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

                // Aviso de carrito vaciado con DESHACER (R33): informa y deja salir, sin presión.
                PildoraDeshacerVaciarCarrito(
                    cantidadVaciada = uiState.carritoVaciadoParaDeshacer?.sumOf { it.cantidad } ?: 0,
                    visible = uiState.carritoVaciadoParaDeshacer != null && uiState.carrito.isEmpty(),
                    onDeshacer = onDeshacerVaciarCarrito,
                    onCerrar = onDescartarDeshacerVaciar
                )

                // Footer Panel Izquierdo: Acciones de Gestión de Carrito (Píldoras Apple)
                if (!bloqueoMostrador) {
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(ocultarBuscadorAlTocar)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Durante una operación crítica o una venta en verificación no
                            // se toca la canasta: evita vaciar la evidencia (R9/R22).
                            // La pausa en segundo plano NO bloquea el mostrador.
                            val footerBloqueado =
                                uiState.reanudandoVentaId != null ||
                                    uiState.vaciandoCarrito ||
                                    uiState.procesandoCobro ||
                                    uiState.ventaEnDuda

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (uiState.carrito.isNotEmpty()) {
                                    Surface(
                                        onClick = onSuspenderVenta,
                                        enabled = !footerBloqueado && !uiState.suspendiendoVenta,
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        ) {
                                            if (uiState.suspendiendoVenta) {
                                                CargaApple(size = 15.dp, strokeWidth = 2.dp, color = EstiloApple.ambar)
                                                Text(
                                                    "Pausando...",
                                                    color = EstiloApple.ambar,
                                                    style = TextStyle(
                                                        fontFamily = InterPremium,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                )
                                            } else {
                                                Icon(
                                                    Icons.Default.PauseCircle,
                                                    null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = EstiloApple.ambar
                                                )
                                                Text(
                                                    "Suspender",
                                                    style = TextStyle(
                                                        fontFamily = InterPremium,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = FDColors.TextPrimary
                                                )
                                            }
                                        }
                                    }
                                }

                                if (uiState.ventasSuspendidasVisibles.isNotEmpty()) {
                                    Surface(
                                        onClick = onAbrirSheetSuspendidas,
                                        enabled = !footerBloqueado,
                                        shape = CircleShape,
                                        color = EstiloApple.acento.copy(alpha = 0.12f),
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.ListAlt,
                                                null,
                                                modifier = Modifier.size(15.dp),
                                                tint = EstiloApple.acento
                                            )
                                            Text(
                                                "En pausa (${uiState.ventasSuspendidasVisibles.size})",
                                                style = TextStyle(
                                                    fontFamily = InterPremium,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = EstiloApple.acento
                                            )
                                        }
                                    }
                                }
                            }

                            if (uiState.carrito.isNotEmpty()) {
                                Surface(
                                    onClick = onSolicitarVaciarCarrito,
                                    enabled = !footerBloqueado,
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteSweep,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = EstiloApple.rojo
                                        )
                                        Text(
                                            "Vaciar",
                                            style = TextStyle(
                                                fontFamily = InterPremium,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = EstiloApple.rojo
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Desplegable Flotante de Resultados de Búsqueda (Sin resultados)

            // Pista honesta con una letra: aun no se busca (minimo 2 letras).
            if (!bloqueoMostrador && mostrarResultadosBusqueda && uiState.busquedaTexto.isNotBlank() &&
                uiState.resultadosBusqueda.isEmpty() && !uiState.buscando && !uiState.busquedaSinResultados &&
                uiState.busquedaTexto.trim().length < CoordinadorBusquedaPos.MINIMO_LETRAS_BUSQUEDA
            ) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shape = RoundedCornerShape(14.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(top = 66.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        "Escribe al menos 2 letras para buscar…",
                        style = FDType.Body.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }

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
                        .padding(bottom = 12.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Sin resultados para '${uiState.busquedaTexto.trim()}'. Revisa el nombre o el código.",
                            style = FDType.Body.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        val textoFaltante = uiState.busquedaTexto.trim()
                        val claveTexto = "txt_${com.app.administradorfarmadon.compartido.demanda.logica.DemandaPerdidaReglas.normalizarClaveTexto(textoFaltante)}"
                        val anotandoTexto = uiState.registrandoFaltanteKey == claveTexto
                        if (textoFaltante.length >= CoordinadorBusquedaPos.MINIMO_LETRAS_BUSQUEDA) {
                            TextButton(
                                onClick = { onAnotarFaltanteNoEncontrado(textoFaltante) },
                                enabled = !anotandoTexto,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text(
                                    if (anotandoTexto) "Anotando..." else "Anotar lo pedido",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EstiloApple.textoTitulo
                                    )
                                )
                            }
                        }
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
                        CargaApple(
                            color = EstiloApple.acento,
                            strokeWidth = 2.dp,
                            size = 18.dp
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

            // Desplegable limpio nacido directo desde el buscador (sin cabecera duplicada ni doble X)
            if (!bloqueoMostrador && mostrarResultadosBusqueda && uiState.busquedaTexto.isNotBlank() && uiState.resultadosBusqueda.isNotEmpty()) {

                Surface(
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(top = 66.dp)
                        .padding(bottom = 12.dp)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (uiState.busquedaTruncada && uiState.resultadosBusqueda.isNotEmpty()) {
                            Text(
                                text = "Mostrando los primeros resultados · escribe más para afinar",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp, color = EstiloApple.textoSecundario),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                            HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f), thickness = 0.5.dp)
                        }

                        val scrollResultadosState = rememberLazyListState()

                        LazyColumn(
                            state = scrollResultadosState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                filasBusqueda,
                                key = { it.claveLazy },
                                contentType = { fila -> if (fila is FilaResultadoBuscador.Grupo) "grupo" else "fila" }
                            ) { fila ->
                                when (fila) {
                                    is FilaResultadoBuscador.Directa -> {
                                        val prod = fila.producto
                                        val pres = fila.presentacion
                                        val alerta = uiState.alertaItemProducto
                                        val alertaItem = if (
                                            alerta != null &&
                                            alerta.productoId == prod.indice &&
                                            alerta.presentacionId == pres.presentacionId &&
                                            alerta.origen == OrigenAlertaProducto.BUSCADOR
                                        ) {
                                            alerta
                                        } else null

                                        val claveResultado = fila.claveLazy
                                        val prodActual by rememberUpdatedState(prod)
                                        val presActual by rememberUpdatedState(pres)
                                        val onSumarResultadoEstable: () -> Unit = remember(claveResultado) { {
                                            onSumarItemBuscador(prodActual, presActual)
                                            if (!UxPrefs.mantenerResultadosTrasAgregar) {
                                                onLimpiarBusqueda()
                                                onMostrarResultadosBusquedaChange(false)
                                                tecladoPos?.cerrar()
                                                PosNavState.tecladoTactilVisible = false
                                            }
                                            try {
                                                focusRequesterBuscador.requestFocus()
                                            } catch (_: Exception) {}
                                        } }
                                        val onRestarResultadoEstable: () -> Unit = remember(claveResultado) { { onRestarItemBuscador(prodActual, presActual) } }
                                        val onClickCantidadResultadoEstable: () -> Unit = remember(claveResultado) { { onClickCantidadBuscador(prodActual, presActual) } }
                                        val onBloqueoResultadoEstable: (String) -> Unit = remember(claveResultado) { { motivo -> onBloqueoBuscadorClick(motivo, prodActual, presActual) } }
                                        val onDescartarAlertaEstable: () -> Unit = remember(claveResultado) { { onLimpiarAlertaProducto() } }
                                        val puedeEquivalentes = remember(prod.indice, prod.principioActivo, prod.principiosActivos) {
                                            BuscadorEquivalentesPos.puedeBuscarEquivalentes(prod)
                                        }
                                        val onVerEquivalentesBuscadorEstable: (() -> Unit)? = if (puedeEquivalentes) {
                                            remember(claveResultado) { { onVerEquivalentesBuscador(prodActual) } }
                                        } else null
                                        val onAnotarFaltanteEstable: () -> Unit = remember(claveResultado) { { onAnotarFaltanteBuscador(prodActual) } }
                                        FilaProductoBusqueda(
                                            producto = prod,
                                            presentacion = pres,
                                            simboloMoneda = simboloMoneda,
                                            carrito = uiState.carrito,
                                            alertaFlotante = alertaItem?.mensaje,
                                            alertaTimestamp = alertaItem?.timestamp ?: 0L,
                                            onSumar = onSumarResultadoEstable,
                                            onRestar = onRestarResultadoEstable,
                                            onClickCantidad = onClickCantidadResultadoEstable,
                                            onBloqueoClick = onBloqueoResultadoEstable,
                                            onVerEquivalentes = onVerEquivalentesBuscadorEstable,
                                            onAnotarFaltante = onAnotarFaltanteEstable,
                                            anotandoFaltante = uiState.registrandoFaltanteKey == "prod_${prod.indice}",
                                            onDismissAlerta = onDescartarAlertaEstable
                                        )
                                    }
                                    is FilaResultadoBuscador.Grupo -> {
                                        val puedeEquivalentesGrupo = remember(fila.producto.indice, fila.producto.principioActivo, fila.producto.principiosActivos) {
                                            BuscadorEquivalentesPos.puedeBuscarEquivalentes(fila.producto)
                                        }
                                        GrupoProductoBusqueda(
                                            producto = fila.producto,
                                            presentaciones = fila.presentaciones,
                                            simboloMoneda = simboloMoneda,
                                            carrito = uiState.carrito,
                                            alertaBuscador = uiState.alertaItemProducto?.takeIf { it.origen == OrigenAlertaProducto.BUSCADOR },
                                            onSumar = { prodHija, presHija ->
                                                onSumarItemBuscador(prodHija, presHija)
                                                if (!UxPrefs.mantenerResultadosTrasAgregar) {
                                                    onLimpiarBusqueda()
                                                    onMostrarResultadosBusquedaChange(false)
                                                    tecladoPos?.cerrar()
                                                    PosNavState.tecladoTactilVisible = false
                                                }
                                                try {
                                                    focusRequesterBuscador.requestFocus()
                                                } catch (_: Exception) {}
                                            },
                                            onBloqueoClick = { motivo, prodHija, presHija ->
                                                onBloqueoBuscadorClick(motivo, prodHija, presHija)
                                            },
                                            onVerEquivalentes = if (puedeEquivalentesGrupo) {
                                                { onVerEquivalentesBuscador(fila.producto) }
                                            } else null,
                                            onAnotarFaltante = { onAnotarFaltanteBuscador(fila.producto) },
                                            anotandoFaltante = uiState.registrandoFaltanteKey == "prod_${fila.producto.indice}",
                                            onDescartarAlerta = onLimpiarAlertaProducto
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Velo del mostrador durante el cobro (R26/R29): mientras el cobro
            // procesa, el lado del carrito se atenúa y absorbe los toques. La
            // lógica ya bloquea cada mutación; esto solo lo hace visible.
            if (uiState.procesandoCobro) {
                VeloCobroMostrador()
            }
        }
    }
}

/**
 * Franja clínica superior acoplada bajo la barra de búsqueda (estilo Apple iPadOS):
 * separada visualmente de las tarjetas de productos para dejar claro que es un
 * aviso preventivo sobre la venta completa y nunca un ítem ni un bloqueo (R31 · skills 13, 21 y 22).
 */
@Composable
private fun BannerDuplicidadTerapeuticaPos(
    alertas: List<AlertaDuplicidadTerapeuticaPos>
) {
    AnimatedVisibility(
        visible = alertas.isNotEmpty(),
        enter = expandVertically(animationSpec = tween(200)) + fadeIn(animationSpec = tween(200)),
        exit = shrinkVertically(animationSpec = tween(160)) + fadeOut(animationSpec = tween(160))
    ) {
        if (alertas.isEmpty()) return@AnimatedVisibility
        val titulo = if (alertas.size == 1) {
            val primera = alertas.first()
            val cantidad = primera.productosInvolucrados.size
            if (cantidad == 2) {
                "Ambos productos contienen ${primera.ingredienteVisible}"
            } else {
                "Llevas $cantidad productos con ${primera.ingredienteVisible}"
            }
        } else {
            "Se repiten ${alertas.size} principios activos en esta venta"
        }
        val detalle = if (alertas.size == 1) {
            "${formatearProductosDuplicados(alertas.first().productosInvolucrados)} comparten este componente. Confirma con el cliente antes de cobrar."
        } else {
            val resumen = alertas.joinToString(" · ") {
                "${it.ingredienteVisible} (${formatearProductosDuplicados(it.productosInvolucrados)})"
            }
            "$resumen. Confirma con el cliente antes de cobrar."
        }
        val fondoTinte = EstiloApple.ambar.copy(alpha = if (FDColors.isDark) 0.11f else 0.08f)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoTarjeta)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(fondoTinte)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    EstiloApple.ambar.copy(alpha = 0.24f),
                                    EstiloApple.ambar.copy(alpha = 0.10f)
                                )
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.AlertCircle,
                        contentDescription = null,
                        tint = EstiloApple.ambar,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = titulo,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.15).sp
                        ),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = detalle,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        ),
                        color = EstiloApple.textoSecundario,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
        }
    }
}

private fun formatearProductosDuplicados(nombres: List<String>): String {
    return when (nombres.size) {
        0 -> ""
        1 -> nombres.first()
        2 -> "${nombres[0]} y ${nombres[1]}"
        else -> "${nombres.dropLast(1).joinToString(", ")} y ${nombres.last()}"
    }
}


/**
 * Aviso efímero de carrito vaciado con acción Deshacer (R33).
 *
 * Informa sin presionar: solo es visible cuando hay foto de carrito vaciado y el
 * carrito sigue vacío (entonces [onDeshacer] la restaura). La ✕ descarta la foto.
 * La ventana de 5 s vive en el coordinador, no en la apariencia.
 *
 * @param cantidadVaciada Unidades que quedaron en la foto, para el texto del aviso.
 * @param visible Si la foto sigue disponible y el carrito sigue vacío.
 * @param onDeshacer Restaura la foto sobre el carrito vacío.
 * @param onCerrar Descarta la foto sin restaurar.
 */
/**
 * Velo sereno sobre el panel mientras el cobro procesa: atenúa el mostrador y
 * absorbe los toques. La lógica ya bloquea cada mutación (R26); el velo solo
 * comunica que la canasta está congelada unos segundos.
 */
@Composable
private fun VeloCobroMostrador() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado.copy(alpha = 0.55f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                    do {
                        val evento = awaitPointerEvent()
                        evento.changes.forEach { it.consume() }
                    } while (evento.changes.any { it.pressed })
                }
            }
    )
}

@Composable
private fun PildoraDeshacerVaciarCarrito(
    cantidadVaciada: Int,
    visible: Boolean,
    onDeshacer: () -> Unit,
    onCerrar: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(200)) + slideInVertically(animationSpec = androidx.compose.animation.core.tween(240)) { it },
        exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(160)) + slideOutVertically(animationSpec = androidx.compose.animation.core.tween(180)) { it }
    ) {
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
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = EstiloApple.ambar,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "Carrito vaciado ($cantidadVaciada)",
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
                        onClick = onDeshacer,
                        shape = RoundedCornerShape(12.dp),
                        color = EstiloApple.acento.copy(alpha = 0.12f),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                "Deshacer",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.acento
                                )
                            )
                        }
                    }
                    IconButton(
                        onClick = onCerrar,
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

@Composable
private fun BarraBuscadorPos(
    busquedaTexto: String,
    buscando: Boolean,
    bloqueoMostrador: Boolean,
    tecladoEnPantallaPreferido: Boolean,
    tecladoTactilVisible: Boolean,
    campoBuscadorEnfocado: Boolean,
    focusRequesterBuscador: FocusRequester,
    onCampoBuscadorEnfocadoChange: (Boolean) -> Unit,
    onBusquedaChange: (String) -> Unit,
    onLimpiarBusqueda: () -> Unit,
    onMostrarResultadosBusquedaChange: (Boolean) -> Unit,
    onEjecutarEnter: () -> Unit,
    onAbrirTecladoTactil: () -> Unit,
    onEscapePressed: () -> Unit
) {
    var campoLocal by remember {
        mutableStateOf(TextFieldValue(busquedaTexto, TextRange(busquedaTexto.length)))
    }
    var ultimoTextoEnviado by remember { mutableStateOf(busquedaTexto) }
    val enviosPendientes = remember { ArrayDeque<String>() }
    val interactionSourceBuscador = remember { MutableInteractionSource() }

    LaunchedEffect(interactionSourceBuscador, tecladoEnPantallaPreferido, bloqueoMostrador) {
        if (!tecladoEnPantallaPreferido || bloqueoMostrador) return@LaunchedEffect
        interactionSourceBuscador.interactions.collect { inter ->
            if (inter is PressInteraction.Release) {
                onAbrirTecladoTactil()
            }
        }
    }

    // Protector del campo frente a la pistola: el escaneo no ensucia el
    // buscador ni abre el teclado virtual, y la escritura manual sigue igual.
    val protectorEscaner = remember {
        ProtectorCampoEscanerHid(esCodigoAceptado = ReglasEscanerHid::pareceCodigoDeBarras)
    }
    val alcanceEscaner = rememberCoroutineScope()

    fun emitirCambioTexto(nuevo: TextFieldValue) {
        campoLocal = nuevo
        if (nuevo.text != ultimoTextoEnviado) {
            ultimoTextoEnviado = nuevo.text
            enviosPendientes.addLast(nuevo.text)
            onBusquedaChange(nuevo.text)
            onMostrarResultadosBusquedaChange(nuevo.text.isNotBlank())
        }
    }

    LaunchedEffect(busquedaTexto) {
        val idx = enviosPendientes.indexOf(busquedaTexto)
        if (idx >= 0) {
            repeat(idx + 1) { enviosPendientes.removeFirst() }
        } else if (busquedaTexto != campoLocal.text) {
            ultimoTextoEnviado = busquedaTexto
            campoLocal = TextFieldValue(busquedaTexto, TextRange(busquedaTexto.length))
        }
    }

    val textoVisible = campoLocal.text
    val activo = textoVisible.isNotBlank() || tecladoTactilVisible || campoBuscadorEnfocado

    Surface(
        onClick = onAbrirTecladoTactil,
        enabled = !bloqueoMostrador,
        color = if (FDColors.isDark) Color(0xFF2C2C2E) else EstiloApple.fondoPista,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .onPreviewKeyEvent { evento ->
                if (evento.type == KeyEventType.KeyDown && evento.key == Key.Escape) {
                    onEscapePressed()
                    true
                } else false
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Buscar",
                tint = if (textoVisible.isNotBlank() || tecladoTactilVisible) EstiloApple.acento else EstiloApple.textoSecundario,
                modifier = Modifier.size(22.dp)
            )

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextFieldAutoAjustable(
                    value = campoLocal,
                    onValueChange = { nuevo ->
                        emitirCambioTexto(nuevo)
                    },
                    interactionSource = interactionSourceBuscador,
                    readOnly = false,
                    enabled = !bloqueoMostrador,
                    singleLine = true,
                    textStyle = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.textoTitulo
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Search
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequesterBuscador)
                        .onFocusChanged { focusState ->
                            onCampoBuscadorEnfocadoChange(focusState.isFocused)
                            if (focusState.isFocused && tecladoEnPantallaPreferido && !tecladoTactilVisible && !bloqueoMostrador) {
                                onAbrirTecladoTactil()
                            }
                        }
                        .onPreviewKeyEvent { evento ->
                            if (evento.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val unicode = evento.nativeKeyEvent.unicodeChar
                            if (unicode != 0 && !tecladoEnPantallaPreferido) {
                                val caracter = unicode.toChar()
                                if (ReglasEscanerHid.esCaracterDeCodigo(caracter)) {
                                    val decision = protectorEscaner.caracter(
                                        c = caracter,
                                        ahoraMs = SystemClock.uptimeMillis(),
                                        valorCampo = campoLocal.text
                                    )
                                    return@onPreviewKeyEvent when (decision) {
                                        is ProtectorCampoEscanerHid.Decision.Retener -> {
                                            // Queda retenido por si es ráfaga: si al
                                            // vencer la espera no llegó nada pegado,
                                            // era escritura humana y vuelve al campo.
                                            alcanceEscaner.launch {
                                                delay(ReglasEscanerHid.VENTANA_LIBERACION_MS)
                                                val salida = protectorEscaner.expirar(SystemClock.uptimeMillis())
                                                if (salida is ProtectorCampoEscanerHid.Decision.TextoHumano) {
                                                    emitirCambioTexto(
                                                        TextFieldValue(salida.texto, TextRange(salida.texto.length))
                                                    )
                                                }
                                            }
                                            true
                                        }
                                        is ProtectorCampoEscanerHid.Decision.Rafaga -> {
                                            emitirCambioTexto(
                                                TextFieldValue(decision.valorBase, TextRange(decision.valorBase.length))
                                            )
                                            true
                                        }
                                        is ProtectorCampoEscanerHid.Decision.TextoHumano -> {
                                            emitirCambioTexto(
                                                TextFieldValue(decision.texto, TextRange(decision.texto.length))
                                            )
                                            true
                                        }
                                        ProtectorCampoEscanerHid.Decision.DejarPasar -> false
                                    }
                                }
                            }
                            when (evento.key) {
                                Key.Enter, Key.NumPadEnter -> {
                                    if (campoLocal.text.isNotBlank()) {
                                        onEjecutarEnter()
                                        true
                                    } else {
                                        false
                                    }
                                }
                                Key.Escape -> {
                                    onEscapePressed()
                                    true
                                }
                                else -> {
                                    if (!tecladoEnPantallaPreferido) {
                                        false
                                    } else {
                                        when (evento.key) {
                                            Key.Backspace -> {
                                                val sel = campoLocal.selection
                                                val texto = campoLocal.text
                                                if (sel.start != sel.end) {
                                                    val min = minOf(sel.start, sel.end)
                                                    val max = maxOf(sel.start, sel.end)
                                                    val nuevo = texto.removeRange(min, max)
                                                    emitirCambioTexto(TextFieldValue(nuevo, TextRange(min)))
                                                } else if (sel.start > 0) {
                                                    val nuevo = texto.removeRange(sel.start - 1, sel.start)
                                                    emitirCambioTexto(TextFieldValue(nuevo, TextRange(sel.start - 1)))
                                                }
                                                true
                                            }
                                            Key.Delete -> {
                                                if (campoLocal.text.isNotEmpty()) {
                                                    enviosPendientes.clear()
                                                    ultimoTextoEnviado = ""
                                                    campoLocal = TextFieldValue("")
                                                    onLimpiarBusqueda()
                                                    onMostrarResultadosBusquedaChange(false)
                                                }
                                                true
                                            }
                                            Key.DirectionLeft -> {
                                                val pos = (campoLocal.selection.start - 1).coerceAtLeast(0)
                                                campoLocal = campoLocal.copy(selection = TextRange(pos))
                                                true
                                            }
                                            Key.DirectionRight -> {
                                                val pos = (campoLocal.selection.start + 1).coerceAtMost(campoLocal.text.length)
                                                campoLocal = campoLocal.copy(selection = TextRange(pos))
                                                true
                                            }
                                            else -> {
                                                val unicode = evento.nativeKeyEvent.unicodeChar
                                                if (unicode >= 32) {
                                                    val char = unicode.toChar().toString()
                                                    val sel = campoLocal.selection
                                                    val min = minOf(sel.start, sel.end).coerceIn(0, campoLocal.text.length)
                                                    val max = maxOf(sel.start, sel.end).coerceIn(min, campoLocal.text.length)
                                                    val nuevo = campoLocal.text.replaceRange(min, max, char)
                                                    emitirCambioTexto(TextFieldValue(nuevo, TextRange(min + char.length)))
                                                    true
                                                } else false
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    decorationBox = { innerTextField ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (textoVisible.isEmpty()) {
                                Box(modifier = Modifier.weight(1f)) {
                                    innerTextField()
                                    Text(
                                        text = "Buscar por nombre, principio activo o código...",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = EstiloApple.textoSecundario
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Box(modifier = Modifier.weight(1f, fill = false)) {
                                    innerTextField()
                                }
                            }
                        }
                    }
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (buscando) {
                    CargaApple(
                        color = EstiloApple.acento,
                        size = 18.dp,
                        strokeWidth = 2.dp
                    )
                } else if (textoVisible.isNotBlank()) {
                    IconButton(
                        onClick = {
                            enviosPendientes.clear()
                            ultimoTextoEnviado = ""
                            campoLocal = TextFieldValue("")
                            onLimpiarBusqueda()
                            onMostrarResultadosBusquedaChange(false)
                            try { focusRequesterBuscador.requestFocus() } catch (_: Exception) {}
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cancel,
                            contentDescription = "Limpiar búsqueda",
                            tint = EstiloApple.textoMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

            }
        }
    }
}


