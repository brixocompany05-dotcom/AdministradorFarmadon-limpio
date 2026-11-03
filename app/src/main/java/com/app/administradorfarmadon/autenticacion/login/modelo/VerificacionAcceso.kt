package com.app.administradorfarmadon.autenticacion.login.modelo

/**
 * Revisado contra BrixoPanel: aprobar, suspender, reactivar, renovar y pago
 * escriben "estado" en las dos fichas juntas y nada lo borra. Que falte solo
 * sería ficha dañada o anterior al campo. Ante la duda no se abre: no se deja
 * pasar. Los códigos se comparten entre la entrada y la vigilancia (una sola
 * fuente, F1).
 */
internal const val CODIGO_ESTADO_AUSENTE = "ESTADO_AUSENTE"
internal const val CODIGO_ROL_AUSENTE = "ROL_AUSENTE"

/**
 * Resultado de verificar una sesión ya iniciada (arranque de la app o reintento).
 * `Denegada` = respuesta definitiva del servidor. `NoVerificable` = no se pudo
 * preguntar: la sesión se conserva y se reintenta.
 */
sealed class VerificacionInicial {
    data object Pendiente : VerificacionInicial()
    data object Ok : VerificacionInicial()
    data class Denegada(val motivo: String, val titulo: String) : VerificacionInicial()
    data class NoVerificable(val causa: CausaVerificacion) : VerificacionInicial()
    data object PerfilEnProceso : VerificacionInicial()

    /**
     * La cuenta todavía no tiene ficha utilizable, pero sí una solicitud Brixo.
     * La sesión se conserva y la pantalla muestra el estado real de la solicitud.
     */
    data object SolicitudEnProceso : VerificacionInicial()
}

/**
 * Resultado de verificar el acceso tras entrar: la puerta dice si se entra,
 * si falta el perfil, si el servidor dijo que no o si no se pudo preguntar.
 */
sealed class ResultadoVerificacionPostLogin {
    data class Ok(
        val clienteId: String,
        val sucursalId: String,
        val sucursalNombre: String,
        val rol: String,
        val nombre: String,
        val email: String
    ) : ResultadoVerificacionPostLogin()

    data object PerfilEnProceso : ResultadoVerificacionPostLogin()

    /** El servidor respondió que no se puede entrar: motivo real, listo para mostrar. */
    data class AccesoDenegado(
        val motivo: String,
        val titulo: String = "Acceso Restringido"
    ) : ResultadoVerificacionPostLogin()

    /** No se pudo completar la verificación: se conserva la sesión y se informa la causa. */
    data class AccesoNoVerificable(val causa: CausaVerificacion) : ResultadoVerificacionPostLogin()
}
