package com.app.administradorfarmadon.configuracion.usuarios.datos

import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Manejador especializado en el ciclo de vida de los colaboradores:
 * suspensión, reactivación de acceso, baja sellada (U1) y registro dual de auditoría.
 */
class UsuarioEstadoHandler(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {

    companion object {
        /**
         * Frena suspender o reactivar sobre una ficha dada de baja.
         *
         * La puerta de acceso solo enciende o apaga el interruptor; una ficha
         * sellada se reactiva únicamente guardando desde Recontratar, que es
         * lo que quita el sello y vuelve a crear los candados. Sin este freno,
         * la cuenta quedaba mitad activa y mitad dada de baja.
         *
         * @param dadoDeBaja Sello de baja leído en el servidor.
         */
        fun exigirFichaActiva(dadoDeBaja: Boolean?) {
            if (dadoDeBaja == true) {
                throw IllegalArgumentException(
                    "Esta ficha está dada de baja. Guárdala desde Recontratar para reactivarla."
                )
            }
        }
    }

    suspend fun cambiarEstadoAcceso(
        clienteId: String,
        usuarioId: String,
        nuevoAcceso: Boolean,
        motivo: String
    ) {
        val actorUid = auth.currentUser?.uid ?: "anon"
        val actorEmail = auth.currentUser?.email ?: "admin@farmacia"

        if (usuarioId == actorUid && !nuevoAcceso) {
            throw IllegalArgumentException("Operación inválida: Un usuario no puede suspender su propia cuenta activa.")
        }

        db.runTransaction { tx ->
            val docSubRef = UsuariosPaths.usuariosSubcoleccion(db, clienteId).document(usuarioId)
            val docGlobalRef = UsuariosPaths.usuariosGlobal(db).document(usuarioId)

            val snap = tx.get(docSubRef)
            val snapGlobal = tx.get(docGlobalRef)
            // El dueño es intocable aunque una de las dos fichas falte o esté
            // vieja: se revisan tenant y global, no solo una.
            exigirNoEsDueno(snap)
            exigirNoEsDueno(snapGlobal)
            exigirFichaActiva(snap.getBoolean("dadoDeBaja"))
            val nombre = snap.getString("nombre") ?: "Colaborador"

            tx.update(docSubRef, ContratosUsuarioPadre.mapaCambioAccesoTenant(nuevoAcceso))
            tx.set(docGlobalRef, ContratosUsuarioPadre.mapaCambioAccesoGlobal(nuevoAcceso), SetOptions.merge())

            // Registro dual de auditoría canónica (R25)
            val auditGlobalRef = EcosistemaPaths.auditoriaClientes(db).document()
            val auditLocalRef = UsuariosPaths.auditoriaLocal(db, clienteId).document(auditGlobalRef.id)

            val payloadAudit = ContratosUsuarioPadre.mapaAuditoriaUsuario(
                actorUid = actorUid,
                actorEmail = actorEmail,
                tenantId = clienteId,
                usuarioId = usuarioId,
                usuarioNombre = nombre,
                accion = if (nuevoAcceso) "ACTIVACION_ACCESO" else "SUSPENSION_ACCESO",
                motivo = motivo
            )

            tx.set(auditGlobalRef, payloadAudit)
            tx.set(auditLocalRef, payloadAudit)
        }.await()
    }

    /**
     * Baja de colaborador (U1): NO borra documentos ni la identidad de acceso.
     * Sella la ficha (dadoDeBaja=true, acceso apagado) para que salga de la lista,
     * pierda la sesión en vivo y quede disponible para RECONTRATAR más adelante
     * editando el mismo registro. Fail-closed en login y arranque (acceso=false).
     *
     * Regla BRIXO (14/10): en la misma transacción se liberan los candados de
     * DNI y teléfono (quedan disponibles para reusar); el correo sigue atado a
     * la cuenta para poder recontratar. Si el sello falla, nada se libera.
     */
    suspend fun darDeBajaUsuario(
        clienteId: String,
        usuarioId: String,
        nombreUsuario: String,
        motivo: String
    ) {
        val actorUid = auth.currentUser?.uid ?: "anon"
        val actorEmail = auth.currentUser?.email ?: "admin@farmacia"

        if (usuarioId == actorUid) {
            throw IllegalArgumentException("Operación inválida: Un usuario no puede dar de baja su propia cuenta activa.")
        }

        db.runTransaction { tx ->
            val docSubRef = UsuariosPaths.usuariosSubcoleccion(db, clienteId).document(usuarioId)
            val docGlobalRef = UsuariosPaths.usuariosGlobal(db).document(usuarioId)

            val snap = tx.get(docSubRef)
            val snapGlobal = tx.get(docGlobalRef)
            // El dueño es intocable aunque una de las dos fichas falte o esté
            // vieja: se revisan tenant y global, no solo una.
            exigirNoEsDueno(snap)
            exigirNoEsDueno(snapGlobal)

            // Liberación de identificadores ANTES de escribir: DNI y teléfono
            // vuelven a estar disponibles. Firestore exige todas las lecturas
            // primero; el lote lee ambos candados y borra solo los que tiene
            // esta ficha. Si ya estaban libres o eran de otro, se informa sin
            // romper la baja.
            val llaveDni = snap.getString("dni")?.takeIf { it.isNotBlank() }?.let { UnicidadUsuarios.llaveDni(it) }
            val llaveTelefono = snap.getString("telefono")?.takeIf { it.isNotBlank() }?.let { UnicidadUsuarios.llaveTelefono(it) }
            val liberadas = UnicidadUsuarios.liberarLoteSiSonMios(
                tx, db, listOfNotNull(llaveDni, llaveTelefono), usuarioId
            )
            val dniLiberado = llaveDni != null && liberadas.contains(llaveDni)
            val telefonoLiberado = llaveTelefono != null && liberadas.contains(llaveTelefono)

            // Sellado de baja canónico bajo ContratosUsuarioPadre (Regla U1 / R25)
            tx.update(docSubRef, ContratosUsuarioPadre.mapaSelloBajaTenant())
            tx.set(docGlobalRef, ContratosUsuarioPadre.mapaSelloBajaGlobal(), SetOptions.merge())

            // Registro dual de auditoría canónica de baja (R25)
            val auditGlobalRef = EcosistemaPaths.auditoriaClientes(db).document()
            val auditLocalRef = UsuariosPaths.auditoriaLocal(db, clienteId).document(auditGlobalRef.id)

            val payloadAudit = ContratosUsuarioPadre.mapaAuditoriaUsuario(
                actorUid = actorUid,
                actorEmail = actorEmail,
                tenantId = clienteId,
                usuarioId = usuarioId,
                usuarioNombre = nombreUsuario,
                accion = "BAJA_USUARIO",
                motivo = motivo,
                candadosLiberados = listOfNotNull(
                    "dni".takeIf { dniLiberado },
                    "telefono".takeIf { telefonoLiberado }
                )
            )

            tx.set(auditGlobalRef, payloadAudit)
            tx.set(auditLocalRef, payloadAudit)
        }.await()
    }

    private fun exigirNoEsDueno(snapshot: DocumentSnapshot?) {
        if (snapshot == null || !snapshot.exists()) return
        val rol = snapshot.getString("rolNombre") ?: snapshot.getString("rol") ?: ""
        com.app.administradorfarmadon.compartido.logica.PuertaDueno.exigirNoEsDueno(
            esDueno = snapshot.getBoolean("esDueno") == true,
            rolNombre = rol
        )
    }
}
