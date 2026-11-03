package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Estado de un catálogo que se lee de la nube (categorías, proveedores...).
 *
 * Es la única fuente de verdad para saber si la lista todavía no llegó, si se
 * está actualizando o si el acceso fue negado. La pantalla nunca inventa un
 * "no hay" cuando en realidad no pudo leer (R28/F6).
 *
 * Es genérico a propósito: cualquier campo que dependa de internet puede usar
 * el mismo estado y el mismo esqueleto de carga.
 *
 * @param T Tipo de elemento del catálogo.
 */
sealed interface EstadoCatalogo<out T> {

    /** Todavía no hay ninguna lista que mostrar (ni siquiera de la caché). */
    data object Cargando : EstadoCatalogo<Nothing>

    /**
     * Hay una lista conocida.
     *
     * @param items Elementos leídos (puede estar vacía si la nube confirmó que
     *              no hay ninguno).
     * @param sincronizando true si la nube todavía no confirmó la última
     *                      versión (viene de caché o hay una reconexión en
     *                      curso). Con la lista vacía, la pantalla muestra el
     *                      esqueleto; con datos, los muestra y avisa que se
     *                      está actualizando.
     */
    data class Disponible<T>(
        val items: List<T>,
        val sincronizando: Boolean
    ) : EstadoCatalogo<T>

    /**
     * La nube negó el acceso (permiso o sesión vencida). Esperar no lo
     * arregla: la pantalla muestra la causa y la salida real, sin esqueleto
     * eterno.
     *
     * @param mensaje Explicación en palabras simples para la persona.
     */
    data class SinAcceso(val mensaje: String) : EstadoCatalogo<Nothing>

    /**
     * true solo cuando no hay nada que mostrar y la espera sigue viva.
     *
     * Es el disparador único del esqueleto: `Cargando`, o una lista vacía que
     * todavía está sincronizando. Un vacío ya confirmado por la nube NO lo
     * enciende (ese es un vacío real y se dice con palabras).
     *
     * @return true si corresponde mostrar el esqueleto de carga.
     */
    fun muestraEsqueleto(): Boolean = when (this) {
        is Cargando -> true
        is Disponible -> items.isEmpty() && sincronizando
        is SinAcceso -> false
    }
}
