package com.app.administradorfarmadon.compras.logica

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
        salidaProductoId: String = "",
        salidaLote: String = "",
        salidaCantidad: Double = 0.0
    ): String = listOf(
        facturaId,
        numeroDocumento.trim().uppercase(),
        monto,
        motivo.trim(),
        salidaProductoId.trim(),
        salidaLote.trim().uppercase(),
        salidaCantidad
    ).joinToString("|")

}
