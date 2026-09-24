package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja

/**
 * CONTABILIDAD DE CAJA — UNA SOLA VERDAD (capa lógica).
 *
 * Clasifica cada movimiento para que puntero, reportes y detalle del turno
 * sumen lo mismo. El modelo solo guarda tipo/dirección/monto; el juicio
 * vive aquí. Incluye al ajuste de cierre por su dirección, sin confundirlo
 * con un ingreso/retiro operativo.
 */
fun MovimientoCaja.esAjusteCierre(): Boolean = tipo == MovimientoCaja.TIPO_AJUSTE_CIERRE

/** El ajuste suma/resta igual que un ingreso/retiro; así cuadra el esperado. */
fun MovimientoCaja.esIngresoContable(): Boolean =
    tipo == MovimientoCaja.TIPO_INGRESO ||
        (esAjusteCierre() && direccion == MovimientoCaja.AJUSTE_SUMA)

fun MovimientoCaja.esEgresoContable(): Boolean =
    tipo == MovimientoCaja.TIPO_RETIRO ||
        (esAjusteCierre() && direccion == MovimientoCaja.AJUSTE_RESTA)

/** Campo del puntero que mueve: "ingresos", "retiros" o null si no es manual. */
fun MovimientoCaja.campoContable(): String? = when {
    esIngresoContable() -> "ingresos"
    esEgresoContable() -> "retiros"
    else -> null
}

/** Las salidas se guardan y leen en negativo; las entradas en positivo. */
fun MovimientoCaja.montoFirmado(montoAbsoluto: Double): Double =
    if (esEgresoContable()) -kotlin.math.abs(montoAbsoluto) else kotlin.math.abs(montoAbsoluto)
