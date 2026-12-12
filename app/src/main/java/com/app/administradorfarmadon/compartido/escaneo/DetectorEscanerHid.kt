package com.app.administradorfarmadon.compartido.escaneo

/**
 * Reglas compartidas del lector de códigos por pistola (dispositivo HID).
 *
 * Una pistola de mostrador entrega el código como una ráfaga de caracteres muy
 * juntos (5 ms a 40 ms entre tecla y tecla) terminada en ENTER o TAB. Una
 * persona escribe a mano a velocidad humana (más de 100 ms entre tecla y tecla).
 *
 * Estas reglas viven en un solo lugar porque las usan dos pantallas que deben
 * decir exactamente lo mismo: el Punto de Venta y la Recepción de Pedidos.
 * Sin lógica duplicada: la misma detección y el mismo umbral en las dos.
 */
object ReglasEscanerHid {

    /** Intervalo máximo (ms) entre dos caracteres para que formen ráfaga de pistola. */
    const val INTERVALO_RAFAGA_MS = 65L

    /** Longitud mínima de caracteres para que un búfer se tome como código. */
    const val LONGITUD_MINIMA_CODIGO = 3

    /**
     * Espera máxima (ms) para devolver a un campo el carácter que se retuvo por
     * si era el inicio de una ráfaga. Si en este tiempo no llega otro carácter
     * pegado, era escritura humana y el carácter vuelve intacto al campo.
     */
    const val VENTANA_LIBERACION_MS = 95L

    /** Ventana (ms) en la que se silencian los sufijos que deja la pistola tras el código. */
    const val VENTANA_SUFIJOS_MS = 400L

    /**
     * Ventana (ms) en la que el último carácter que entró sigue considerándose
     * "caliente". Un terminador que llega dentro de esta ventana viene pegado al
     * código: es de la pistola y se consume SIEMPRE, así jamás activa un botón
     * con foco ni la acción del campo de texto.
     */
    const val VENTANA_ENTRADA_CALIENTE_MS = 260L

    /** Caracteres que forman parte de un código de barras o de lote. */
    fun esCaracterDeCodigo(c: Char): Boolean =
        c.isLetterOrDigit() || c in "-_.*#/"

    /**
     * ¿El texto acumulado tiene forma de código de barras?
     *
     * Un código de fábrica (EAN/UPC) es numérico y la app genera los internos
     * "FMD-…". Exigir al menos un dígito evita que tres letras tecleadas
     * rápido se confundan con un escaneo: la persona sigue escribiendo y su
     * Enter sigue siendo un Enter.
     */
    fun pareceCodigoDeBarras(texto: String): Boolean {
        val limpio = texto.trim()
        if (limpio.length < LONGITUD_MINIMA_CODIGO) return false
        return limpio.any { it.isDigit() }
    }
}

/**
 * Observador de ráfaga a NIVEL DE PANTALLA.
 *
 * Mira los caracteres que entran en la pantalla y arma el código. No consume
 * los caracteres imprimibles: si hay un campo de texto enfocado, ese campo
 * decide si los deja pasar (escritura humana) o los retiene (pistola). Lo que
 * sí hace este observador es consumir el TERMINADOR cuando la ráfaga fue real.
 *
 * Ese detalle es el que impide el cierre accidental de pantallas: el ENTER de
 * la pistola se consume en la raíz, antes de que llegue al botón de volver,
 * al BackHandler o a la acción IME del campo enfocado.
 */
class ObservadorEscanerHid(
    private val intervaloRafagaMs: Long = ReglasEscanerHid.INTERVALO_RAFAGA_MS,
    private val longitudMinimaCodigo: Int = ReglasEscanerHid.LONGITUD_MINIMA_CODIGO,
    /**
     * Regla que decide si lo acumulado es un código y no texto tecleado.
     * El mostrador exige forma de código de barras; la recepción acepta
     * cualquier referencia (los lotes son alfanuméricos).
     */
    private val esCodigoAceptado: (String) -> Boolean = { true }
) {
    private val buffer = StringBuilder()
    private var ultimoCaracterMs = 0L
    private var rafagaConfirmada = false
    private var ultimoCodigoMs = 0L

    /** Código acumulado hasta ahora. Vacío si no hay nada en curso. */
    val codigoEnCurso: String get() = buffer.toString().trim()

    /** Verdadero cuando ya se confirmó que lo que entra es una ráfaga de pistola. */
    val hayRafagaConfirmada: Boolean get() = rafagaConfirmada

    /**
     * Un carácter imprimible entró en la pantalla.
     *
     * No consume el evento: solo aprende. El campo enfocado es quien decide
     * si ese carácter se escribe o se descarta.
     */
    fun caracter(c: Char, ahoraMs: Long) {
        if (buffer.isEmpty()) {
            buffer.append(c)
            ultimoCaracterMs = ahoraMs
            rafagaConfirmada = false
            return
        }
        val intervalo = ahoraMs - ultimoCaracterMs
        if (intervalo <= intervaloRafagaMs) {
            rafagaConfirmada = true
            buffer.append(c)
        } else {
            // Pausa larga: lo anterior era escritura humana. Se rearma el búfer.
            buffer.clear()
            buffer.append(c)
            rafagaConfirmada = false
        }
        ultimoCaracterMs = ahoraMs
    }

    /**
     * El terminador (ENTER o TAB) llegó.
     *
     * @return El código completo si la ráfaga fue real y tiene largo suficiente;
     *   null si era un Enter de la persona (no se debe consumir).
     */
    fun terminador(ahoraMs: Long): String? {
        val codigo = buffer.toString().trim()
        val eraRafaga = rafagaConfirmada &&
            codigo.length >= longitudMinimaCodigo &&
            esCodigoAceptado(codigo)
        buffer.clear()
        rafagaConfirmada = false
        ultimoCaracterMs = 0L
        if (!eraRafaga) return null
        ultimoCodigoMs = ahoraMs
        return codigo
    }

    /**
     * El terminador TAB llegó.
     *
     * A diferencia de [terminador], una ráfaga que no era real NO borra el
     * búfer: el Tab de la persona solo mueve el foco y no debe inventar un
     * código ni perder lo que se venía escribiendo.
     */
    fun terminadorTab(ahoraMs: Long): String? {
        if (!rafagaConfirmada) return null
        return terminador(ahoraMs)
    }

    /**
     * True si el último carácter que entró al visor es "caliente": acaba de llegar.
     *
     * Un terminador pegado a ese carácter es de la pistola y debe consumirse
     * siempre, aunque el código no haya alcanzado la longitud mínima: así el ENTER
     * de la pistola nunca activa un botón con foco ni la acción IME del campo.
     */
    fun entradaCaliente(ahoraMs: Long): Boolean =
        ultimoCaracterMs > 0L && (ahoraMs - ultimoCaracterMs) <= ReglasEscanerHid.VENTANA_ENTRADA_CALIENTE_MS

    /**
     * Verdadero cuando el evento es un sufijo residual que deja la pistola
     * después del código (LineFeed, Tab o Escape extra). Se consume sin efecto
     * para que no mueva el foco ni dispare el cierre de la pantalla.
     */
    fun esSufijoResidual(ahoraMs: Long): Boolean =
        ultimoCodigoMs > 0L && (ahoraMs - ultimoCodigoMs) < ReglasEscanerHid.VENTANA_SUFIJOS_MS

    /** Deja el observador limpio (cambio de pantalla o de contexto). */
    fun reiniciar() {
        buffer.clear()
        ultimoCaracterMs = 0L
        rafagaConfirmada = false
        ultimoCodigoMs = 0L
    }
}
