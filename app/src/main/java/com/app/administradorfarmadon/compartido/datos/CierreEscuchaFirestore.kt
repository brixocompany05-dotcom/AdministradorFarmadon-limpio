package com.app.administradorfarmadon.compartido.datos

import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.channels.ProducerScope

/**
 * Cierra un `callbackFlow` de escucha Firestore ante su error.
 *
 * Al cerrar sesión, Firestore contesta PERMISSION_DENIED (o UNAUTHENTICATED)
 * a todas las escuchas activas: eso NO es un fallo de la app, es la salida
 * normal de la cuenta. Cerrar el flujo con esa excepción lo propagaba a la
 * corrutina colectora sin atrapar y tumbaba la app justo al salir. Aquí esos
 * dos códigos cierran el flujo en normal; cualquier otro error sí se propaga
 * con su causa real, como antes.
 */
fun <T> ProducerScope<T>.cerrarPorErrorEscucha(error: Throwable?) {
    val codigo = (error as? FirebaseFirestoreException)?.code
    val esSalidaDeSesion = codigo == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
        codigo == FirebaseFirestoreException.Code.UNAUTHENTICATED
    if (error == null || esSalidaDeSesion) {
        close()
    } else {
        close(error)
    }
}
