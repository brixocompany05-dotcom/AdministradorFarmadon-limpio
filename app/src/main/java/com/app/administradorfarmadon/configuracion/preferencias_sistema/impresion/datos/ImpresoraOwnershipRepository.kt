package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos

import android.content.Context
import android.provider.Settings
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dueña exclusiva: 1 impresora = 1 tablet (R1: solo su farmacia/sede).
 *
 * Vive en `sucursal/impresoras/{MAC}` (cubierto por la regla vigente
 * `sucursales/{s}/{sub=**}`: cero reglas nuevas). La primera que la toma
 * es dueña; la otra no puede quitarla, solo ver quién la tiene.
 */
object ImpresoraOwnershipRepository {

    private const val TAG = "ImpresoraOwner"

    data class DuenaInfo(
        val tabletId: String = "",
        val tabletNombre: String = "",
        val tomadoPor: String = "",
        val tomadoEnMs: Long = 0L
    ) {
        fun descripcionCaja(): String {
            val quien = tomadoPor.ifBlank { tabletNombre.ifBlank { "otra caja" } }
            val fecha = try {
                if (tomadoEnMs > 0) SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(tomadoEnMs)) else ""
            } catch (_: Exception) { "" }
            return if (fecha.isNotBlank()) "$quien ($fecha)" else quien
        }
    }

    sealed interface ResultadoToma {
        data object Mia : ResultadoToma
        data class Ocupada(val duena: DuenaInfo) : ResultadoToma
        data class Fallo(val mensajeHumano: String) : ResultadoToma
    }

    @Volatile private var miTabletIdCache: String = ""

    /** Identidad estable del aparato (no se borra al cerrar sesión). */
    fun miTabletId(context: Context): String {
        if (miTabletIdCache.isNotBlank()) return miTabletIdCache
        val id = try {
            Settings.Secure.getString(
                context.applicationContext.contentResolver,
                Settings.Secure.ANDROID_ID
            )?.trim().orEmpty()
        } catch (_: Exception) { "" }
        miTabletIdCache = id.ifBlank { "TAB-${SessionManager.posTerminalId}" }
        return miTabletIdCache
    }

    fun miTabletNombre(): String {
        val sede = SessionManager.sucursalNombre.ifBlank { SessionManager.sucursalIdEfectiva }
        val caja = SessionManager.posTerminalId.ifBlank { "Caja" }
        return if (sede.isNotBlank()) "$sede · $caja" else caja
    }

    private fun docRef(farmaciaId: String, sucursalId: String, mac: String) =
        FarmadonPaths.sucursal(FarmadonFirestore.db, farmaciaId, sucursalId)
            .collection("impresoras")
            .document(mac.trim().uppercase().replace(":", ""))

    /**
     * Toma atómica: si dos cajas tocan al mismo segundo, una gana.
     * Debe llamarse con internet (la primera vez). Sin internet no se toma.
     */
    suspend fun tomar(context: Context, mac: String, nombreImpresora: String): ResultadoToma {
        val macLimpia = mac.trim().uppercase()
        if (macLimpia.isBlank()) return ResultadoToma.Fallo("Elige una impresora de la lista.")
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank()) {
            return ResultadoToma.Fallo("Inicia sesión para usar la impresora de esta caja.")
        }
        val tabletId = miTabletId(context)
        val ref = docRef(farmaciaId, sucursalId, macLimpia)
        return try {
            val resultado = FarmadonFirestore.db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    tx.set(
                        ref, mapOf(
                            "mac" to macLimpia,
                            "nombreImpresora" to nombreImpresora.trim(),
                            "tabletId" to tabletId,
                            "tabletNombre" to miTabletNombre(),
                            "tomadoPor" to SessionManager.nombreUsuario,
                            "tomadoPorId" to SessionManager.idCajera,
                            "tomadoEnMs" to System.currentTimeMillis(),
                            "sucursalId" to sucursalId
                        )
                    )
                    "MIA"
                } else {
                    val duenaId = snap.getString("tabletId").orEmpty()
                    if (duenaId == tabletId) "MIA" else "OCUPADA"
                }
            }.await()
            if (resultado == "MIA") ResultadoToma.Mia
            else ResultadoToma.Ocupada(obtenerDuena(macLimpia) ?: DuenaInfo())
        } catch (e: Exception) {
            Log.w(TAG, "Toma falló: ${e.message}", e)
            ResultadoToma.Fallo(
                "Sin conexión para tomar la impresora. Conéctate una vez y reintenta."
            )
        }
    }

    /** Libera solo si soy la dueña. Idempotente. */
    suspend fun liberarSiSoyDuena(context: Context, mac: String): Boolean {
        val macLimpia = mac.trim().uppercase()
        if (macLimpia.isBlank()) return true
        val farmaciaId = SessionManager.clienteIdGarantizado.ifBlank { return true }
        val sucursalId = SessionManager.sucursalIdEfectiva
        val tabletId = miTabletId(context)
        return try {
            FarmadonFirestore.db.runTransaction { tx ->
                val snap = tx.get(docRef(farmaciaId, sucursalId, macLimpia))
                if (!snap.exists() || snap.getString("tabletId").orEmpty() == tabletId) {
                    tx.delete(docRef(farmaciaId, sucursalId, macLimpia))
                }
            }.await()
            true
        } catch (e: Exception) {
            Log.w(TAG, "Liberar falló (se limpia local igual): ${e.message}")
            false
        }
    }

    /** Liberación del administrador cuando la tablet dueña se perdió. */
    suspend fun liberacionForzada(mac: String, motivo: String = ""): Boolean {
        val farmaciaId = SessionManager.clienteIdGarantizado.ifBlank { return false }
        val sucursalId = SessionManager.sucursalIdEfectiva
        return try {
            docRef(farmaciaId, sucursalId, mac.trim().uppercase()).delete().await()
            Log.i(TAG, "Liberación forzada ${mac.uppercase()} por ${SessionManager.nombreUsuario} $motivo")
            true
        } catch (e: Exception) {
            Log.w(TAG, "Forzada falló: ${e.message}")
            false
        }
    }

    /** Lectura puntual (para pintar "en Caja 2" o verificar antes de imprimir). */
    suspend fun obtenerDuena(mac: String): DuenaInfo? {
        val farmaciaId = SessionManager.clienteIdGarantizado.ifBlank { return null }
        val sucursalId = SessionManager.sucursalIdEfectiva
        return try {
            val snap = docRef(farmaciaId, sucursalId, mac.trim().uppercase()).get().await()
            if (!snap.exists()) return null
            DuenaInfo(
                tabletId = snap.getString("tabletId").orEmpty(),
                tabletNombre = snap.getString("tabletNombre").orEmpty(),
                tomadoPor = snap.getString("tomadoPor").orEmpty(),
                tomadoEnMs = snap.getLong("tomadoEnMs") ?: 0L
            )
        } catch (e: Exception) {
            Log.w(TAG, "Sin dueño legible (offline?): ${e.message}")
            null // Sin red no se bloquea: Firebase decide; la caché local manda.
        }
    }

    /** Escucha viva de una MAC (R8). Cancelar al salir de la pantalla. */
    fun escucharDuena(mac: String, onCambio: (DuenaInfo?) -> Unit): ListenerRegistration? {
        val farmaciaId = SessionManager.clienteIdGarantizado.ifBlank { return null }
        val sucursalId = SessionManager.sucursalIdEfectiva
        return try {
            docRef(farmaciaId, sucursalId, mac.trim().uppercase())
                .addSnapshotListener { snap, _ ->
                    if (snap == null || !snap.exists()) { onCambio(null); return@addSnapshotListener }
                    onCambio(
                        DuenaInfo(
                            tabletId = snap.getString("tabletId").orEmpty(),
                            tabletNombre = snap.getString("tabletNombre").orEmpty(),
                            tomadoPor = snap.getString("tomadoPor").orEmpty(),
                            tomadoEnMs = snap.getLong("tomadoEnMs") ?: 0L
                        )
                    )
                }
        } catch (_: Exception) { null }
    }
}
