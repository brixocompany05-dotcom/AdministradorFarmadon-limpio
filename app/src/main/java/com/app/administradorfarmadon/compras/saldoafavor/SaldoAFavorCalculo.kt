package com.app.administradorfarmadon.compras.saldoafavor

import com.app.administradorfarmadon.compras.modelo.SaldoAFavorLiquidacion

// Compatibilidad de tipos delegada a com.app.administradorfarmadon.compras.modelo (R6)
typealias SaldoAFavorLiquidacion = com.app.administradorfarmadon.compras.modelo.SaldoAFavorLiquidacion

object SaldoAFavorCalculo {

    /**
     * @param disponible  saldo a favor real del proveedor (plata que nos debe)
     * @param usar        si el usuario decidió aplicarlo como descuento
     * @param totalFactura total que dice el papel de esta factura
     */
    fun liquidacion(disponible: Double, usar: Boolean, totalFactura: Double): SaldoAFavorLiquidacion {
        val saldo = disponible.coerceAtLeast(0.0)
        val total = totalFactura.coerceAtLeast(0.0)
        val aplicado = if (usar) saldo.coerceAtMost(total) else 0.0
        val neto = (total - aplicado).coerceAtLeast(0.0)
        return SaldoAFavorLiquidacion(
            disponible = saldo,
            aplicado = aplicado,
            totalFactura = total,
            netoAPagar = neto
        )
    }
}
