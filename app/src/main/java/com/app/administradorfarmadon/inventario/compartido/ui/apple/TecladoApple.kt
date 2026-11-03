package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    val requester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val ime = WindowInsets.ime

    LaunchedEffect(tieneFoco) {
        if (!tieneFoco) return@LaunchedEffect

        val margenArribaPx = with(density) { 12.dp.toPx() }
        val holguraAbajoPx = with(density) { 24.dp.toPx() }
        val altoPx = with(density) { altoCampo.toPx() }
        val anchoPx = with(density) { 600.dp.toPx() }

        val rect = Rect(0f, -margenArribaPx, anchoPx, altoPx + holguraAbajoPx)

        suspend fun mostrar() {
            try {
                requester.bringIntoView(rect)
            } catch (_: Exception) {
                // Si la pantalla no puede desplazarse (contenedor fijo), se
                // deja el campo donde está: nunca se rompe la app.
            }
        }

        mostrar()
        snapshotFlow { ime.getBottom(density) }
            .distinctUntilChanged()
            .collectLatest { alturaTeclado ->
                if (alturaTeclado > 0) mostrar()
            }
    }

    return this
        .bringIntoViewRequester(requester)
        .onFocusChanged { tieneFoco = it.isFocused || it.hasFocus }
}
