package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Regla única del conteo de etiquetas impresas por presentación.
 *
 * Solo suma cantidades reales y positivas; ignora presentaciones vacías y
 * valores en cero para que el historial nunca se infle con un trabajo fallido.
 */
object ConteoEtiquetas {

    /**
     * Suma una tanda de etiquetas aceptadas por la impresora al historial.
     *
     * @param actual Conteo ya guardado en la ficha.
     * @param nuevas Etiquetas aceptadas en este trabajo, por presentación.
     * @return Conteo nuevo, sin mutar el mapa original.
     */
    fun sumar(actual: Map<String, Int>, nuevas: Map<String, Int>): Map<String, Int> {
        if (nuevas.isEmpty()) return actual
        val resultado = actual.toMutableMap()
        nuevas.forEach { (presentacionId, cantidad) ->
            if (presentacionId.isNotBlank() && cantidad > 0) {
                resultado[presentacionId] = (resultado[presentacionId] ?: 0) + cantidad
            }
        }
        return resultado
    }
}
