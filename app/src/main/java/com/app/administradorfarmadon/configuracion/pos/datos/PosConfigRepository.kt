package com.app.administradorfarmadon.configuracion.pos.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.configuracion.metodospago.datos.SucursalCatalogo
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.configuracion.pos.modelo.PosDescuentoConfig
import com.app.administradorfarmadon.configuracion.pos.modelo.PosFiadoConfig
import com.google.firebase.firestore.SetOptions
import com.app.administradorfarmadon.configuracion.sucursales.datos.SucursalesPaths
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Repositorio de configuración del Punto de Venta (POS) por sede (R1/R3/R8).
 *
 * Cada sucursal tiene su propio documento:
 *   farmacias/{f}/sucursales/{s}/catalogos/posConfig
 *
 * Mantiene la regla R1 (aislamiento por farmacia y sede).
 * Verdad de los datos (R3/R8/R19):
 * - Documento inexistente en el servidor => borrador seguro (vacío REAL, no es error).
 * - Fallo de red/permiso/servidor => la excepción real se propaga; jamás se disfraza
 *   de "sin configuración". Quien llama decide cómo avisar y reintentar.
 */
class PosConfigRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {

    private fun refPosConfig(
        sucursalId: String,
        farmaciaId: String = SessionManager.clienteIdGarantizado
    ): DocumentReference {
        val f = farmaciaId
        val s = sucursalId.ifBlank { "principal" }
        return FarmadonPaths.sucursal(db, f, s).collection("catalogos").document("posConfig")
    }

    /** Lista de sucursales de la farmacia para el selector del administrador. */
    fun observarSucursales(): Flow<List<SucursalCatalogo>> = callbackFlow {
        val f = SessionManager.clienteIdGarantizado
        if (f.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val reg = SucursalesPaths.sucursales(db, f).addSnapshotListener { snap, err ->
            if (err != null) {
                cerrarPorErrorEscucha(err)
                return@addSnapshotListener
            }
            val lista = snap?.documents?.mapNotNull { doc ->
                SucursalCatalogo(
                    id = doc.id,
                    nombre = doc.getString("nombre") ?: "Sede sin nombre",
                    activa = doc.getBoolean("activa") != false
                )
            } ?: emptyList()
            trySend(lista)
        }
        awaitClose { reg.remove() }
    }

    /**
     * Escucha en vivo la configuración POS de la sucursal indicada.
     * Si no existe en Firestore, emite una instancia marcada como borrador no guardado (R3/R12).
     */
    fun observar(sucursalId: String): Flow<PosConfig> = callbackFlow {
        val s = sucursalId.ifBlank { "principal" }
        val f = SessionManager.clienteIdGarantizado
        val reg = refPosConfig(s).addSnapshotListener { snap, err ->
            if (err != null) {
                // Error real (red/permiso/servidor): se propaga, no se viste de
                // "sin configuración". El .catch de cada pantalla lo muestra con su
                // causa y su Reintentar (R19 / F6: un error nunca parece vacío).
                cerrarPorErrorEscucha(err)
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                // Vacío REAL: la sede todavía no guardó sus reglas. Formulario nace
                // vacío. Esto NO es un error (R3/R12).
                trySend(PosConfig(farmaciaId = f, sucursalId = s, existeEnServidor = false, esBorrador = true))
                return@addSnapshotListener
            }
            trySend(PosConfigMapper.mapearDocumentoAPosConfig(snap.data, f, s, existe = true))
        }
        awaitClose { reg.remove() }
    }

    /**
     * Obtiene una lectura puntual de la configuración POS de la sucursal.
     */
    suspend fun obtener(sucursalId: String): PosConfig {
        val s = sucursalId.ifBlank { "principal" }
        val f = SessionManager.clienteIdGarantizado
        // Lectura puntual (R8 / R19): si falla la red o el permiso, la excepción REAL
        // sube. No se disfraza de "sin configuración": eso confundiría un fallo de red
        // con una sede por configurar y llevaría a reconfigurar lo que ya existe. El
        // vacío real (documento inexistente) sí devuelve borrador: eso no es un error.
        // Los caminos de dinero (VentasRepository, CajaRepository, GestorDetalleVentaDia)
        // capturan esta excepción y muestran su causa honesta.
        val snap = refPosConfig(s).get().await()
        return if (snap.exists()) {
            PosConfigMapper.mapearDocumentoAPosConfig(snap.data, f, s, existe = true)
        } else {
            PosConfig(farmaciaId = f, sucursalId = s, existeEnServidor = false, esBorrador = true)
        }
    }

    /**
     * Guarda la configuración del POS para una sucursal específica.
     * Puerta única de raíz: solo el dueño.
     */
    suspend fun guardar(
        sucursalId: String,
        config: PosConfig,
        usuarioId: String,
        usuarioNombre: String,
        rolUsuario: String
    ): Result<Unit> {
        if (!com.app.administradorfarmadon.compartido.logica.PermisosSesion.configurarPos) {
            return Result.failure(SecurityException("No tienes permiso para modificar las reglas del POS."))
        }

        val s = sucursalId.ifBlank { "principal" }
        val f = SessionManager.clienteIdGarantizado
        if (f.isBlank()) {
            return Result.failure(IllegalStateException("No hay una farmacia identificada en la sesión activa."))
        }

        return try {
            val docRef = refPosConfig(s)
            val mapa = PosConfigMapper.crearMapaParaGuardar(
                config = config,
                farmaciaId = f,
                sucursalId = s,
                usuarioId = usuarioId,
                usuarioNombre = usuarioNombre,
                rolUsuario = rolUsuario
            )
            docRef.set(mapa).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Guarda SOLO la sección fiado de la sede (merge: no toca el resto de
     * reglas). Puerta exclusiva del dueño: nadie más enciende el crédito.
     */
    suspend fun guardarFiado(
        sucursalId: String,
        fiado: PosFiadoConfig,
        usuarioId: String,
        usuarioNombre: String,
        rolUsuario: String
    ): Result<Unit> {
        if (!com.app.administradorfarmadon.compartido.logica.PermisosSesion.esDueno) {
            return Result.failure(SecurityException("Solo el dueño puede configurar el fiado de la farmacia."))
        }
        val s = sucursalId.ifBlank { "principal" }
        val f = SessionManager.clienteIdGarantizado
        if (f.isBlank()) {
            return Result.failure(IllegalStateException("No hay una farmacia identificada en la sesión activa."))
        }
        return try {
            val docRef = refPosConfig(s)
            val snap = docRef.get().await()
            val ahoraMs = System.currentTimeMillis()
            if (!snap.exists()) {
                val base = obtener(s)
                docRef.set(
                    PosConfigMapper.crearMapaParaGuardar(
                        config = base.copy(fiado = fiado),
                        farmaciaId = f,
                        sucursalId = s,
                        usuarioId = usuarioId,
                        usuarioNombre = usuarioNombre,
                        rolUsuario = rolUsuario,
                        ahoraMs = ahoraMs
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "fiado" to mapOf(
                            "activo" to fiado.activo,
                            "plazoDiasDefecto" to fiado.plazoDiasDefecto,
                            "limiteDefectoCentimos" to fiado.limiteDefectoCentimos,
                            "permitirParcial" to fiado.permitirParcial,
                            "bloquearSiVencida" to fiado.bloquearSiVencida
                        ),
                        "guardadoPorId" to usuarioId,
                        "guardadoPorNombre" to usuarioNombre.trim(),
                        "guardadoPorRol" to rolUsuario.trim(),
                        "guardadoEnMs" to ahoraMs,
                        "actualizadoPorId" to usuarioId,
                        "actualizadoPorNombre" to usuarioNombre.trim(),
                        "actualizadoPorRol" to rolUsuario.trim(),
                        "actualizadoEnMs" to ahoraMs
                    ),
                    SetOptions.merge()
                ).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(e)
        }
    }

    /**
     * Aplica la configuración a todas las sedes de la farmacia (acción exclusiva de Sede Principal).
     */
    suspend fun aplicarATodasLasSedes(
        config: PosConfig,
        usuarioId: String,
        usuarioNombre: String,
        rolUsuario: String
    ): Result<Int> {
        if (!com.app.administradorfarmadon.compartido.logica.PermisosSesion.configurarPos) {
            return Result.failure(SecurityException("No tienes permiso para aplicar reglas masivas."))
        }
        val f = SessionManager.clienteIdGarantizado
        if (f.isBlank()) {
            return Result.failure(IllegalStateException("No hay farmacia activa en sesión."))
        }

        return try {
            val sucursalesSnap = SucursalesPaths.sucursales(db, f).get().await()
            val sucursalIds = sucursalesSnap.documents.map { it.id }
            // Un solo reloj para toda la operación masiva (F2): una misma marca de
            // auditoría en todas las sedes, calculada antes de escribir.
            val ahoraMs = System.currentTimeMillis()
            val operaciones = prepararOperacionesMultisede(
                sucursalIds = sucursalIds,
                config = config,
                farmaciaId = f,
                usuarioId = usuarioId,
                usuarioNombre = usuarioNombre,
                rolUsuario = rolUsuario,
                ahoraMs = ahoraMs
            )
            // R9 / F1: replicar a todas las sedes es UNA operación atómica. O todas
            // quedan con las mismas reglas o ninguna. El batch de Firestore commitea
            // todo junto; si una sede falla, el commit completo falla y la farmacia no
            // queda a medias con reglas distintas por sede.
            // Límite Firestore: 500 operaciones por batch. Si hubiera más sedes, el
            // commit se rechaza COMPLETO (todo o nada), nunca a medias.
            val batch = db.batch()
            for ((sId, mapa) in operaciones) {
                // La ruta usa la MISMA farmacia `f` capturada al inicio (R1/F1): no se
                // vuelve a consultar la sesión dentro del batch, así un cambio de sesión
                // durante la espera no mezcla contextos ni escribe en otra farmacia.
                batch.set(refPosConfig(sId, f), mapa)
            }
            batch.commit().await()
            Result.success(operaciones.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun mapearDocumentoAPosConfig(
            raw: Map<String, Any?>?,
            farmaciaId: String,
            sucursalId: String,
            existe: Boolean = false
        ): PosConfig = PosConfigMapper.mapearDocumentoAPosConfig(raw, farmaciaId, sucursalId, existe)

        internal fun leerTopesDescuento(raw: Map<String, Any?>?): PosDescuentoConfig =
            PosConfigMapper.leerTopesDescuento(raw)

        /**
         * Prepara el mapa a guardar por cada sede (puro y testeable): un mapa por
         * sucursal, todos con el MISMO farmaciaId y el MISMO ahoraMs (un solo reloj, F2).
         * La atomicidad (todo o nada) la garantiza el WriteBatch que consume esta lista.
         */
        internal fun prepararOperacionesMultisede(
            sucursalIds: List<String>,
            config: PosConfig,
            farmaciaId: String,
            usuarioId: String,
            usuarioNombre: String,
            rolUsuario: String,
            ahoraMs: Long
        ): List<Pair<String, Map<String, Any?>>> =
            sucursalIds.map { sId ->
                sId to PosConfigMapper.crearMapaParaGuardar(
                    config = config,
                    farmaciaId = farmaciaId,
                    sucursalId = sId,
                    usuarioId = usuarioId,
                    usuarioNombre = usuarioNombre,
                    rolUsuario = rolUsuario,
                    ahoraMs = ahoraMs
                )
            }
    }
}
