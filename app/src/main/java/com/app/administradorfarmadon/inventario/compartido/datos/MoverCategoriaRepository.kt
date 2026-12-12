package com.app.administradorfarmadon.inventario.compartido.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/**
 * Motor de mantenimiento del diccionario (datos y nada más).
 *
 * Renombrar y unir mueven productos por TODAS las sucursales de la farmacia
 * (el diccionario es compartido): por tandas atómicas con progreso real.
 * Cada tanda se guarda completa o no se guarda; si una falla, se detiene y
 * dice cuántos movió: jamás a medias en silencio.
 *
 * Una categoría grande no cabe en una sola escritura atómica, así que el
 * cierre usa bitácora con re-verificación ([JournalMantenimientoCategoria]):
 * el origen se borra solo cuando el servidor confirma que nadie lo usa y que
 * el destino existe. Ante otra terminal tocando lo mismo, ningún producto ni
 * categoría queda huérfano: lo ya movido no se duplica al reintentar.
 */
class MoverCategoriaRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "MoverCategoriaRepo"
        private const val TAMANO_TANDA = 450

        /**
         * Minutos que sigue vigente el reclamo de una categoría (F2/R26).
         *
         * Si una terminal se cae a mitad del traslado, su reclamo no bloquea al
         * resto de la farmacia para siempre: pasado este tiempo, otra terminal
         * puede reclamar la categoría y terminar el trabajo.
         */
        private const val MINUTOS_RECLAMO = 10L
    }

    data class Progreso(
        val movidos: Int,
        val total: Int,
        val fase: String = "",
        val sucursalActual: String = ""
    ) {
        val porcentaje: Float
            get() = if (total > 0) (movidos.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

        val porcentajeInt: Int
            get() = (porcentaje * 100).toInt()
    }
    data class Resultado(val movidos: Int, val sucursales: Int)

    private fun clienteId(): String = SessionManager.clienteIdGarantizado

    suspend fun listarSucursales(): List<String> {
        val cid = clienteId()
        if (cid.isBlank()) throw IllegalStateException("No hay una farmacia activa.")
        val sedes = FarmadonPaths.sucursales(db, cid).get().await().documents.map { it.id }.toMutableSet()
        val activa = SessionManager.sucursalIdEfectiva
        if (activa.isNotBlank()) {
            sedes.add(activa)
        }
        if (sedes.isEmpty()) {
            sedes.add("principal")
        }
        return sedes.toList()
    }

    /** Productos vinculados (por id o por cualquier campo de nombre histórico) en una sede. */
    suspend fun contarVinculados(
        farmaciaId: String,
        sucursalId: String,
        categoriaId: String,
        nombreCanonico: String
    ): Int {
        val inv = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
        val porId = inv.whereEqualTo("categoriaId", categoriaId).get().await().documents
        val porNombre = inv.whereEqualTo("categoriaNombre", nombreCanonico).get().await().documents
        val porPrincipal = inv.whereEqualTo("categoriaPrincipal", nombreCanonico).get().await().documents
        val porCategory = inv.whereEqualTo("category", nombreCanonico).get().await().documents
        return (porId + porNombre + porPrincipal + porCategory).distinctBy { it.id }.size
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
     * Reclama la categoría para moverla y comprueba que NADIE MÁS la está moviendo.
     *
     * Sin este candado, dos terminales que fusionan la misma categoría al mismo
     * tiempo leen los mismos productos y escriben destinos distintos: la última
     * que confirma gana y las dos reportan un éxito que no ocurrió (R26).
     * Con el reclamo, el primero que llega mueve y el segundo se entera con
     * calma, sin pisar el trabajo del compañero.
     *
     * @param farmaciaId Farmacia dueña del diccionario.
     * @param categoriaId Categoría que se va a mover.
     * @param destinoId Destino previsto (solo informativo en el reclamo).
     * @param actor Quién reclama (para poder soltarlo después).
     * @return true si el reclamo es de esta terminal; false si otra la tiene.
     */
    private suspend fun reclamarCategoria(
        farmaciaId: String,
        categoriaId: String,
        destinoId: String,
        actor: String
    ): Boolean = db.runTransaction { tx ->
        val ref = FarmadonPaths.categorias(db, farmaciaId).document(categoriaId)
        val snap = tx.get(ref)
        val desde = snap.getLong("moviendoEnMs") ?: 0L
        val por = snap.getString("moviendoPor") ?: ""
        val vigente = desde > 0L &&
            (HoraServidor.ahoraMs() - desde) < (MINUTOS_RECLAMO * 60_000L)
        if (vigente && !por.equals(actor, ignoreCase = true)) {
            false
        } else {
            tx.set(
                ref,
                mapOf(
                    "moviendoA" to destinoId,
                    "moviendoPor" to actor,
                    "moviendoEnMs" to HoraServidor.ahoraMs()
                ),
                SetOptions.merge()
            )
            true
        }
    }.await()

    /**
     * Suelta el reclamo de la categoría (solo si sigue siendo de esta terminal).
     *
     * Si la categoría ya no existe (fue borrada al fusionar), no se recrea:
     * un documento de categoría vacío sería una rama huérfana en el catálogo.
     *
     * @param farmaciaId Farmacia dueña del diccionario.
     * @param categoriaId Categoría cuyo reclamo se suelta.
     * @param actor Quién soltó el reclamo.
     */
    private suspend fun soltarReclamo(farmaciaId: String, categoriaId: String, actor: String) {
        try {
            val ref = FarmadonPaths.categorias(db, farmaciaId).document(categoriaId)
            // Lectura del servidor: con la caché local, el reclamo podría
            // parecer libre y dejar la categoría bloqueada sin querer.
            val por = ref.get(Source.SERVER).await().getString("moviendoPor") ?: ""
            if (!por.equals(actor, ignoreCase = true)) return
            ref.update(
                mapOf(
                    "moviendoA" to null,
                    "moviendoPor" to null,
                    "moviendoEnMs" to null
                )
            ).await()
        } catch (e: Exception) {
            // La categoría pudo borrarse al fusionar: no es un fallo del trabajo.
            Log.w(TAG, "No se pudo soltar el reclamo de la categoría $categoriaId: ${e.message}")
        }
    }

    /**
     * Cuenta los productos que quedaron apuntando a un destino, en toda la farmacia.
     *
     * Es la comprobación de verdad del cierre: no basta con que el origen quede
     * vacío, hay que confirmar que los productos quedaron donde se dijo.
     *
     * @param farmaciaId Farmacia dueña del diccionario.
     * @param destinoId Llave del destino.
     * @param destinoNombre Nombre canónico del destino.
     * @return Productos que ya muestran el destino.
     */
    private suspend fun contarConDestino(
        farmaciaId: String,
        destinoId: String,
        destinoNombre: String
    ): Int {
        var total = 0
        for (sid in listarSucursales()) {
            val inv = FarmadonPaths.inventario(db, farmaciaId, sid)
            val porId = inv.whereEqualTo("categoriaId", destinoId).get().await().documents
            val porNombre = inv.whereEqualTo("categoriaNombre", destinoNombre).get().await().documents
            total += (porId + porNombre).distinctBy { it.id }.size
        }
        return total
    }

    /**
     * Mueve todos los vinculados de [origen] a [destinoId]/[destinoNombre]
     * y borra el documento origen.
     *
     * Si el total de productos cabe en un solo lote (<= 450), se ejecuta en una
     * ÚNICA escritura atómica db.batch().commit() donde o actualiza todo o nada.
     * Si excede 450, procesa por tandas atómicas con progreso transparente y
     * verificación estricta por bitácora.
     *
     * @param origen Categoría que desaparece.
     * @param destinoId Llave de la categoría que recibe los productos.
     * @param destinoNombre Nombre que mostrarán los productos movidos.
     * @param onProgreso Progreso real "van N de M" con fase y porcentaje.
     * @return Cuántos se movieron y en cuántas sedes.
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

        onProgreso(Progreso(0, 0, fase = "Comprobando categoría de destino..."))

        // Puerta de entrada: jamás se mueve nada hacia un destino que no existe.
        if (!existeCategoriaEnServidor(cid, destinoId)) {
            val aviso = TraductorErroresHumanos.traducir(
                Exception("NOT_FOUND: categoria destino $destinoId"),
                "unir las categorías"
            )
            throw CierreMantenimientoException(
                JournalMantenimientoCategoria.mensajeDestinoAusente(aviso)
            )
        }

        // Reclamo: si otra terminal ya está moviendo esta categoría, esta no
        // entra. Se suelta al terminar (éxito o error) para no dejar la
        // farmacia bloqueada.
        val actor = auth.currentUser?.uid.orEmpty()
        if (!reclamarCategoria(cid, origen.id, destinoId, actor)) {
            throw CierreMantenimientoException(
                JournalMantenimientoCategoria.mensajeCategoriaOcupada(origen.nombre)
            )
        }

        try {
            return ejecutarMovimiento(origen, destinoId, destinoNombre, onProgreso)
        } finally {
            soltarReclamo(cid, origen.id, actor)
        }
    }

    /**
     * Traslada los productos y deja el catálogo como se pidió.
     *
     * Va en un método aparte porque el reclamo de la categoría tiene que
     * soltarse pase lo que pase (éxito o error) sin que el camino de escritura
     * tenga que acordarse de hacerlo.
     *
     * @param origen Categoría que desaparece.
     * @param destinoId Llave de la categoría receptora.
     * @param destinoNombre Nombre que mostrarán los productos movidos.
     * @param onProgreso Progreso real "van N de M".
     * @return Cuántos se movieron y en cuántas sedes.
     */
    private suspend fun ejecutarMovimiento(
        origen: CategoriaProducto,
        destinoId: String,
        destinoNombre: String,
        onProgreso: (Progreso) -> Unit
    ): Resultado {
        val cid = clienteId()

        onProgreso(Progreso(0, 0, fase = "Consultando productos..."))
        val sedesIds = listarSucursales()
        val variasSedes = sedesIds.size > 1
        if (variasSedes) {
            onProgreso(Progreso(0, 0, fase = "Consultando productos en todas las sucursales..."))
        }

        val docsPorSede = mutableMapOf<String, List<com.google.firebase.firestore.DocumentSnapshot>>()
        var total = 0
        for (sid in sedesIds) {
            val inv = FarmadonPaths.inventario(db, cid, sid)
            val porId = inv.whereEqualTo("categoriaId", origen.id).get().await().documents
            val porNombre = inv.whereEqualTo("categoriaNombre", origen.nombre).get().await().documents
            val porPrincipal = inv.whereEqualTo("categoriaPrincipal", origen.nombre).get().await().documents
            val porCategory = inv.whereEqualTo("category", origen.nombre).get().await().documents
            val docs = (porId + porNombre + porPrincipal + porCategory).distinctBy { it.id }
            docsPorSede[sid] = docs
            total += docs.size
        }

        var movidos = 0
        var sedes = 0

        try {
            // CASO TODO O NADA ATÓMICO (total + 1 <= TAMANO_TANDA):
            // Si todos los productos de todas las sedes más la eliminación del origen caben en un solo lote (<= 450),
            // se ejecutan en una ÚNICA escritura atómica db.batch().commit() donde o escribe todo o no escribe nada.
            if (total + 1 <= TAMANO_TANDA) {
                onProgreso(
                    Progreso(
                        0,
                        total,
                        fase = if (variasSedes) "Guardando cambios en todas las sucursales..." else "Guardando cambios..."
                    )
                )
                val batch = db.batch()
                docsPorSede.forEach { (sid, docs) ->
                    val inv = FarmadonPaths.inventario(db, cid, sid)
                    docs.forEach { doc ->
                        val listaActual = (doc.get("categoriasLista") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                        val nuevaLista = if (listaActual.isNotEmpty()) {
                            listaActual.map { if (it.equals(origen.nombre, ignoreCase = true)) destinoNombre else it }.distinct()
                        } else {
                            listOf(destinoNombre)
                        }
                        batch.update(inv.document(doc.id), mapaMoverProducto(destinoId, destinoNombre, nuevaLista))
                    }
                }
                // Incluir la eliminación del origen en el MISMO batch atómico
                batch.delete(FarmadonPaths.categorias(db, cid).document(origen.id))
                batch.commit().await()

                movidos = total
                sedes = sedesIds.size
                // Verdad de cierre: los productos tienen que estar donde se
                // dijo, no solo "no quedar en el origen".
                verificarDestinoAlcanzado(cid, destinoId, destinoNombre, movidos)
                onProgreso(Progreso(movidos, total, fase = "¡Fusión completada con éxito!"))
                return Resultado(movidos, sedes)
            }

            // CASO VOLUMEN ALTO (> 450 productos):
            // Procesar por tandas atómicas de 450 con progreso transparente y verificación por bitácora.
            for (sid in sedesIds) {
                val inv = FarmadonPaths.inventario(db, cid, sid)
                val docs = docsPorSede[sid] ?: emptyList()

                for (tanda in docs.chunked(TAMANO_TANDA)) {
                    val batch = db.batch()
                    tanda.forEach { doc ->
                        val listaActual = (doc.get("categoriasLista") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                        val nuevaLista = if (listaActual.isNotEmpty()) {
                            listaActual.map { if (it.equals(origen.nombre, ignoreCase = true)) destinoNombre else it }.distinct()
                        } else {
                            listOf(destinoNombre)
                        }
                        batch.update(inv.document(doc.id), mapaMoverProducto(destinoId, destinoNombre, nuevaLista))
                    }
                    batch.commit().await()
                    movidos += tanda.size
                    onProgreso(
                        Progreso(
                            movidos,
                            total,
                            fase = if (variasSedes) "Actualizando productos en sucursal $sid..." else "Actualizando productos...",
                            sucursalActual = sid
                        )
                    )
                }
                sedes++
            }

            onProgreso(Progreso(movidos, total, fase = "Verificando integridad en el servidor y cerrando catálogo..."))
            cerrarMoverTrasTandas(cid, origen, destinoId, destinoNombre, movidos)
            onProgreso(Progreso(movidos, total, fase = "¡Fusión completada con éxito!"))
        } catch (e: Exception) {
            if (e is CierreMantenimientoException) throw e
            Log.e(TAG, "Mover categoría falló tras $movidos movidos: ${e.message}", e)
            throw IllegalStateException(
                JournalMantenimientoCategoria.mensajeFallaMover(
                    movidos,
                    TraductorErroresHumanos.traducir(e, "mover los productos a la otra categoría")
                ),
                e
            )
        }
        return Resultado(movidos, sedes)
    }

    /**
     * Renombra dentro de la misma llave: cambia el texto mostrado del diccionario
     * y de todos sus vinculados, por todas las sedes.
     *
     * Si el total cabe en un lote (<= 450), se ejecuta en una sola escritura
     * atómica todo-o-nada.
     *
     * @param categoria Categoría a renombrar.
     * @param nombreNuevo Texto nuevo que mostrarán el diccionario y los productos.
     * @param onProgreso Progreso real con fase y porcentaje.
     * @return Cuántos se actualizaron y en cuántas sedes.
     */
    suspend fun renombrarTexto(
        categoria: CategoriaProducto,
        nombreNuevo: String,
        onProgreso: (Progreso) -> Unit = {}
    ): Resultado {
        val cid = clienteId()
        if (cid.isBlank()) throw IllegalStateException("No hay una farmacia activa.")
        if (nombreNuevo.isBlank()) throw IllegalArgumentException("Escribe el nombre nuevo de la categoría.")

        // Reclamo: un renombrado y una fusión de la misma categoría a la vez
        // se pisarían (el nombre nuevo contra el destino de la fusión).
        val actor = auth.currentUser?.uid.orEmpty()
        if (!reclamarCategoria(cid, categoria.id, "renombre:$nombreNuevo", actor)) {
            throw CierreMantenimientoException(
                JournalMantenimientoCategoria.mensajeCategoriaOcupada(categoria.nombre)
            )
        }

        try {
            return ejecutarRenombre(categoria, nombreNuevo, onProgreso)
        } finally {
            soltarReclamo(cid, categoria.id, actor)
        }
    }

    /**
     * Cambia el nombre mostrado del diccionario y de todos sus vinculados.
     *
     * Va en un método aparte porque el reclamo de la categoría tiene que
     * soltarse pase lo que pase (éxito o error).
     *
     * @param categoria Categoría a renombrar.
     * @param nombreNuevo Texto nuevo que mostrarán el diccionario y los productos.
     * @param onProgreso Progreso real con fase y porcentaje.
     * @return Cuántos se actualizaron y en cuántas sedes.
     */
    private suspend fun ejecutarRenombre(
        categoria: CategoriaProducto,
        nombreNuevo: String,
        onProgreso: (Progreso) -> Unit
    ): Resultado {
        val cid = clienteId()

        onProgreso(Progreso(0, 0, fase = "Consultando productos..."))
        val sedesIds = listarSucursales()
        val variasSedes = sedesIds.size > 1
        if (variasSedes) {
            onProgreso(Progreso(0, 0, fase = "Consultando productos en todas las sucursales..."))
        }

        val docsPorSede = mutableMapOf<String, List<com.google.firebase.firestore.DocumentSnapshot>>()
        var total = 0
        for (sid in sedesIds) {
            val inv = FarmadonPaths.inventario(db, cid, sid)
            val porId = inv.whereEqualTo("categoriaId", categoria.id).get().await().documents
            val porNombre = inv.whereEqualTo("categoriaNombre", categoria.nombre).get().await().documents
            val porPrincipal = inv.whereEqualTo("categoriaPrincipal", categoria.nombre).get().await().documents
            val porCategory = inv.whereEqualTo("category", categoria.nombre).get().await().documents
            val docs = (porId + porNombre + porPrincipal + porCategory).distinctBy { it.id }
            docsPorSede[sid] = docs
            total += docs.size
        }

        var movidos = 0
        var sedes = 0

        try {
            // CASO TODO O NADA ATÓMICO (total + 1 <= TAMANO_TANDA):
            if (total + 1 <= TAMANO_TANDA) {
                onProgreso(
                    Progreso(
                        0,
                        total,
                        fase = if (variasSedes) "Actualizando nombre en todas las sucursales..." else "Actualizando nombre..."
                    )
                )
                val batch = db.batch()
                docsPorSede.forEach { (sid, docs) ->
                    val inv = FarmadonPaths.inventario(db, cid, sid)
                    docs.forEach { doc ->
                        val listaActual = (doc.get("categoriasLista") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                        val nuevaLista = if (listaActual.isNotEmpty()) {
                            listaActual.map { if (it.equals(categoria.nombre, ignoreCase = true)) nombreNuevo else it }.distinct()
                        } else {
                            listOf(nombreNuevo)
                        }
                        batch.update(inv.document(doc.id), mapaRenombrarProducto(nombreNuevo, nuevaLista))
                    }
                }
                // Incluir la actualización del catálogo en el MISMO batch atómico
                batch.set(
                    FarmadonPaths.categorias(db, cid).document(categoria.id),
                    mapOf(
                        "id" to categoria.id,
                        "nombre" to nombreNuevo,
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                )
                batch.commit().await()

                movidos = total
                sedes = sedesIds.size
                onProgreso(Progreso(movidos, total, fase = "¡Nombre actualizado con éxito!"))
                return Resultado(movidos, sedes)
            }

            // CASO VOLUMEN ALTO (> 450 productos):
            for (sid in sedesIds) {
                val inv = FarmadonPaths.inventario(db, cid, sid)
                val docs = docsPorSede[sid] ?: emptyList()
                for (tanda in docs.chunked(TAMANO_TANDA)) {
                    val batch = db.batch()
                    tanda.forEach { doc ->
                        val listaActual = (doc.get("categoriasLista") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                        val nuevaLista = if (listaActual.isNotEmpty()) {
                            listaActual.map { if (it.equals(categoria.nombre, ignoreCase = true)) nombreNuevo else it }.distinct()
                        } else {
                            listOf(nombreNuevo)
                        }
                        batch.update(inv.document(doc.id), mapaRenombrarProducto(nombreNuevo, nuevaLista))
                    }
                    batch.commit().await()
                    movidos += tanda.size
                    onProgreso(
                        Progreso(
                            movidos,
                            total,
                            fase = if (variasSedes) "Actualizando productos en sucursal $sid..." else "Actualizando productos...",
                            sucursalActual = sid
                        )
                    )
                }
                sedes++
            }

            // Al finalizar todas las tandas de productos, actualizar el documento de categoría
            FarmadonPaths.categorias(db, cid).document(categoria.id)
                .set(
                    mapOf(
                        "id" to categoria.id,
                        "nombre" to nombreNuevo,
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()

            onProgreso(Progreso(movidos, total, fase = "Verificando integridad en el servidor..."))
            cerrarRenombreTrasTandas(cid, categoria, movidos)
            onProgreso(Progreso(movidos, total, fase = "¡Renombre completado con éxito!"))
        } catch (e: Exception) {
            if (e is CierreMantenimientoException) throw e
            Log.e(TAG, "Renombrar falló tras $movidos: ${e.message}", e)
            throw IllegalStateException(
                JournalMantenimientoCategoria.mensajeFallaRenombre(
                    movidos,
                    TraductorErroresHumanos.traducir(e, "renombrar la categoría")
                ),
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
        // Creación atómica: leer y crear en la misma transacción. Dos
        // terminales a la vez se serializan y la segunda ve que ya existe.
        return db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (snap.exists()) {
                val nombre = snap.getString("nombre")?.trim().orEmpty().ifBlank { canonico }
                CategoriaProducto(id = llaveNueva, nombre = nombre)
            } else {
                tx.set(
                    ref,
                    mapOf(
                        "id" to llaveNueva,
                        "nombre" to canonico,
                        "creadoEn" to FieldValue.serverTimestamp()
                    )
                )
                CategoriaProducto(id = llaveNueva, nombre = canonico)
            }
        }.await()
    }

    /**
     * Campos que un producto movido muestra al pasar a otra categoría.
     *
     * Dueña única (R25) del juego de campos de mover: llave, nombres
     * mostrados y marcas de tiempo del servidor.
     *
     * @param destinoId Llave de la categoría que recibe el producto.
     * @param destinoNombre Nombre que mostrará el producto movido.
     * @return Mapa listo para asentar en la tanda.
     */
    private fun mapaMoverProducto(
        destinoId: String,
        destinoNombre: String,
        categoriasLista: List<String> = listOf(destinoNombre)
    ): Map<String, Any> =
        mapOf(
            "categoriaId" to destinoId,
            "categoriaNombre" to destinoNombre,
            "categoriaPrincipal" to destinoNombre,
            "category" to destinoNombre,
            "categoriasLista" to categoriasLista,
            "actualizadoEn" to FieldValue.serverTimestamp(),
            "actualizadoEl" to FieldValue.serverTimestamp()
        )

    /**
     * Campos que un producto renombrado muestra dentro de su misma llave.
     *
     * Dueña única (R25) del juego de campos de renombrar: los nombres
     * mostrados y las marcas de tiempo del servidor (la llave no cambia).
     *
     * @param nombreNuevo Texto nuevo que mostrará el producto.
     * @return Mapa listo para asentar en la tanda.
     */
    private fun mapaRenombrarProducto(
        nombreNuevo: String,
        categoriasLista: List<String> = listOf(nombreNuevo)
    ): Map<String, Any> =
        mapOf(
            "categoriaNombre" to nombreNuevo,
            "categoriaPrincipal" to nombreNuevo,
            "category" to nombreNuevo,
            "categoriasLista" to categoriasLista,
            "actualizadoEn" to FieldValue.serverTimestamp(),
            "actualizadoEl" to FieldValue.serverTimestamp()
        )

    /**
     * Dice si la categoría existe, preguntando al servidor (verdad vigente).
     *
     * @param farmaciaId Farmacia dueña del diccionario.
     * @param categoriaId Llave de la categoría a buscar.
     * @return true si el documento existe en el servidor.
     */
    private suspend fun existeCategoriaEnServidor(farmaciaId: String, categoriaId: String): Boolean =
        FarmadonPaths.categorias(db, farmaciaId).document(categoriaId)
            .get(Source.SERVER).await().exists()

    /**
     * Cuántos productos siguen vinculados al origen en TODA la farmacia,
     * contados en el servidor (verdad vigente, no caché).
     *
     * @param farmaciaId Farmacia dueña del diccionario.
     * @param categoriaId Llave origen buscada.
     * @param nombreCanonico Nombre canónico origen (caza viejísimos sin id).
     * @return Vinculados restantes en todas las sedes.
     */
    private suspend fun vinculadosRestantesEnFarmacia(
        farmaciaId: String,
        categoriaId: String,
        nombreCanonico: String
    ): Int {
        var restantes = 0
        for (sid in listarSucursales()) {
            restantes += contarVinculados(farmaciaId, sid, categoriaId, nombreCanonico)
        }
        return restantes
    }

    /**
     * Cuántos productos aún muestran el nombre viejo en TODA la farmacia,
     * leídos del servidor. Filtra por llave en el cliente para no confundir
     * rezagados con productos de otra categoría del mismo nombre.
     *
     * @param farmaciaId Farmacia dueña del diccionario.
     * @param categoriaId Llave renombrada (los sin llave también cuentan).
     * @param nombreViejo Nombre que ya nadie debería mostrar.
     * @return Rezagados con el nombre viejo en todas las sedes.
     */
    private suspend fun rezagadosConNombreViejo(
        farmaciaId: String,
        categoriaId: String,
        nombreViejo: String
    ): Int {
        var rezagados = 0
        for (sid in listarSucursales()) {
            val docs = FarmadonPaths.inventario(db, farmaciaId, sid)
                .whereEqualTo("categoriaNombre", nombreViejo)
                .get(Source.SERVER).await().documents
            rezagados += docs.count { doc ->
                val id = doc.getString("categoriaId")
                id.isNullOrBlank() || id == categoriaId
            }
        }
        return rezagados
    }

    /**
     * Comprueba con verdad del servidor que los productos movidos quedaron en
     * el destino pedido.
     *
     * Sin esta comprobación, dos terminales que mueven la misma categoría
     * pueden reporting cada una un éxito distinto: el origen queda vacío y
     * ninguna se entera de que sus productos se fueron al otro destino.
     *
     * @param farmaciaId Farmacia dueña del diccionario.
     * @param destinoId Llave del destino pedido.
     * @param destinoNombre Nombre canónico del destino pedido.
     * @param movidos Cuántos se dijeron que se movieron.
     */
    private suspend fun verificarDestinoAlcanzado(
        farmaciaId: String,
        destinoId: String,
        destinoNombre: String,
        movidos: Int
    ) {
        if (movidos <= 0) return
        val alcanzados = contarConDestino(farmaciaId, destinoId, destinoNombre)
        if (!JournalMantenimientoCategoria.decidirDestinoAlcanzado(alcanzados, movidos)) {
            throw CierreMantenimientoException(
                JournalMantenimientoCategoria.mensajeDestinoNoAlcanzado(movidos, alcanzados, destinoNombre)
            )
        }
    }

    /**
     * Cierre con bitácora de unir: re-verifica en el servidor y borra el
     * origen solo cuando nadie lo usa y el destino existe. Nunca borra a
     * ciegas: con rezagados o sin destino, avisa y deja todo como estaba.
     *
     * @param farmaciaId Farmacia dueña del diccionario.
     * @param origen Categoría que desaparece.
     * @param destinoId Llave destino que debe seguir existiendo.
     * @param destinoNombre Nombre canónico del destino.
     * @param movidos Cuántos se movieron (para el aviso honesto).
     */
    private suspend fun cerrarMoverTrasTandas(
        farmaciaId: String,
        origen: CategoriaProducto,
        destinoId: String,
        destinoNombre: String,
        movidos: Int
    ) {
        val restantes = vinculadosRestantesEnFarmacia(farmaciaId, origen.id, origen.nombre)
        val destinoExiste = existeCategoriaEnServidor(farmaciaId, destinoId)
        when (val cierre = JournalMantenimientoCategoria.decidirCierreMover(restantes, destinoExiste)) {
            is JournalMantenimientoCategoria.CierreMover.QuedanVinculados ->
                throw CierreMantenimientoException(
                    JournalMantenimientoCategoria.mensajeQuedanVinculados(movidos, cierre.restantes)
                )
            JournalMantenimientoCategoria.CierreMover.DestinoDesaparecido ->
                throw CierreMantenimientoException(
                    JournalMantenimientoCategoria.mensajeDestinoDesaparecido(movidos)
                )
            JournalMantenimientoCategoria.CierreMover.BorrarOrigen -> {
                // Antes de borrar el origen, se confirma que los productos
                // quedaron en el destino (verdad de cierre, no de intention).
                verificarDestinoAlcanzado(farmaciaId, destinoId, destinoNombre, movidos)
                FarmadonPaths.categorias(db, farmaciaId).document(origen.id).delete().await()
            }
        }
    }

    /**
     * Cierre con bitácora de renombrar: re-verifica en el servidor que nadie
     * muestre el nombre viejo. Con rezagados avisa para reintentar en vez de
     * fingir éxito.
     *
     * @param farmaciaId Farmacia dueña del diccionario.
     * @param categoria Categoría renombrada.
     * @param movidos Cuántos se actualizaron (para el aviso honesto).
     */
    private suspend fun cerrarRenombreTrasTandas(
        farmaciaId: String,
        categoria: CategoriaProducto,
        movidos: Int
    ) {
        val rezagados = rezagadosConNombreViejo(farmaciaId, categoria.id, categoria.nombre)
        val cierre = JournalMantenimientoCategoria.decidirCierreRenombre(rezagados)
        if (cierre is JournalMantenimientoCategoria.CierreRenombre.QuedanRezagados) {
            throw CierreMantenimientoException(
                JournalMantenimientoCategoria.mensajeQuedanRezagados(movidos, cierre.restantes)
            )
        }
    }
}

/**
 * Bitácora de cierre del mantenimiento de categorías: Padre único (R25) de las
 * decisiones y palabras con que unir/renombrar terminan.
 *
 * Una categoría grande no cabe en una sola escritura atómica (límite de la nube
 * y varias sedes), así que el repositorio mueve por tandas y cierra con esta
 * bitácora: el origen se borra solo cuando el servidor confirma que nadie lo
 * usa y que el destino existe. Es puro: 100% testeable.
 */
object JournalMantenimientoCategoria {

    /**
     * Decisión de cierre de unir, tomada con verdad del servidor.
     */
    sealed interface CierreMover {
        /**
         * Nadie usa el origen y el destino existe: se puede borrar el origen.
         */
        data object BorrarOrigen : CierreMover

        /**
         * Aún hay vinculados: no se borra; reintentar mueve el resto.
         *
         * @param restantes Cuántos siguen atados al origen.
         */
        data class QuedanVinculados(val restantes: Int) : CierreMover

        /**
         * El destino desapareció a mitad de camino: no se borra; avisar.
         */
        data object DestinoDesaparecido : CierreMover
    }

    /**
     * Decide el cierre de unir. El destino manda primero: solo se aconseja
     * reintentar cuando el reintento puede terminar.
     *
     * @param vinculadosRestantes Cuántos siguen atados al origen en el servidor.
     * @param destinoExiste Si el destino existe en el servidor.
     * @return La decisión de cierre.
     */
    fun decidirCierreMover(vinculadosRestantes: Int, destinoExiste: Boolean): CierreMover = when {
        !destinoExiste -> CierreMover.DestinoDesaparecido
        vinculadosRestantes > 0 -> CierreMover.QuedanVinculados(vinculadosRestantes)
        else -> CierreMover.BorrarOrigen
    }

    /**
     * Decisión de cierre de renombrar, tomada con verdad del servidor.
     */
    sealed interface CierreRenombre {
        /**
         * Nadie muestra el nombre viejo: terminó.
         */
        data object Completo : CierreRenombre

        /**
         * Aún hay rezagados: reintentar los alcanza.
         *
         * @param restantes Cuántos aún muestran el nombre viejo.
         */
        data class QuedanRezagados(val restantes: Int) : CierreRenombre
    }

    /**
     * Decide el cierre de renombrar.
     *
     * @param rezagados Cuántos aún muestran el nombre viejo en el servidor.
     * @return La decisión de cierre.
     */
    fun decidirCierreRenombre(rezagados: Int): CierreRenombre =
        if (rezagados > 0) CierreRenombre.QuedanRezagados(rezagados)
        else CierreRenombre.Completo

    /**
     * Decide si los productos movidos quedaron efectivamente en el destino.
     *
     * @param alcanzadosEnDestino Productos que ya muestran el destino.
     * @param movidos Productos que se dijeron que se movieron.
     * @return true si el destino recibió al menos lo que se prometió.
     */
    fun decidirDestinoAlcanzado(alcanzadosEnDestino: Int, movidos: Int): Boolean =
        alcanzadosEnDestino >= movidos

    /**
     * Aviso honesto cuando otra terminal está moviendo la misma categoría.
     *
     * No es un fallo: es un choque de trabajo. Se dice con calma y se pide
     * esperar, sin nombres ni culpas (R26).
     *
     * @param nombreCategoria Categoría que ya está en movimiento.
     * @return Texto listo para mostrar.
     */
    fun mensajeCategoriaOcupada(nombreCategoria: String): String =
        "Otra terminal está moviendo la categoría \"$nombreCategoria\" en este momento. " +
            "Espera a que termine y vuelve a intentarlo: no se tocó nada."

    /**
     * Aviso honesto cuando los productos ya no están en el origen pero tampoco
     * quedaron en el destino pedido (otra terminal se los llevó).
     *
     * @param movidos Cuántos se movieron según el conteo de la operación.
     * @param alcanzados Cuántos quedaron en el destino.
     * @param destinoNombre Nombre del destino pedido.
     * @return Texto listo para mostrar.
     */
    fun mensajeDestinoNoAlcanzado(movidos: Int, alcanzados: Int, destinoNombre: String): String =
        "Se movieron $movidos productos pero solo $alcanzados quedaron en \"$destinoNombre\": " +
            "otra terminal los movió a la vez. Revisa el catálogo antes de seguir."

    /**
     * Aviso honesto cuando unir se interrumpe: dice cuántos se movieron, la
     * causa en palabras simples y el siguiente paso. Con cero dice que nada
     * se movió.
     *
     * @param movidos Cuántos se movieron antes de fallar.
     * @param aviso Causa simple + siguiente paso del traductor único.
     * @return Texto listo para mostrar.
     */
    fun mensajeFallaMover(movidos: Int, aviso: TraductorErroresHumanos.AvisoHumano): String =
        if (movidos == 0) "No se movió nada. ${aviso.texto()}"
        else "Se movieron $movidos productos y falló el resto. ${aviso.texto()} Lo ya movido no se duplica."

    /**
     * Aviso honesto cuando renombrar se interrumpe: dice cuántos se
     * actualizaron, la causa en palabras simples y el siguiente paso.
     *
     * @param movidos Cuántos se actualizaron antes de fallar.
     * @param aviso Causa simple + siguiente paso del traductor único.
     * @return Texto listo para mostrar.
     */
    fun mensajeFallaRenombre(movidos: Int, aviso: TraductorErroresHumanos.AvisoHumano): String =
        if (movidos == 0) "No se actualizó nada. ${aviso.texto()}"
        else "Se actualizaron $movidos productos y falló el resto. ${aviso.texto()}"

    /**
     * Aviso cuando el destino no existe antes de empezar: nada se tocó.
     *
     * @param aviso Causa simple + siguiente paso del traductor único.
     * @return Texto listo para mostrar.
     */
    fun mensajeDestinoAusente(aviso: TraductorErroresHumanos.AvisoHumano): String =
        "No se movió nada: ${aviso.texto()}"

    /**
     * Aviso cuando unir termina las tandas pero el servidor confirma que aún
     * quedan vinculados: no se borra el origen y se pide reintentar.
     *
     * @param movidos Cuántos se movieron en las tandas.
     * @param restantes Cuántos siguen atados al origen.
     * @return Texto listo para mostrar.
     */
    fun mensajeQuedanVinculados(movidos: Int, restantes: Int): String =
        "Se movieron $movidos productos pero aún quedan $restantes con la categoría origen. " +
            "Vuelve a intentarlo para terminar: lo ya movido no se duplica."

    /**
     * Aviso cuando el destino desapareció a mitad de unir: nada más se tocó
     * (el origen sigue en pie) y el caso pasa al administrador.
     *
     * @param movidos Cuántos se movieron antes de notarlo.
     * @return Texto listo para mostrar.
     */
    fun mensajeDestinoDesaparecido(movidos: Int): String =
        "Se movieron $movidos productos, pero la categoría destino desapareció mientras tanto. " +
            "Nada más se tocó: avisa a tu administrador para que revise la categoría destino."

    /**
     * Aviso cuando renombrar termina las tandas pero el servidor confirma que
     * aún hay rezagados: se pide reintentar en vez de fingir éxito.
     *
     * @param movidos Cuántos se actualizaron en las tandas.
     * @param restantes Cuántos aún muestran el nombre viejo.
     * @return Texto listo para mostrar.
     */
    fun mensajeQuedanRezagados(movidos: Int, restantes: Int): String =
        "Se actualizaron $movidos productos pero aún quedan $restantes mostrando el nombre viejo. " +
            "Vuelve a intentarlo para terminar."
}

/**
 * Falla de cierre ya explicada en palabras de persona: el repositorio la deja
 * pasar intacta (jamás la re-traduce ni inventa otra causa).
 *
 * @param mensaje Texto listo para mostrar.
 */
class CierreMantenimientoException(mensaje: String) : IllegalStateException(mensaje)
