package com.app.administradorfarmadon.inventario.compartido.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Motor de mantenimiento del diccionario (datos y nada más).
 * Renombrar y unir mueven productos por TODAS las sucursales de la farmacia
 * (el diccionario es compartido): por tandas atómicas con progreso real.
 * Si una tanda falla, se detiene y dice cuántos movió: jamás a medias en silencio.
 */
class MoverCategoriaRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "MoverCategoriaRepo"
        private const val TAMANO_TANDA = 450
    }

    data class Progreso(val movidos: Int, val total: Int)
    data class Resultado(val movidos: Int, val sucursales: Int)

    private fun clienteId(): String = SessionManager.clienteIdGarantizado

    suspend fun listarSucursales(): List<String> {
        val cid = clienteId()
        if (cid.isBlank()) throw IllegalStateException("No hay una farmacia activa.")
        return FarmadonPaths.sucursales(db, cid).get().await().documents.map { it.id }
    }

    /** Productos vinculados (por id o por nombre canónico viejo) en una sede. */
    suspend fun contarVinculados(
        farmaciaId: String,
        sucursalId: String,
        categoriaId: String,
        nombreCanonico: String
    ): Int {
        val inv = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
        val porId = inv.whereEqualTo("categoriaId", categoriaId)
            .count().get(com.google.firebase.firestore.AggregateSource.SERVER).await().count
        // Los viejísimos sin campo id también cuentan: se cazan por nombre.
        val porNombre = inv.whereEqualTo("categoriaNombre", nombreCanonico)
            .count().get(com.google.firebase.firestore.AggregateSource.SERVER).await().count
        // Los ya vinculados por id también tienen el nombre: se restan para no duplicar.
        val ambos = inv.whereEqualTo("categoriaId", categoriaId)
            .whereEqualTo("categoriaNombre", nombreCanonico)
            .count().get(com.google.firebase.firestore.AggregateSource.SERVER).await().count
        return (porId + porNombre - ambos).toInt().coerceAtLeast(0)
    }

    suspend fun contarEnFarmacia(categoria: CategoriaProducto): Int {
        val cid = clienteId()
        if (cid.isBlank()) throw IllegalStateException("No hay una farmacia activa.")
        var total = 0
        for (sid in listarSucursales()) {
            total += contarVinculados(cid, sid, categoria.id, categoria.nombre)
        }
        return total
    }

    /**
     * Mueve todos los vinculados de [origen] a [destinoId]/[destinoNombre]
     * y borra el documento origen. Tandas atómicas con progreso honesto.
     */
    suspend fun moverTodo(
        origen: CategoriaProducto,
        destinoId: String,
        destinoNombre: String,
        onProgreso: (Progreso) -> Unit = {}
    ): Resultado {
        val cid = clienteId()
        if (cid.isBlank()) throw IllegalStateException("No hay una farmacia activa.")
        if (origen.id == destinoId) throw IllegalArgumentException("El origen y el destino son la misma categoría.")
        var movidos = 0
        var sedes = 0
        try {
            for (sid in listarSucursales()) {
                val inv = FarmadonPaths.inventario(db, cid, sid)
                val porId = inv.whereEqualTo("categoriaId", origen.id).get().await()
                // Viejísimos sin campo id: se cazan por el nombre que muestran.
                val porNombre = inv.whereEqualTo("categoriaNombre", origen.nombre).get().await()
                val ids = (porId.documents + porNombre.documents)
                    .map { it.id }.toSet().toList()
                for (tanda in ids.chunked(TAMANO_TANDA)) {
                    val batch = db.batch()
                    tanda.forEach { pid ->
                        batch.update(
                            inv.document(pid),
                            mapOf(
                                "categoriaId" to destinoId,
                                "categoriaNombre" to destinoNombre,
                                "categoriaPrincipal" to destinoNombre,
                                "categoriasLista" to listOf(destinoNombre),
                                "actualizadoEn" to FieldValue.serverTimestamp(),
                                "actualizadoEl" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                    movidos += tanda.size
                    onProgreso(Progreso(movidos, movidos))
                }
                sedes++
            }
            FarmadonPaths.categorias(db, cid).document(origen.id).delete().await()
        } catch (e: Exception) {
            Log.e(TAG, "Mover categoría falló tras $movidos movidos: ${e.message}", e)
            throw IllegalStateException(
                "Se movieron $movidos productos y falló el resto (${e.message ?: "falla de red"}). Puedes reintentar: lo ya movido no se duplica.",
                e
            )
        }
        return Resultado(movidos, sedes)
    }

    /**
     * Renombra dentro de la misma llave: cambia el texto mostrado del diccionario
     * y de todos sus vinculados, por todas las sedes, por tandas con progreso.
     */
    suspend fun renombrarTexto(
        categoria: CategoriaProducto,
        nombreNuevo: String,
        onProgreso: (Progreso) -> Unit = {}
    ): Resultado {
        val cid = clienteId()
        if (cid.isBlank()) throw IllegalStateException("No hay una farmacia activa.")
        if (nombreNuevo.isBlank()) throw IllegalArgumentException("Escribe el nombre nuevo de la categoría.")
        var movidos = 0
        var sedes = 0
        try {
            FarmadonPaths.categorias(db, cid).document(categoria.id)
                .update("nombre", nombreNuevo).await()
            for (sid in listarSucursales()) {
                val inv = FarmadonPaths.inventario(db, cid, sid)
                val porId = inv.whereEqualTo("categoriaId", categoria.id).get().await().documents
                val porNombre = inv.whereEqualTo("categoriaNombre", categoria.nombre).get().await().documents
                val docs = (porId + porNombre).distinctBy { it.id }
                for (tanda in docs.chunked(TAMANO_TANDA)) {
                    val batch = db.batch()
                    tanda.forEach { doc ->
                        batch.update(
                            inv.document(doc.id),
                            mapOf(
                                "categoriaNombre" to nombreNuevo,
                                "categoriaPrincipal" to nombreNuevo,
                                "categoriasLista" to listOf(nombreNuevo),
                                "actualizadoEn" to FieldValue.serverTimestamp(),
                                "actualizadoEl" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                    movidos += tanda.size
                    onProgreso(Progreso(movidos, movidos))
                }
                sedes++
            }
        } catch (e: Exception) {
            Log.e(TAG, "Renombrar falló tras $movidos: ${e.message}", e)
            throw IllegalStateException(
                "Se actualizaron $movidos productos y falló el resto (${e.message ?: "falla de red"}). Puedes reintentar.",
                e
            )
        }
        return Resultado(movidos, sedes)
    }

    /** Crea el destino si no existe (para CrearYMover) y devuelve su canónico. */
    suspend fun asegurarDestino(llaveNueva: String, canonico: String): CategoriaProducto {
        val cid = clienteId()
        if (cid.isBlank()) throw IllegalStateException("No hay una farmacia activa.")
        val ref = FarmadonPaths.categorias(db, cid).document(llaveNueva)
        val snap = ref.get().await()
        if (snap.exists()) {
            val nombre = snap.getString("nombre")?.trim().orEmpty().ifBlank { canonico }
            return CategoriaProducto(id = llaveNueva, nombre = nombre)
        }
        ref.set(
            mapOf(
                "id" to llaveNueva,
                "nombre" to canonico,
                "creadoEn" to FieldValue.serverTimestamp()
            )
        ).await()
        return CategoriaProducto(id = llaveNueva, nombre = canonico)
    }
}
