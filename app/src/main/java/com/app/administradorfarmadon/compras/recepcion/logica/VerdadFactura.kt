package com.app.administradorfarmadon.compras.recepcion.logica

import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura

/**
 * Las tres verdades de una factura de compra, en un solo cálculo (R5.1).
 *
 * - papel: lo que dice el comprobante del proveedor. null = sin total escrito.
 *   Lo escribe SOLO la persona leyéndolo. Nunca se deriva del costo.
 * - recibido: lo que realmente entró al estante con esta factura.
 *   Siempre derivado de los productos, nunca recortado.
 * - diferencia: papel − recibido. Positiva = falta mercadería (pedido incompleto,
 *   NO es anomalía). Negativa = entró más de lo facturado (SÍ es anomalía).
 *
 * La pantalla y la puerta usan ESTA clase. No puede haber dos versiones.
 */
data class VerdadFactura(
    val papel: Double?,
    val recibidoPrevio: Double,
    val recibidoHoy: Double,
    val diferencia: Double,
    val esExceso: Boolean
) {
    val recibido: Double get() = CalculoFinancieroFactura.redondear2(recibidoPrevio + recibidoHoy)
    val hayPapel: Boolean get() = papel != null && papel > 0.01

    /** Umbral único de anomalía. Lee el campo: no puede discrepar de él. */
    fun esAnomalo(): Boolean = esExceso

    companion object {

        private const val TOLERANCIA = 0.01

        /**
         * Fuente única de "lo recibido antes": productos primero, acumulado
         * como respaldo. La usa la pantalla y la puerta con los mismos datos.
         */
        fun recibidoPrevio(costosItems: List<Double>, acumulado: Double): Double {
            val porItems = costosItems.sumOf { it.coerceAtLeast(0.0) }
            if (porItems > 0.0) return porItems
            return acumulado.takeIf { it > 0.0 } ?: 0.0
        }

        fun calcular(
            papel: Double?,
            recibidoPrevio: Double,
            recibidoHoy: Double
        ): VerdadFactura {
            val recibido = CalculoFinancieroFactura.redondear2(recibidoPrevio + recibidoHoy)
            val papelEf = papel?.takeIf { it > TOLERANCIA }
            val diferencia = if (papelEf == null) 0.0
                             else CalculoFinancieroFactura.redondear2(papelEf - recibido)
            return VerdadFactura(
                papel = papelEf,
                recibidoPrevio = recibidoPrevio,
                recibidoHoy = recibidoHoy,
                diferencia = diferencia,
                esExceso = papelEf != null && diferencia < -TOLERANCIA
            )
        }
    }
}
