package com.app.administradorfarmadon.inventario.compartido.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Diccionario propio de categorías de la sede en Cloud Firestore (Multi-Tenant).
 * Una categoría por llave (nombre normalizado): tildes, mayúsculas o plural
 * jamás crean duplicados. El producto guarda categoriaId + nombre canónico.
 */
class CategoriaRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "CategoriaRepository"

        /**
         * Resuelve o crea la categoría DENTRO de la transacción del guardado.
         * La primera llave candidata que exista gana (su nombre canónico manda);
         * si no existe ninguna, se crea con el nombre limpio. Atómico: dos
         * terminales creando "Cremas" a la vez terminan con una sola.
         */
        fun resolverOCrearEnTransaccion(
            tx: Transaction,
            db: FirebaseFirestore,
            farmaciaId: String,
            nombreLimpio: String
        ): Pair<String, String> {
            val limpio = CatalogoEmpaques.limpiarCategoria(nombreLimpio)
            require(limpio.isNotBlank()) { "Elige la categoría del producto (es obligatoria)." }
            val ref = FarmadonPaths.categorias(db, farmaciaId)
            for (llave in CatalogoEmpaques.llavesCandidatas(limpio)) {
                val snap = tx.get(ref.document(llave))
                if (snap.exists()) {
                    val canonico = snap.getString("nombre")?.trim().orEmpty().ifBlank { limpio }
                    return Pair(llave, canonico)
                }
            }
            val llaveNueva = CatalogoEmpaques.llaveCategoria(limpio)
            tx.set(
                ref.document(llaveNueva),
                mapOf(
                    "id" to llaveNueva,
                    "nombre" to limpio,
                    "creadoEn" to FieldValue.serverTimestamp()
                )
            )
            return Pair(llaveNueva, limpio)
        }
    }

    private fun getClienteId(): String {
        return SessionManager.clienteIdGarantizado
    }

    fun observarCategorias(onErrorEscucha: ((String) -> Unit)? = null): Flow<List<CategoriaProducto>> = callbackFlow {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) {
            close(IllegalStateException("No hay una farmacia activa para cargar categorías."))
            return@callbackFlow
        }

        val ref = FarmadonPaths.categorias(db, clienteId)
            .orderBy("nombre", Query.Direction.ASCENDING)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando categorias: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                close(error)
                return@addSnapshotListener
            }

            val lista = snapshot?.documents?.mapNotNull { doc ->
                val nombre = doc.getString("nombre")?.trim().orEmpty()
                if (nombre.isBlank()) null else CategoriaProducto(id = doc.id, nombre = nombre)
            } ?: emptyList()
            trySend(lista)
        }

        awaitClose { listener.remove() }
    }
}
