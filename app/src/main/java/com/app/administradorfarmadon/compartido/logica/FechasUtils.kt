package com.app.administradorfarmadon.compartido.logica

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Padre canónico de lectura de fechas de vigencia y suscripción (R5, R25).
 *
 * Único lector flexible que entiende Timestamp, Date, milisegundos/segundos y
 * textos ISO, "yyyy-MM-dd" o "dd/MM/yyyy". [CalculadorSuscripcion.parsearFecha]
 * delega aquí para no duplicar lectores.
 */
object FechasUtils {

    fun parsearFecha(valor: Any?): Date? = when (valor) {
        is com.google.firebase.Timestamp -> valor.toDate()
        is Date -> valor
        is Number -> {
            val num = valor.toLong()
            if (num > 100_000_000_000L) Date(num)
            else if (num > 0L) Date(num * 1000L)
            else null
        }
        is String -> {
            if (valor.isBlank()) null
            else {
                var resultado: Date? = null
                val formatosUtc = listOf(
                    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                    "yyyy-MM-dd'T'HH:mm:ss'Z'"
                )
                for (fmt in formatosUtc) {
                    try {
                        val sdf = SimpleDateFormat(fmt, Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        resultado = sdf.parse(valor)
                        if (resultado != null) break
                    } catch (_: Exception) {}
                }
                if (resultado == null) {
                    val zonaLima = ZonaComercial.horaria()
                    val formatosLima = listOf(
                        "yyyy-MM-dd'T'HH:mm:ss.SSS",
                        "yyyy-MM-dd'T'HH:mm:ss",
                        "yyyy-MM-dd HH:mm:ss",
                        "yyyy-MM-dd",
                        "dd/MM/yyyy"
                    )
                    for (fmt in formatosLima) {
                        try {
                            val sdf = SimpleDateFormat(fmt, Locale.US).apply {
                                timeZone = zonaLima
                            }
                            resultado = sdf.parse(valor)
                            if (resultado != null) break
                        } catch (_: Exception) {}
                    }
                }
                if (resultado == null) {
                    val num = valor.toLongOrNull()
                    if (num != null) {
                        if (num > 100_000_000_000L) resultado = Date(num)
                        else if (num > 0L) resultado = Date(num * 1000L)
                    }
                }
                resultado
            }
        }
        else -> null
    }

    fun formatearFechaLegible(fecha: Any?): String {
        val date = parsearFecha(fecha) ?: return ""
        return try {
            val sdf = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-PE")).apply {
                timeZone = ZonaComercial.horaria()
            }
            sdf.format(date)
        } catch (_: Exception) {
            ""
        }
    }

}
