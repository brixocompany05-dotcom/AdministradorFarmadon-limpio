package com.app.administradorfarmadon.configuracion.usuarios.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import android.util.Log
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.logica.PermisoSede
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
    private val registroHandler = UsuarioRegistroHandler(db, auth)
    private val estadoHandler = UsuarioEstadoHandler(db, auth)
    private val herramientasResolver = HerramientasPlanResolver(db)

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
                cerrarPorErrorEscucha(error)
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
            @Suppress("UNCHECKED_CAST")
            val permisosEspeciales = (doc.get("permisosEspeciales") as? Map<String, Boolean>) ?: emptyMap()
            UsuarioFarmacia(
                id = doc.id,
                clienteId = doc.getString("clienteId") ?: clienteId,
                nombre = doc.getString("nombre") ?: "",
                dni = doc.getString("dni") ?: "",
                telefono = doc.getString("telefono") ?: "",
                email = doc.getString("email") ?: "",
                rolId = doc.getString("rolId") ?: "",
                rolNombre = rolNombre,
                sucursalId = doc.getString("sucursalId").orEmpty(),
                sucursalNombre = doc.getString("sucursalNombre") ?: "Sin sede",
                acceso = doc.getBoolean("acceso") ?: true,
                estado = doc.getString("estado") ?: if (doc.getBoolean("acceso") == false) "SUSPENDIDO" else "ACTIVO",
                dadoDeBaja = dadoDeBaja,
                esDueno = esDueno,
                fechaCreacion = doc.get("fechaCreacion"),
                actualizadoEn = doc.get("actualizadoEn"),
                permisosModulos = permisosModulos,
                permisosEspeciales = permisosEspeciales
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
                    cerrarPorErrorEscucha(error)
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
        val ref = UsuariosPaths.farmacia(db, clienteId).collection("suscripciones")
        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando plan multi-sede: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }
            // REGLA ÚNICA (F1): el tope de la suscripción vigente decide, no el
            // nombre del plan ni el orden de Firestore.
            val permite = PermisoSede.permiteMultiSede(
                PermisoSede.elegirVigente(snapshot?.documents.orEmpty())?.data
            )
            trySend(permite)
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
        permisosModulos: Map<String, Boolean> = emptyMap(),
        permisosEspeciales: Map<String, Boolean> = emptyMap()
    ) {
        registroHandler.ejecutarGuardado(
            clienteId = clienteId,
            usuarioId = usuarioId,
            nombre = nombre,
            dni = dni,
            telefono = telefono,
            email = email,
            password = password,
            rolId = rolId,
            rolNombre = rolNombre,
            sucursalId = sucursalId,
            sucursalNombre = sucursalNombre,
            acceso = acceso,
            permisosModulos = permisosModulos,
            permisosEspeciales = permisosEspeciales
        )
    }

    suspend fun cambiarEstadoAcceso(
        clienteId: String,
        usuarioId: String,
        nuevoAcceso: Boolean,
        motivo: String
    ) {
        estadoHandler.cambiarEstadoAcceso(clienteId, usuarioId, nuevoAcceso, motivo)
    }

    suspend fun darDeBajaUsuario(
        clienteId: String,
        usuarioId: String,
        nombreUsuario: String,
        motivo: String
    ) {
        estadoHandler.darDeBajaUsuario(clienteId, usuarioId, nombreUsuario, motivo)
    }

    /**
     * Crea una solicitud en el chat de Soporte BRIXO para consultar la contraseña de un
     * colaborador desde BrixoPanel (reemplaza el envío de correo de Firebase Auth).
     */
    suspend fun solicitarClaveASoporte(
        nombre: String,
        email: String,
        rolNombre: String
    ) {
        val emailLimpio = email.trim().lowercase()
        if (emailLimpio.isBlank()) {
            throw IllegalArgumentException("El colaborador no tiene un correo electrónico configurado.")
        }
        val nombreLimpio = nombre.trim().ifBlank { emailLimpio }
        val desc = "Solicitud de contraseña para $nombreLimpio (${rolNombre.ifBlank { "Colaborador" }}, $emailLimpio). " +
            "Por favor ayúdanos a revisar su clave de acceso en BrixoPanel."
        val res = com.app.administradorfarmadon.soporte.datos.SoporteRepository().crearCasoEstructurado(
            asunto = "Recuperar contraseña · $nombreLimpio",
            categoria = com.app.administradorfarmadon.soporte.modelo.SoporteCategorias.USUARIOS,
            prioridad = "ALTA",
            descripcion = desc,
            contextoProblema = "El colaborador olvidó su contraseña de acceso.",
            contextoAccion = "Personal y permisos > Seguridad"
        )
        res.getOrThrow()
    }

    /**
     * Cuenta titular de la farmacia: intocable por diseño. Se reconoce por el
     * sello `esDueno` (lo crea la aprobación de BRIXO) o por el rol Dueño de
     * fichas antiguas. Ningún camino de edición puede tocarla.
     */
    private fun obtenerRolesFallback(): List<RolFarmacia> {
        return listOf(
            RolFarmacia(id = "cajero", nombre = "Cajero", descripcion = "Atención al cliente y facturación en caja", esSistema = true, orden = 1),
            RolFarmacia(id = "farmaceutico", nombre = "Farmacéutico", descripcion = "Dispensación de medicamentos y gestión técnica", esSistema = true, orden = 2),
            RolFarmacia(id = "administrador", nombre = "Administrador", descripcion = "Control de inventario, compras y personal", esSistema = true, orden = 3),
            RolFarmacia(id = "supervisor", nombre = "Supervisor", descripcion = "Jefe de turno: opera ventas completo y autoriza operaciones", esSistema = true, orden = 4)
        )
    }

    fun obtenerUsuarioActualUid(): String = auth.currentUser?.uid ?: ""

    fun observarHerramientasDelPlan(clienteId: String): Flow<HerramientasPlanResueltas> =
        herramientasResolver.observarHerramientasDelPlan(clienteId)
}
