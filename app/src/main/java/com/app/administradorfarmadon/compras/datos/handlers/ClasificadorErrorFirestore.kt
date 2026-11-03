package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Clasificador interno único de errores de Firestore para las puertas de compras (R10, R3).
 * Identifica fallos de red/concurrencia reintentables basándose en el código de excepción
 * autoritativo de Firebase, no solo en coincidencias frágiles de texto.
 */
internal object ClasificadorErrorFirestore {

    fun esErrorReintentable(e: Throwable): Boolean {
        var causa: Throwable? = e
        while (causa != null) {
            when (causa) {
                is FirebaseFirestoreException -> {
                    when (causa.code) {
                        FirebaseFirestoreException.Code.UNAVAILABLE,
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                        FirebaseFirestoreException.Code.ABORTED,
                        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION -> return true
                        else -> {}
                    }
                }
                is SocketTimeoutException,
                is UnknownHostException,
                is IOException -> return true
            }
            causa = causa.cause
        }
        val msg = e.message.orEmpty()
        return msg.contains("UNAVAILABLE", ignoreCase = true) ||
                msg.contains("DEADLINE_EXCEEDED", ignoreCase = true) ||
                msg.contains("FAILED_PRECONDITION", ignoreCase = true) ||
                msg.contains("Network", ignoreCase = true) ||
                msg.contains("timeout", ignoreCase = true) ||
                msg.contains("offline", ignoreCase = true)
    }

    fun clasificar(
        e: Exception,
        mensajeFallbackPermanente: String,
        mensajeFallbackReintentable: String = "Error de conexión con el servidor. Puedes reintentar la operación."
    ): ResultadoOperacionFinanciera {
        val msg = e.message.orEmpty()
        return if (esErrorReintentable(e)) {
            ResultadoOperacionFinanciera.ErrorReintentable(e, msg.ifBlank { mensajeFallbackReintentable })
        } else {
            ResultadoOperacionFinanciera.ErrorPermanente(e, msg.ifBlank { mensajeFallbackPermanente })
        }
    }
}
