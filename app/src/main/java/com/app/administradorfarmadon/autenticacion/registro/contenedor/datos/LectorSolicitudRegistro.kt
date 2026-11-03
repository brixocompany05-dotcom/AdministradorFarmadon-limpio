package com.app.administradorfarmadon.autenticacion.registro.contenedor.datos

import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.autenticacion.listanegra.datos.esFallaConexion
import com.app.administradorfarmadon.compartido.PersistenceResilience
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/**
 * Lector del expediente de solicitud (R5: la lectura vive en datos/).
 *
 * Busca por id de documento (el RUC) y, si no está, por el campo "uid" (el
 * acceso desde el login). Cada lectura se reintenta sola ante cortes de red
 * momentáneos (R10): un parpadeo de conexión no debe verse como un error.
 * Solo un corte largo llega a la pantalla, y con su causa real.
 */
object LectorSolicitudRegistro {

    /**
     * Busca el expediente de solicitud de esta persona.
     *
     * @param db    base de datos de la central.
     * @param clave el RUC (id del documento) o el auth uid.
     * @return el expediente, o null si la central confirmó que no existe.
     * @throws Exception la causa real si la lectura no se pudo completar.
     */
    suspend fun buscarPorRucOUid(db: FirebaseFirestore, clave: String): DocumentSnapshot? {
        val porId = PersistenceResilience.conReintentos(isRecoverable = { esFallaConexion(it) }) {
            AuthPaths.solicitudes(db).document(clave).get(Source.SERVER).await()
        }
        if (porId.exists()) return porId

        return PersistenceResilience.conReintentos(isRecoverable = { esFallaConexion(it) }) {
            AuthPaths.solicitudes(db)
                .whereEqualTo("uid", clave)
                .limit(1)
                .get(Source.SERVER)
                .await()
                .documents
                .firstOrNull()
        }
    }
}
