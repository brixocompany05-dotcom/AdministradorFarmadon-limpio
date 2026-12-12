package com.app.administradorfarmadon.ventas.cierrecaja.logica

import kotlin.math.abs

/**
 * Regla única del arqueo al cerrar turno.
 *
 * Un faltante o conteo en cero **nunca bloquea** el cierre: la pantalla y el
 * diálogo advierten que la caja no cuadra y guían para declarar un egreso si
 * corresponde, dejando cerrar con confirmación directa.
 */
object ReglaArqueoCierre {

    /** Umbral contable para distinguir diferencia real de redondeo en centavos. */
    const val UMBRAL_ESPERADO = 0.009

    /**
     * Cerrar con faltante o gaveta en cero nunca bloquea al cajero: se advierte y
     * confirma en pantalla sin atrapar ni exigir montos previos.
     */
    fun bloqueoPorConteo(totalContado: Double, esperado: Double): Boolean = false

    /** Monto faltante positivo cuando lo contado es menor al esperado, o `0.0`. */
    fun evaluarFaltante(totalContado: Double, esperado: Double): Double {
        val diff = esperado - totalContado
        return if (diff > UMBRAL_ESPERADO) diff else 0.0
    }

    /** Verdadero si existe faltante o sobrante real fuera del umbral de centavos. */
    fun hayDiferencia(totalContado: Double, esperado: Double): Boolean =
        abs(totalContado - esperado) > UMBRAL_ESPERADO
}
