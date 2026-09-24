package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.ui.unit.Dp

/**
 * Anchos de columnas para la tabla de inventario Enterprise SaaS Farmadon.
 * Columnas: NOMBRE | CONTENIDO | STOCK ACTUAL | STOCK MÍNIMO
 */
data class InventoryColumns(
    val content: Dp,
    val stock: Dp,
    val min: Dp
)
