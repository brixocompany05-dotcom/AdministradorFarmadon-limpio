package com.app.administradorfarmadon.soporte.ui.componentes

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.app.administradorfarmadon.soporte.modelo.PosicionChatGuardada
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.drawToBitmap
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ALTURA_DOCK_VIORA_DP
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.rememberPaddingInferiorTecladoViora
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.soporte.logica.SonidosSoporte
import com.app.administradorfarmadon.soporte.logica.SoporteUiState
import com.app.administradorfarmadon.soporte.modelo.SoporteCategorias
import com.app.administradorfarmadon.soporte.modelo.SoporteTicket
import com.app.administradorfarmadon.soporte.modelo.textoCabeceraAgente
import com.app.administradorfarmadon.soporte.modelo.textoEventoSistemaVisible
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Memoria de sesión para recordar si la persona arrastró manualmente la burbuja
 * y dónde la dejó (R33). Sin arrastre previo, descansa centrada arriba sin tapar
 * botones de acción en esquinas ni barras inferiores (R31/R32).
 */
private object PosicionBurbujaSoporte {
    var posicionManualUsuario by mutableStateOf(false)
    var enIzquierda by mutableStateOf(false)
    var fraccionY by mutableFloatStateOf(0f)
}

/** Referencia mutable sin recomposición para las dimensiones y posición ya colocada de la píldora. */
private class MedidasBurbujaRef(
    var anchoPx: Float = 0f,
    var altoPx: Float = 0f,
    var ultimaXPx: Float = 0f,
    var ultimaYPx: Float = 0f
)

/**
 * Burbuja flotante global de Soporte dentro del marco de trabajo (nunca cubre el Sidebar).
 *
 * Incluye:
 * - Memoria de lado/altura entre pantallas (R33).
 * - Elevación automática sobre el teclado iPadOS o del sistema.
 * - Selector rápido cuando hay 2 o más casos abiertos.
 * - Botón directo de llamada si la central publicó teléfono.
 * - Reacción limpia si el caso se resuelve/cierra mientras está abierto.
 */
@Composable
fun BurbujaFlotanteSoporte(
    uiState: SoporteUiState,
    onSeleccionarCaso: (SoporteTicket) -> Unit,
    onActualizarBorrador: (String) -> Unit,
    onEnviarMensaje: (String) -> Unit,
    onReintentarMensaje: (ticketId: String, clientMessageId: String) -> Unit,
    onMarcarLeido: () -> Unit,
    onEnviarCaptura: (ByteArray) -> Unit,
    onEnviarImagenConComentario: ((ByteArray, String) -> Unit)? = null,
    onLlamarCentral: () -> Unit,
    onIrASoporteCompleto: () -> Unit,
    modifier: Modifier = Modifier,
    onLimpiarError: () -> Unit = {},
    onAbrirAtajoModulo: (String) -> Unit = {},
    onDescartarCasoCerrado: () -> Unit = {},
    obtenerPosicionChat: (String) -> PosicionChatGuardada? = { null },
    onGuardarPosicionChat: (String, PosicionChatGuardada) -> Unit = { _, _ -> },
    evitarZonaInferiorDerecha: Boolean = false
) {
    val casosAbiertos = remember(uiState.tickets) { uiState.tickets.filter { it.puedeEscribir } }
    val caso = uiState.ticketSeleccionado?.takeIf { it.id == uiState.casoActivoParaBurbuja?.id || it.puedeEscribir }
        ?: uiState.casoActivoParaBurbuja
        ?: return

    val noLeidos = uiState.totalNoLeidos
    var expandida by rememberSaveable { mutableStateOf(false) }
    val noLeidosPorTicket = remember { mutableStateMapOf<String, Int>() }
    var inicializadoNoLeidosPorTicket by remember { mutableStateOf(false) }
    var ticketConMensajeRecienLlegadoId by rememberSaveable { mutableStateOf<String?>(null) }
    var ocultaTemporalmente by remember(caso.id) {
        mutableStateOf(
            com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
                .esBurbujaSoporteOculta(caso.id, noLeidos)
        )
    }
    var capturandoPantalla by remember { mutableStateOf(false) }
    var ocultandoParaCaptura by remember { mutableStateOf(false) }
    var cerrarEmojisSignal by remember { mutableIntStateOf(0) }
    var ultimoNoLeidosVisto by remember(caso.id) { mutableIntStateOf(noLeidos) }
    val scope = rememberCoroutineScope()
    val rootView = LocalView.current.rootView
    val contextLocal = androidx.compose.ui.platform.LocalContext.current
    var camaraInAppAbierta by remember { mutableStateOf(false) }
    var bitmapParaEditar by remember { mutableStateOf<Bitmap?>(null) }

    val launcherGaleria = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = leerUriComoBitmap(contextLocal, uri)
                if (bmp != null) bitmapParaEditar = bmp
            }
        }
    }

    val launcherPermisoCamara = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) {
            camaraInAppAbierta = true
        }
    }

    val abrirCamaraSeguro: () -> Unit = {
        val permisoOk = androidx.core.content.ContextCompat.checkSelfPermission(
            contextLocal,
            android.Manifest.permission.CAMERA
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (permisoOk) {
            camaraInAppAbierta = true
        } else {
            launcherPermisoCamara.launch(android.Manifest.permission.CAMERA)
        }
    }

    if (camaraInAppAbierta) {
        CamaraSoporteDialog(
            onCerrar = { camaraInAppAbierta = false },
            onFotoCapturada = { bmp ->
                camaraInAppAbierta = false
                bitmapParaEditar = bmp
            }
        )
    }

    bitmapParaEditar?.let { bmp ->
        EditorImagenSoporteDialog(
            bitmapInicial = bmp,
            onCancelar = { bitmapParaEditar = null },
            onEnviar = { bytes, explicacion ->
                bitmapParaEditar = null
                val conComentario = onEnviarImagenConComentario
                if (conComentario != null) {
                    conComentario(bytes, explicacion)
                } else {
                    onEnviarCaptura(bytes)
                }
            }
        )
    }

    // Rastrea qué conversación recibió un mensaje nuevo más recientemente para abrirla al desplegar.
    LaunchedEffect(uiState.tickets) {
        if (!inicializadoNoLeidosPorTicket) {
            uiState.tickets.forEach { noLeidosPorTicket[it.id] = it.mensajesSinLeerFarmacia }
            inicializadoNoLeidosPorTicket = true
            if (ticketConMensajeRecienLlegadoId == null) {
                val masRecienteSinLeer = uiState.tickets
                    .filter { it.puedeEscribir && it.mensajesSinLeerFarmacia > 0 }
                    .maxByOrNull { maxOf(it.actualizadoMs, it.fechaMs) }
                if (masRecienteSinLeer != null && (!expandida || masRecienteSinLeer.id != caso.id)) {
                    ticketConMensajeRecienLlegadoId = masRecienteSinLeer.id
                }
            }
        } else {
            val conIncremento = uiState.tickets.filter { ticket ->
                val previo = noLeidosPorTicket[ticket.id] ?: 0
                ticket.puedeEscribir && ticket.mensajesSinLeerFarmacia > previo
            }
            val masReciente = conIncremento.maxByOrNull { maxOf(it.actualizadoMs, it.fechaMs) }
            if (masReciente != null && (!expandida || masReciente.id != caso.id)) {
                ticketConMensajeRecienLlegadoId = masReciente.id
            }
            noLeidosPorTicket.clear()
            uiState.tickets.forEach { noLeidosPorTicket[it.id] = it.mensajesSinLeerFarmacia }
        }
    }

    // Si llega un mensaje nuevo de BRIXO mientras estaba oculta o minimizada, suena y vuelve a avisar.
    LaunchedEffect(noLeidos, caso.id) {
        if (noLeidos > ultimoNoLeidosVisto) {
            if (!expandida) {
                SonidosSoporte.emitirRecibido(rootView)
            }
            com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
                .limpiarBurbujaSoporteOculta()
            ocultaTemporalmente = false
        }
        ultimoNoLeidosVisto = noLeidos
    }

    LaunchedEffect(expandida) {
        if (expandida && ticketConMensajeRecienLlegadoId != null) {
            val objetivo = uiState.tickets.firstOrNull {
                it.id == ticketConMensajeRecienLlegadoId &&
                    it.puedeEscribir &&
                    it.mensajesSinLeerFarmacia > 0
            }
            ticketConMensajeRecienLlegadoId = null
            if (objetivo != null && uiState.ticketSeleccionado?.id != objetivo.id) {
                onSeleccionarCaso(objetivo)
            }
        }
    }

    LaunchedEffect(expandida, caso.id) {
        if (expandida) {
            val pendienteCambio = ticketConMensajeRecienLlegadoId != null &&
                ticketConMensajeRecienLlegadoId != caso.id
            if (!pendienteCambio) {
                if (uiState.ticketSeleccionado?.id != caso.id) {
                    onSeleccionarCaso(caso)
                }
                if (caso.mensajesSinLeerFarmacia > 0) {
                    onMarcarLeido()
                }
            }
        }
    }

    // Mientras exista una conversación activa (o recién cerrada por descartar),
    // la burbuja permanece visible aunque no haya respuestas nuevas sin leer;
    // la persona puede minimizarla con "×" y vuelve sola cuando soporte responde.
    if (ocultandoParaCaptura || (!expandida && ocultaTemporalmente)) return

    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current
    val tecladoPropioAbierto = controllerViora?.visible == true

    BackHandler(enabled = expandida) {
        if (tecladoPropioAbierto) {
            controllerViora?.cerrar()
            focusManager.clearFocus()
        } else {
            expandida = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        val density = LocalDensity.current
        val margenPx = with(density) { 16.dp.toPx() }
        val imeBottomPx = WindowInsets.ime.getBottom(density).toFloat()
        val tecladoExternoPx = if (tecladoPropioAbierto && !expandida) {
            with(density) { (controllerViora?.reservaAlturaDp ?: ALTURA_DOCK_VIORA_DP).toPx() }
        } else 0f
        val reservaInferiorPx = maxOf(imeBottomPx, tecladoExternoPx)

        val maxAnchoPx = with(density) { maxWidth.toPx() }
        val maxAltoPx = with(density) { maxHeight.toPx() }

        val medidasRef = remember { MedidasBurbujaRef() }
        var arrastrando by remember { mutableStateOf(false) }
        var dragX by remember { mutableFloatStateOf(0f) }
        var dragY by remember { mutableFloatStateOf(0f) }

        if (expandida) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {
                            when {
                                tecladoPropioAbierto -> {
                                    controllerViora?.cerrar()
                                    focusManager.clearFocus()
                                }
                                imeBottomPx > 0f -> focusManager.clearFocus()
                                else -> expandida = false
                            }
                        }
                    )
            )
        }

        val paddingTecladoViora = rememberPaddingInferiorTecladoViora()
        val anchoChat = (maxWidth - 32.dp).coerceAtMost(460.dp)
        val disponibleSobreTeclado = (maxHeight - paddingTecladoViora - 24.dp).coerceAtLeast(220.dp)
        val altoChat = (maxHeight * 0.74f).coerceIn(240.dp, 500.dp).coerceAtMost(disponibleSobreTeclado)
        val enIzquierda = PosicionBurbujaSoporte.enIzquierda

        AnimatedContent(
            targetState = expandida,
            transitionSpec = {
                (fadeIn(tween(170)) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                )) togetherWith (fadeOut(tween(120)) + scaleOut(targetScale = 0.95f))
            },
            label = "burbujaSoporteAnim",
            modifier = Modifier
                .graphicsLayer { alpha = if (capturandoPantalla) 0f else 1f }
                .then(
                    if (expandida) {
                        when {
                            enIzquierda -> Modifier
                                .align(Alignment.BottomStart)
                                .despejarTecladoViora()
                                .padding(start = 16.dp, bottom = 16.dp)
                            evitarZonaInferiorDerecha -> Modifier
                                .align(Alignment.BottomStart)
                                .despejarTecladoViora()
                                .padding(start = 16.dp, bottom = 16.dp)
                            else -> Modifier
                                .align(Alignment.BottomEnd)
                                .despejarTecladoViora()
                                .padding(end = 16.dp, bottom = 16.dp)
                        }
                    } else {
                        // Colocación síncrona en la primera pasada de layout: descansa abajo
                        // (y sube automáticamente encima del teclado cuando este se abre).
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val w = placeable.width.toFloat()
                            val h = placeable.height.toFloat()
                            val maxX = (maxAnchoPx - w - margenPx).coerceAtLeast(margenPx)
                            val maxY = (maxAltoPx - h - margenPx - reservaInferiorPx).coerceAtLeast(margenPx)
                            val rangoY = (maxY - margenPx).coerceAtLeast(1f)
                            medidasRef.anchoPx = w
                            medidasRef.altoPx = h
                            val targetX = when {
                                arrastrando -> dragX.coerceIn(margenPx, maxX)
                                !PosicionBurbujaSoporte.posicionManualUsuario ->
                                    if (evitarZonaInferiorDerecha) margenPx else maxX
                                PosicionBurbujaSoporte.enIzquierda -> margenPx
                                else -> maxX
                            }
                            val enEsquinaCobrarPos = !arrastrando && evitarZonaInferiorDerecha && !PosicionBurbujaSoporte.enIzquierda
                            val targetY = when {
                                arrastrando -> dragY.coerceIn(margenPx, maxY)
                                !PosicionBurbujaSoporte.posicionManualUsuario -> maxY
                                enEsquinaCobrarPos -> {
                                    val maxYSeguraPos = (maxAltoPx * 0.16f).coerceIn(margenPx, maxY)
                                    val rangoPos = (maxYSeguraPos - margenPx).coerceAtLeast(1f)
                                    (margenPx + PosicionBurbujaSoporte.fraccionY * rangoPos).coerceIn(margenPx, maxYSeguraPos)
                                }
                                else -> (margenPx + PosicionBurbujaSoporte.fraccionY * rangoY).coerceIn(margenPx, maxY)
                            }
                            medidasRef.ultimaXPx = targetX
                            medidasRef.ultimaYPx = targetY
                            layout(placeable.width, placeable.height) {
                                placeable.placeRelative(targetX.roundToInt(), targetY.roundToInt())
                            }
                        }
                    }
                )
        ) { abierta ->
            if (!abierta) {
                val nombreInterlocutor = caso.responsableAgenteNombre.trim().ifBlank { "Brixo Soporte" }
                val subtituloLimpio = when {
                    noLeidos > 0 -> if (noLeidos == 1) "Nuevo mensaje" else "$noLeidos mensajes nuevos"
                    casosAbiertos.size > 1 -> "${casosAbiertos.size} chats activos"
                    caso.estaResuelto -> "Caso resuelto"
                    else -> "Chat activo"
                }

                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .pointerInput(maxAnchoPx, maxAltoPx) {
                            detectDragGestures(
                                onDragStart = {
                                    dragX = medidasRef.ultimaXPx
                                    dragY = medidasRef.ultimaYPx
                                    arrastrando = true
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val maxX = (maxAnchoPx - medidasRef.anchoPx - margenPx).coerceAtLeast(margenPx)
                                    val maxY = (maxAltoPx - medidasRef.altoPx - margenPx).coerceAtLeast(margenPx)
                                    dragX = (dragX + dragAmount.x).coerceIn(margenPx, maxX)
                                    dragY = (dragY + dragAmount.y).coerceIn(margenPx, maxY)
                                },
                                onDragEnd = {
                                    val maxY = (maxAltoPx - medidasRef.altoPx - margenPx).coerceAtLeast(margenPx)
                                    val rangoY = (maxY - margenPx).coerceAtLeast(1f)
                                    val izq = dragX + medidasRef.anchoPx / 2f < maxAnchoPx / 2f
                                    PosicionBurbujaSoporte.posicionManualUsuario = true
                                    PosicionBurbujaSoporte.enIzquierda = izq
                                    PosicionBurbujaSoporte.fraccionY = ((dragY - margenPx) / rangoY).coerceIn(0f, 1f)
                                    arrastrando = false
                                },
                                onDragCancel = { arrastrando = false }
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 8.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .toqueApple { expandida = true }
                                .padding(end = 4.dp)
                        ) {
                            AvatarSoporteIaAnimado(
                                nombreAgente = nombreInterlocutor,
                                tieneNoLeidos = noLeidos > 0,
                                tamano = 36.dp
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = nombreInterlocutor,
                                    color = EstiloApple.textoTitulo,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtituloLimpio,
                                    color = if (noLeidos > 0) EstiloApple.acento else EstiloApple.textoSecundario,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .toqueApple {
                                    com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
                                        .ocultarBurbujaSoporte(caso.id, noLeidos)
                                    ocultaTemporalmente = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Ocultar burbuja",
                                tint = EstiloApple.textoMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            } else {
                val mensajes = uiState.mensajesCombinados
                val posGuardadaInicial = remember(caso.id) { obtenerPosicionChat(caso.id) }
                val listState = remember(caso.id) {
                    if (posGuardadaInicial != null && !posGuardadaInicial.estabaAlFinal) {
                        LazyListState(
                            firstVisibleItemIndex = posGuardadaInicial.itemIndex,
                            firstVisibleItemScrollOffset = posGuardadaInicial.itemScrollOffset
                        )
                    } else {
                        LazyListState()
                    }
                }
                val ahoraRelojMs by produceState(initialValue = HoraServidor.ahoraMs(), key1 = caso.id) {
                    while (true) {
                        value = HoraServidor.ahoraMs()
                        delay(3000L)
                    }
                }
                val agenteEnLinea = caso.estaAgenteEnLineaAhora(ahoraRelojMs)
                val agenteEscribiendo = caso.estaAgenteEscribiendoAhora(ahoraRelojMs)
                val clavesVistas = remember(caso.id) { mutableStateMapOf<String, Boolean>() }
                var ultimoMensajeSonado by remember(caso.id) { mutableStateOf<String?>(null) }
                var nuevosSinVer by remember(caso.id) { mutableIntStateOf(0) }
                var restauracionBurbuja by remember(caso.id) { mutableStateOf(false) }
                var anclarAlFondoTrasApertura by remember(caso.id) { mutableStateOf(false) }
                var conteoMensajesPrevio by remember(caso.id) { mutableIntStateOf(0) }

                val alFinalLista by remember {
                    derivedStateOf {
                        !listState.canScrollForward
                    }
                }

                // Restaura última posición exacta al abrir la burbuja (o baja al último mensaje si estaba al final / es primera apertura).
                LaunchedEffect(caso.id, mensajes.isNotEmpty(), uiState.mensajesListos) {
                    if (!uiState.mensajesListos || mensajes.isEmpty() || restauracionBurbuja) return@LaunchedEffect
                    withFrameNanos { }
                    val ultimoIdx = (listState.layoutInfo.totalItemsCount - 1)
                        .coerceAtLeast((mensajes.size - 1 + if (agenteEscribiendo) 1 else 0).coerceAtLeast(0))
                    val guardada = obtenerPosicionChat(caso.id)
                    if (guardada != null && !guardada.estabaAlFinal) {
                        val anchorIdx = guardada.anchorKey?.let { buscada ->
                            val pos = mensajes.indexOfFirst { it.clientMessageId.ifBlank { it.id } == buscada }
                            if (pos >= 0) pos else null
                        } ?: guardada.itemIndex.coerceIn(0, ultimoIdx)
                        listState.scrollToItem(index = anchorIdx, scrollOffset = guardada.itemScrollOffset)
                    } else {
                        anclarAlFondoTrasApertura = true
                        listState.desplazarAlFondoReal(ultimoIdx)
                    }
                    conteoMensajesPrevio = mensajes.size
                    restauracionBurbuja = true
                }

                // Mantiene el fondo exacto durante la transición inicial de apertura si algún adjunto o botón crece tras el primer frame.
                LaunchedEffect(caso.id, anclarAlFondoTrasApertura) {
                    if (!anclarAlFondoTrasApertura) return@LaunchedEffect
                    kotlinx.coroutines.withTimeoutOrNull(550L) {
                        snapshotFlow {
                            Triple(
                                listState.canScrollForward,
                                listState.layoutInfo.totalItemsCount,
                                listState.isScrollInProgress
                            )
                        }.collect { (puedeAvanzar, totalItems, tocandoUsuario) ->
                            if (tocandoUsuario) {
                                anclarAlFondoTrasApertura = false
                                return@collect
                            }
                            if (puedeAvanzar && totalItems > 0) {
                                listState.scrollToItem(index = (totalItems - 1).coerceAtLeast(0), scrollOffset = 100_000)
                            }
                        }
                    }
                    anclarAlFondoTrasApertura = false
                }

                val mensajesRef by rememberUpdatedState(mensajes)
                val guardarPosRef by rememberUpdatedState(onGuardarPosicionChat)
                val restauracionRef by rememberUpdatedState(restauracionBurbuja)
                val casoIdRef by rememberUpdatedState(caso.id)
                LaunchedEffect(caso.id, restauracionBurbuja) {
                    if (!restauracionBurbuja) return@LaunchedEffect
                    snapshotFlow {
                        Triple(
                            listState.firstVisibleItemIndex,
                            listState.firstVisibleItemScrollOffset,
                            !listState.canScrollForward
                        )
                    }.collect { (idx, off, alFin) ->
                        if (mensajesRef.isEmpty()) return@collect
                        val anchorKey = mensajesRef.getOrNull(idx)?.let { it.clientMessageId.ifBlank { it.id } }
                        guardarPosRef(
                            casoIdRef,
                            PosicionChatGuardada(
                                itemIndex = idx,
                                itemScrollOffset = off,
                                anchorKey = anchorKey,
                                estabaAlFinal = alFin
                            )
                        )
                    }
                }
                DisposableEffect(caso.id) {
                    onDispose {
                        if (!restauracionRef || mensajesRef.isEmpty()) return@onDispose
                        val idx = listState.firstVisibleItemIndex
                        val anchorKey = mensajesRef.getOrNull(idx)?.let { it.clientMessageId.ifBlank { it.id } }
                        guardarPosRef(
                            casoIdRef,
                            PosicionChatGuardada(
                                itemIndex = idx,
                                itemScrollOffset = listState.firstVisibleItemScrollOffset,
                                anchorKey = anchorKey,
                                estabaAlFinal = !listState.canScrollForward
                            )
                        )
                    }
                }

                LaunchedEffect(alFinalLista) {
                    if (alFinalLista && nuevosSinVer != 0) nuevosSinVer = 0
                }
                LaunchedEffect(alFinalLista, caso.mensajesSinLeerFarmacia) {
                    if (alFinalLista && caso.mensajesSinLeerFarmacia > 0) onMarcarLeido()
                }
                LaunchedEffect(tecladoPropioAbierto) {
                    if (tecladoPropioAbierto && alFinalLista && mensajes.isNotEmpty()) {
                        delay(170L)
                        val ultimoIndice = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                        listState.desplazarAlFondoReal(ultimoIndice)
                    }
                }

                LaunchedEffect(mensajes.size, caso.id, agenteEscribiendo, restauracionBurbuja) {
                    if (!restauracionBurbuja || mensajes.isEmpty()) return@LaunchedEffect
                    val ultimo = mensajes.last()
                    val claveUltimo = ultimo.clientMessageId.ifBlank { ultimo.id }
                    if (ultimoMensajeSonado != null && ultimoMensajeSonado != claveUltimo &&
                        !ultimo.esDeFarmacia && !ultimo.esSistema
                    ) {
                        SonidosSoporte.emitirRecibido(rootView)
                    }
                    ultimoMensajeSonado = claveUltimo
                    val crecio = mensajes.size > conteoMensajesPrevio
                    conteoMensajesPrevio = mensajes.size
                    val ultimoIndice = (listState.layoutInfo.totalItemsCount - 1)
                        .coerceAtLeast((mensajes.size - 1 + if (agenteEscribiendo) 1 else 0).coerceAtLeast(0))
                    if (ultimo.esDeFarmacia && crecio) {
                        nuevosSinVer = 0
                        listState.desplazarAlFondoReal(ultimoIndice)
                    } else if (alFinalLista) {
                        nuevosSinVer = 0
                        listState.animateScrollToItem(index = ultimoIndice, scrollOffset = 100_000)
                    } else if (crecio) {
                        nuevosSinVer = (nuevosSinVer + 1).coerceAtLeast(1)
                    }
                }

                var mostrandoListaChats by remember(expandida) { mutableStateOf(false) }

                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .width(anchoChat)
                        .height(altoChat)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {}
                        )
                ) {
                    if (mostrandoListaChats && casosAbiertos.size > 1) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Conversaciones (${casosAbiertos.size})",
                                    color = EstiloApple.textoTitulo,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(EstiloApple.fondoPista)
                                        .toqueApple { expandida = false },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimizar", tint = EstiloApple.textoSecundario, modifier = Modifier.size(18.dp))
                                }
                            }
                            LineaFina()
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                itemsIndexed(casosAbiertos, key = { _, t -> t.id }) { idx, item ->
                                    val activo = item.id == caso.id
                                    val tituloCaso = item.asunto.ifBlank { SoporteCategorias.etiqueta(item.categoria) }
                                    val agenteCaso = item.responsableAgenteNombre.trim().ifBlank { "Brixo Soporte" }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                ticketConMensajeRecienLlegadoId = null
                                                onSeleccionarCaso(item)
                                                mostrandoListaChats = false
                                            }
                                            .background(if (activo) EstiloApple.acento.copy(alpha = 0.08f) else Color.Transparent)
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        AvatarSoporteIaAnimado(
                                            nombreAgente = agenteCaso,
                                            tieneNoLeidos = item.mensajesSinLeerFarmacia > 0,
                                            tamano = 40.dp
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = tituloCaso,
                                                color = EstiloApple.textoTitulo,
                                                fontSize = 14.sp,
                                                fontWeight = if (activo || item.mensajesSinLeerFarmacia > 0) FontWeight.Bold else FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = agenteCaso,
                                                color = EstiloApple.textoSecundario,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (item.mensajesSinLeerFarmacia > 0) {
                                            Surface(shape = CircleShape, color = EstiloApple.acento) {
                                                Text(
                                                    text = item.mensajesSinLeerFarmacia.toString(),
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (idx < casosAbiertos.lastIndex) {
                                        LineaFina()
                                    }
                                }
                            }
                        }
                    } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // ── Cabecera limpia estilo Messenger ──
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (casosAbiertos.size > 1) {
                                val otrosNoLeidos = casosAbiertos.any { it.id != caso.id && it.mensajesSinLeerFarmacia > 0 }
                                Box {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(EstiloApple.fondoPista)
                                            .toqueApple { mostrandoListaChats = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Ver conversaciones",
                                            tint = EstiloApple.textoTitulo,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    if (otrosNoLeidos) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(EstiloApple.acento)
                                        )
                                    }
                                }
                            }
                            AvatarSoporteIaAnimado(
                                nombreAgente = caso.responsableAgenteNombre,
                                tieneNoLeidos = caso.mensajesSinLeerFarmacia > 0,
                                tamano = 34.dp
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                val tituloCabecera = caso.asunto.ifBlank { "Soporte activo" }
                                var tamanoTituloSp by remember(tituloCabecera) { mutableStateOf(14f) }
                                Text(
                                    text = tituloCabecera,
                                    color = EstiloApple.textoTitulo,
                                    fontSize = tamanoTituloSp.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { resultado ->
                                        if (resultado.didOverflowWidth && tamanoTituloSp > 10.5f) {
                                            tamanoTituloSp = (tamanoTituloSp - 0.5f).coerceAtLeast(10.5f)
                                        }
                                    }
                                )
                                Text(
                                    text = textoCabeceraAgente(
                                        ticket = caso,
                                        agenteEnLinea = agenteEnLinea,
                                        agenteEscribiendo = agenteEscribiendo,
                                        incluirSede = false
                                    ),
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (uiState.canalesOficiales.tieneTelefono) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(EstiloApple.fondoPista)
                                        .toqueApple(onClick = onLlamarCentral),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Llamar", tint = EstiloApple.textoTitulo, modifier = Modifier.size(15.dp))
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .toqueApple {
                                        expandida = false
                                        onIrASoporteCompleto()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.OpenInFull, contentDescription = "Abrir soporte completo", tint = EstiloApple.textoSecundario, modifier = Modifier.size(15.dp))
                            }

                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .toqueApple { expandida = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimizar", tint = EstiloApple.textoSecundario, modifier = Modifier.size(18.dp))
                            }
                        }

                        LineaFina()

                        BannerConexionSoporte(
                            hayInternet = uiState.hayInternet,
                            cantidadEnCola = uiState.cantidadEnColaRed
                        )

                        // ── Mensajes ──
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(EstiloApple.fondoLienzoInterior)
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                        cerrarEmojisSignal++
                                    }
                                }
                        ) {
                            LazyColumn(
                                state = listState,
                                flingBehavior = recuerdoFlingAppleSuave(),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(
                                    mensajes,
                                    key = { _, m -> m.clientMessageId.ifBlank { m.id } },
                                    contentType = { _, m ->
                                        when {
                                            m.esSistema -> "sistema"
                                            m.esDeFarmacia -> "propio"
                                            else -> "soporte"
                                        }
                                    }
                                ) { _, m ->
                                    val claveMsg = m.clientMessageId.ifBlank { m.id }
                                    val animarEntrada = remember(claveMsg) {
                                        val esNuevo = uiState.mensajesListos && claveMsg !in clavesVistas
                                        clavesVistas[claveMsg] = true
                                        esNuevo
                                    }
                                    val hora = remember(m.fechaMs) {
                                        if (m.fechaMs > 0L) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.fechaMs)) else ""
                                    }
                                    AparicionSuave(animar = animarEntrada && !m.esDeFarmacia) {
                                        when {
                                            m.esSistema -> EventoSistemaChat(
                                                texto = textoEventoSistemaVisible(m, caso.responsableAgenteNombre),
                                                hora = hora
                                            )
                                            m.esDeFarmacia -> BurbujaMensajePropio(
                                                mensaje = m.texto,
                                                hora = hora,
                                                estadoLectura = textoEstadoEnvioSoporte(m.estadoLectura),
                                                tieneError = m.tieneError,
                                                onReintentar = { onReintentarMensaje(caso.id, m.clientMessageId) },
                                                archivoUrl = m.archivoUrl,
                                                citaAutor = if (m.replyToEmisor.equals("FARMACIA", true)) "Tú" else m.replyToAutorNombre,
                                                citaTexto = m.replyToTexto,
                                                onClickCita = {
                                                    val refId = m.replyToMessageId
                                                    val dest = mensajes.indexOfFirst { it.clientMessageId == refId || it.id == refId }
                                                    if (dest >= 0) scope.launch { listState.animateScrollToItem(dest) }
                                                }
                                            )
                                            else -> BurbujaRespuestaSoporte(
                                                autor = m.autorNombre.ifBlank { "Soporte BRIXO" },
                                                respuesta = m.texto,
                                                hora = hora,
                                                mostrarAutor = false,
                                                archivoUrl = m.archivoUrl,
                                                citaAutor = if (m.replyToEmisor.equals("FARMACIA", true)) "Tú" else m.replyToAutorNombre,
                                                citaTexto = m.replyToTexto,
                                                onClickCita = {
                                                    val refId = m.replyToMessageId
                                                    val dest = mensajes.indexOfFirst { it.clientMessageId == refId || it.id == refId }
                                                    if (dest >= 0) scope.launch { listState.animateScrollToItem(dest) }
                                                },
                                                accionRuta = m.accionRuta,
                                                accionEtiqueta = m.accionEtiqueta,
                                                onEjecutarAtajo = { ruta ->
                                                    expandida = false
                                                    onAbrirAtajoModulo(ruta)
                                                }
                                            )
                                        }
                                    }
                                }
                                if (agenteEscribiendo) {
                                    item(key = "indicador_escribiendo_burbuja", contentType = "escribiendo") {
                                        AparicionSuave(animar = true) {
                                            BurbujaEscribiendoSoporte(
                                                autor = caso.responsableAgenteNombre.ifBlank { "Soporte BRIXO" }
                                            )
                                        }
                                    }
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = !alFinalLista && nuevosSinVer > 0,
                                enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.88f),
                                exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.88f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            ) {
                                Surface(
                                    color = EstiloApple.acento,
                                    shape = CircleShape,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.toqueApple {
                                        nuevosSinVer = 0
                                        scope.launch {
                                            val ultimo = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                            if (listState.layoutInfo.totalItemsCount > 0) {
                                                listState.animateScrollToItem(index = ultimo, scrollOffset = 100_000)
                                            }
                                        }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Ir abajo",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (nuevosSinVer == 1) "Nuevo" else "$nuevosSinVer nuevos",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        // ── Aviso honesto de error sin silenciar fallas (R3 · R19) ──
                        uiState.error?.takeIf { it.isNotBlank() }?.let { msgError ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(EstiloApple.rojo.copy(alpha = 0.10f))
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = msgError,
                                    color = EstiloApple.rojo,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cerrar aviso",
                                    tint = EstiloApple.rojo,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .toqueApple(onClick = onLimpiarError)
                                )
                            }
                        }

                        // ── Pie: escritura o aviso limpio con salida si el caso se resolvió ──
                        if (!caso.puedeEscribir) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(EstiloApple.verde.copy(alpha = 0.08f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (caso.estaCerradoDefinitivo) "Solicitud cerrada · historial guardado" else "Caso resuelto · historial guardado",
                                    color = EstiloApple.verde,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(EstiloApple.fondoTarjeta)
                                            .toqueApple {
                                                expandida = false
                                                onDescartarCasoCerrado()
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Listo",
                                            color = EstiloApple.textoTitulo,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(EstiloApple.acento)
                                            .toqueApple {
                                                expandida = false
                                                onDescartarCasoCerrado()
                                                onIrASoporteCompleto()
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Nueva consulta",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        } else {
                            BarraEntradaChat(
                                textoInput = uiState.borradorActivo,
                                cargando = false,
                                onTextoInputChange = onActualizarBorrador,
                                onEnviar = {
                                    val texto = uiState.borradorActivo.trim()
                                    if (texto.isNotBlank()) {
                                        onActualizarBorrador("")
                                        onEnviarMensaje(texto)
                                    }
                                },
                                aplicarImePadding = false,
                                onTomarCaptura = {
                                    scope.launch {
                                        SonidosSoporte.emitirCaptura(rootView)
                                        capturandoPantalla = true
                                        ocultandoParaCaptura = true
                                        withFrameNanos { }
                                        withFrameNanos { }
                                        val bytes = capturarVistaComoJpeg(rootView)
                                        ocultandoParaCaptura = false
                                        capturandoPantalla = false
                                        if (bytes != null) onEnviarCaptura(bytes)
                                    }
                                },
                                capturando = capturandoPantalla,
                                onAbrirCamara = abrirCamaraSeguro,
                                onAbrirGaleria = {
                                    launcherGaleria.launch(
                                        androidx.activity.result.PickVisualMediaRequest(
                                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                },
                                cerrarEmojisSignal = cerrarEmojisSignal
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

private suspend fun capturarVistaComoJpeg(rootView: android.view.View): ByteArray? = try {
    val bmpOriginal = rootView.drawToBitmap()
    withContext(Dispatchers.Default) {
        val maxAncho = 960
        val bmp = if (bmpOriginal.width > maxAncho) {
            val ratio = maxAncho.toFloat() / bmpOriginal.width.toFloat()
            val alto = (bmpOriginal.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bmpOriginal, maxAncho, alto, true)
        } else {
            bmpOriginal
        }
        try {
            ByteArrayOutputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 78, out)
                out.toByteArray()
            }
        } finally {
            if (bmp !== bmpOriginal) bmp.recycle()
            bmpOriginal.recycle()
        }
    }
} catch (_: Exception) {
    null
}

private suspend fun leerUriComoBitmap(context: android.content.Context, uri: android.net.Uri): Bitmap? = try {
    withContext(Dispatchers.IO) {
        val optsBounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            android.graphics.BitmapFactory.decodeStream(stream, null, optsBounds)
        }
        val origW = optsBounds.outWidth
        val origH = optsBounds.outHeight
        if (origW <= 0 || origH <= 0) return@withContext null

        var inSample = 1
        val maxObjetivo = 1280
        while (origW / (inSample * 2) >= maxObjetivo || origH / (inSample * 2) >= maxObjetivo) {
            inSample *= 2
        }

        val optsDecode = android.graphics.BitmapFactory.Options().apply { inSampleSize = inSample }
        val decodificado = context.contentResolver.openInputStream(uri)?.use { stream ->
            android.graphics.BitmapFactory.decodeStream(stream, null, optsDecode)
        } ?: return@withContext null

        val gradosRotacion = try {
            context.contentResolver.openInputStream(uri)?.use { exifStream ->
                val exif = android.media.ExifInterface(exifStream)
                when (exif.getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL
                )) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }

        if (gradosRotacion != 0f) {
            val matrix = android.graphics.Matrix().apply { postRotate(gradosRotacion) }
            val rotado = Bitmap.createBitmap(decodificado, 0, 0, decodificado.width, decodificado.height, matrix, true)
            if (rotado !== decodificado) decodificado.recycle()
            rotado
        } else {
            decodificado
        }
    }
} catch (_: Exception) {
    null
}

@Composable
private fun AvatarSoporteIaAnimado(
    nombreAgente: String,
    tieneNoLeidos: Boolean,
    tamano: androidx.compose.ui.unit.Dp = 38.dp
) {
    val inicial = remember(nombreAgente) {
        nombreAgente.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "B"
    }
    val orbBrush = remember {
        androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(
                Color(0xFF334155),
                Color(0xFF4F46E5),
                Color(0xFF0F172A)
            )
        )
    }

    Box(modifier = Modifier.size(tamano)) {
        Box(
            modifier = Modifier
                .size(tamano)
                .clip(CircleShape)
                .background(orbBrush),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = inicial,
                color = Color.White,
                fontSize = (tamano.value * 0.46f).sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp
            )
        }
        if (tieneNoLeidos) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoTarjeta)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.acento)
            )
        }
    }
}
