package com.app.administradorfarmadon.configuracion.usuarios.datos

import com.app.administradorfarmadon.modulos.domain.ModuloResuelto

/**
 * Resultado de la resolución reactiva de herramientas del plan para la farmacia.
 */
data class HerramientasPlanResueltas(
    val herramientas: List<ModuloResuelto> = emptyList(),
    val planNombre: String = "",
    val error: Boolean = false
)
