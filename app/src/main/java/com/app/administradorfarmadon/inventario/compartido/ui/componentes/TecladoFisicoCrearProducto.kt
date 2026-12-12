package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import android.os.SystemClock
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.app.administradorfarmadon.inventario.compartido.logica.AccionTecleoFisico
import com.app.administradorfarmadon.inventario.compartido.logica.ClasificadorTecleoFisico
import com.app.administradorfarmadon.inventario.compartido.logica.EventoTeclaFisica
import com.app.administradorfarmadon.inventario.compartido.logica.ResultadoTecleoFisico
import com.app.administradorfarmadon.inventario.compartido.logica.TeclaFisica
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Conecta el teclado físico con la ficha sin mirar el nombre del dispositivo.
 *
 * Android presenta igual una pistola HID y un teclado Bluetooth. Por eso este
 * adaptador no intenta adivinar el hardware: traduce las teclas a
 * [EventoTeclaFisica] y deja que [ClasificadorTecleoFisico] decida si la tanda
 * es tecleo humano o una ráfaga de pistola.
 *
 * - El primer carácter se escribe al instante; si la tanda se confirma como
 *   escaneo, se borra ese eco y se entrega el código completo.
 * - El texto humano confirmado avisa con [onTecleoHumano]. Ese aviso es el
 *   único que puede minimizar el teclado en pantalla; el eco inicial y la
 *   pistola no lo hacen.
 * - Una tecla mantenida se trata como humana, no como pistola.
 * - Escape cierra el selector abierto.
 * - Con Ctrl, Alt o Meta no se intercepta nada.
 *
 * @param habilitado false cuando hay un diálogo encima o se está guardando.
 * @param onTexto Recibe el texto escrito (puede traer varios caracteres de golpe).
 * @param onBorrar Borra el último carácter del campo activo.
 * @param onSiguiente Pasa al siguiente campo de la ficha.
 * @param onCodigoEscaneado Entrega el código completo detectado como escaneo.
 * @param onTecleoHumano Aviso cuando la tanda ya se confirmó como tecleo humano.
 * @param onEscape Aviso al presionar Escape; la pantalla lo usa para cerrar el selector.
 */
@Composable
fun Modifier.tecladoFisicoCrearProducto(
    habilitado: Boolean,
    onTexto: (String) -> Unit,
    onBorrar: () -> Unit,
    onBorrarTodo: () -> Unit = {},
    onPegar: () -> Unit = {},
    onSiguiente: () -> Unit,
    onCodigoEscaneado: (String) -> Unit,
    onTecleoHumano: () -> Unit = {},
    onEscape: () -> Unit = {}
): Modifier {
    val scope = rememberCoroutineScope()
    val clasificador = remember { ClasificadorTecleoFisico() }
    val trabajoSilencio = remember { mutableStateOf<Job?>(null) }

    /**
     * Ejecuta las acciones del clasificador en el orden en que fueron emitidas.
     * El borrado del eco siempre ocurre antes del escaneo, y el aviso humano
     * solo después de un texto confirmado.
     */
    fun ejecutar(resultado: ResultadoTecleoFisico) {
        resultado.acciones.forEach { accion ->
            when (accion) {
                is AccionTecleoFisico.Escribir -> {
                    onTexto(accion.texto)
                    if (accion.confirmadoHumano) onTecleoHumano()
                }

                AccionTecleoFisico.ConfirmarHumano -> onTecleoHumano()
                AccionTecleoFisico.Borrar -> onBorrar()
                AccionTecleoFisico.Siguiente -> onSiguiente()
                is AccionTecleoFisico.Escanear -> onCodigoEscaneado(accion.codigo)
                AccionTecleoFisico.CerrarSelector -> onEscape()
            }
        }
    }

    /** Programa el cierre de la tanda cuando la pistola no manda Enter. */
    fun programarCierrePorSilencio() {
        trabajoSilencio.value?.cancel()
        trabajoSilencio.value = scope.launch {
            delay(ClasificadorTecleoFisico.SILENCIO_MS)
            ejecutar(clasificador.cerrarPorSilencio(SystemClock.uptimeMillis()))
        }
    }

    return this.onPreviewKeyEvent { evento ->
        if (evento.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val ahora = SystemClock.uptimeMillis()

        if (!habilitado) {
            // Diálogo encima o guardado en curso: no se escribe nada en la ficha.
            trabajoSilencio.value?.cancel()
            trabajoSilencio.value = null
            clasificador.reiniciar()
            return@onPreviewKeyEvent false
        }
        if (evento.isCtrlPressed) {
            // Atajos universales con teclado físico:
            // Ctrl + A o Ctrl + Backspace -> borrar/limpiar todo el campo activo de una sola tajada.
            if (evento.key == Key.A || evento.key == Key.Backspace) {
                onBorrarTodo()
                return@onPreviewKeyEvent true
            }
            // Ctrl + V -> Pegar contenido del portapapeles en el campo activo de inmediato.
            if (evento.key == Key.V) {
                onPegar()
                return@onPreviewKeyEvent true
            }
            return@onPreviewKeyEvent false
        }
        if (evento.key == Key.Delete) {
            // Tecla Delete / Supr física: borra todo el campo activo de una tajada.
            onBorrarTodo()
            return@onPreviewKeyEvent true
        }
        if (evento.isAltPressed || evento.isMetaPressed) {
            return@onPreviewKeyEvent false
        }

        trabajoSilencio.value?.cancel()
        trabajoSilencio.value = null

        val tecla = when (evento.key) {
            Key.Backspace -> TeclaFisica.BACKSPACE
            Key.Enter, Key.NumPadEnter -> TeclaFisica.ENTER
            Key.Tab -> TeclaFisica.TAB
            Key.Escape -> TeclaFisica.ESCAPE
            else -> TeclaFisica.CARACTER
        }

        val unicode = if (tecla == TeclaFisica.CARACTER) {
            evento.nativeKeyEvent.unicodeChar
        } else {
            0
        }
        val caracter = if (unicode >= ESPACIO && !Character.isISOControl(unicode)) {
            unicode.toChar()
        } else {
            null
        }

        val resultado = clasificador.procesar(
            EventoTeclaFisica(
                tecla = if (tecla == TeclaFisica.CARACTER && caracter == null) {
                    TeclaFisica.OTRA
                } else {
                    tecla
                },
                caracter = caracter,
                tiempoMs = ahora,
                repetida = evento.nativeKeyEvent.repeatCount > 0
            )
        )
        ejecutar(resultado)
        if (resultado.esperarSilencio) programarCierrePorSilencio()
        resultado.consumido
    }
}

/** Primer carácter imprimible: el espacio. */
private const val ESPACIO = 32

/**
 * Pide el foco para el contenedor que recibe el teclado físico.
 *
 * Sin un elemento enfocado las teclas no llegan a la pantalla. El foco se
 * vuelve a pedir cuando se cierra un diálogo, porque la ventana del diálogo
 * se lo lleva mientras está abierta.
 *
 * @param reclamarDeNuevo Valor que cambia cuando conviene volver a pedir el foco.
 * @return Modificador con el foco ya conectado.
 */
@Composable
fun Modifier.recibeTecladoFisico(reclamarDeNuevo: Any?): Modifier {
    val foco = remember { FocusRequester() }
    LaunchedEffect(reclamarDeNuevo) {
        runCatching { foco.requestFocus() }
    }
    return this
        .focusRequester(foco)
        .focusable()
}
