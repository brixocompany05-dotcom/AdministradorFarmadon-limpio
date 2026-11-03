package com.app.administradorfarmadon.clientes.ui.componentes

import java.util.Locale

/**
 * Piezas propias del Directorio de Clientes que usan la lista y la ficha.
 *
 * Aquí vive lo que debe ser **igual** en los dos lados: las iniciales del
 * cliente. Un solo dueño para que el avatar de la lista y el de la ficha
 * nunca se vean distintos (R25/F1).
 */

/**
 * Iniciales del cliente: hasta dos letras del nombre, sin inventar nada.
 *
 * @param nombre Nombre real del cliente.
 * @return Iniciales en mayúsculas ("—" si no hay nombre).
 */
internal fun inicialesCliente(nombre: String): String {
    val palabras = nombre.trim().split(" ").filter { it.isNotBlank() }
    if (palabras.isEmpty()) return "?"
    if (palabras.size == 1) return palabras.first().take(2).uppercase(Locale.getDefault())
    return (palabras[0].take(1) + palabras[1].take(1)).uppercase(Locale.getDefault())
}
