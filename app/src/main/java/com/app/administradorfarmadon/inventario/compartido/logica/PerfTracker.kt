package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Caché en memoria para transición instantánea (0ms) entre la lista de inventario
 * y la ficha de detalle del producto.
 * Sigue la regla R6: lógica de estado y caché fuera de la capa de UI.
 */
object PerfTracker {
    var startTime: Long = 0
    var startTimeDetail: Long = 0
    var cachedDetailProduct: MoldeProductos? = null

    var pNombre: String = ""
    var pStockTotal: Double = 0.0
    var pUnidad: String = ""
    var pEmpaque: String = ""
    var pEmpaquePlural: String = ""
    var pContenido: String = ""
    var pCategoria: String = ""
    var pPrecioCompra: Double = 0.0

    fun clearCache() {
        cachedDetailProduct = null
        pNombre = ""
        pStockTotal = 0.0
        pUnidad = ""
        pEmpaque = ""
        pEmpaquePlural = ""
        pContenido = ""
        pCategoria = ""
        pPrecioCompra = 0.0
    }
}
