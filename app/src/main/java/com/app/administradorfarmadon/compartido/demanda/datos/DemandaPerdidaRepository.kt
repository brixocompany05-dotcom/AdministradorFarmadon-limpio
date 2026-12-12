package com.app.administradorfarmadon.compartido.demanda.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.demanda.logica.DemandaPerdidaReglas
import com.app.administradorfarmadon.compartido.demanda.modelo.DemandaPerdidaItem
import com.app.administradorfarmadon.compartido.demanda.modelo.EstadoDemandaPerdida
import com.app.administradorfarmadon.compartido.demanda.modelo.TipoDemandaPerdida
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Resultado de la observación en vivo de demanda perdida (con errores explícitos R28). */
sealed interface EstadoLecturaDemandaPerdida {
    data class Exito(val items: List<DemandaPerdidaItem>) : EstadoLecturaDemandaPerdida
    data class Error(val mensaje: String) : EstadoLecturaDemandaPerdida
}

/**
 * Puerta canónica de Firestore para registrar faltantes desde POS y gestionarlos en Compras (R1, R7, R28).
 */
class DemandaPerdidaRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    companion object {
        private const val TAG = "DemandaPerdidaRepo"
        private const val LIMITE_PENDIENTES = 100L
    }

    /**
     * Registra en 1 transacción atómica una solicitud no satisfecha en la sede activa,
     * agrupando por producto (si existe) o texto normalizado y protegiendo reintentos vía [operationId].
     */
    suspend fun registrarFaltante(
        productoId: String?,
        nombreProductoOTexto: String,
        operationId: String
    ): Result<DemandaPerdidaItem> {
        val farmaciaId = SessionManager.clienteIdGarantizado.trim()
        val sucursalId = SessionManager.sucursalIdEfectiva.trim()
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalStateException("Tu sesión cambió o falta elegir sucursal activa."))
        }
        val nombreLimpio = DemandaPerdidaReglas.formatearNombreVisible(nombreProductoOTexto)
        if (nombreLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("Escribe al menos el nombre del producto pedido."))
        }

        val docId = DemandaPerdidaReglas.construirDocumentoId(productoId, nombreLimpio)
        val prodIdLimpio = productoId.orEmpty().trim()
        val tipo = if (prodIdLimpio.isNotBlank()) TipoDemandaPerdida.PRODUCTO_AGOTADO else TipoDemandaPerdida.NO_EN_CATALOGO
        val claveNormalizada = if (prodIdLimpio.isNotBlank()) prodIdLimpio else DemandaPerdidaReglas.normalizarClaveTexto(nombreLimpio)
        val usuarioId = SessionManager.idCajera
        val usuarioNombre = SessionManager.nombreUsuario
        val ahoraMs = HoraServidor.ahoraMs()
        val docRef = FarmadonPaths.demandaPerdida(db, farmaciaId, sucursalId).document(docId)

        return try {
            val guardado = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (snap.exists() && snap.getString("ultimaOperationId") == operationId) {
                    return@runTransaction snap.toDemandaPerdidaItem(farmaciaId, sucursalId)
                }

                val versionActual = snap.getLong("version") ?: 0L
                val estadoActual = snap.getString("estado") ?: ""
                val yaPendiente = snap.exists() && estadoActual == EstadoDemandaPerdida.PENDIENTE.name
                val conteoNuevo = if (yaPendiente) {
                    (snap.getLong("consultasCount")?.toInt() ?: 1) + 1
                } else {
                    1
                }
                val creadoInicial = if (yaPendiente) {
                    (snap.getLong("creadoMs") ?: ahoraMs)
                } else {
                    ahoraMs
                }

                val payload = hashMapOf<String, Any>(
                    "id" to docId,
                    "claveNormalizada" to claveNormalizada,
                    "tipo" to tipo.name,
                    "estado" to EstadoDemandaPerdida.PENDIENTE.name,
                    "productoId" to prodIdLimpio,
                    "nombreVisible" to nombreLimpio,
                    "consultasCount" to conteoNuevo,
                    "ultimoUsuarioId" to usuarioId,
                    "ultimoUsuarioNombre" to usuarioNombre,
                    "ultimaOperationId" to operationId,
                    "creadoMs" to creadoInicial,
                    "ultimaConsultaMs" to ahoraMs,
                    "resueltoMs" to 0L,
                    "resueltoPorNombre" to "",
                    "farmaciaId" to farmaciaId,
                    "sucursalId" to sucursalId,
                    "version" to (versionActual + 1L)
                )
                tx.set(docRef, payload)

                DemandaPerdidaItem(
                    id = docId,
                    claveNormalizada = claveNormalizada,
                    tipo = tipo.name,
                    estado = EstadoDemandaPerdida.PENDIENTE.name,
                    productoId = prodIdLimpio,
                    nombreVisible = nombreLimpio,
                    consultasCount = conteoNuevo,
                    ultimoUsuarioId = usuarioId,
                    ultimoUsuarioNombre = usuarioNombre,
                    ultimaOperationId = operationId,
                    creadoMs = creadoInicial,
                    ultimaConsultaMs = ahoraMs,
                    resueltoMs = 0L,
                    resueltoPorNombre = "",
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    version = versionActual + 1L
                )
            }.await()
            Result.success(guardado)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error registrando demanda perdida: ${e.message}", e)
            Result.failure(IllegalStateException(mapearErrorOperativo(e, "anotar este faltante")))
        }
    }

    /**
     * Marca una demanda pendiente como ATENDIDA o DESCARTADA dentro de una transacción
     * con control optimista de versión.
     */
    suspend fun marcarEstado(
        itemId: String,
        nuevoEstado: EstadoDemandaPerdida,
        versionEsperada: Long
    ): Result<Unit> {
        val farmaciaId = SessionManager.clienteIdGarantizado.trim()
        val sucursalId = SessionManager.sucursalIdEfectiva.trim()
        if (farmaciaId.isBlank() || sucursalId.isBlank() || itemId.isBlank()) {
            return Result.failure(IllegalStateException("Contexto inválido para actualizar demanda."))
        }
        val docRef = FarmadonPaths.demandaPerdida(db, farmaciaId, sucursalId).document(itemId)
        val ahoraMs = HoraServidor.ahoraMs()
        val usuarioNombre = SessionManager.nombreUsuario

        return try {
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction null
                val fDoc = snap.getString("farmaciaId").orEmpty()
                val sDoc = snap.getString("sucursalId").orEmpty()
                if ((fDoc.isNotBlank() && fDoc != farmaciaId) || (sDoc.isNotBlank() && sDoc != sucursalId)) {
                    throw FirebaseFirestoreException(
                        "Este registro pertenece a otra sucursal.",
                        FirebaseFirestoreException.Code.PERMISSION_DENIED
                    )
                }
                val versionServidor = snap.getLong("version") ?: 1L
                if (versionEsperada > 0L && versionServidor != versionEsperada &&
                    snap.getString("estado") != EstadoDemandaPerdida.PENDIENTE.name
                ) {
                    return@runTransaction null
                }
                tx.update(
                    docRef,
                    mapOf(
                        "estado" to nuevoEstado.name,
                        "resueltoMs" to ahoraMs,
                        "resueltoPorNombre" to usuarioNombre,
                        "version" to (versionServidor + 1L)
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error marcando estado de demanda: ${e.message}", e)
            Result.failure(IllegalStateException(mapearErrorOperativo(e, "actualizar este faltante")))
        }
    }

    /**
     * Escucha viva KTX 2026 de faltantes pendientes en la sede activa, ligada al flujo de
     * sucursal (`flatMapLatest`) para cancelarse automáticamente al cambiar de tienda o salir.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observarPendientesEnSedeActiva(): Flow<EstadoLecturaDemandaPerdida> {
        return SessionManager.sucursalFlow.flatMapLatest { sucursalRaw ->
            val farmaciaId = SessionManager.clienteIdGarantizado.trim()
            val sucursalId = sucursalRaw.trim().ifBlank { SessionManager.sucursalIdEfectiva.trim() }
            if (farmaciaId.isBlank() || sucursalId.isBlank()) {
                return@flatMapLatest flowOf(EstadoLecturaDemandaPerdida.Exito(emptyList()))
            }
            FarmadonPaths.demandaPerdida(db, farmaciaId, sucursalId)
                .whereEqualTo("estado", EstadoDemandaPerdida.PENDIENTE.name)
                .limit(LIMITE_PENDIENTES)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val lista = snapshot.documents.mapNotNull { doc ->
                        val item = doc.toDemandaPerdidaItem(farmaciaId, sucursalId)
                        if (item.farmaciaId == farmaciaId && item.sucursalId == sucursalId) item else null
                    }
                    EstadoLecturaDemandaPerdida.Exito(lista) as EstadoLecturaDemandaPerdida
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    val codigo = (e as? FirebaseFirestoreException)?.code
                    if (codigo == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
                        (codigo == FirebaseFirestoreException.Code.PERMISSION_DENIED && SessionManager.idCajera.isBlank())
                    ) {
                        emit(EstadoLecturaDemandaPerdida.Exito(emptyList()))
                    } else {
                        Log.e(TAG, "Error observando demanda perdida: ${e.message}", e)
                        emit(EstadoLecturaDemandaPerdida.Error(mapearErrorOperativo(e, "cargar demanda perdida")))
                    }
                }
        }
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toDemandaPerdidaItem(
        farmaciaFallback: String,
        sucursalFallback: String
    ): DemandaPerdidaItem {
        return DemandaPerdidaItem(
            id = getString("id")?.ifBlank { id } ?: id,
            claveNormalizada = getString("claveNormalizada").orEmpty(),
            tipo = getString("tipo") ?: TipoDemandaPerdida.NO_EN_CATALOGO.name,
            estado = getString("estado") ?: EstadoDemandaPerdida.PENDIENTE.name,
            productoId = getString("productoId").orEmpty(),
            nombreVisible = getString("nombreVisible").orEmpty(),
            consultasCount = getLong("consultasCount")?.toInt()?.coerceAtLeast(1) ?: 1,
            ultimoUsuarioId = getString("ultimoUsuarioId").orEmpty(),
            ultimoUsuarioNombre = getString("ultimoUsuarioNombre").orEmpty(),
            ultimaOperationId = getString("ultimaOperationId").orEmpty(),
            creadoMs = getLong("creadoMs") ?: 0L,
            ultimaConsultaMs = getLong("ultimaConsultaMs") ?: 0L,
            resueltoMs = getLong("resueltoMs") ?: 0L,
            resueltoPorNombre = getString("resueltoPorNombre").orEmpty(),
            farmaciaId = getString("farmaciaId")?.ifBlank { farmaciaFallback } ?: farmaciaFallback,
            sucursalId = getString("sucursalId")?.ifBlank { sucursalFallback } ?: sucursalFallback,
            version = getLong("version") ?: 1L
        )
    }

    private fun mapearErrorOperativo(e: Throwable, accion: String): String {
        val code = (e as? FirebaseFirestoreException)?.code
        return when (code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Sin conexión con el servidor. Revisa tu internet e intenta $accion."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Tu sesión venció. Inicia sesión nuevamente para $accion."
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "No tienes permiso en esta sede para $accion."
            else -> "No se pudo $accion (${e.message ?: "error interno"})."
        }
    }
}
