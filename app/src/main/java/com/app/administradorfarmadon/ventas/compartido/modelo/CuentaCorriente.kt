package com.app.administradorfarmadon.ventas.compartido.modelo

/**
 * Cuenta corriente (fiado) de UN cliente en UNA sede.
 *
 * Vive apagada hasta que el dueño la enciende en Configuración → Fiado
 * (`PosFiadoConfig.activo`); sin ese interruptor el POS jamás la ofrece.
 *
 * Ruta en Firestore:
 *   farmacias/{f}/sucursales/{s}/cuentas_corriente/{ctaId}
 *   farmacias/{f}/sucursales/{s}/cuentas_corriente/{ctaId}/movimientos/{movId}
 *
 * El dinero viaja en CÉNTIMOS de la moneda de la sede (Long), nunca Double:
 * el cargo nace de la venta y el abono entra por caja, ambos atómicos.
 *
 * @param clienteId Clave estable de la cuenta: `cta_` + documento en dígitos.
 * @param saldoCentimos Lo que el cliente debe HOY en esta sede.
 * @param limiteCentimos Techo de deuda (0 = sin límite, patrón de la casa).
 * @param plazoDias Plazo propio del cliente (hereda el de la sede al crear).
 * @param proximoVencimientoMs Vencimiento del saldo actual (0 = sin deuda).
 * @param version Optimistic locking: +1 por cada escritura del saldo.
 */
data class CuentaCorriente(
    val clienteId: String = "",
    val numeroDocumento: String = "",
    val nombreCliente: String = "",
    val permiteFiado: Boolean = false,
    val limiteCentimos: Long = 0L,
    val plazoDias: Int = 15,
    val saldoCentimos: Long = 0L,
    val proximoVencimientoMs: Long = 0L,
    val version: Long = 0L
) {
    /** Disponible para fiar ahora mismo en céntimos (Long.MAX_VALUE = sin tope). */
    val disponibleCentimos: Long
        get() = if (limiteCentimos <= 0L) Long.MAX_VALUE
        else (limiteCentimos - saldoCentimos).coerceAtLeast(0L)
}

/** Un cargo o abono del libro de la cuenta (historial que lee Cuentas por cobrar). */
data class MovimientoCuentaCorriente(
    val id: String = "",
    val tipo: String = "",
    val montoCentimos: Long = 0L,
    val saldoPosteriorCentimos: Long = 0L,
    val fechaMs: Long = 0L,
    val metodoNombre: String = "",
    val numeroVenta: String = "",
    val ventaId: String = ""
)

object CuentaCorrienteContrato {
    /** Tipo fijo de pago que viaja en `PagoVenta.tipoId` y en el arqueo. */
    const val TIPO_PAGO: String = "CUENTA_CORRIENTE"
    const val NOMBRE_VISIBLE: String = "Fiar a cuenta"

    const val MOV_CARGO: String = "CARGO"
    const val MOV_ABONO: String = "ABONO"
}
