package com.app.administradorfarmadon.ventas.compartido.logica

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Resultado del cálculo de redondeo al décimo (S/ 0.10) para cobros en efectivo.
 *
 * @param totalRedondeado Monto final a cobrar al cliente.
 * @param ajuste Diferencia entre el total redondeado y el monto base (positivo o negativo).
 * @param aplica Indica si se aplicó el redondeo comercial por regla de caja y efectivo.
 */
data class ResultadoRedondeo(
    val totalRedondeado: Double,
    val ajuste: Double,
    val aplica: Boolean
)

/**
 * Motor central de redondeo comercial para el punto de venta (POS).
 *
 * Reglas de negocio:
 * - Redondea al múltiplo de 0.10 más cercano (HALF_UP):
 *   - 12.30 -> 12.30 (ajuste  0.00)
 *   - 12.34 -> 12.30 (ajuste -0.04)
 *   - 12.35 -> 12.40 (ajuste +0.05)
 *   - 12.36 -> 12.40 (ajuste +0.04)
 * - Aplica ÚNICAMENTE si la sucursal tiene activa la opción Y la venta contiene efectivo.
 * - Si es 100% digital o la opción está inactiva, el total es exacto al céntimo (ajuste 0.0).
 */
object RedondeoPos {

    fun calcular(montoBase: Double, aplica: Boolean): ResultadoRedondeo {
        if (montoBase <= 0.0) {
            return ResultadoRedondeo(
                totalRedondeado = 0.0,
                ajuste = 0.0,
                aplica = aplica
            )
        }

        val baseBd = BigDecimal.valueOf(montoBase).setScale(2, RoundingMode.HALF_UP)

        if (!aplica) {
            return ResultadoRedondeo(
                totalRedondeado = baseBd.toDouble(),
                ajuste = 0.0,
                aplica = false
            )
        }

        var redondeado = baseBd.setScale(1, RoundingMode.HALF_UP).setScale(2, RoundingMode.HALF_UP)
        // Protección: Si el monto era mayor a cero, no permitir redondear a 0.00
        if (redondeado.compareTo(BigDecimal.ZERO) == 0 && baseBd.compareTo(BigDecimal.ZERO) > 0) {
            redondeado = BigDecimal("0.10")
        }

        val ajusteBd = redondeado.subtract(baseBd).setScale(2, RoundingMode.HALF_UP)

        return ResultadoRedondeo(
            totalRedondeado = redondeado.toDouble(),
            ajuste = ajusteBd.toDouble(),
            aplica = true
        )
    }
}
