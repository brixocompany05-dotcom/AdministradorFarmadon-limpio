package com.app.administradorfarmadon.autenticacion.login.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.app.administradorfarmadon.autenticacion.compartido.ui.AnimacionesM3E
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.autenticacion.login.logica.LoginUiState
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteAccion
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteUi
import com.app.administradorfarmadon.autenticacion.login.ui.LoadingOverlay
import com.app.administradorfarmadon.autenticacion.login.ui.SolicitudEstadoOverlay
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Diálogo estándar de información del módulo de login, con la alerta de iOS.
 */
@Composable
fun LoginDialogoMensaje(
    titulo: String,
    mensaje: String,
    onDescartar: () -> Unit
) {
    AlertaApple(
        titulo = titulo,
        mensaje = mensaje,
        textoPrimario = "Entendido",
        onPrimario = onDescartar
    )
}

/**
 * Contenedor orquestador de overlays y capas modales del módulo de login (R25).
 *
 * Actúa como componente hijo dentro del Modelo Padre-Hijos (R25):
 * - No posee banderas de visibilidad locales ni estados paralelos.
 * - Renderiza de forma reactiva y exclusiva según las propiedades del [LoginUiState] Padre:
 *   1. Overlay de carga ([LoadingOverlay]) cuando [LoginUiState.cargando] es true.
 *   2. Estado de solicitud Brixo ([SolicitudEstadoOverlay]) cuando [LoginUiState.estadoSolicitud] no es nulo.
 *   3. Diálogos informativos ([LoginDialogoMensaje]) cuando [LoginUiState.mensajeDialogo] no es nulo.
 *   4. Burbuja de incidentes ([LoginIncidenteBubble]) cuando [LoginUiState.incidente] no es nulo.
 * - Todos los botones de acción delegan el evento al ViewModel para actualizar el Padre.
 *
 * @param s Medidas adaptativas del sistema de diseño.
 * @param uiState Proyección del estado Padre ([LoginUiState]).
 * @param onCancelarCarga Notifica cancelación del proceso de carga en vuelo.
 * @param onDescartarSolicitud Notifica descarte del overlay de estado de solicitud.
 * @param onCorregirSolicitud Redirige a la corrección de solicitud observada con el identificador del expediente.
 * @param onDescartarDialogo Notifica cierre del diálogo informativo.
 * @param onAccionIncidente Procesa la acción seleccionada en la burbuja de incidente.
 */
@Composable
fun LoginOverlays(
    s: MedidaAdaptativa,
    uiState: LoginUiState,
    onCancelarCarga: () -> Unit,
    onDescartarSolicitud: () -> Unit,
    onCorregirSolicitud: (String) -> Unit,
    onDescartarDialogo: () -> Unit,
    onChatRecuperacionEmail: (String) -> Unit = {},
    onChatRecuperacionNombre: (String) -> Unit = {},
    onChatRecuperacionBorrador: (String) -> Unit = {},
    onChatRecuperacionEnviar: () -> Unit = {},
    onChatRecuperacionNuevaConsulta: () -> Unit = {},
    onChatRecuperacionUsarClave: (String, String) -> Unit = { _, _ -> },
    onChatRecuperacionCerrar: () -> Unit = {},
    onAccionIncidente: (LoginIncidenteUi, LoginIncidenteAccion) -> Unit
) {
    // 1. Overlay de carga: dice la operación real que está en curso
    if (uiState.cargando && uiState.incidente == null && uiState.estadoSolicitud == null && uiState.chatRecuperacion == null) {
        LoadingOverlay(
            s = s,
            detalleCarga = uiState.detalleCarga,
            onCancelar = onCancelarCarga
        )
    }

    // 2. Overlay de estado de solicitud Brixo
    uiState.estadoSolicitud?.let { sol ->
        SolicitudEstadoOverlay(
            estado = sol,
            onCerrar = onDescartarSolicitud,
            onCorregir = { onCorregirSolicitud(sol.uid) },
            modifier = Modifier.padding(s.padModule)
        )
    }

    // 3. Diálogo de información / chat de recuperación
    uiState.mensajeDialogo?.let { (titulo, mensaje) ->
        LoginDialogoMensaje(
            titulo = titulo,
            mensaje = mensaje,
            onDescartar = onDescartarDialogo
        )
    }

    uiState.chatRecuperacion?.let { chat ->
        DialogoChatRecuperacionLogin(
            chat = chat,
            onCambiarEmail = onChatRecuperacionEmail,
            onCambiarNombre = onChatRecuperacionNombre,
            onCambiarBorrador = onChatRecuperacionBorrador,
            onEnviar = onChatRecuperacionEnviar,
            onNuevaConsulta = onChatRecuperacionNuevaConsulta,
            onUsarClaveEnLogin = onChatRecuperacionUsarClave,
            onCerrar = onChatRecuperacionCerrar
        )
    }

    // 4. Burbuja de incidente
    AnimatedVisibility(
        visible = uiState.incidente != null,
        enter = fadeIn(AnimacionesM3E.defaultEffects()),
        exit = fadeOut(AnimacionesM3E.fastEffects())
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FDColors.Overlay)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            contentAlignment = Alignment.Center
        ) {
            uiState.incidente?.let { incidente ->
                LoginIncidenteBubble(
                    incidente = incidente,
                    onAccionPrincipal = { accion -> onAccionIncidente(incidente, accion) },
                    onAccionSecundaria = { accion -> onAccionIncidente(incidente, accion) },
                    modifier = Modifier.padding(s.padModule)
                )
            }
        }
    }
}
