package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.ui.componentes.ExecutiveInput
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuarioValidador
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.Zap

/**
 * Datos personales y de contacto con sugerencia automática de correo en 1 toque
 * para evitar escribir direcciones repetitivas desde cero (R33).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsuarioPasoIdentidad(
    state: UsuariosUiState,
    onFieldChanged: (String, String) -> Unit,
    onDominioSeleccionado: (String) -> Unit,
    onSugerenciaCorreo: (String) -> Unit = {},
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier,
    focusPasswordSiguiente: FocusRequester? = null
) {
    val dominios = listOf("@gmail.com", "@icloud.com", "@outlook.com", "@hotmail.com")
    val correoSugerido = if (state.esModoCreacion) {
        UsuarioValidador.sugerirCorreoDesdeNombre(state.formNombre)
    } else ""
    val focusNombre = remember { FocusRequester() }
    val focusDni = remember { FocusRequester() }
    val focusTel = remember { FocusRequester() }
    val focusEmail = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val controllerViora = LocalVioraKeyboardController.current
    val cerrarTeclado = {
        controllerViora?.cerrar()
        focusManager.clearFocus(force = true)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ExecutiveInput(
            s = s,
            label = "Nombre completo",
            value = state.formNombre,
            placeholder = "Ej. María López",
            errorText = state.formErrores["nombre"],
            focusRequester = focusNombre,
            imeAction = ImeAction.Next,
            tecladoVioraId = "usuario_paso_nombre",
            alSiguienteTeclado = { runCatching { focusDni.requestFocus() } },
            onImeAction = { runCatching { focusDni.requestFocus() } },
            onClear = { onFieldChanged("nombre", "") },
            onValueChange = { onFieldChanged("nombre", it) }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                ExecutiveInput(
                    s = s,
                    label = "DNI / Documento",
                    value = state.formDni,
                    placeholder = "8 a 12 dígitos",
                    keyboardType = KeyboardType.Number,
                    errorText = state.formErrores["dni"],
                    focusRequester = focusDni,
                    imeAction = ImeAction.Next,
                    tecladoVioraId = "usuario_paso_dni",
                    alSiguienteTeclado = { runCatching { focusTel.requestFocus() } },
                    onImeAction = { runCatching { focusTel.requestFocus() } },
                    onClear = { onFieldChanged("dni", "") },
                    onValueChange = { onFieldChanged("dni", it) }
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                ExecutiveInput(
                    s = s,
                    label = "Teléfono móvil",
                    value = state.formTelefono,
                    placeholder = "9 dígitos",
                    keyboardType = KeyboardType.Phone,
                    errorText = state.formErrores["telefono"],
                    focusRequester = focusTel,
                    imeAction = if (state.esModoCreacion) ImeAction.Next else ImeAction.Done,
                    tecladoVioraId = "usuario_paso_telefono",
                    cerrarTecladoAlListo = !state.esModoCreacion,
                    alSiguienteTeclado = if (state.esModoCreacion) {
                        { runCatching { focusEmail.requestFocus() } }
                    } else null,
                    alListoTeclado = if (!state.esModoCreacion) cerrarTeclado else null,
                    onImeAction = {
                        if (state.esModoCreacion) runCatching { focusEmail.requestFocus() } else cerrarTeclado()
                    },
                    onClear = { onFieldChanged("telefono", "") },
                    onValueChange = { onFieldChanged("telefono", it) }
                )
            }
        }

        ExecutiveInput(
            s = s,
            label = "Correo electrónico para iniciar sesión",
            value = state.formEmail,
            placeholder = "correo@gmail.com",
            keyboardType = KeyboardType.Email,
            errorText = state.formErrores["email"],
            readOnly = !state.esModoCreacion,
            focusRequester = focusEmail,
            imeAction = if (focusPasswordSiguiente != null && state.esModoCreacion) ImeAction.Next else ImeAction.Done,
            tecladoVioraId = "usuario_paso_email",
            cerrarTecladoAlListo = focusPasswordSiguiente == null || !state.esModoCreacion,
            alSiguienteTeclado = if (focusPasswordSiguiente != null && state.esModoCreacion) {
                { runCatching { focusPasswordSiguiente.requestFocus() } }
            } else {
                null
            },
            alListoTeclado = if (focusPasswordSiguiente == null && state.esModoCreacion) cerrarTeclado else null,
            onImeAction = {
                if (focusPasswordSiguiente != null && state.esModoCreacion) {
                    runCatching { focusPasswordSiguiente.requestFocus() }
                } else {
                    cerrarTeclado()
                }
            },
            onClear = if (state.esModoCreacion) {
                { onFieldChanged("email", "") }
            } else null,
            onValueChange = { onFieldChanged("email", it) }
        )

        if (state.esModoCreacion) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (correoSugerido.isNotBlank() && !state.formEmail.equals(correoSugerido, ignoreCase = true)) {
                    Surface(
                        onClick = { onSugerenciaCorreo(correoSugerido) },
                        shape = CircleShape,
                        color = EstiloApple.acento.copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, EstiloApple.acento.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Zap,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Usar $correoSugerido",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = EstiloApple.acento,
                                maxLines = 1
                            )
                        }
                    }
                }

                dominios.forEach { dominio ->
                    Surface(
                        onClick = { onDominioSeleccionado(dominio) },
                        shape = CircleShape,
                        color = EstiloApple.fondoPista,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                    ) {
                        Text(
                            text = dominio,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        } else {
            Text(
                text = "El correo identifica la cuenta y no se edita aquí. Si olvidó su clave, recupérala en la pestaña Seguridad.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                color = FDColors.TextTertiary
            )
        }
    }
}
