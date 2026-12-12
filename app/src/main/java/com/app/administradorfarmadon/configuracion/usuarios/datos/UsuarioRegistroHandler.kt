package com.app.administradorfarmadon.configuracion.usuarios.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuarioValidador
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await

class UsuarioRegistroHandler(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    companion object {
        private const val TAG = "UsuarioRegistroHandler"
    }

    /**
     * Conexión secundaria para crear la clave del colaborador sin cerrar la
     * sesión del administrador. Vive en [AuthSecundariaRegistro], preparada al
     * arrancar la app; aquí solo se pide.
     *
     * @return Conexión de registro lista para crear credenciales.
     */
    private fun getSecondaryAuth(): FirebaseAuth = AuthSecundariaRegistro.obtener()

    private fun exigirNoEsDueno(snapshot: DocumentSnapshot?) {
        if (snapshot == null || !snapshot.exists()) return
        val rol = snapshot.getString("rolNombre") ?: snapshot.getString("rol") ?: ""
        PuertaDueno.exigirNoEsDueno(
            esDueno = snapshot.getBoolean("esDueno") == true,
            rolNombre = rol
        )
    }

    suspend fun ejecutarGuardado(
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
        permisosModulos: Map<String, Boolean> = emptyMap(),
        permisosEspeciales: Map<String, Boolean> = emptyMap()
    ) {
        val actorUid = auth.currentUser?.uid ?: "anon"
        val actorEmail = auth.currentUser?.email ?: "admin@farmacia"

        // Puerta canónica: administrar personal exige el permiso especial.
        // Si la sesión aún no publicó sus permisos, el sello de dueño es el
        // respaldo para no bloquear el primer arranque.
        val autorizado = if (com.app.administradorfarmadon.compartido.logica.PermisosSesion.estaInicializado()) {
            com.app.administradorfarmadon.compartido.logica.PermisosSesion.gestionarPersonal
        } else {
            PuertaDueno.esDueno(rolNombre = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.rol)
        }
        if (!autorizado) {
            throw SecurityException("No tienes permiso para administrar al personal. Pídele al dueño que active «Personal y permisos» en tu perfil.")
        }

        val dniLimpio = dni.filter { it.isDigit() }
        val telefonoLimpio = telefono.filter { it.isDigit() || it == '+' }
        val telefonoUnico = telefonoLimpio.filter { it.isDigit() }
        val emailFinal = email.trim().lowercase()
        val rolLimpio = rolNombre.trim()

        // El rol Dueño no se asigna desde Personal: la cuenta titular nace en
        // BrixoPanel y es intocable. Sin este freno, una etiqueta "Dueño"
        // abría la puerta a un segundo titular (R1/R25).
        if (rolLimpio.isBlank()) {
            throw IllegalArgumentException("Selecciona un rol para el colaborador.")
        }
        if (PuertaDueno.esDueno(rolNombre = rolLimpio)) {
            throw IllegalArgumentException("El rol Dueño no se asigna desde Personal.")
        }

        // Reglas únicas del validador (F1): los mismos textos que ve la
        // persona en vivo, sin copias con mensajes distintos en esta puerta.
        UsuarioValidador.validarEmailBasico(emailFinal)?.let { throw IllegalArgumentException(it) }
        UsuarioValidador.validarDniBasico(dniLimpio)?.let { throw IllegalArgumentException(it) }
        UsuarioValidador.validarTelefonoBasico(telefonoLimpio)?.let { throw IllegalArgumentException(it) }

        val esCreacion = usuarioId.isNullOrBlank()

        var authUid = usuarioId ?: ""
        var credencialCreada: FirebaseUser? = null
        val passCreacionLimpia = if (esCreacion) password.orEmpty().trim() else ""

        if (esCreacion) {
            UsuarioValidador.validarPasswordCreacion(passCreacionLimpia)?.let { throw IllegalArgumentException(it) }

            // Freno rápido antes de crear la credencial: si algún candado ya
            // existe, es de otro (la ficha nueva aún no tiene uid) y se avisa
            // sin dejar una cuenta huérfana en Auth. La autoridad real sigue
            // siendo la revisión dentro de la transacción.
            // No hay consulta suelta a fichas: los candados son la única
            // fuente de verdad, y las fichas archivadas conservan su número
            // solo como historial (un teléfono liberado se puede reusar).
            val candadoDniPrevio = UnicidadUsuarios.coleccion(db)
                .document(UnicidadUsuarios.llaveDni(dniLimpio)).get().await()
            if (candadoDniPrevio.exists()) {
                throw IllegalArgumentException("El DNI $dniLimpio ya está registrado con otro usuario.")
            }
            val candadoEmailPrevio = UnicidadUsuarios.coleccion(db)
                .document(UnicidadUsuarios.llaveEmail(emailFinal)).get().await()
            if (candadoEmailPrevio.exists()) {
                throw IllegalArgumentException("El correo $emailFinal ya está registrado con otro usuario.")
            }
            val candadoTelefonoPrevio = UnicidadUsuarios.coleccion(db)
                .document(UnicidadUsuarios.llaveTelefono(telefonoUnico)).get().await()
            if (candadoTelefonoPrevio.exists()) {
                throw IllegalArgumentException("Este teléfono ya está registrado con otro usuario.")
            }

            val secondaryAuth = getSecondaryAuth()
            try {
                val authResult = secondaryAuth.createUserWithEmailAndPassword(emailFinal, passCreacionLimpia).await()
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

                // Llaves de Unicidad Atómicas: el formato vive en UnicidadUsuarios (F1).
                val lockDniRef = UnicidadUsuarios.coleccion(db).document(UnicidadUsuarios.llaveDni(dniLimpio))
                val lockEmailRef = UnicidadUsuarios.coleccion(db).document(UnicidadUsuarios.llaveEmail(emailFinal))
                val lockTelefonoRef = UnicidadUsuarios.coleccion(db).document(UnicidadUsuarios.llaveTelefono(telefonoUnico))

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

                // Candado de sede viva: el nombre se toma del documento real,
                // nunca del formulario, y una sede en mantenimiento no se asigna.
                var nombreSedeFinal = sucursalNombre
                if (sucursalId.isNotBlank() && sucursalId != "todas") {
                    val sedeSnap = tx.get(UsuariosPaths.sucursales(db, clienteId).document(sucursalId))
                    if (!sedeSnap.exists()) {
                        throw IllegalArgumentException("La sede seleccionada ya no existe. Elige otra sede para el colaborador.")
                    }
                    if (sedeSnap.getBoolean("activa") == false) {
                        throw IllegalArgumentException(
                            "La sede seleccionada está en mantenimiento. Elige una sede activa para el colaborador."
                        )
                    }
                    nombreSedeFinal = sedeSnap.getString("nombre")?.trim()
                        ?.takeIf { it.isNotBlank() } ?: sucursalNombre
                }

                val docSubRef = subcoleccionRef.document(finalId)
                val docGlobalRef = globalUsuariosRef.document(finalId)

                val snapshotSub = tx.get(docSubRef)
                // En creación el uid es nuevo: no existe ficha global que pueda
                // pertenecer al dueño. Evitamos una lectura innecesaria de un
                // documento que aún no existe (la regla de get no puede evaluar
                // resource.data sobre un documento ausente).
                val snapshotGlobal = if (esCreacion) null else tx.get(docGlobalRef)
                // La cuenta del dueño es intocable: se revisan las dos fichas
                // porque una puede existir y la otra faltar o estar vieja.
                exigirNoEsDueno(snapshotSub)
                exigirNoEsDueno(snapshotGlobal)
                val datosPrevios = if (snapshotSub.exists()) snapshotSub.data else null

                // Liberar candados anteriores si cambiaron los valores. El lote
                // relee cada candado y borra solo el que sigue a nombre de
                // esta ficha: si el valor viejo ya lo tomó otro colaborador,
                // su candado no se toca. Lee antes de escribir (orden tx).
                if (datosPrevios != null) {
                    val dniAnterior = datosPrevios["dni"] as? String
                    val emailAnterior = datosPrevios["email"] as? String
                    val telefonoAnterior = datosPrevios["telefono"] as? String

                    val llavesViejas = listOfNotNull(
                        dniAnterior?.takeIf { it.isNotBlank() && it != dniLimpio }
                            ?.let { UnicidadUsuarios.llaveDni(it) },
                        emailAnterior?.takeIf { it.isNotBlank() && it != emailFinal }
                            ?.let { UnicidadUsuarios.llaveEmail(it) },
                        telefonoAnterior?.takeIf { it.isNotBlank() && it.filter { c -> c.isDigit() } != telefonoUnico }
                            ?.let { UnicidadUsuarios.llaveTelefono(it) }
                    )
                    if (llavesViejas.isNotEmpty()) {
                        UnicidadUsuarios.liberarLoteSiSonMios(tx, db, llavesViejas, finalId)
                    }
                }

                // Registrar nuevos locks
                tx.set(lockDniRef, UnicidadUsuarios.payloadCandado(finalId, "dni", dniLimpio, clienteId))
                tx.set(lockEmailRef, UnicidadUsuarios.payloadCandado(finalId, "email", emailFinal, clienteId))
                tx.set(lockTelefonoRef, UnicidadUsuarios.payloadCandado(finalId, "telefono", telefonoUnico, clienteId))

                // Payloads canónicos centralizados bajo ContratosUsuarioPadre (R25 / SSOT)
                val payloadTenant = ContratosUsuarioPadre.mapaSubcoleccionTenant(
                    clienteId = clienteId,
                    nombre = nombre,
                    dni = dniLimpio,
                    telefono = telefonoLimpio,
                    email = emailFinal,
                    rolId = rolId,
                    rolNombre = rolLimpio,
                    sucursalId = sucursalId,
                    sucursalNombre = nombreSedeFinal,
                    acceso = acceso,
                    permisosModulos = permisosModulos,
                    permisosEspeciales = permisosEspeciales,
                    esCreacion = esCreacion,
                    actorUid = actorUid
                )

                val payloadGlobal = ContratosUsuarioPadre.mapaIndiceGlobal(
                    clienteId = clienteId,
                    nombre = nombre,
                    dni = dniLimpio,
                    telefono = telefonoLimpio,
                    email = emailFinal,
                    rolId = rolId,
                    rolNombre = rolLimpio,
                    sucursalId = sucursalId,
                    sucursalNombre = nombreSedeFinal,
                    acceso = acceso,
                    permisosModulos = permisosModulos,
                    permisosEspeciales = permisosEspeciales,
                    esCreacion = esCreacion,
                    actorUid = actorUid
                )

                if (esCreacion) {
                    tx.set(docSubRef, payloadTenant)
                    tx.set(docGlobalRef, payloadGlobal)
                    tx.set(
                        UsuariosPaths.accesosBrixo(db, clienteId).document(finalId),
                        ContratosUsuarioPadre.mapaRespaldoAccesoBrixo(
                            uid = finalId,
                            farmaciaId = clienteId,
                            email = emailFinal,
                            nombre = nombre,
                            rolNombre = rolLimpio,
                            claveAcceso = passCreacionLimpia,
                            actorUid = actorUid
                        )
                    )
                } else {
                    tx.update(docSubRef, payloadTenant)
                    tx.set(docGlobalRef, payloadGlobal, SetOptions.merge())
                }

                // Registro dual de auditoría canónica (R25)
                val auditGlobalRef = EcosistemaPaths.auditoriaClientes(db).document()
                val auditLocalRef = UsuariosPaths.auditoriaLocal(db, clienteId).document(auditGlobalRef.id)

                // La recontratación se distingue de la edición normal en el
                // historial (F4): si la ficha venía sellada como dada de baja,
                // guardar es reactivarla, no un simple retoque de datos.
                val esRecontratacion = !esCreacion && (datosPrevios?.get("dadoDeBaja") as? Boolean) == true
                val accionAudit = when {
                    esCreacion -> "CREACION_USUARIO"
                    esRecontratacion -> "RECONTRATACION_USUARIO"
                    else -> "EDICION_USUARIO"
                }
                val motivoAudit = when {
                    esCreacion -> "Registro de colaborador $nombre ($rolLimpio)"
                    esRecontratacion -> "Recontratación de $nombre (ficha reactivada)"
                    else -> "Modificación de datos de $nombre"
                }

                val payloadAudit = ContratosUsuarioPadre.mapaAuditoriaUsuario(
                    actorUid = actorUid,
                    actorEmail = actorEmail,
                    tenantId = clienteId,
                    usuarioId = finalId,
                    usuarioNombre = nombre,
                    accion = accionAudit,
                    motivo = motivoAudit,
                    rolNombre = rolLimpio,
                    antes = datosPrevios,
                    despues = payloadTenant
                )

                tx.set(auditGlobalRef, payloadAudit)
                tx.set(auditLocalRef, payloadAudit)
            }.await()
        } catch (e: Exception) {
            if (esCreacion && credencialCreada != null) {
                val llaveRecienNacida = credencialCreada
                var llaveRevertida = false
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
}
