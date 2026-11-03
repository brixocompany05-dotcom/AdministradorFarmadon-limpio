package com.app.administradorfarmadon.inventario.compartido.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadCategoria
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

/**
 * Catálogo global de categorías, compartido por todos los clientes.
 *
 * Cualquier farmacia autenticada lee la lista y alimenta el vocabulario
 * creando una categoría nueva. La llave canónica normaliza tildes,
 * mayúsculas y plural: "Analgésicos", "analgesicos" y "Analgésico" son la
 * misma entrada global.
 *
 * La categoría global es el vocabulario compartido; cada farmacia conserva su
 * copia local con la que ya trabajan sus productos, su mantenimiento y sus
 * reportes. Así el nombre se comparte sin mezclar inventarios.
 */
class CategoriaGlobalRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "CategoriaGlobal"
    }

    /**
     * Observa el catálogo global de categorías en vivo.
     *
     * @return Flujo de estados del catálogo.
     */
    fun observarCategoriasGlobalesEstado(): Flow<EstadoCatalogo<CategoriaProducto>> =
        ObservadorCatalogoFirestore.observar(
            consulta = FarmadonPaths.categoriasGlobales(db)
                .orderBy("nombre", Query.Direction.ASCENDING),
            nombreCatalogo = "las categorías globales",
            mapear = { doc ->
                val nombre = doc.getString("nombre")?.trim().orEmpty()
                if (nombre.isBlank()) null else CategoriaProducto(id = doc.id, nombre = nombre)
            }
        )

    /**
     * Crea la categoría global si no existe, con su llave canónica.
     *
     * Dos farmacias que crean la misma categoría escriben el mismo documento;
     * la transacción evita duplicados y devuelve el nombre canónico existente.
     *
     * @param nombre Nombre escrito por la persona.
     * @return Categoría global canónica, o el fallo real de la nube.
     */
    suspend fun crearSiNoExiste(nombre: String, requiereRevision: Boolean = false): Result<CategoriaProducto> {
        val limpio = CatalogoEmpaques.limpiarCategoria(nombre)
        val llave = CatalogoEmpaques.llaveCategoria(limpio)
        if (limpio.isBlank() || llave.isBlank()) {
            return Result.failure(IllegalArgumentException("Escribe el nombre de la categoría."))
        }
        return try {
            val catalogo = leerCatalogo()
            when (val resolucion = IdentidadCategoria.resolver(limpio, catalogo)) {
                is IdentidadCategoria.Resolucion.Existente ->
                    Result.success(resolucion.categoria)

                is IdentidadCategoria.Resolucion.Parecida ->
                    crearCanonica(limpio, llave, requiereRevision = true)

                is IdentidadCategoria.Resolucion.Nueva ->
                    crearCanonica(limpio, llave, requiereRevision)
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo resolver la categoría global: ${e.message}")
            Result.failure(e)
        }
    }

    /** Catálogo global actual, para resolver identidad antes de escribir. */
    private suspend fun leerCatalogo(): List<CategoriaProducto> =
        FarmadonPaths.categoriasGlobales(db).get().await().documents.mapNotNull { doc ->
            val nombre = doc.getString("nombre")?.trim().orEmpty()
            if (nombre.isBlank()) null else CategoriaProducto(id = doc.id, nombre = nombre)
        }

    /** Persiste una categoría ya canonicalizada; el nombre no se reinventa. */
    private suspend fun crearCanonica(
        limpio: String,
        llave: String,
        requiereRevision: Boolean
    ): Result<CategoriaProducto> {
        val ref = FarmadonPaths.categoriasGlobales(db).document(llave)
        return try {
            val creada = db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (snap.exists()) {
                    CategoriaProducto(
                        id = llave,
                        nombre = snap.getString("nombre")?.trim().orEmpty().ifBlank { limpio }
                    )
                } else {
                    tx.set(
                        ref,
                        mapOf(
                            "id" to llave,
                            "nombre" to limpio,
                            "creadoEn" to FieldValue.serverTimestamp(),
                            "requiereRevision" to requiereRevision
                        )
                    )
                    CategoriaProducto(id = llave, nombre = limpio)
                }
            }.await()
            Result.success(creada)
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo alimentar el catálogo global de categorías: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Siembra el catálogo global con las categorías locales y las que aparecen
     * en los productos de una farmacia.
     *
     * No renombra ni borra: solo crea los nombres globales que falten. Es
     * idempotente y best-effort, igual que la semilla de principios activos.
     *
     * @param clienteId Farmacia cuyas categorías se van a sembrar.
     */
    suspend fun sembrarDesdeFarmacia(clienteId: String) {
        if (clienteId.isBlank()) return
        try {
            val nombres = mutableSetOf<String>()
            val locales = FarmadonPaths.categorias(db, clienteId).get().await()
            locales.documents.forEach { doc ->
                doc.getString("nombre")?.trim()?.takeIf { it.isNotBlank() }?.let { nombres.add(it) }
            }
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
                        doc.getString("categoriaNombre")
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?.let { nombres.add(it) }
                    }
                    ultimo = pagina.documents.last()
                    if (pagina.size() < 400) break
                }
            }
            nombres.forEach { nombre -> crearSiNoExiste(nombre) }
            Log.d(TAG, "Semilla de categorías globales: ${nombres.size} nombres revisados.")
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo sembrar el catálogo global de categorías: ${e.message}")
        }
    }
}
