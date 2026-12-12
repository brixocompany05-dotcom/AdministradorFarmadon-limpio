package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega

/**
 * Regla única del pago de contado en una entrega parcial.
 *
 * Una factura al contado con el papel completo no obliga a pagar mercadería que
 * todavía no llegó. Si al terminar esta recepción quedan unidades pendientes de
 * la orden, el pago de hoy puede cubrir solo lo recibido y el saldo queda vivo
 * para la próxima entrega. Cuando la entrega completa la orden, se exige cubrir
 * el total del comprobante.
 */
object ReglaPagoParcial {

    /**
     * ¿La recepción deja unidades pendientes en la orden?
     *
     * @param itemsOrdenRaw Líneas crudas de la orden antes de asentar (cantidad y
     *   cantidad recibida).
     * @param itemsRecibidos Líneas que están entrando hoy (cantidad comprada).
     * @return Verdadero si después de hoy todavía falta mercadería de la orden.
     */
    fun permitePagoParcialContado(
        itemsOrdenRaw: List<Map<String, Any>>,
        itemsRecibidos: List<ItemRecepcionEntrega>
    ): Boolean = itemsOrdenRaw.any { item ->
        val productoId = item["productoId"] as? String ?: ""
        val cantidad = (item["cantidad"] as? Number)?.toInt() ?: 0
        val recibidaAntes = (item["cantidadRecibida"] as? Number)?.toInt() ?: 0
        val pendiente = (cantidad - recibidaAntes).coerceAtLeast(0)
        val recibidoHoy = itemsRecibidos
            .firstOrNull { it.productoId == productoId }
            ?.cantidadComprada
            ?: 0
        (pendiente - recibidoHoy) > 0
    }
}
