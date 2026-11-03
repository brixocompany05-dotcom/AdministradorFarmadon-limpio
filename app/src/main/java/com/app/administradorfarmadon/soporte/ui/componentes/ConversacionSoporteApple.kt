package com.app.administradorfarmadon.soporte.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaPopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PopoverAncladoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.anclaMenu
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.soporte.modelo.MensajeSoporte
import com.app.administradorfarmadon.soporte.modelo.SoporteEstado
import com.app.administradorfarmadon.soporte.modelo.SoporteTicket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        when {
            ticket != null -> ConversacionActiva(
                ticket = ticket,
                mensajes = mensajes,
                textoInput = textoInput,
                cargandoEnvio = cargandoEnvio,
                mensajesListos = mensajesListos,
                onTextoInputChange = onTextoInputChange,
                onEnviar = onEnviar,
                onReintentarMensaje = onReintentarMensaje,
                onRecargarChat = onRecargarChat,
                onMarcarLeido = onMarcarLeido,
                onAbrirReporte = onAbrirReporte,
                onContactarWhatsApp = onContactarWhatsApp,
                onNuevaConsulta = onNuevaConsulta,
                mostrarVolver = mostrarVolver,
                onVolverSolicitudes = onVolverSolicitudes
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
    onTextoInputChange: (String) -> Unit,
    onEnviar: () -> Unit,
    onReintentarMensaje: (String, String) -> Unit,
    onRecargarChat: () -> Unit,
    onMarcarLeido: () -> Unit,
    onAbrirReporte: () -> Unit,
    onContactarWhatsApp: (String) -> Unit,
    onNuevaConsulta: () -> Unit,
    mostrarVolver: Boolean,
    onVolverSolicitudes: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {

        // ── 1. ENCABEZADO DEL CASO ──
        EncabezadoConversacion(
            ticket = ticket,
            mostrarVolver = mostrarVolver,
            onVolver = onVolverSolicitudes,
            onAbrirReporte = onAbrirReporte,
            onContactarWhatsApp = onContactarWhatsApp
        )

        // ── 2. HISTORIAL ──
        val listState = rememberLazyListState()
        val todosLosMensajes = remember(mensajes) { mensajes }
        var nuevosSinVer by remember(ticket.id) { mutableStateOf(0) }
        val alcanceChat = rememberCoroutineScope()

        LaunchedEffect(todosLosMensajes.size) {
            if (todosLosMensajes.isEmpty()) return@LaunchedEffect
            val ultimo = todosLosMensajes.last()
            if (ultimo.esDeFarmacia) {
                // Mi mensaje: baja a verlo y limpio el aviso de "nuevos".
                nuevosSinVer = 0
                listState.animateScrollToItem(todosLosMensajes.size - 1)
                return@LaunchedEffect
            }
            val ultimoVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val alFinal = ultimoVisible == -1 || ultimoVisible >= todosLosMensajes.size - 2
            if (alFinal) {
                nuevosSinVer = 0
                listState.animateScrollToItem(todosLosMensajes.size - 1)
            } else {
                nuevosSinVer = (todosLosMensajes.size - (ultimoVisible + 1)).coerceAtLeast(1)
            }
        }

        // Al llegar al final por cuenta propia, el aviso desaparece solo y
        // recién ahí se marca leído: abierto pero arriba sigue siendo "no leído".
        val alFinalLista by remember {
            derivedStateOf {
                val info = listState.layoutInfo
                val total = info.totalItemsCount
                if (total == 0) true else {
                    val ultimoVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                    ultimoVisible >= total - 1
                }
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
                .weight(1f)
                .background(EstiloApple.fondoTarjeta)
        ) {
            val contenidoEsperado =
                ticket.descripcion.isNotBlank() || ticket.ultimoMensaje.isNotBlank()

            when {
                !mensajesListos || (todosLosMensajes.isEmpty() && contenidoEsperado) -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = EstiloApple.acento,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(26.dp)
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
                            .fillMaxSize()
                            .padding(24.dp),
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
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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

                            AparicionSuave {
                                when {
                                    mensaje.esSistema -> EventoSistemaChat(texto = mensaje.texto, hora = hora)

                                    mensaje.esDeFarmacia -> BurbujaMensajePropio(
                                        mensaje = textoMensajeFarmacia(mensaje),
                                        hora = hora,
                                        estadoLectura = textoEstadoEnvio(mensaje.estadoLectura),
                                        tieneError = mensaje.tieneError,
                                        onReintentar = {
                                            onReintentarMensaje(
                                                ticket.id,
                                                mensaje.clientMessageId.ifBlank { mensaje.id }
                                            )
                                        }
                                    )

                                    else -> BurbujaRespuestaSoporte(
                                        autor = mensaje.autorNombre.ifBlank { "Soporte BRIXO" },
                                        respuesta = textoMensajeSoporte(mensaje),
                                        hora = hora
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
                                if (todosLosMensajes.isNotEmpty()) {
                                    listState.animateScrollToItem(todosLosMensajes.size - 1)
                                }
                            }
                        }
                    )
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
            if (ticket.estadoNormalizado == SoporteEstado.WAITING_CUSTOMER) {
                BandaAvisoChat(
                    texto = "Necesitamos una respuesta tuya para continuar. Cuando respondas, el agente sigue contigo.",
                    color = EstiloApple.ambar,
                    fondo = EstiloApple.ambar.copy(alpha = 0.10f)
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
    onBajar: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(end = 18.dp, bottom = 18.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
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
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Bajar a los mensajes nuevos",
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(22.dp)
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
    mostrarVolver: Boolean,
    onVolver: () -> Unit,
    onAbrirReporte: () -> Unit,
    onContactarWhatsApp: (String) -> Unit
) {
    var menuAbierto by remember(ticket.id) { mutableStateOf(false) }
    var anclaje by remember(ticket.id) { mutableStateOf(IntOffset.Zero) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (mostrarVolver) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .toqueApple { onVolver() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver a mis solicitudes",
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Avatar del caso: círculo con halo suave, como las cabeceras de iOS.
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                EstiloApple.acento.copy(alpha = 0.18f),
                                EstiloApple.acento.copy(alpha = 0.08f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SupportAgent,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = ticket.asunto.ifBlank { "Solicitud" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = buildString {
                            if (ticket.numeroTicket.isNotBlank()) append(ticket.numeroTicket)
                            val sede = ticket.sucursalNombre.ifBlank { "Sede principal" }
                            if (isNotEmpty()) append(" · ")
                            append(sede)
                        },
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    InsigniaCapsula(
                        texto = ticket.textoAtencion,
                        color = colorEstadoSoporte(ticket)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista)
                    .anclaMenu { anclaje = it }
                    .toqueApple { menuAbierto = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Acciones de la solicitud",
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Una línea honesta: si nadie la ha tomado todavía, se dice (y se
        // explica que la respuesta llega aquí, sin que la persona pregunte).
        if (!ticket.tieneAgenteAsignado && !ticket.estaResuelto) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.fondoPista)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "En cola · te avisamos aquí cuando un agente tome tu caso.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
                icono = Icons.Default.SupportAgent,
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
                    onContactarWhatsApp("Consulta sobre ${ticket.numeroTicket}: ${ticket.asunto}")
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
        color = EstiloApple.fondoTarjeta,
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
                    icono = Icons.Default.Add,
                    principal = true,
                    modifier = Modifier.height(40.dp)
                )
            }
        }
    }
}

/**
 * Estado sin caso abierto: una sola invitation, sin chats paralelos.
 */
@Composable
private fun ConversacionVacia(
    cargandoLista: Boolean,
    onNuevaConsulta: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (cargandoLista) {
            androidx.compose.material3.CircularProgressIndicator(
                color = EstiloApple.acento,
                strokeWidth = 2.dp,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Cargando tus solicitudes…",
                style = EstiloApple.cuerpo.copy(color = FDColors.TextSecondary)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                EstiloApple.acento.copy(alpha = 0.16f),
                                EstiloApple.acento.copy(alpha = 0.06f)
                            )
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SupportAgent,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(28.dp)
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
                icono = Icons.Default.Add,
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
            .fillMaxSize()
            .padding(24.dp),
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

/**
 * Estado del envío en palabras simples: qué pasó con mi mensaje.
 */
private fun textoEstadoEnvio(estadoLectura: String): String = when (estadoLectura.uppercase()) {
    "ENVIANDO" -> "Enviando…"
    "LEIDO" -> "Leído"
    "ERROR" -> ""
    "ENTREGADO" -> "Enviado"
    else -> "Enviado"
}
