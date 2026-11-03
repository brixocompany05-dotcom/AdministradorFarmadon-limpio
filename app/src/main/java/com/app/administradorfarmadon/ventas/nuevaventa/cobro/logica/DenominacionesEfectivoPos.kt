package com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica

/**
 * Billetes rápidos del cobro en efectivo según la moneda de la farmacia.
 *
 * La moneda nace del país de la sede (R12/F3), no de un texto escrito a mano.
 * Si el país no está en la tabla, se usan montos bajos neutros en vez de
 * mostrar billetes de otra moneda.
 */
object DenominacionesEfectivoPos {

    /** Devuelve los billetes sugeridos para el código ISO de la moneda. */
    fun paraMoneda(monedaCodigo: String): List<Int> = when (monedaCodigo.trim().uppercase()) {
        "PEN" -> listOf(10, 20, 50, 100, 200)
        "USD" -> listOf(5, 10, 20, 50, 100)
        "EUR" -> listOf(5, 10, 20, 50, 100)
        "ARS" -> listOf(100, 200, 500, 1000, 2000)
        "CLP" -> listOf(1000, 2000, 5000, 10000, 20000)
        "COP" -> listOf(10000, 20000, 50000, 100000)
        "VES" -> listOf(10, 20, 50, 100, 200)
        else -> listOf(10, 20, 50, 100)
    }
}
