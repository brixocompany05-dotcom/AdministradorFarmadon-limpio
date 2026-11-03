package com.app.administradorfarmadon.sesion.datos

import android.util.Log
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue

/**
 * Presencia de la sesion: la tablet prende su luz al entrar y el servidor la apaga solo.
 * Reemplaza el latido periodico: un viaje por sesion, cero viajes si la tablet muere.
 */
object PresenciaSesion {

    private const val TAG = "PresenciaSesion"
    private const val RAIZ = "presencia/usuarios"

    private fun refDe(uid: String) = FirebaseDatabase.getInstance().getReference("$RAIZ/$uid")

    fun marcarConectado(uid: String) {
        if (uid.isBlank()) return
        try {
            val ref = refDe(uid)
            ref.onDisconnect().removeValue()
            ref.setValue(
                mapOf(
                    "online" to true,
                    "ultimaActividad" to ServerValue.TIMESTAMP
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo registrar la presencia: ${e.message}")
        }
    }

    fun marcarDesconectado(uid: String) {
        if (uid.isBlank()) return
        try {
            val ref = refDe(uid)
            ref.onDisconnect().cancel()
            ref.removeValue()
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo apagar la presencia: ${e.message}")
        }
    }
}
