package com.app.administradorfarmadon.autenticacion.registro.contenedor.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Limpieza de la cuenta creada a medias: nunca rompe a ciegas.
 *
 * Primero pregunta al servidor si el expediente sí quedó; si vive, no se
 * toca. Si no se puede preguntar, tampoco se toca. El que llama muestra el
 * resultado a la persona con la causa real.
 */
object LimpiezaCuentaRegistro {

    /** Resultado de decidir qué hacer con una cuenta creada a medias. */
    enum class Resultado {
        /** El expediente sí quedó en la central: no se borra nada. */
        EXPEDIENTE_VIVO,
        /** No quedó nada y la cuenta se borró. */
        LIMPIADA,
        /** No se pudo confirmar contra el servidor: no se borra (la duda no destruye). */
        DESCONOCIDO,
        /** Se confirmó que no quedó nada, pero el borrado falló: se ve, no se oculta. */
        BORRADO_FALLIDO,
    }

    /**
     * Pregunta al servidor si el expediente de este intento sí quedó guardado.
     * true = vivo (no borrar), false = no hay nada, null = no se pudo preguntar.
     * Lee del servidor, nunca de la copia del teléfono.
     */
    suspend fun verificarExpedienteGuardado(db: FirebaseFirestore, rucLimpio: String, uid: String): Boolean? {
        if (rucLimpio.isBlank() || uid.isBlank()) return null
        return try {
            val solDoc = AuthPaths.solicitudes(db).document(rucLimpio).get(Source.SERVER).await()
            if (solDoc.exists() && solDoc.getString("uid") == uid) return true
            // Hermano: la ficha se escribe junto al expediente en la misma
            // operación; si existe, también es expediente vivo.
            val fichaDoc = AuthPaths.usuariosFarmacia(db).document(uid).get(Source.SERVER).await()
            if (fichaDoc.exists()) true else false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("VIORA_REGISTRO", "No se pudo verificar si el expediente quedó guardado", e)
            null
        }
    }

    /** Intento de borrado de una sola vez. Devuelve true solo si el servidor lo confirma. */
    suspend fun borrarCuenta(cuenta: FirebaseUser?): Boolean {
        if (cuenta == null) return true
        return try {
            cuenta.delete().await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (delEx: Exception) {
            Log.e("VIORA_REGISTRO", "No se pudo limpiar la cuenta a medio crear: ${delEx.message}", delEx)
            false
        }
    }

    suspend fun limpiar(cuenta: FirebaseUser?, rucLimpio: String): Resultado {
        if (cuenta == null) return Resultado.LIMPIADA
        return withContext(NonCancellable) {
            when (verificarExpedienteGuardado(FarmadonFirestore.db, rucLimpio, cuenta.uid)) {
                true -> Resultado.EXPEDIENTE_VIVO
                null -> Resultado.DESCONOCIDO
                else -> if (borrarCuenta(cuenta)) Resultado.LIMPIADA
                else Resultado.BORRADO_FALLIDO
            }
        }
    }
}
