package com.app.administradorfarmadon.compartido.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Puerta "todas las sedes" (R1): UNA sola verdad para toda la app.
 *
 * La fija vive en el servidor (ficha + suscripción), nunca en memoria local:
 * dueño pasa directo; colaborador necesita sucursalId=="todas" Y plan con
 * maxSucursales>1. Sin prueba, cada pantalla opera solo su sede: el camino a
 * otra sede ni se ofrece (imposibilidad, no mensaje de error).
 */
object PuertaMultisede {

    suspend fun planPermiteMultiSede(
        db: FirebaseFirestore = FarmadonFirestore.db,
        farmaciaId: String = SessionManager.clienteIdGarantizado
    ): Boolean {
        if (farmaciaId.isBlank()) return false
        return try {
            val snap = FarmadonPaths.suscripciones(db, farmaciaId).limit(1).get().await()
            val doc = snap.documents.firstOrNull() ?: return false
            val maxVal = doc.getLong("maxSucursalesAlContratar")
                ?: doc.getLong("maxSucursales")
                ?: doc.getLong("max_sucursales")
                ?: 1L
            maxVal > 1L
        } catch (_: Exception) {
            false
        }
    }

    /**
     * ¿Puede esta sesión ver/operar más allá de su sede?
     * Fail-closed: cualquier duda (sin ficha, sin red, sin plan) = solo su sede.
     */
    suspend fun puedeOperarMultisede(
        db: FirebaseFirestore = FarmadonFirestore.db,
        uid: String = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(),
        farmaciaId: String = SessionManager.clienteIdGarantizado
    ): Boolean {
        if (uid.isBlank() || farmaciaId.isBlank()) return false
        if (uid == farmaciaId) return planPermiteMultiSede(db, farmaciaId)
        return try {
            val ficha = FarmadonPaths.usuarios(db, farmaciaId).document(uid).get().await()
            if (!ficha.exists()) return false
            if (ficha.getString("sucursalId") != "todas") return false
            planPermiteMultiSede(db, farmaciaId)
        } catch (_: Exception) {
            false
        }
    }

    /** Sede propia según ficha viva (vacío = sin prueba, fail-closed). */
    suspend fun sedePropia(
        db: FirebaseFirestore = FarmadonFirestore.db,
        uid: String = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(),
        farmaciaId: String = SessionManager.clienteIdGarantizado
    ): String {
        if (uid.isBlank() || farmaciaId.isBlank()) return ""
        if (uid == farmaciaId) return SessionManager.sucursalIdEfectiva
        return try {
            val ficha = FarmadonPaths.usuarios(db, farmaciaId).document(uid).get().await()
            ficha.getString("sucursalId").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}
