package com.app.administradorfarmadon.inventario.compartido.ui.apple

import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tiempo máximo en milisegundos entre dos caracteres consecutivos para considerarlos parte
 * de una ráfaga de escáner hardware (pistola USB o Bluetooth HID).
 *
 * Las pistolas emiten cada carácter a velocidad de hardware (5 ms a 35 ms). Una persona
 * escribiendo a mano en un teclado físico tarda típicamente > 100 ms entre teclas.
 */
private const val INTERVALO_RAFAGA_SCANNER_MS = 65L

/**
 * Ventana de tiempo (ms) posterior a un escaneo exitoso durante la cual se suprimen
 * sufijos residuales enviados por la pistola (como LineFeed, Tab, Escape o Enter secundario),
 * evitando saltos de foco, apertura accidental de barras laterales o salidas de pantalla (R26/R27).
 */
private const val VENTANA_SUPRESION_SUFIJOS_MS = 350L

/**
 * Longitud mínima de caracteres para que un disparo de escáner sea reconocido como código válido.
 */
private const val LONGITUD_MINIMA_CODIGO = 3

/**
 * Interceptor de escaneo por hardware para pantallas de Inventario (SaaS Farmadon).
 *
 * Permite a la persona operar con manos libres: disparar la pistola de código de barras
 * en cualquier momento sin necesidad de tocar la pantalla ni enfocar manualmente
 * una caja de texto.
 *
 * - En la pantalla principal de inventario: envía el código al buscador y ejecuta la búsqueda/apertura.
 * - En la pantalla de crear producto: envía el código exclusivamente al campo de código de barras.
 * - En caso de ráfagas rápidas de pistola, intercepta y consume los eventos para que los caracteres
 *   no se escriban uno a uno (eliminando el efecto máquina de escribir y la desincronización de Compose).
 * - Suprime automáticamente los sufijos de retorno de carro, salto de línea, tabulación o escape que las
 *   pistolas envían tras el código, evitando que se dispare el botón Volver o el BackHandler de Android.
 * - Respeta estrictamente el ciclo de vida: solo la pantalla visible en primer plano ([Lifecycle.State.RESUMED])
 *   procesa los eventos, evitando interferencia con pantallas que estén en la pila de navegación previa (R1, R24).
 *
 * @param habilitado Indica si la escucha de escaneo está activa (debe ser false si hay diálogos modales abiertos).
 * @param onCodigoEscaneado Callback invocado con el código limpio al completarse el escaneo.
 */
@Composable
fun CapturaEscaneoHardware(
    habilitado: Boolean = true,
    onCodigoEscaneado: (String) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsState()
    val pantallaEnPrimerPlano = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val activo = habilitado && pantallaEnPrimerPlano

    if (!activo) return

    val view = LocalView.current
    val currentOnCodigoEscaneado by rememberUpdatedState(onCodigoEscaneado)
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(view, activo) {
        val buffer = StringBuilder()
        var ultimoTiempoCharMillis = 0L
        var ultimoEscaneoExitosoMillis = 0L
        var enterDownConsumido = false
        var flushJob: Job? = null

        val keyListener = View.OnKeyListener { _, keyCode, event ->
            if (!activo) return@OnKeyListener false

            val ahora = SystemClock.uptimeMillis()

            // 1. Si acabamos de procesar un escaneo exitoso, suprimir sufijos residuales
            // enviados por la pistola (Enter, NumPadEnter, Tab, LineFeed, Escape) para no mover foco
            // ni activar acciones en botones enfocados o disparar BackHandler (R26).
            if (ahora - ultimoEscaneoExitosoMillis < VENTANA_SUPRESION_SUFIJOS_MS) {
                if (keyCode == KeyEvent.KEYCODE_ENTER ||
                    keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
                    keyCode == KeyEvent.KEYCODE_TAB ||
                    keyCode == KeyEvent.KEYCODE_ESCAPE ||
                    keyCode == 130 /* KEYCODE_LINEFEED */) {
                    return@OnKeyListener true
                }
            }

            // 2. Manejo de ACTION_UP:
            // Si el ACTION_DOWN de este Enter fue consumido por el escaneo de la pistola,
            // consumimos OBLIGATORIAMENTE su ACTION_UP para que Compose no lo interprete
            // como un clic sobre el botón enfocado (por ejemplo el botón Volver) (R26).
            if (event.action != KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                    if (enterDownConsumido) {
                        enterDownConsumido = false
                        return@OnKeyListener true
                    }
                    if (ahora - ultimoEscaneoExitosoMillis < VENTANA_SUPRESION_SUFIJOS_MS) {
                        return@OnKeyListener true
                    }
                }
                return@OnKeyListener false
            }

            // 3. Comprobación de Enter / NumPadEnter en ACTION_DOWN: fin potencial de un código de barras
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                flushJob?.cancel()
                if (buffer.isNotEmpty()) {
                    val codigoAcumulado = buffer.toString().trim()
                    buffer.clear()
                    if (codigoAcumulado.length >= LONGITUD_MINIMA_CODIGO) {
                        ultimoEscaneoExitosoMillis = ahora
                        enterDownConsumido = true
                        currentOnCodigoEscaneado(codigoAcumulado)
                        return@OnKeyListener true
                    }
                }
                return@OnKeyListener false
            }

            // 4. Cancelación o limpieza si la pistola o el usuario envía Escape o Back:
            // Si había un buffer de código acumulándose, o estamos en la ventana de supresión,
            // consumimos el Escape para que no active el BackHandler de Android.
            if (keyCode == KeyEvent.KEYCODE_ESCAPE || keyCode == KeyEvent.KEYCODE_BACK) {
                flushJob?.cancel()
                val teniaBuffer = buffer.isNotEmpty()
                buffer.clear()
                if (teniaBuffer || (ahora - ultimoEscaneoExitosoMillis < VENTANA_SUPRESION_SUFIJOS_MS)) {
                    return@OnKeyListener true
                }
                return@OnKeyListener false
            }

            // 5. Captura de caracteres imprimibles
            val unicode = event.unicodeChar
            if (unicode != 0) {
                val c = unicode.toChar()
                if (c.isLetterOrDigit() || c in "-_.*#/") {
                    val intervalo = ahora - ultimoTiempoCharMillis

                    // Si pasó más tiempo del intervalo de ráfaga, no es una pistola (es tecleo humano)
                    val esRafagaHardware = buffer.isNotEmpty() && intervalo <= INTERVALO_RAFAGA_SCANNER_MS
                    if (intervalo > INTERVALO_RAFAGA_SCANNER_MS) {
                        buffer.clear()
                    }

                    buffer.append(c)
                    ultimoTiempoCharMillis = ahora

                    // Programar un flush de seguridad por si no llega Enter (pistolas sin sufijo configurado)
                    flushJob?.cancel()
                    if (esRafagaHardware) {
                        flushJob = coroutineScope.launch {
                            delay(220L)
                            if (buffer.isNotEmpty() && (SystemClock.uptimeMillis() - ultimoTiempoCharMillis >= 200L)) {
                                val codigoAcumulado = buffer.toString().trim()
                                buffer.clear()
                                if (codigoAcumulado.length >= LONGITUD_MINIMA_CODIGO) {
                                    ultimoEscaneoExitosoMillis = SystemClock.uptimeMillis()
                                    currentOnCodigoEscaneado(codigoAcumulado)
                                }
                            }
                        }

                        // Consumimos el evento ÚNICAMENTE si es una ráfaga activa de pistola (< 65ms entre teclas)
                        // para no atrapar ni bloquear el tecleo humano en teclado físico (R18, R22).
                        return@OnKeyListener true
                    }
                }
            }

            false
        }

        view.setOnKeyListener(keyListener)

        onDispose {
            flushJob?.cancel()
            buffer.clear()
            view.setOnKeyListener(null)
        }
    }
}
