package com.app.administradorfarmadon.base_datos

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager

/**
 * Dueña única de la moneda en toda la app (R25/F3): símbolo, formato y redondeo.
 * El símbolo sale de la sesión oficial (dato del cliente); sin moneda muestra "—", nunca inventa.
 */
object MonedaHelper {

    private val format = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US)).apply { roundingMode = java.math.RoundingMode.HALF_UP }

    private fun simbolo(): String = SessionManager.monedaSimboloEfectivo

    /**
     * Normaliza una cadena monetaria eliminando el símbolo de moneda, espacios
     * y convirtiendo coma decimal a punto, sin convertir a número.
     * Útil cuando se necesita el texto limpio (ej. para guardar en Firebase).
     */
    fun normalizarTexto(texto: String): String {
        return texto
            .replace(Regex("[^\\d,.-]"), "")
            .replace(",", ".")
            .trim()
    }

    fun parsear(texto: String): Double? {
        // Eliminar todo lo que no sea digito, punto o coma.
        val limpio = texto
            .replace(Regex("[^\\d,.-]"), "")
            .replace(",", ".")

        if (limpio.isBlank() || limpio == "-" || limpio == "." || limpio == "-.") {
            return null
        }

        // Conserva solo el primer punto decimal y descarta puntos extra sin
        // usar look-behind variable, porque ese patron rompe en Android.
        val negativo = limpio.startsWith("-")
        val cuerpo = limpio.removePrefix("-")
        val primerPunto = cuerpo.indexOf('.')

        val normalizado = if (primerPunto >= 0) {
            val entero = cuerpo.substring(0, primerPunto + 1)
            val decimal = cuerpo.substring(primerPunto + 1).replace(".", "")
            entero + decimal
        } else {
            cuerpo
        }

        return ((if (negativo) "-" else "") + normalizado).toDoubleOrNull()
    }

    /** Símbolo de la moneda activa (ej. "$", "€" o "—"). Útil para prefijos de inputs. */
    fun simboloMoneda(): String = simbolo()

    /** Redondea dinero a 2 decimales, mitad hacia arriba (dueña única R25; BigDecimal evita el error binario del Double). */
    fun redondearMoneda(valor: Double): Double =
        java.math.BigDecimal.valueOf(valor).setScale(2, java.math.RoundingMode.HALF_UP).toDouble()

    /**
     * Formatea un valor monetario: "[Símbolo] 1,250.00 ([Código])".
     * Si no hay código de moneda configurado en sesión, omite el paréntesis para no duplicar guiones.
     */
    fun formatear(monto: Any?): String {
        val valor = when (monto) {
            is Number -> monto.toDouble()
            is String -> monto.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
        val sim = simbolo()
        val cod = SessionManager.monedaCodigo.trim()
        val sufijoCodigo = if (cod.isNotBlank() && sim != cod) " ($cod)" else ""
        return "$sim ${format.format(valor)}$sufijoCodigo"
    }

    /**
     * Formatea con signo para balance/movimientos: "+ [Símbolo] 50.00" o "- [Símbolo] 20.00".
     */
    fun formatearConSigno(monto: Double): String {
        val signo = when {
            monto > 0.009 -> "+ "
            monto < -0.009 -> "- "
            else -> ""
        }
        return "$signo${simbolo()} ${format.format(abs(monto))}"
    }

    /**
     * Formato simple sin código de moneda: "[Símbolo] 1,250.00".
     */
    fun formatearSimple(monto: Double): String {
        return "${simbolo()} ${format.format(monto)}"
    }

    /**
     * Numeric format without currency symbol/code: "1,250.00"
     */
    fun formatearNumero(monto: Any?): String {
        val valor = when (monto) {
            is Number -> monto.toDouble()
            is String -> monto.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
        return format.format(valor)
    }
}
