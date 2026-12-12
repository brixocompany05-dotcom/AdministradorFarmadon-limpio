package com.app.administradorfarmadon.compras.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.logica.claveUsuarioCarrito
import com.app.administradorfarmadon.compras.modelo.*
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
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
                    cerrarPorErrorEscucha(error)
                    return@addSnapshotListener
                }

                val mapa = mutableMapOf<String, MutableMap<String, Int>>()
                val mapaContribuidores = mutableMapOf<String, MutableMap<String, Map<String, AporteCarrito>>>()
                val mapaPresentaciones = mutableMapOf<String, MutableMap<String, SeleccionPresentacionCarrito>>()
                val docTimestamps = mutableMapOf<String, Long>()
                val docTimestampsContrib = mutableMapOf<String, Long>()
                val docTimestampsPres = mutableMapOf<String, Long>()
                snapshot?.documents?.forEach { doc ->
                    val provId = doc.getString("proveedorId")?.takeIf { it.isNotBlank() }
                    val provNombre = doc.getString("proveedorNombre")?.takeIf { it.isNotBlank() } ?: doc.id
                    // Borrador nuevo: siempre identificado por proveedorId.
                    // El grupo "Sin proveedor" conserva su clave especial.
                    val claveProv = when {
                        provId != null -> provId
                        com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(provNombre) -> provNombre
                        else -> return@forEach
                    }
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
                    val presProv = seleccionesDeDocumento(doc)
                    if (presProv.isNotEmpty()) {
                        val prevMs = docTimestampsPres[claveProv] ?: -1L
                        if (docActualizadoMs >= prevMs) {
                            mapaPresentaciones[claveProv] = presProv.toMutableMap()
                            docTimestampsPres[claveProv] = docActualizadoMs
                        }
                    }
                }
                trySend(CarritoReposicionSnapshot(mapa, mapaContribuidores, mapaPresentaciones))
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
     * Un borrador de proveedor real SIEMPRE necesita su ID; no se inventa una
     * clave por nombre.
     */
    fun claveCarritoDocPorId(proveedorId: String?): String {
        val limpio = proveedorId?.trim()?.replace("/", "-").orEmpty()
        require(limpio.isNotBlank()) { "El borrador necesita el ID del proveedor." }
        return if (limpio.startsWith("prov_")) limpio else "prov_$limpio"
    }

    /** Resuelve el documento del carrito por ID de proveedor. */
    internal fun docCarrito(
        col: CollectionReference,
        proveedorId: String?,
        proveedorNombre: String
    ): DocumentReference {
        if (!proveedorId.isNullOrBlank()) {
            return col.document(claveCarritoDocPorId(proveedorId))
        }
        require(com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(proveedorNombre)) {
            "El borrador necesita un proveedor real de la agenda de la farmacia."
        }
        return col.document(claveCarritoDoc(proveedorNombre))
    }

    /** Cantidad del ítem del carrito: formato mapa nuevo o número suelto legado. */
    internal fun cantidadDeItemCarrito(valor: Any?): Int {
        val item = valor as? Map<*, *>
        return (item?.get("cantidad") as? Number)?.toInt()
            ?: (valor as? Number)?.toInt()
            ?: 0
    }

    /**
     * Lee la presentación elegida guardada en un ítem del carrito.
     * Devuelve null si el carrito es legado y nunca se eligió presentación.
     */
    internal fun seleccionDeItemCarrito(valor: Any?): SeleccionPresentacionCarrito? {
        val item = valor as? Map<*, *> ?: return null
        val nombre = (item["nombre"] as? String)?.trim().orEmpty()
        val id = (item["presentacionId"] as? String)?.trim().orEmpty()
        if (nombre.isBlank() && id.isBlank()) return null
        val factor = (item["factorContenido"] as? Number)?.toDouble() ?: 0.0
        val unidad = (item["unidadContenido"] as? String)?.trim().orEmpty()
        val contenidosRaw = item["contenidoPresentaciones"] as? Map<*, *>
        val contenidos = contenidosRaw
            ?.mapNotNull { (clave, v) ->
                val n = (clave as? String)?.trim().orEmpty()
                val c = (v as? Number)?.toDouble() ?: 0.0
                if (n.isNotBlank() && c > 0.0) n to c else null
            }
            ?.toMap()
            ?: emptyMap()
        return SeleccionPresentacionCarrito(
            presentacionId = id,
            nombre = nombre,
            factorContenido = factor,
            unidadContenido = unidad,
            contenidoPresentaciones = contenidos
        )
    }

    /**
     * Selecciones de presentación guardadas en un documento de carrito.
     * Se usa tanto en la escucha viva como en el envío transaccional del pedido.
     */
    internal fun seleccionesDeDocumento(
        snap: DocumentSnapshot?
    ): Map<String, SeleccionPresentacionCarrito> {
        if (snap == null || !snap.exists()) return emptyMap()
        val raw = snap.get("presentaciones") as? Map<*, *> ?: return emptyMap()
        return raw.mapNotNull { (clave, valor) ->
            val productoId = (clave as? String)?.trim().orEmpty()
            val seleccion = seleccionDeItemCarrito(valor) ?: return@mapNotNull null
            if (productoId.isBlank()) null else productoId to seleccion
        }.toMap()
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
        proveedorId: String? = null
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) Pair(farmaciaIdParam, sucursalIdParam) else farmaciaYSucursalActiva()
            ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para guardar el carrito."))
        val (farmaciaId, sucursalId) = ids
        if ((proveedorNombre.isBlank() && proveedorId.isNullOrBlank()) || cambios.isEmpty()) return Result.success(Unit)

        val colRef = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
        val docRef = docCarrito(colRef, proveedorId, proveedorNombre)

        val usuarioKey = claveUsuarioCarrito(usuarioNombre, usuarioId)
        val idLimpio = usuarioId.trim().takeUnless { it.isBlank() || it.equals("Sistema", ignoreCase = true) }
        val ahoraMs = HoraServidor.ahoraMs()

        return try {
            firestore.runTransaction { tx ->
                // 1. ALL READS FIRST (regla Firestore: todas las lecturas antes de escrituras)
                val snap = tx.get(docRef)

                // Idempotencia y control de crecimiento (D1): tope 50 en la misma tx.
                val ultimosIntents = if (snap.exists()) {
                    (snap.get("ultimosIntents") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                } else emptyList()
                if (intentId.isNotBlank() && intentId in ultimosIntents) {
                    return@runTransaction
                }

                @Suppress("UNCHECKED_CAST")
                val itemsRaw = ((snap.get("items") as? Map<String, Any>) ?: emptyMap()).toMutableMap()
                @Suppress("UNCHECKED_CAST")
                val presentacionesRaw = ((snap.get("presentaciones") as? Map<String, Any>) ?: emptyMap()).toMutableMap()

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
                    // R2: preservar el exceso negativo SOLO mientras la cantidad esté en 0.
                    // Si un lote posterior ya dejó cantidad > 0, no se arrastra un exceso negativo
                    // viejo que restaría silenciosamente cuando la persona vuelva a tocar −1.
                    val excesoNegativoPrevio = if (cantidadVigente == 0) {
                        (itemActual?.get("excesoNegativo") as? Number)?.toInt() ?: 0
                    } else 0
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
                        presentacionesRaw.remove(productoId)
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
                    "presentaciones" to presentacionesRaw,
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

                // El campo `items` se escribe COMPLETO: con merge, Firestore fusiona
                // los mapas anidados y un producto llevado a 0 volvería a aparecer
                // con su cantidad vieja. `update` reemplaza el mapa tal como quedó.
                if (snap.exists()) {
                    tx.update(docRef, docData)
                } else {
                    tx.set(docRef, docData)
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
     * Guarda la presentación elegida para una línea del carrito compartido.
     *
     * Es una escritura atómica e independiente de la cantidad: la persona puede
     * cambiar de empaque sin tocar el número de unidades. Si el carrito aún no
     * existe, nace con la selección y sin cantidades.
     */
    suspend fun guardarSeleccionPresentacion(
        proveedorNombre: String,
        productoId: String,
        seleccion: SeleccionPresentacionCarrito,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        proveedorId: String? = null
    ): Result<Unit> {
        if (productoId.isBlank()) return Result.success(Unit)
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            farmaciaYSucursalActiva()
                ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para guardar la presentación."))
        }
        val (farmaciaId, sucursalId) = ids
        val colRef = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
        val docRef = docCarrito(colRef, proveedorId, proveedorNombre)
        val seleccionMap = mapOf(
            "presentacionId" to seleccion.presentacionId,
            "nombre" to seleccion.nombre,
            "factorContenido" to seleccion.factorContenido,
            "unidadContenido" to seleccion.unidadContenido,
            "contenidoPresentaciones" to seleccion.contenidoPresentaciones
        )
        return try {
            firestore.runTransaction { tx ->
                val snap = tx.get(docRef)
                val ahoraMs = HoraServidor.ahoraMs()
                @Suppress("UNCHECKED_CAST")
                val actuales = ((snap.get("presentaciones") as? Map<String, Any>) ?: emptyMap()).toMutableMap()
                actuales[productoId] = seleccionMap
                if (snap.exists()) {
                    tx.update(
                        docRef,
                        mapOf(
                            "presentaciones" to actuales,
                            "actualizadoMs" to ahoraMs
                        )
                    )
                } else {
                    val data = mutableMapOf<String, Any>(
                        "items" to emptyMap<String, Any>(),
                        "presentaciones" to actuales,
                        "proveedorNombre" to proveedorNombre.trim(),
                        "actualizadoMs" to ahoraMs
                    )
                    if (!proveedorId.isNullOrBlank()) data["proveedorId"] = proveedorId.trim()
                    tx.set(docRef, data)
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error guardando presentación ($proveedorNombre, $productoId): ${e.message}", e)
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
            val docRef = docCarrito(col, proveedorId, proveedorNombre)
            val snap = docRef.get().await()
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
        proveedorId: String? = null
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
        return try {
            firestore.runTransaction { tx ->
                val snap = tx.get(docRef)

                @Suppress("UNCHECKED_CAST")
                val itemsRaw = ((snap.get("items") as? Map<String, Any>) ?: emptyMap()).toMutableMap()
                var modificado = false
                if (itemsRaw.containsKey(productoId)) {
                    itemsRaw.remove(productoId)
                    modificado = true
                }
                if (modificado || snap.exists()) {
                    val updates = mutableMapOf<String, Any>(
                        "items" to itemsRaw,
                        "proveedorNombre" to proveedorNombre.trim(),
                        "actualizadoMs" to HoraServidor.ahoraMs()
                    )
                    if (!proveedorId.isNullOrBlank()) updates["proveedorId"] = proveedorId.trim()
                    if (snap.exists()) {
                        tx.update(docRef, updates)
                    } else {
                        tx.set(docRef, updates)
                    }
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

            val idsReales = mutableSetOf<String>()
            // La identidad vive solo en la agenda global; de ahí salen los IDs
            // reales para no borrar el carrito de un proveedor válido.
            val proveedoresCol = FarmadonPaths.proveedoresMaestros(firestore, farmaciaId)
            var query: Query = proveedoresCol.orderBy(FieldPath.documentId()).limit(200)
            while (true) {
                val snap = query.get().await()
                if (snap.isEmpty) break
                val docs = snap.documents
                docs.mapNotNullTo(idsReales) { doc ->
                    doc.id.trim().takeIf { it.isNotBlank() }
                }
                if (docs.size < 200) break
                val ultimoDoc = docs.last()
                query = proveedoresCol.orderBy(FieldPath.documentId())
                    .startAfter(ultimoDoc)
                    .limit(200)
            }
            val huerfanos = carritos.documents.filter { doc ->
                val provId = doc.getString("proveedorId")?.trim().orEmpty()
                if (provId.isNotBlank()) {
                    // Borrador nuevo: el proveedor debe existir en la agenda.
                    provId !in idsReales
                } else {
                    // Sin ID solo se conserva el grupo especial "Sin proveedor".
                    val nombre = doc.getString("proveedorNombre")?.trim().orEmpty()
                    !esGrupoSinProveedor(nombre) && !esGrupoSinProveedor(doc.id)
                }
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
     *
     * @param snapshotEsperado Cantidades que la pantalla mostró, o null para
     *   conservar el vaciado directo de procesos internos.
     */
    suspend fun eliminarCarritoProveedor(
        proveedorNombre: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        proveedorId: String? = null,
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

            firestore.runTransaction { tx ->
                // Todas las lecturas primero (regla de Firestore).
                val snap = tx.get(docRef)

                if (snapshotEsperado != null) {
                    val actual = cantidadesDeItems(snap)
                    val esperado = snapshotEsperado.filterValues { it > 0 }
                    if (actual != esperado) {
                        throw CarritoCambioException(
                            "El pedido cambió mientras lo vaciabas: otra tablet agregó o quitó productos. No se borró nada; revisa el pedido actualizado."
                        )
                    }
                }

                if (snap.exists()) tx.delete(docRef)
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
        if (origenNombre.isBlank() || destinoId.isBlank()) {
            return Result.failure(IllegalArgumentException("Selecciona el proveedor de la agenda de la farmacia."))
        }
        val (farmaciaId, sucursalId) = ids
        val col = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
        val proveedoresCol = FarmadonPaths.proveedores(firestore, farmaciaId, sucursalId)
        val origenRef = docCarrito(col, null, origenNombre)
        val destinoRef = docCarrito(col, destinoId, destinoNombre)
        val usuarioKey = claveUsuarioCarrito(usuarioNombre, usuarioId)
        val ahoraMs = HoraServidor.ahoraMs()

        return try {
            firestore.runTransaction { tx ->
                // Todas las lecturas primero.
                val origenSnap = tx.get(origenRef)
                val destinoSnap = tx.get(destinoRef)
                // R13: el proveedor destino de un borrador movido no puede estar
                // archivado. La identidad y el estado global se leen de la agenda;
                // la ficha local aporta la pausa de esta sede.
                val proveedorSnap = tx.get(proveedoresCol.document(destinoId))
                val maestroSnap = tx.get(
                    FarmadonPaths.proveedoresMaestros(firestore, farmaciaId).document(destinoId)
                )
                if (!maestroSnap.exists()) {
                    throw CarritoCambioException(
                        "El proveedor ya no existe en la agenda de la farmacia. Actualiza la lista."
                    )
                }
                if (maestroSnap.getBoolean("activo") == false) {
                    throw CarritoCambioException(
                        "El proveedor está archivado en toda la farmacia y no admite pedidos nuevos. " +
                            "Reactívalo para poder pedirle."
                    )
                }
                if (proveedorSnap.getBoolean("activo") == false) {
                    throw CarritoCambioException(
                        "El proveedor está pausado en esta sede y no admite pedidos nuevos. Reactívalo para poder pedirle."
                    )
                }

                val origenRaw = mutableMapOf<String, Any>()
                itemsRawDe(origenSnap).forEach { (pid, raw) -> origenRaw[pid] = raw }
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
                // `items` viaja completo: merge conservaría líneas o aportes viejos
                // que ya no forman parte del pedido destino.
                if (destinoSnap.exists()) {
                    tx.update(destinoRef, datos)
                } else {
                    tx.set(destinoRef, datos)
                }

                if (origenSnap.exists()) tx.delete(origenRef)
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
            val items = snap.get("items") as? Map<*, *>
            return if (snap.exists() && items != null && items.isNotEmpty()) {
                ResultadoExisteCarrito.EXISTE
            } else {
                ResultadoExisteCarrito.NO_EXISTE
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            ResultadoExisteCarrito.NO_SE_PUDO_VERIFICAR
        }
    }
}