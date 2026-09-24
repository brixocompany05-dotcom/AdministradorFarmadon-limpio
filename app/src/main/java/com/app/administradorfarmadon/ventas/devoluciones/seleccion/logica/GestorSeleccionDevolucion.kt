package com.app.administradorfarmadon.ventas.devoluciones.seleccion.logica

import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta

/**
 * Gestor de lógica pura para la selección de ítems y condiciones de devolución (R4, R6).
 */
object GestorSeleccionDevolucion {

    fun toggleItem(
        itemsSeleccionados: Map<String, Int>,
        condicionesPorItem: Map<String, String>,
        item: ItemVenta,
        seleccionado: Boolean
    ): Pair<Map<String, Int>, Map<String, String>> {
        val clave = "${item.productoId}_${item.presentacionId}"
        val nuevoMapa = itemsSeleccionados.toMutableMap()
        val nuevasConds = condicionesPorItem.toMutableMap()

        if (seleccionado) {
            val cantDefault = if (item.cantidadDevolvible > 0) 1 else 0
            nuevoMapa[clave] = cantDefault
        } else {
            nuevoMapa.remove(clave)
            nuevasConds.remove(clave)
        }
        return nuevoMapa to nuevasConds
    }

    fun setCantidad(
        itemsSeleccionados: Map<String, Int>,
        condicionesPorItem: Map<String, String>,
        item: ItemVenta,
        cantidad: Int
    ): Pair<Map<String, Int>, Map<String, String>> {
        val clave = "${item.productoId}_${item.presentacionId}"
        val nuevoMapa = itemsSeleccionados.toMutableMap()
        val nuevasConds = condicionesPorItem.toMutableMap()
        val cantAjustada = cantidad.coerceIn(0, item.cantidadDevolvible)

        if (cantAjustada <= 0) {
            nuevoMapa.remove(clave)
            nuevasConds.remove(clave)
        } else {
            nuevoMapa[clave] = cantAjustada
        }
        return nuevoMapa to nuevasConds
    }

    fun setCondicion(
        itemsSeleccionados: Map<String, Int>,
        condicionesPorItem: Map<String, String>,
        item: ItemVenta,
        condicion: String
    ): Map<String, String> {
        val clave = "${item.productoId}_${item.presentacionId}"
        if (!itemsSeleccionados.containsKey(clave) || !CondicionDevolucion.esValida(condicion)) {
            return condicionesPorItem
        }
        return condicionesPorItem + (clave to condicion)
    }
}
