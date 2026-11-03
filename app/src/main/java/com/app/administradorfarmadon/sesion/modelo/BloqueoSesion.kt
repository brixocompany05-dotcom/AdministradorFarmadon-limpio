package com.app.administradorfarmadon.sesion.modelo

/**
 * Bloqueo de sesión con causa legible (R18, R19).
 *
 * Cuando la sesión se detiene —cuenta dada de baja, sede en mantenimiento o
 * sede cerrada— la pantalla muestra el título y el mensaje de la causa real y
 * espera a que la persona toque "Entendido" antes de salir al inicio. Nunca
 * se salta al login en blanco sin dejar leer.
 *
 * @param titulo encabezado corto ("Sede cerrada", "Sesión finalizada"...).
 * @param mensaje qué pasó y qué puede hacer la persona después.
 */
data class BloqueoSesion(
    val titulo: String,
    val mensaje: String
)
