package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Anchos y columnas visibles de la tabla de inventario.
 *
 * Dueño único del "contrato" de la tabla (R25/F1): el encabezado y cada fila
 * leen las MISMAS medidas, así que nunca se descuadran. Además permite
 * ocultar las columnas secundarias cuando la pantalla es pequeña: antes de
 * apretar el nombre del producto (que es lo que el farmacéutico lee), se
 * retiran las columnas de apoyo.
 *
 * Columnas: PRODUCTO | STOCK | MÍN. | VENCE. La
 * presentación física (envase · contenido · unidad) se lee UNA sola vez,
 * como subtítulo discreto bajo el nombre del producto.
 */
data class InventoryColumns(
    val codigo: Dp = 130.dp,
    val precio: Dp = 118.dp,
    val stock: Dp = 140.dp,
    val min: Dp = 100.dp,
    val vence: Dp = 115.dp,
    val mostrarCodigo: Boolean = false,
    val mostrarPrecio: Boolean = true,
    val mostrarMinimo: Boolean = true,
    val mostrarVence: Boolean = true
)
