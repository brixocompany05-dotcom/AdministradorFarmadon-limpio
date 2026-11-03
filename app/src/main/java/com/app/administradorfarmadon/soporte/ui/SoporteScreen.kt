package com.app.administradorfarmadon.soporte.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.soporte.logica.SoporteViewModel
import com.app.administradorfarmadon.soporte.ui.componentes.BarraSoporteApple
import com.app.administradorfarmadon.soporte.ui.componentes.ConversacionSoporteApple
import com.app.administradorfarmadon.soporte.ui.componentes.DialogoNuevaSolicitudApple
import com.app.administradorfarmadon.soporte.ui.componentes.DialogoReportarProblemaApple
import com.app.administradorfarmadon.soporte.ui.componentes.ListaSolicitudesApple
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
    viewModel: SoporteViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var textoMensajeInput by remember { mutableStateOf("") }
    var mostrarDialogoReporte by remember { mutableStateOf(false) }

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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        val isWide = maxWidth >= 840.dp

        Column(modifier = Modifier.fillMaxSize()) {

            // ── 1. CABECERA iOS ──
            BarraSoporteApple(
                sede = SessionManager.sucursalNombre.ifBlank {
                    SessionManager.sucursalIdEfectiva.ifBlank { "Sin sede" }
                },
                casosAbiertos = uiState.tickets.count { it.puedeEscribir },
                cargando = uiState.cargando,
                canales = uiState.canalesOficiales,
                onCanalWhatsApp = { viewModel.contactarWhatsApp(context) },
                onCanalEmail = { viewModel.contactarEmail(context) }
            )

            // ── 2. AVISOS (éxito o error) ──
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
                            icono = Icons.Default.CheckCircle,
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
                            icono = Icons.Default.ErrorOutline,
                            colorIcono = EstiloApple.rojo,
                            titulo = mensaje
                        )
                    }
                }
            }

            // ── 3. CUERPO: BANDEJA + CONVERSACIÓN ──
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ListaSolicitudesApple(
                        tickets = uiState.tickets,
                        seleccionado = uiState.ticketSeleccionado,
                        cargando = uiState.cargando,
                        errorCarga = if (uiState.tickets.isEmpty()) uiState.error else null,
                        onSeleccionar = { viewModel.seleccionarTicket(it) },
                        onNuevaConsulta = { viewModel.abrirModalNuevoTicket() },
                        onReintentarCarga = { viewModel.reintentarCarga() },
                        modifier = Modifier
                            .weight(0.38f)
                            .fillMaxHeight()
                    )

                    ConversacionSoporteApple(
                        ticket = uiState.ticketSeleccionado,
                        mensajes = uiState.mensajesCombinados,
                        textoInput = textoMensajeInput,
                        cargandoEnvio = uiState.creandoTicket,
                        mensajesListos = uiState.mensajesListos,
                        casoNoDisponible = uiState.casoNoDisponible,
                        cargandoLista = uiState.cargando,
                        onTextoInputChange = { textoMensajeInput = it },
                        onEnviar = {
                            if (textoMensajeInput.trim().isNotBlank()) {
                                val mensaje = textoMensajeInput.trim()
                                textoMensajeInput = ""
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
                        mostrarVolver = false,
                        modifier = Modifier
                            .weight(0.62f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // En pantalla angosta se muestra una cosa a la vez: la bandeja o
                // la conversación, nunca las dos apretadas.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                ) {
                    if (uiState.ticketSeleccionado != null || uiState.casoNoDisponible) {
                        ConversacionSoporteApple(
                            ticket = uiState.ticketSeleccionado,
                            mensajes = uiState.mensajesCombinados,
                            textoInput = textoMensajeInput,
                            cargandoEnvio = uiState.creandoTicket,
                            mensajesListos = uiState.mensajesListos,
                            casoNoDisponible = uiState.casoNoDisponible,
                            cargandoLista = uiState.cargando,
                            onTextoInputChange = { textoMensajeInput = it },
                            onEnviar = {
                                if (textoMensajeInput.trim().isNotBlank()) {
                                    val mensaje = textoMensajeInput.trim()
                                    textoMensajeInput = ""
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
    }
}
