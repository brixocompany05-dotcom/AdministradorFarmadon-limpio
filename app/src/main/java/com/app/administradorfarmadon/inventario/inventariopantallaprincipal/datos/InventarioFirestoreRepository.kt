package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.BusquedaTokensHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Repositorio Oficial de Inventario en Cloud Firestore (Multi-Tenant).
 * Fuente íšnica de Verdad: escucha cambios en tiempo real (<50ms) de la colección:
 * farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sucursalId}/inventario
 *
 * R1 Aislamiento: toda lectura verifica farmaciaId + sucursalId via FarmadonPaths.
 * No escritura aquí: solo lectura paginada reactiva.
 */
class InventarioFirestoreRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "InventarioFirestoreRepo"
    }

    /**
     * Resultado paginado profesional: lista + cursor para la siguiente página.
     * Contiene PharmProduct (modelo liviano de lista) y MoldeProductos (modelo completo)
     * para cumplir contrato de lectura paginada sin tocar escritura.
     */
    data class PaginaInventario(
        val productos: List<PharmProduct>,
        // Alias completo para contrato MoldeProductos -> misma página, mapeo alternativo
        val productosMolde: List<MoldeProductos> = emptyList(),
        val ultimoDocumento: DocumentSnapshot?,
        val esUltimaPagina: Boolean = false
    )

    /**
     * Observa inventario paginado en tiempo real con aislamiento estricto por farmacia.
     *
     * Contrato solicitado:
     * - usar FarmadonPaths.inventario(db, farmaciaId, sucursalId)
     * - query FarmadonPaths.inventario(db, farmaciaId, sucursalId).orderBy("nombre").limit(limit).startAfter(lastDoc)
     * - addSnapshotListener con manejo de error honesto (Log.e + close(error), sin catch vacío)
     * - devuelve Flow<List<MoldeProductos>> y ultimo DocumentSnapshot (envuelto en PaginaInventario)
     *
     * @param farmaciaId tenant dueño de los datos -> R1
     * @param sucursalId sede operativa -> R1
     * @param limit tamaño de página, default 50 profesional
     * @param startAfterDoc cursor del último doc de la página anterior, null para primera página
     */
    fun observarInventarioPaginado(
        farmaciaId: String,
        sucursalId: String,
        limit: Int = 50,
        startAfterDoc: DocumentSnapshot? = null
    ): Flow<PaginaInventario> = callbackFlow {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            trySend(PaginaInventario(emptyList(), emptyList(), null, true))
            close()
            return@callbackFlow
        }

        // Aislamiento intacto: siempre a través de FarmadonPaths
        var query: Query = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
            .orderBy("nombre")
            .limit(limit.toLong())

        // Paginación por cursor: startAfter(lastDoc) solo si hay cursor previo
        if (startAfterDoc != null) {
            query = query.startAfter(startAfterDoc)
        }

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando inventario paginado farmacia=$farmaciaId sucursal=$sucursalId: ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val listaPharm = snapshot.documents.mapNotNull { doc ->
                    ProductoParser.parseToPharm(doc)
                }
                // Mapeo alternativo a MoldeProductos para contrato solicitado Flow<List<MoldeProductos>>
                val listaMolde = snapshot.documents.mapNotNull { doc ->
                    ProductoParser.parseToMolde(doc)
                }
                val ultimo = snapshot.documents.lastOrNull()
                val esUltima = snapshot.size() < limit
                trySend(PaginaInventario(listaPharm, listaMolde, ultimo, esUltima))
            }
        }

        awaitClose {
            listener.remove()
        }
    }

    /**
     * Observa inventario paginado -> variante que expone directamente Flow<Pair<List<MoldeProductos>, DocumentSnapshot?>>
     * para cumplir literalmente "devuelve Flow<List<MoldeProductos>> y ultimo DocumentSnapshot".
     * Envuelve PaginaInventario para compatibilidad estricta con el contrato del issue.
     */
    fun observarInventarioPaginadoMolde(
        farmaciaId: String,
        sucursalId: String,
        limit: Int = 50,
        startAfterDoc: DocumentSnapshot? = null
    ): Flow<Pair<List<MoldeProductos>, DocumentSnapshot?>> = callbackFlow {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            trySend(emptyList<MoldeProductos>() to null)
            close()
            return@callbackFlow
        }

        var query: Query = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
            .orderBy("nombre")
            .limit(limit.toLong())

        if (startAfterDoc != null) {
            query = query.startAfter(startAfterDoc)
        }

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando inventario paginado (Molde) farmacia=$farmaciaId sucursal=$sucursalId: ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val listaMolde = snapshot.documents.mapNotNull { doc ->
                    ProductoParser.parseToMolde(doc)
                }
                val ultimo = snapshot.documents.lastOrNull()
                trySend(listaMolde to ultimo)
            }
        }

        awaitClose { listener.remove() }
    }

    /**
     * Observa en tiempo real una lista de productos específicos por sus IDs (R8 Verdad Vigente).
     * Mantiene los productos del buscador y del carrito sincronizados con Firestore al instante
     * cuando otro usuario o terminal agrega presentaciones, actualiza precios o modifica stock.
     */
    fun observarProductosPorIds(
        farmaciaId: String,
        sucursalId: String,
        productoIds: List<String>
    ): Flow<List<MoldeProductos>> = callbackFlow {
        val idsLimpios = productoIds.filter { it.isNotBlank() }.distinct()
        if (farmaciaId.isBlank() || sucursalId.isBlank() || idsLimpios.isEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val chunks = idsLimpios.chunked(30)
        val listeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
        val mapaProductos = java.util.concurrent.ConcurrentHashMap<String, MoldeProductos>()

        for (chunk in chunks) {
            val query = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
                .whereIn(FieldPath.documentId(), chunk)

            val reg = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando productos por IDs: ${error.message}", error)
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    for (change in snapshot.documentChanges) {
                        val doc = change.document
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                mapaProductos.remove(doc.id)
                            }
                            else -> {
                                val molde = ProductoParser.parseToMolde(doc)
                                if (molde != null) {
                                    mapaProductos[doc.id] = molde
                                }
                            }
                        }
                    }
                    trySend(mapaProductos.values.toList())
                }
            }
            listeners.add(reg)
        }

        awaitClose {
            listeners.forEach { it.remove() }
        }
    }

    /**
     * Observa en tiempo real una lista de productos específicos devolviendo PharmProduct (R8 Verdad Vigente).
     * Mantiene los productos de la orden/workspace de compras sincronizados con Firestore al instante
     * ante ventas en caja, usando deltas (documentChanges) sin re-mapear documentos que no cambiaron.
     */
    fun observarProductosPharmPorIds(
        farmaciaId: String,
        sucursalId: String,
        productoIds: List<String>
    ): Flow<List<PharmProduct>> = callbackFlow {
        val idsLimpios = productoIds.filter { it.isNotBlank() }.distinct()
        if (farmaciaId.isBlank() || sucursalId.isBlank() || idsLimpios.isEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val chunks = idsLimpios.chunked(30)
        val listeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
        val mapaProductos = java.util.concurrent.ConcurrentHashMap<String, PharmProduct>()

        for (chunk in chunks) {
            val query = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
                .whereIn(FieldPath.documentId(), chunk)

            val reg = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando productos Pharm por IDs: ${error.message}", error)
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    for (change in snapshot.documentChanges) {
                        val doc = change.document
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                mapaProductos.remove(doc.id)
                            }
                            else -> {
                                val pharm = ProductoParser.parseToPharm(doc)
                                if (pharm != null) {
                                    mapaProductos[doc.id] = pharm
                                }
                            }
                        }
                    }
                    trySend(mapaProductos.values.toList())
                }
            }
            listeners.add(reg)
        }

        awaitClose {
            listeners.forEach { it.remove() }
        }
    }

    /**
     * Observa en tiempo real los productos asignados a un proveedor específico (R8 Verdad Vigente).
     * Soporta vinculación por proveedorId o por nombre comercial legado.
     * Al salir del detalle del proveedor, la escucha se cancela limpiamente.
     */
    fun observarProductosDeProveedor(
        farmaciaId: String,
        sucursalId: String,
        proveedorId: String,
        proveedorNombre: String
    ): Flow<List<PharmProduct>> = callbackFlow {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || (proveedorId.isBlank() && proveedorNombre.isBlank())) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val inventarioRef = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
        val listeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
        val mapaProductos = java.util.concurrent.ConcurrentHashMap<String, PharmProduct>()

        fun registrarQuery(query: Query) {
            val reg = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando productos de proveedor $proveedorNombre: ${error.message}", error)
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    for (change in snapshot.documentChanges) {
                        val doc = change.document
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                mapaProductos.remove(doc.id)
                            }
                            else -> {
                                val pharm = ProductoParser.parseToPharm(doc)
                                if (pharm != null) {
                                    mapaProductos[doc.id] = pharm
                                }
                            }
                        }
                    }
                    trySend(mapaProductos.values.toList())
                }
            }
            listeners.add(reg)
        }

        if (proveedorId.isNotBlank()) {
            registrarQuery(inventarioRef.whereEqualTo("proveedorId", proveedorId))
        } else if (proveedorNombre.isNotBlank()) {
            registrarQuery(inventarioRef.whereEqualTo("proveedor", proveedorNombre.trim()))
        }

        awaitClose {
            listeners.forEach { it.remove() }
        }
    }

    /**
     * Variante paginable silenciosa para búsqueda -> mismo contrato prefix pero con cursor.
     * UI nunca ve páginas; ViewModel acumula lote a lote internamente.
     */
    suspend fun buscarInventarioPaginado(
        farmaciaId: String,
        sucursalId: String,
        texto: String,
        limit: Int = 50,
        startAfterDoc: DocumentSnapshot? = null
    ): PaginaInventario {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            return PaginaInventario(emptyList(), emptyList(), null, true)
        }
        val textoLower = texto.trim().lowercase()
        if (textoLower.isBlank()) {
            return PaginaInventario(emptyList(), emptyList(), null, true)
        }
        val textoSinAcentos = BusquedaTokensHelper.quitarAcentos(textoLower)
        val tokensOriginales = textoLower.split(Regex("\\s+")).filter { it.isNotBlank() }
        val tokensSinAcentos = textoSinAcentos.split(Regex("\\s+")).filter { it.isNotBlank() }
        val tokens = (tokensOriginales + tokensSinAcentos).distinct().take(10)
        if (tokens.isEmpty()) return PaginaInventario(emptyList(), emptyList(), null, true)
        try {
            val inventarioRef = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
            // 1. Búsqueda exacta por código de barras (pistola física o número de código).
            val codigoLimpio = CodigoBarraHelper.limpiar(texto)
            val esBusquedaPorCodigo = codigoLimpio.isNotBlank() &&
                (codigoLimpio.any { it.isDigit() } || codigoLimpio.startsWith("FMD-"))
            if (esBusquedaPorCodigo) {
                val porCodigo = mutableListOf<DocumentSnapshot>()
                val exactoBarras = inventarioRef.whereEqualTo("codigoBarras", codigoLimpio).limit(limit.toLong()).get().await()
                porCodigo.addAll(exactoBarras.documents)
                if (porCodigo.isEmpty()) {
                    val exactoLegacy = inventarioRef.whereEqualTo("codigo", codigoLimpio).limit(limit.toLong()).get().await()
                    porCodigo.addAll(exactoLegacy.documents)
                }
                if (porCodigo.isEmpty()) {
                    val secundarios = inventarioRef.whereArrayContains("codigosSecundarios", codigoLimpio).limit(limit.toLong()).get().await()
                    porCodigo.addAll(secundarios.documents)
                }
                if (porCodigo.isEmpty()) {
                    // CIERRE DEL CIRCUITO ETIQUETA→ESCÁNER (R3): el código de una
                    // presentación vive en el índice atómico (indices_codigos), no como
                    // campo del documento. Sin esta consulta, escanear la etiqueta
                    // impresa de una presentación decía "sin resultados" siendo falso.
                    val refIndice = FarmadonPaths.indicesCodigos(db, farmaciaId, sucursalId).document(codigoLimpio)
                    var productoIdIndice = refIndice.get().await().getString("productoId").orEmpty()
                    if (productoIdIndice.isBlank()) {
                        // Etiqueta derivada de fracción (BASE-B10 / BASE-U1): el índice
                        // vive con el código base; resolver igual que resolverPresentacionPorCodigo.
                        val base = CodigoBarraHelper.baseSinSufijo(codigoLimpio)
                        if (base.isNotBlank() && base != codigoLimpio) {
                            productoIdIndice = FarmadonPaths.indicesCodigos(db, farmaciaId, sucursalId)
                                .document(base).get().await().getString("productoId").orEmpty()
                        }
                    }
                    if (productoIdIndice.isNotBlank()) {
                        val docDelIndice = inventarioRef.document(productoIdIndice).get().await()
                        if (docDelIndice.exists()) porCodigo.add(docDelIndice)
                        // Si el índice apunta a un producto eliminado, se cae a resultados
                        // vacíos con verdad: "sin resultados" (no se muestra un muerto).
                    }
                }
                if (porCodigo.isNotEmpty()) {
                    val distinctById = porCodigo.distinctBy { it.id }
                    val listaPharmCodigo = distinctById.mapNotNull { ProductoParser.parseToPharm(it) }
                        .sortedBy { it.name.lowercase() }
                    val listaMoldeCodigo = distinctById.mapNotNull { ProductoParser.parseToMolde(it) }
                    return PaginaInventario(
                        productos = listaPharmCodigo,
                        productosMolde = listaMoldeCodigo,
                        ultimoDocumento = distinctById.lastOrNull(),
                        esUltimaPagina = true
                    )
                }
            }

            // 2. Búsqueda por nombre/contenido/unidad (tokens), misma lógica previa.
            var query: Query = inventarioRef
            query = if (tokens.size == 1) {
                query.whereArrayContains("busquedaTokens", tokens[0])
            } else {
                query.whereArrayContainsAny("busquedaTokens", tokens)
            }
            // Ordenar por nombre mantiene paginación coherente con lista
            query = query.orderBy("nombre").limit(limit.toLong())
            if (startAfterDoc != null) {
                query = query.startAfter(startAfterDoc)
            }
            val snap = query.get().await()
            var listaPharm = snap.documents.mapNotNull { ProductoParser.parseToPharm(it) }
            var listaMolde = snap.documents.mapNotNull { ProductoParser.parseToMolde(it) }

            var ultimo = snap.documents.lastOrNull()
            var esUltima = snap.size() < limit

            // Búsqueda por prefijo nativo de respaldo si tokens no devolvieron resultados (para documentos antiguos)
            if (listaPharm.isEmpty() && textoLower.isNotBlank()) {
                val textoTrim = texto.trim()
                val variantes = listOf(textoLower, textoTrim, textoTrim.uppercase(), textoTrim.lowercase().replaceFirstChar { it.uppercase() })
                    .filter { it.isNotBlank() }.distinct()
                val docsPorNombre = mutableListOf<DocumentSnapshot>()
                for (variante in variantes) {
                    val snapPrefix = inventarioRef.orderBy("nombre")
                        .startAt(variante)
                        .endAt(variante + "\uf8ff")
                        .limit(limit.toLong())
                        .get().await()
                    docsPorNombre.addAll(snapPrefix.documents)
                    if (docsPorNombre.isNotEmpty()) break
                }
                if (docsPorNombre.isNotEmpty()) {
                    val distinctDocs = docsPorNombre.distinctBy { it.id }
                    listaPharm = distinctDocs.mapNotNull { ProductoParser.parseToPharm(it) }
                    listaMolde = distinctDocs.mapNotNull { ProductoParser.parseToMolde(it) }
                    ultimo = distinctDocs.lastOrNull()
                    esUltima = distinctDocs.size < limit
                }
            }

            return PaginaInventario(listaPharm, listaMolde, ultimo, esUltima)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error buscarInventarioPaginado farmacia=$farmaciaId sucursal=$sucursalId texto=$textoLower tokens=$tokens: ${e.message}", e)
            throw e
        }
    }

    data class ResultadoBusquedaCompleta(
        val productos: List<MoldeProductos> = emptyList(),
        val truncada: Boolean = false
    )

    /**
     * Trae el stock y precio vivos en un solo viaje paralelo por cada 10 productos (chunks de 10).
     * R3: si cualquier lote falla (red/servidor) se devuelve failure con la causa real;
     * jamás un mapa vacío silencioso que parezca "sin stock".
     */
    suspend fun obtenerMoldesFrescos(
        farmaciaId: String,
        sucursalId: String,
        ids: List<String>
    ): Result<Map<String, MoldeProductos>> {
        val limpios = ids.distinct().filter { it.isNotBlank() && !it.startsWith("mock_") }
        if (farmaciaId.isBlank() || sucursalId.isBlank() || limpios.isEmpty()) return Result.success(emptyMap())
        return try {
            val mapa = withContext(Dispatchers.IO) {
                limpios.chunked(10).map { chunk ->
                    async {
                        val snap = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
                            .whereIn(FieldPath.documentId(), chunk).get().await()
                        snap.documents.mapNotNull { doc ->
                            try {
                                ProductoParser.parseToMolde(doc)?.let { doc.id to it }
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                }.awaitAll().flatten().toMap()
            }
            Result.success(mapa)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Fallo revalidación rápida: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Búsqueda acumulada en inventario para el POS.
     * Encapsula los cursores de Firebase DocumentSnapshot fuera de la capa de lógica.
     */
    suspend fun buscarTodoLoQueCoincida(
        farmaciaId: String,
        sucursalId: String,
        texto: String,
        maximoResultados: Int = 300
    ): ResultadoBusquedaCompleta {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || texto.trim().isBlank()) {
            return ResultadoBusquedaCompleta()
        }
        val acumulados = LinkedHashMap<String, MoldeProductos>()
        var cursor: DocumentSnapshot? = null
        var truncada = false
        var paginas = 0
        while (paginas < 6) {
            val pagina = buscarInventarioPaginado(
                farmaciaId = farmaciaId,
                sucursalId = sucursalId,
                texto = texto,
                limit = 50,
                startAfterDoc = cursor
            )
            pagina.productosMolde.forEach { acumulados.putIfAbsent(it.indice, it) }
            if (acumulados.size >= maximoResultados) {
                truncada = true
                break
            }
            if (pagina.esUltimaPagina || pagina.ultimoDocumento == null) break
            cursor = pagina.ultimoDocumento
            paginas++
        }
        return ResultadoBusquedaCompleta(acumulados.values.toList(), truncada)
    }

    /**
     * Método legacy sin paginación -> se conserva por compatibilidad pero se recomienda
     * migrar a observarInventarioPaginado para listas grandes.
     * Mantiene addSnapshotListener con manejo honesto (Log.e + close(error)).
     */
    fun observarInventario(clienteId: String, onErrorEscucha: ((String) -> Unit)? = null): Flow<List<PharmProduct>> = callbackFlow {
        if (clienteId.isBlank()) {
            close(IllegalStateException("No hay una farmacia activa para cargar inventario."))
            return@callbackFlow
        }

        val coleccionRef = FarmadonPaths.inventario(db, clienteId, SessionManager.sucursalIdEfectiva)

        val listener = coleccionRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando inventario Firestore: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val lista = snapshot.documents.mapNotNull { doc ->
                    ProductoParser.parseToPharm(doc)
                }
                trySend(lista)
            }
        }

        awaitClose {
            listener.remove()
        }
    }

    data class MetricasGlobalesInventario(
        val totalProductos: Int = 0,
        val totalActivos: Int = 0,
        val valorTotal: Double = 0.0,
        val stockBajoConteo: Int = 0,
        val porVencerConteo: Int = 0
    )

    /**
     * Consulta atómica agregada en Google Cloud Firestore:
     * Obtiene el conteo exacto de los 1,000+ productos de toda la sede en 1 sola llamada escalar (sin descargar documentos).
     */
    suspend fun obtenerMetricasGlobales(
        farmaciaId: String,
        sucursalId: String
    ): MetricasGlobalesInventario {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return MetricasGlobalesInventario()
        return try {
            val invRef = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
            val total = invRef.count().get(com.google.firebase.firestore.AggregateSource.SERVER).await().count.toInt()
            val countActivos = invRef.whereEqualTo("activo", true).count().get(com.google.firebase.firestore.AggregateSource.SERVER).await().count.toInt()

            MetricasGlobalesInventario(
                totalProductos = total,
                totalActivos = countActivos
            )
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo obtener métricas agregadas del servidor: ${e.message}", e)
            throw e
        }
    }

    /**
     * Lectura puntual de TODOS los productos de la sede para el centro de alertas.
     * Las alertas de stock/vencimiento no caben en una página de 50: se leen todos
     * los documentos una sola vez (segundo plano) y la alerta se calcula con la
     * verdad completa, jamás solo con las páginas visibles.
     */
    suspend fun leerTodosLosProductos(
        farmaciaId: String,
        sucursalId: String
    ): List<PharmProduct> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return emptyList()
        val snapshot = FarmadonPaths.inventario(db, farmaciaId, sucursalId).get().await()
        return snapshot.documents.mapNotNull { ProductoParser.parseToPharm(it) }
    }

    /**
     * Métricas completas y veraces de TODA la sede, sin importar cuántos productos haya.
     * Se leen todos los documentos una sola vez en segundo plano; la lista no depende de
     * esta lectura y responde de inmediato. Solo se pintan valores cuando la lectura terminó.
     */
    suspend fun obtenerMetricasCompletas(
        farmaciaId: String,
        sucursalId: String
    ): MetricasGlobalesInventario {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return MetricasGlobalesInventario()
        val invRef = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
        val snapshot = invRef.get().await()
        val productos = snapshot.documents.mapNotNull { ProductoParser.parseToPharm(it) }
        val total = productos.size
        val activos = productos.count { it.activo }
        val valorTotal = productos.sumOf { it.totalValue }
        val hoy = HoraServidor.ahoraMs()
        val stockBajo = productos.count {
            it.status == "Stock bajo" || it.status == "Agotado" ||
                (it.minStock > 0 && (it.stockFisico <= it.minStock || it.stock <= it.minStock))
        }
        val porVencer = productos.count {
            (it.stockFisico > 0.001 || it.stock > 0 || it.stockBloqueado > 0) && it.expiryDate != "—" && (
                it.status == "Por vencer" ||
                (it.expiryTimestamp in hoy..(hoy + it.diasAlertaVencimiento.toLong().coerceIn(15L, 365L) * 86_400_000L))
            )
        }
        return MetricasGlobalesInventario(
            totalProductos = total,
            totalActivos = activos,
            valorTotal = valorTotal,
            stockBajoConteo = stockBajo,
            porVencerConteo = porVencer
        )
    }
}
