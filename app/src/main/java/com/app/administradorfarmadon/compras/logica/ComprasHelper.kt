package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras

import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle

/**
 * Utilidades puras de apoyo para Compras y Proveedores (R4, R6).
 * Cálculo de huellas de idempotencia y validaciones de autorización de dinero.
 */
object ComprasHelper {

    /**
     * Huella unívoca para evitar duplicar un abono a factura por doble toque o reconexión.
     */
    fun huellaAbono(
        facturaId: String,
        monto: Double,
        metodoPago: String,
        numeroOperacion: String,
        notas: String,
        pagos: List<PagoDetalle> = emptyList()
    ): String = listOf(
        facturaId,
        monto,
        metodoPago,
        numeroOperacion.trim().uppercase(),
        notas.trim(),
        pagos.joinToString("|") { p -> "${p.metodoPago}:${p.monto}:${p.numeroOperacion.trim().uppercase()}" }
    ).joinToString("|")

    /**
     * Huella unívoca para evitar duplicar una nota de crédito por doble toque o corte de red.
     * Incluye el puente de stock (producto + lote + cantidad): mismo número con otro lote
     * es OTRA nota y debe bloquearse por número, no confundirse con reintento del mismo intento.
     */
    fun huellaNotaCredito(
        facturaId: String,
        numeroDocumento: String,
        monto: Double,
        motivo: String,
        productoId: String = "",
        loteNumero: String = "",
        cantidad: Double = 0.0,
        lineas: List<ComandoOperacionCompras.LineaNotaCredito> = emptyList()
    ): String {
        val cuerpoLineas = if (lineas.isNotEmpty()) {
            lineas.sortedWith(compareBy({ it.productoId }, { it.loteNumero }, { it.empaque }))
                .joinToString(";") {
                    "${it.productoId.trim()}|${it.loteNumero.trim().uppercase()}|" +
                        "${it.empaque.trim().uppercase()}|${String.format(java.util.Locale.US, "%.2f", it.cantidad)}"
                }
        } else {
            "${productoId.trim()}|${loteNumero.trim().uppercase()}|$cantidad"
        }
        return listOf(
            facturaId,
            numeroDocumento.trim().uppercase(),
            String.format(java.util.Locale.US, "%.2f", monto),
            motivo.trim(),
            cuerpoLineas
        ).joinToString("|")
    }

    /**
     * Describe con honestidad el estado de cuenta resultante al anexar una factura a un pedido (R3, R14).
     * Si la condición es Contado pero no hay comprobante de pago registrado, queda PENDIENTE.
     * Si tiene comprobante registrado, queda PAGADA.
     * Cualquier otra condición va a Cuentas por Pagar.
     */
    fun describirEstadoCuentaAnexo(condicionPago: String, numeroComprobantePago: String): String {
        return if (condicionPago.contains("Contado", ignoreCase = true)) {
            if (numeroComprobantePago.trim().isNotBlank()) {
                "quedó PAGADA"
            } else {
                "quedó PENDIENTE (no se registró comprobante de pago)"
            }
        } else {
            "ya aparece en Cuentas por Pagar"
        }
    }
}
