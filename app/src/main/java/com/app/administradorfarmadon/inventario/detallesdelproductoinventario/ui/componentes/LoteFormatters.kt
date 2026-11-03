package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import java.util.Locale

/**
 * Formateadores y utilidades de perfil de unidad para el módulo de existencias y lotes.
 *
 * Centraliza las conversiones de texto, cantidades numéricas y pluralización gramatical
 * de empaques farmacéuticos (SSOT - Regla R25).
 */

/**
 * Formatea una cantidad decimal de stock para visualización en lote:
 * Si es un entero exacto (ej: 5.0) devuelve "5", si tiene decimales devuelve "5.50".
 */
internal fun formatearCantidadLote(valor: Double): String {
    return if (valor % 1.0 == 0.0) valor.toLong().toString()
    else String.format(Locale.US, "%.2f", valor)
}

/**
 * Formatea el contenido de una presentación de venta tal como se lee y se
 * vuelve a escribir en un campo (SSOT de cantidades comerciales).
 *
 * Nunca arrastra el ".0" del [Double]: `1500.0` se lee "1500" y `1.50` se lee
 * "1.5". Sin esto la ficha mostraba "1500.0 ml" y, al editar el campo, el
 * filtro numérico convertía "1500.0" en "15000" (el stock se descontaba 10
 * veces más).
 *
 * @param valor Cantidad física de la presentación.
 * @return Texto limpio, sin ceros a la derecha y con punto decimal.
 */
internal fun formatearCantidadPresentacion(valor: Double): String {
    if (valor.isNaN() || valor.isInfinite()) return ""
    if (valor % 1.0 == 0.0) return valor.toLong().toString()
    return java.math.BigDecimal.valueOf(valor).stripTrailingZeros().toPlainString()
}

/**
 * Resuelve el plural gramatical y comercial del empaque/unidad en farmacia.
 * Respeta perfiles como Caja -> Cajas, Blíster -> Blísteres, Frasco -> Frascos.
 */
internal fun pluralizarUnidad(singular: String): String {
    val s = singular.trim()
    if (s.isEmpty()) return "unidades"
    val lower = s.lowercase()
    return when {
        lower.endsWith("s") -> s
        lower == "blíster" || lower == "blister" -> if (s.first().isUpperCase()) "Blísteres" else "blísteres"
        lower in listOf("caja", "frasco", "botella", "tubo", "sobre", "gotero", "spray", "lata", "bolsa", "pote", "sachet", "tira", "paquete", "dosis", "ampolla", "cápsula", "capsula", "tableta", "pastilla") -> "${s}s"
        lower in listOf("unidad", "par", "inhalador") -> "${s}es"
        lower in listOf("und", "un") -> if (s.first().isUpperCase()) "Unidades" else "unidades"
        lower in listOf("tab", "cáp", "cap", "sob") -> "${s}s"
        lower in listOf("ml", "l", "lt", "g", "gr", "kg", "mg", "mcg", "ui") -> s
        s.endsWith("r", ignoreCase = true) || s.endsWith("l", ignoreCase = true) || s.endsWith("d", ignoreCase = true) -> "${s}es"
        s.endsWith("z", ignoreCase = true) -> "${s.dropLast(1)}ces"
        else -> "${s}s"
    }
}

/**
 * Resuelve la tupla (singular, plural) de la unidad de inventario para un producto.
 */
internal fun resolverPerfilUnidad(p: MoldeProductos): Pair<String, String> {
    val singular = p.empaque.ifBlank { p.unidadBase }.ifBlank { "Unidad" }
    val plural = pluralizarUnidad(singular)
    return singular to plural
}
