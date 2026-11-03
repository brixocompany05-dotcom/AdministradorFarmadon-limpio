package com.app.administradorfarmadon.compartido.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Gestor de sincronización de hora del servidor.
 * Escribe un timestamp en el servidor Firestore y mide el offset real contra el reloj local.
 */
object RelojServidorSincronizador {
    private const val TAG = "RelojServidor"
    private const val PREF_NAME = "reloj_servidor_v1"
    private const val KEY_OFFSET = "offset_ms"

    suspend fun sincronizar(context: Context): Boolean {
        val auth = FirebaseAuth.getInstance()
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            cargar(context)
            return HoraServidor.estaSincronizada.value
        }

        return try {
            val db = FarmadonFirestore.db
            val docRef = db.collection("compartido").document("ecosistema")
                .collection("reloj_sincronizacion").document(uid)

            val deviceBefore = System.currentTimeMillis()
            docRef.set(
                mapOf("timestamp" to FieldValue.serverTimestamp()),
                SetOptions.merge()
            ).await()

            val snapshot = docRef.get().await()
            val deviceAfter = System.currentTimeMillis()
            val serverTimestamp = snapshot.getTimestamp("timestamp")

            if (serverTimestamp != null) {
                val serverNow = serverTimestamp.toDate().time
                // Compensación de latencia de red (fórmula estándar NTP):
                // El timestamp del servidor se estampó en la escritura; el punto medio de ida y vuelta
                // aproxima con máxima precisión el reloj del dispositivo en el momento de la marca.
                val deviceEstimado = (deviceBefore + deviceAfter) / 2
                val offset = serverNow - deviceEstimado
                guardar(context, offset)
                HoraServidor.establecerOffset(offset)
                Log.i(TAG, "Reloj sincronizado exitosamente con el servidor. Offset: ${offset}ms (latencia RTT: ${deviceAfter - deviceBefore}ms)")
                true
            } else {
                Log.w(TAG, "Timestamp del servidor nulo al sincronizar reloj.")
                cargar(context)
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Fallo midiendo hora del servidor: ${e.message}. Conservando último offset bueno si existe.")
            cargar(context)
            false
        }
    }

    fun cargar(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (prefs.contains(KEY_OFFSET)) {
            val offset = prefs.getLong(KEY_OFFSET, 0L)
            HoraServidor.establecerOffset(offset)
        } else {
            HoraServidor.invalidarOffset()
        }
    }

    private fun guardar(context: Context, offset: Long) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putLong(KEY_OFFSET, offset).apply()
    }
}
