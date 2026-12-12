package com.app.administradorfarmadon.inventario.importarcatalogo.logica

import java.text.Normalizer

/**
 * Búsqueda y filtro de la lista de productos importables.
 *
 * Vive fuera de Compose para que la pantalla solo dibuje y la regla se pueda
 * probar sin tablet. Normaliza mayúsculas y tildes: "analgesicos" encuentra
 * "Analgésicos" y "amoxicilina" encuentra "Amoxicilina".
 */
object FiltroCatalogoImportacion {

    /**
     * Categorías presentes en la lista, sin vacías ni repetidas.
     *
     * @param items Productos importables.
     * @return Categorías ordenadas alfabéticamente.
     */
    fun categorias(items: List<ProductoImportacionPreview>): List<String> =
        items.map { it.categoria.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedBy { normalizar(it) }

    /**
     * Filtra por texto y categoría.
     *
     * @param items Productos importables.
     * @param consulta Texto libre (nombre, código, laboratorio, presentación o categoría).
     * @param categoria Categoría elegida, o null para todas.
     * @return Lista visible, conservando el orden original.
     */
    fun filtrar(
        items: List<ProductoImportacionPreview>,
        consulta: String,
        categoria: String?
    ): List<ProductoImportacionPreview> {
        val texto = normalizar(consulta)
        val categoriaLimpia = categoria?.trim().orEmpty()
        return items.filter { item ->
            val coincideCategoria = categoriaLimpia.isBlank() ||
                item.categoria.equals(categoriaLimpia, ignoreCase = true)
            if (!coincideCategoria) return@filter false
            if (texto.isBlank()) return@filter true
            listOf(
                item.nombre,
                item.presentacion,
                item.categoria,
                item.codigo,
                item.laboratorio
            ).any { normalizar(it).contains(texto) }
        }
    }

    /** Texto comparable sin mayúsculas ni tildes. */
    private fun normalizar(texto: String): String =
        Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .lowercase()
            .trim()
}
