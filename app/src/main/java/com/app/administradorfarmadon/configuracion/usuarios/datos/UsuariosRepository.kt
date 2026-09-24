package com.app.administradorfarmadon.configuracion.usuarios.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

import com.app.administradorfarmadon.modulos.domain.CatalogoHerramienta
import com.app.administradorfarmadon.modulos.domain.CatalogoHijo
import com.app.administradorfarmadon.modulos.domain.ModuloResuelto
import com.app.administradorfarmadon.modulos.domain.ModulosResueltos

private const val TAG = "UsuariosRepository"

class UsuariosRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun getSecondaryAuth(): FirebaseAuth {
        val app = try {
            FirebaseApp.getInstance("SecondaryAuthApp")
        } catch (e: Exception) {
            android.util.Log.w("FARMADON_AUTH", "SecondaryAuthApp no existe, usando default: ${e.message}", e)
            val defaultApp = FirebaseApp.getInstance()
            FirebaseApp.initializeApp(
                defaultApp.applicationContext,
                defaultApp.options,
                "SecondaryAuthApp"
            )
        }
        return FirebaseAuth.getInstance(app)
    }

    suspend fun obtenerClienteIdActual(): String {
        // Fuente de verdad: la sesión ya resolvió el tenant (clienteId) en el login
        // y lo guardó en SessionManager. Usarlo evita consultas frágiles que dejarían
        // la pantalla ciega ("No se pudo identificar la farmacia") si el doc global
        // no trae el campo. Solo si la sesión está vacía, se consulta Firestore.
        val sesionClienteId = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.clienteIdGarantizado
        if (sesionClienteId.isNotBlank()) return sesionClienteId

        val uid = auth.currentUser?.uid ?: return ""
        val userDoc = UsuariosPaths.usuariosGlobal(db).document(uid).get().await()
        return userDoc.getString("clienteId")
            ?: (userDoc.get("clienteIds") as? List<*>)?.firstOrNull()?.toString()
            ?: ""
    }

    fun observarUsuarios(clienteId: String, incluirDadasDeBaja: Boolean = false): Flow<List<UsuarioFarmacia>> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val subcoleccionRef = UsuariosPaths.usuariosSubcoleccion(db, clienteId)
        val listener = subcoleccionRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                // Verdad, no silencio: el error sube para que la pantalla lo informe
                // (no se muestra "Sin colaboradores" cuando hubo un fallo real de lectura).
                Log.e(TAG, "Error escuchando usuarios subcoleccion: ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }

            val items = snapshot?.documents?.mapNotNull { doc ->
                mapearUsuario(clienteId, doc, incluirDadasDeBaja)
            } ?: emptyList()

            trySend(items)
        }

        awaitClose { listener.remove() }
    }

    private fun mapearUsuario(
        clienteId: String,
        doc: com.google.firebase.firestore.DocumentSnapshot,
        incluirDadasDeBaja: Boolean
    ): UsuarioFarmacia? {
        return try {
            val rolNombre = doc.getString("rolNombre") ?: doc.getString("rol") ?: "Colaborador"
            val esDueno = com.app.administradorfarmadon.compartido.logica.PuertaDueno.esDueno(
                esDueno = doc.getBoolean("esDueno") == true,
                rolNombre = rolNombre
            )
            val dadoDeBaja = doc.getBoolean("dadoDeBaja") ?: false
            if (dadoDeBaja && !incluirDadasDeBaja) {
                return null
            }
            @Suppress("UNCHECKED_CAST")
            val permisosModulos = (doc.get("permisosModulos") as? Map<String, Boolean>) ?: emptyMap()
            UsuarioFarmacia(
                id = doc.id,
                clienteId = doc.getString("clienteId") ?: clienteId,
                nombre = doc.getString("nombre") ?: "",
                dni = doc.getString("dni") ?: "",
                telefono = doc.getString("telefono") ?: "",
                email = doc.getString("email") ?: "",
                rolId = doc.getString("rolId") ?: "",
                rolNombre = rolNombre,
                sucursalId = doc.getString("sucursalId") ?: "todas",
                sucursalNombre = doc.getString("sucursalNombre") ?: "Todas las Sedes",
                acceso = doc.getBoolean("acceso") ?: true,
                estado = doc.getString("estado") ?: if (doc.getBoolean("acceso") == false) "SUSPENDIDO" else "ACTIVO",
                dadoDeBaja = dadoDeBaja,
                esDueno = esDueno,
                fechaCreacion = doc.get("fechaCreacion"),
                actualizadoEn = doc.get("actualizadoEn"),
                permisosModulos = permisosModulos
            )
        } catch (e: Exception) {
            null
        }
    }

    fun observarRoles(): Flow<List<RolFarmacia>> = callbackFlow {
        val listener = EcosistemaPaths.rolesFarmacia(db)
            .orderBy("orden", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando roles de farmacia: ${error.message}")
                    trySend(obtenerRolesFallback())
                    return@addSnapshotListener
                }

                val roles = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val nombre = doc.getString("nombre") ?: ""
                        if (nombre.equals("Dueño", ignoreCase = true) || nombre.equals("Dueno", ignoreCase = true)) {
                            null
                        } else {
                            RolFarmacia(
                                id = doc.id,
                                nombre = nombre,
                                descripcion = doc.getString("descripcion") ?: "",
                                esSistema = doc.getBoolean("esSistema") ?: false,
                                orden = doc.getLong("orden")?.toInt() ?: 0
                            )
                        }
                    } catch (e: Exception) {
                        null
                    }
                } ?: emptyList()

                if (roles.isEmpty()) {
                    trySend(obtenerRolesFallback())
                } else {
                    trySend(roles)
                }
            }

        awaitClose { listener.remove() }
    }

    fun observarSucursales(clienteId: String): Flow<List<Sucursal>> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val listener = UsuariosPaths.sucursales(db, clienteId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // Verdad, no silencio: el error sube para que la pantalla lo informe.
                    Log.e(TAG, "Error escuchando sucursales para usuarios: ${error.message}", error)
                    close(error)
                    return@addSnapshotListener
                }

                val lista = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        Sucursal(
                            id = doc.id,
                            nombre = doc.getString("nombre") ?: "Sede",
                            direccion = doc.getString("direccion") ?: "",
                            telefono = doc.getString("telefono") ?: "",
                            esPrincipal = doc.getBoolean("esPrincipal") ?: false,
                            activa = doc.getBoolean("activa") ?: true,
                            codigoInterno = doc.getString("codigoInterno") ?: ""
                        )
                    } catch (e: Exception) {
                        null
                    }
                } ?: emptyList()

                trySend(lista)
            }

        awaitClose { listener.remove() }
    }

    /**
     * Puerta multi-sede del plan (R1): la misma fórmula que el sidebar
     * (maxSucursales > 1). Si el plan es 1 sede, "Todas las Sedes" no existe
     * como camino: ni se ofrece ni se guarda.
     */
    fun observarPlanMultiSede(clienteId: String): Flow<Boolean> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(false)
            awaitClose {}
            return@callbackFlow
        }
        val subRef = UsuariosPaths.farmacia(db, clienteId).collection("suscripciones").limit(1)
        val listener = subRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando plan multi-sede: ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }
            val doc = snapshot?.documents?.firstOrNull()
            val maxVal = doc?.getLong("maxSucursalesAlContratar")
                ?: doc?.getLong("maxSucursales")
                ?: doc?.getLong("max_sucursales")
                ?: 1L
            trySend(maxVal > 1L)
        }
        awaitClose { listener.remove() }
    }

    suspend fun guardarUsuario(
        clienteId: String,
        usuarioId: String?,
        nombre: String,
        dni: String,
        telefono: String,
        email: String,
        password: String?,
        rolId: String,
        rolNombre: String,
        sucursalId: String,
        sucursalNombre: String,
        acceso: Boolean,
        permisosModulos: Map<String, Boolean> = emptyMap()
    ) {
        val actorUid = auth.currentUser?.uid ?: "anon"
        val actorEmail = auth.currentUser?.email ?: "admin@farmacia"

        val dniLimpio = dni.filter { it.isDigit() }
        val telefonoLimpio = telefono.filter { it.isDigit() || it == '+' }
        val telefonoUnico = telefonoLimpio.filter { it.isDigit() }
        val emailFinal = email.trim().lowercase()
        
        if (emailFinal.isBlank()) {
            throw IllegalArgumentException("El correo electrónico es obligatorio para el registro y recuperación de acceso.")
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(emailFinal).matches()) {
            throw IllegalArgumentException("El formato del correo electrónico '$emailFinal' no es válido.")
        }
        if (dniLimpio.length < 6) {
            throw IllegalArgumentException("El DNI debe tener al menos 6 dígitos.")
        }
        if (telefonoUnico.isBlank()) {
            throw IllegalArgumentException("El teléfono móvil es obligatorio para el registro del colaborador.")
        }

        val finalIdCheck = usuarioId ?: ""
        val existingTelefono = UsuariosPaths.usuariosGlobal(db)
            .whereEqualTo("telefono", telefonoUnico)
            .get()
            .await()
        if (!existingTelefono.isEmpty && existingTelefono.documents.any { it.id != finalIdCheck }) {
            throw IllegalArgumentException("Este teléfono ya está registrado con otro usuario en el sistema.")
        }

        val esCreacion = usuarioId.isNullOrBlank()

        var authUid = usuarioId ?: ""
        var credencialCreada: com.google.firebase.auth.FirebaseUser? = null

        if (esCreacion) {
            if (password.isNullOrBlank()) {
                throw IllegalArgumentException("La contraseña de acceso es requerida para registrar al colaborador.")
            }
            if (password.trim().length < 6) {
                throw IllegalArgumentException("La contraseña debe tener al menos 6 caracteres.")
            }

            val secondaryAuth = getSecondaryAuth()
            try {
                val authResult = secondaryAuth.createUserWithEmailAndPassword(emailFinal, password.trim()).await()
                credencialCreada = authResult.user
                authUid = credencialCreada?.uid ?: throw IllegalStateException("No se pudo generar las credenciales de acceso.")
            } catch (e: Exception) {
                Log.e(TAG, "Error en Firebase Auth para colaborador: ${e.message}", e)
                val msg = if (e.message?.contains("email address is already in use", ignoreCase = true) == true) {
                    "El correo $emailFinal ya se encuentra registrado con otro usuario en el sistema."
                } else {
                    e.message ?: "Error al registrar credenciales de acceso."
                }
                throw Exception(msg)
            }
        }

        val finalId = authUid

        try {
        db.runTransaction { tx ->
            val subcoleccionRef = UsuariosPaths.usuariosSubcoleccion(db, clienteId)
            val globalUsuariosRef = UsuariosPaths.usuariosGlobal(db)
            
            // Llaves de Unicidad Atómicas (Lock System)
            val lockDniRef = db.collection("compartido").document("ecosistema").collection("unicidad_usuarios").document("dni_$dniLimpio")
            val lockEmailRef = db.collection("compartido").document("ecosistema").collection("unicidad_usuarios").document("email_$emailFinal")
            val lockTelefonoRef = db.collection("compartido").document("ecosistema").collection("unicidad_usuarios").document("telefono_$telefonoUnico")
             
            val snapDni = tx.get(lockDniRef)
            val snapEmail = tx.get(lockEmailRef)
            val snapTelefono = tx.get(lockTelefonoRef)
             
            if (snapDni.exists() && snapDni.getString("uid") != finalId) {
                throw IllegalArgumentException("El DNI $dniLimpio ya está registrado con otro usuario.")
            }
            if (snapEmail.exists() && snapEmail.getString("uid") != finalId) {
                throw IllegalArgumentException("El correo $emailFinal ya está registrado con otro usuario.")
            }
            if (snapTelefono.exists() && snapTelefono.getString("uid") != finalId) {
                throw IllegalArgumentException("Este teléfono ya está registrado con otro usuario.")
            }

            // Candado de sede viva: nadie nace ni se edita apuntando a una sede que no
            // existe. Así jamás queda un colaborador mal ubicado tras una eliminación.
            if (sucursalId.isNotBlank() && sucursalId != "todas") {
                val sedeSnap = tx.get(UsuariosPaths.sucursales(db, clienteId).document(sucursalId))
                if (!sedeSnap.exists()) {
                    throw IllegalArgumentException("La sede seleccionada ya no existe. Elige otra sede para el colaborador.")
                }
            }

            val docSubRef = subcoleccionRef.document(finalId)
            val docGlobalRef = globalUsuariosRef.document(finalId)

            val snapshotSub = tx.get(docSubRef)
            exigirNoEsDueno(snapshotSub)
            val datosPrevios = if (snapshotSub.exists()) snapshotSub.data else null

            // Liberar locks anteriores si cambiaron los valores
            if (datosPrevios != null) {
                val dniAnterior = datosPrevios["dni"] as? String
                val emailAnterior = datosPrevios["email"] as? String
                val telefonoAnterior = datosPrevios["telefono"] as? String
                 
                if (dniAnterior != null && dniAnterior != dniLimpio) {
                    tx.delete(db.collection("compartido").document("ecosistema").collection("unicidad_usuarios").document("dni_$dniAnterior"))
                }
                if (emailAnterior != null && emailAnterior != emailFinal) {
                    tx.delete(db.collection("compartido").document("ecosistema").collection("unicidad_usuarios").document("email_$emailAnterior"))
                }
                if (telefonoAnterior != null && telefonoAnterior.filter { it.isDigit() } != telefonoUnico) {
                    tx.delete(db.collection("compartido").document("ecosistema").collection("unicidad_usuarios").document("telefono_${telefonoAnterior.filter { it.isDigit() }}"))
                }
            }
 
            // Registrar nuevos locks
            tx.set(lockDniRef, mapOf("uid" to finalId, "tipo" to "dni", "valor" to dniLimpio, "clienteId" to clienteId))
            tx.set(lockEmailRef, mapOf("uid" to finalId, "tipo" to "email", "valor" to emailFinal, "clienteId" to clienteId))
            tx.set(lockTelefonoRef, mapOf("uid" to finalId, "tipo" to "telefono", "valor" to telefonoUnico, "clienteId" to clienteId))

            // Payload para la subcolección del tenant
            val payloadTenant = mutableMapOf<String, Any>(
                "clienteId" to clienteId,
                "farmaciaId" to clienteId,
                "nombre" to nombre.trim(),
                "dni" to dniLimpio,
                "telefono" to telefonoLimpio,
                "email" to emailFinal,
                "rolId" to rolId,
                "rolNombre" to rolNombre,
                "sucursalId" to sucursalId,
                "sucursalNombre" to sucursalNombre,
                "acceso" to acceso,
                "estado" to if (acceso) "ACTIVO" else "SUSPENDIDO",
                "dadoDeBaja" to false,
                "actualizadoEn" to FieldValue.serverTimestamp(),
                "permisosModulos" to permisosModulos
            )

            // Payload para el índice global de autenticación
            val payloadGlobal = mutableMapOf<String, Any>(
                "clienteId" to clienteId,
                "nombre" to nombre.trim(),
                "dni" to dniLimpio,
                "telefono" to telefonoLimpio,
                "email" to emailFinal,
                "rol" to rolNombre,
                "rolId" to rolId,
                "sucursalId" to sucursalId,
                "sucursalNombre" to sucursalNombre,
                "acceso" to acceso,
                "estado" to if (acceso) "ACTIVO" else "SUSPENDIDO",
                "dadoDeBaja" to false,
                "updatedAt" to FieldValue.serverTimestamp(),
                "permisosModulos" to permisosModulos
            )

            if (esCreacion) {
                payloadTenant["fechaCreacion"] = FieldValue.serverTimestamp()
                payloadTenant["creadoPor"] = actorUid
                payloadGlobal["createdAt"] = FieldValue.serverTimestamp()
                payloadGlobal["creadoPor"] = actorUid

                tx.set(docSubRef, payloadTenant)
                tx.set(docGlobalRef, payloadGlobal)
            } else {
                tx.update(docSubRef, payloadTenant)
                tx.set(docGlobalRef, payloadGlobal, com.google.firebase.firestore.SetOptions.merge())
            }

            // Registro dual de auditoría
            val auditGlobalRef = EcosistemaPaths.auditoriaClientes(db).document()
            val auditLocalRef = UsuariosPaths.auditoriaLocal(db, clienteId).document(auditGlobalRef.id)

            val accionAudit = if (esCreacion) "CREACION_USUARIO" else "EDICION_USUARIO"
            val motivoAudit = if (esCreacion) {
                "Registro de colaborador $nombre ($rolNombre)"
            } else {
                "Modificación de datos de $nombre"
            }

            val payloadAudit = mapOf(
                "seccion" to "personal_usuarios",
                "actorUid" to actorUid,
                "actorEmail" to actorEmail,
                "actorRol" to "ADMINISTRADOR",
                "actorType" to "HUMAN",
                "tenantId" to clienteId,
                "entidad" to "usuario_farmacia",
                "entidadId" to finalId,
                "usuarioNombre" to nombre,
                "rolNombre" to rolNombre,
                "accion" to accionAudit,
                "motivo" to motivoAudit,
                "antes" to (datosPrevios ?: emptyMap<String, Any>()),
                "despues" to payloadTenant,
                "timestamp" to FieldValue.serverTimestamp()
            )

            tx.set(auditGlobalRef, payloadAudit)
            tx.set(auditLocalRef, payloadAudit)
        }.await()
        } catch (e: Exception) {
            // U2 · Rollback atómico del alta de personal (espejo del fix H2):
            // si la ficha no pudo guardarse, la llave recién nacida se destruye
            // para no atrapar el correo del candidato para siempre (Regla R3).
            if (esCreacion && credencialCreada != null) {
                val llaveRecienNacida = credencialCreada
                var llaveRevertida = false
                // Reintentos acotados: Firebase decide la conectividad (R11). No se abandona
                // la llave a la primera falla de red: todo-o-nada también en el rollback.
                repeat(3) { intento ->
                    if (!llaveRevertida) {
                        try {
                            llaveRecienNacida.delete().await()
                            llaveRevertida = true
                            Log.w(TAG, "U2 Rollback de acceso aplicado para $emailFinal tras fallo de guardado")
                        } catch (delEx: Exception) {
                            Log.e(TAG, "U2: intento ${intento + 1} de revertir la llave de $emailFinal falló", delEx)
                            if (intento < 2) delay(1200)
                        }
                    }
                }
                if (!llaveRevertida) {
                    // Verdad completa (R9): la ficha NO se guardó y el acceso NO pudo
                    // cancelarse. Se informa tal cual, con el siguiente paso concreto.
                    Log.e(TAG, "CRÍTICO U2: llave de $emailFinal quedó huérfana tras 3 intentos.")
                    throw IllegalStateException(
                        "La ficha no se pudo guardar y el acceso de $emailFinal no se pudo cancelar automáticamente. " +
                            "Nada quedó guardado en la farmacia, pero el correo queda reservado: " +
                            "reintenta en unos minutos; si vuelve a pasar, contacta a soporte BRIXO."
                    )
                }
            }
            throw e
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
            exigirNoEsDueno(snap)
            val nombre = snap.getString("nombre") ?: "Colaborador"
            val estadoStr = if (nuevoAcceso) "ACTIVO" else "SUSPENDIDO"

            tx.update(docSubRef, mapOf(
                "acceso" to nuevoAcceso,
                "estado" to estadoStr,
                "actualizadoEn" to FieldValue.serverTimestamp()
            ))

            tx.set(docGlobalRef, mapOf(
                "acceso" to nuevoAcceso,
                "estado" to estadoStr,
                "updatedAt" to FieldValue.serverTimestamp()
            ), com.google.firebase.firestore.SetOptions.merge())

            // Auditoría
            val auditGlobalRef = EcosistemaPaths.auditoriaClientes(db).document()
            val auditLocalRef = UsuariosPaths.auditoriaLocal(db, clienteId).document(auditGlobalRef.id)

            val payloadAudit = mapOf(
                "seccion" to "personal_usuarios",
                "actorUid" to actorUid,
                "actorEmail" to actorEmail,
                "actorRol" to "ADMINISTRADOR",
                "actorType" to "HUMAN",
                "tenantId" to clienteId,
                "entidad" to "usuario_farmacia",
                "entidadId" to usuarioId,
                "usuarioNombre" to nombre,
                "accion" to if (nuevoAcceso) "ACTIVACION_ACCESO" else "SUSPENSION_ACCESO",
                "motivo" to motivo,
                "timestamp" to FieldValue.serverTimestamp()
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
            exigirNoEsDueno(snap)

            val sello = mapOf(
                "dadoDeBaja" to true,
                "acceso" to false,
                "estado" to "DADO_DE_BAJA"
            )

            tx.update(docSubRef, sello + mapOf("actualizadoEn" to FieldValue.serverTimestamp()))
            tx.set(docGlobalRef, sello + mapOf("updatedAt" to FieldValue.serverTimestamp()), com.google.firebase.firestore.SetOptions.merge())

            // Registro dual de auditoría de baja
            val auditGlobalRef = EcosistemaPaths.auditoriaClientes(db).document()
            val auditLocalRef = UsuariosPaths.auditoriaLocal(db, clienteId).document(auditGlobalRef.id)

            val payloadAudit = mapOf(
                "seccion" to "personal_usuarios",
                "actorUid" to actorUid,
                "actorEmail" to actorEmail,
                "actorRol" to "ADMINISTRADOR",
                "actorType" to "HUMAN",
                "tenantId" to clienteId,
                "entidad" to "usuario_farmacia",
                "entidadId" to usuarioId,
                "usuarioNombre" to nombreUsuario,
                "accion" to "BAJA_USUARIO",
                "motivo" to motivo,
                "timestamp" to FieldValue.serverTimestamp()
            )

            tx.set(auditGlobalRef, payloadAudit)
            tx.set(auditLocalRef, payloadAudit)
        }.await()
    }

    suspend fun enviarRestablecimientoPassword(email: String) {
        val emailLimpio = email.trim().lowercase()
        if (emailLimpio.isBlank()) throw IllegalArgumentException("El colaborador no tiene un correo electrónico configurado.")
        auth.sendPasswordResetEmail(emailLimpio).await()
    }

    /**
     * Cuenta titular de la farmacia: intocable por diseño. Se reconoce por el
     * sello `esDueno` (lo crea la aprobación de BRIXO) o por el rol Dueño de
     * fichas antiguas. Ningún camino de edición puede tocarla.
     */
    private fun exigirNoEsDueno(snapshot: DocumentSnapshot?) {
        if (snapshot == null || !snapshot.exists()) return
        val rol = snapshot.getString("rolNombre") ?: snapshot.getString("rol") ?: ""
        if (com.app.administradorfarmadon.compartido.logica.PuertaDueno.esDueno(
                esDueno = snapshot.getBoolean("esDueno") == true,
                rolNombre = rol
            )
        ) {
            throw IllegalArgumentException(
                "La cuenta del dueño es intocable: no se puede editar, suspender ni dar de baja."
            )
        }
    }

    private fun obtenerRolesFallback(): List<RolFarmacia> {
        return listOf(
            RolFarmacia(id = "cajero", nombre = "Cajero", descripcion = "Atención al cliente y facturación en caja", esSistema = true, orden = 1),
            RolFarmacia(id = "farmaceutico", nombre = "Farmacéutico", descripcion = "Dispensación de medicamentos y gestión técnica", esSistema = true, orden = 2),
            RolFarmacia(id = "administrador", nombre = "Administrador", descripcion = "Control de inventario, compras y personal", esSistema = true, orden = 3),
            RolFarmacia(id = "supervisor", nombre = "Supervisor", descripcion = "Jefe de turno: opera ventas completo y autoriza operaciones", esSistema = true, orden = 4)
        )
    }

    fun obtenerUsuarioActualUid(): String = auth.currentUser?.uid ?: ""

    /**
     * Escucha en vivo el catálogo global de herramientas, la suscripción contratada
     * y los featureOverrides de la farmacia para resolver la lista de módulos permitidos (R8/R6).
     * Administra el ciclo de vida de los listeners de Firestore en la capa de datos.
     */
    fun observarHerramientasDelPlan(clienteId: String): Flow<HerramientasPlanResueltas> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(HerramientasPlanResueltas())
            awaitClose {}
            return@callbackFlow
        }

        var catalogoHerramientas: List<CatalogoHerramienta> = emptyList()
        var featuresPlanHerramientas: Set<String> = emptySet()
        var overridesClienteHerramientas: Map<String, Boolean> = emptyMap()
        var planNombreCache: String = ""

        fun resolverYEnviar() {
            val resueltos = if (catalogoHerramientas.isNotEmpty() && featuresPlanHerramientas.isNotEmpty()) {
                ModulosResueltos.resolver(catalogoHerramientas, featuresPlanHerramientas, overridesClienteHerramientas)
            } else emptyList()
            trySend(
                HerramientasPlanResueltas(
                    herramientas = resueltos,
                    planNombre = planNombreCache,
                    error = false
                )
            )
        }

        val listeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()

        try {
            listeners += EcosistemaPaths.herramientasPlan(db).whereEqualTo("estado", "activo").addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando catalogo de herramientas: ${error.message}", error)
                    trySend(HerramientasPlanResueltas(error = true))
                    return@addSnapshotListener
                }
                catalogoHerramientas = snap?.documents?.mapNotNull { doc ->
                    val nombre = doc.getString("nombre") ?: return@mapNotNull null
                    if (nombre.isBlank()) return@mapNotNull null
                    @Suppress("UNCHECKED_CAST")
                    val hijos = (doc.get("hijos") as? List<Map<String, Any?>>)?.mapNotNull { h ->
                        CatalogoHijo(
                            clave = h["clave"] as? String ?: "",
                            nombre = h["nombre"] as? String ?: "",
                            activo = (h["activo"] as? Boolean) ?: true
                        )
                    } ?: emptyList()
                    CatalogoHerramienta(
                        id = doc.id,
                        modulo = doc.getString("modulo") ?: doc.id,
                        nombre = nombre,
                        categoria = doc.getString("categoria") ?: "OTROS",
                        orden = doc.getDouble("orden")?.toInt() ?: 0,
                        icono = doc.getString("icono") ?: "",
                        estado = doc.getString("estado") ?: "activo",
                        hijos = hijos
                    )
                } ?: emptyList()
                resolverYEnviar()
            }

            val susRef = db.collection("farmaciapp").document("app").collection("farmacias").document(clienteId).collection("suscripciones").limit(1)
            listeners += susRef.addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando suscripcion del plan: ${error.message}", error)
                    trySend(HerramientasPlanResueltas(error = true))
                    return@addSnapshotListener
                }
                val doc = snap?.documents?.firstOrNull()
                @Suppress("UNCHECKED_CAST")
                featuresPlanHerramientas = (doc?.get("planHerramientasContratadas") as? List<String>)?.toSet() ?: emptySet()
                planNombreCache = doc?.getString("planNombre") ?: planNombreCache
                resolverYEnviar()
            }

            val farmRef = db.collection("farmaciapp").document("app").collection("farmacias").document(clienteId)
            listeners += farmRef.addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando overrides de la farmacia: ${error.message}", error)
                    trySend(HerramientasPlanResueltas(error = true))
                    return@addSnapshotListener
                }
                @Suppress("UNCHECKED_CAST")
                overridesClienteHerramientas = (snap?.get("featureOverrides") as? Map<String, Boolean>) ?: emptyMap()
                if (planNombreCache.isBlank()) {
                    planNombreCache = snap?.getString("planNombre") ?: snap?.getString("plan") ?: planNombreCache
                }
                resolverYEnviar()
            }
        } catch (e: Exception) {
            Log.e(TAG, "No se pudieron abrir las escuchas del plan: ${e.message}", e)
            trySend(HerramientasPlanResueltas(error = true))
        }

        awaitClose {
            listeners.forEach { it.remove() }
        }
    }
}

/**
 * Resultado de la resolución reactiva de herramientas del plan para la farmacia.
 */
data class HerramientasPlanResueltas(
    val herramientas: List<ModuloResuelto> = emptyList(),
    val planNombre: String = "",
    val error: Boolean = false
)
