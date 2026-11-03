package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Un principio activo dentro de la ficha de un producto.
 *
 * El nombre canónico y su id vienen del catálogo global compartido; la
 * concentración es de este producto (500 mg, 125 mg…). Un producto puede
 * tener uno o varios; el primero se marca como principal.
 *
 * No incluye stock, precio ni laboratorio: eso sigue siendo de la ficha y de
 * cada cliente.
 *
 * @property principioId Id del catálogo global (puede quedar vacío en fichas viejas).
 * @property nombre Nombre canónico visible.
 * @property concentracion Concentración de este componente ("500 mg").
 * @property principal true para el componente que manda en la ficha.
 */
data class PrincipioActivoProducto(
    val principioId: String = "",
    val nombre: String = "",
    val concentracion: String = "",
    val principal: Boolean = false
) {
    /** Texto corto para la ficha: "Amoxicilina 500 mg". */
    fun descripcionVisible(): String = listOf(nombre.trim(), concentracion.trim())
        .filter { it.isNotBlank() }
        .joinToString(" ")
}
