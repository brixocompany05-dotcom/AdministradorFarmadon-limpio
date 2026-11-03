package com.app.administradorfarmadon.compras.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.logica.claveUsuarioCarrito
import com.app.administradorfarmadon.compras.modelo.*
import com.app.administradorfarmadon.inventario.compartido.datos.resolverProveedorPorNombreEnTx
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

enum class ResultadoExisteCarrito {
    EXISTE,
    NO_EXISTE,
    NO_SE_PUDO_VERIFICAR
}

/**
 * El carrito cambió entre la foto que vio la persona y el vaciado.
 *
 * Se lanza cuando otra tablet agregó o quitó productos en ese lapso. El
 * vaciado se aborta sin borrar nada: jamás se pisa el trabajo del compañero.
 */
class CarritoCambioException(message: String) : IllegalStateException(message)

/**
 * Dueño del carrito de reposición compartido en Firestore.
 * Un documento por proveedor; todos los usuarios de la sucursal ven el mismo
 * carrito. Escrituras atómicas e idempotentes (multiusuario seguro).
 */
internal class CarritoReposicionDatos(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "CarritoReposicion"
    }

    //  CARRITO DE REPOSICIÓN COMPARTIDO EN FIRESTORE 
    // Un documento por proveedor. Todos los usuarios de la sucursal ven el mismo carrito.
    // Estructura: {items: {productoId: cantidad}, actualizadoPor: email}

    fun observarCarritosReposicion(onErrorEscucha: ((String) -> Unit)? = null): Flow<CarritoReposicionSnapshot> = callbackFlow {
        val ids = farmaciaYSucursalActiva()
        if (ids == null) {
            close(IllegalStateException("No hay una farmacia y sucursal activas para cargar el carrito."))
            return@callbackFlow
        }
        val (farmaciaId, sucursalId) = ids

        val listener = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando carrito reposición: ${error.message}", error)
                    onErrorEscucha?.invoke(error.message ?: error.toString())
                    close(error)
                    return@addSnapshotListener
                }

                val mapa = mutableMapOf<String, MutableMap<String, Int>>()
                val mapaContribuidores = mutableMapOf<String, MutableMap<String, Map<String, AporteCarrito>>>()
                val docTimestamps = mutableMapOf<String, Long>()
                val docTimestampsContrib = mutableMapOf<String, Long>()
                val docsPorFallbackNombre = mutableMapOf<String, String>()
                snapshot?.documents?.forEach { doc ->
                    val provId = doc.getString("proveedorId")?.takeIf { it.isNotBlank() }
                    val provNombre = doc.getString("proveedorNombre")?.takeIf { it.isNotBlank() } ?: doc.id
                    val claveProv: String = com.app.administradorfarmadon.compras.modelo.resolverClaveBorrador(
                        provId, provNombre, doc.id, docsPorFallbackNombre
                    )
                    val docActualizadoMs = (doc.get("actualizadoMs") as? Number)?.toLong() ?: 0L
                    @Suppress("UNCHECKED_CAST")
                    val itemsRaw = doc.get("items") as? Map<*, *> ?: return@forEach
                    val carroProv = mutableMapOf<String, Int>()
                    val contribProv = mutableMapOf<String, Map<String, AporteCarrito>>()
                    itemsRaw.forEach { (clave, valor) ->
                        val item = valor as? Map<*, *>
                        val c = cantidadDeItemCarrito(valor)
                        @Suppress("UNCHECKED_CAST")
                        val contribuidoresRaw = (item?.get("contribuidores") as? Map<String, Any>)
                            ?: emptyMap()
                        // Formato nuevo {cantidad, actualizadoMs} o número suelto legado.
                        val contribuidores = contribuidoresRaw.mapValues { (_, v) ->
                            val m = v as? Map<*, *>
                            if (m != null) {
                                AporteCarrito(
                                    cantidad = (m["cantidad"] as? Number)?.toInt() ?: 0,
                                    actualizadoMs = (m["actualizadoMs"] as? Number)?.toLong() ?: 0L
                                )
                            } else {
                                AporteCarrito(
                                    cantidad = (v as? Number)?.toInt() ?: 0
                                )
                            }
                        }.filterValues { it.cantidad > 0 }
                        if (c > 0 && clave != null) carroProv[clave.toString()] = c
                        if (contribuidores.isNotEmpty() && clave != null) contribProv[clave.toString()] = contribuidores
                    }
                    if (carroProv.isNotEmpty()) {
                        val prevMs = docTimestamps[claveProv] ?: -1L
                        if (docActualizadoMs >= prevMs) {
                            mapa[claveProv] = carroProv
                            docTimestamps[claveProv] = docActualizadoMs
                        }
                    }
                    if (contribProv.isNotEmpty()) {
                        val prevMs = docTimestampsContrib[claveProv] ?: -1L
                        if (docActualizadoMs >= prevMs) {
                            mapaContribuidores[claveProv] = contribProv
                            docTimestampsContrib[claveProv] = docActualizadoMs
                        }
                    }
                }
                trySend(CarritoReposicionSnapshot(mapa, mapaContribuidores))
            }

        awaitClose { listener.remove() }
    }

    /**
     * Clave segura de documento para el borrador: los nombres con "/" son ILEGALES
     * como ID en Firestore (ej. nombres antiguos con "/") y rompían el carrito.
     * El nombre real de pantalla viaja en el campo "proveedorNombre".
     * Pública para que otros repositorios verifiquen sin duplicar la regla.
     */
    fun claveCarritoDoc(proveedorNombre: String): String =
        proveedorNombre.trim().replace("/", "-")

    /**
     * Clave segura de documento por ID de proveedor: R1/C5 identidad única por ID.
     * Si no tiene id, 'prov_nom_' + slug. Ya no colisionan por nombre si tienen distinto id.
     */
    fun claveCarritoDocPorId(proveedorId: String?, proveedorNombre: String = ""): String {
        val limpio = proveedorId?.trim()?.replace("/", "-").orEmpty()
        if (limpio.isNotBlank()) {
            return if (limpio.startsWith("prov_")) limpio else "prov_$limpio"
        }
        val slug = proveedorNombre.trim().lowercase().replace(" ", "_").replace("/", "-")
        return "prov_nom_$slug"
    }

    /** Resuelve el documento del carrito: por ID de proveedor, o por nombre si no hay ID. */
    internal fun docCarrito(
        col: CollectionReference,
        proveedorId: String?,
        proveedorNombre: String
    ): DocumentReference = if (!proveedorId.isNullOrBlank()) {
        col.document(claveCarritoDocPorId(proveedorId))
    } else {
        col.document(claveCarritoDoc(proveedorNombre))
    }

    /** Borrador legado por nombre (null si no hay nombre). */
    internal fun docCarritoLegado(
        col: CollectionReference,
        proveedorNombre: String
    ): DocumentReference? = if (proveedorNombre.isNotBlank()) {
        col.document(claveCarritoDoc(proveedorNombre))
    } else null

    /** Cantidad del ítem del carrito: formato mapa nuevo o número suelto legado. */
    internal fun cantidadDeItemCarrito(valor: Any?): Int {
        val item = valor as? Map<*, *>
        return (item?.get("cantidad") as? Number)?.toInt()
            ?: (valor as? Number)?.toInt()
            ?: 0
    }

    /** Cantidades positivas de un documento de carrito (vacío si no existe). */
    private fun cantidadesDeItems(snap: DocumentSnapshot?): Map<String, Int> {
        if (snap == null || !snap.exists()) return emptyMap()
        @Suppress("UNCHECKED_CAST")
        val itemsRaw = snap.get("items") as? Map<*, *> ?: return emptyMap()
        val cantidades = mutableMapOf<String, Int>()
        itemsRaw.forEach { (clave, valor) ->
            val cantidad = cantidadDeItemCarrito(valor)
            if (cantidad > 0 && clave != null) cantidades[clave.toString()] = cantidad
        }
        return cantidades
    }

    /**
     * Escritura del carrito compartido, ATÓMICA e IDEMPOTENTE (multiusuario seguro).
     *
     * 1 sola transacción por lote de toques (todo-o-nada).
     * Idempotencia por intentId: si se reintenta por corte de red y el servidor ya
     * lo había aplicado, retorna éxito directo sin duplicar ni sumar deltas dos veces.
     * Migra el borrador legado (por nombre) a la clave prov_<id> cuando
     * [absorberBorradorLegado] es true: el caller solo lo envía cuando el nombre
     * identifica una única ficha (homónimos: el legado no se toca, R1).
     *
     * cambios: productoId -> delta a sumar (positivo o negativo).
     */
    suspend fun guardarProductosCarrito(
        proveedorNombre: String,
        cambios: Map<String, Int>,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        usuarioId: String = "",
        usuarioNombre: String = "",
        intentId: String = "",
        proveedorId: String? = null,
        absorberBorradorLegado: Boolean = false
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) Pair(farmaciaIdParam, sucursalIdParam) else farmaciaYSucursalActiva()
            ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para guardar el carrito."))
        val (farmaciaId, sucursalId) = ids
        if ((proveedorNombre.isBlank() && proveedorId.isNullOrBlank()) || cambios.isEmpty()) return Result.success(Unit)

        val colRef = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
        val docRef = docCarrito(colRef, proveedorId, proveedorNombre)
        val docRefLegacy = docCarritoLegado(colRef, proveedorNombre)

        val usuarioKey = claveUsuarioCarrito(usuarioNombre, usuarioId)
        val idLimpio = usuarioId.trim().takeUnless { it.isBlank() || it.equals("Sistema", ignoreCase = true) }
        val ahoraMs = HoraServidor.ahoraMs()

        return try {
            firestore.runTransaction { tx ->
                // 1. ALL READS FIRST (regla Firestore: todas las lecturas antes de escrituras)
                val snap = tx.get(docRef)
                val snapLegacy = if (docRefLegacy != null && docRefLegacy.path != docRef.path) {
                    tx.get(docRefLegacy)
                } else null

                // Idempotencia y control de crecimiento (D1): tope 50 en la misma tx.
                val ultimosIntents = if (snap.exists()) {
                    (snap.get("ultimosIntents") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                } else emptyList()
                if (intentId.isNotBlank() && intentId in ultimosIntents) {
                    return@runTransaction
                }

                // Unificar items del documento por id con el legado por nombre.
                // R1: el legado solo se absorbe cuando el nombre identifica una
                // única ficha (absorberBorradorLegado). Con homónimos no se toca.
                @Suppress("UNCHECKED_CAST")
                val itemsRaw = ((snap.get("items") as? Map<String, Any>) ?: emptyMap()).toMutableMap()
                if (absorberBorradorLegado && snapLegacy != null && snapLegacy.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val itemsLegacy = snapLegacy.get("items") as? Map<String, Any>
                    if (itemsLegacy != null) {
                        for ((k, v) in itemsLegacy) {
                            val itemLegado = v as? Map<*, *>
                            val cantLegado = cantidadDeItemCarrito(v)
                            val excesoLegado = (itemLegado?.get("excesoNegativo") as? Number)?.toInt() ?: 0
                            if (cantLegado <= 0 && excesoLegado == 0) continue
                            val actual = itemsRaw[k]
                            if (actual == null) {
                                itemsRaw[k] = v
                            } else {
                                val cantActual = ((actual as? Map<*, *>)?.get("cantidad") as? Number)?.toInt() ?: 0
                                val excesoActual = ((actual as? Map<*, *>)?.get("excesoNegativo") as? Number)?.toInt() ?: 0
                                @Suppress("UNCHECKED_CAST")
                                val itemFusionado = (actual as? Map<String, Any>)?.toMutableMap() ?: mutableMapOf()
                                itemFusionado["cantidad"] = cantActual + cantLegado
                                if (excesoLegado != 0) {
                                    itemFusionado["excesoNegativo"] = excesoActual + excesoLegado
                                }
                                itemsRaw[k] = itemFusionado
                            }
                        }
                    }
                }

                // Aplicar TODOS los deltas del lote en una sola pasada en memoria
                for ((productoId, delta) in cambios) {
                    if (delta == 0) continue
                    val itemActual = itemsRaw[productoId] as? Map<*, *>
                    val cantidadVigente = (itemActual?.get("cantidad") as? Number)?.toInt() ?: 0
                    @Suppress("UNCHECKED_CAST")
                    val contribuidoresActuales = (itemActual?.get("contribuidores") as? Map<String, Any>)
                        ?.mapValues { (_, v) ->
                            val m = v as? Map<*, *>
                            if (m != null) {
                                AporteCarrito(
                                    cantidad = (m["cantidad"] as? Number)?.toInt() ?: 0,
                                    actualizadoMs = (m["actualizadoMs"] as? Number)?.toLong() ?: 0L
                                )
                            } else {
                                AporteCarrito(cantidad = (v as? Number)?.toInt() ?: 0)
                            }
                        } ?: emptyMap()

                    val aporteLegacy = if (idLimpio != null && idLimpio != usuarioKey) {
                        contribuidoresActuales[idLimpio]?.cantidad ?: 0
                    } else 0
                    val aporteActual = (contribuidoresActuales[usuarioKey]?.cantidad ?: 0) + aporteLegacy
                    // R2: preservar el exceso negativo. Si el delta baja más de lo que hay,
                    // el corte se guarda y se aplica en el siguiente delta positivo.
                    // Sin esto, 3-5+3 se pierde en dos lotes separados (clamp a cero).
                    val excesoNegativoPrevio = (itemActual?.get("excesoNegativo") as? Number)?.toInt() ?: 0
                    val deltaAjustado = delta + excesoNegativoPrevio
                    val sumaCruda = cantidadVigente + deltaAjustado
                    val nuevaCantidad = sumaCruda.coerceAtLeast(0)
                    val excesoNegativoNuevo = if (sumaCruda < 0) sumaCruda else 0
                    val nuevoAporte = (aporteActual + delta).coerceAtLeast(0)

                    val nuevoContribuidores = contribuidoresActuales
                        .mapValues { (k, a) ->
                            if (k == usuarioKey) a.copy(cantidad = nuevoAporte, actualizadoMs = ahoraMs)
                            else a
                        }
                        .filterValues { it.cantidad > 0 }
                        .toMutableMap()
                    if (idLimpio != null && idLimpio != usuarioKey) nuevoContribuidores.remove(idLimpio)
                    if (nuevoAporte > 0 && !nuevoContribuidores.containsKey(usuarioKey)) {
                        nuevoContribuidores[usuarioKey] = AporteCarrito(nuevoAporte, ahoraMs)
                    }

                    if (nuevaCantidad <= 0 && excesoNegativoNuevo == 0) {
                        itemsRaw.remove(productoId)
                    } else {
                        val itemMap = mutableMapOf<String, Any>(
                            "cantidad" to nuevaCantidad,
                            "contribuidores" to nuevoContribuidores.mapValues { (_, a) ->
                                mapOf("cantidad" to a.cantidad, "actualizadoMs" to a.actualizadoMs)
                            }
                        )
                        // R2: guardar el exceso negativo para aplicarlo en el siguiente delta.
                        if (excesoNegativoNuevo != 0) {
                            itemMap["excesoNegativo"] = excesoNegativoNuevo
                        }
                        itemsRaw[productoId] = itemMap
                    }
                }

                // 2. ALL WRITES AFTER (un solo reloj: la hora corregida del servidor, F2)
                val docData = mutableMapOf<String, Any>(
                    "items" to itemsRaw,
                    "proveedorNombre" to proveedorNombre.trim(),
                    "actualizadoMs" to ahoraMs
                )
                if (!proveedorId.isNullOrBlank()) {
                    docData["proveedorId"] = proveedorId.trim()
                }
                if (intentId.isNotBlank()) {
                    // D1: tope 200 en la misma tx. 50 era muy justo: un reintento
                    // tardío podía salir de la lista y duplicar. 200 cubre un día
                    // completo de uso sin que un intent antiguo se pierda.
                    if (ultimosIntents.size >= 200) {
                        docData["ultimosIntents"] = ultimosIntents.takeLast(199) + intentId
                    } else {
                        docData["ultimosIntents"] = FieldValue.arrayUnion(intentId)
                    }
                }

                tx.set(docRef, docData, SetOptions.merge())

                // R1: solo se borra el legado si se absorbió (nombre único de la ficha).
                if (absorberBorradorLegado && snapLegacy != null && snapLegacy.exists() && docRefLegacy != null) {
                    tx.delete(docRefLegacy)
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error sincronizando carrito lote ($proveedorNombre, cambios=${cambios.size}): ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Lee la verdad fresca del carrito de un proveedor (una sola lectura directa).
     * Se usa justo después de escribir: ya incluye lo recién confirmado.
     * Solo cantidades > 0; ausente o vacío = mapa vacío.
     */
    suspend fun leerCarritoProveedor(
        proveedorNombre: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        proveedorId: String? = null
    ): Result<Map<String, Int>> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            farmaciaYSucursalActiva()
                ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para leer el carrito."))
        }
        val (farmaciaId, sucursalId) = ids
        if (proveedorNombre.isBlank() && proveedorId.isNullOrBlank()) return Result.success(emptyMap())
        return try {
            val col = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
            val docId = if (!proveedorId.isNullOrBlank()) claveCarritoDocPorId(proveedorId) else claveCarritoDoc(proveedorNombre)
            var snap = col.document(docId).get().await()
            if (!snap.exists() && proveedorNombre.isNotBlank() && docId != claveCarritoDoc(proveedorNombre)) {
                val snapLegacy = col.document(claveCarritoDoc(proveedorNombre)).get().await()
                if (snapLegacy.exists()) snap = snapLegacy
            }
            if (!snap.exists()) return Result.success(emptyMap())
            @Suppress("UNCHECKED_CAST")
            val itemsRaw = (snap.get("items") as? Map<*, *>) ?: return Result.success(emptyMap())
            val carro = mutableMapOf<String, Int>()
            itemsRaw.forEach { (clave, valor) ->
                val cantidad = cantidadDeItemCarrito(valor)
                if (cantidad > 0 && clave != null) carro[clave.toString()] = cantidad
            }
            Result.success(carro)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error leyendo carrito ($proveedorNombre): ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Saca un producto del carrito de un proveedor y lo deja en 0 (lo quita).
     * Se usa al afiliarlo a OTRO proveedor para que no quede pidiendo en dos lados.
     * Si el producto no está, es éxito directo: nada que quitar.
     */
    suspend fun quitarProductoDeCarrito(
        proveedorNombre: String,
        productoId: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        proveedorId: String? = null,
        absorberBorradorLegado: Boolean = false
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            farmaciaYSucursalActiva()
                ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para actualizar el carrito."))
        }
        val (farmaciaId, sucursalId) = ids
        if ((proveedorNombre.isBlank() && proveedorId.isNullOrBlank()) || productoId.isBlank()) return Result.success(Unit)
        val col = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
        val docRef = docCarrito(col, proveedorId, proveedorNombre)
        val docRefLegacy = docCarritoLegado(col, proveedorNombre)
        return try {
            firestore.runTransaction { tx ->
                val snap = tx.get(docRef)
                val snapLegacy = if (docRefLegacy != null && docRefLegacy.path != docRef.path) tx.get(docRefLegacy) else null

                @Suppress("UNCHECKED_CAST")
                val itemsRaw = ((snap.get("items") as? Map<String, Any>) ?: emptyMap()).toMutableMap()
                var modificado = false
                if (itemsRaw.containsKey(productoId)) {
                    itemsRaw.remove(productoId)
                    modificado = true
                }
                // R1: el legado por nombre solo se toca cuando pertenece sin duda a
                // esta ficha (absorberBorradorLegado). Con homónimos no se modifica.
                if (absorberBorradorLegado && snapLegacy != null && snapLegacy.exists() && docRefLegacy != null) {
                    @Suppress("UNCHECKED_CAST")
                    val itemsLeg = (snapLegacy.get("items") as? Map<String, Any>) ?: emptyMap()
                    if (itemsLeg.containsKey(productoId)) {
                        val newLeg = itemsLeg.toMutableMap()
                        newLeg.remove(productoId)
                        tx.set(docRefLegacy, mapOf("items" to newLeg), SetOptions.merge())
                    }
                }
                if (modificado || snap.exists()) {
                    val updates = mutableMapOf<String, Any>(
                        "items" to itemsRaw,
                        "proveedorNombre" to proveedorNombre.trim(),
                        "actualizadoMs" to HoraServidor.ahoraMs()
                    )
                    if (!proveedorId.isNullOrBlank()) updates["proveedorId"] = proveedorId.trim()
                    tx.set(docRef, updates, SetOptions.merge())
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error quitando producto del carrito ($proveedorNombre / $productoId): ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Purga única de borradores huérfanos: documentos del carrito cuyo proveedor
     * ya no existe en el catálogo.
     * Lee el catálogo fresco del servidor para jamás borrar el carrito de un
     * proveedor recién creado en otra terminal. Retorna los nombres purgados
     * para limpiar también la memoria local. El grupo Sin Proveedor se conserva.
     */
    suspend fun purgarCarritosHuerfanos(
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<List<String>> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            farmaciaYSucursalActiva()
                ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para purgar el carrito."))
        }
        val (farmaciaId, sucursalId) = ids
        return try {
            val carritos = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId).get().await()
            if (carritos.isEmpty) return Result.success(emptyList())

            val nombresReales = mutableListOf<String>()
            val proveedoresCol = FarmadonPaths.proveedores(firestore, farmaciaId, sucursalId)
            var query: Query = proveedoresCol.orderBy(FieldPath.documentId()).limit(200)
            while (true) {
                val snap = query.get().await()
                if (snap.isEmpty) break
                val docs = snap.documents
                docs.mapNotNullTo(nombresReales) { doc ->
                    doc.getString("nombre")?.trim()?.takeIf { it.isNotBlank() }
                }
                if (docs.size < 200) break
                val ultimoDoc = docs.last()
                query = proveedoresCol.orderBy(FieldPath.documentId())
                    .startAfter(ultimoDoc)
                    .limit(200)
            }
            val huerfanos = carritos.documents.filter { doc ->
                val campo = doc.getString("proveedorNombre")?.trim().orEmpty()
                val clave = campo.ifBlank { doc.id.replace("-", "/") }
                val esReal = nombresReales.any { it.equals(clave, ignoreCase = true) }
                !esReal && !esGrupoSinProveedor(clave) && !esGrupoSinProveedor(doc.id)
            }
            if (huerfanos.isEmpty()) return Result.success(emptyList())
            val batch = firestore.batch()
            huerfanos.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(huerfanos.map {
                it.getString("proveedorNombre")?.trim().orEmpty().ifBlank { it.id }
            })
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error purgando carritos huérfanos: ${e.message}", e)
            Result.failure(e)
        }
    }

    /** Grupo huérfano: vacío honesto o nombre que nunca fue un proveedor real. */
    private fun esGrupoSinProveedor(nombre: String): Boolean =
        com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(nombre)

    /**
     * Vacía el borrador de un proveedor.
     *
     * Cuando [snapshotEsperado] viene informado, la transacción compara el
     * carrito real con la foto que vio la persona antes de borrar. Si otra
     * tablet agregó o quitó algo en el lapso, aborta con [CarritoCambioException]
     * sin borrar nada: el trabajo del compañero jamás se pisa en silencio.
     * El legado por nombre solo se toca cuando el nombre identifica una única
     * ficha ([absorberBorradorLegado]).
     *
     * @param snapshotEsperado Cantidades que la pantalla mostró, o null para
     *   conservar el vaciado directo de procesos internos.
     */
    suspend fun eliminarCarritoProveedor(
        proveedorNombre: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        proveedorId: String? = null,
        absorberBorradorLegado: Boolean = false,
        snapshotEsperado: Map<String, Int>? = null
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            farmaciaYSucursalActiva()
                ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para vaciar el carrito."))
        }
        val (farmaciaId, sucursalId) = ids
        return try {
            val col = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
            val docRef = docCarrito(col, proveedorId, proveedorNombre)
            val docRefLegacy = docCarritoLegado(col, proveedorNombre)
                ?.takeIf { absorberBorradorLegado && it.path != docRef.path }

            firestore.runTransaction { tx ->
                // Todas las lecturas primero (regla de Firestore).
                val snap = tx.get(docRef)
                val snapLegacy = docRefLegacy?.let { tx.get(it) }

                if (snapshotEsperado != null) {
                    val actual = cantidadesDeItems(snap).toMutableMap()
                    cantidadesDeItems(snapLegacy).forEach { (id, cantidad) ->
                        actual[id] = (actual[id] ?: 0) + cantidad
                    }
                    val esperado = snapshotEsperado.filterValues { it > 0 }
                    if (actual != esperado) {
                        throw CarritoCambioException(
                            "El pedido cambió mientras lo vaciabas: otra tablet agregó o quitó productos. No se borró nada; revisa el pedido actualizado."
                        )
                    }
                }

                if (snap.exists()) tx.delete(docRef)
                if (snapLegacy?.exists() == true) {
                    tx.delete(docRefLegacy)
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error eliminando carrito ($proveedorNombre): ${e.message}", e)
            Result.failure(e)
        }
    }

    /** Ítems crudos de un documento de carrito, listos para fusionar. */
    private fun itemsRawDe(snap: DocumentSnapshot?): Map<String, Any> {
        if (snap == null || !snap.exists()) return emptyMap()
        @Suppress("UNCHECKED_CAST")
        return (snap.get("items") as? Map<String, Any>) ?: emptyMap()
    }

    /**
     * Fusiona dos líneas crudas de carrito en una sola, sumando cantidades y
     * conservando la firma de cada persona. Es la base del movimiento atómico
     * entre el borrador sin proveedor y el carrito del proveedor elegido.
     *
     * @return Línea fusionada, o null si la cantidad total no es positiva.
     */
    internal fun fusionarItemParaMover(
        existente: Any?,
        nuevo: Any?,
        ahoraMs: Long,
        usuarioKey: String,
        atribuirMovidoAUsuario: Boolean
    ): Map<String, Any>? {
        val cantExistente = cantidadDeItemCarrito(existente)
        val cantNueva = cantidadDeItemCarrito(nuevo)
        val total = cantExistente + cantNueva
        if (total <= 0) return null

        val aportes = mutableMapOf<String, AporteCarrito>()
        fun leerAportes(valor: Any?) {
            val contribuidores = (valor as? Map<*, *>)?.get("contribuidores") as? Map<*, *> ?: return
            contribuidores.forEach { (quien, dato) ->
                val clave = quien?.toString()?.trim().orEmpty()
                if (clave.isBlank()) return@forEach
                val mapa = dato as? Map<*, *>
                val cantidad = (mapa?.get("cantidad") as? Number)?.toInt()
                    ?: (dato as? Number)?.toInt()
                    ?: 0
                val ms = (mapa?.get("actualizadoMs") as? Number)?.toLong() ?: 0L
                if (cantidad > 0) {
                    val previo = aportes[clave]
                    aportes[clave] = AporteCarrito(
                        cantidad = (previo?.cantidad ?: 0) + cantidad,
                        actualizadoMs = maxOf(previo?.actualizadoMs ?: 0L, ms)
                    )
                }
            }
        }
        leerAportes(existente)
        leerAportes(nuevo)

        if (atribuirMovidoAUsuario && cantNueva > 0 && usuarioKey.isNotBlank()) {
            val origenTeníaFirma = ((nuevo as? Map<*, *>)?.get("contribuidores") as? Map<*, *>)
                ?.isNotEmpty() == true
            if (!origenTeníaFirma) {
                val previo = aportes[usuarioKey]
                aportes[usuarioKey] = AporteCarrito(
                    cantidad = (previo?.cantidad ?: 0) + cantNueva,
                    actualizadoMs = ahoraMs
                )
            }
        }

        return mapOf(
            "cantidad" to total,
            "contribuidores" to aportes.mapValues { (_, aporte) ->
                mapOf(
                    "cantidad" to aporte.cantidad,
                    "actualizadoMs" to aporte.actualizadoMs
                )
            }
        )
    }

    /**
     * Pasa TODO el borrador de un proveedor origen (normalmente "Sin Proveedor")
     * al carrito de un proveedor real, en una sola transacción.
     *
     * Si el origen cambió respecto de [esperado] (otra tablet agregó o quitó),
     * aborta sin mover nada. Si el origen ya está vacío y el destino ya contiene
     * lo esperado, se considera un reintento exitoso y no duplica.
     *
     * @param esperado Cantidades que la pantalla mostró al confirmar, o null.
     */
    suspend fun moverCarritoProveedor(
        origenNombre: String,
        destinoId: String,
        destinoNombre: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        absorberDestinoLegado: Boolean = false,
        usuarioId: String = "",
        usuarioNombre: String = "",
        esperado: Map<String, Int>? = null
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            farmaciaYSucursalActiva()
                ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para mover el pedido."))
        }
        if (origenNombre.isBlank() || (destinoId.isBlank() && destinoNombre.isBlank())) {
            return Result.failure(IllegalArgumentException("El pedido necesita un proveedor de destino."))
        }
        val (farmaciaId, sucursalId) = ids
        val col = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
        val proveedoresCol = FarmadonPaths.proveedores(firestore, farmaciaId, sucursalId)
        val nombresCol = FarmadonPaths.proveedoresNombres(firestore, farmaciaId, sucursalId)
        val origenRef = docCarrito(col, null, origenNombre)
        val origenLegacyRef = docCarritoLegado(col, origenNombre)
            ?.takeIf { it.path != origenRef.path }
        val destinoRef = docCarrito(col, destinoId.takeIf { it.isNotBlank() }, destinoNombre)
        val destinoLegacyRef = docCarritoLegado(col, destinoNombre)
            ?.takeIf { absorberDestinoLegado && it.path != destinoRef.path }
        val usuarioKey = claveUsuarioCarrito(usuarioNombre, usuarioId)
        val ahoraMs = HoraServidor.ahoraMs()

        return try {
            firestore.runTransaction { tx ->
                // Todas las lecturas primero.
                val origenSnap = tx.get(origenRef)
                val origenLegacySnap = origenLegacyRef?.let { tx.get(it) }
                val destinoSnap = tx.get(destinoRef)
                val destinoLegacySnap = destinoLegacyRef?.let { tx.get(it) }
                // R13: el proveedor destino de un borrador movido no puede estar
                // archivado. Si la pantalla solo manda su nombre legado, se resuelve
                // por la reserva única de nombres: el candado no depende del ID.
                val proveedorSnap = if (destinoId.isNotBlank()) {
                    tx.get(proveedoresCol.document(destinoId))
                } else {
                    resolverProveedorPorNombreEnTx(tx, nombresCol, proveedoresCol, destinoNombre)
                }
                if (proveedorSnap?.exists() == true && proveedorSnap.getBoolean("activo") == false) {
                    throw CarritoCambioException(
                        "El proveedor está archivado y no admite pedidos nuevos. Reactívalo para poder pedirle."
                    )
                }

                val origenRaw = mutableMapOf<String, Any>()
                itemsRawDe(origenSnap).forEach { (pid, raw) -> origenRaw[pid] = raw }
                itemsRawDe(origenLegacySnap).forEach { (pid, raw) ->
                    val fusionado = fusionarItemParaMover(origenRaw[pid], raw, ahoraMs, usuarioKey, false)
                    if (fusionado != null) origenRaw[pid] = fusionado
                }
                origenRaw.entries.removeIf { cantidadDeItemCarrito(it.value) <= 0 }

                val origenCantidades = origenRaw.mapValues { cantidadDeItemCarrito(it.value) }
                val esperadoLimpio = esperado?.filterValues { it > 0 }.orEmpty()

                if (origenCantidades.isEmpty()) {
                    if (esperadoLimpio.isNotEmpty()) {
                        val destinoCantidades = mutableMapOf<String, Int>()
                        itemsRawDe(destinoSnap).forEach { (pid, raw) ->
                            val cantidad = cantidadDeItemCarrito(raw)
                            if (cantidad > 0) destinoCantidades[pid] = cantidad
                        }
                        itemsRawDe(destinoLegacySnap).forEach { (pid, raw) ->
                            val cantidad = cantidadDeItemCarrito(raw)
                            if (cantidad > 0) {
                                destinoCantidades[pid] = (destinoCantidades[pid] ?: 0) + cantidad
                            }
                        }
                        val yaAplicado = esperadoLimpio.all { (pid, cantidad) ->
                            (destinoCantidades[pid] ?: 0) >= cantidad
                        }
                        if (!yaAplicado) {
                            throw CarritoCambioException(
                                "Otro usuario ya pasó este pedido a un proveedor. Revisa el directorio: el proveedor que lo tomó lo tiene en su pedido."
                            )
                        }
                    }
                    return@runTransaction
                }

                if (esperado != null && origenCantidades != esperadoLimpio) {
                    throw CarritoCambioException(
                        "El pedido cambió mientras lo pasabas a proveedor. Revisa el carrito y vuelve a intentar."
                    )
                }

                val destinoRaw = mutableMapOf<String, Any>()
                itemsRawDe(destinoSnap).forEach { (pid, raw) -> destinoRaw[pid] = raw }
                itemsRawDe(destinoLegacySnap).forEach { (pid, raw) ->
                    val fusionado = fusionarItemParaMover(destinoRaw[pid], raw, ahoraMs, usuarioKey, false)
                    if (fusionado != null) destinoRaw[pid] = fusionado
                }
                origenRaw.forEach { (pid, raw) ->
                    val fusionado = fusionarItemParaMover(destinoRaw[pid], raw, ahoraMs, usuarioKey, true)
                    if (fusionado == null) destinoRaw.remove(pid) else destinoRaw[pid] = fusionado
                }

                val datos = mutableMapOf<String, Any>(
                    "items" to destinoRaw,
                    "proveedorNombre" to destinoNombre.trim(),
                    "actualizadoMs" to ahoraMs
                )
                if (destinoId.isNotBlank()) datos["proveedorId"] = destinoId.trim()
                tx.set(destinoRef, datos, SetOptions.merge())

                if (origenSnap.exists()) tx.delete(origenRef)
                if (origenLegacySnap?.exists() == true) tx.delete(origenLegacyRef)
                if (destinoLegacySnap?.exists() == true) tx.delete(destinoLegacyRef)
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error moviendo carrito '$origenNombre' a '$destinoNombre': ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Extra 1A: Comprueba honestamente si el borrador del proveedor sigue existiendo en el servidor.
     * Nunca se afirma que el borrador está intacto sin comprobarlo.
     */
    suspend fun comprobarExisteCarrito(
        proveedorNombre: String,
        proveedorId: String? = null,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): ResultadoExisteCarrito {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            farmaciaYSucursalActiva() ?: return ResultadoExisteCarrito.NO_SE_PUDO_VERIFICAR
        }
        val (farmaciaId, sucursalId) = ids
        return try {
            val col = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
            val docRef = docCarrito(col, proveedorId, proveedorNombre)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val items = snap.get("items") as? Map<*, *>
                if (items != null && items.isNotEmpty()) ResultadoExisteCarrito.EXISTE else ResultadoExisteCarrito.NO_EXISTE
            } else {
                if (proveedorNombre.isNotBlank()) {
                    val snapLeg = col.document(claveCarritoDoc(proveedorNombre)).get().await()
                    val itemsLeg = snapLeg.get("items") as? Map<*, *>
                    if (itemsLeg != null && itemsLeg.isNotEmpty()) ResultadoExisteCarrito.EXISTE else ResultadoExisteCarrito.NO_EXISTE
                } else ResultadoExisteCarrito.NO_EXISTE
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            ResultadoExisteCarrito.NO_SE_PUDO_VERIFICAR
        }
    }
}