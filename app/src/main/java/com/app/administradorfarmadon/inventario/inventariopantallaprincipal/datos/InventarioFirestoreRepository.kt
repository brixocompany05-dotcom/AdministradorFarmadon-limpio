package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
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
import com.google.firebase.firestore.Source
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
 * Fuente única de Verdad: escucha cambios en tiempo real (<50ms) de la colección:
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

        /**
         * Tamaño de cada página interna al recorrer la sede (métricas y alertas).
         * La verdad sigue completa (se recorre todo), pero de a tandas acotadas.
         */
        internal const val TAMANO_PAGINA_SEDE = 500

        /**
         * Registra una ficha que no se pudo leer y devuelve nulo para soltarla.
         * El conteo vive en [omitidos]; el aviso honesto lo da avisarMoldesOmitidos.
         *
         * @param omitidos contador compartido de fichas no entendidas.
         * @return siempre nulo (el documento se suelta, pero contado).
         */
        internal fun contarMoldeOmitido(omitidos: java.util.concurrent.atomic.AtomicInteger): Nothing? {
            omitidos.incrementAndGet()
            return null
        }

        /**
         * Arma el aviso honesto cuando hay fichas que no se pudieron leer.
         *
         * @param omitidos cantidad de documentos que no se entendieron.
         * @return texto para la persona, o nulo si no hubo omitidos.
         */
        internal fun mensajeMoldesOmitidos(omitidos: Int): String? = when {
            omitidos <= 0 -> null
            omitidos == 1 -> "1 producto no se pudo leer; se muestran los demás."
            else -> "$omitidos productos no se pudieron leer; se muestran los demás."
        }

        /**
         * Avisa cuántas fichas no se pudieron leer: queda en el registro y se
         * informa a quien llamó para que lo muestre en pantalla. Si no hubo
         * omitidos, no hace nada.
         *
         * @param omitidos cantidad de documentos que no se entendieron.
         * @param onMoldesOmitidos aviso opcional con el conteo para la pantalla.
         */
        internal fun avisarMoldesOmitidos(omitidos: Int, onMoldesOmitidos: ((Int) -> Unit)?) {
            val mensaje = mensajeMoldesOmitidos(omitidos) ?: return
            Log.w(TAG, mensaje)
            onMoldesOmitidos?.invoke(omitidos)
        }

        /**
         * Tope por defecto de la búsqueda acumulada del mostrador: cuántas
         * fichas trae como máximo si quien llama no pide otro tope.
         */
        internal const val TOPE_DEFECTO_BUSQUEDA = 300

        /**
         * Páginas que como máximo recorre la búsqueda acumulada antes de
         * declararse parcial: 6 páginas de 50 cubren el tope por defecto.
         */
        internal const val MAXIMO_PAGINAS_BUSQUEDA = 6

        /**
         * Tamaño de cada página interna de la búsqueda acumulada.
         */
        internal const val TAMANO_PAGINA_BUSQUEDA = 50

        /**
         * Lee la ficha liviana de un documento sin lanzar nunca (R25).
         *
         * Dueña única de la lectura segura para la lista: si el documento no
         * existe o trae un formato que no se entiende, devuelve nulo y quien
         * llama cuenta la ficha con [contarMoldeOmitido] en vez de soltarla
         * en silencio.
         *
         * @param doc documento tal como llegó de la nube.
         * @return ficha liviana lista para la lista, o nulo si no se entendió.
         */
        internal fun leerFichaLiviana(doc: DocumentSnapshot): PharmProduct? =
            try {
                ProductoParser.parseToPharm(doc)
            } catch (_: Exception) {
                null
            }

        /**
         * Lee la ficha completa de un documento sin lanzar nunca (R25).
         *
         * Dueña única de la lectura segura para el detalle y el mostrador:
         * si el documento no existe o trae un formato que no se entiende,
         * devuelve nulo y quien llama cuenta la ficha con [contarMoldeOmitido].
         *
         * @param doc documento tal como llegó de la nube.
         * @return ficha completa, o nulo si no se entendió.
         */
        internal fun leerFichaMolde(doc: DocumentSnapshot): MoldeProductos? =
            try {
                ProductoParser.parseToMolde(doc)
            } catch (_: Exception) {
                null
            }

        /**
         * Convierte una tanda de documentos a fichas livianas contando las
         * ilegibles (R25: una sola dueña del conteo).
         *
         * Cada documento que no se entiende se cuenta una vez con
         * [contarMoldeOmitido] y se suelta; el aviso honesto lo da
         * [avisarMoldesOmitidos] al cerrar la lectura.
         *
         * @param docs documentos tal como llegaron de la nube.
         * @param omitidos contador compartido de fichas no entendidas.
         * @return fichas livianas que sí se entendieron, en el mismo orden.
         */
        internal fun mapearTandaLiviana(
            docs: List<DocumentSnapshot>,
            omitidos: java.util.concurrent.atomic.AtomicInteger
        ): List<PharmProduct> =
            docs.mapNotNull { leerFichaLiviana(it) ?: contarMoldeOmitido(omitidos) }

        /**
         * Convierte una tanda de documentos a fichas completas contando las
         * ilegibles (R25: una sola dueña del conteo).
         *
         * Cada documento que no se entiende se cuenta una vez con
         * [contarMoldeOmitido] y se suelta; el aviso honesto lo da
         * [avisarMoldesOmitidos] al cerrar la lectura.
         *
         * @param docs documentos tal como llegaron de la nube.
         * @param omitidos contador compartido de fichas no entendidas.
         * @return fichas completas que sí se entendieron, en el mismo orden.
         */
        internal fun mapearTandaMolde(
            docs: List<DocumentSnapshot>,
            omitidos: java.util.concurrent.atomic.AtomicInteger
        ): List<MoldeProductos> =
            docs.mapNotNull { leerFichaMolde(it) ?: contarMoldeOmitido(omitidos) }

        /**
         * Convierte una tanda de documentos a sus dos fichas (liviana para la
         * lista y completa para el detalle) contando cada ilegible una sola
         * vez (R25: una sola dueña del conteo).
         *
         * Un documento se cuenta como omitido solo cuando no produce ninguna
         * ficha usable en ninguna de las dos listas; si una de las dos lecturas
         * sí lo entiende, la ficha se muestra en esa lista y no se cuenta.
         * El aviso honesto lo da [avisarMoldesOmitidos] al cerrar la lectura.
         *
         * @param docs documentos tal como llegaron de la nube.
         * @param omitidos contador compartido de fichas no entendidas.
         * @return par con las fichas livianas y las completas entendidas.
         */
        internal fun mapearTandaLivianaYMolde(
            docs: List<DocumentSnapshot>,
            omitidos: java.util.concurrent.atomic.AtomicInteger
        ): Pair<List<PharmProduct>, List<MoldeProductos>> {
            val livianas = ArrayList<PharmProduct>(docs.size)
            val moldes = ArrayList<MoldeProductos>(docs.size)
            for (doc in docs) {
                val liviana = leerFichaLiviana(doc)
                val molde = leerFichaMolde(doc)
                if (liviana == null && molde == null) {
                    contarMoldeOmitido(omitidos)
                } else {
                    if (liviana != null) livianas.add(liviana)
                    if (molde != null) moldes.add(molde)
                }
            }
            return livianas to moldes
        }

        /**
         * Acumula las páginas de una búsqueda hasta el tope pedido y dice la
         * verdad sobre si el resultado está completo (R25: una sola dueña de
         * la decisión "parcial o completo").
         *
         * Recorre páginas con el cursor que cada página devuelve, sin repetir
         * fichas (por índice) y sumando las fichas no entendidas de cada
         * página. El resultado se marca parcial ([ResultadoBusquedaCompleta.truncada])
         * siempre que la última página no confirmó que era la final: por tope
         * alcanzado con más pendientes, por techo de recorrido, o porque se
         * perdió el cursor. Solo cuando la última página confirma que era la
         * final el resultado se declara completo.
         *
         * Es pura respecto a la nube (recibe cómo traer cada página), por eso
         * se prueba sin Firestore.
         *
         * @param tope cuántas fichas como máximo se acumulan (mínimo 1).
         * @param maximoPaginas cuántas páginas como máximo se recorren.
         * @param traerPagina trae una página dado el cursor anterior (nulo al inicio).
         * @param onProgreso aviso opcional tras cada página (lista acumulada en orden de llegada,
         * página final o no). El llamante lo descarta por generación si llegó tarde; el retorno
         * sigue siendo el autoritativo (tope y marca de parcial).
         * @return hallazgo con las fichas, la marca de parcial y los conteos.
         */
        internal suspend fun acumularPaginasBusqueda(
            tope: Int,
            maximoPaginas: Int = MAXIMO_PAGINAS_BUSQUEDA,
            traerPagina: suspend (cursor: DocumentSnapshot?) -> PaginaInventario,
            onProgreso: ((List<MoldeProductos>, Boolean) -> Unit)? = null
        ): ResultadoBusquedaCompleta {
            val limite = tope.coerceAtLeast(1)
            val techoPaginas = maximoPaginas.coerceAtLeast(1)
            val acumulados = LinkedHashMap<String, MoldeProductos>()
            var omitidos = 0
            var cursor: DocumentSnapshot? = null
            var ultimaFueFinal = false
            var paginas = 0
            while (paginas < techoPaginas) {
                val pagina = traerPagina(cursor)
                omitidos += pagina.moldesOmitidos
                pagina.productosMolde.forEach { acumulados.putIfAbsent(it.indice, it) }
                ultimaFueFinal = pagina.esUltimaPagina
                onProgreso?.invoke(acumulados.values.toList(), ultimaFueFinal)
                if (acumulados.size >= limite) break
                if (pagina.esUltimaPagina || pagina.ultimoDocumento == null) break
                cursor = pagina.ultimoDocumento
                paginas++
            }
            return ResultadoBusquedaCompleta(
                productos = acumulados.values.toList(),
                truncada = !ultimaFueFinal,
                maximoPedido = limite,
                moldesOmitidos = omitidos
            )
        }

        /**
         * Dice si un producto está en stock bajo con la misma regla de la lista:
         * lo dice su estado, o su existencia no alcanza el mínimo pedido.
         *
         * @param producto ficha liviana del producto.
         * @return true si hay que contarlo como stock bajo.
         */
        internal fun esStockBajo(producto: PharmProduct): Boolean =
            producto.status == "Stock bajo" || producto.status == "Agotado" ||
                (producto.minStock > 0 &&
                    (producto.stockFisico < producto.minStock.toDouble() - 0.001 ||
                        producto.stock < producto.minStock))

        /**
         * Dice si un producto con existencia está por vencer con la misma regla
         * de la lista: lo dice su estado, o su vencimiento cae en la ventana
         * de aviso que pidió el dueño (entre 15 y 365 días).
         *
         * @param producto ficha liviana del producto.
         * @param hoyMs ahora del servidor en milisegundos.
         * @return true si hay que contarlo como por vencer.
         */
        internal fun esPorVencer(producto: PharmProduct, hoyMs: Long): Boolean =
            (producto.stockFisico > 0.001 || producto.stock > 0 || producto.stockBloqueado > 0) &&
                producto.expiryDate != "—" && (
                producto.status == "Por vencer" ||
                    (producto.expiryTimestamp in hoyMs..(hoyMs + producto.diasAlertaVencimiento.coerceIn(AlertaVencimiento.DIAS_AVISO_MINIMO, AlertaVencimiento.DIAS_AVISO_MAXIMO).toLong() * 86_400_000L))
                )

        /**
         * Mensaje canónico cuando falta la farmacia o la sede (R1): el mismo en
         * todos los caminos de lectura para que ningún aviso mienta distinto.
         */
        internal const val MENSAJE_SIN_CONTEXTO_SEDE = "No hay sesión de farmacia activa."

        /**
         * Dueña única que valida el contexto de farmacia y sede antes de leer (R25).
         *
         * Si falta la farmacia o la sede, registra la causa y devuelve la falla
         * honesta que el camino debe propagar (cerrar su Flow con error, lanzar o
         * devolver Result.failure): jamás una página vacía con cierre normal (F6/R19).
         * Si el contexto existe, devuelve nulo y el camino sigue su curso.
         *
         * @param farmaciaId dueño de los datos (R1).
         * @param sucursalId sede operativa (R1).
         * @param camino nombre del camino que pide la validación (para el registro).
         * @return la falla honesta si falta contexto, o nulo si se puede leer.
         */
        internal fun fallaSinContextoSede(farmaciaId: String, sucursalId: String, camino: String): IllegalStateException? {
            if (farmaciaId.isBlank() || sucursalId.isBlank()) {
                Log.w(TAG, "Lectura $camino detenida sin farmacia/sede (R1): no se finge vacío.")
                return IllegalStateException(MENSAJE_SIN_CONTEXTO_SEDE)
            }
            return null
        }
    }

    /**
     * Resultado paginado profesional: lista + cursor para la siguiente página.
     * Contiene PharmProduct (modelo liviano de lista) y MoldeProductos (modelo completo)
     * para cumplir contrato de lectura paginada sin tocar escritura.
     * moldesOmitidos dice cuántas fichas de esta página no se pudieron leer y
     * se soltaron: la página nunca finge que trajo todo si soltó alguna.
     */
    data class PaginaInventario(
        val productos: List<PharmProduct>,
        // Alias completo para contrato MoldeProductos -> misma página, mapeo alternativo
        val productosMolde: List<MoldeProductos> = emptyList(),
        val ultimoDocumento: DocumentSnapshot?,
        val esUltimaPagina: Boolean = false,
        val moldesOmitidos: Int = 0
    )

    /**
     * Comprueba si el acceso "Traer catálogo de otra sede" tiene sentido.
     *
     * Solo responde true cuando existe al menos otra sede y alguna de esas
     * sedes tiene al menos una ficha en su inventario. La lectura es puntual y
     * acotada: una consulta a la lista de sedes y, como máximo, una ficha por
     * sede. Nunca abre escuchas ni descarga el catálogo completo de otra sede.
     *
     * Si la persona no puede leer otras sedes, devuelve false sin romper la
     * pantalla: el botón simplemente no se ofrece.
     *
     * @param farmaciaId Farmacia dueña.
     * @param sucursalActual Sede que se está viendo.
     * @return true si hay otra sede con al menos un producto.
     */
    suspend fun hayOtraSedeConProductos(
        farmaciaId: String,
        sucursalActual: String
    ): Boolean {
        if (farmaciaId.isBlank() || sucursalActual.isBlank()) return false
        return try {
            val otrasSedes = FarmadonPaths.sucursales(db, farmaciaId)
                .get(Source.SERVER)
                .await()
                .documents
                .map { it.id }
                .filter { it != sucursalActual }
            if (otrasSedes.isEmpty()) return false

            for (sedeId in otrasSedes) {
                val hayProducto = FarmadonPaths.inventario(db, farmaciaId, sedeId)
                    .limit(1)
                    .get(Source.SERVER)
                    .await()
                    .documents
                    .isNotEmpty()
                if (hayProducto) return true
            }
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo comprobar si otra sede tiene productos: ${e.message}", e)
            false
        }
    }

    /**
     * Observa inventario paginado en tiempo real con aislamiento estricto por farmacia.
     *
     * Contrato solicitado:
     * - usar FarmadonPaths.inventario(db, farmaciaId, sucursalId)
     * - query FarmadonPaths.inventario(db, farmaciaId, sucursalId).orderBy("nombre").limit(limit).startAfter(lastDoc)
     * - addSnapshotListener con manejo de error honesto (Log.e + close(error), sin catch vacío)
     * - devuelve Flow<List<MoldeProductos>> y ultimo DocumentSnapshot (envuelto en PaginaInventario)
     * - sin farmacia/sede cierra el Flow con la falla honesta (nunca página vacía)
     * - las fichas que no se entienden se cuentan en PaginaInventario.moldesOmitidos
     *   y se avisan con la dueña (avisarMoldesOmitidos), nunca se sueltan mudas
     *
     * @param farmaciaId tenant dueño de los datos -> R1
     * @param sucursalId sede operativa -> R1
     * @param limit tamaño de página, default 50 profesional
     * @param startAfterDoc cursor del último doc de la página anterior, null para primera página
     * @param onMoldesOmitidos aviso opcional con cuántas fichas no se pudieron leer.
     */
    fun observarInventarioPaginado(
        farmaciaId: String,
        sucursalId: String,
        limit: Int = 50,
        startAfterDoc: DocumentSnapshot? = null,
        onMoldesOmitidos: ((Int) -> Unit)? = null
    ): Flow<PaginaInventario> = callbackFlow {
        fallaSinContextoSede(farmaciaId, sucursalId, "observarInventarioPaginado")?.let { falla ->
            close(falla)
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
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
                // Mapeo alternativo a MoldeProductos para contrato solicitado Flow<List<MoldeProductos>>:
                // una sola pasada cuenta cada ilegible una vez (dueña mapearTandaLivianaYMolde).
                val (listaPharm, listaMolde) = mapearTandaLivianaYMolde(snapshot.documents, omitidos)
                val ultimo = snapshot.documents.lastOrNull()
                val esUltima = snapshot.size() < limit
                avisarMoldesOmitidos(omitidos.get(), onMoldesOmitidos)
                trySend(PaginaInventario(listaPharm, listaMolde, ultimo, esUltima, omitidos.get()))
            }
        }

        awaitClose {
            listener.remove()
        }
    }

    /**
     * Observa en tiempo real una lista de productos específicos por sus IDs (R8 Verdad Vigente).
     * Mantiene los productos del buscador y del carrito sincronizados con Firestore al instante
     * cuando otro usuario o terminal agrega presentaciones, actualiza precios o modifica stock.
     * Sin farmacia/sede cierra con la falla honesta; sin IDs cierra vacío (vacío real).
     * Las fichas que no se entienden se cuentan y se avisan con la dueña
     * (avisarMoldesOmitidos), nunca se sueltan mudas.
     *
     * @param onMoldesOmitidos aviso opcional con cuántas fichas no se pudieron leer.
     */
    fun observarProductosPorIds(
        farmaciaId: String,
        sucursalId: String,
        productoIds: List<String>,
        onMoldesOmitidos: ((Int) -> Unit)? = null
    ): Flow<List<MoldeProductos>> = callbackFlow {
        val idsLimpios = productoIds.filter { it.isNotBlank() }.distinct()
        fallaSinContextoSede(farmaciaId, sucursalId, "observarProductosPorIds")?.let { falla ->
            close(falla)
            return@callbackFlow
        }
        if (idsLimpios.isEmpty()) {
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
                    cerrarPorErrorEscucha(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
                    for (change in snapshot.documentChanges) {
                        val doc = change.document
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                mapaProductos.remove(doc.id)
                            }
                            else -> {
                                val molde = leerFichaMolde(doc)
                                if (molde != null) {
                                    mapaProductos[doc.id] = molde
                                } else {
                                    contarMoldeOmitido(omitidos)
                                }
                            }
                        }
                    }
                    avisarMoldesOmitidos(omitidos.get(), onMoldesOmitidos)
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
     * Sin farmacia/sede cierra con la falla honesta; sin IDs cierra vacío (vacío real).
     * Las fichas que no se entienden se cuentan y se avisan con la dueña
     * (avisarMoldesOmitidos), nunca se sueltan mudas.
     *
     * @param onMoldesOmitidos aviso opcional con cuántas fichas no se pudieron leer.
     */
    fun observarProductosPharmPorIds(
        farmaciaId: String,
        sucursalId: String,
        productoIds: List<String>,
        onMoldesOmitidos: ((Int) -> Unit)? = null
    ): Flow<List<PharmProduct>> = callbackFlow {
        val idsLimpios = productoIds.filter { it.isNotBlank() }.distinct()
        fallaSinContextoSede(farmaciaId, sucursalId, "observarProductosPharmPorIds")?.let { falla ->
            close(falla)
            return@callbackFlow
        }
        if (idsLimpios.isEmpty()) {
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
                    cerrarPorErrorEscucha(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
                    for (change in snapshot.documentChanges) {
                        val doc = change.document
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                mapaProductos.remove(doc.id)
                            }
                            else -> {
                                val pharm = leerFichaLiviana(doc)
                                if (pharm != null) {
                                    mapaProductos[doc.id] = pharm
                                } else {
                                    contarMoldeOmitido(omitidos)
                                }
                            }
                        }
                    }
                    avisarMoldesOmitidos(omitidos.get(), onMoldesOmitidos)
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
     * Sin farmacia/sede cierra con la falla honesta; sin filtro de proveedor cierra vacío.
     * Las fichas que no se entienden se cuentan y se avisan con la dueña
     * (avisarMoldesOmitidos), nunca se sueltan mudas.
     *
     * @param onMoldesOmitidos aviso opcional con cuántas fichas no se pudieron leer.
     */
    fun observarProductosDeProveedor(
        farmaciaId: String,
        sucursalId: String,
        proveedorId: String,
        proveedorNombre: String,
        onMoldesOmitidos: ((Int) -> Unit)? = null
    ): Flow<List<PharmProduct>> = callbackFlow {
        fallaSinContextoSede(farmaciaId, sucursalId, "observarProductosDeProveedor")?.let { falla ->
            close(falla)
            return@callbackFlow
        }
        if (proveedorId.isBlank() && proveedorNombre.isBlank()) {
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
                    cerrarPorErrorEscucha(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
                    for (change in snapshot.documentChanges) {
                        val doc = change.document
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                mapaProductos.remove(doc.id)
                            }
                            else -> {
                                val pharm = leerFichaLiviana(doc)
                                if (pharm != null) {
                                    mapaProductos[doc.id] = pharm
                                } else {
                                    contarMoldeOmitido(omitidos)
                                }
                            }
                        }
                    }
                    avisarMoldesOmitidos(omitidos.get(), onMoldesOmitidos)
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
     * Sin farmacia/sede lanza la falla honesta; texto en blanco devuelve página vacía real.
     * Las fichas que no se entienden se cuentan en PaginaInventario.moldesOmitidos
     * y se avisan con la dueña (avisarMoldesOmitidos), nunca se sueltan mudas.
     *
     * @param onMoldesOmitidos aviso opcional con cuántas fichas no se pudieron leer.
     */
    suspend fun buscarInventarioPaginado(
        farmaciaId: String,
        sucursalId: String,
        texto: String,
        limit: Int = 50,
        startAfterDoc: DocumentSnapshot? = null,
        onMoldesOmitidos: ((Int) -> Unit)? = null
    ): PaginaInventario {
        fallaSinContextoSede(farmaciaId, sucursalId, "buscarInventarioPaginado")?.let { throw it }
        val textoLower = texto.trim().lowercase()
        if (textoLower.isBlank()) {
            return PaginaInventario(emptyList(), emptyList(), null, true)
        }
        // La caja con la que se indexó cada ficha no es configurable por quien
        // atiende: se consultan todas las variantes de cada palabra para que
        // "amoxicilina" y "Amoxicilina" encuentren la misma ficha (R3, sin
        // resultado fingido por una simple mayúscula).
        val tokens = BusquedaTokensHelper.variantesDeConsulta(texto)
            .flatMap { variante -> variante.split(Regex("\\s+")).filter { it.isNotBlank() } }
            .distinct()
            .take(10)
        if (tokens.isEmpty()) return PaginaInventario(emptyList(), emptyList(), null, true)
        try {
            val inventarioRef = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
            val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
            // 1. Búsqueda exacta por código de barras (pistola física o número de código).
            val textoTrim = texto.trim()
            val codigoLimpio = CodigoBarraHelper.limpiar(textoTrim)
            val esBusquedaPorCodigo = codigoLimpio.isNotBlank() &&
                !textoTrim.contains(' ') &&
                (codigoLimpio.startsWith("FMD-") || (codigoLimpio.length >= 4 && codigoLimpio.any { it.isDigit() }))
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
                    val tandaCodigo = mapearTandaLivianaYMolde(distinctById, omitidos)
                    val listaPharmCodigo = tandaCodigo.first.sortedBy { it.name.lowercase() }
                    val listaMoldeCodigo = tandaCodigo.second
                    avisarMoldesOmitidos(omitidos.get(), onMoldesOmitidos)
                    return PaginaInventario(
                        productos = listaPharmCodigo,
                        productosMolde = listaMoldeCodigo,
                        ultimoDocumento = distinctById.lastOrNull(),
                        esUltimaPagina = true,
                        moldesOmitidos = omitidos.get()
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
            val tanda = mapearTandaLivianaYMolde(snap.documents, omitidos)
            var listaPharm = tanda.first
            var listaMolde = tanda.second

            var ultimo = snap.documents.lastOrNull()
            var esUltima = snap.size() < limit

            // Búsqueda por prefijo nativo de respaldo si tokens no devolvieron resultados (para documentos antiguos)
            if (listaPharm.isEmpty() && textoLower.isNotBlank()) {
                val textoTrim = texto.trim()
                val variantes = BusquedaTokensHelper.variantesDeConsulta(texto)
                    .plus(textoTrim)
                    .filter { it.isNotBlank() }
                    .distinct()
                val docsPorNombre = mutableListOf<DocumentSnapshot>()
                for (variante in variantes.take(2)) {
                    val snapPrefix = inventarioRef.orderBy("nombre")
                        .startAt(variante)
                        .endAt(variante + "\uf8ff")
                        .limit(limit.toLong())
                        .get().await()
                    docsPorNombre.addAll(snapPrefix.documents)
                    if (docsPorNombre.isNotEmpty()) break
                }
                // Respaldo por principio activo / laboratorio: fichas sin
                // tokens actualizados (puertas antiguas) se encuentran igual
                // buscando «paracetamol» aunque el nombre sea de marca.
                if (docsPorNombre.isEmpty()) {
                    for (campo in listOf("principioActivo", "laboratorio")) {
                        for (variante in variantes) {
                            val snapCampo = inventarioRef.orderBy(campo)
                                .startAt(variante)
                                .endAt(variante + "\uf8ff")
                                .limit(limit.toLong())
                                .get().await()
                            docsPorNombre.addAll(snapCampo.documents)
                            if (docsPorNombre.isNotEmpty()) break
                        }
                        if (docsPorNombre.isNotEmpty()) break
                    }
                }
                if (docsPorNombre.isNotEmpty()) {
                    val distinctDocs = docsPorNombre.distinctBy { it.id }
                    val respaldo = mapearTandaLivianaYMolde(distinctDocs, omitidos)
                    listaPharm = respaldo.first
                    listaMolde = respaldo.second
                    ultimo = distinctDocs.lastOrNull()
                    esUltima = distinctDocs.size < limit
                }
            }

            avisarMoldesOmitidos(omitidos.get(), onMoldesOmitidos)
            return PaginaInventario(listaPharm, listaMolde, ultimo, esUltima, moldesOmitidos = omitidos.get())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error buscarInventarioPaginado farmacia=$farmaciaId sucursal=$sucursalId texto=$textoLower tokens=$tokens: ${e.message}", e)
            throw e
        }
    }

    /**
     * Hallazgo de la búsqueda acumulada: fichas más la verdad sobre lo parcial.
     *
     * truncada dice si hay más fichas que no se trajeron (por tope o por techo
     * de recorrido): la pantalla la usa para mostrar la indicación clara de
     * "resultado parcial". maximoPedido recuerda el tope pedido y moldesOmitidos
     * cuántas fichas no se pudieron leer en el camino.
     */
    data class ResultadoBusquedaCompleta(
        val productos: List<MoldeProductos> = emptyList(),
        val truncada: Boolean = false,
        val maximoPedido: Int = Companion.TOPE_DEFECTO_BUSQUEDA,
        val moldesOmitidos: Int = 0
    )

    /**
     * Trae el stock y precio vivos en un solo viaje paralelo por cada 10 productos (chunks de 10).
     * R3: si cualquier lote falla (red/servidor) se devuelve failure con la causa real;
     * jamás un mapa vacío silencioso que parezca "sin stock".
     * Las fichas que no se entienden se cuentan y se avisan (no se esconden).
     * Sin farmacia/sede devuelve Result.failure honesto (nunca mapa vacío fingido).
     *
     * @param farmaciaId dueño de los datos (R1).
     * @param sucursalId sede operativa (R1).
     * @param ids fichas a revalidar.
     * @param onMoldesOmitidos aviso opcional con cuántas fichas no se pudieron leer.
     */
    suspend fun obtenerMoldesFrescos(
        farmaciaId: String,
        sucursalId: String,
        ids: List<String>,
        onMoldesOmitidos: ((Int) -> Unit)? = null
    ): Result<Map<String, MoldeProductos>> {
        val limpios = ids.distinct().filter { it.isNotBlank() && !it.startsWith("mock_") }
        fallaSinContextoSede(farmaciaId, sucursalId, "obtenerMoldesFrescos")?.let { return Result.failure(it) }
        if (limpios.isEmpty()) return Result.success(emptyMap())
        return try {
            val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
            val mapa = withContext(Dispatchers.IO) {
                limpios.chunked(10).map { chunk ->
                    async {
                        val snap = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
                            .whereIn(FieldPath.documentId(), chunk).get().await()
                        snap.documents.mapNotNull { doc ->
                            leerFichaMolde(doc)?.let { doc.id to it } ?: contarMoldeOmitido(omitidos)
                        }
                    }
                }.awaitAll().flatten().toMap()
            }
            avisarMoldesOmitidos(omitidos.get(), onMoldesOmitidos)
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
     * Sin farmacia/sede lanza la falla honesta de la dueña (nunca vacío fingido);
     * texto en blanco devuelve vacío real.
     * El hallazgo dice la verdad sobre lo parcial: truncada es verdadera siempre
     * que quedó algo sin traer (por tope o por techo de recorrido), con el tope
     * pedido y las fichas no leídas a la vista. Cada página deja su línea en el
     * registro; el aviso a la pantalla llega una sola vez con el total.
     *
     * @param farmaciaId dueño de los datos (R1).
     * @param sucursalId sede operativa (R1).
     * @param texto lo que escribió la persona.
     * @param maximoResultados tope de fichas a acumular (mínimo 1).
     * @param onMoldesOmitidos aviso opcional con cuántas fichas no se pudieron leer.
     */
    suspend fun buscarTodoLoQueCoincida(
        farmaciaId: String,
        sucursalId: String,
        texto: String,
        maximoResultados: Int = TOPE_DEFECTO_BUSQUEDA,
        onMoldesOmitidos: ((Int) -> Unit)? = null,
        onProgreso: ((List<MoldeProductos>, Boolean) -> Unit)? = null
    ): ResultadoBusquedaCompleta {
        fallaSinContextoSede(farmaciaId, sucursalId, "buscarTodoLoQueCoincida")?.let { throw it }
        val tope = maximoResultados.coerceAtLeast(1)
        if (texto.trim().isBlank()) {
            return ResultadoBusquedaCompleta(maximoPedido = tope)
        }
        val hallazgo = acumularPaginasBusqueda(
            tope = tope,
            traerPagina = { cursor ->
                buscarInventarioPaginado(
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    texto = texto,
                    limit = TAMANO_PAGINA_BUSQUEDA,
                    startAfterDoc = cursor,
                    onMoldesOmitidos = null
                )
            },
            onProgreso = onProgreso
        )
        avisarMoldesOmitidos(hallazgo.moldesOmitidos, onMoldesOmitidos)
        return hallazgo
    }

    /**
     * Recorre la sede por páginas acotadas y entrega cada tanda a [visitar].
     * La verdad sigue completa (se recorre todo), pero sin pedir todo de golpe:
     * cada viaje trae como máximo TAMANO_PAGINA_SEDE documentos.
     *
     * @param farmaciaId dueño de los datos (R1).
     * @param sucursalId sede operativa (R1).
     * @param visitar recibe los documentos de cada página, en orden de ficha.
     */
    private suspend fun recorrerSedePorPaginas(
        farmaciaId: String,
        sucursalId: String,
        visitar: (List<DocumentSnapshot>) -> Unit
    ) {
        val invRef = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
        var ultimo: DocumentSnapshot? = null
        while (true) {
            var pagina: Query = invRef.orderBy(FieldPath.documentId()).limit(TAMANO_PAGINA_SEDE.toLong())
            if (ultimo != null) {
                pagina = pagina.startAfter(ultimo)
            }
            val snap = pagina.get().await()
            if (snap.isEmpty) break
            visitar(snap.documents)
            ultimo = snap.documents.last()
            if (snap.size() < TAMANO_PAGINA_SEDE) break
        }
    }

    /**
     * Métricas de toda la sede. documentosLeidos dice cuántas fichas se
     * interpretaron para calcularlas (0 = conteo del servidor, sin descargar).
     * moldesOmitidos dice cuántas fichas no se entendieron y quedaron fuera
     * de los conteos: los totales nunca fingen incluir lo que se soltó.
     */
    data class MetricasGlobalesInventario(
        val totalProductos: Int = 0,
        val totalActivos: Int = 0,
        val valorTotal: Double = 0.0,
        val stockBajoConteo: Int = 0,
        val porVencerConteo: Int = 0,
        val documentosLeidos: Int = 0,
        val moldesOmitidos: Int = 0
    )

    /**
     * Consulta atómica agregada en Google Cloud Firestore:
     * Obtiene el conteo exacto de los 1,000+ productos de toda la sede en 1 sola llamada escalar (sin descargar documentos).
     * Sin farmacia/sede lanza la falla honesta de la dueña: jamás ceros fingidos (F6).
     */
    suspend fun obtenerMetricasGlobales(
        farmaciaId: String,
        sucursalId: String
    ): MetricasGlobalesInventario {
        fallaSinContextoSede(farmaciaId, sucursalId, "obtenerMetricasGlobales")?.let { throw it }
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
     * Se recorre por páginas acotadas: la verdad sigue completa sin pedir todo de golpe.
     * Sin farmacia/sede lanza la falla honesta de la dueña (nunca lista vacía fingida).
     * Las fichas que no se entienden se cuentan y se avisan con la dueña
     * (avisarMoldesOmitidos), nunca se sueltan mudas.
     *
     * @param onMoldesOmitidos aviso opcional con cuántas fichas no se pudieron leer.
     */
    suspend fun leerTodosLosProductos(
        farmaciaId: String,
        sucursalId: String,
        onMoldesOmitidos: ((Int) -> Unit)? = null
    ): List<PharmProduct> {
        fallaSinContextoSede(farmaciaId, sucursalId, "leerTodosLosProductos")?.let { throw it }
        val todos = mutableListOf<PharmProduct>()
        val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
        recorrerSedePorPaginas(farmaciaId, sucursalId) { docs ->
            todos += mapearTandaLiviana(docs, omitidos)
        }
        avisarMoldesOmitidos(omitidos.get(), onMoldesOmitidos)
        return todos
    }

    /**
     * Lee UNA ficha puntual de la sede, sin abrir escucha.
     *
     * La usa la pantalla al cerrar el detalle de un producto: lo que se editó o
     * eliminó ahí se refleja al instante en la lista y en las tarjetas, con una
     * sola lectura en vez de releer toda la sede.
     *
     * @param farmaciaId Farmacia de la sesión.
     * @param sucursalId Sede de la sesión.
     * @param productId Producto a releer.
     * @return La ficha vigente, o null si el producto ya no existe.
     */
    suspend fun leerFicha(
        farmaciaId: String,
        sucursalId: String,
        productId: String
    ): PharmProduct? {
        fallaSinContextoSede(farmaciaId, sucursalId, "leerFicha")?.let { throw it }
        val doc = FarmadonPaths.inventario(db, farmaciaId, sucursalId).document(productId).get().await()
        if (!doc.exists()) return null
        return leerFichaLiviana(doc)
    }

    /**
     * Lee una ficha puntual priorizando la caché local.
     *
     * Se usa justo después de crear el producto: la transacción ya dejó la
     * verdad nueva en la caché, y una lectura inmediata al servidor puede
     * devolver la copia anterior. Si la ficha no está en caché, se consulta
     * al servidor. No abre escucha ni altera la colección (R1, R5.1).
     */
    suspend fun leerFichaRecienEscrita(
        farmaciaId: String,
        sucursalId: String,
        productId: String
    ): PharmProduct? {
        fallaSinContextoSede(farmaciaId, sucursalId, "leerFichaRecienEscrita")?.let { throw it }
        val referencia = FarmadonPaths.inventario(db, farmaciaId, sucursalId).document(productId)
        val enCache = runCatching { referencia.get(Source.CACHE).await() }.getOrNull()
        val doc = if (enCache != null && enCache.exists()) {
            enCache
        } else {
            referencia.get(Source.SERVER).await()
        }
        if (!doc.exists()) return null
        return leerFichaLiviana(doc)
    }

    /**
     * Lee las fichas de la sede que tienen etiquetas pendientes de reimprimir.
     *
     * Una sola consulta por el campo que ya marca la ficha (sin índice
     * compuesto): los productos cuyo precio cambió y todavía no se
     * reimprimieron. Devuelve el molde completo porque la impresión necesita
     * las presentaciones y sus códigos; las fichas que no se entienden se
     * cuentan y se avisan (avisarMoldesOmitidos), nunca se sueltan en silencio.
     *
     * @param farmaciaId Farmacia de la sesión.
     * @param sucursalId Sede de la sesión.
     * @param onMoldesOmitidos aviso opcional con cuántas fichas no se pudieron leer.
     * @return Fichas con etiquetas pendientes (vacío si ninguna).
     */
    suspend fun leerProductosConEtiquetasPendientes(
        farmaciaId: String,
        sucursalId: String,
        onMoldesOmitidos: ((Int) -> Unit)? = null
    ): List<MoldeProductos> {
        fallaSinContextoSede(farmaciaId, sucursalId, "leerProductosConEtiquetasPendientes")?.let { throw it }
        val snapshot = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
            .whereEqualTo("etiquetaPendienteReimpresion", true)
            .get()
            .await()
        val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
        val fichas = snapshot.documents.mapNotNull { doc ->
            ProductoParser.parseToMolde(doc).also { if (it == null) omitidos.incrementAndGet() }
        }
        avisarMoldesOmitidos(omitidos.get(), onMoldesOmitidos)
        return fichas
    }

    /**
     * Métricas completas y veraces de TODA la sede, sin importar cuántos productos haya.
     * Se recorre todo por páginas acotadas en segundo plano; la lista no depende de
     * esta lectura y responde de inmediato. Solo se pintan valores cuando la lectura terminó.
     * Los conteos usan las mismas reglas de la lista (esStockBajo/esPorVencer).
     * Sin farmacia/sede lanza la falla honesta de la dueña: jamás ceros fingidos (F6).
     * Las fichas que no se entienden quedan fuera de los conteos pero contadas
     * en MetricasGlobalesInventario.moldesOmitidos y avisadas con la dueña.
     *
     * @param onMoldesOmitidos aviso opcional con cuántas fichas no se pudieron leer.
     */
    suspend fun obtenerMetricasCompletas(
        farmaciaId: String,
        sucursalId: String,
        onMoldesOmitidos: ((Int) -> Unit)? = null
    ): MetricasGlobalesInventario {
        fallaSinContextoSede(farmaciaId, sucursalId, "obtenerMetricasCompletas")?.let { throw it }
        var total = 0
        var activos = 0
        var valorTotal = 0.0
        var stockBajo = 0
        var porVencer = 0
        val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
        val hoy = HoraServidor.ahoraMs()
        recorrerSedePorPaginas(farmaciaId, sucursalId) { docs ->
            val fichas = mapearTandaLiviana(docs, omitidos)
            total += fichas.size
            activos += fichas.count { it.activo }
            valorTotal += fichas.sumOf { it.totalValue }
            stockBajo += fichas.count { esStockBajo(it) }
            porVencer += fichas.count { esPorVencer(it, hoy) }
        }
        avisarMoldesOmitidos(omitidos.get(), onMoldesOmitidos)
        return MetricasGlobalesInventario(
            totalProductos = total,
            totalActivos = activos,
            valorTotal = valorTotal,
            stockBajoConteo = stockBajo,
            porVencerConteo = porVencer,
            documentosLeidos = total,
            moldesOmitidos = omitidos.get()
        )
    }

    /**
     * Lotes ACTUALES de cada producto (foto del estante para la anulación):
     * productoId → { númeroLote → { cantidad, vencimiento, … } }.
     * A diferencia de [obtenerMoldesFrescos], NO filtra lotes agotados: la anulación
     * necesita distinguir "existe el producto/lote sin unidades" de "no existe".
     * Si el producto existe pero no tiene campo "lotes", se incluye con mapa vacío.
     * Si el producto no existe, se omite del resultado.
     * Si falla la lectura se devuelve [Result.failure] con la causa real;
     * jamás un mapa vacío que parezca "sin lotes".
     * Sin farmacia/sede devuelve Result.failure con la falla honesta de la dueña.
     * La lectura es en paralelo (todos los pedidos a la vez), no en serie.
     */
    suspend fun leerLotesFrescos(
        farmaciaId: String,
        sucursalId: String,
        productoIds: List<String>
    ): Result<Map<String, Map<String, Any>>> {
        fallaSinContextoSede(farmaciaId, sucursalId, "leerLotesFrescos")?.let { return Result.failure(it) }
        val ids = productoIds.distinct().filter { it.isNotBlank() }
        if (ids.isEmpty()) return Result.success(emptyMap())
        return try {
            val pares = withContext(Dispatchers.IO) {
                ids.map { productoId ->
                    async {
                        leerLotesDeUnProducto(farmaciaId, sucursalId, productoId)
                    }
                }.awaitAll().filterNotNull()
            }
            Result.success(pares.toMap())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error leyendo lotes para anulación: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Lee los lotes actuales de un solo producto para la foto de anulación.
     *
     * @param farmaciaId dueño de los datos (R1).
     * @param sucursalId sede operativa (R1).
     * @param productoId ficha a leer.
     * @return par productoId -> mapa de lotes (vacío si no tiene campo "lotes"),
     * o nulo si el producto no existe.
     */
    private suspend fun leerLotesDeUnProducto(
        farmaciaId: String,
        sucursalId: String,
        productoId: String
    ): Pair<String, Map<String, Any>>? {
        val snap = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
            .document(productoId).get().await()
        if (!snap.exists()) return null
        @Suppress("UNCHECKED_CAST")
        val lotes = snap.get("lotes") as? Map<String, Any> ?: emptyMap()
        return productoId to lotes
    }

    /**
     * Lista un grupo acotado de productos vinculados al proveedor del reclamo
     * para precargar candidatos al abrir el diálogo de reemplazo, sin obligar a
     * teclear primero ni cargar el catálogo completo de la sede.
     *
     * @param farmaciaId Farmacia de la sesión (R1).
     * @param sucursalId Sede operativa (R1).
     * @param proveedorId Identificador del proveedor del reclamo.
     * @param proveedorNombre Nombre comercial del proveedor como respaldo.
     * @param limit Tope máximo de fichas devueltas.
     */
    suspend fun listarProductosProveedorParaCanje(
        farmaciaId: String,
        sucursalId: String,
        proveedorId: String,
        proveedorNombre: String = "",
        limit: Int = 30
    ): Result<List<MoldeProductos>> {
        fallaSinContextoSede(farmaciaId, sucursalId, "listarProductosProveedorParaCanje")?.let {
            return Result.failure(it)
        }
        val tope = limit.coerceIn(1, 50).toLong()
        val idLimpio = proveedorId.trim()
        val nombreLimpio = proveedorNombre.trim()
        return try {
            val col = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
            val docs = when {
                idLimpio.isNotBlank() -> {
                    val porId = col.whereEqualTo("proveedorId", idLimpio)
                        .limit(tope).get().await().documents
                    if (porId.isNotEmpty()) {
                        porId
                    } else {
                        val porBaseId = col.whereEqualTo("proveedorBaseId", idLimpio)
                            .limit(tope).get().await().documents
                        if (porBaseId.isNotEmpty() || nombreLimpio.isBlank()) {
                            porBaseId
                        } else {
                            col.whereEqualTo("proveedor", nombreLimpio)
                                .limit(tope).get().await().documents
                        }
                    }
                }
                nombreLimpio.isNotBlank() -> {
                    col.whereEqualTo("proveedor", nombreLimpio)
                        .limit(tope).get().await().documents
                }
                else -> emptyList()
            }
            val fichas = withContext(Dispatchers.Default) {
                docs.mapNotNull { doc -> ProductoParser.parseToMolde(doc) }
                    .sortedBy { it.nombre.lowercase() }
            }
            Result.success(fichas)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error listando productos de proveedor para canje: ${e.message}", e)
            Result.failure(e)
        }
    }
}
