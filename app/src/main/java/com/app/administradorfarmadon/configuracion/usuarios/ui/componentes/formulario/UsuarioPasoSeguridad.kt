package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.ui.componentes.ExecutiveInput
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import compose.icons.FeatherIcons
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.HelpCircle
import compose.icons.feathericons.Key
import compose.icons.feathericons.Shield

/**
 * Contraseña inicial con generación automática en 1 toque (creación)
 * o recuperación con Soporte BRIXO y baja controlada (edición).
 */
@Composable
fun UsuarioPasoSeguridad(
    state: UsuariosUiState,
    esPropioFormulario: Boolean,
    onFieldChanged: (String, String) -> Unit,
    onGenerarClaveFacil: () -> Unit = {},
    onEnviarRestablecimiento: () -> Unit,
    onSolicitarEliminar: () -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier,
    focusRequesterPassword: FocusRequester? = null
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.esModoCreacion) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Acceso y contraseña",
                    style = EstiloApple.tituloGrupo
                )
                Surface(
                    onClick = onGenerarClaveFacil,
                    shape = CircleShape,
                    color = EstiloApple.acento.copy(alpha = 0.12f),
                    border = BorderStroke(0.7.dp, EstiloApple.acento.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Key,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Generar clave fácil",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.acento
                        )
                    }
                }
            }

            val focusManager = LocalFocusManager.current
            val controllerViora = LocalVioraKeyboardController.current
            val cerrarTeclado = {
                controllerViora?.cerrar()
                focusManager.clearFocus(force = true)
            }
            val requesterClave = focusRequesterPassword ?: remember { FocusRequester() }
            ExecutiveInput(
                s = s,
                label = "Contraseña inicial",
                value = state.formPassword,
                isPassword = true,
                placeholder = "Mínimo 6 caracteres o toca Generar",
                errorText = state.formErrores["password"],
                focusRequester = requesterClave,
                imeAction = ImeAction.Done,
                tecladoVioraId = "usuario_paso_password",
                cerrarTecladoAlListo = true,
                alListoTeclado = cerrarTeclado,
                onImeAction = cerrarTeclado,
                onValueChange = { onFieldChanged("password", it) }
            )

            if (state.formPassword.isNotBlank() && state.formErrores["password"] == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EstiloApple.fondoPista, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = FeatherIcons.Shield,
                        contentDescription = null,
                        tint = EstiloApple.verde,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Clave asignada: ${state.formPassword} · Quedará respaldada en Soporte BRIXO.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = FDColors.TextPrimary
                    )
                }
            }
        } else {
            val emailActual = state.formEmail.trim().lowercase()
            val solicitudYaEnviada = state.solicitudClaveEnviadaEmail != null &&
                state.solicitudClaveEnviadaEmail.equals(emailActual, ignoreCase = true)

            Surface(
                color = EstiloApple.fondoPista,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = 0.5.dp,
                    color = if (solicitudYaEnviada) EstiloApple.verde.copy(alpha = 0.4f) else FDColors.Border
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    (if (solicitudYaEnviada) EstiloApple.verde else EstiloApple.acento).copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (solicitudYaEnviada) FeatherIcons.CheckCircle else FeatherIcons.HelpCircle,
                                contentDescription = null,
                                tint = if (solicitudYaEnviada) EstiloApple.verde else EstiloApple.acento,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (solicitudYaEnviada) "Solicitud enviada a Soporte BRIXO" else "¿Olvidó su contraseña?",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = if (solicitudYaEnviada) {
                                    "Abre Soporte en el menú izquierdo para recibir la clave en el chat."
                                } else {
                                    "Pide la clave en el chat directo con Soporte BRIXO."
                                },
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (emailActual.isNotBlank()) {
                            Surface(
                                color = EstiloApple.fondoTarjeta,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Text(
                                    text = emailActual,
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                    color = EstiloApple.textoSecundario,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        } else {
                            Box(modifier = Modifier.weight(1f))
                        }

                        BotonPastilla(
                            texto = when {
                                state.solicitandoClaveSoporte -> "Abriendo…"
                                solicitudYaEnviada -> "Solicitada"
                                else -> "Pedir en Soporte"
                            },
                            icono = if (solicitudYaEnviada) FeatherIcons.CheckCircle else FeatherIcons.HelpCircle,
                            onClick = onEnviarRestablecimiento,
                            principal = !solicitudYaEnviada,
                            destacado = solicitudYaEnviada,
                            colorTexto = if (solicitudYaEnviada) EstiloApple.verde else null,
                            habilitado = !solicitudYaEnviada && !state.solicitandoClaveSoporte,
                            cargando = state.solicitandoClaveSoporte
                        )
                    }
                }
            }

            if (state.usuarioSeleccionado?.dadoDeBaja != true && !esPropioFormulario) {
                LineaFina()

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Zona sensible",
                        style = EstiloApple.tituloGrupo.copy(color = EstiloApple.rojo)
                    )
                    BotonTexto(
                        texto = "Dar de baja a este colaborador",
                        onClick = onSolicitarEliminar,
                        color = EstiloApple.rojo
                    )
                    Text(
                        text = "Conserva su historial y permite recontratarlo después.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary
                    )
                }
            }
        }
    }
}
