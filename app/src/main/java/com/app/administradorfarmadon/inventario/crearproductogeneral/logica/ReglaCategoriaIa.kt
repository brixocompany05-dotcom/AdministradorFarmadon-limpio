package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques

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

    /**
     * Nombre canónico de una categoría propuesta por la ayuda.
     *
     * La coherencia manda: dos productos iguales no pueden estrenar dos
     * góndolas. "Bebidas gaseosas", "Gaseosas" y "Refrescos" son la MISMA
     * familia, y la ayuda no puede poner una a la Coca y otra a la Pepsi. Por
     * eso el nombre sale siempre de [CatalogoCategoriasBase] y, si la farmacia
     * ya tiene una categoría de esa familia, manda la de la farmacia:
     *
     * 1. Si la propuesta cae en la llave de una existente (tildes, mayúsculas,
     *    singular/plural), se usa esa.
     * 2. Si la farmacia ya tiene OTRA categoría de la misma familia
     *    ("Bebidas gaseosas" cuando la propuesta es "Gaseosas"), se usa esa.
     * 3. Si la propuesta es una variante MÁS específica de una existente
     *    ("Cremas corporales" frente a "Cremas"), manda la de la farmacia.
     * 4. Si no hay ninguna, se devuelve el nombre estable de la familia
     *    ("Bebidas gaseosas" -> "Gaseosas"); así el primer producto fija el
     *    nombre y los siguientes caen en el mismo sitio.
     *
     * @param propuesta Categoría tal como la devolvió la ayuda.
     * @param existentes Nombres de las categorías que la farmacia ya usa.
     * @return Nombre canónico a mostrar en la propuesta y a guardar ("" si viene vacía).
     */
    fun canonica(propuesta: String, existentes: List<String>): String {
        val limpia = CatalogoEmpaques.limpiarCategoria(propuesta)
        if (limpia.isBlank()) return ""
        val familia = CatalogoCategoriasBase.familiaDe(limpia)
        // Nombre estable de la familia: es el que se propone cuando la farmacia
        // todavía no tiene ninguna categoría de esa góndola.
        val base = familia.ifBlank { limpia }
        val llavesBase = CatalogoEmpaques.llavesCandidatas(base)
        if (llavesBase.isEmpty()) return limpia

        // 1. La misma categoría escrita distinto (tildes, mayúsculas, plural).
        existentes.firstOrNull { nombre ->
            val llavesExistentes = CatalogoEmpaques.llavesCandidatas(nombre)
            llavesBase.any { it in llavesExistentes } ||
                CatalogoEmpaques.llavesCandidatas(limpia).any { it in llavesExistentes }
        }?.let { return CatalogoEmpaques.limpiarCategoria(it) }

        // 2. La farmacia ya tiene una categoría de la MISMA familia, aunque se
        //    llame distinto: se reutiliza la suya, jamás se crea una hermana.
        if (familia.isNotBlank()) {
            existentes.firstOrNull { CatalogoCategoriasBase.familiaDe(it) == familia }
                ?.let { return CatalogoEmpaques.limpiarCategoria(it) }
        }

        // 3. Variante más específica de una categoría que la farmacia ya usa.
        val palabrasBase = llaveEnPalabras(base)
        if (palabrasBase.size > 1) {
            existentes.firstOrNull { nombre ->
                val palabrasExistente = llaveEnPalabras(nombre)
                palabrasExistente.isNotEmpty() &&
                    palabrasExistente.size < palabrasBase.size &&
                    palabrasExistente.all { it in palabrasBase }
            }?.let { return CatalogoEmpaques.limpiarCategoria(it) }
        }

        return base
    }

    /**
     * Palabras de la llave de una categoría ("bebidas-gaseosas" -> [bebidas, gaseosas]).
     *
     * @param categoria Nombre de categoría.
     * @return Palabras normalizadas, sin vacíos.
     */
    private fun llaveEnPalabras(categoria: String): List<String> =
        CatalogoEmpaques.llaveCategoria(categoria)
            .split('-')
            .filter { it.isNotBlank() }
}

