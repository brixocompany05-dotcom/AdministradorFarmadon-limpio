package com.app.administradorfarmadon.autenticacion.login.modelo

/**
 * Causa REAL de una verificación que no se pudo completar, tal como la entregó la
 * fuente. Nunca se resume, se resume con texto genérico ni se adivina: se muestra
 * tal cual, con el código que la identificó.
 */
data class CausaVerificacion(
    val codigo: String,
    val detalle: String,
    val reintentable: Boolean
)

/**
 * Estado de la vigilancia en vivo del acceso mientras la aplicación está abierta.
 * Una sola puerta decide (login/datos); la pantalla solo dibuja este resultado.
 */
sealed class EstadoVigilanciaAcceso {
    /** Los vigilantes están activos y respondiendo. */
    data object Vigilando : EstadoVigilanciaAcceso()

    /** No se pudo verificar: se muestra la causa real y se actúa según ella. */
    data class FallaVerificacion(val causa: CausaVerificacion) : EstadoVigilanciaAcceso()

    /** La verificación respondió y el acceso dejó de ser válido. */
    data class AccesoRevocado(val motivo: String) : EstadoVigilanciaAcceso()

    /**
     * El registro que respalda el acceso no existe o no se puede leer como
     * valido: no se admite, se explica y se cierra la sesion. A diferencia de
     * una duda de red ([FallaVerificacion]), aqui no hay nada que reintentar.
     */
    data class RegistroIlegible(val motivo: String) : EstadoVigilanciaAcceso()
}
