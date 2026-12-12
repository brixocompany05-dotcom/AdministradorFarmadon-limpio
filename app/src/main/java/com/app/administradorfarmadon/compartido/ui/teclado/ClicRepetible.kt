package com.app.administradorfarmadon.compartido.ui.teclado

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Hace que un botón ejecute [onClick] al instante al tocarlo y repita de corrido mientras
 * la persona mantiene el dedo presionado (ideal para `Borrar` / `⌫`).
 */
fun Modifier.clicRepetibleAlMantener(
    habilitado: Boolean = true,
    delayInicialMs: Long = 320L,
    intervaloMs: Long = 58L,
    onClick: () -> Unit
): Modifier = composed {
    if (!habilitado) return@composed this
    val interactionSource = remember { MutableInteractionSource() }
    val onClickActual by rememberUpdatedState(onClick)
    this
        .indication(interactionSource, LocalIndication.current)
        .pointerInput(habilitado, delayInicialMs, intervaloMs) {
            coroutineScope {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                    val press = PressInteraction.Press(down.position)
                    interactionSource.tryEmit(press)
                    onClickActual()
                    val jobRepeticion = launch {
                        delay(delayInicialMs)
                        while (true) {
                            onClickActual()
                            delay(intervaloMs)
                        }
                    }
                    val up = try {
                        waitForUpOrCancellation()
                    } finally {
                        jobRepeticion.cancel()
                    }
                    interactionSource.tryEmit(
                        if (up != null) PressInteraction.Release(press)
                        else PressInteraction.Cancel(press)
                    )
                }
            }
        }
}
