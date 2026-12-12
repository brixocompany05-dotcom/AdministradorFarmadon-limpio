package com.app.administradorfarmadon.suscripcion.vigencia.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.PermisoSede
import com.app.administradorfarmadon.suscripcion.vigencia.modelo.SuscripcionContrato
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Puerta canónica oficial para la lectura en tiempo real del contrato de suscripción (R5, R5.1, R8).
 * Su única fuente es farmacias/{id}/suscripciones. Cero duplicación de escuchas sobre el documento farmacia.
 */
class SuscripcionRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "SuscripcionRepository"
    }

    /**
     * Observa en tiempo real la suscripción activa de la farmacia en farmacias/{id}/suscripciones.
     */
    fun observarSuscripcion(clienteId: String): Flow<SuscripcionContrato> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(SuscripcionContrato(tieneDocumento = false))
            awaitClose {}
            return@callbackFlow
        }

        val ref = FarmadonPaths.suscripciones(db, clienteId)
        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando suscripciones: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            val docActivo = PermisoSede.elegirVigente(snapshot?.documents.orEmpty())

            if (docActivo != null) {
                trySend(SuscripcionContratoMapper.mapear(docActivo.data ?: emptyMap()))
            } else {
                trySend(
                    SuscripcionContrato(
                        planPermiteMultiSede = false,
                        fechaFinObj = null,
                        etiquetaEstado = "",
                        features = emptySet(),
                        tieneDocumento = false
                    )
                )
            }
        }

        awaitClose { listener.remove() }
    }
}
