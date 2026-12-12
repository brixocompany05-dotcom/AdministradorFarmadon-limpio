package com.app.administradorfarmadon.ventas.cierrecaja.arqueo.logica

import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import kotlin.math.round

/**
 * Calculadora pura de arqueo de caja (R4, R6).
 * Calcula el total contado por denominación física, la diferencia frente al teórico
 * y la clasificación del estado de cuadre (cuadrada, faltante, sobrante).
 */
object CalculadoraArqueoPos {

    val DENOMINACIONES_BILLETES = listOf("200", "100", "50", "20", "10")
    val DENOMINACIONES_MONEDAS = listOf("5", "2", "1", "0.50", "0.20", "0.10", "0.05")

    enum class EstadoCuadre {
        CUADRADA,
        FALTANTE,
        SOBRANTE
    }

    /**
     * Calcula la suma total en efectivo a partir del mapa de denominaciones ingresado.
     */
    fun calcularTotalContado(conteoDenominaciones: Map<String, Int>): Double {
        val total = conteoDenominaciones.entries.sumOf { (denom, cant) ->
            (MontoFormateador.normalizarMonto(denom) ?: 0.0) * cant
        }
        return round(total * 100.0) / 100.0
    }

    /**
     * Calcula la diferencia: Total Contado - Efectivo Esperado.
     */
    fun calcularDiferencia(totalContado: Double, efectivoEsperado: Double): Double {
        return round((totalContado - efectivoEsperado) * 100.0) / 100.0
    }

    /**
     * Convierte el texto del teclado propio en cantidad de billetes o
     * monedas: solo entran dígitos, sin letras ni decimales. Vacío vale 0
     * y el tope es 9999 para que un golpe de dedo no simule un error.
     */
    fun parsearCantidadArqueo(texto: String): Int {
        val soloDigitos = texto.filter(Char::isDigit)
        if (soloDigitos.isEmpty()) return 0
        return soloDigitos.toIntOrNull()?.coerceAtMost(9999) ?: 9999
    }

    /**
     * Determina el estado del cuadre según la diferencia.
     */
    fun evaluarEstadoCuadre(diferencia: Double): EstadoCuadre {
        return when {
            kotlin.math.abs(diferencia) < 0.01 -> EstadoCuadre.CUADRADA
            diferencia < 0 -> EstadoCuadre.FALTANTE
            else -> EstadoCuadre.SOBRANTE
        }
    }
}
