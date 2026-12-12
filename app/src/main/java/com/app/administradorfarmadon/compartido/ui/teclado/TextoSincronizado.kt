package com.app.administradorfarmadon.compartido.ui.teclado

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Estado síncrono local para campos de texto conectados a un `StateFlow` o `ViewModel`.
 *
 * Mantiene el [TextFieldValue] local actualizado al instante en cada pulsación de tecla
 * y filtra emisiones atrasadas del flujo externo para que ninguna letra se pierda ni
 * el cursor salte al final mientras la persona escribe rápido.
 */
@Stable
class EstadoTextoSincronizado internal constructor(
    valorInicial: String,
    alEmitirTextoInicial: (String) -> Unit
) {
    var value by mutableStateOf(TextFieldValue(valorInicial, TextRange(valorInicial.length)))
        private set

    internal var alEmitirTexto: (String) -> Unit = alEmitirTextoInicial
    private var ultimoTextoEnviado: String = valorInicial
    private val enviosPendientes = ArrayDeque<String>()

    fun onValueChange(nuevo: TextFieldValue) {
        value = nuevo
        if (nuevo.text != ultimoTextoEnviado) {
            ultimoTextoEnviado = nuevo.text
            enviosPendientes.addLast(nuevo.text)
            alEmitirTexto(nuevo.text)
        }
    }

    fun onTextoDirecto(texto: String) {
        onValueChange(TextFieldValue(texto, TextRange(texto.length)))
    }

    fun limpiar() {
        enviosPendientes.clear()
        ultimoTextoEnviado = ""
        value = TextFieldValue("")
        alEmitirTexto("")
    }

    internal fun sincronizarDesdeExterno(textoExterno: String) {
        val idx = enviosPendientes.indexOf(textoExterno)
        if (idx >= 0) {
            repeat(idx + 1) { enviosPendientes.removeFirst() }
        } else if (textoExterno != value.text) {
            ultimoTextoEnviado = textoExterno
            value = TextFieldValue(textoExterno, TextRange(textoExterno.length))
        }
    }
}

@Composable
fun rememberTextoSincronizado(
    textoExterno: String,
    onTextoCambiado: (String) -> Unit
): EstadoTextoSincronizado {
    val onTextoActual by rememberUpdatedState(onTextoCambiado)
    val estado = remember { EstadoTextoSincronizado(textoExterno) { onTextoActual(it) } }
    estado.alEmitirTexto = { onTextoActual(it) }
    LaunchedEffect(textoExterno) {
        estado.sincronizarDesdeExterno(textoExterno)
    }
    return estado
}
