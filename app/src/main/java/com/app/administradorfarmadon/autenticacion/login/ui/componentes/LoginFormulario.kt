package com.app.administradorfarmadon.autenticacion.login.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.logica.LoginUiState
import com.app.administradorfarmadon.autenticacion.login.logica.ResultadoValidacionLogin
import com.app.administradorfarmadon.autenticacion.login.logica.ValidadorLogin
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonLiquidoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Formulario de acceso de Viora, con el aspecto de iOS.
 *
 * Campos "inset" de vidrio, botón principal líquido y enlaces discretos. Con el
 * teclado abierto la acción se oculta: la persona está escribiendo, no
 * confirmando, y un botón debajo del teclado solo estorba.
 *
 * @param s Medidas adaptativas del sistema de diseño Farmadon.
 * @param uiState Estado inmutable Padre ([LoginUiState]).
 * @param userFocusRequester Controlador de foco para el campo de usuario/correo.
 * @param passwordFocusRequester Controlador de foco para el campo de contraseña.
 * @param isProgrammaticScroll Señal para coordinar desplazamiento programático al enfocar.
 * @param onUsuarioChange Notifica cambio de texto en el campo de usuario al Padre.
 * @param onContrasenaChange Notifica cambio de texto en el campo de contraseña al Padre.
 * @param onIngresarClick Dispara la solicitud de inicio de sesión hacia el Padre.
 * @param onRecuperarContrasena Solicita el flujo de recuperación de clave.
 * @param onNavigateToRegistro Callback para navegar al registro de nueva farmacia.
 * @param onNavigateToExpediente Callback para consultar el expediente.
 * @param isImeVisible true si el teclado está abierto.
 * @param esOscuro true si la pantalla se dibuja en tema oscuro.
 */
@Composable
fun LoginContent(
    s: MedidaAdaptativa,
    uiState: LoginUiState,
    userFocusRequester: FocusRequester,
    passwordFocusRequester: FocusRequester,
    isProgrammaticScroll: MutableState<Boolean>,
    onUsuarioChange: (String) -> Unit,
    onContrasenaChange: (String) -> Unit,
    onIngresarClick: () -> Unit,
    onRecuperarContrasena: () -> Unit,
    onNavigateToRegistro: () -> Unit = {},
    onNavigateToExpediente: () -> Unit = {},
    isImeVisible: Boolean = false,
    esOscuro: Boolean = true
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    val colorFondoCampo = if (esOscuro) {
        Color.White.copy(alpha = 0.07f)
    } else {
        EstiloApple.fondoCampo
    }
    val colorTitulo = if (esOscuro) Color.White else FDColors.TextPrimary
    val colorSecundario = if (esOscuro) Color.White.copy(alpha = 0.55f) else FDColors.TextSecondary

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Título de la consola
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Iniciar sesión",
                color = colorTitulo,
                style = androidx.compose.material3.MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp
                )
            )
            Text(
                text = "Entra con tu correo y contraseña.",
                color = colorSecundario,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
            )
        }

        // Campos
        ExecutiveInput(
            s = s,
            label = "Correo electrónico",
            value = uiState.usuario,
            icon = Icons.Default.Email,
            placeholder = "tu@correo.com",
            onValueChange = onUsuarioChange,
            focusRequester = userFocusRequester,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
            isProgrammaticScroll = isProgrammaticScroll,
            onImeAction = {
                // Si la contraseña ya está escrita, Enter ENÍA: no tiene sentido
                // saltar a un campo que ya está lleno.
                if (uiState.contrasena.isNotBlank()) {
                    keyboardController?.hide()
                    onIngresarClick()
                } else {
                    passwordFocusRequester.requestFocus()
                }
            },
            colorCampo = colorFondoCampo
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ExecutiveInput(
                s = s,
                label = "Contraseña",
                value = uiState.contrasena,
                icon = Icons.Default.Lock,
                isPassword = true,
                placeholder = "Tu contraseña",
                onValueChange = onContrasenaChange,
                focusRequester = passwordFocusRequester,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                isProgrammaticScroll = isProgrammaticScroll,
                onImeAction = {
                    // Done es lo mismo que tocar ENTRAR: una sola puerta.
                    // Si falta un dato, la validación lo dice; nunca se calla.
                    keyboardController?.hide()
                    onIngresarClick()
                },
                colorCampo = colorFondoCampo
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                BotonTexto(
                    texto = "¿Olvidaste tu contraseña?",
                    onClick = { onRecuperarContrasena() },
                    color = colorSecundario
                )
            }
        }

        // Acción principal: botón líquido con la luz recorriéndolo.
        if (!isImeVisible) {
            BotonLiquidoApple(
                texto = "Entrar a Viora",
                onClick = {
                    keyboardController?.hide()
                    onIngresarClick()
                },
                // Una sola verdad de "¿el formulario está completo?": la misma
                // validación que decide el envío (ValidadorLogin), sin reglas sueltas.
                habilitado = !uiState.cargando &&
                    ValidadorLogin.validarCampos(uiState.usuario, uiState.contrasena) is ResultadoValidacionLogin.Valido,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
            )
        }

        // Enlaces de siempre abajo, discretos.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "¿Nueva farmacia?",
                    color = colorSecundario,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp)
                )
                BotonTexto(
                    texto = "Registrarla",
                    onClick = onNavigateToRegistro
                )
            }

            BotonTexto(
                texto = "Ver expediente",
                onClick = onNavigateToExpediente,
                color = colorSecundario
            )
        }
    }
}
