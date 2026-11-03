package com.app.administradorfarmadon.configuracion.usuarios.logica

/**
 * Pestañas del formulario de personal, en el orden en que se muestran.
 *
 * Única fuente de los índices: la guía de pendientes, los puntitos de error y
 * el salto automático hablan de pestañas con estas constantes, nunca con
 * números sueltos. Los títulos visibles viven en la UI.
 */
object PestanasUsuarioFormulario {

    /** Identidad: datos personales y contacto. */
    const val IDENTIDAD = 0

    /** Acceso: rol, herramientas y sede. */
    const val ACCESO = 1

    /** Seguridad: clave inicial. */
    const val SEGURIDAD = 2

    /** Nombres cortos para la guía ("en Seguridad"). */
    val nombres = listOf("Identidad", "Acceso", "Seguridad")

    /**
     * Nombre corto de la pestaña para la guía de pendientes.
     *
     * @param pestana Índice de la pestaña.
     * @return Nombre corto, o vacío si el índice no existe.
     */
    fun nombre(pestana: Int): String = nombres.getOrElse(pestana) { "" }
}
