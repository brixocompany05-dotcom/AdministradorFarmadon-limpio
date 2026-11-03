package com.app.administradorfarmadon.configuracion.plan.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * ACUSE ÚNICO DE LA GUÍA DE RENOVACIÓN (R1, R5.1, R9, R19).
 *
 * Guarda y lee el "ya atendí esta guía" para UN ciclo, como un documento PROPIO e irrepetible
 * por ciclo. No es una lista que se reescribe: es una marca con identidad fija, así dos personas
 * que la atienden a la vez no se pisan ni la resucitan.
 *
 * Reutiliza la ruta canónica ya aprobada por el dueño y aislada por farmacia en las reglas del
 * servidor (la misma que usa el resto de avisos):
 *   farmacias/{clienteId}/notificaciones_leidas/GUIA_<fechaFinMs>
 *
 * Al renovar, la fecha de fin cambia, el id del documento cambia y la guía vuelve a nacer como
 * notificación nueva del mes siguiente.
 */
class GuiaRenovacionRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "GuiaRenovacionRepo"
    }

    private fun docAcuse(clienteId: String, acuseId: String) =
        FarmadonPaths.farmacia(db, clienteId)
            .collection("notificaciones_leidas")
            .document(acuseId)

    /**
     * Marca la guía de ESTE ciclo como atendida por el negocio. Idempotente por naturaleza:
     * escribir la misma marca dos veces (dos personas, dos terminales, un reintento) deja el
     * mismo documento, sin duplicar ni pisar la marca de nadie.
     */
    fun marcarAtendida(clienteId: String, acuseId: String) {
        if (clienteId.isBlank() || acuseId.isBlank()) return
        // R1: nunca se escribe fuera de la farmacia en sesión.
        if (clienteId != SessionManager.clienteIdGarantizado) return
        docAcuse(clienteId, acuseId).set(
            mapOf(
                "atendida" to true,
                "atendidaEn" to FieldValue.serverTimestamp()
            )
        ).addOnFailureListener { e ->
            // R19: un acuse que no llega NO se oculta. Queda registro para el programador;
            // la guía seguirá visible hasta que el acuse aterrice (nunca se oculta al revés).
            Log.w(TAG, "No se pudo guardar el acuse de la guía: ${e.message}", e)
        }
    }

    /**
     * Escucha en vivo si la guía de ESTE ciclo (identificado por [acuseId]) ya fue atendida
     * por el negocio. El id del ciclo lo deriva quien conoce el plan; aquí solo se lee la marca.
     */
    fun observarAtendidaCiclo(clienteId: String, acuseId: String): Flow<Boolean> = callbackFlow {
        if (clienteId.isBlank() || acuseId.isBlank()) {
            trySend(false)
            close()
            return@callbackFlow
        }
        if (clienteId != SessionManager.clienteIdGarantizado) {
            trySend(false)
            close()
            return@callbackFlow
        }

        val registro = docAcuse(clienteId, acuseId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    // R19: ante la duda, no se inventa ni se oculta el aviso por una falla de
                    // lectura. Se trata como no atendida (la guía se ve) y se deja rastro.
                    Log.w(TAG, "Error escuchando acuse de guía: ${err.message}", err)
                    trySend(false)
                    return@addSnapshotListener
                }
                trySend(snap?.getBoolean("atendida") == true)
            }

        awaitClose { registro.remove() }
    }
}
