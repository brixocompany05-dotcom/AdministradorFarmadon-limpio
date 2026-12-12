package com.app.administradorfarmadon.inventario.compartido.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.tasks.await

/**
 * Categoría resuelta dentro de una transacción, antes de escribir nada.
 *
 * Firestore exige que todas las lecturas de una transacción ocurran antes de
 * la primera escritura. Por eso la resolución devuelve esta decisión pura y
 * el llamador escribe la categoría recién después de su última lectura.
 *
 * @param id Llave canónica del documento de categoría.
 * @param nombre Nombre visible que se guardará en la ficha.
 * @param esNueva true si la categoría aún no existía y hay que crearla.
 */
data class CategoriaResuelta(
    val id: String,
    val nombre: String,
    val esNueva: Boolean
)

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
         * Resuelve la categoría DENTRO de la transacción del guardado, sin
         * escribir todavía.
         *
         * Si la ficha ya sabe cuál es la categoría real (id resuelto contra el
         * diccionario de la farmacia), se usa ese id y se lee su nombre vivo:
         * una categoría renombrada conserva su id, así que resolver por id es
         * la única forma de no crear una gemela. Si no hay id, o el documento
         * ya no existe, se prueban las llaves candidatas (la primera que exista
         * gana, su nombre canónico manda); si no existe ninguna, se devuelve la
         * llave nueva para crearla después de la última lectura de la
         * transacción.
         *
         * @param tx Transacción del guardado.
         * @param db Instancia de Firestore.
         * @param farmaciaId Farmacia dueña del diccionario.
         * @param nombreLimpio Categoría tal como la escribió la persona.
         * @param idSugerido Id real de la categoría ya resuelta (vacío si es nueva).
         * @return Categoría existente o la decisión de crearla.
         */
        fun resolverEnTransaccion(
            tx: Transaction,
            db: FirebaseFirestore,
            farmaciaId: String,
            nombreLimpio: String,
            idSugerido: String = ""
        ): CategoriaResuelta {
            val limpio = CatalogoEmpaques.limpiarCategoria(nombreLimpio)
            require(limpio.isNotBlank()) { "Elige la categoría del producto (es obligatoria)." }
            val ref = FarmadonPaths.categorias(db, farmaciaId)
            val visitadas = mutableSetOf<String>()
            // Camino exacto: la ficha trae el id de la categoría que ya eligió.
            // Se lee su nombre vivo dentro del candado para no guardar un
            // nombre viejo si otra persona la renombró.
            if (idSugerido.isNotBlank()) {
                visitadas += idSugerido
                val snapId = tx.get(ref.document(idSugerido))
                if (snapId.exists()) {
                    val canonico = snapId.getString("nombre")?.trim().orEmpty().ifBlank { limpio }
                    return CategoriaResuelta(id = idSugerido, nombre = canonico, esNueva = false)
                }
                Log.w(TAG, "La categoría sugerida '$idSugerido' ya no existe; se resuelve por llave.")
            }
            for (llave in CatalogoEmpaques.llavesCandidatas(limpio)) {
                // Una misma categoría no se lee dos veces en la transacción:
                // si otra terminal la escribe entre las dos lecturas, Firestore
                // aborta con "Document version changed between two reads".
                if (!visitadas.add(llave)) continue
                val snap = tx.get(ref.document(llave))
                if (snap.exists()) {
                    val canonico = snap.getString("nombre")?.trim().orEmpty().ifBlank { limpio }
                    return CategoriaResuelta(id = llave, nombre = canonico, esNueva = false)
                }
            }
            val llaveNueva = CatalogoEmpaques.llaveCategoria(limpio)
            return CategoriaResuelta(id = llaveNueva, nombre = limpio, esNueva = true)
        }

        /**
         * Escribe la categoría resuelta, solo si es nueva.
         *
         * Se llama al final de la transacción, cuando ya no quedan lecturas
         * pendientes. El id es la llave canónica: dos terminales que creen la
         * misma categoría escriben el mismo documento y no duplican.
         *
         * @param tx Transacción del guardado.
         * @param db Instancia de Firestore.
         * @param farmaciaId Farmacia dueña del diccionario.
         * @param categoria Resultado de [resolverEnTransaccion].
         */
        fun escribirCategoriaEnTransaccion(
            tx: Transaction,
            db: FirebaseFirestore,
            farmaciaId: String,
            categoria: CategoriaResuelta
        ) {
            if (!categoria.esNueva) return
            tx.set(
                FarmadonPaths.categorias(db, farmaciaId).document(categoria.id),
                mapOf(
                    "id" to categoria.id,
                    "nombre" to categoria.nombre,
                    "creadoEn" to FieldValue.serverTimestamp()
                )
            )
        }
    }

    private fun getClienteId(): String {
        return SessionManager.clienteIdGarantizado
    }

    /**
     * Estado vivo del diccionario de categorías para la pantalla.
     *
     * Primero entrega lo que haya en la caché local (sin pantalla vacía) y
     * después la verdad del servidor. Si la red falla, [ObservadorCatalogoFirestore]
     * se reconecta solo: la pantalla no ofrece ningún "Reintentar".
     *
     * @return Flujo de estados (Cargando / Disponible / SinAcceso).
     */
    fun observarCategoriasEstado(): Flow<EstadoCatalogo<CategoriaProducto>> {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) {
            return flowOf(
                EstadoCatalogo.SinAcceso("No hay una farmacia activa para cargar las categorías.")
            )
        }
        return ObservadorCatalogoFirestore.observar(
            consulta = FarmadonPaths.categorias(db, clienteId)
                .orderBy("nombre", Query.Direction.ASCENDING),
            nombreCatalogo = "las categorías",
            mapear = { doc ->
                val nombre = doc.getString("nombre")?.trim().orEmpty()
                if (nombre.isBlank()) null else CategoriaProducto(id = doc.id, nombre = nombre)
            }
        )
    }

    /**
     * Compatibilidad para las pantallas que ya consumen una lista plana.
     *
     * Emite la lista en cada lectura (incluida la de caché) y, ante un error
     * definitivo, avisa por [onErrorEscucha] y termina con la causa, igual que
     * antes. Las pantallas nuevas deben usar [observarCategoriasEstado] para
     * poder mostrar el esqueleto y distinguir "no hay" de "no pude leer".
     *
     * @param onErrorEscucha Aviso opcional con el mensaje humano del error.
     * @return Flujo de listas de categorías.
     */
    fun observarCategorias(onErrorEscucha: ((String) -> Unit)? = null): Flow<List<CategoriaProducto>> =
        observarCategoriasEstado().transform { estado ->
            when (estado) {
                is EstadoCatalogo.Disponible -> emit(estado.items)
                is EstadoCatalogo.SinAcceso -> {
                    onErrorEscucha?.invoke(estado.mensaje)
                    throw IllegalStateException(estado.mensaje)
                }

                EstadoCatalogo.Cargando -> Unit
            }
        }

    /**
     * Auto-descubre y sincroniza todas las categorías presentes en los productos de la farmacia.
     *
     * Si la farmacia tiene productos con categorías asignadas (en memoria o en Firestore)
     * que aún no están registradas en el catálogo maestro (farmacias/{clienteId}/categorias),
     * las registra de forma atómica e idempotente con su llave canónica.
     *
     * @param clienteId ID de la farmacia activa.
     * @param categoriasSugeridas Nombres de categorías ya cargadas en memoria (ej: de la tabla de inventario).
     */
    suspend fun autoDescubrirCategorias(
        clienteId: String,
        categoriasSugeridas: List<String> = emptyList()
    ) {
        if (clienteId.isBlank()) return
        try {
            val nombresEncontrados = mutableSetOf<String>()
            // 1. Agregar las que ya están en memoria
            categoriasSugeridas.forEach { cat ->
                if (cat.isNotBlank()) nombresEncontrados.add(cat.trim())
            }

            // 2. Consultar productos del inventario de todas las sucursales para descubrir categorías adicionales
            val sedes = mutableSetOf<String>()
            val refSucursales = FarmadonPaths.sucursales(db, clienteId).get().await()
            sedes.addAll(refSucursales.documents.map { it.id })
            val activa = SessionManager.sucursalIdEfectiva
            if (activa.isNotBlank()) {
                sedes.add(activa)
            }
            if (sedes.isEmpty()) {
                sedes.add("principal")
            }

            for (sid in sedes) {
                val invSnap = FarmadonPaths.inventario(db, clienteId, sid)
                    .limit(500)
                    .get().await()
                for (pDoc in invSnap.documents) {
                    val c1 = pDoc.getString("categoriaNombre")?.trim()
                    val c2 = pDoc.getString("categoriaPrincipal")?.trim()
                    val c3 = pDoc.getString("category")?.trim()
                    val cList = (pDoc.get("categoriasLista") as? List<*>)?.mapNotNull { it?.toString()?.trim() } ?: emptyList()
                    (listOfNotNull(c1, c2, c3) + cList).forEach { c ->
                        if (c.isNotBlank()) nombresEncontrados.add(c)
                    }
                }
            }

            // 3. Obtener categorías ya registradas para no sobreescribir ni duplicar
            val refCategorias = FarmadonPaths.categorias(db, clienteId)
            val existentesSnap = refCategorias.get().await()
            val llavesExistentes = existentesSnap.documents.map { it.id }.toSet()

            // 4. Registrar atómicamente en lotes seguros (<= 450) las categorías faltantes
            val faltantes = mutableListOf<Pair<String, String>>()
            for (nombreRaw in nombresEncontrados) {
                val limpio = CatalogoEmpaques.limpiarCategoria(nombreRaw)
                if (limpio.isBlank()) continue
                val llave = CatalogoEmpaques.llaveCategoria(limpio)
                if (llave.isBlank() || llave in llavesExistentes) continue
                faltantes.add(llave to limpio)
            }

            var registradas = 0
            for (chunk in faltantes.chunked(450)) {
                val batch = db.batch()
                for ((llave, limpio) in chunk) {
                    val docRef = refCategorias.document(llave)
                    batch.set(
                        docRef,
                        mapOf(
                            "id" to llave,
                            "nombre" to limpio,
                            "creadoEn" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
                batch.commit().await()
                registradas += chunk.size
            }
            if (registradas > 0) {
                Log.d(TAG, "Se auto-descubrieron y registraron $registradas categorías nuevas en el catálogo.")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Auto-descubrimiento de categorías no crítico: ${e.message}")
        }
    }
}
