package com.app.administradorfarmadon.sesion.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.base_datos.FirestoreFieldUtils
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.sesion.modelo.FarmaciaSesion
import com.app.administradorfarmadon.sesion.modelo.UsuarioSesion
import com.app.administradorfarmadon.suscripcion.vigencia.modelo.EstadoComercialFarmacia
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

/**
 * Puerta canónica oficial para los datos de sesión, usuario, farmacia y sucursales (R5, R5.1, R8).
 */
class SesionRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "SesionRepository"
    }

    /**
     * Observa en tiempo real los datos del usuario autenticado en Firestore.
     */
    fun observarUsuario(uid: String): Flow<UsuarioSesion> = callbackFlow {
        if (uid.isBlank()) {
            trySend(UsuarioSesion())
            awaitClose {}
            return@callbackFlow
        }

        val ref = AuthPaths.usuariosFarmacia(db).document(uid)
        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando usuario: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            if (snapshot == null || !snapshot.exists()) {
                trySend(
                    UsuarioSesion(
                        existe = false,
                        acceso = false
                    )
                )
                return@addSnapshotListener
            }

            // De la foto local se conserva la identidad (nombre, rol, permisos),
            // pero NO su sucursalId: puede ser un valor viejo de otra sede. La
            // sede de la sesión la decide el login con la verdad del servidor.
            val desdeCache = snapshot.metadata.isFromCache

            val acceso = FirestoreFieldUtils.parseBoolean(snapshot.get("acceso"))
            if (!acceso) {
                trySend(
                    UsuarioSesion(
                        existe = true,
                        acceso = false
                    )
                )
                return@addSnapshotListener
            }

            val nombreUser = snapshot.getString("nombre")
                ?: snapshot.getString("email")
                ?: "Personal"
            val rawSucursalId = if (desdeCache) "" else snapshot.getString("sucursalId") ?: ""
            val rawSucursalNombre = if (desdeCache) "" else snapshot.getString("sucursalNombre") ?: ""

            val rolId = snapshot.getString("rolId") ?: ""
            // Fail-closed: una ficha sin rol no se convierte en dueño. El sello
            // esDueno sigue reconociendo al titular; el texto vacío no.
            val rolNombreDirecto = snapshot.getString("rol")
                ?: snapshot.getString("rolNombre")
                ?: "Colaborador"

            val esDueno = PuertaDueno.esDueno(
                esDueno = snapshot.getBoolean("esDueno") == true,
                rolNombre = rolNombreDirecto
            )

            @Suppress("UNCHECKED_CAST")
            val permisos = (snapshot.get("permisosModulos") as? Map<String, Boolean>) ?: emptyMap()
            @Suppress("UNCHECKED_CAST")
            val permisosEspeciales = (snapshot.get("permisosEspeciales") as? Map<String, Boolean>) ?: emptyMap()

            // El tenant verificado en el login es el ancla: una ficha con
            // clienteId viejo o con varias membresías no puede cambiar la
            // farmacia de la sesión por su cuenta (R1). Solo si la sesión aún
            // no tiene tenant se usa la ficha como respaldo.
            val clienteIdVerificado =
                com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.clienteIdGarantizado
            val clienteId = if (clienteIdVerificado.isNotBlank()) {
                clienteIdVerificado
            } else {
                snapshot.getString("clienteId")
                    ?: snapshot.getString("farmaciaId")
                    ?: (snapshot.get("clienteIds") as? List<*>)?.firstOrNull()?.toString()
                    ?: ""
            }

            trySend(
                UsuarioSesion(
                    existe = true,
                    acceso = true,
                    nombre = nombreUser,
                    email = snapshot.getString("email") ?: "",
                    rawSucursalId = rawSucursalId,
                    rawSucursalNombre = rawSucursalNombre,
                    rolId = rolId,
                    rolNombre = rolNombreDirecto,
                    esDueno = esDueno,
                    permisosModulos = permisos,
                    permisosEspeciales = permisosEspeciales,
                    clienteId = clienteId
                )
            )
        }

        awaitClose { listener.remove() }
    }

    /**
     * Observa en tiempo real los datos de la farmacia en farmacias/{id}.
     */
    fun observarFarmacia(clienteId: String): Flow<FarmaciaSesion> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(FarmaciaSesion())
            awaitClose {}
            return@callbackFlow
        }

        val ref = FarmadonPaths.farmacia(db, clienteId)
        val listener = ref.addSnapshotListener { snap, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando farmacia: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            if (snap == null || !snap.exists()) {
                return@addSnapshotListener
            }

            val farmaciaName = snap.getString("nombreFarmacia")
                ?: snap.getString("nombre")
                ?: snap.getString("razonSocial")
                ?: "Mi Farmacia"

            val ruc = snap.getString("ruc") ?: ""

            val paisVivo = snap.getString("pais")?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
            val codigoVivo = snap.getString("monedaOperativa")?.takeIf { it.isNotBlank() }
                ?: snap.getString("monedaCodigo")?.takeIf { it.isNotBlank() }
            val simboloVivo = snap.getString("simboloMoneda")?.takeIf { it.isNotBlank() }

            val impCodVivo = snap.getString("impuestoCodigo")?.trim()?.takeIf { it.isNotBlank() }
            val impTasaViva = (snap.get("impuestoTasa") as? Number)?.toDouble()
            val impIncluido = snap.getBoolean("impuestoIncluido") ?: true
            val paisVersion = snap.getLong("paisVersion") ?: 0L

            @Suppress("UNCHECKED_CAST")
            val featureOverrides = (snap.get("featureOverrides") as? Map<String, Boolean>) ?: emptyMap()

            val estadoSnap = snap.getString("estado")?.lowercase() ?: ""
            val motivoSnap = snap.getString("motivoSuspension")
                ?: snap.getString("motivoPausa")
                ?: snap.getString("motivo")
                ?: ""
            val modPausa = snap.getString("modalidadPausa") ?: ""
            val desdeObj = snap.get("pausadoEn") ?: snap.get("pausadoDesde")
            val hastaObj = snap.get("pausadoHasta")

            val estadoComercial = EstadoComercialFarmacia(
                estado = estadoSnap,
                motivoBloqueo = motivoSnap,
                modalidadPausa = modPausa,
                pausadoDesdeObj = desdeObj,
                pausadoHastaObj = hastaObj
            )

            // Fidelización compartida a nivel de farmacia (cero listener extra).
            val fidMap = snap.get("fidelizacion") as? Map<*, *>
            com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.actualizarFidelizacionConfig(
                com.app.administradorfarmadon.clientes.logica.FidelizacionReglas.fromMap(fidMap)
            )

            trySend(
                FarmaciaSesion(
                    nombreFarmacia = farmaciaName,
                    ruc = ruc,
                    paisIso = paisVivo,
                    paisVersion = paisVersion,
                    monedaCodigo = codigoVivo,
                    monedaSimbolo = simboloVivo,
                    impuestoCodigo = impCodVivo,
                    impuestoTasa = impTasaViva,
                    impuestoIncluido = impIncluido,
                    featureOverrides = featureOverrides,
                    estadoComercial = estadoComercial
                )
            )
        }

        awaitClose { listener.remove() }
    }

    /**
     * Observa en tiempo real las sucursales configuradas para la farmacia.
     */
    fun observarSucursales(clienteId: String): Flow<List<Sucursal>> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val sucursalesRef = FarmadonPaths.sucursales(db, clienteId)
        val listener = sucursalesRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando sucursales: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            // La foto local puede estar incompleta o traer un esPrincipal viejo.
            // Decidir con ella movía al dueño a otra sede sin que nadie lo pidiera.
            // Para la sesión manda la verdad del servidor; la caché se usa solo
            // como respaldo visual cuando no hay respuesta (la pantalla de Sedes
            // tiene su propia escucha).
            if (snapshot != null && snapshot.metadata.isFromCache) {
                return@addSnapshotListener
            }

            val list = snapshot?.documents?.mapNotNull { doc ->
                mapearSucursal(doc)
            } ?: emptyList()

            trySend(list)
        }

        awaitClose { listener.remove() }
    }

    /**
     * Lectura puntual de las sedes contra el servidor.
     *
     * La escucha en vivo sigue siendo la fuente normal, pero si el entorno no
     * entrega el evento inicial (red que bloquea streaming, caché vieja), esta
     * lectura garantiza que el selector de sede y la importación de catálogo
     * tengan la lista real al iniciar la sesión.
     *
     * @param clienteId Farmacia dueña.
     * @return Sedes reales del servidor.
     */
    suspend fun leerSucursales(clienteId: String): List<Sucursal> {
        if (clienteId.isBlank()) return emptyList()
        return FarmadonPaths.sucursales(db, clienteId)
            .get(com.google.firebase.firestore.Source.SERVER)
            .await()
            .documents
            .mapNotNull { mapearSucursal(it) }
    }

    private fun mapearSucursal(doc: com.google.firebase.firestore.DocumentSnapshot): Sucursal? =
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

    /**
     * Guarda la última sede operada en Firestore.
     */
    suspend fun guardarUltimaSedeOperada(
        clienteId: String,
        uid: String,
        sucursalId: String,
        sucursalNombre: String
    ) {
        if (uid.isBlank()) return
        val payload = mapOf(
            "ultimaSedeOperadaId" to sucursalId,
            "ultimaSedeOperadaNombre" to sucursalNombre,
            "ultimaActividad" to Timestamp.now()
        )
        try {
            // Global y tenant viajan en un solo commit: si una rama falla, no
            // se registra un éxito falso ni quedan dos verdades de sede.
            val batch = db.batch()
            batch.set(AuthPaths.usuariosFarmacia(db).document(uid), payload, SetOptions.merge())
            if (clienteId.isNotBlank()) {
                batch.set(
                    FarmadonPaths.usuarios(db, clienteId).document(uid),
                    payload,
                    SetOptions.merge()
                )
            }
            batch.commit().await()
            Log.i(TAG, "[SEDE_CLOUD] Última sede operada guardada en Firebase: $sucursalId ($sucursalNombre) para usuario $uid")
        } catch (e: Exception) {
            Log.e(TAG, "[SEDE_CLOUD] Error guardando última sede en Firebase: ${e.message}", e)
            throw e
        }
    }

    /**
     * Registra actividad inicial en Firestore mediante WriteBatch atómico (R9).
     */
    suspend fun registrarActividadInicial(
        clienteId: String,
        uid: String,
        sucursalIdEfectiva: String
    ) {
        if (clienteId.isBlank()) return
        try {
            val now = Timestamp(Date(HoraServidor.ahoraMs()))
            val batch = db.batch()
            val sucIdEfectiva = sucursalIdEfectiva.ifBlank { "principal" }

            // 1. Farmacia: ultimaActividad y actividadPorSede
            val farmaciaRef = FarmadonPaths.farmacia(db, clienteId)
            batch.update(
                farmaciaRef,
                mapOf(
                    "ultimaActividad" to now,
                    "actividadPorSede.$sucIdEfectiva" to now
                )
            )

            // 2. Usuario: ultimoAcceso y estado EN_TURNO
            if (uid.isNotBlank()) {
                val userRef = AuthPaths.usuariosFarmacia(db).document(uid)
                batch.update(
                    userRef,
                    mapOf(
                        "ultimoAcceso" to now,
                        "estado" to "EN_TURNO"
                    )
                )
            }

            // 3. Sucursal: ultimaActividad si aplica
            if (sucIdEfectiva.isNotBlank() && sucIdEfectiva != "todas" && sucIdEfectiva != "principal") {
                val sucRef = FarmadonPaths.sucursales(db, clienteId).document(sucIdEfectiva)
                batch.update(sucRef, "ultimaActividad", now)
            }

            batch.commit().await()
            Log.i(TAG, "Actividad inicial registrada en Firestore (WriteBatch único)")
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo registrar actividad inicial en Firestore: ${e.message}")
        }
    }

    /**
     * Registra el cierre de sesión desconectando la presencia en tiempo real y actualizando usuario.
     */
    fun registrarCierreSesion(uid: String) {
        if (uid.isBlank()) return
        PresenciaSesion.marcarDesconectado(uid)
        AuthPaths.usuariosFarmacia(db).document(uid).update(
            mapOf(
                "estado" to "DESCONECTADO",
                "ultimoCierreSesion" to Timestamp.now()
            )
        )
    }

    /**
     * Verifica y cierra el turno de caja del día anterior si quedó abierto.
     */
    suspend fun verificarTurnoCajaDiaAnterior() {
        try {
            CajaRepository().verificarYCerrarTurnoDiaAnterior()
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo verificar cierre de turno de caja anterior: ${e.message}")
        }
    }
}
