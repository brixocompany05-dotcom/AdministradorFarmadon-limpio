package com.app.administradorfarmadon.autenticacion.login.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.autenticacion.listanegra.datos.esFallaConexion
import com.app.administradorfarmadon.compartido.PersistenceResilience
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/**
 * Sincronizador de perfil canónico del Dueño (R25: Modelo Padre-Hijos y Cero Huérfanos en Firebase).
 *
 * Cumplimiento de Principios Arquitectónicos:
 * - **R25 (Cero Huérfanos entre Ramas):** Cuando el dueño ingresa, garantiza que su ficha en la colección global
 *   `usuarios_farmacia` y su documento en la subcolección de tenant `farmacias/{clienteId}/usuarios` se mantengan
 *   estrictamente sincronizados en nombre, rol ("Dueño") e identidad fiscal (RUC/DNI), sin desajustes ni registros huérfanos.
 * - **R21 (Ingreso Verificado):** No inventa roles ni asume valores por defecto: si no es dueño, respeta los datos
 *   verificados leídos del servidor.
 *
 * @param firestore Instancia de [FirebaseFirestore] para escrituras resilientes.
 */
class SincronizadorPerfilDueno(
    private val firestore: FirebaseFirestore
) {

    private val TAG = "SincronizadorPerfilDueno"

    data class PerfilResuelto(
        val nombre: String,
        val rol: String
    )

    suspend fun resolverPerfil(
        uid: String,
        clienteId: String,
        userDoc: DocumentSnapshot,
        farmaciaDoc: DocumentSnapshot,
        emailSesion: String,
        nombreActual: String,
        rolActual: String
    ): PerfilResuelto {
        var nombre = nombreActual
        var rol = rolActual

        val rolId = userDoc.getString("rolId")?.trim().orEmpty()
        if (rolId.isNotBlank()) return PerfilResuelto(nombre, rol)

        val duenoFarmacia = farmaciaDoc.getString("dueno")?.trim().orEmpty()
        val rucFarmacia = farmaciaDoc.getString("ruc")?.trim().orEmpty()
        val telefonoFarmacia = farmaciaDoc.getString("telefono")?.trim().orEmpty()
        val nombrePerfil = userDoc.getString("nombre")?.trim().orEmpty()
        val dniPerfil = userDoc.getString("dni")?.trim().orEmpty()

        var esDuenoReal = userDoc.getBoolean("esDueno") == true
        if (!esDuenoReal) {
            val duenoUidDoc = farmaciaDoc.getString("duenoUid")?.trim().orEmpty()
            esDuenoReal = duenoUidDoc.isNotBlank() && duenoUidDoc == uid
        }
        if (!esDuenoReal && emailSesion.isNotBlank() && clienteId.isNotBlank()) {
            try {
                // Identidad del dueño contra el servidor (con reintentos de red):
                // una copia vieja no puede dejar de reconocerlo.
                val emailCliente = PersistenceResilience.conReintentos(isRecoverable = { esFallaConexion(it) }) {
                    AuthPaths.clientes(firestore).document(clienteId).get(Source.SERVER).await()
                }.getString("email")?.trim().orEmpty()
                esDuenoReal = emailCliente.isNotBlank() && emailCliente.equals(emailSesion, ignoreCase = true)
            } catch (e: Exception) {
                Log.w(TAG, "[LOGIN] No se pudo verificar la identidad del dueño: ${e.message}")
            }
        }

        if (esDuenoReal && duenoFarmacia.isNotBlank()) {
            nombre = duenoFarmacia
            rol = "Dueño"

            val cambios = mutableMapOf<String, Any>()
            if (nombrePerfil != duenoFarmacia) cambios["nombre"] = duenoFarmacia
            if (!"Dueño".equals(userDoc.getString("rol"), ignoreCase = true)) cambios["rol"] = "Dueño"
            if (rucFarmacia.isNotBlank() && dniPerfil != rucFarmacia) cambios["dni"] = rucFarmacia
            if (userDoc.getBoolean("esDueno") != true) cambios["esDueno"] = true
            if (cambios.isNotEmpty()) {
                try {
                    PersistenceResilience.conReintentos(isRecoverable = { esFallaConexion(it) }) {
                        AuthPaths.usuariosFarmacia(firestore).document(uid).update(cambios).await()
                    }
                    Log.i(TAG, "[LOGIN] Perfil de dueño sincronizado desde farmacias/$clienteId")
                } catch (e: Exception) {
                    Log.w(TAG, "[LOGIN] No se pudo sincronizar el perfil del dueño: ${e.message}")
                }
            }

            try {
                val usuarioTenantRef = FarmadonPaths.usuarios(firestore, clienteId).document(uid)
                // Existencia y escritura contra el servidor: una copia vieja del
                // teléfono no puede decir "no existe" y pisar datos del panel.
                val tenantDoc = PersistenceResilience.conReintentos(isRecoverable = { esFallaConexion(it) }) {
                    usuarioTenantRef.get(Source.SERVER).await()
                }
                if (!tenantDoc.exists()) {
                    // merge(): se escriben solo los datos propios de esta ficha;
                    // jamás se borran campos que BrixoPanel administra.
                    usuarioTenantRef.set(mapOf(
                        "clienteId" to clienteId,
                        "farmaciaId" to clienteId,
                        "nombre" to duenoFarmacia,
                        "dni" to rucFarmacia,
                        "telefono" to telefonoFarmacia,
                        "email" to emailSesion,
                        "rolId" to "",
                        "rolNombre" to "Dueño",
                        "sucursalId" to "todas",
                        "sucursalNombre" to "Todas las Sedes",
                        "acceso" to true,
                        "estado" to "ACTIVO",
                        "dadoDeBaja" to false,
                        "esDueno" to true,
                        "permisosModulos" to emptyMap<String, Boolean>(),
                        "fechaCreacion" to FieldValue.serverTimestamp(),
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    ), SetOptions.merge()).await()
                } else if (tenantDoc.getString("nombre")?.trim() != duenoFarmacia || tenantDoc.getBoolean("esDueno") != true) {
                    PersistenceResilience.conReintentos(isRecoverable = { esFallaConexion(it) }) {
                        usuarioTenantRef.update(mapOf(
                            "nombre" to duenoFarmacia,
                            "esDueno" to true,
                            "actualizadoEn" to FieldValue.serverTimestamp()
                        )).await()
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "[LOGIN] No se pudo registrar al dueño como usuario del tenant: ${e.message}")
            }
        }

        return PerfilResuelto(nombre, rol)
    }
}
