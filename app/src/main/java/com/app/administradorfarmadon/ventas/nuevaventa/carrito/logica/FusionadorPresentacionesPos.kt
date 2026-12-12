package com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto

/**
 * Fusiona presentaciones conocidas con frescas sin encoger la lista de ningún producto.
 *
 * Regla de estabilidad (mejora 6): el mapa solo crece o actualiza por id; un tick
 * parcial del vivo nunca hace desaparecer una presentación ya conocida, así la
 * píldora de presentación del carrito no parpadea. Si la misma presentación viene
 * en ambos lados, gana lo fresco (precio/empacaje vigentes) conservando su posición.
 *
 * @param conocidas Mapa actual del estado (fuente de estabilidad).
 * @param frescas Entradas recién llegadas del vivo o de un alta en carrito.
 * @return Mapa nuevo con la unión por producto y, dentro de cada producto, por id.
 */
internal fun fusionarPresentaciones(
    conocidas: Map<String, List<PresentacionProducto>>,
    frescas: Map<String, List<PresentacionProducto>>
): Map<String, List<PresentacionProducto>> {
    if (frescas.isEmpty()) return conocidas
    val resultado = conocidas.toMutableMap()
    frescas.forEach { (productoId, listaFresca) ->
        val previas = resultado[productoId].orEmpty()
        val porId = linkedMapOf<String, PresentacionProducto>()
        (previas + listaFresca).forEach { porId[it.presentacionId] = it }
        resultado[productoId] = porId.values.toList()
    }
    return resultado
}
