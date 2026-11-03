package com.app.administradorfarmadon.autenticacion.listanegra.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.compartido.sha256
import com.app.administradorfarmadon.compartido.normalizarDocumento
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

class ErrorVerificacionListaNegra(cause: Throwable) : Exception("Error al verificar lista negra", cause)

/**
 * Dice si la causa es un corte de conexión (red o central sin respuesta),
 * revisando la cadena completa de causas. Una duda de conexión nunca es un
 * "no está restringido": quien pregunta debe bloquear y reintentar.
 */
fun esFallaConexion(e: Throwable?): Boolean {
    var actual = e
    while (actual != null) {
        if (actual is FirebaseNetworkException) return true
        if (actual is FirebaseFirestoreException &&
            (actual.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                actual.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED)
        ) return true
        actual = actual.cause
    }
    return false
}

object ListaNegraRepository {

    private const val TAG = "ListaNegraRepository"

    /**
     * Consulta si un RUC o un Email están restringidos.
     * Fuente canónica: `brixo/existencia/restringidos` — el letrero que BrixoPanel
     * escribe en la misma transacción del baneo y que Registro y Consultar
     * Expediente ya usan como verdad. Respaldo legado: `lista_negra`, para
     * baneos anteriores al letrero. Devuelve el documento (con el motivo).
     */
    suspend fun consultar(db: FirebaseFirestore, ruc: String, email: String): DocumentSnapshot? {
        val claves = listOfNotNull(
            email.trim().lowercase().takeIf { it.isNotBlank() }?.sha256(),
            ruc.normalizarDocumento().takeIf { it.isNotBlank() }
        )
        if (claves.isEmpty()) return null

        val canonico = consultarFuente(
            AuthPaths.existeRestringido(db), "existencia/restringidos", claves
        )
        if (canonico.doc != null) return canonico.doc

        val legado = consultarFuente(
            AuthPaths.listaNegra(db), "clientes_restringidos/lista_negra", claves
        )
        if (legado.doc != null) return legado.doc

        if (canonico.permisoDenegado && legado.permisoDenegado) {
            throw ErrorVerificacionListaNegra(
                IllegalStateException("Ninguna fuente de restricciones es legible con las reglas actuales.")
            )
        }
        // Corte de conexión: no se pudo preguntar. No se responde "limpio":
        // se avisa para bloquear y reintentar.
        val corte = canonico.fallaConexion ?: legado.fallaConexion
        if (corte != null) throw ErrorVerificacionListaNegra(corte)
        return null
    }

    private data class ResultadoFuente(
        val doc: DocumentSnapshot?,
        val permisoDenegado: Boolean,
        val fallaConexion: Throwable? = null
    )

    private suspend fun consultarFuente(
        coleccion: CollectionReference,
        nombre: String,
        claves: List<String>
    ): ResultadoFuente {
        var permisoDenegado = false
        var fallaConexion: Throwable? = null
        for (clave in claves) {
            try {
                val doc = coleccion.document(clave).get(Source.SERVER).await()
                if (doc.exists()) return ResultadoFuente(doc, permisoDenegado, fallaConexion)
            } catch (e: FirebaseFirestoreException) {
                when (e.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                        permisoDenegado = true
                        Log.w(TAG, "Fuente '$nombre' no legible (PERMISSION_DENIED). Se evalúa la siguiente.")
                    }
                    FirebaseFirestoreException.Code.UNAVAILABLE,
                    FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> {
                        // No se pudo preguntar: se anota y se avisa al final.
                        // Nunca se convierte en "no está restringido".
                        if (fallaConexion == null) fallaConexion = e
                        Log.w(TAG, "Fuente '$nombre' no disponible por conexión (${e.code}). Se anota la duda.")
                    }
                    else -> throw ErrorVerificacionListaNegra(e)
                }
            } catch (e: Throwable) {
                throw ErrorVerificacionListaNegra(e)
            }
        }
        return ResultadoFuente(null, permisoDenegado, fallaConexion)
    }
}
