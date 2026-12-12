package com.app.administradorfarmadon.clientes.logica

import com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig
import kotlin.math.floor
import kotlin.math.round

/** Resultado determinístico del máximo canje aplicable en una venta actual. */
data class ResultadoCanjePuntos(
    val puntosDisponibles: Long = 0L,
    val puntosAUsar: Long = 0L,
    val descuentoMonto: Double = 0.0,
    val esElegible: Boolean = false
)

/** Validación estricta de reglas de puntos antes de habilitar el guardado. */
data class ValidacionReglasPuntos(
    val montoPorPunto: Double? = null,
    val puntosMinimosCanje: Long? = null,
    val valorCanjePorPunto: Double? = null,
    val esValido: Boolean = false,
    val mensajePendiente: String? = null
)

/**
 * Reglas puras JVM para acumulación y canje de puntos de fidelización (R25/R26).
 */
object FidelizacionReglas {

    /** Deja al menos 0.10 en moneda local por pagar para mantener comprobante válido en caja. */
    private const val SALDO_MINIMO_COMPROBANTE = 0.10

    fun calcularPuntosGanados(
        totalPagadoNeto: Double,
        config: FidelizacionConfig
    ): Long {
        if (!config.activo || config.montoPorPunto <= 0.0 || totalPagadoNeto <= 0.0) {
            return 0L
        }
        return floor((totalPagadoNeto + 1e-6) / config.montoPorPunto).toLong().coerceAtLeast(0L)
    }

    fun calcularCanjeDisponible(
        puntosCliente: Long,
        montoTrasDescuentoManual: Double,
        config: FidelizacionConfig
    ): ResultadoCanjePuntos {
        if (!config.activo ||
            puntosCliente < config.puntosMinimosCanje ||
            config.puntosMinimosCanje <= 0L ||
            config.valorCanjePorPunto <= 0.0 ||
            montoTrasDescuentoManual <= SALDO_MINIMO_COMPROBANTE
        ) {
            return ResultadoCanjePuntos(puntosDisponibles = puntosCliente.coerceAtLeast(0L))
        }

        val montoCanjeable = redondear2((montoTrasDescuentoManual - SALDO_MINIMO_COMPROBANTE).coerceAtLeast(0.0))
        val maxPuntosPorCompra = floor((montoCanjeable + 1e-6) / config.valorCanjePorPunto).toLong().coerceAtLeast(0L)
        val puntosAUsar = minOf(puntosCliente, maxPuntosPorCompra)
        if (puntosAUsar < config.puntosMinimosCanje) {
            return ResultadoCanjePuntos(puntosDisponibles = puntosCliente)
        }

        val descuento = redondear2(puntosAUsar * config.valorCanjePorPunto).coerceAtMost(montoCanjeable)
        if (descuento <= 0.0) {
            return ResultadoCanjePuntos(puntosDisponibles = puntosCliente)
        }

        return ResultadoCanjePuntos(
            puntosDisponibles = puntosCliente,
            puntosAUsar = puntosAUsar,
            descuentoMonto = descuento,
            esElegible = true
        )
    }

    fun calcularDescuentoExacto(
        puntosAUsar: Long,
        montoTrasDescuentoManual: Double,
        config: FidelizacionConfig
    ): Double {
        if (!config.activo ||
            puntosAUsar < config.puntosMinimosCanje ||
            config.valorCanjePorPunto <= 0.0 ||
            montoTrasDescuentoManual <= SALDO_MINIMO_COMPROBANTE
        ) {
            return 0.0
        }
        val montoCanjeable = redondear2((montoTrasDescuentoManual - SALDO_MINIMO_COMPROBANTE).coerceAtLeast(0.0))
        return redondear2(puntosAUsar * config.valorCanjePorPunto).coerceAtMost(montoCanjeable)
    }

    fun calcularSaldoTrasVenta(
        saldoActual: Long,
        puntosGanados: Long,
        puntosCanjeados: Long
    ): Long = (saldoActual - puntosCanjeados + puntosGanados).coerceAtLeast(0L)

    fun calcularSaldoTrasAnulacion(
        saldoActual: Long,
        puntosGanadosVenta: Long,
        puntosCanjeadosVenta: Long
    ): Long = (saldoActual + puntosCanjeadosVenta - puntosGanadosVenta).coerceAtLeast(0L)

    fun validarInputs(
        montoPorPuntoTexto: String,
        puntosMinimosTexto: String,
        valorCanjeTexto: String
    ): ValidacionReglasPuntos {
        val monto = montoPorPuntoTexto.trim().replace(',', '.').toDoubleOrNull()
        val minimos = puntosMinimosTexto.trim().toLongOrNull()
        val valor = valorCanjeTexto.trim().replace(',', '.').toDoubleOrNull()

        val mensaje: String? = when {
            monto == null || monto <= 0.0 -> "Indica un monto mayor a cero para ganar 1 punto."
            minimos == null || minimos <= 0L -> "El mínimo de puntos para canjear debe ser al menos 1."
            valor == null || valor <= 0.0 -> "Indica un descuento por punto mayor a cero."
            else -> null
        }

        return ValidacionReglasPuntos(
            montoPorPunto = monto,
            puntosMinimosCanje = minimos,
            valorCanjePorPunto = valor,
            esValido = mensaje == null,
            mensajePendiente = mensaje
        )
    }

    fun fromMap(data: Map<*, *>?): FidelizacionConfig {
        if (data == null) return FidelizacionConfig()
        val montoPorPunto = ((data["montoPorPunto"] as? Number)?.toDouble() ?: 10.0)
            .takeIf { it > 0.0 } ?: 10.0
        val puntosMinimos = ((data["puntosMinimosCanje"] as? Number)?.toLong() ?: 20L)
            .takeIf { it > 0L } ?: 20L
        val valorPunto = ((data["valorCanjePorPunto"] as? Number)?.toDouble() ?: 0.25)
            .takeIf { it > 0.0 } ?: 0.25
        return FidelizacionConfig(
            activo = data["activo"] as? Boolean ?: false,
            montoPorPunto = montoPorPunto,
            puntosMinimosCanje = puntosMinimos,
            valorCanjePorPunto = valorPunto,
            actualizadoPor = data["actualizadoPor"] as? String ?: "",
            actualizadoEnMs = (data["actualizadoEnMs"] as? Number)?.toLong() ?: 0L
        )
    }

    fun toMap(
        config: FidelizacionConfig,
        usuarioNombre: String,
        ahoraMs: Long
    ): Map<String, Any> = mapOf(
        "activo" to config.activo,
        "montoPorPunto" to redondear2(config.montoPorPunto.coerceAtLeast(1.0)),
        "puntosMinimosCanje" to config.puntosMinimosCanje.coerceAtLeast(1L),
        "valorCanjePorPunto" to redondear2(config.valorCanjePorPunto.coerceAtLeast(0.01)),
        "actualizadoPor" to usuarioNombre.trim(),
        "actualizadoEnMs" to ahoraMs
    )

    private fun redondear2(v: Double): Double = round(v * 100.0) / 100.0
}
