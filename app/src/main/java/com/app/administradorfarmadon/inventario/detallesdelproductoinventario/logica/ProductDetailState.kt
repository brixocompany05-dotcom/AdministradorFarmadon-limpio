package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario

/**
 * Estado inmutable de la ficha de detalle de producto en inventario.
 * Sigue la regla R6: estado separado de la lógica del ViewModel.
 */
sealed class ProductDetailState {
    object Loading : ProductDetailState()
    data class Success(
        val product: MoldeProductos,
        val movements: List<MovimientoInventario> = emptyList(),
        val isPrivileged: Boolean = true,
        val isDeleted: Boolean = false
    ) : ProductDetailState()
    data class Error(val message: String) : ProductDetailState()
}
