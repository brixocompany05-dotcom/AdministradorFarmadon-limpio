package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta

/**
 * Contrato canónico para reconocer una venta por su huella de idempotencia.
 *
 * La misma huella solo puede representar la MISMA venta: mismos ítems, mismo
 * descuento, mismos pagos, mismo cliente y misma sesión de caja. Si cualquiera
 * de esos datos cambió, no es un reintento: es otra venta y debe rechazarse
 * para no devolver un comprobante ajeno ni pisar el trabajo del mostrador.
 *
 * Vive en una sola pieza para que la consulta de la venta en duda, la
 * recuperación tras un error y la transacción del servidor comparen con la
 * misma regla (R25/F1).
 */
object ContratoVenta {

    /** Tolerancia monetaria usada en todo el POS (centavos). */
    private const val TOLERANCIA_MONTO = 0.005

    /**
     * Devuelve true solo si ambos estados describen exactamente la misma venta.
     *
     * Los ítems y los pagos se comparan ordenados por identidad, no por el orden
     * en que llegaron a la pantalla. La caja también forma parte del contrato:
     * una huella de un turno anterior no puede reutilizarse en el turno nuevo.
     */
    fun coincide(
        itemsActuales: List<ItemVenta>,
        itemsVenta: List<ItemVenta>,
        descuentoActual: Double,
        descuentoVenta: Double,
        pagosActuales: List<PagoVenta>,
        pagosVenta: List<PagoVenta>,
        clienteActual: ClienteDeVenta,
        clienteVenta: ClienteDeVenta,
        cajaSesionActual: String,
        cajaSesionVenta: String
    ): Boolean {
        val itemsCoinciden = itemsActuales.size == itemsVenta.size &&
            itemsActuales.sortedWith(compareBy({ it.productoId }, { it.presentacionId }))
                .zip(itemsVenta.sortedWith(compareBy({ it.productoId }, { it.presentacionId })))
                .all { (actual, guardado) ->
                    actual.productoId == guardado.productoId &&
                        actual.presentacionId == guardado.presentacionId &&
                        actual.cantidad == guardado.cantidad &&
                        kotlin.math.abs(actual.precioUnitario - guardado.precioUnitario) <= TOLERANCIA_MONTO
                }

        val pagosCoinciden = pagosActuales.size == pagosVenta.size &&
            pagosActuales.sortedWith(compareBy({ it.tipoId }, { it.instanciaId }))
                .zip(pagosVenta.sortedWith(compareBy({ it.tipoId }, { it.instanciaId })))
                .all { (actual, guardado) ->
                    actual.tipoId == guardado.tipoId &&
                        actual.instanciaId == guardado.instanciaId &&
                        kotlin.math.abs(actual.monto - guardado.monto) <= TOLERANCIA_MONTO
                }

        return itemsCoinciden &&
            kotlin.math.abs(descuentoActual - descuentoVenta) <= TOLERANCIA_MONTO &&
            pagosCoinciden &&
            clienteActual.numeroDocumento.trim() == clienteVenta.numeroDocumento.trim() &&
            clienteActual.tipoDocumento.trim().uppercase() ==
            clienteVenta.tipoDocumento.trim().uppercase() &&
            cajaSesionActual == cajaSesionVenta
    }
}
