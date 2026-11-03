package com.app.administradorfarmadon.autenticacion.login.logica

import com.app.administradorfarmadon.autenticacion.login.modelo.CausaVerificacion
import com.google.firebase.firestore.FirebaseFirestoreException

/**
 * Clasifica la causa de una verificación fallida en lógica pura (R5): sin
 * Android, sin Firebase más allá del error recibido y sin estado. La puerta
 * de datos deriva aquí; la decisión de qué mostrar con cada causa vive en un
 * solo lugar, probada sin emulador.
 */
object ClasificadorCausas {

    /**
     * Clasifica la causa REAL de una verificación fallida, con el código que la
     * identificó. `reintentable` indica si el origen es temporal (servicio o red)
     * o si hay que dejar de operar (permiso rechazado: ya no se puede verificar).
     */
    fun clasificar(error: Exception?): CausaVerificacion {
        if (error is FirebaseFirestoreException) {
            return when (error.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> CausaVerificacion(
                    codigo = error.code.name,
                    detalle = "La central rechazó la verificación de tu sesión. " +
                        "Ocurre cuando cambian los permisos de la farmacia o cuando la cuenta " +
                        "pierde autorización. Cierra sesión e ingresa de nuevo; si continúa, " +
                        "contacta a soporte con este código.",
                    reintentable = false
                )
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                FirebaseFirestoreException.Code.ABORTED -> CausaVerificacion(
                    codigo = error.code.name,
                    detalle = "Firebase no pudo completar la verificación (${error.code.name}): " +
                        "el servicio o tu conexión no respondieron a tiempo. Reintenta; " +
                        "si continúa, revisa tu conexión.",
                    reintentable = true
                )
                else -> CausaVerificacion(
                    codigo = error.code.name,
                    detalle = "Firebase respondió ${error.code.name} al verificar tu acceso. " +
                        "Reintenta; si continúa, contacta a soporte con este código.",
                    reintentable = true
                )
            }
        }
        val nombre = error?.let { it::class.simpleName } ?: "DESCONOCIDO"
        return CausaVerificacion(
            codigo = nombre,
            detalle = "La verificación falló con $nombre: ${error?.message ?: "sin detalle"}. " +
                "Reintenta; si continúa, contacta a soporte con este código.",
            reintentable = true
        )
    }
}
