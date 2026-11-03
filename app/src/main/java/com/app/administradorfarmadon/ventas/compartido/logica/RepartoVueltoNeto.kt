package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta

/**
 * Reparte el vuelto descontándolo solo del efectivo, en el orden de los pagos
 * (el vuelto solo puede nacer del sobrepago en efectivo). Regla única para la
 * venta (que suma el neto a la caja) y la anulación (que lo resta): dos
 * caminos, una sola cuenta.
 */
internal fun repartirVueltoNeto(pagos: List<PagoVenta>, vuelto: Double): List<Double> {
    var restante = vuelto
    return pagos.map { p ->
        if (p.tipoId == "EFECTIVO") {
            val asignado = minOf(restante, p.monto)
            restante = redondearDinero(restante - asignado)
            redondearDinero(p.monto - asignado)
        } else {
            redondearDinero(p.monto)
        }
    }
}

private fun redondearDinero(valor: Double): Double =
    kotlin.math.round(valor * 100.0) / 100.0