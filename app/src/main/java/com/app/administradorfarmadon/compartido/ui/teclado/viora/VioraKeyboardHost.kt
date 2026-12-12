package com.app.administradorfarmadon.compartido.ui.teclado.viora

import android.view.inputmethod.EditorInfo
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import kotlinx.coroutines.awaitCancellation

/** Controlador Viora disponible para cualquier campo de la jerarquía Compose. */
val LocalVioraKeyboardController = staticCompositionLocalOf<VioraKeyboardController?> { null }

/** Recuerda una instancia estable del controlador Viora. */
@Composable
fun rememberVioraKeyboardController(): VioraKeyboardController = remember { VioraKeyboardController() }

/**
 * Envuelve la aplicación con el teclado Viora 2026.
 *
 * Intercepta toda solicitud de IME de esta ventana: crea la conexión de texto
 * del campo, jamás arranca el teclado nativo y dibuja el dock Viora. El cursor,
 * la selección y el parpadeo del campo siguen vivos porque la conexión es la
 * del propio editor. Si ya existe un controlador Viora más arriba (por ejemplo
 * dentro de un diálogo) se reutiliza: nunca hay dos teclados.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VioraKeyboardHost(
    controller: VioraKeyboardController = rememberVioraKeyboardController(),
    content: @Composable () -> Unit
) {
    val controllerPadre = LocalVioraKeyboardController.current
    val efectivo = controllerPadre ?: controller
    val tecladoSistema = LocalSoftwareKeyboardController.current

    // Lee la visibilidad fuera de la composición: abrir/cerrar el dock no
    // obliga a recomponer la app entera que lo rodea.
    LaunchedEffect(efectivo) {
        snapshotFlow { efectivo.visible }.collect { visible ->
            if (visible) tecladoSistema?.hide()
        }
    }

    // Si la persona apaga el teclado en pantalla en Preferencias de la Terminal,
    // cerramos cualquier sesión activa de inmediato sin esperar a perder el foco.
    LaunchedEffect(efectivo) {
        UxPrefs.tecladoVioraEnPantallaFlow.collect { habilitado ->
            if (!habilitado) efectivo.cerrar()
        }
    }

    // El estado recogido/completo vuelve como la persona lo dejó la última vez.
    LaunchedEffect(efectivo) {
        efectivo.sincronizarMinimizadoDesdePreferencia(UxPrefs.tecladoVioraMinimizado)
        UxPrefs.tecladoVioraMinimizadoFlow.collect { valor ->
            efectivo.sincronizarMinimizadoDesdePreferencia(valor)
        }
    }

    // Igual con el modo flotante y la posición donde la persona lo dejó.
    LaunchedEffect(efectivo) {
        efectivo.sincronizarFlotanteDesdePreferencia(
            UxPrefs.tecladoVioraFlotante,
            UxPrefs.tecladoVioraDesplX,
            UxPrefs.tecladoVioraDesplY
        )
        UxPrefs.tecladoVioraFlotanteFlow.collect { valor ->
            efectivo.sincronizarFlotanteDesdePreferencia(
                valor,
                UxPrefs.tecladoVioraDesplX,
                UxPrefs.tecladoVioraDesplY
            )
        }
    }

    val interceptor = remember(efectivo) {
        PlatformTextInputInterceptor { request, next ->
            val editorInfo = EditorInfo()
            val conexion: android.view.inputmethod.InputConnection? =
                request.createInputConnection(editorInfo)
            if (conexion == null) {
                next.startInputMethod(request)
            } else {
                efectivo.conectarSesionSistema(editorInfo, conexion)
                try {
                    awaitCancellation()
                } finally {
                    efectivo.desvincularConexion(conexion)
                    runCatching { conexion.closeConnection() }
                }
            }
        }
    }

    CompositionLocalProvider(LocalVioraKeyboardController provides efectivo) {
        InterceptPlatformTextInput(interceptor = interceptor) {
            content()
        }
        VioraKeyboardOverlay(controller = efectivo)
    }
}

/**
 * Envuelve el contenido de una ventana (diálogo o pantalla) con el teclado Viora único.
 *
 * Garantiza el host Viora en esta ventana (si ya hay uno arriba se reutiliza: nunca hay dos
 * teclados), bloquea el teclado del sistema y reserva el alto del dock Viora mientras está
 * visible para que ningún campo o botón quede cubierto.
 */
@Composable
fun ContenedorVentanaConTecladoViora(
    modifier: Modifier = Modifier.fillMaxSize(),
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    AplicarBloqueoTecladoVentana()
    // La franja reservada al teclado nunca debe verse blanca: en diálogo se transparenta
    // el fondo de la ventana para que allí se vea la pantalla de atrás, no un bloque blanco.
    val vistaContenedor = LocalView.current
    DisposableEffect(vistaContenedor) {
        val decor = (vistaContenedor as? DialogWindowProvider)?.window?.decorView
        val fondoPrevio = decor?.background
        decor?.background = null
        onDispose { decor?.background = fondoPrevio }
    }
    VioraKeyboardHost {
        Box(
            modifier = modifier,
            contentAlignment = contentAlignment
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .despejarTecladoViora(),
                contentAlignment = contentAlignment,
                content = content
            )
        }
    }
}

/**
 * Devuelve el alto inferior animado que ocupa el teclado Viora activo en pantalla,
 * o `0.dp` cuando está cerrado o deshabilitado en preferencias.
 */
@Composable
fun rememberPaddingInferiorTecladoViora(): Dp {
    val controller = LocalVioraKeyboardController.current
    val tecladoHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val visible = controller?.visible == true && tecladoHabilitado
    val paddingAnimado by animateDpAsState(
        targetValue = if (visible) controller.reservaAlturaDp else 0.dp,
        animationSpec = tween(
            durationMillis = if (visible) 155 else 125,
            easing = if (visible) FastOutSlowInEasing else FastOutLinearInEasing
        ),
        label = "paddingTecladoViora"
    )
    return paddingAnimado
}

/**
 * Reserva dinámicamente el espacio inferior del teclado Viora para que los contenedores
 * desplazables reduzcan su ventana útil y ningún campo quede cubierto debajo del teclado.
 */
@Composable
fun Modifier.despejarTecladoViora(): Modifier =
    padding(bottom = rememberPaddingInferiorTecladoViora())

/**
 * Monta el contenedor Viora propio únicamente si ningún ancestro proveyó el controlador.
 * Ideal para pantallas que pueden abrirse dentro de otro flujo o directamente.
 *
 * @param despejarTeclado Cuando ya existe un controlador arriba y es `true`, reserva abajo
 * el alto del dock Viora para evitar solapamientos en pantallas o paneles independientes.
 */
@Composable
fun ProveedorTecladoVioraSiFalta(
    modifier: Modifier = Modifier.fillMaxSize(),
    despejarTeclado: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    if (LocalVioraKeyboardController.current != null) {
        val mod = if (despejarTeclado) modifier.despejarTecladoViora() else modifier
        Box(modifier = mod, content = content)
    } else {
        ContenedorVentanaConTecladoViora(
            modifier = modifier,
            contentAlignment = Alignment.TopStart,
            content = content
        )
    }
}
