package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Puerta de compatibilidad hacia el dueño único de avisos (R25).
 *
 * Toda la traducción vive en [TraductorErroresHumanos]: esta puerta solo
 * mantiene la firma que usan crear y editar, para no copiar palabras en dos
 * lugares. Una sola voz para la misma falla.
 *
 * Es pura: 100% testeable.
 */
object ErrorNube {
    /**
     * Mensaje humano para la falla, con la voz del dueño único.
     *
     * @param e Falla tal como llegó (negocio o fierros).
     * @param accion Qué se intentaba, en infinitivo ("guardar el producto").
     * @return Texto listo para mostrar (causa + siguiente paso).
     */
    fun mensaje(e: Exception, accion: String): String =
        TraductorErroresHumanos.traducir(e, accion).texto()

    /**
     * Clasificador positivo: solo internet caído/sin conexión, sesión vencida
     * o permiso denegado permiten reintentar. Todo lo demás es un defecto y
     * NO debe ofrecer "Reintentar" como acción principal.
     */
    fun esReintentable(e: Throwable?): Boolean {
        if (e == null) return false
        if (e is java.net.UnknownHostException || e is java.net.ConnectException ||
            e is java.net.SocketTimeoutException
        ) return true
        if (e is com.google.firebase.FirebaseNetworkException) return true
        val msg = e.message.orEmpty()
        if (msg.contains("UNAVAILABLE", ignoreCase = true) ||
            msg.contains("offline", ignoreCase = true) ||
            msg.contains("Unable to resolve host", ignoreCase = true) ||
            msg.contains("UnknownHost", ignoreCase = true) ||
            msg.contains("ConnectException", ignoreCase = true) ||
            msg.contains("SocketTimeout", ignoreCase = true) ||
            msg.contains("Network", ignoreCase = true) ||
            msg.contains("DEADLINE_EXCEEDED", ignoreCase = true)
        ) return true
        if (e is com.google.firebase.auth.FirebaseAuthException) {
            val code = e.errorCode
            if (code.contains("USER_DISABLED", ignoreCase = true) ||
                code.contains("INVALID_USER_TOKEN", ignoreCase = true) ||
                code.contains("USER_TOKEN_EXPIRED", ignoreCase = true) ||
                code.contains("NULL_USER", ignoreCase = true)
            ) return true
        }
        if (msg.contains("UNAUTHENTICATED", ignoreCase = true)) return true
        if (msg.contains("PERMISSION_DENIED", ignoreCase = true)) return true
        return false
    }
}