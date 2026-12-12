package com.app.administradorfarmadon.soporte.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.soporte.logica.SoporteViewModel
import com.app.administradorfarmadon.soporte.ui.componentes.ConversacionSoporteApple
import com.app.administradorfarmadon.soporte.ui.componentes.DialogoNuevaSolicitudApple
import com.app.administradorfarmadon.soporte.ui.componentes.DialogoReportarProblemaApple
import com.app.administradorfarmadon.soporte.ui.componentes.ListaSolicitudesApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.CheckCircle
import kotlinx.coroutines.delay

/**
 * Módulo Soporte de Farmadon, con el lenguaje visual de iOS.
 *
 * La pantalla tiene dos mitades que se leen de un vistazo: a la izquierda, la
 * bandeja con las solicitudes de la farmacia; a la derecha, la conversación
 * con la central. Las dos son tarjetas blancas sobre el fondo gris agrupado y
 * miden exactamente lo mismo, así que nada queda estirado ni apretado.
 *
 * El movimiento es corto y con propósito (160-180 ms): los mensajes entran con
 * un desvanecido, los avisos aparecen sin sacudir la pantalla y el teclado
 * jamás tapa el campo donde se escribe.
 *
 * @param onVolver Aviso al cerrar el módulo (reservado para el acceso
 * embebido: Soporte es una sección de primer nivel y no lleva flecha de vuelta).
 * @param viewModel ViewModel del módulo.
 */
@Composable
fun SoporteScreen(
    onVolver: () -> Unit = {},
    onAbrirAtajoModulo: (String) -> Unit = {},
    viewModel: SoporteViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(context) {
        viewModel.vincularObservadorRed(context)
    }

    var textoMensajeInput by remember { mutableStateOf("") }
    var mostrarDialogoReporte by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.tickets) {
        if (uiState.ticketSeleccionado == null && uiState.tickets.isNotEmpty()) {
            viewModel.seleccionarTicket(uiState.tickets.first())
        }
    }

    val dialogoAbierto = uiState.mostrarModalNuevoTicket || mostrarDialogoReporte

    // Los avisos se van solos: informan, no persiguen. Con un diálogo abierto
    // el error no desaparece: vive dentro del diálogo, donde la persona está.
    LaunchedEffect(uiState.mensajeExito, uiState.error, dialogoAbierto) {
        if (dialogoAbierto) return@LaunchedEffect
        if (uiState.mensajeExito != null || uiState.error != null) {
            delay(4500)
            viewModel.limpiarMensajes()
        }
    }

    ProveedorTecladoVioraSiFalta(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoTarjeta)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        val isWide = maxWidth >= 840.dp
        val maxPanelHeight = (maxHeight - 28.dp).coerceAtLeast(320.dp)

        val focusManager = LocalFocusManager.current
        val tecladoViora = LocalVioraKeyboardController.current
        val tecladoVisible = tecladoViora?.visible == true

        val hayOverlaySoporte = tecladoVisible ||
            mostrarDialogoReporte ||
            uiState.mostrarModalNuevoTicket ||
            uiState.ticketDuplicadoExistente != null ||
            (!isWide && (uiState.ticketSeleccionado != null || uiState.casoNoDisponible))

        // En Soporte solo interceptamos Atrás cuando Viora está abierto, hay un diálogo o chat angosto abierto;
        // en la raíz, dejamos pasar el evento al filtro global de doble toque para salir.
        BackHandler(enabled = hayOverlaySoporte) {
            when {
                tecladoVisible -> {
                    tecladoViora?.cerrar()
                    focusManager.clearFocus(force = true)
                }
                mostrarDialogoReporte -> mostrarDialogoReporte = false
                uiState.mostrarModalNuevoTicket -> viewModel.cerrarModalNuevoTicket()
                uiState.ticketDuplicadoExistente != null -> viewModel.cancelarAvisoDuplicado()
                !isWide && (uiState.ticketSeleccionado != null || uiState.casoNoDisponible) ->
                    viewModel.seleccionarTicket(null)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .despejarTecladoViora()
        ) {

            // ── 1. AVISOS (éxito o error) ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = uiState.mensajeExito != null,
                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
                ) {
                    uiState.mensajeExito?.let { mensaje ->
                        AvisoApple(
                            icono = FeatherIcons.CheckCircle,
                            colorIcono = EstiloApple.verde,
                            titulo = mensaje
                        )
                    }
                }

                // Con un diálogo abierto, el error se ve dentro del diálogo
                // (donde la persona está escribiendo), no detrás del fondo.
                AnimatedVisibility(
                    visible = uiState.error != null && !dialogoAbierto,
                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
                ) {
                    uiState.error?.let { mensaje ->
                        AvisoApple(
                            icono = FeatherIcons.AlertCircle,
                            colorIcono = EstiloApple.rojo,
                            titulo = mensaje
                        )
                    }
                }
            }

            // ── 2. CUERPO: DOS PANELES INDEPENDIENTES SIN MARCOS PESADOS ──
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    ListaSolicitudesApple(
                        tickets = uiState.tickets,
                        seleccionado = uiState.ticketSeleccionado,
                        cargando = uiState.cargando,
                        errorCarga = if (uiState.tickets.isEmpty()) uiState.error else null,
                        onSeleccionar = { viewModel.seleccionarTicket(it) },
                        onNuevaConsulta = { viewModel.abrirModalNuevoTicket() },
                        onReintentarCarga = { viewModel.reintentarCarga() },
                        embebida = false,
                        modifier = Modifier
                            .weight(0.28f)
                            .heightIn(max = maxPanelHeight)
                    )

                    ConversacionSoporteApple(
                        ticket = uiState.ticketSeleccionado,
                        mensajes = uiState.mensajesCombinados,
                        textoInput = uiState.borradorActivo,
                        cargandoEnvio = false,
                        mensajesListos = uiState.mensajesListos,
                        casoNoDisponible = uiState.casoNoDisponible,
                        cargandoLista = uiState.cargando,
                        hayInternet = uiState.hayInternet,
                        cantidadEnColaRed = uiState.cantidadEnColaRed,
                        citandoActivo = uiState.citandoActivo,
                        onCitarMensaje = { viewModel.citarMensaje(it) },
                        onCancelarCita = { viewModel.cancelarCita() },
                        posicionGuardada = uiState.ticketSeleccionado?.id?.let { viewModel.obtenerPosicionChat(it) },
                        onGuardarPosicion = { pos ->
                            uiState.ticketSeleccionado?.id?.let { id -> viewModel.guardarPosicionChat(id, pos) }
                        },
                        onTextoInputChange = { viewModel.actualizarBorrador(it) },
                        onEnviar = {
                            val mensaje = uiState.borradorActivo.trim()
                            if (mensaje.isNotBlank()) {
                                viewModel.actualizarBorrador("")
                                viewModel.enviarMensajeEnChat(mensaje)
                            }
                        },
                        onReintentarMensaje = { ticketId, clientMessageId ->
                            viewModel.reintentarEnvioMensaje(ticketId, clientMessageId)
                        },
                        onRecargarChat = { viewModel.recargarChatAbierto() },
                        onMarcarLeido = { viewModel.marcarLeidoAhora() },
                        onAbrirReporte = {
                            viewModel.limpiarMensajes()
                            mostrarDialogoReporte = true
                        },
                        onContactarWhatsApp = { motivo ->
                            viewModel.contactarWhatsApp(context, motivo)
                        },
                        onNuevaConsulta = { viewModel.abrirModalNuevoTicket() },
                        onVolverSolicitudes = { viewModel.seleccionarTicket(null) },
                        onAbrirAtajoModulo = onAbrirAtajoModulo,
                        mostrarVolver = false,
                        embebida = false,
                        modifier = Modifier
                            .weight(0.72f)
                            .heightIn(max = maxPanelHeight)
                    )
                }
            } else {
                // En pantalla angosta se muestra una cosa a la vez: la bandeja o
                // la conversación, nunca las dos apretadas.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = maxPanelHeight)
                        .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)
                ) {
                    if (uiState.ticketSeleccionado != null || uiState.casoNoDisponible) {
                        ConversacionSoporteApple(
                            ticket = uiState.ticketSeleccionado,
                            mensajes = uiState.mensajesCombinados,
                            textoInput = uiState.borradorActivo,
                            cargandoEnvio = false,
                            mensajesListos = uiState.mensajesListos,
                            casoNoDisponible = uiState.casoNoDisponible,
                            cargandoLista = uiState.cargando,
                            hayInternet = uiState.hayInternet,
                            cantidadEnColaRed = uiState.cantidadEnColaRed,
                            citandoActivo = uiState.citandoActivo,
                            onCitarMensaje = { viewModel.citarMensaje(it) },
                            onCancelarCita = { viewModel.cancelarCita() },
                            posicionGuardada = uiState.ticketSeleccionado?.id?.let { viewModel.obtenerPosicionChat(it) },
                            onGuardarPosicion = { pos ->
                                uiState.ticketSeleccionado?.id?.let { id -> viewModel.guardarPosicionChat(id, pos) }
                            },
                            onTextoInputChange = { viewModel.actualizarBorrador(it) },
                            onEnviar = {
                                val mensaje = uiState.borradorActivo.trim()
                                if (mensaje.isNotBlank()) {
                                    viewModel.actualizarBorrador("")
                                    viewModel.enviarMensajeEnChat(mensaje)
                                }
                            },
                            onReintentarMensaje = { ticketId, clientMessageId ->
                                viewModel.reintentarEnvioMensaje(ticketId, clientMessageId)
                            },
                            onRecargarChat = { viewModel.recargarChatAbierto() },
                            onMarcarLeido = { viewModel.marcarLeidoAhora() },
                            onAbrirReporte = {
                            // El reporte arranca limpio: sin avisos viejos de otro aviso.
                            viewModel.limpiarMensajes()
                            mostrarDialogoReporte = true
                        },
                            onContactarWhatsApp = { motivo ->
                                viewModel.contactarWhatsApp(context, motivo)
                            },
                            onNuevaConsulta = { viewModel.abrirModalNuevoTicket() },
                            onVolverSolicitudes = { viewModel.seleccionarTicket(null) },
                            onAbrirAtajoModulo = onAbrirAtajoModulo,
                            mostrarVolver = true
                        )
                    } else {
                        ListaSolicitudesApple(
                            tickets = uiState.tickets,
                            seleccionado = uiState.ticketSeleccionado,
                            cargando = uiState.cargando,
                            errorCarga = if (uiState.tickets.isEmpty()) uiState.error else null,
                            onSeleccionar = { viewModel.seleccionarTicket(it) },
                            onNuevaConsulta = { viewModel.abrirModalNuevoTicket() },
                            onReintentarCarga = { viewModel.reintentarCarga() }
                        )
                    }
                }
            }
        }

        // ── 4. DIÁLOGOS ──
        if (uiState.mostrarModalNuevoTicket) {
            DialogoNuevaSolicitudApple(
                cargando = uiState.creandoTicket,
                error = uiState.error,
                onDismiss = { viewModel.cerrarModalNuevoTicket() },
                onConfirmar = { categoria, descripcion ->
                    viewModel.crearSolicitudSimple(categoria, descripcion)
                }
            )
        }

        // El reporte solo cierra cuando el servidor confirma que llegó.
        LaunchedEffect(uiState.ultimoReporteOkMs) {
            if (uiState.ultimoReporteOkMs > 0 && mostrarDialogoReporte) {
                mostrarDialogoReporte = false
            }
        }
        if (mostrarDialogoReporte) {
            DialogoReportarProblemaApple(
                cargando = uiState.creandoTicket,
                error = uiState.error,
                onDismiss = { mostrarDialogoReporte = false },
                onEnviar = { tipo, descripcion ->
                    viewModel.reportarErrorConContexto(
                        tipoReporte = tipo,
                        descripcion = descripcion,
                        pantalla = uiState.ticketSeleccionado?.asunto ?: "Soporte"
                    )
                }
            )
        }

        // Aviso inteligente en marco de trabajo para evitar abrir dos casos iguales en la misma área.
        uiState.ticketDuplicadoExistente?.let { existente ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.28f))
                    .padding(24.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                androidx.compose.material3.Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 16.dp,
                    modifier = Modifier.width(460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        androidx.compose.material3.Text(
                            text = "Ya tienes un caso abierto en esta área",
                            color = EstiloApple.textoTitulo,
                            fontSize = 17.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                        androidx.compose.material3.Text(
                            text = "Caso abierto: ${existente.asunto.ifBlank { existente.categoria }}. Te recomendamos continuar ahí para no duplicar tu atención.",
                            color = EstiloApple.textoSecundario,
                            fontSize = 13.5.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .toqueApple { viewModel.cancelarAvisoDuplicado() }
                                    .padding(vertical = 10.dp),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                androidx.compose.material3.Text("Cancelar", color = EstiloApple.textoSecundario, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .toqueApple { viewModel.confirmarCrearCasoNuevo() }
                                    .padding(vertical = 10.dp),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                androidx.compose.material3.Text("Abrir otro igual", color = EstiloApple.textoTitulo, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(EstiloApple.acento)
                                    .toqueApple {
                                        viewModel.irACasoExistente()
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                androidx.compose.material3.Text("Ir al chat", color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
    }
}
