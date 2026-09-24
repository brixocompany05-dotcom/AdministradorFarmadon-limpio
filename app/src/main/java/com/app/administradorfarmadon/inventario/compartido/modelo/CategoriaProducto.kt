package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Categoría del diccionario propio de la farmacia.
 * Una por nombre (la llave es el nombre normalizado): imposible duplicar
 * por tildes, mayúsculas o plural. El producto guarda categoriaId + el
 * nombre canónico; los reportes agrupan por id, no por texto suelto.
 */
data class CategoriaProducto(
    val id: String = "",
    val nombre: String = ""
)
