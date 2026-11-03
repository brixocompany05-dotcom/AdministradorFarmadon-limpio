package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import android.os.SystemClock
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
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
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Velocidad de una pistola rápida (USB enchufada o Bluetooth que dispara en ráfaga):
 * los caracteres llegan prácticamente juntos y no pasa de aquí.
 */
private const val RAFAGA_HARDWARE_MS = 45L

/**
 * Velocidad máxima de una pistola Bluetooth perezosa.
 *
 * Las pistolas baratas por Bluetooth pueden demorar hasta ~100 ms por carácter;
 * por encima de esto ya no se distingue una pistola de una persona tecleando rápido.
 */
private const val RAFAGA_LENTA_MS = 120L

/**
 * Silencio que cierra una tanda cuando la pistola no manda Enter (pistolas sin sufijo).
 *
 * Debe superar a [RAFAGA_LENTA_MS] para no cortar una ráfaga lenta por la mitad.
 */
private const val SILENCIO_PISTOLA_MS = 170L

/**
 * Longitud mínima de una tanda de dígitos para reconocerla como código de barras
 * cuando la pistola no manda Enter (EAN-8 equivale a 8 dígitos).
 */
private const val LONGITUD_MINIMA_PISTOLA_DIGITOS = 6

/** Ventana posterior a un escaneo exitoso en la que se consumen los sufijos residuales. */
private const val VENTANA_SUPRESION_SUFIJOS_MS = 350L

/** Primer carácter imprimible: el espacio. */
private const val ESPACIO = 32

/**
 * Dice si la tanda tiene formato de código de barras puramente numérico.
 *
 * Los códigos reales (EAN/UPC/Code128) son prácticamente todos dígitos; una mano
 * humana rara vez escribe 6 o más dígitos seguidos en una ráfaga.
 */
private fun esMayoriaDigitos(texto: String): Boolean {
    if (texto.isEmpty()) return false
    return texto.count { it.isDigit() } * 10 >= texto.length * 8
}

/**
 * Hace que un teclado físico escriba en la ficha igual que el panel derecho.
 *
 * Cada tecla viaja por los MISMOS caminos que el panel táctil (escribir,
 * borrar, siguiente campo), así que no hay una segunda lógica de captura:
 * la pantalla solo traduce teclas a esas acciones. Nunca abre el
 * teclado de Android.
 *
 * Detección de la pistola física (el código aparece de golpe, nunca letra por letra):
 * - El primer carácter se escribe al instante; si los siguientes llegan dentro de
 *   [RAFAGA_LENTA_MS], la tanda entera se retiene en silencio y NO se escribe nada.
 * - Cuando la tanda se confirma como escaneo, el carácter que se escribió al
 *   instante se retira del campo activo ([onRetirarEcoDirecto]) y el código
 *   completo entra de una sola vez a [onCodigoEscaneado]: el campo nunca se
 *   ve ensuciado por el disparo.
 * - Una tanda se reconoce como pistola si: (a) terminó en Enter y todos sus
 *   caracteres llegaron a [RAFAGA_HARDWARE_MS] (cualquier juego de caracteres,
 *   longitud ≥ 4), o (b) es mayoritariamente dígitos con longitud ≥ 6
 *   ([RAFAGA_LENTA_MS]), aunque no haya Enter (pistolas sin sufijo).
 * - Si la tanda no es una pistola, se vuelca de golpe al campo activo: nada
 *   se pierde y el orden se conserva (texto tecleado rápido).
 * - Tras un escaneo, los sufijos residuales de la pistola (Enter, Tab o
 *   Escape repetidos) se consumen en silencio durante [VENTANA_SUPRESION_SUFIJOS_MS].
 * - Con un diálogo encima o un guardado en curso ([habilitado] = false),
 *   la pistola y el teclado no escriben nada en la ficha.
 *
 * - Letras, números, símbolos y espacio: escriben en el campo activo.
 * - Retroceso: borra el último carácter.
 * - Enter o Tab: pasa al siguiente campo (o confirma la tanda de la pistola).
 * - Con Ctrl, Alt o Meta no se intercepta nada (atajos del sistema).
 *
 * @param habilitado false cuando hay un diálogo encima o se está guardando.
 * @param onTexto Recibe el texto escrito (puede traer varios caracteres de golpe).
 * @param onBorrar Borra el último carácter del campo activo.
 * @param onSiguiente Pasa al siguiente campo de la ficha.
 * @param onCodigoEscaneado Entrega el código completo disparado por la pistola.
 * @param onRetirarEcoDirecto Retira el carácter que se escribió al instante del campo
 *   activo; la pantalla lo implementa con su borrado ordinario del campo.
 */
@Composable
fun Modifier.tecladoFisicoCrearProducto(
    habilitado: Boolean,
    onTexto: (String) -> Unit,
    onBorrar: () -> Unit,
    onSiguiente: () -> Unit,
    onCodigoEscaneado: (String) -> Unit,
    onRetirarEcoDirecto: () -> Unit = {}
): Modifier {
    val scope = rememberCoroutineScope()
    // Tanda retenida de la pistola: no se escribe nada hasta confirmar qué es.
    val rafaga = remember { StringBuilder() }
    // Carácter escrito al instante por si resulta ser el inicio de una ráfaga (máximo uno).
    val ecoDirecto = remember { mutableStateOf<Char?>(null) }
    // true mientras TODAS las separaciones de la tanda fueron de pistola rápida.
    val hardwarePuro = remember { mutableStateOf(true) }
    val ultimoTiempo = remember { mutableLongStateOf(0L) }
    // Traba de cancelación del cierre por silencio (vive entre recomposiciones).
    val trabajoFlush = remember { mutableStateOf<Job?>(null) }
    // Momento del último escaneo confirmado (para callar sufijos residuales).
    val ultimoEscaneoMillis = remember { mutableLongStateOf(0L) }

    /**
     * Termina la tanda retenida sin que sea un escaneo: se vuelca de golpe al
     * campo activo. Lo tecleado rápido nunca se pierde ni se escribe letra por letra.
     */
    fun volcarRafagaComoTexto() {
        trabajoFlush.value?.cancel()
        trabajoFlush.value = null
        if (rafaga.isNotEmpty()) {
            val texto = rafaga.toString()
            rafaga.clear()
            onTexto(texto)
        }
        ecoDirecto.value = null
        hardwarePuro.value = true
    }

    /**
     * Confirma la tanda retenida como disparo de pistola: retira el carácter
     * escrito al instante del campo activo y entrega el código completo.
     */
    fun confirmarRafagaComoEscaneo(ahora: Long) {
        val codigo = (ecoDirecto.value?.toString() ?: "") + rafaga.toString()
        val teniaEco = ecoDirecto.value != null
        rafaga.clear()
        ecoDirecto.value = null
        hardwarePuro.value = true
        if (teniaEco) onRetirarEcoDirecto()
        ultimoEscaneoMillis.longValue = ahora
        onCodigoEscaneado(codigo.trim())
    }

    /**
     * Decide si la tanda retenida es una pistola o texto tecleado.
     *
     * Reglas: Enter con toda la tanda a velocidad [RAFAGA_HARDWARE_MS] y longitud
     * ≥ 4 (cualquier juego de caracteres), o tanda mayoritariamente dígitos de
     * longitud ≥ 6 a ritmo [RAFAGA_LENTA_MS] (pistolas sin sufijo, por silencio o con Enter).
     */
    fun cerrarRafaga(ahora: Long, tecleoEnter: Boolean) {
        trabajoFlush.value?.cancel()
        trabajoFlush.value = null
        val completo = (ecoDirecto.value?.toString() ?: "") + rafaga.toString()

        val esPistaRapida = hardwarePuro.value &&
            completo.length >= CodigoBarraHelper.LONGITUD_MINIMA
        val esPistaDigital = completo.length >= LONGITUD_MINIMA_PISTOLA_DIGITOS &&
            esMayoriaDigitos(completo)

        if (completo.isNotBlank() && (esPistaRapida || esPistaDigital)) {
            confirmarRafagaComoEscaneo(ahora)
        } else {
            volcarRafagaComoTexto()
            if (tecleoEnter) onSiguiente()
        }
    }

    /** Programa el cierre por silencio: pistolas que no mandan Enter. */
    fun programarCierrePorSilencio() {
        trabajoFlush.value?.cancel()
        trabajoFlush.value = scope.launch {
            delay(SILENCIO_PISTOLA_MS)
            cerrarRafaga(SystemClock.uptimeMillis(), tecleoEnter = false)
        }
    }

    return this.onPreviewKeyEvent { evento ->
        if (evento.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val ahora = SystemClock.uptimeMillis()

        if (!habilitado) {
            // Diálogo encima o guardado en curso: la pistola no escribe en la ficha.
            rafaga.clear()
            ecoDirecto.value = null
            hardwarePuro.value = true
            trabajoFlush.value?.cancel()
            trabajoFlush.value = null
            return@onPreviewKeyEvent false
        }
        if (evento.isCtrlPressed || evento.isAltPressed || evento.isMetaPressed) {
            return@onPreviewKeyEvent false
        }
        // Sufijos residuales de la pistola recién disparada: se consumen en silencio.
        if (ahora - ultimoEscaneoMillis.longValue < VENTANA_SUPRESION_SUFIJOS_MS &&
            (evento.key == Key.Enter || evento.key == Key.NumPadEnter ||
                evento.key == Key.Tab || evento.key == Key.Escape)
        ) {
            return@onPreviewKeyEvent true
        }

        when (evento.key) {
            Key.Backspace -> {
                if (rafaga.isNotEmpty()) {
                    rafaga.deleteCharAt(rafaga.length - 1)
                    programarCierrePorSilencio()
                } else {
                    onBorrar()
                }
                true
            }

            Key.Enter, Key.NumPadEnter, Key.Tab -> {
                if (rafaga.isNotEmpty() || ecoDirecto.value != null) {
                    cerrarRafaga(ahora, tecleoEnter = true)
                } else {
                    onSiguiente()
                }
                true
            }

            else -> {
                val caracter = evento.nativeKeyEvent.unicodeChar
                if (caracter >= ESPACIO && !Character.isISOControl(caracter)) {
                    val gap = ahora - ultimoTiempo.longValue
                    if (rafaga.isNotEmpty() && gap <= RAFAGA_LENTA_MS) {
                        // La tanda continúa a ritmo de pistola: se retiene en silencio.
                        if (gap > RAFAGA_HARDWARE_MS) hardwarePuro.value = false
                        rafaga.append(caracter.toChar())
                        ultimoTiempo.longValue = ahora
                        programarCierrePorSilencio()
                        return@onPreviewKeyEvent true
                    }
                    // Pausa larga: la tanda previa se escribe de golpe y esta empieza una nueva.
                    if (rafaga.isNotEmpty()) volcarRafagaComoTexto()
                    if (gap <= RAFAGA_LENTA_MS && ecoDirecto.value != null) {
                        // El carácter que se escribió al instante era el inicio de una pistola.
                        if (gap > RAFAGA_HARDWARE_MS) hardwarePuro.value = false
                        rafaga.append(caracter.toChar())
                        ultimoTiempo.longValue = ahora
                        programarCierrePorSilencio()
                        return@onPreviewKeyEvent true
                    }
                    // Inicio nuevo: se escribe al instante (eco) por si resulta una ráfaga.
                    onTexto(caracter.toChar().toString())
                    ecoDirecto.value = caracter.toChar()
                    hardwarePuro.value = true
                    ultimoTiempo.longValue = ahora
                    programarCierrePorSilencio()
                    true
                } else {
                    // Tecla no imprimible: primero se vuelca lo pendiente (nada se pierde).
                    volcarRafagaComoTexto()
                    false
                }
            }
        }
    }
}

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
