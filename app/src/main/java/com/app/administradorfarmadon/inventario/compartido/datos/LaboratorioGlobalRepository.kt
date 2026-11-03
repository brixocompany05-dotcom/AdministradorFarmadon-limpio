package com.app.administradorfarmadon.inventario.compartido.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadLaboratorio
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.LaboratorioGlobal
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

/**
 * Catálogo global de laboratorios y fabricantes, compartido por todos los clientes (R25).
 */
class LaboratorioGlobalRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "LaboratorioGlobal"
    }

    /**
     * Observa el catálogo global de laboratorios en vivo.
     */
    fun observarLaboratoriosEstado(): Flow<EstadoCatalogo<LaboratorioGlobal>> =
        ObservadorCatalogoFirestore.observar(
            consulta = FarmadonPaths.laboratoriosGlobales(db)
                .orderBy("nombre", Query.Direction.ASCENDING),
            nombreCatalogo = "los laboratorios",
            mapear = { doc ->
                val nombre = doc.getString("nombre")?.trim().orEmpty()
                if (nombre.isBlank()) {
                    null
                } else {
                    LaboratorioGlobal(
                        id = doc.id,
                        nombre = nombre,
                        requiereRevision = doc.getBoolean("requiereRevision") == true,
                        creadoEn = doc.get("creadoEn")
                    )
                }
            }
        )

    /**
     * Crea un laboratorio en el catálogo global si no existe.
     */
    suspend fun crearSiNoExiste(nombre: String): Result<LaboratorioGlobal> {
        val limpio = nombre.trim().replace(Regex("\\s+"), " ").take(80)
        if (!IdentidadLaboratorio.esNombreValido(limpio)) {
            return Result.failure(IllegalArgumentException("Ingresa el nombre del laboratorio."))
        }
        val canonico = IdentidadLaboratorio.clave(limpio)
        val docId = "lab-${canonico.replace(Regex("[^a-z0-9]+"), "-").trim('-').take(80)}"
            .takeIf { it != "lab-" }
            ?: return Result.failure(IllegalArgumentException("Ingresa el nombre del laboratorio."))
        val ref = FarmadonPaths.laboratoriosGlobales(db).document(docId)

        return try {
            val creado = db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (snap.exists()) {
                    val nombreExistente = snap.getString("nombre")?.trim().orEmpty().ifBlank { limpio }
                    LaboratorioGlobal(id = docId, nombre = nombreExistente)
                } else {
                    val nuevo = mapOf(
                        "id" to docId,
                        "nombre" to limpio,
                        "nombreNormalizado" to canonico,
                        "requiereRevision" to true,
                        "creadoEn" to FieldValue.serverTimestamp()
                    )
                    tx.set(ref, nuevo)
                    LaboratorioGlobal(id = docId, nombre = limpio, requiereRevision = true)
                }
            }.await()
            Result.success(creado)
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo registrar el laboratorio $limpio: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Siembra el catálogo global con los laboratorios que ya existen en las
     * fichas de una farmacia.
     *
     * Es una migración idempotente y best-effort, igual que la semilla de
     * principios activos y de categorías: lee los productos de sus sucursales,
     * junta los nombres únicos y crea los que falten. No modifica ningún
     * producto, no borra nombres y no comparte stock: solo alimenta el
     * vocabulario común.
     *
     * @param clienteId Farmacia cuyos laboratorios se van a sembrar.
     */
    suspend fun sembrarDesdeFarmacia(clienteId: String) {
        if (clienteId.isBlank()) return
        try {
            val nombres = mutableSetOf<String>()
            val sedes = FarmadonPaths.sucursales(db, clienteId).get().await()
                .documents.map { it.id }
                .ifEmpty { listOf("principal") }
            for (sede in sedes) {
                var ultimo: com.google.firebase.firestore.DocumentSnapshot? = null
                while (true) {
                    val base = FarmadonPaths.inventario(db, clienteId, sede).limit(400)
                    val pagina = (if (ultimo == null) base else base.startAfter(ultimo)).get().await()
                    if (pagina.isEmpty) break
                    for (doc in pagina.documents) {
                        doc.getString("laboratorio")
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?.let { nombres.add(it) }
                    }
                    ultimo = pagina.documents.last()
                    if (pagina.size() < 400) break
                }
            }
            nombres.forEach { nombre -> crearSiNoExiste(nombre) }
            Log.d(TAG, "Semilla de laboratorios globales: ${nombres.size} nombres revisados.")
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo sembrar el catálogo global de laboratorios: ${e.message}")
        }
    }
}
