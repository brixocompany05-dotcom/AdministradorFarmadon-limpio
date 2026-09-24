package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

/**
 * Puerta única de la regla de categoría de la IA.
 * La IA autorellena; nada inventado. Una categoría por producto.
 */
object ReglaCategoriaIa {

    private val PROHIBIDAS = setOf(
        "general", "medicamento", "medicamentos",
        "producto", "productos", "vario", "varios",
        "varia", "varias", "otro", "otros", "otra", "otras"
    )

    /**
     * true si la categoría está prohibida (relleno "General",
     * genéricos o frases redundantes). El vacío es honesto, no prohibido.
     */
    fun esProhibida(categoria: String): Boolean {
        val t = categoria.trim().lowercase()
        if (t.isBlank()) return false
        if (t in PROHIBIDAS) return true
        if (t.startsWith("categoría de ") || t.startsWith("categoria de ")) return true
        return false
    }
}
