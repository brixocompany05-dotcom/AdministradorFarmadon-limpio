package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoOperativoTurno
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * DÍAS CONTABLES — UNA SOLA VERDAD (capa lógica).
 *
 * Todo juicio de fecha (¿es de jornada anterior? ¿está vencido? ¿cómo se
 * nombra?) vive aquí. El modelo solo guarda marcas de tiempo y textos
 * ya formateados; la UI solo los muestra.
 */
fun zonaLima(): TimeZone = ZonaComercial.horaria()

/** Inicio del día Lima (00:00) en ms. El turno pertenece al día en que se abrió. */
fun inicioDiaLima(ms: Long): Long {
    val cal = Calendar.getInstance(zonaLima()).apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

/**
 * Convierte lo que entrega el DatePicker (medianoche UTC del día visto en
 * pantalla) al inicio del MISMO día en Lima. Sin esto, elegir el 29 filtraba
 * el 28 (Lima va 5 horas detrás de UTC).
 */
fun diaLimaDeFechaUtc(msUtc: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = msUtc
    }
    val lima = Calendar.getInstance(zonaLima()).apply {
        clear()
        set(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH),
            utc.get(Calendar.DAY_OF_MONTH),
            0, 0, 0
        )
        set(Calendar.MILLISECOND, 0)
    }
    return lima.timeInMillis
}

/** ¿Sigue abierto pero su día calendario (Lima) ya pasó? Única verdad de fecha del POS. */
fun esJornadaAnterior(aperturaMs: Long, estaAbierta: Boolean, ahoraMs: Long): Boolean {
    if (!estaAbierta || aperturaMs <= 0L) return false
    return esDiaAnterior(aperturaMs, ahoraMs)
}

/**
 * Única verdad para "¿este instante es de un día Lima anterior a hoy?".
 * Reemplaza cualquier cálculo suelto de calendario en otras clases:
 * toda decisión de turno vencido o borrador viejo pasa por aquí.
 */
fun esDiaAnterior(timestampMs: Long, ahoraMs: Long = HoraServidor.ahoraMs()): Boolean {
    if (timestampMs <= 0L) return false
    val calMarca = Calendar.getInstance(zonaLima()).apply { timeInMillis = timestampMs }
    val calHoy = Calendar.getInstance(zonaLima()).apply { timeInMillis = ahoraMs }
    return calMarca.get(Calendar.YEAR) < calHoy.get(Calendar.YEAR) ||
        (calMarca.get(Calendar.YEAR) == calHoy.get(Calendar.YEAR) &&
            calMarca.get(Calendar.DAY_OF_YEAR) < calHoy.get(Calendar.DAY_OF_YEAR))
}

/** Versión testeable del estado operativo: misma verdad, con reloj inyectable. */
fun estadoOperativoDe(estadoCaja: EstadoCaja, ahoraMs: Long = HoraServidor.ahoraMs()): EstadoOperativoTurno {
    if (estadoCaja.estado != CajaSesion.ESTADO_ABIERTA || estadoCaja.aperturaMs <= 0L) return EstadoOperativoTurno.CAJA_CERRADA
    return if (esJornadaAnterior(estadoCaja.aperturaMs, true, ahoraMs)) EstadoOperativoTurno.TURNO_VENCIDO else EstadoOperativoTurno.OPERATIVO
}

fun EstadoCaja.esDeJornadaAnterior(ahoraMs: Long = HoraServidor.ahoraMs()): Boolean =
    esJornadaAnterior(aperturaMs, estado == CajaSesion.ESTADO_ABIERTA, ahoraMs)

fun CajaSesion.esDeJornadaAnterior(ahoraMs: Long = System.currentTimeMillis()): Boolean =
    esJornadaAnterior(aperturaMs, estado == CajaSesion.ESTADO_ABIERTA, ahoraMs)

val EstadoCaja.esCajaPendienteDeOtroDia: Boolean get() = esDeJornadaAnterior()

val EstadoCaja.esTurnoVencido: Boolean get() = esDeJornadaAnterior()

val EstadoCaja.estadoOperativo: EstadoOperativoTurno
    get() = estadoOperativoDe(this)

/** Fecha corta/larga de apertura: viven en el modelo como simple formato
 * (EstadoCaja.fechaAperturaLegible/Larga). La lógica solo las usa, no las define. */

/**
 * REGLA CONTABLE DE TURNO VENCIDO (decisión del dueño 2026-09-07):
 * el turno vencido siempre se asienta con la fecha de SU día de apertura,
 * nunca con la fecha del día en que se detecta o se liquida.
 *
 * Mensaje humano según antigüedad: "de ayer (29/08/2025)",
 * "de hace dos días (miércoles 27 de agosto)", "del jueves 29 de agosto".
 */
fun EstadoCaja.descripcionTurnoVencido(ahoraMs: Long = HoraServidor.ahoraMs()): String {
    if (!esDeJornadaAnterior(ahoraMs)) return ""
    val dias = ((inicioDiaLima(ahoraMs) - inicioDiaLima(aperturaMs)) / 86_400_000L).toInt().coerceAtLeast(1)
    val fechaCorta = fechaAperturaLegible()
    val fechaLarga = fechaAperturaLarga()
    return when (dias) {
        1 -> "de ayer ($fechaCorta)"
        2 -> "de hace dos días ($fechaLarga)"
        else -> "del $fechaLarga"
    }
}
