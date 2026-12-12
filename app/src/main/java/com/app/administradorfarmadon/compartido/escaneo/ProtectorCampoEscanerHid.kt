package com.app.administradorfarmadon.compartido.escaneo

/**
 * Protector de un CAMPO DE TEXTO frente a la pistola.
 *
 * La pistola dispara sus caracteres pegados. Si el campo de texto los acepta,
 * ensucia el buscador, abre el teclado virtual y el Enter final termina
 * disparando la acción del campo. Este protector mira el ritmo de entrada:
 *
 * - Retiene el primer carácter por si arranca una ráfaga.
 * - Mientras llegan caracteres pegados, los retiene todos: el campo sigue
 *   limpio. La ráfaga se confirma cuando el texto acumulado forma un código
 *   válido (misma regla que la pantalla).
 * - Si la ráfaga nunca llega a formar un código, lo retenido era escritura
 *   humana: vuelve al campo intacto y en orden.
 *
 * Vive aparte del [ObservadorEscanerHid] porque cada uno tiene una única
 * responsabilidad: uno arma el código de pantalla, el otro cuida el campo.
 * Ambos comparten las MISMAS reglas de ritmo y de forma de código, así que
 * siempre coinciden en si lo que entra es una pistola o una persona.
 */
class ProtectorCampoEscanerHid(
    private val intervaloRafagaMs: Long = ReglasEscanerHid.INTERVALO_RAFAGA_MS,
    /**
     * Regla que decide si lo acumulado es un código y no texto tecleado.
     * Debe ser la MISMA que usa el [ObservadorEscanerHid] de la pantalla.
     */
    private val esCodigoAceptado: (String) -> Boolean = { true }
) {
    /** Qué debe hacer el campo con el carácter que acaba de entrar. */
    sealed interface Decision {
        /**
         * El carácter quedó retenido por si era el inicio de una ráfaga.
         * El campo debe seguir como está; el protector lo devolverá si era
         * escritura humana.
         */
        data class Retener(val valorBase: String) : Decision

        /**
         * Ráfaga confirmada: el carácter se consume y el campo debe quedar
         * con el valor que tenía en [valorBase].
         */
        data class Rafaga(val valorBase: String) : Decision

        /**
         * Era escritura humana: el campo debe mostrar [texto] y el carácter
         * queda consumido (el protector ya lo tiene).
         */
        data class TextoHumano(val texto: String) : Decision

        /** El carácter puede pasar normal: tecleo humano. */
        data object DejarPasar : Decision
    }

    private val retenido = StringBuilder()
    private var valorBase = ""
    private var ultimoCaracterMs = 0L
    private var enRafaga = false
    private var modoHumano = false

    /** Verdadero mientras el protector cree que hay una ráfaga en curso. */
    val hayRafagaEnCurso: Boolean get() = enRafaga

    /**
     * Un carácter imprimible entró en el campo.
     *
     * @param c Carácter recibido.
     * @param ahoraMs Reloj monotónico del evento.
     * @param valorCampo Texto que el campo tiene en este momento.
     */
    fun caracter(c: Char, ahoraMs: Long, valorCampo: String): Decision {
        // 1) Ráfaga confirmada: todo lo que llega pegado se consume y el campo
        //    vuelve al valor que tenía antes de la ráfaga.
        if (enRafaga) {
            if ((ahoraMs - ultimoCaracterMs) <= intervaloRafagaMs) {
                retenido.append(c)
                ultimoCaracterMs = ahoraMs
                return Decision.Rafaga(valorBase)
            }
            // La ráfaga terminó: esta tecla lenta es de la persona.
            enRafaga = false
            modoHumano = true
            reiniciarVigilancia(c, ahoraMs, valorCampo)
            return Decision.DejarPasar
        }

        // 2) Ya sabemos que esto es tecleo: el carácter pasa, pero se vigila el
        //    grupo por si aparece una ráfaga de pistola encima.
        if (modoHumano) {
            if (retenido.isEmpty()) {
                reiniciarVigilancia(c, ahoraMs, valorCampo)
                return Decision.DejarPasar
            }
            if ((ahoraMs - ultimoCaracterMs) <= intervaloRafagaMs) {
                retenido.append(c)
                ultimoCaracterMs = ahoraMs
                if (esCodigoAceptado(retenido.toString())) {
                    enRafaga = true
                    return Decision.Rafaga(valorBase)
                }
                return Decision.DejarPasar
            }
            reiniciarVigilancia(c, ahoraMs, valorCampo)
            return Decision.DejarPasar
        }

        // 3) Primer carácter: podría ser el inicio de una ráfaga. Se retiene.
        if (retenido.isEmpty()) {
            retenido.append(c)
            valorBase = valorCampo
            ultimoCaracterMs = ahoraMs
            return Decision.Retener(valorBase)
        }

        // 4) Caracteres pegados: la ráfaga sigue en marcha hasta que lo
        //    acumulado forme un código válido. El campo no recibe nada.
        if ((ahoraMs - ultimoCaracterMs) <= intervaloRafagaMs) {
            retenido.append(c)
            ultimoCaracterMs = ahoraMs
            if (esCodigoAceptado(retenido.toString())) {
                enRafaga = true
                return Decision.Rafaga(valorBase)
            }
            return Decision.Retener(valorBase)
        }

        // 5) Pausa larga: lo retenido era escritura humana. Vuelve con este carácter.
        val texto = valorBase + retenido.toString() + c
        limpiar()
        modoHumano = true
        ultimoCaracterMs = ahoraMs
        return Decision.TextoHumano(texto)
    }

    /**
     * Venció la espera: el carácter retenido era escritura humana y vuelve
     * al campo. Devuelve null cuando no hay nada pendiente.
     */
    fun expirar(ahoraMs: Long): Decision? {
        if (retenido.isEmpty() || enRafaga || modoHumano) return null
        if ((ahoraMs - ultimoCaracterMs) < ReglasEscanerHid.VENTANA_LIBERACION_MS) return null
        val texto = valorBase + retenido.toString()
        limpiar()
        modoHumano = true
        return Decision.TextoHumano(texto)
    }

    /** Limpia el protector (cambio de pantalla, de campo o de contexto). */
    fun reiniciar() {
        limpiar()
        modoHumano = false
        enRafaga = false
    }

    private fun reiniciarVigilancia(c: Char, ahoraMs: Long, valorCampo: String) {
        retenido.clear()
        retenido.append(c)
        valorBase = valorCampo
        ultimoCaracterMs = ahoraMs
    }

    private fun limpiar() {
        retenido.clear()
        ultimoCaracterMs = 0L
    }
}
