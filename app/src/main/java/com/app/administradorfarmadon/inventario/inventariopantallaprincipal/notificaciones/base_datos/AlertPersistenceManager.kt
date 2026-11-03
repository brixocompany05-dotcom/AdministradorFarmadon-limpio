package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.base_datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Gestor real de alertas vistas por sede —” una sola verdad Firestore.
 * Estructura: farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sucursalId}/alertasInventario/{productId}
 * Compartido por todos los usuarios de la sede: si Ana ve "quedan 2u", Luis no es molestado de nuevo
 * hasta que la condición cambie (stock repuesto y vuelve a caer).
 * Sin mentira: solo se considera visto si el mensaje exacto ya fue guardado y confirmado por el servidor.
 */
object AlertPersistenceManager {
    private const val TAG = "AlertPersistence"
    /**
     * Base perezosa: solo se abre al primer uso real. Así las funciones
     * puras (hora del servidor, claves) se pueden probar sin Firebase.
     */
    private val db by lazy { FarmadonFirestore.db }

    data class AlertReadRecord(
        val lastMessage: String = "",
        val timestamp: Long = 0L
    )

    /**
     * Clave única del "visto": producto + tipo + detalle (ej: presentación).
     * Sin el detalle, marcar una presentación apagaba las demás del mismo
     * producto (pisada). Los "/" se limpian porque Firestore los prohíbe en ids.
     */
    fun readKey(productId: String, tipo: String, sub: String = ""): String {
        val base = "${productId}_${tipo}"
        val limpio = sub.replace("/", "_").trim().take(80)
        return if (limpio.isBlank()) base else "${base}_${limpio}"
    }

    /**
     * Marca numérica del "visto" con el reloj del servidor (F2).
     *
     * La pantalla solo la usa para mostrar la hora; qué está visto se decide
     * comparando el mensaje exacto. Al nacer del servidor, todas las tabletas
     * de la sede ven la misma hora.
     *
     * @return Milisegundos con la hora corregida por el servidor.
     */
    internal fun marcaVistoServidorMs(): Long = HoraServidor.ahoraMs()

    data class MarcaVistoItem(
        val productId: String,
        val tipo: String,
        val message: String,
        val sub: String = ""
    )

    /**
     * Marca múltiples alertas como vistas en una sola operación atómica por lotes (WriteBatch).
     * Mucho más rápido y eficiente que hacer set() en un bucle secuencial (R9, F11).
     */
    suspend fun markAllAsReadBatch(clienteId: String, items: List<MarcaVistoItem>) {
        if (clienteId.isBlank() || items.isEmpty()) return
        val sucursalId = SessionManager.sucursalIdEfectiva
        val col = FarmadonPaths.alertasInventario(db, clienteId, sucursalId)
        val ts = marcaVistoServidorMs()
        val serverTs = com.google.firebase.firestore.FieldValue.serverTimestamp()

        items.chunked(500).forEach { chunk ->
            val batch = db.batch()
            for (p in chunk) {
                if (p.productId.isBlank()) continue
                val key = readKey(p.productId, p.tipo, p.sub)
                val doc = col.document(key)
                val data = mapOf(
                    "productId" to p.productId,
                    "tipo" to p.tipo,
                    "lastMessage" to p.message,
                    "timestamp" to ts,
                    "vistoEl" to serverTs
                )
                batch.set(doc, data, SetOptions.merge())
            }
            try {
                batch.commit().await()
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo guardar lote de alertas vistas: ${e.message}", e)
                throw e
            }
        }
    }

    suspend fun markAsRead(clienteId: String, productId: String, tipo: String, message: String, sub: String = "") {
        if (clienteId.isBlank() || productId.isBlank()) return
        val key = readKey(productId, tipo, sub)
        val doc = FarmadonPaths.alertasInventario(db, clienteId, SessionManager.sucursalIdEfectiva).document(key)
        // Un solo reloj (F2): la marca numérica usa la hora corregida por el
        // servidor (HoraServidor, dueña única), igual que vistoEl. Nunca el
        // reloj crudo de la tablet.
        val data = mapOf(
            "productId" to productId,
            "tipo" to tipo,
            "lastMessage" to message,
            "timestamp" to marcaVistoServidorMs(),
            "vistoEl" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        try {
            doc.set(data, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo guardar alerta vista $key: ${e.message}", e)
            throw e
        }
    }

    /**
     * Marca alerta como vista para TODA la sede (no por usuario).
     * Falla visible si no hay red —” no finge éxito.
     */
    suspend fun markAsRead(clienteId: String, productId: String, message: String) {
        markAsRead(clienteId, productId, "STOCK", message)
    }

    /**
     * Obtiene mapa de alertas ya vistas por la sede.
     * Si hay error de red, propaga excepción para que el panel no mienta mostrando todo como no visto.
     */
    suspend fun getReadAlerts(clienteId: String): Map<String, AlertReadRecord> {
        if (clienteId.isBlank()) return emptyMap()
        return try {
            val snap = FarmadonPaths.alertasInventario(db, clienteId, SessionManager.sucursalIdEfectiva).get().await()
            snap.documents.mapNotNull { doc ->
                val pid = doc.id
                val msg = doc.getString("lastMessage") ?: ""
                val ts = doc.getLong("timestamp") ?: 0L
                if (msg.isBlank()) null else pid to AlertReadRecord(msg, ts)
            }.toMap()
        } catch (e: Exception) {
            Log.e(TAG, "Error leyendo alertas vistas: ${e.message}", e)
            throw e
        }
    }

}
