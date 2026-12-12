package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente
import kotlin.math.roundToLong

/**
 * Reglas PURAS de la cuenta corriente (fiado): sin Android ni Firestore,
 * testeables en JVM al 100%. La misma aritmética gobierna la pantalla del
 * POS y la validación dentro de la transacción de venta/abono.
 */
object CuentaCorrienteReglas {

    /** Clave estable de la cuenta: el documento manda (mismo criterio que el directorio). */
    fun ctaIdPorDocumento(numeroDocumento: String): String =
        "cta_" + numeroDocumento.filter { it.isDigit() }

    fun centimosDesdeMonto(monto: Double): Long =
        (monto.coerceAtLeast(0.0) * 100.0).roundToLong()

    fun montoDesdeCentimos(centimos: Long): Double = centimos / 100.0

    /** ¿Este cargo cabe en el crédito del cliente ahora mismo? (límite 0 = sin tope). */
    fun puedeFiar(cuenta: CuentaCorriente, montoCargoCentimos: Long): Boolean {
        if (!cuenta.permiteFiado) return false
        if (montoCargoCentimos <= 0L) return false
        if (cuenta.limiteCentimos <= 0L) return true
        return cuenta.saldoCentimos + montoCargoCentimos <= cuenta.limiteCentimos
    }

    /** Disponible tras un cargo dado (nunca negativo; sin tope = Long.MAX_VALUE). */
    fun disponibleTrasCargo(cuenta: CuentaCorriente, montoCargoCentimos: Long): Long {
        if (cuenta.limiteCentimos <= 0L) return Long.MAX_VALUE
        return (cuenta.limiteCentimos - cuenta.saldoCentimos - montoCargoCentimos).coerceAtLeast(0L)
    }

    fun saldoTrasCargo(cuenta: CuentaCorriente, montoCargoCentimos: Long): Long =
        (cuenta.saldoCentimos + montoCargoCentimos).coerceAtLeast(0L)

    fun saldoTrasAbono(cuenta: CuentaCorriente, montoAbonoCentimos: Long): Long =
        (cuenta.saldoCentimos - montoAbonoCentimos).coerceAtLeast(0L)

    /** ¿La deuda actual ya venció y sigue sin pagarse? */
    fun estaVencida(cuenta: CuentaCorriente, ahoraMs: Long): Boolean =
        cuenta.saldoCentimos > 0L &&
            cuenta.proximoVencimientoMs > 0L &&
            cuenta.proximoVencimientoMs < ahoraMs

    /** Vencimiento del saldo: desde el cargo, `plazoDias` días (mínimo 1). */
    fun vencimientoDesde(desdeMs: Long, plazoDias: Int): Long =
        desdeMs + plazoDias.coerceAtLeast(1).toLong() * 86_400_000L

    /**
     * Efectivo que la cuenta vigente manda sobre la plantilla de la sede:
     * documento de cuenta existente manda; sin documento rige el defecto
     * de la sede (fiado encendido = todos los registrados con el tope común).
     */
    fun efectiva(
        cuenta: CuentaCorriente?,
        limiteDefectoCentimos: Long,
        plazoDiasDefecto: Int,
        nombreCliente: String,
        numeroDocumento: String
    ): CuentaCorriente {
        if (cuenta != null) return cuenta
        return CuentaCorriente(
            clienteId = ctaIdPorDocumento(numeroDocumento),
            numeroDocumento = numeroDocumento,
            nombreCliente = nombreCliente,
            permiteFiado = true,
            limiteCentimos = limiteDefectoCentimos,
            plazoDias = plazoDiasDefecto.coerceAtLeast(1),
            saldoCentimos = 0L
        )
    }
}
