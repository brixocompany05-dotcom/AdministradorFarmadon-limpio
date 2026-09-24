package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Un producto que ya existe en el inventario y coincidió con lo que se está
 * registrando: mismo producto escrito distinto (bloqueo) o nombre muy parecido
 * con la misma presentación (aviso que confirma la persona). Se muestra tal
 * cual está guardado (nombre + presentación) para que la decisión sea con verdad.
 */
data class ProductoSimilar(
    val id: String = "",
    val nombre: String = "",
    val empaque: String = "",
    val contenido: String = "",
    val unidad: String = "",
    val medida: String = "" // respaldo de productos viejos sin contenido/unidad
) {
    /** Presentación visible tal como está guardada: "Botella · 1.5 L". */
    fun presentacionVisible(): String {
        val cantidad = contenido.ifBlank { medida }.trim()
        val unidadTxt = unidad.trim()
        val contenidoTxt = listOf(cantidad, unidadTxt).filter { it.isNotBlank() }.joinToString(" ")
        val partes = listOf(empaque.trim(), contenidoTxt).filter { it.isNotBlank() }
        return if (partes.isEmpty()) "Sin presentación" else partes.joinToString(" · ")
    }
}
