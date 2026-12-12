package com.app.administradorfarmadon.compartido.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.PermisoSede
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
            // REGLA ÚNICA (F1): el tope contratado decide, no el nombre del plan.
            val snap = FarmadonPaths.suscripciones(db, farmaciaId).get().await()
            PermisoSede.permiteMultiSede(PermisoSede.elegirVigente(snap.documents)?.data)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Regla única y pura para saber si existen **otras sedes operativas** visibles en la app.
     * Exige DOS condiciones a la vez:
     * 1. Que el plan contratado permita más de una sede ([planPermiteMultiSede]).
     * 2. Que la farmacia tenga más de 1 sede activa ([cantidadSedesActivas] > 1).
     */
    fun hayOtrasSedesOperativas(
        planPermiteMultiSede: Boolean,
        cantidadSedesActivas: Int
    ): Boolean = planPermiteMultiSede && cantidadSedesActivas > 1

    /**
     * Cuenta las sucursales activas del negocio en Firestore.
     * Un documento sin campo `activa` explícito se considera activo por compatibilidad con altas previas.
     */
    suspend fun contarSedesActivas(
        db: FirebaseFirestore = FarmadonFirestore.db,
        farmaciaId: String = SessionManager.clienteIdGarantizado
    ): Int {
        if (farmaciaId.isBlank()) return 0
        return try {
            val snap = FarmadonPaths.sucursales(db, farmaciaId).get().await()
            snap.documents.count { it.getBoolean("activa") != false }
        } catch (_: Exception) {
            0
        }
    }

    /**
     * Versión suspendida de [hayOtrasSedesOperativas]: valida en servidor que el plan permita
     * multisede Y que existan al menos 2 sucursales activas en el negocio.
     */
    suspend fun hayOtrasSedesOperativas(
        db: FirebaseFirestore = FarmadonFirestore.db,
        farmaciaId: String = SessionManager.clienteIdGarantizado
    ): Boolean {
        if (!planPermiteMultiSede(db, farmaciaId)) return false
        return contarSedesActivas(db, farmaciaId) > 1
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

    /**
     * Como [puedeOperarMultisede], pero además exige que existan al menos 2 sedes activas
     * reales en el negocio para no mostrar selectores ni replicación entre sedes cuando solo hay 1.
     */
    suspend fun puedeOperarConVariasSedes(
        db: FirebaseFirestore = FarmadonFirestore.db,
        uid: String = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(),
        farmaciaId: String = SessionManager.clienteIdGarantizado
    ): Boolean {
        if (!puedeOperarMultisede(db, uid, farmaciaId)) return false
        return contarSedesActivas(db, farmaciaId) > 1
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
