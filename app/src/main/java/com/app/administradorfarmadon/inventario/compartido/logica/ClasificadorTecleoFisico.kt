package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Teclas que el clasificador necesita distinguir para el teclado físico.
 *
 * No describe el dispositivo: describe la intención de la tecla. La pistola y
 * el teclado envían las mismas teclas; la diferencia se decide por el ritmo y
 * la forma de la tanda, nunca por el nombre comercial del hardware.
 */
enum class TeclaFisica {
    CARACTER,
    ENTER,
    TAB,
    BACKSPACE,
    ESCAPE,
    OTRA
}

/**
 * Una tecla física ya traducida desde Android.
 *
 * @param tecla Tipo de tecla recibida.
 * @param caracter Carácter imprimible cuando [tecla] es [TeclaFisica.CARACTER].
 * @param tiempoMs Momento del evento en milisegundos.
 * @param repetida true si es el auto-repeat de una tecla mantenida.
 */
data class EventoTeclaFisica(
    val tecla: TeclaFisica,
    val caracter: Char? = null,
    val tiempoMs: Long,
    val repetida: Boolean = false
)

/**
 * Acción que la pantalla debe ejecutar después de clasificar una tecla.
 *
 * [Escribir.confirmadoHumano] separa el primer carácter de una posible ráfaga
 * del texto que ya se confirmó como humano: el eco inicial no debe minimizar
 * el teclado porque puede ser el comienzo de un escaneo.
 */
sealed interface AccionTecleoFisico {
    /** Escribe [texto] en el campo activo. */
    data class Escribir(
        val texto: String,
        val confirmadoHumano: Boolean
    ) : AccionTecleoFisico

    /** Confirma que el carácter ya escrito era tecleo humano, sin escribir otro. */
    data object ConfirmarHumano : AccionTecleoFisico

    /** Borra el último carácter del campo activo. */
    data object Borrar : AccionTecleoFisico

    /** Pasa al siguiente campo. */
    data object Siguiente : AccionTecleoFisico

    /** Entrega el código completo detectado como escaneo. */
    data class Escanear(val codigo: String) : AccionTecleoFisico

    /** Cierra el selector abierto. */
    data object CerrarSelector : AccionTecleoFisico
}

/**
 * Resultado de procesar una tecla o el silencio posterior.
 *
 * @param acciones Acciones a ejecutar en orden.
 * @param consumido true si la tecla ya fue atendida y no debe seguir al sistema.
 * @param esperarSilencio true si conviene programar el cierre por silencio.
 */
data class ResultadoTecleoFisico(
    val acciones: List<AccionTecleoFisico> = emptyList(),
    val consumido: Boolean = false,
    val esperarSilencio: Boolean = false
)

/**
 * Clasificador puro del tecleo físico: humano contra ráfaga de pistola.
 *
 * La regla es de comportamiento, no de identidad del dispositivo. Una pistola
 * HID y un teclado Bluetooth se presentan igual ante Android; por eso el
 * clasificador mira:
 *
 * - La separación entre teclas: una ráfaga rápida llega a 45 ms o menos.
 * - Una ráfaga lenta de pistola llega a 120 ms o menos y es mayormente dígitos.
 * - El silencio de 170 ms cierra una tanda sin Enter.
 * - La longitud mínima y la proporción de dígitos.
 * - El auto-repeat de una tecla mantenida, que una pistola no usa.
 *
 * El primer carácter se escribe al instante para que la persona vea respuesta.
 * Si la tanda se confirma como escaneo, se emite [AccionTecleoFisico.Borrar]
 * para retirar ese eco y luego [AccionTecleoFisico.Escanear] con el código
 * completo. Si la tanda es humana, se confirma el texto y se avisa a la
 * pantalla con [AccionTecleoFisico.ConfirmarHumano] o un [Escribir] confirmado.
 */
class ClasificadorTecleoFisico {

    companion object {
        /** Silencio que cierra una tanda cuando la pistola no manda Enter. */
        const val SILENCIO_MS = 170L

        private const val RAFAGA_RAPIDA_MS = 45L
        private const val RAFAGA_LENTA_MS = 120L
        private const val VENTANA_SUPRESION_SUFIJOS_MS = 350L
        private const val LONGITUD_MINIMA_RAFAGA = 4
        private const val LONGITUD_MINIMA_DIGITOS = 6
        private const val ESPACIO = 32
    }

    private val rafaga = StringBuilder()
    private var eco: Char? = null
    private var hardwarePuro = true
    private var ultimoTiempo = 0L
    private var ultimoEscaneo = 0L

    /** Deja el clasificador listo para una ficha nueva o después de un diálogo. */
    fun reiniciar() {
        rafaga.clear()
        eco = null
        hardwarePuro = true
        ultimoTiempo = 0L
        ultimoEscaneo = 0L
    }

    /**
     * Procesa una tecla física.
     *
     * @param evento Tecla ya traducida desde Android.
     * @return Acciones a ejecutar y si la tecla queda consumida.
     */
    fun procesar(evento: EventoTeclaFisica): ResultadoTecleoFisico {
        val ahora = evento.tiempoMs
        if (esSufijoSuprimido(evento, ahora)) {
            return ResultadoTecleoFisico(consumido = true)
        }

        return when (evento.tecla) {
            TeclaFisica.BACKSPACE -> procesarBackspace(ahora)
            TeclaFisica.ENTER, TeclaFisica.TAB -> procesarAvance(ahora)
            TeclaFisica.ESCAPE -> procesarEscape()
            TeclaFisica.CARACTER -> {
                val caracter = evento.caracter
                if (caracter == null || caracter.code < ESPACIO || Character.isISOControl(caracter)) {
                    ResultadoTecleoFisico(acciones = volcarTextoPendiente())
                } else if (evento.repetida) {
                    procesarRepeticion(caracter, ahora)
                } else {
                    procesarCaracter(caracter, ahora)
                }
            }
            TeclaFisica.OTRA -> ResultadoTecleoFisico(acciones = volcarTextoPendiente())
        }
    }

    /**
     * Cierra la tanda si pasó el silencio de la pistola.
     *
     * @param tiempoMs Momento en que se cumple el silencio.
     * @return Acciones a ejecutar; vacío si todavía no corresponde.
     */
    fun cerrarPorSilencio(tiempoMs: Long): ResultadoTecleoFisico {
        if (rafaga.isEmpty() && eco == null) return ResultadoTecleoFisico()
        if (tiempoMs - ultimoTiempo < SILENCIO_MS) return ResultadoTecleoFisico()
        return cerrarRafaga(tiempoMs, tecleoEnter = false)
    }

    private fun esSufijoSuprimido(evento: EventoTeclaFisica, ahora: Long): Boolean {
        if (ultimoEscaneo <= 0L ||
            ahora - ultimoEscaneo >= VENTANA_SUPRESION_SUFIJOS_MS
        ) {
            return false
        }
        return evento.tecla == TeclaFisica.ENTER ||
            evento.tecla == TeclaFisica.TAB ||
            evento.tecla == TeclaFisica.ESCAPE
    }

    private fun procesarBackspace(ahora: Long): ResultadoTecleoFisico {
        if (rafaga.isNotEmpty()) {
            rafaga.deleteCharAt(rafaga.length - 1)
            ultimoTiempo = ahora
            return ResultadoTecleoFisico(consumido = true, esperarSilencio = true)
        }
        limpiarPendiente()
        return ResultadoTecleoFisico(
            acciones = listOf(AccionTecleoFisico.Borrar),
            consumido = true
        )
    }

    private fun procesarAvance(ahora: Long): ResultadoTecleoFisico {
        if (rafaga.isNotEmpty() || eco != null) {
            return cerrarRafaga(ahora, tecleoEnter = true)
        }
        return ResultadoTecleoFisico(
            acciones = listOf(AccionTecleoFisico.Siguiente),
            consumido = true
        )
    }

    private fun procesarEscape(): ResultadoTecleoFisico {
        val acciones = mutableListOf<AccionTecleoFisico>()
        if (rafaga.isNotEmpty()) {
            acciones += AccionTecleoFisico.Escribir(rafaga.toString(), confirmadoHumano = true)
        } else if (eco != null) {
            acciones += AccionTecleoFisico.ConfirmarHumano
        }
        limpiarPendiente()
        acciones += AccionTecleoFisico.CerrarSelector
        return ResultadoTecleoFisico(acciones = acciones, consumido = true)
    }

    private fun procesarRepeticion(caracter: Char, ahora: Long): ResultadoTecleoFisico {
        val acciones = mutableListOf<AccionTecleoFisico>()
        if (rafaga.isNotEmpty()) {
            acciones += AccionTecleoFisico.Escribir(rafaga.toString(), confirmadoHumano = true)
        } else if (eco != null) {
            acciones += AccionTecleoFisico.ConfirmarHumano
        }
        limpiarPendiente()
        acciones += AccionTecleoFisico.Escribir(caracter.toString(), confirmadoHumano = true)
        ultimoTiempo = ahora
        return ResultadoTecleoFisico(acciones = acciones, consumido = true)
    }

    private fun procesarCaracter(caracter: Char, ahora: Long): ResultadoTecleoFisico {
        val gap = ahora - ultimoTiempo
        val acciones = mutableListOf<AccionTecleoFisico>()

        if (rafaga.isNotEmpty() && gap <= RAFAGA_LENTA_MS) {
            if (gap > RAFAGA_RAPIDA_MS) hardwarePuro = false
            rafaga.append(caracter)
            ultimoTiempo = ahora
            return ResultadoTecleoFisico(consumido = true, esperarSilencio = true)
        }

        if (rafaga.isNotEmpty()) {
            acciones += volcarTextoPendiente()
        } else if (eco != null && gap > RAFAGA_LENTA_MS) {
            // La pausa larga confirma que el carácter anterior era humano; la
            // pistola no deja un hueco así entre dos caracteres del código.
            acciones += AccionTecleoFisico.ConfirmarHumano
        }

        if (gap <= RAFAGA_LENTA_MS && eco != null) {
            if (gap > RAFAGA_RAPIDA_MS) hardwarePuro = false
            rafaga.append(caracter)
            ultimoTiempo = ahora
            return ResultadoTecleoFisico(
                acciones = acciones,
                consumido = true,
                esperarSilencio = true
            )
        }

        acciones += AccionTecleoFisico.Escribir(
            texto = caracter.toString(),
            confirmadoHumano = false
        )
        eco = caracter
        hardwarePuro = true
        ultimoTiempo = ahora
        return ResultadoTecleoFisico(
            acciones = acciones,
            consumido = true,
            esperarSilencio = true
        )
    }

    private fun cerrarRafaga(ahora: Long, tecleoEnter: Boolean): ResultadoTecleoFisico {
        val completo = (eco?.toString() ?: "") + rafaga.toString()
        val esPistaRapida = hardwarePuro && completo.length >= LONGITUD_MINIMA_RAFAGA
        val esPistaDigital = completo.length >= LONGITUD_MINIMA_DIGITOS &&
            esMayoriaDigitos(completo)

        val acciones = mutableListOf<AccionTecleoFisico>()
        if (completo.isNotBlank() && (esPistaRapida || esPistaDigital)) {
            if (eco != null) acciones += AccionTecleoFisico.Borrar
            acciones += AccionTecleoFisico.Escanear(completo.trim())
            ultimoEscaneo = ahora
        } else {
            if (rafaga.isNotEmpty()) {
                acciones += AccionTecleoFisico.Escribir(rafaga.toString(), confirmadoHumano = true)
            } else if (eco != null) {
                acciones += AccionTecleoFisico.ConfirmarHumano
            }
            if (tecleoEnter) acciones += AccionTecleoFisico.Siguiente
        }

        limpiarPendiente()
        return ResultadoTecleoFisico(acciones = acciones, consumido = true)
    }

    private fun volcarTextoPendiente(): List<AccionTecleoFisico> {
        val acciones = mutableListOf<AccionTecleoFisico>()
        if (rafaga.isNotEmpty()) {
            acciones += AccionTecleoFisico.Escribir(rafaga.toString(), confirmadoHumano = true)
        } else if (eco != null) {
            acciones += AccionTecleoFisico.ConfirmarHumano
        }
        limpiarPendiente()
        return acciones
    }

    private fun limpiarPendiente() {
        rafaga.clear()
        eco = null
        hardwarePuro = true
    }

    private fun esMayoriaDigitos(texto: String): Boolean {
        if (texto.isEmpty()) return false
        return texto.count { it.isDigit() } * 10 >= texto.length * 8
    }
}
