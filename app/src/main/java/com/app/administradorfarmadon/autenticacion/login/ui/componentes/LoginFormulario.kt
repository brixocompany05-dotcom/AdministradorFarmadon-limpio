package com.app.administradorfarmadon.autenticacion.login.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import com.app.administradorfarmadon.autenticacion.compartido.ui.AnimacionesM3E
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.logica.LoginUiState
import com.app.administradorfarmadon.autenticacion.login.logica.ResultadoValidacionLogin
import com.app.administradorfarmadon.autenticacion.login.logica.ValidadorLogin
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonLiquidoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

private val DOMINIOS_RAPIDOS_LOGIN = listOf("gmail.com", "hotmail.com", "outlook.com")

/**
 * Consola de acceso de Viora con diseño táctil integrado (R31, R32, R33).
 *
 * Presenta en una sola pieza equilibrada el formulario de credenciales a la izquierda
 * (correo, píldoras rápidas de dominio en un toque, contraseña y acceso directo) y el
 * teclado táctil Apple integrado en un panel inset a la derecha, con indicador vivo del
 * campo activo y tecla de acción contextual (`Siguiente` / `Entrar`).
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
 * @param isImeVisible true si el teclado del sistema está abierto.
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

    // Política de producto: nunca invocar el teclado del sistema; se usa el teclado Apple integrado.
    AplicarBloqueoTecladoVentana()

    var campoActivo by remember { mutableStateOf(if (uiState.usuario.isNotBlank()) "contrasena" else "usuario") }
    var modoDominioPersonalizado by remember { mutableStateOf(false) }
    var mostrarGuiaFaltante by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.usuario, uiState.contrasena) {
        mostrarGuiaFaltante = false
    }

    LaunchedEffect(campoActivo) {
        val fr = when (campoActivo) {
            "usuario" -> userFocusRequester
            "contrasena" -> passwordFocusRequester
            else -> null
        }
        runCatching { fr?.requestFocus() }
    }

    val validacion = ValidadorLogin.validarCampos(uiState.usuario, uiState.contrasena)
    val formularioValido = validacion is ResultadoValidacionLogin.Valido
    val correoInvalido = uiState.usuario.trim().isBlank() || !uiState.usuario.contains("@")
    val errorCorreo = if (mostrarGuiaFaltante && correoInvalido) {
        "Ingresa un correo electrónico válido"
    } else null
    val errorContrasena = if (mostrarGuiaFaltante && !correoInvalido && uiState.contrasena.isBlank()) {
        "Ingresa tu contraseña"
    } else null

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        LoginFormColumna(
            s = s,
            uiState = uiState,
            campoActivo = campoActivo,
            modoDominioPersonalizado = modoDominioPersonalizado,
            formularioValido = formularioValido,
            errorCorreo = errorCorreo,
            errorContrasena = errorContrasena,
            userFocusRequester = userFocusRequester,
            passwordFocusRequester = passwordFocusRequester,
            isProgrammaticScroll = isProgrammaticScroll,
            onCampoActivoChange = { campoActivo = it },
            onUsuarioChange = { nuevo ->
                if (!nuevo.contains("@")) modoDominioPersonalizado = false
                onUsuarioChange(nuevo)
            },
            onDominioRapidoClick = { dominio ->
                val base = uiState.usuario.substringBefore("@")
                modoDominioPersonalizado = false
                campoActivo = "usuario"
                onUsuarioChange("$base@$dominio")
                runCatching { userFocusRequester.requestFocus() }
            },
            onOtroDominioClick = {
                val base = uiState.usuario.substringBefore("@")
                val dominioActual = uiState.usuario.substringAfter("@", "")
                val esPreset = DOMINIOS_RAPIDOS_LOGIN.any { it.equals(dominioActual, ignoreCase = true) }
                modoDominioPersonalizado = true
                campoActivo = "usuario"
                val nuevoCorreo = if (esPreset || !uiState.usuario.contains("@")) "$base@" else uiState.usuario
                onUsuarioChange(nuevoCorreo)
                runCatching { userFocusRequester.requestFocus() }
            },
            onLimpiarUsuario = {
                modoDominioPersonalizado = false
                campoActivo = "usuario"
                onUsuarioChange("")
            },
            onContrasenaChange = onContrasenaChange,
            onIngresarClick = {
                keyboardController?.hide()
                onIngresarClick()
            },
            onListoEnContrasena = {
                when {
                    formularioValido && !uiState.cargando -> {
                        keyboardController?.hide()
                        onIngresarClick()
                    }
                    correoInvalido -> {
                        mostrarGuiaFaltante = true
                        campoActivo = "usuario"
                        runCatching { userFocusRequester.requestFocus() }
                    }
                    else -> {
                        mostrarGuiaFaltante = true
                        campoActivo = "contrasena"
                        runCatching { passwordFocusRequester.requestFocus() }
                    }
                }
            },
            onRecuperarContrasena = onRecuperarContrasena,
            onNavigateToRegistro = onNavigateToRegistro,
            onNavigateToExpediente = onNavigateToExpediente,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(min = 320.dp, max = 480.dp)
        )
    }
}

/**
 * Columna izquierda del formulario de acceso con título, campos enfocados,
 * píldoras de dominio de un toque, botón líquido y accesos secundarios.
 */
@Composable
private fun LoginFormColumna(
    s: MedidaAdaptativa,
    uiState: LoginUiState,
    campoActivo: String,
    modoDominioPersonalizado: Boolean,
    formularioValido: Boolean,
    errorCorreo: String?,
    errorContrasena: String?,
    userFocusRequester: FocusRequester,
    passwordFocusRequester: FocusRequester,
    isProgrammaticScroll: MutableState<Boolean>,
    onCampoActivoChange: (String) -> Unit,
    onUsuarioChange: (String) -> Unit,
    onDominioRapidoClick: (String) -> Unit,
    onOtroDominioClick: () -> Unit,
    onLimpiarUsuario: () -> Unit,
    onContrasenaChange: (String) -> Unit,
    onIngresarClick: () -> Unit,
    onListoEnContrasena: () -> Unit,
    onRecuperarContrasena: () -> Unit,
    onNavigateToRegistro: () -> Unit,
    onNavigateToExpediente: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Iniciar sesión",
                color = EstiloApple.textoTitulo,
                style = EstiloApple.tituloGrande.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp
                )
            )
            Text(
                text = "Ingresa tus credenciales para acceder al sistema",
                color = EstiloApple.textoSecundario,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ExecutiveInput(
                s = s,
                label = "Correo electrónico",
                value = uiState.usuario,
                icon = Icons.Default.Email,
                placeholder = "usuario@gmail.com",
                errorText = errorCorreo,
                onValueChange = onUsuarioChange,
                focusRequester = userFocusRequester,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                isProgrammaticScroll = isProgrammaticScroll,
                onImeAction = { onCampoActivoChange("contrasena") },
                onFocused = { focused -> if (focused) onCampoActivoChange("usuario") },
                colorCampo = EstiloApple.fondoCampoLogin,
                colorCampoActivo = EstiloApple.fondoCampoLoginActivo,
                colorBordeReposo = EstiloApple.bordeCampoLogin,
                isActive = campoActivo == "usuario",
                cursorAntesDeArroba = !modoDominioPersonalizado,
                onClear = onLimpiarUsuario,
                onEnterPressed = { onCampoActivoChange("contrasena") },
                tecladoVioraId = "login_usuario",
                modoTecladoViora = ModoTecladoViora.CREDENCIALES,
                alSiguienteTeclado = { onCampoActivoChange("contrasena") }
            )

            SelectorDominiosCorreo(
                correoActual = uiState.usuario,
                modoDominioPersonalizado = modoDominioPersonalizado,
                onSeleccionarDominio = onDominioRapidoClick,
                onSeleccionarOtro = onOtroDominioClick
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ExecutiveInput(
                s = s,
                label = "Contraseña",
                value = uiState.contrasena,
                icon = Icons.Default.Lock,
                isPassword = true,
                placeholder = "Tu contraseña",
                errorText = errorContrasena,
                onValueChange = onContrasenaChange,
                focusRequester = passwordFocusRequester,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                isProgrammaticScroll = isProgrammaticScroll,
                onImeAction = onListoEnContrasena,
                onFocused = { focused -> if (focused) onCampoActivoChange("contrasena") },
                colorCampo = EstiloApple.fondoCampoLogin,
                colorCampoActivo = EstiloApple.fondoCampoLoginActivo,
                colorBordeReposo = EstiloApple.bordeCampoLogin,
                isActive = campoActivo == "contrasena",
                onEnterPressed = onListoEnContrasena,
                tecladoVioraId = "login_contrasena",
                modoTecladoViora = ModoTecladoViora.ALFANUMERICO,
                alListoTeclado = onListoEnContrasena,
                cerrarTecladoAlListo = false
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "¿Olvidaste tu contraseña?",
                    color = EstiloApple.acento,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onRecuperarContrasena() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        BotonLiquidoApple(
            texto = "Entrar a Viora",
            onClick = onIngresarClick,
            habilitado = !uiState.cargando && formularioValido,
            cargando = uiState.cargando,
            textoCargando = "Entrando…",
            iconoFinal = Icons.AutoMirrored.Filled.ArrowForward,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "¿Nueva farmacia?",
                    color = EstiloApple.textoSecundario,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp)
                )
                Text(
                    text = "Registrarla",
                    color = EstiloApple.acento,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onNavigateToRegistro() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            Text(
                text = "Ver expediente",
                color = EstiloApple.textoSecundario,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onNavigateToExpediente() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Fila de píldoras de autocompletado rápido de dominio de correo (R31, R33).
 *
 * Permite completar `@gmail.com`, `@hotmail.com` u `@outlook.com` en un solo toque,
 * o elegir `Otro` para mover el cursor después del `@` y escribir un dominio propio.
 */
@Composable
private fun SelectorDominiosCorreo(
    correoActual: String,
    modoDominioPersonalizado: Boolean,
    onSeleccionarDominio: (String) -> Unit,
    onSeleccionarOtro: () -> Unit
) {
    val tieneArroba = correoActual.contains("@")
    val dominioActual = if (tieneArroba) correoActual.substringAfter("@", "") else ""
    val esOtroActivo = modoDominioPersonalizado ||
        (tieneArroba && dominioActual.isNotBlank() &&
            DOMINIOS_RAPIDOS_LOGIN.none { it.equals(dominioActual, ignoreCase = true) })

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DOMINIOS_RAPIDOS_LOGIN.forEach { dominio ->
            val activo = !modoDominioPersonalizado &&
                tieneArroba &&
                dominioActual.equals(dominio, ignoreCase = true)
            PildoraDominioLogin(
                etiqueta = "@$dominio",
                activo = activo,
                onClick = { onSeleccionarDominio(dominio) }
            )
        }

        PildoraDominioLogin(
            etiqueta = "Otro",
            activo = esOtroActivo,
            onClick = onSeleccionarOtro
        )
    }
}

@Composable
private fun PildoraDominioLogin(
    etiqueta: String,
    activo: Boolean,
    onClick: () -> Unit
) {
    val fondo by animateColorAsState(
        targetValue = if (activo) EstiloApple.acento.copy(alpha = 0.16f) else EstiloApple.fondoPillLogin,
        animationSpec = AnimacionesM3E.fastEffects(),
        label = "fondoDominio"
    )
    val borde by animateColorAsState(
        targetValue = if (activo) EstiloApple.acento.copy(alpha = 0.7f) else EstiloApple.bordePillLogin,
        animationSpec = AnimacionesM3E.fastEffects(),
        label = "bordeDominio"
    )
    val colorTexto by animateColorAsState(
        targetValue = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
        animationSpec = AnimacionesM3E.fastEffects(),
        label = "textoDominio"
    )

    Box(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(fondo)
            .border(BorderStroke(1.dp, borde), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = etiqueta,
            color = colorTexto,
            style = EstiloApple.auxiliar.copy(
                fontSize = 11.5.sp,
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}
