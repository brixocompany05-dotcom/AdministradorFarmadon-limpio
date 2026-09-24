package com.app.administradorfarmadon.ventas.compartido.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Una sola verdad para pintar "última subida completa": hoy/ayer/fecha + hora.
 * 0 ms = nunca desde la instalación (no se inventa fecha).
 */
fun textoUltimaSubidaCompleta(ms: Long, ahoraMs: Long = System.currentTimeMillis()): String {
    if (ms <= 0L) return "Todavía no hay subidas"
    val fmtHora = SimpleDateFormat("HH:mm", Locale.getDefault())
    val calAhora = Calendar.getInstance().apply { timeInMillis = ahoraMs }
    val calDato = Calendar.getInstance().apply { timeInMillis = ms }
    val mismoDia = calAhora.get(Calendar.YEAR) == calDato.get(Calendar.YEAR) &&
        calAhora.get(Calendar.DAY_OF_YEAR) == calDato.get(Calendar.DAY_OF_YEAR)
    if (mismoDia) return "Hoy ${fmtHora.format(Date(ms))}"
    val ayer = Calendar.getInstance().apply {
        timeInMillis = ahoraMs
        add(Calendar.DAY_OF_YEAR, -1)
    }
    val fueAyer = ayer.get(Calendar.YEAR) == calDato.get(Calendar.YEAR) &&
        ayer.get(Calendar.DAY_OF_YEAR) == calDato.get(Calendar.DAY_OF_YEAR)
    if (fueAyer) return "Ayer ${fmtHora.format(Date(ms))}"
    val fmtFecha = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
    return fmtFecha.format(Date(ms))
}

/**
 * Plural humano: "1 venta" / "3 ventas". Nada de "venta(s)".
 */
fun textoCantidad(n: Int, singular: String, plural: String = singular + "s"): String =
    if (n == 1) "1 $singular" else "$n $plural"

/**
 * Traduce la causa técnica de una subida fallida a palabras de mostrador,
 * sin esconder la verdad (R9: el detalle auténtico siempre acompaña).
 */
fun textoErrorHumano(detalle: String): String {
    val crudo = detalle.trim()
    if (crudo.isBlank()) return "No se pudo subir. Intenta de nuevo."
    val bajo = crudo.lowercase(Locale.US)
    if (bajo.contains("permission") || bajo.contains("permiso") || bajo.contains("denegad")) {
        return "Sin permiso para subir. Avisa al dueño. ($crudo)"
    }
    if (bajo.contains("unavailable") || bajo.contains("no disponible") ||
        bajo.contains("timeout") || bajo.contains("deadline") || bajo.contains("tiempo de espera")
    ) {
        return "Se cortó al subir. Se reintenta solo. ($crudo)"
    }
    if (bajo.contains("unauthenticated") || bajo.contains("sesión") || bajo.contains("sesion") ||
        bajo.contains("autentic")
    ) {
        return "La sesión se venció. Vuelve a entrar y se reintenta solo. ($crudo)"
    }
    return crudo
}
