package com.app.administradorfarmadon.soporte.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaPopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PopoverAncladoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.anclaMenu
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.MessageSquare
import compose.icons.feathericons.MoreHorizontal
import compose.icons.feathericons.Plus
import com.app.administradorfarmadon.soporte.logica.SonidosSoporte
import com.app.administradorfarmadon.soporte.modelo.CitaRespuestaSoporte
import com.app.administradorfarmadon.soporte.modelo.MensajeSoporte
import com.app.administradorfarmadon.soporte.modelo.PosicionChatGuardada
import com.app.administradorfarmadon.soporte.modelo.SoporteEstado
import com.app.administradorfarmadon.soporte.modelo.SoporteTicket
import com.app.administradorfarmadon.soporte.modelo.textoCabeceraAgente
import com.app.administradorfarmadon.soporte.modelo.textoEventoSistemaVisible
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Panel derecho del módulo Soporte: la conversación con la central.
 *
 * Es una tarjeta blanca sobre el fondo gris agrupado, con la misma altura que
 * la bandeja de solicitudes. Arriba, el encabezado del caso (asunto, código y
 * acciones); en el medio, los mensajes con burbujas de iOS; abajo, la barra de
 * escritura (o el aviso de que el caso ya se cerró).
 *
 * @param ticket Caso abierto (null si todavía no se eligió ninguno).
 * @param mensajes Historial real y ordenado del caso.
 * @param textoInput Lo que la persona está escribiendo.
 * @param cargandoEnvio true mientras el mensaje se está enviando.
 * @param mensajesListos true cuando ya llegó la primera foto del servidor.
 * @param casoNoDisponible true si el caso abierto ya no existe.
 * @param cargandoLista true mientras se cargan las solicitudes.
 * @param onTextoInputChange Aviso con el texto nuevo.
 * @param onEnviar Aviso al enviar el mensaje.
 * @param onReintentarMensaje Aviso al reintentar un envío fallido.
 * @param onRecargarChat Aviso al volver a pedir la conversación.
 * @param onMarcarLeido Aviso al marcar lo visto como leído.
 * @param onAbrirReporte Aviso al abrir el reporte de un problema.
 * @param onContactarWhatsApp Aviso al abrir el canal de WhatsApp del caso.
 * @param onNuevaConsulta Aviso al crear una solicitud nueva.
 * @param onVolverSolicitudes Aviso al volver a la bandeja.
 * @param mostrarVolver true en pantallas angostas, donde el chat ocupa todo.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun ConversacionSoporteApple(
    ticket: SoporteTicket?,
    mensajes: List<MensajeSoporte>,
    textoInput: String,
    cargandoEnvio: Boolean,
    mensajesListos: Boolean,
    casoNoDisponible: Boolean,
    cargandoLista: Boolean,
    onTextoInputChange: (String) -> Unit,
    onEnviar: () -> Unit,
    onReintentarMensaje: (ticketId: String, clientMessageId: String) -> Unit,
    onRecargarChat: () -> Unit,
    onMarcarLeido: () -> Unit,
    onAbrirReporte: () -> Unit,
    onContactarWhatsApp: (String) -> Unit,
    onNuevaConsulta: () -> Unit,
    onVolverSolicitudes: () -> Unit,
    mostrarVolver: Boolean,
    onEnviarDiagnostico: () -> Unit = {},
    embebida: Boolean = false,
    hayInternet: Boolean = true,
    cantidadEnColaRed: Int = 0,
    citandoActivo: CitaRespuestaSoporte? = null,
    onCitarMensaje: (MensajeSoporte) -> Unit = {},
    onCancelarCita: () -> Unit = {},
    posicionGuardada: PosicionChatGuardada? = null,
    onGuardarPosicion: (PosicionChatGuardada) -> Unit = {},
    onAbrirAtajoModulo: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val contenedor: @Composable (@Composable () -> Unit) -> Unit = { contenido ->
        if (embebida) {
            Box(modifier = modifier.fillMaxWidth().wrapContentHeight()) { contenido() }
        } else {
            Surface(
                modifier = modifier.fillMaxWidth().wrapContentHeight(),
                color = EstiloApple.fondoLienzoInterior,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
            ) { contenido() }
        }
    }

    contenedor {
        when {
            ticket != null -> ConversacionActiva(
                ticket = ticket,
                mensajes = mensajes,
                textoInput = textoInput,
                cargandoEnvio = cargandoEnvio,
                mensajesListos = mensajesListos,
                hayInternet = hayInternet,
                cantidadEnColaRed = cantidadEnColaRed,
                citandoActivo = citandoActivo,
                onCitarMensaje = onCitarMensaje,
                onCancelarCita = onCancelarCita,
                posicionGuardada = posicionGuardada,
                onGuardarPosicion = onGuardarPosicion,
                onTextoInputChange = onTextoInputChange,
                onEnviar = onEnviar,
                onReintentarMensaje = onReintentarMensaje,
                onRecargarChat = onRecargarChat,
                onMarcarLeido = onMarcarLeido,
                onAbrirReporte = onAbrirReporte,
                onContactarWhatsApp = onContactarWhatsApp,
                onNuevaConsulta = onNuevaConsulta,
                onEnviarDiagnostico = onEnviarDiagnostico,
                mostrarVolver = mostrarVolver,
                onVolverSolicitudes = onVolverSolicitudes,
                onAbrirAtajoModulo = onAbrirAtajoModulo
            )

            casoNoDisponible -> ConversacionNoDisponible(onVolverSolicitudes = onVolverSolicitudes)

            else -> ConversacionVacia(cargandoLista = cargandoLista, onNuevaConsulta = onNuevaConsulta)
        }
    }
}

/**
 * Conversación abierta: encabezado, historial y barra de escritura.
 */
@Composable
private fun ConversacionActiva(
    ticket: SoporteTicket,
    mensajes: List<MensajeSoporte>,
    textoInput: String,
    cargandoEnvio: Boolean,
    mensajesListos: Boolean,
    hayInternet: Boolean,
    cantidadEnColaRed: Int,
    citandoActivo: CitaRespuestaSoporte?,
    onCitarMensaje: (MensajeSoporte) -> Unit,
    onCancelarCita: () -> Unit,
    posicionGuardada: PosicionChatGuardada?,
    onGuardarPosicion: (PosicionChatGuardada) -> Unit,
    onTextoInputChange: (String) -> Unit,
    onEnviar: () -> Unit,
    onReintentarMensaje: (String, String) -> Unit,
    onRecargarChat: () -> Unit,
    onMarcarLeido: () -> Unit,
    onAbrirReporte: () -> Unit,
    onContactarWhatsApp: (String) -> Unit,
    onNuevaConsulta: () -> Unit,
    onEnviarDiagnostico: () -> Unit = {},
    mostrarVolver: Boolean,
    onVolverSolicitudes: () -> Unit,
    onAbrirAtajoModulo: (String) -> Unit = {}
) {
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current
    val ahoraRelojMs by produceState(initialValue = HoraServidor.ahoraMs(), key1 = ticket.id) {
        while (true) {
            value = HoraServidor.ahoraMs()
            delay(3000L)
        }
    }
    val agenteEnLinea = ticket.estaAgenteEnLineaAhora(ahoraRelojMs)
    val agenteEscribiendo = ticket.estaAgenteEscribiendoAhora(ahoraRelojMs)

    Column(modifier = Modifier.fillMaxWidth().wrapContentHeight()) {

        // ── 1. ENCABEZADO DEL CASO ──
        EncabezadoConversacion(
            ticket = ticket,
            agenteEnLinea = agenteEnLinea,
            agenteEscribiendo = agenteEscribiendo,
            mostrarVolver = mostrarVolver,
            onVolver = onVolverSolicitudes,
            onAbrirReporte = onAbrirReporte,
            onContactarWhatsApp = onContactarWhatsApp,
            onEnviarDiagnostico = onEnviarDiagnostico,
            cargandoEnvio = cargandoEnvio
        )

        BannerConexionSoporte(
            hayInternet = hayInternet,
            cantidadEnCola = cantidadEnColaRed
        )

        // ── 2. HISTORIAL ──
        val listState = remember(ticket.id) {
            if (posicionGuardada != null && !posicionGuardada.estabaAlFinal) {
                LazyListState(
                    firstVisibleItemIndex = posicionGuardada.itemIndex,
                    firstVisibleItemScrollOffset = posicionGuardada.itemScrollOffset
                )
            } else {
                LazyListState()
            }
        }
        val todosLosMensajes = remember(mensajes) { mensajes }
        var nuevosSinVer by remember(ticket.id) { mutableStateOf(0) }
        var restauracionLista by remember(ticket.id) { mutableStateOf(false) }
        var conteoMensajesPrevio by remember(ticket.id) { mutableIntStateOf(0) }
        var mensajeResaltadoId by remember(ticket.id) { mutableStateOf<String?>(null) }
        var avisoCopiado by remember(ticket.id) { mutableStateOf(false) }
        val alcanceChat = rememberCoroutineScope()
        val clavesVistas = remember(ticket.id) { mutableStateMapOf<String, Boolean>() }
        var ultimoMensajeSonado by remember(ticket.id) { mutableStateOf<String?>(null) }

        LaunchedEffect(avisoCopiado) {
            if (avisoCopiado) {
                delay(1600L)
                avisoCopiado = false
            }
        }
        LaunchedEffect(mensajeResaltadoId) {
            if (mensajeResaltadoId != null) {
                delay(950L)
                mensajeResaltadoId = null
            }
        }

        val posGuardadaRef by rememberUpdatedState(posicionGuardada)
        var anclarAlFondoTrasApertura by remember(ticket.id) { mutableStateOf(false) }
        LaunchedEffect(ticket.id, todosLosMensajes.isNotEmpty(), mensajesListos) {
            if (!mensajesListos || todosLosMensajes.isEmpty() || restauracionLista) return@LaunchedEffect
            withFrameNanos { }
            val ultimoIdx = (listState.layoutInfo.totalItemsCount - 1)
                .coerceAtLeast((todosLosMensajes.size - 1 + if (agenteEscribiendo) 1 else 0).coerceAtLeast(0))
            val posRestaurar = posGuardadaRef
            if (posRestaurar != null && !posRestaurar.estabaAlFinal) {
                val anchorIdx = posRestaurar.anchorKey?.let { buscada ->
                    val pos = todosLosMensajes.indexOfFirst { it.clientMessageId.ifBlank { it.id } == buscada }
                    if (pos >= 0) pos else null
                } ?: posRestaurar.itemIndex.coerceIn(0, ultimoIdx)
                listState.scrollToItem(index = anchorIdx, scrollOffset = posRestaurar.itemScrollOffset)
            } else {
                anclarAlFondoTrasApertura = true
                listState.desplazarAlFondoReal(ultimoIdx)
            }
            conteoMensajesPrevio = todosLosMensajes.size
            restauracionLista = true
        }

        LaunchedEffect(ticket.id, anclarAlFondoTrasApertura) {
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

        val mensajesRef by rememberUpdatedState(todosLosMensajes)
        val guardarPosRef by rememberUpdatedState(onGuardarPosicion)
        val restauracionRef by rememberUpdatedState(restauracionLista)
        LaunchedEffect(ticket.id, restauracionLista) {
            if (!restauracionLista) return@LaunchedEffect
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
                    PosicionChatGuardada(
                        itemIndex = idx,
                        itemScrollOffset = off,
                        anchorKey = anchorKey,
                        estabaAlFinal = alFin
                    )
                )
            }
        }
        DisposableEffect(ticket.id) {
            onDispose {
                if (!restauracionRef || mensajesRef.isEmpty()) return@onDispose
                val idx = listState.firstVisibleItemIndex
                val anchorKey = mensajesRef.getOrNull(idx)?.let { it.clientMessageId.ifBlank { it.id } }
                guardarPosRef(
                    PosicionChatGuardada(
                        itemIndex = idx,
                        itemScrollOffset = listState.firstVisibleItemScrollOffset,
                        anchorKey = anchorKey,
                        estabaAlFinal = !listState.canScrollForward
                    )
                )
            }
        }

        val imeBottomPx = WindowInsets.ime.getBottom(density)
        val tecladoVioraVisible = LocalVioraKeyboardController.current?.visible == true
        var prevImePx by remember(ticket.id) { mutableIntStateOf(imeBottomPx) }
        var estabaAlFinalAntesIme by remember(ticket.id) { mutableStateOf(true) }
        LaunchedEffect(listState.canScrollForward) {
            if (imeBottomPx == 0 && !tecladoVioraVisible) {
                estabaAlFinalAntesIme = !listState.canScrollForward
            }
        }
        LaunchedEffect(tecladoVioraVisible) {
            if (tecladoVioraVisible && restauracionLista && mensajesRef.isNotEmpty()) {
                delay(170L)
                if (estabaAlFinalAntesIme || !listState.canScrollForward) {
                    val ultimoIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    listState.scrollToItem(index = ultimoIdx, scrollOffset = 100_000)
                }
            }
        }
        LaunchedEffect(imeBottomPx) {
            val delta = imeBottomPx - prevImePx
            prevImePx = imeBottomPx
            if (delta > 0 && restauracionLista && mensajesRef.isNotEmpty()) {
                withFrameNanos { }
                if (estabaAlFinalAntesIme || !listState.canScrollForward) {
                    val ultimoIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    listState.scrollToItem(index = ultimoIdx, scrollOffset = 100_000)
                } else {
                    listState.scrollBy(delta.toFloat())
                }
            }
        }

        LaunchedEffect(todosLosMensajes.size, agenteEscribiendo, restauracionLista) {
            if (!restauracionLista || todosLosMensajes.isEmpty()) return@LaunchedEffect
            val ultimo = todosLosMensajes.last()
            val claveUltimo = ultimo.clientMessageId.ifBlank { ultimo.id }
            if (ultimoMensajeSonado != null && ultimoMensajeSonado != claveUltimo &&
                !ultimo.esDeFarmacia && !ultimo.esSistema
            ) {
                SonidosSoporte.emitirRecibido(view)
            }
            ultimoMensajeSonado = claveUltimo
            val crecio = todosLosMensajes.size > conteoMensajesPrevio
            conteoMensajesPrevio = todosLosMensajes.size
            val ultimoIndice = (listState.layoutInfo.totalItemsCount - 1)
                .coerceAtLeast((todosLosMensajes.size - 1 + if (agenteEscribiendo) 1 else 0).coerceAtLeast(0))

            if (ultimo.esDeFarmacia && crecio) {
                nuevosSinVer = 0
                withFrameNanos { }
                val actualUltimo = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(ultimoIndice)
                listState.scrollToItem(index = actualUltimo, scrollOffset = 100_000)
                return@LaunchedEffect
            }
            val ultimoVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val alFinal = ultimoVisible == -1 || !listState.canScrollForward || ultimoVisible >= todosLosMensajes.size - 2
            if (alFinal) {
                nuevosSinVer = 0
                listState.animateScrollToItem(index = ultimoIndice, scrollOffset = 100_000)
            } else if (crecio) {
                nuevosSinVer = (todosLosMensajes.size - (ultimoVisible + 1)).coerceAtLeast(1)
            }
        }

        // Al llegar al final por cuenta propia, el aviso desaparece solo y
        // recién ahí se marca leído: abierto pero arriba sigue siendo "no leído".
        val alFinalLista by remember {
            derivedStateOf {
                !listState.canScrollForward
            }
        }
        LaunchedEffect(alFinalLista) {
            if (alFinalLista && nuevosSinVer != 0) nuevosSinVer = 0
        }
        val noLeidosServidor = ticket.mensajesSinLeerFarmacia
        LaunchedEffect(alFinalLista, noLeidosServidor) {
            if (alFinalLista && noLeidosServidor > 0) onMarcarLeido()
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .background(EstiloApple.fondoLienzoInterior)
        ) {
            val contenidoEsperado =
                ticket.descripcion.isNotBlank() || ticket.ultimoMensaje.isNotBlank()

            when {
                !mensajesListos || (todosLosMensajes.isEmpty() && contenidoEsperado) -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CargaApple(
                            color = EstiloApple.acento,
                            strokeWidth = 2.dp,
                            size = 26.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Cargando conversación…",
                            style = EstiloApple.cuerpo.copy(color = FDColors.TextSecondary)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Si tarda, tu conexión puede estar lenta. Nada se perdió.",
                            style = EstiloApple.auxiliar.copy(color = FDColors.TextTertiary),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        BotonPastilla(
                            texto = "Reintentar",
                            onClick = onRecargarChat
                        )
                    }
                }

                todosLosMensajes.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Aún no hay mensajes",
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Escribe el primero abajo y te responderemos aquí.",
                            style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    val formatoDia = remember(ticket.id) {
                        SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                    }
                    LazyColumn(
                        state = listState,
                        flingBehavior = recuerdoFlingAppleSuave(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(
                            horizontal = 20.dp,
                            vertical = 18.dp
                        )
                    ) {
                        itemsIndexed(
                            todosLosMensajes,
                            key = { _, mensaje -> mensaje.clientMessageId.ifBlank { mensaje.id } },
                            contentType = { _, mensaje ->
                                when {
                                    mensaje.esSistema -> "sistema"
                                    mensaje.esDeFarmacia -> "propio"
                                    else -> "soporte"
                                }
                            }
                        ) { indice, mensaje ->
                            val claveMsg = mensaje.clientMessageId.ifBlank { mensaje.id }
                            val animarEntrada = remember(claveMsg) {
                                val esNuevo = mensajesListos && claveMsg !in clavesVistas
                                clavesVistas[claveMsg] = true
                                esNuevo
                            }
                            val hora = remember(mensaje.fechaMs) {
                                if (mensaje.fechaMs > 0) {
                                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(mensaje.fechaMs))
                                } else {
                                    ""
                                }
                            }
                            val dia = if (mensaje.fechaMs > 0) {
                                formatoDia.format(Date(mensaje.fechaMs))
                            } else {
                                ""
                            }
                            val diaAnterior = todosLosMensajes.getOrNull(indice - 1)?.let { anterior ->
                                if (anterior.fechaMs > 0) {
                                    formatoDia.format(Date(anterior.fechaMs))
                                } else {
                                    ""
                                }
                            } ?: ""

                            if (dia.isNotBlank() && dia != diaAnterior) {
                                Text(
                                    text = dia.uppercase(Locale.getDefault()),
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FDColors.TextTertiary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                )
                            }

                            val saltarACita: (String) -> Unit = { refId ->
                                if (refId.isNotBlank()) {
                                    val destino = todosLosMensajes.indexOfFirst {
                                        it.clientMessageId == refId || it.id == refId
                                    }
                                    if (destino >= 0) {
                                        mensajeResaltadoId = refId
                                        alcanceChat.launch { listState.animateScrollToItem(destino) }
                                    }
                                }
                            }
                            AparicionSuave(animar = animarEntrada && !mensaje.esDeFarmacia) {
                                when {
                                    mensaje.esSistema -> EventoSistemaChat(
                                        texto = textoEventoSistemaVisible(mensaje, ticket.responsableAgenteNombre),
                                        hora = hora
                                    )

                                    mensaje.esDeFarmacia -> ContenedorBurbujaInteractivaApple(
                                        esPropia = true,
                                        puedeResponder = ticket.puedeEscribir,
                                        textoCopiable = mensaje.texto,
                                        resaltada = mensajeResaltadoId == claveMsg,
                                        onResponder = { onCitarMensaje(mensaje) },
                                        onCopiar = { txt ->
                                            clipboard.setText(AnnotatedString(txt))
                                            avisoCopiado = true
                                        }
                                    ) { modInter ->
                                        BurbujaMensajePropio(
                                            mensaje = textoMensajeFarmacia(mensaje),
                                            hora = hora,
                                            estadoLectura = textoEstadoEnvioSoporte(mensaje.estadoLectura),
                                            tieneError = mensaje.tieneError,
                                            onReintentar = {
                                                onReintentarMensaje(
                                                    ticket.id,
                                                    mensaje.clientMessageId.ifBlank { mensaje.id }
                                                )
                                            },
                                            archivoUrl = mensaje.archivoUrl,
                                            citaAutor = if (mensaje.replyToEmisor.equals("FARMACIA", true)) "Tú" else mensaje.replyToAutorNombre,
                                            citaTexto = mensaje.replyToTexto,
                                            onClickCita = { saltarACita(mensaje.replyToMessageId) },
                                            modifierBurbuja = modInter
                                        )
                                    }

                                    else -> {
                                        val anterior = todosLosMensajes.getOrNull(indice - 1)
                                        val autorActual = mensaje.autorNombre.ifBlank { "Soporte BRIXO" }
                                        val autorAnterior = anterior?.autorNombre?.ifBlank { "Soporte BRIXO" }
                                        val mostrarAutor = anterior == null ||
                                            anterior.esDeFarmacia ||
                                            anterior.esSistema ||
                                            dia != diaAnterior ||
                                            autorAnterior != autorActual
                                        ContenedorBurbujaInteractivaApple(
                                            esPropia = false,
                                            puedeResponder = ticket.puedeEscribir,
                                            textoCopiable = mensaje.texto,
                                            resaltada = mensajeResaltadoId == claveMsg,
                                            onResponder = { onCitarMensaje(mensaje) },
                                            onCopiar = { txt ->
                                                clipboard.setText(AnnotatedString(txt))
                                                avisoCopiado = true
                                            }
                                        ) { modInter ->
                                            BurbujaRespuestaSoporte(
                                                autor = autorActual,
                                                respuesta = textoMensajeSoporte(mensaje),
                                                hora = hora,
                                                archivoUrl = mensaje.archivoUrl,
                                                citaAutor = if (mensaje.replyToEmisor.equals("FARMACIA", true)) "Tú" else mensaje.replyToAutorNombre,
                                                citaTexto = mensaje.replyToTexto,
                                                onClickCita = { saltarACita(mensaje.replyToMessageId) },
                                                accionRuta = mensaje.accionRuta,
                                                accionEtiqueta = mensaje.accionEtiqueta,
                                                onEjecutarAtajo = onAbrirAtajoModulo,
                                                mostrarAutor = mostrarAutor,
                                                modifierBurbuja = modInter
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (agenteEscribiendo) {
                            item(key = "indicador_escribiendo_brixo", contentType = "escribiendo") {
                                AparicionSuave(animar = true) {
                                    BurbujaEscribiendoSoporte(
                                        autor = ticket.responsableAgenteNombre.ifBlank { "Soporte BRIXO" }
                                    )
                                }
                            }
                        }
                    }

                    // Aviso flotante de mensajes nuevos: solo si no estás abajo.
                    IndicadorMensajesNuevos(
                        cantidad = nuevosSinVer,
                        visible = !alFinalLista,
                        onBajar = {
                            nuevosSinVer = 0
                            alcanceChat.launch {
                                val ultimo = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                if (listState.layoutInfo.totalItemsCount > 0) {
                                    listState.animateScrollToItem(index = ultimo, scrollOffset = 100_000)
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 18.dp, bottom = 18.dp)
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = avisoCopiado,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(150)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                    ) {
                        Surface(
                            color = EstiloApple.fondoTarjeta,
                            shape = CircleShape,
                            shadowElevation = 4.dp,
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                        ) {
                            Text(
                                text = "Mensaje copiado",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = FDColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // ── 3. PIE DEL CASO ──
        if (ticket.estaResuelto) {
            BarraCasoCerrado(
                cerradoDefinitivo = ticket.estaCerradoDefinitivo,
                onNuevaRelacionada = { onNuevaConsulta() }
            )
        } else {
            LineaFina()
            citandoActivo?.let { cita ->
                BarraRespondiendoAComposerApple(
                    cita = cita,
                    onCancelar = onCancelarCita
                )
            }
            BarraEntradaChat(
                textoInput = textoInput,
                cargando = cargandoEnvio,
                onTextoInputChange = onTextoInputChange,
                onEnviar = onEnviar
            )
        }
    }
}

/**
 * Botón flotante de "hay mensajes nuevos": baja al final de la conversación.
 *
 * @param cantidad Cuántos mensajes hay sin ver.
 * @param visible true si se muestra (solo cuando no estás al final).
 * @param onBajar Aviso al tocarlo.
 */
@Composable
private fun IndicadorMensajesNuevos(
    cantidad: Int,
    visible: Boolean,
    onBajar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.85f),
            exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.85f)
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = CircleShape,
                            ambientColor = Color.Black.copy(alpha = 0.06f),
                            spotColor = Color.Black.copy(alpha = 0.16f)
                        )
                        .clip(CircleShape)
                        .background(EstiloApple.fondoTarjeta)
                        .toqueApple { onBajar() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.ChevronDown,
                        contentDescription = "Bajar a los mensajes nuevos",
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (cantidad > 0) {
                    Surface(
                        color = EstiloApple.acento,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(18.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (cantidad > 9) "9+" else cantidad.toString(),
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Encabezado del caso: de qué se trata, su código y las acciones.
 */
@Composable
private fun EncabezadoConversacion(
    ticket: SoporteTicket,
    agenteEnLinea: Boolean,
    agenteEscribiendo: Boolean,
    mostrarVolver: Boolean,
    onVolver: () -> Unit,
    onAbrirReporte: () -> Unit,
    onContactarWhatsApp: (String) -> Unit,
    onEnviarDiagnostico: () -> Unit = {},
    cargandoEnvio: Boolean = false
) {
    var menuAbierto by remember(ticket.id) { mutableStateOf(false) }
    var anclaje by remember(ticket.id) { mutableStateOf(IntOffset.Zero) }

    Column(modifier = Modifier.fillMaxWidth().background(EstiloApple.fondoLienzoInterior)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (mostrarVolver) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .toqueApple { onVolver() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.ArrowLeft,
                        contentDescription = "Volver a mis solicitudes",
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            val nombreAgente = ticket.responsableAgenteNombre.ifBlank { ticket.asunto.ifBlank { "S" } }.trim()
            val inicial = nombreAgente.firstOrNull()?.uppercaseChar()?.toString() ?: "S"
            Box(modifier = Modifier.size(38.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(EstiloApple.acento.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = inicial,
                        color = EstiloApple.acento,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoLienzoInterior)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(colorEstadoSoporte(ticket))
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = ticket.asunto.ifBlank { "Solicitud" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colorEstadoSoporte(ticket))
                    )
                    val resumenEstado = buildString {
                        append(ticket.textoAtencion)
                        val agente = textoCabeceraAgente(
                            ticket = ticket,
                            agenteEnLinea = agenteEnLinea,
                            agenteEscribiendo = agenteEscribiendo,
                            incluirSede = true
                        )
                        if (agente.isNotBlank()) {
                            append(" · ")
                            append(agente)
                        }
                    }
                    Text(
                        text = resumenEstado,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            color = FDColors.TextSecondary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .anclaMenu { anclaje = it }
                    .toqueApple { menuAbierto = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.MoreHorizontal,
                    contentDescription = "Acciones de la solicitud",
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        LineaFina()

        PopoverAncladoApple(
            abierto = menuAbierto,
            onCerrar = { menuAbierto = false },
            ancho = 230.dp,
            offset = anclaje
        ) {
            FilaPopoverApple(
                texto = "Reportar un problema",
                seleccionado = false,
                icono = FeatherIcons.AlertCircle,
                onClick = {
                    menuAbierto = false
                    onAbrirReporte()
                }
            )
            FilaPopoverApple(
                texto = "Escribir por WhatsApp",
                seleccionado = false,
                onClick = {
                    menuAbierto = false
                    onContactarWhatsApp("Consulta sobre: ${ticket.asunto}")
                }
            )
        }
    }
}

/**
 * Barra del caso ya cerrado: se explica que no admite más mensajes y se
 * ofrece el camino honesto (una solicitud nueva, no reabrir la vieja).
 */
@Composable
private fun BarraCasoCerrado(
    cerradoDefinitivo: Boolean,
    onNuevaRelacionada: () -> Unit
) {
    Surface(
        color = EstiloApple.fondoLienzoInterior,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LineaFina()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (cerradoDefinitivo) "Solicitud cerrada" else "Solicitud resuelta",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        )
                    )
                    Text(
                        text = if (cerradoDefinitivo) {
                            "Esta conversación ya no admite mensajes. Si tienes otro problema, abre una solicitud nueva."
                        } else {
                            "Quedó guardada como historial. Si tienes otro problema, abre una solicitud nueva."
                        },
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )
                }
                BotonPastilla(
                    texto = "Nueva solicitud",
                    onClick = onNuevaRelacionada,
                    icono = FeatherIcons.Plus,
                    principal = true,
                    modifier = Modifier.height(40.dp)
                )
            }
        }
    }
}

/**
 * Estado sin caso abierto: una sola invitacion, sin chats paralelos.
 */
@Composable
private fun ConversacionVacia(
    cargandoLista: Boolean,
    onNuevaConsulta: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (cargandoLista) {
            CargaApple(
                color = EstiloApple.acento,
                strokeWidth = 2.dp,
                size = 26.dp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Cargando tus solicitudes…",
                style = EstiloApple.cuerpo.copy(color = FDColors.TextSecondary)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(EstiloApple.fondoPista),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.MessageSquare,
                    contentDescription = null,
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "¿En qué podemos ayudarte hoy?",
                style = EstiloApple.tituloSeccion.copy(fontSize = 20.sp),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Cuenta tu problema y un agente te atenderá aquí mismo.",
                style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            BotonPastilla(
                texto = "Nueva solicitud",
                onClick = onNuevaConsulta,
                icono = FeatherIcons.Plus,
                principal = true,
                modifier = Modifier.height(46.dp)
            )
        }
    }
}

/**
 * El caso abierto ya no existe: se dice con salida, no se esconde.
 */
@Composable
private fun ConversacionNoDisponible(onVolverSolicitudes: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Esta solicitud ya no está disponible",
            style = EstiloApple.tituloSeccion.copy(fontSize = 20.sp),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Pudo ser eliminada o movida. Tus demás solicitudes están intactas.",
            style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        BotonPastilla(
            texto = "Volver a mis solicitudes",
            onClick = onVolverSolicitudes,
            principal = true,
            modifier = Modifier.height(46.dp)
        )
    }
}

/**
 * Texto del mensaje de la farmacia: el código de error y el nombre del archivo
 * viajan dentro del mensaje, como los ve la persona.
 */
private fun textoMensajeFarmacia(mensaje: MensajeSoporte): String = when {
    mensaje.tipo == "ERROR_REPORT" && mensaje.errorCodigo.isNotBlank() ->
        "Código ${mensaje.errorCodigo}\n${mensaje.texto}"

    (mensaje.tipo == "FILE" || mensaje.tipo == "IMAGE") && mensaje.archivoNombre.isNotBlank() ->
        "Archivo: ${mensaje.archivoNombre}\n${mensaje.texto}"

    else -> mensaje.texto
}

/**
 * Texto de la respuesta de soporte: si vino un archivo, se nombra primero.
 */
private fun textoMensajeSoporte(mensaje: MensajeSoporte): String =
    if ((mensaje.tipo == "FILE" || mensaje.tipo == "IMAGE") && mensaje.archivoNombre.isNotBlank()) {
        "Archivo: ${mensaje.archivoNombre}\n${mensaje.texto}"
    } else {
        mensaje.texto
    }

@Composable
private fun AccionRapidaChatPilla(
    texto: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(EstiloApple.fondoPista)
            .toqueApple(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = texto,
            color = EstiloApple.acento,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
