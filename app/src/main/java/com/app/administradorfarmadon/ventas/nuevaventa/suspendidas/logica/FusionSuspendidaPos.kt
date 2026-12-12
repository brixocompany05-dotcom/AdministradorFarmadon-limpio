package com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta

/**
 * Fusión de los items rescatados de una pausa en segundo plano con el
 * carrito vivo. Una sola verdad para los dos caminos: el fallo en la misma
 * sesión y el rescate al reabrir la app.
 *
 * Lo que ya estaba en el carrito suma cantidades sobre la misma línea
 * (productoId + presentacionId); no se crean líneas duplicadas.
 */
internal object FusionSuspendidaPos {

    /**
     * @param itemsRescatados Items de la venta que se estaba pausando.
     * @param carritoActual Carrito vivo al momento de fusionar.
     * @return Lista fusionada sin duplicar líneas.
     */
    fun fusionar(itemsRescatados: List<ItemVenta>, carritoActual: List<ItemVenta>): List<ItemVenta> {
        if (carritoActual.isEmpty()) return itemsRescatados

        val porLinea = LinkedHashMap<String, ItemVenta>()
        for (actual in carritoActual) {
            porLinea[clave(actual.productoId, actual.presentacionId)] = actual
        }
        for (rescatado in itemsRescatados) {
            val clave = clave(rescatado.productoId, rescatado.presentacionId)
            val actual = porLinea[clave]
            if (actual == null) {
                porLinea[clave] = rescatado
            } else {
                val nuevaCantidad = actual.cantidad + rescatado.cantidad
                porLinea[clave] = actual.copy(
                    cantidad = nuevaCantidad,
                    subtotal = kotlin.math.round(actual.precioUnitario * nuevaCantidad * 100.0) / 100.0
                )
            }
        }
        return porLinea.values.toList()
    }

    private fun clave(productoId: String, presentacionId: String): String =
        "$productoId|$presentacionId"
}
