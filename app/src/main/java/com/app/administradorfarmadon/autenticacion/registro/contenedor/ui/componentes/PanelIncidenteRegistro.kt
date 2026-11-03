package com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.RegistroIncidenteAccion
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.RegistroIncidenteUi
import com.app.administradorfarmadon.compartido.util.SoporteContacto
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa

/** Aviso del registro con sus salidas: reintentar, login o soporte. */
@Composable
fun BoxScope.PanelIncidenteRegistro(
    incidente: RegistroIncidenteUi?,
    email: String,
    onNavigateToLogin: (String) -> Unit,
    ejecutar: (
        accion: RegistroIncidenteAccion,
        navigateToLogin: () -> Unit,
        onSoporteClick: (RegistroIncidenteUi) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit,
    s: MedidaAdaptativa
) {
    val context = LocalContext.current
    AnimatedVisibility(
        visible = incidente != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(s.gapXXLarge)
            .padding(bottom = 16.dp)
    ) {
        incidente?.let { actual ->
            RegistroIncidenteBubble(
                incidente = actual,
                onAccionPrincipal = { accion ->
                    ejecutar(
                        accion,
                        { onNavigateToLogin(email) },
                        { incident ->
                            SoporteContacto.abrir(
                                context = context,
                                origen = "Registro",
                                tipoIncidente = incident.tipo.toString(),
                                tituloIncidente = incident.titulo,
                                mensaje = incident.mensaje,
                                usuario = email
                            )
                        }
                    )
                },
                onAccionSecundaria = { accion ->
                    ejecutar(
                        accion,
                        { onNavigateToLogin(email) },
                        { incident ->
                            SoporteContacto.abrir(
                                context = context,
                                origen = "Registro",
                                tipoIncidente = incident.tipo.toString(),
                                tituloIncidente = incident.titulo,
                                mensaje = incident.mensaje,
                                usuario = email
                            )
                        }
                    )
                },
                onDismiss = onDismiss
            )
        }
    }
}
