package com.app.administradorfarmadon.compartido.ui.teclado.viora

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Estado visual de un campo conectado al teclado Viora.
 *
 * @property value Texto y selección que debe dibujar `BasicTextField`.
 * @property onValueChange Aplica una edición o movimiento de cursor al campo y al teclado.
 */
@Stable
data class CampoTextoVioraEstado(
    val value: TextFieldValue,
    val onValueChange: (TextFieldValue) -> Unit
)

/**
 * Mantiene sincronizados el texto visible y la posición del cursor con el teclado Viora,
 * sin esperar a una corrutina posterior.
 *
 * El editor usa [TextFieldValue] porque la sobrecarga de `BasicTextField` que solo recibe
 * `String` no permite conservar el cursor cuando el teclado inserta una letra. Esta pieza
 * es la única dueña de esa sincronización.
 *
 * @param idCampo Identificador estable del campo conectado al teclado.
 * @param valorActual Texto autoritativo que publica la pantalla o ViewModel.
 * @return Estado listo para `BasicTextField`.
 */
@Composable
fun rememberCampoTextoViora(
    idCampo: String,
    valorActual: String
): CampoTextoVioraEstado {
    val controller = LocalVioraKeyboardController.current
    val sesion by remember(controller, idCampo, valorActual) {
        derivedStateOf {
            controller?.sesionActiva?.takeIf {
                it.idCampo == idCampo && it.valorActual == valorActual
            }
        }
    }
    var seleccionUsuario by remember {
        mutableStateOf(TextFieldValue(valorActual, TextRange(valorActual.length)))
    }

    val value = calcularTextFieldValueViora(
        valorActual = valorActual,
        visible = seleccionUsuario,
        cursorSesion = sesion?.cursorPos
    )
    val onValueChange: (TextFieldValue) -> Unit = { nuevo ->
        seleccionUsuario = nuevo
        controller?.actualizarCursor(idCampo, nuevo.selection.start, nuevo.text)
    }

    return CampoTextoVioraEstado(
        value = value,
        onValueChange = onValueChange
    )
}

/**
 * Proyecta el texto autoritativo y el cursor del teclado al valor visual del editor.
 *
 * Si el texto cambió fuera del teclado, el cursor va al final. Si el teclado sigue activo,
 * manda su posición para que la barra quede después de la letra recién insertada.
 */
internal fun calcularTextFieldValueViora(
    valorActual: String,
    visible: TextFieldValue,
    cursorSesion: Int?
): TextFieldValue {
    val cambioTexto = visible.text != valorActual
    val cambioCursor = cursorSesion != null && visible.selection.start != cursorSesion
    if (!cambioTexto && !cambioCursor) return visible

    val cursorObjetivo = when {
        cursorSesion != null -> cursorSesion
        cambioTexto -> valorActual.length
        else -> visible.selection.start
    }.coerceIn(0, valorActual.length)

    return visible.copy(
        text = valorActual,
        selection = TextRange(cursorObjetivo),
        composition = if (cambioTexto) null else visible.composition
    )
}
