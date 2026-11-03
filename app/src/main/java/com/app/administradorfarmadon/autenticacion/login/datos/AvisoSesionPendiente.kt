package com.app.administradorfarmadon.autenticacion.login.datos

/**
 * Aviso de cortesía que se guarda al entrar y lo muestra la sesión cuando la
 * persona ya está dentro (una sola vez). NO es un dato del negocio ni va a
 * Firestore: es un mensaje para que la persona sepa, por ejemplo, que su sede
 * cerró y fue movida. Se borra al mostrarse; no persigue entre aperturas.
 */
object AvisoSesionPendiente {

    @Volatile
    private var aviso: String? = null

    /** Guarda el aviso temporal en memoria para la siguiente pantalla. */
    fun guardar(texto: String) {
        aviso = texto
    }

    /** Devuelve el aviso pendiente y lo limpia (se muestra una sola vez). */
    fun consumir(): String? = aviso.also { aviso = null }

    /** Purga el aviso pendiente sin consumirlo. */
    fun limpiar() {
        aviso = null
    }
}
