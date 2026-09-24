package com.app.administradorfarmadon.inventario.ajustesinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Estado inmutable de la operación de Ajuste de Inventario (Entrada/Salida no comercial).
 * Sigue la regla R6: estado separado de la lógica del ViewModel.
 */
data class AjusteInventarioUiState(
    val producto: MoldeProductos? = null,
    val mostrandoDialogo: Boolean = false,
    val procesando: Boolean = false,
    val mensajeError: String? = null,
    val exito: Boolean = false
)
