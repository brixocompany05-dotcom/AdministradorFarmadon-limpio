package com.app.administradorfarmadon.autenticacion.registro.contenedor.datos

import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/**
 * Lectura puntual del plan contra el servidor (R8): vivo o muerto.
 *
 * Acotada al plan: el RUC y el correo ya se revisaron al entrar al paso.
 * Devuelve true si se puede elegir, false si murió (borrado, apagado o
 * inexistente). Cualquier otro fallo se lanza para que lo vea quien llama.
 */
object LectorPlanRegistro {

    /**
     * Única verdad de "¿este plan se puede ofrecer?" (F1): existe, sigue
     * publicado y no fue borrado. La usan el filtro previo, la transacción del
     * alta y la de la corrección, para que las tres digan lo mismo siempre.
     *
     * @param planDoc documento del plan tal como lo devolvió la central.
     * @return true si el plan está vivo y se puede elegir.
     */
    fun estaVivo(planDoc: DocumentSnapshot): Boolean {
        return planDoc.exists() &&
            planDoc.getBoolean("activo") != false &&
            planDoc.getBoolean("eliminado") != true
    }

    /**
     * Puntual contra el servidor (R8): ¿el plan sigue vivo?
     *
     * @param db     base de datos de la central.
     * @param planId identificador del plan elegido.
     * @return true si se puede elegir; false si ya no existe o fue apagado.
     */
    suspend fun planVivo(db: FirebaseFirestore, planId: String): Boolean {
        if (planId.isBlank()) return false
        val planDoc = EcosistemaPaths.planes(db)
            .document(planId)
            .get(Source.SERVER)
            .await()
        return estaVivo(planDoc)
    }
}
