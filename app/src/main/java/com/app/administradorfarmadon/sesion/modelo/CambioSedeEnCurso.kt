package com.app.administradorfarmadon.sesion.modelo

/**
 * Cambio de sede en curso (R31 · R32).
 *
 * Mientras existe, la app muestra la pantalla completa de transición y deja
 * que la sede destino cargue por detrás. Se retira solo cuando la animación
 * terminó y la sesión/menú dejaron de estar ocupados.
 *
 * @param sedeId Identificador de la sede destino.
 * @param sedeNombre Nombre visible de la sede destino.
 */
data class CambioSedeEnCurso(
    val sedeId: String,
    val sedeNombre: String
)
