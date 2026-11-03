package com.app.administradorfarmadon.compras.datos

/**
 * Resultado de una anulación de factura de compra.
 *
 * @param totalDevueltoFisico Unidades que salieron del estante hacia el proveedor.
 * @param totalYaVendido Unidades que ya se habían vendido y no se pueden devolver.
 * @param yaAplicada true si la operación ya estaba registrada (reintento seguro).
 * @param ordenEsperaComprobante true si la orden quedó esperando el comprobante correcto
 *   (anulación administrativa con la mercadería en estante), para decírselo a la persona.
 */
data class ResultadoAnulacionFactura(
    val totalDevueltoFisico: Double,
    val totalYaVendido: Double,
    val yaAplicada: Boolean = false,
    val ordenEsperaComprobante: Boolean = false
)
