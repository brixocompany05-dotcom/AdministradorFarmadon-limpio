package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Cierra el selector abierto al tocar cualquier zona que no sea un control.
 *
 * Se coloca en el contenedor raíz de la pantalla. Los campos, botones,
 * interruptores y teclas conservan su propio toque; solo las zonas vacías
 * —cabecera, línea de estado, márgenes o espacios entre tarjetas— llegan
 * aquí. No pinta nada, no mueve el foco y no compite con el desplazamiento.
 *
 * @param onClick Aviso al tocar una zona vacía.
 */
@Composable
fun Modifier.cierraSelectorAlTocarFondo(onClick: () -> Unit): Modifier {
    val accionActual by rememberUpdatedState(onClick)
    return pointerInput(Unit) {
        detectTapGestures(onTap = { accionActual() })
    }
}
