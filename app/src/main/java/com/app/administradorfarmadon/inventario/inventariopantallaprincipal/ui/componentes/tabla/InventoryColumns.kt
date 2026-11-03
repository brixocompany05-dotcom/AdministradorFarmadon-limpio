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
 * Columnas: NOMBRE | CÓDIGO | EMPAQUE | STOCK ACTUAL | STOCK MÍNIMO | VENCE
 */
data class InventoryColumns(
    val codigo: Dp = 110.dp,
    val content: Dp = 100.dp,
    val stock: Dp = 100.dp,
    val min: Dp = 80.dp,
    val vence: Dp = 100.dp,
    val mostrarCodigo: Boolean = true,
    val mostrarEmpaque: Boolean = true,
    val mostrarMinimo: Boolean = true
)
