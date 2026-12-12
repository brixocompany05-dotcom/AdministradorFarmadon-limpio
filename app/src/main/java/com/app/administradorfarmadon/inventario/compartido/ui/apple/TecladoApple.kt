package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ALTURA_DOCK_VIORA_DP
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.RectVentana
import com.app.administradorfarmadon.compartido.ui.teclado.viora.aRectVentana
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ejecutarDespejeSobreViora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Teclado: la regla única de la casa.
 *
 * Ningún campo de texto puede quedar tapado por el teclado de la tablet. Este
 * modificador se lo garantiza a **todos** los campos de la app:
 *
 * 1. Cuando el campo recibe el foco, se pide que la pantalla lo muestre.
 * 2. Se pide con margen arriba (para no quedar pegado al borde) y con espacio
 *    extra abajo (para que se vea la etiqueta y la ayuda del campo).
 * 3. Cuando el teclado cambia de tamaño (o aparece), se vuelve a pedir el
 *    ajuste: por eso el campo nunca queda bajo el teclado ni medio fuera.
 *
 * Se aplica a los campos de texto, a los buscadores y a los selectores con
 * escritura. Es la diferencia entre "escribir con los ojos" y "escribir a
 * ciegas": la persona nunca tiene que cerrar el teclado a mano ni desplazar la
 * pantalla con el dedo para ver lo que está escribiendo.
 *
 * @receiver Modificador al que se le añade el comportamiento.
 * @param altoCampo Alto del campo (para calcular el rectángulo a mostrar).
 * @return Modificador con el comportamiento de teclado aplicado.
 */
@Composable
fun Modifier.visibleSobreTeclado(altoCampo: Dp = 52.dp): Modifier {
    var tieneFoco by remember { mutableStateOf(false) }
    var boundsCampo by remember { mutableStateOf(Rect.Zero) }
    val requester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    val controllerViora = LocalVioraKeyboardController.current
    val vioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val vioraVisible = controllerViora?.visible == true && vioraHabilitado
    val pantallaAltoDp = LocalConfiguration.current.screenHeightDp

    LaunchedEffect(
        tieneFoco,
        vioraVisible,
        controllerViora?.flotante,
        controllerViora?.desplazamientoYDp,
        controllerViora?.sesionActiva?.idCampo
    ) {
        if (!tieneFoco) return@LaunchedEffect

        val margenArribaPx = with(density) { 18.dp.toPx() }
        val holguraAbajoPx = with(density) { 24.dp.toPx() }
        val altoMinimoPx = with(density) { altoCampo.toPx() }
        val margenInferiorDockPx = with(density) { 10.dp.toPx() }
        val alturaFijaPx = with(density) { (ALTURA_DOCK_VIORA_DP + 10.dp).toPx() }
        val alturaVentanaFallbackPx = with(density) { pantallaAltoDp.dp.toPx() }

        val boundsActual: () -> RectVentana = {
            if (boundsCampo != Rect.Zero) {
                boundsCampo.aRectVentana()
            } else {
                RectVentana(0f, 0f, with(density) { 600.dp.toPx() }, altoMinimoPx)
            }
        }

        ejecutarDespejeSobreViora(
            requester = requester,
            controller = controllerViora,
            tecladoVioraVisible = vioraVisible,
            boundsCampoProvider = boundsActual,
            margenArribaPx = margenArribaPx,
            margenAbajoPx = holguraAbajoPx,
            alturaFijaDockPx = alturaFijaPx,
            margenInferiorDockPx = margenInferiorDockPx,
            alturaVentanaFallbackPx = alturaVentanaFallbackPx
        )

        snapshotFlow { ime.getBottom(density) }
            .distinctUntilChanged()
            .collectLatest { alturaTeclado ->
                if (alturaTeclado > 0) {
                    ejecutarDespejeSobreViora(
                        requester = requester,
                        controller = controllerViora,
                        tecladoVioraVisible = true,
                        boundsCampoProvider = boundsActual,
                        margenArribaPx = margenArribaPx,
                        margenAbajoPx = holguraAbajoPx,
                        alturaFijaDockPx = alturaTeclado.toFloat(),
                        margenInferiorDockPx = 0f,
                        alturaVentanaFallbackPx = alturaVentanaFallbackPx
                    )
                }
            }
    }

    return this
        .bringIntoViewRequester(requester)
        .onGloballyPositioned { coords ->
            boundsCampo = Rect(
                offset = coords.positionInWindow(),
                size = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
            )
        }
        .onFocusChanged { tieneFoco = it.isFocused || it.hasFocus }
}
