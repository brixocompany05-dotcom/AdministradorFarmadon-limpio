package com.app.administradorfarmadon.compras.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.modelo.*
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.logica.EstadoPedidoCompra
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.compras.logica.claveUsuarioCarrito
import com.app.administradorfarmadon.compras.logica.debeLiberarPuntero
import com.app.administradorfarmadon.compras.logica.elegirNumeroOrdenLibre
import com.app.administradorfarmadon.compras.logica.fallosMapeoPedidos
import com.app.administradorfarmadon.compras.logica.generarNumeroOrden
import com.app.administradorfarmadon.inventario.compartido.datos.IngresoMercaderiaRepository
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// Compatibilidad de tipos delegada a com.app.administradorfarmadon.compras.modelo (R6)
typealias ItemRecepcionEntrega = com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
typealias RecepcionEntrega = com.app.administradorfarmadon.compras.modelo.RecepcionEntrega
typealias PedidoCompra = com.app.administradorfarmadon.compras.modelo.PedidoCompra
typealias EntradaBitacoraPedido = com.app.administradorfarmadon.compras.modelo.EntradaBitacoraPedido
typealias LoteExistenteVista = com.app.administradorfarmadon.compras.modelo.LoteExistenteVista
typealias CarritoReposicionSnapshot = com.app.administradorfarmadon.compras.modelo.CarritoReposicionSnapshot
typealias ResultadoDescarteProducto = com.app.administradorfarmadon.compras.modelo.ResultadoDescarteProducto

enum class ResultadoExisteCarrito {
    EXISTE,
    NO_EXISTE,
    NO_SE_PUDO_VERIFICAR
}

class TicketYaProcesadoConPendientesException(
    val ticketId: String,
    val numeroOrden: String,
    val itemsPendientes: Int,
    message: String = "No se agregó este intento a la orden. El intento anterior ya quedó guardado y este borrador todavía tiene unidades. Revisa la orden en Enviados o vuelve a enviar."
) : IllegalStateException(message)

class PedidoCompraRepository(
    private val firestore: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "PedidoCompraRepository"
    }

    private fun obtenerFarmaciaYSucursal(): Pair<String, String>? {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return null
        return Pair(farmaciaId, sucursalId)
    }

    //  CARRITO DE REPOSICIÓN COMPARTIDO EN FIRESTORE 
    // Un documento por proveedor. Todos los usuarios de la sucursal ven el mismo carrito.
    // Estructura: {items: {productoId: cantidad}, actualizadoPor: email}

    fun observarCarritosReposicion(onErrorEscucha: ((String) -> Unit)? = null): Flow<CarritoReposicionSnapshot> = callbackFlow {
        val ids = obtenerFarmaciaYSucursal()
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
                    val claveProv: String = if (!provId.isNullOrBlank()) {
                        provId
                    } else {
                        // Fallback nombre solo si id vacío (legado).
                        // Si dos documentos sin id tienen el mismo provNombre, marcar y no unir silenciosamente.
                        val docPrevio = docsPorFallbackNombre[provNombre]
                        if (docPrevio != null && docPrevio != doc.id) {
                            Log.w(TAG, "Colisión de borrador legado sin proveedorId para '$provNombre': docs $docPrevio y ${doc.id}. Separando por docId.")
                            "${provNombre}#${doc.id}"
                        } else {
                            docsPorFallbackNombre[provNombre] = doc.id
                            provNombre
                        }
                    }
                    val docActualizadoMs = (doc.get("actualizadoMs") as? Number)?.toLong() ?: 0L
                    @Suppress("UNCHECKED_CAST")
                    val itemsRaw = doc.get("items") as? Map<*, *> ?: return@forEach
                    val carroProv = mutableMapOf<String, Int>()
                    val contribProv = mutableMapOf<String, Map<String, AporteCarrito>>()
                    itemsRaw.forEach { (clave, valor) ->
                        val item = valor as? Map<*, *>
                        val c = (item?.get("cantidad") as? Number)?.toInt()
                            ?: (valor as? Number)?.toInt()
                            ?: 0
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

    /**
     * Escritura del carrito compartido, ATÓMICA e IDEMPOTENTE (multiusuario seguro).
     *
     * 1 sola transacción por lote de toques (todo-o-nada).
     * Idempotencia por intentId: si se reintenta por corte de red y el servidor ya
     * lo había aplicado, retorna éxito directo sin duplicar ni sumar deltas dos veces.
     * Migra automáticamente de doc legado (por nombre) a clave prov_<id>.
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
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) Pair(farmaciaIdParam, sucursalIdParam) else obtenerFarmaciaYSucursal()
            ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para guardar el carrito."))
        val (farmaciaId, sucursalId) = ids
        if ((proveedorNombre.isBlank() && proveedorId.isNullOrBlank()) || cambios.isEmpty()) return Result.success(Unit)

        val colRef = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
        val docRef = if (!proveedorId.isNullOrBlank()) {
            colRef.document(claveCarritoDocPorId(proveedorId))
        } else {
            colRef.document(claveCarritoDoc(proveedorNombre))
        }
        val docRefLegacy = if (proveedorNombre.isNotBlank()) {
            colRef.document(claveCarritoDoc(proveedorNombre))
        } else null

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

                // Unificar items del documento actual y legado si existe
                @Suppress("UNCHECKED_CAST")
                val itemsRaw = ((snap.get("items") as? Map<String, Any>) ?: emptyMap()).toMutableMap()
                if (snapLegacy != null && snapLegacy.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val itemsLegacy = snapLegacy.get("items") as? Map<String, Any>
                    if (itemsLegacy != null) {
                        for ((k, v) in itemsLegacy) {
                            if (!itemsRaw.containsKey(k)) {
                                itemsRaw[k] = v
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
                    val nuevaCantidad = (cantidadVigente + delta).coerceAtLeast(0)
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

                    if (nuevaCantidad <= 0) {
                        itemsRaw.remove(productoId)
                    } else {
                        itemsRaw[productoId] = mapOf(
                            "cantidad" to nuevaCantidad,
                            "contribuidores" to nuevoContribuidores.mapValues { (_, a) ->
                                mapOf("cantidad" to a.cantidad, "actualizadoMs" to a.actualizadoMs)
                            }
                        )
                    }
                }

                // 2. ALL WRITES AFTER
                val docData = mutableMapOf<String, Any>(
                    "items" to itemsRaw,
                    "proveedorNombre" to proveedorNombre.trim(),
                    "actualizadoMs" to ahoraMs,
                    "actualizadoEn" to com.google.firebase.Timestamp.now()
                )
                if (!proveedorId.isNullOrBlank()) {
                    docData["proveedorId"] = proveedorId.trim()
                }
                if (intentId.isNotBlank()) {
                    // D1: tope 50 en la misma tx.
                    // Si size >= 50 escribir lista completa recortada (takeLast(49) + intentId) con set merge en vez de arrayUnion;
                    // si < 50 seguir con arrayUnion. Nada de serverTimestamp dentro (R10: Timestamp.now ya existe en doc).
                    if (ultimosIntents.size >= 50) {
                        docData["ultimosIntents"] = ultimosIntents.takeLast(49) + intentId
                    } else {
                        docData["ultimosIntents"] = FieldValue.arrayUnion(intentId)
                    }
                }

                tx.set(docRef, docData, com.google.firebase.firestore.SetOptions.merge())

                // Si el documento legado existía y difiere del actual, se borra tras migrar
                if (snapLegacy != null && snapLegacy.exists() && docRefLegacy != null) {
                    tx.delete(docRefLegacy!!)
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
            obtenerFarmaciaYSucursal()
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
                val item = valor as? Map<*, *>
                val cantidad = (item?.get("cantidad") as? Number)?.toInt()
                    ?: (valor as? Number)?.toInt()
                    ?: 0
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
            obtenerFarmaciaYSucursal()
                ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para actualizar el carrito."))
        }
        val (farmaciaId, sucursalId) = ids
        if ((proveedorNombre.isBlank() && proveedorId.isNullOrBlank()) || productoId.isBlank()) return Result.success(Unit)
        val col = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
        val docRef = if (!proveedorId.isNullOrBlank()) col.document(claveCarritoDocPorId(proveedorId)) else col.document(claveCarritoDoc(proveedorNombre))
        val docRefLegacy = if (proveedorNombre.isNotBlank()) col.document(claveCarritoDoc(proveedorNombre)) else null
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
                if (snapLegacy != null && snapLegacy.exists() && docRefLegacy != null) {
                    @Suppress("UNCHECKED_CAST")
                    val itemsLeg = (snapLegacy.get("items") as? Map<String, Any>) ?: emptyMap()
                    if (itemsLeg.containsKey(productoId)) {
                        val newLeg = itemsLeg.toMutableMap()
                        newLeg.remove(productoId)
                        tx.set(docRefLegacy!!, mapOf("items" to newLeg), SetOptions.merge())
                    }
                }
                if (modificado || snap.exists()) {
                    val updates = mutableMapOf<String, Any>(
                        "items" to itemsRaw,
                        "proveedorNombre" to proveedorNombre.trim(),
                        "actualizadoMs" to HoraServidor.ahoraMs()
                    )
                    if (!proveedorId.isNullOrBlank()) updates["proveedorId"] = proveedorId.trim()
                    tx.set(docRef, updates, com.google.firebase.firestore.SetOptions.merge())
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
            obtenerFarmaciaYSucursal()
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

    suspend fun eliminarCarritoProveedor(
        proveedorNombre: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        proveedorId: String? = null
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            obtenerFarmaciaYSucursal()
                ?: return Result.failure(IllegalStateException("No hay una farmacia y sucursal activas para vaciar el carrito."))
        }
        val (farmaciaId, sucursalId) = ids
        return try {
            val col = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
            val docRef = if (!proveedorId.isNullOrBlank()) col.document(claveCarritoDocPorId(proveedorId)) else col.document(claveCarritoDoc(proveedorNombre))
            docRef.delete().await()
            if (proveedorNombre.isNotBlank() && docRef.id != claveCarritoDoc(proveedorNombre)) {
                col.document(claveCarritoDoc(proveedorNombre)).delete().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error eliminando carrito ($proveedorNombre): ${e.message}", e)
            Result.failure(e)
        }
    }



    /**
     * Observa los pedidos de compra de la sucursal activa en tiempo real.
     * Techo 200: los más recientes. El historial completo se pagina aparte.
     */
    fun observarPedidosRecientes(onErrorEscucha: ((String) -> Unit)? = null): Flow<List<PedidoCompra>> = callbackFlow {
        val ids = obtenerFarmaciaYSucursal()
        if (ids == null) {
            close(IllegalStateException("No hay una farmacia y sucursal activas para cargar pedidos."))
            return@callbackFlow
        }
        val (farmaciaId, sucursalId) = ids

        val query = FarmadonPaths.pedidosCompra(firestore, farmaciaId, sucursalId)
            .orderBy("fechaEmisionMs", Query.Direction.DESCENDING)
            .limit(200)

        val listener = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando pedidos_compra: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                close(error)
                return@addSnapshotListener
            }

            val docs = snapshot?.documents ?: emptyList()
            val idsLeidos = docs.map { it.id }
            val mapeados = docs.map { mapearPedido(it) }
            val fallos = fallosMapeoPedidos(idsLeidos, mapeados)
            if (fallos.isNotEmpty()) {
                val textoError = "No se pudo leer la orden ${fallos.joinToString()}: revisa el documento en Firestore."
                Log.e(TAG, textoError)
                onErrorEscucha?.invoke(textoError)
            }

            val pedidos = mapeados.filterNotNull()
            trySend(pedidos)
        }

        awaitClose { listener.remove() }
    }

    /**
     * Helper único de consolidación de ítems en transacción (R4).
     * Lo usan enviarPedidoDesdeCarrito y los caminos que suman a la orden viva.
     * 1B: Idempotente por ticketId (si ya se procesó ese ticket, no vuelve a sumar).
     * 3.8: Usa el precio nuevo si vino > 0 y deja constancia del cambio de precio en la bitácora.
     */
    internal fun consolidarItemsEnTransaccion(
        tx: Transaction,
        docRef: DocumentReference,
        snap: DocumentSnapshot,
        nuevosItems: List<ItemPedidoCompra>,
        usuarioNombre: String,
        ticketId: String = ""
    ): PedidoCompra {
        if (!snap.exists()) {
            throw IllegalStateException("La orden en camino ya no existe en el servidor.")
        }
        val ordenVigente = mapearPedido(snap)
            ?: throw IllegalStateException("No se pudo leer la información de la orden.")

        // 1B: Idempotencia por ticketId
        @Suppress("UNCHECKED_CAST")
        val ticketsPrevios = (snap.get("ticketsConsolidacion") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        if (ticketId.isNotBlank() && ticketsPrevios.contains(ticketId)) {
            if (nuevosItems.isNotEmpty()) {
                throw TicketYaProcesadoConPendientesException(
                    ticketId = ticketId,
                    numeroOrden = ordenVigente.numeroOrden,
                    itemsPendientes = nuevosItems.size
                )
            }
            Log.i(TAG, "Ticket de consolidación '$ticketId' ya fue procesado en la orden ${ordenVigente.numeroOrden}. No se duplican unidades.")
            return ordenVigente
        }

        // REGLA DE ORO: solo se modifica lo pendiente, jamás lo ya ocurrido.
        // ENVIADO intacta → crece el solicitado. ENTREGA_PARCIAL → crece el solicitado
        // manteniendo intacto lo ya recibido (cantidadRecibida no se toca por construcción).
        // Terminales (RECIBIDO/COMPLETADA_AJUSTE/CANCELADO) → prohibido agregar.
        if (ordenVigente.estado != "ENVIADO" && ordenVigente.estado != "ENTREGA_PARCIAL") {
            throw IllegalStateException("La orden ${ordenVigente.numeroOrden} está en estado '${ordenVigente.estado}' y ya no admite agregados.")
        }

        // A1: una cantidad en 0 o negativa no es un agregado válido. Sin este rechazo,
        // un negativo borraría o reduciría una línea ya enviada sin bitácora honesta.
        val invalidos = nuevosItems.filter { it.cantidad <= 0 }
        if (invalidos.isNotEmpty()) {
            throw IllegalArgumentException(
                "Hay cantidades inválidas para sumar a la orden (${invalidos.joinToString { it.productoNombre.trim() }}). Cada línea debe ser mayor a 0."
            )
        }

        // Consolidación por productoId EXACTO (misma variante/presentación, jamás por
        // nombre parecido). Solo crece el solicitado; lo ya recibido queda intacto.
        val itemsMap = ordenVigente.items.associateBy { it.productoId }.toMutableMap()
        val lineasModificadas = mutableListOf<String>()
        nuevosItems.forEach { nuevo ->
            val previo = itemsMap[nuevo.productoId]
            if (previo != null) {
                val antes = previo.cantidad
                val precioPrevio = previo.precioCompra
                val precioNuevo = if (nuevo.precioCompra > 0.0) nuevo.precioCompra else precioPrevio
                val cambioPrecio = nuevo.precioCompra > 0.0 && Math.abs(nuevo.precioCompra - precioPrevio) >= 0.001
                // Precio por TRAMOS: lo ya recibido queda congelado en totalCostoRecibido
                // y jamás se reescribe. Solo lo pendiente usa el precio nuevo.
                val costoRecibidoCongelado = if (previo.totalCostoRecibido > 0.0) {
                    previo.totalCostoRecibido
                } else if (previo.cantidadRecibida > 0) {
                    // Documento legado sin acumulado: congelar lo recibido al precio viejo.
                    previo.cantidadRecibida * precioPrevio
                } else {
                    0.0
                }
                itemsMap[nuevo.productoId] = previo.copy(
                    cantidad = previo.cantidad + nuevo.cantidad,
                    precioCompra = precioNuevo,
                    totalCostoRecibido = costoRecibidoCongelado
                )
                val infoPrecio = if (cambioPrecio) " (precio de lo pendiente actualizado: ${SessionManager.monedaSimbolo.ifBlank { "S/" }} $precioPrevio → ${SessionManager.monedaSimbolo.ifBlank { "S/" }} $precioNuevo; lo ya recibido no se toca)" else ""
                lineasModificadas.add("${previo.productoNombre.trim()}: $antes → ${antes + nuevo.cantidad} (+${nuevo.cantidad})$infoPrecio")
            } else {
                itemsMap[nuevo.productoId] = nuevo
                lineasModificadas.add("${nuevo.productoNombre.trim()}: 0 → ${nuevo.cantidad} (+${nuevo.cantidad}, precio: ${SessionManager.monedaSimbolo.ifBlank { "S/" }} ${nuevo.precioCompra})")
            }
        }
        val itemsFinales = itemsMap.values.toList()

        val ahoraMs = HoraServidor.ahoraMs()
        val fechaLegible = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(ahoraMs))
        @Suppress("UNCHECKED_CAST")
        val bitacoraActual = (snap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
        val totalUnidadesSumadas = nuevosItems.sumOf { it.cantidad }
        val nuevaEntrada = mapOf(
            "tipo" to "EDICION",
            "usuario" to usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } },
            "fecha" to fechaLegible,
            "fechaMs" to ahoraMs,
            "detalle" to "Se sumaron $totalUnidadesSumadas unidades a la orden en camino: ${lineasModificadas.joinToString("; ")}."
        )

        val itemsParaFirestore = itemsFinales.map { item ->
            mapOf(
                "productoId" to item.productoId,
                "productoNombre" to item.productoNombre,
                "presentacion" to item.presentacion,
                "categoria" to item.categoria,
                "codigo" to item.codigo,
                "precioCompra" to item.precioCompra,
                "cantidad" to item.cantidad,
                "cantidadRecibida" to item.cantidadRecibida,
                "totalCostoRecibido" to item.totalCostoRecibido
            )
        }

        val totalInversion = Math.round(itemsFinales.sumOf { it.subtotal } * 100.0) / 100.0
        // A5: los tickets de consolidación se podan a 50 (mismo criterio que ultimosIntents
        // del carrito). Sin tope, el documento crece hasta el límite de 1 MiB de Firestore.
        val ticketsActualizados = if (ticketId.isNotBlank()) {
            val todos = ticketsPrevios + ticketId
            if (todos.size > 50) todos.takeLast(50) else todos
        } else ticketsPrevios

        tx.set(
            docRef,
            mapOf(
                "items" to itemsParaFirestore,
                "totalProductos" to itemsFinales.size,
                "totalUnidades" to itemsFinales.sumOf { it.cantidad },
                "totalInversion" to totalInversion,
                "bitacora" to bitacoraActual + nuevaEntrada,
                "ticketsConsolidacion" to ticketsActualizados,
                "actualizadoEl" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )

        return ordenVigente.copy(
            items = itemsFinales,
            totalProductos = itemsFinales.size,
            totalUnidades = itemsFinales.sumOf { it.cantidad },
            totalInversion = totalInversion,
            ticketsConsolidacion = ticketsActualizados
        )
    }


    /**
     * LOTE 1 - 1A: Operación atómica indivisible para enviar pedido desde carrito.
     * En una sola transacción de Firestore:
     * 1. Lee el borrador vigente del carrito en Firestore.
     * 2. Si hay orden viva en camino, suma a ella (con ticketId para no duplicar, 1B, y precio nuevo 3.8).
     *    Si no, crea la nueva orden, candado de número de orden y puntero de orden viva.
     * 3. Borra el carrito del proveedor.
     * Todo ocurre en la misma transacción: éxito total o fallo total (cero borradores perdidos).
     */
    suspend fun enviarPedidoDesdeCarrito(
        proveedorId: String,
        proveedorNombre: String,
        proveedorRuc: String,
        proveedorTelefono: String,
        ticketId: String,
        usuarioNombre: String,
        catalogoProductos: Map<String, PharmProduct>,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<PedidoCompra> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            obtenerFarmaciaYSucursal()
                ?: return Result.failure(IllegalStateException("No hay sesión de farmacia o sucursal activa."))
        }
        val (farmaciaId, sucursalId) = ids
        val nombreProv = proveedorNombre.trim()
        if (com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(nombreProv)) {
            return Result.failure(IllegalArgumentException("La orden debe tener un proveedor asignado."))
        }

        val colCarrito = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
        val cartDocRef = if (proveedorId.isNotBlank()) {
            colCarrito.document(claveCarritoDocPorId(proveedorId))
        } else {
            colCarrito.document(claveCarritoDoc(nombreProv))
        }
        val cartDocRefLegacy = if (nombreProv.isNotBlank()) {
            colCarrito.document(claveCarritoDoc(nombreProv))
        } else null

        val colPedidos = FarmadonPaths.pedidosCompra(firestore, farmaciaId, sucursalId)
        val punteroRef = FarmadonPaths.ordenViva(firestore, farmaciaId, sucursalId, proveedorId, nombreProv)
        val idNuevoDoc = ticketId.trim().ifBlank { UUID.randomUUID().toString() }
        val nuevoPedidoRef = colPedidos.document(idNuevoDoc)

        return try {
            val resultadoPedido = firestore.runTransaction { tx ->
                // ── FASE 1: TODAS LAS LECTURAS PRIMERO (Regla de oro Firestore) ──
                val cartSnap = tx.get(cartDocRef)
                val cartSnapLegacy = if (cartDocRefLegacy != null && cartDocRefLegacy.path != cartDocRef.path) {
                    tx.get(cartDocRefLegacy)
                } else null

                val punteroSnap = tx.get(punteroRef)
                val idOrdenViva = punteroSnap.getString("pedidoId")?.trim().orEmpty()
                val docVivaRef = if (idOrdenViva.isNotBlank() && idOrdenViva != nuevoPedidoRef.id) {
                    colPedidos.document(idOrdenViva)
                } else null
                val snapViva = docVivaRef?.let { tx.get(it) }
                val ordenVivaValida = if (snapViva != null && snapViva.exists()) {
                    val estado = snapViva.getString("estado").orEmpty()
                    if (estado == "ENVIADO" || estado == "ENTREGA_PARCIAL") snapViva else null
                } else null

                val snapNuevo = if (ordenVivaValida == null) tx.get(nuevoPedidoRef) else null

                // Extraer ítems del carrito
                val itemsRaw = ((cartSnap.get("items") as? Map<*, *>) ?: emptyMap<Any?, Any?>()).toMutableMap()
                if (cartSnapLegacy != null && cartSnapLegacy.exists()) {
                    val legItems = cartSnapLegacy.get("items") as? Map<*, *>
                    if (legItems != null) {
                        for ((k, v) in legItems) {
                            if (k != null && !itemsRaw.containsKey(k)) itemsRaw[k] = v
                        }
                    }
                }

                val carro = mutableMapOf<String, Int>()
                itemsRaw.forEach { (clave, valor) ->
                    val item = valor as? Map<*, *>
                    val cantidad = (item?.get("cantidad") as? Number)?.toInt()
                        ?: (valor as? Number)?.toInt()
                        ?: 0
                    if (cantidad > 0 && clave != null) carro[clave.toString()] = cantidad
                }

                // Si el carrito está vacío: verificar si ya fue procesado con este ticketId (idempotencia en reintento)
                if (carro.isEmpty()) {
                    if (ordenVivaValida != null) {
                        @Suppress("UNCHECKED_CAST")
                        val tickets = (ordenVivaValida.get("ticketsConsolidacion") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        if (ticketId.isNotBlank() && tickets.contains(ticketId)) {
                            return@runTransaction mapearPedido(ordenVivaValida)!!
                        }
                    }
                    if (snapNuevo != null && snapNuevo.exists()) {
                        return@runTransaction mapearPedido(snapNuevo)!!
                    }
                    throw IllegalStateException("El carrito de este proveedor ya no existe o está vacío (otro usuario lo envió o lo vació).")
                }

                // Construir ítems de orden usando el catálogo actual
                val faltantes = carro.filter { (productoId, _) -> productoId !in catalogoProductos }
                if (faltantes.isNotEmpty()) {
                    throw IllegalStateException("Hay productos en el borrador que no están en el inventario actual.")
                }

                val itemsVigentes = carro.map { (productoId, cantidad) ->
                    val prod = catalogoProductos[productoId]!!
                    ItemPedidoCompra(
                        productoId = prod.id,
                        productoNombre = prod.name,
                        presentacion = prod.empaque.ifBlank { "Und" },
                        categoria = prod.category,
                        codigo = prod.code,
                        precioCompra = Math.round(prod.purchasePrice * 100.0) / 100.0,
                        cantidad = cantidad
                    )
                }

                // Lectura de candado de número si va a nacer una nueva orden
                val ahoraMs = HoraServidor.ahoraMs()
                var lockRefElegido: DocumentReference? = null
                var numeroGenerado: String? = null
                if (ordenVivaValida == null) {
                    if (snapNuevo != null && snapNuevo.exists()) {
                        // Ya existía con este id (reintento)
                    } else {
                        val num = elegirNumeroOrdenLibre(
                            ahoraMs = ahoraMs,
                            ocupado = { candidato ->
                                val ref = FarmadonPaths.numeroOrdenUsado(firestore, farmaciaId, sucursalId, candidato)
                                val snap = tx.get(ref)
                                if (!snap.exists()) {
                                    lockRefElegido = ref
                                    false
                                } else {
                                    true
                                }
                            },
                            maxIntentos = 5
                        ) ?: throw IllegalStateException("No se pudo asignar un número de orden único tras 5 intentos concurrentes. Reintenta la operación.")
                        numeroGenerado = num
                    }
                }

                // ── FASE 2: ESCRITURAS ATÓMICAS (Regla de oro Firestore) ──
                val ordenResultante: PedidoCompra

                if (ordenVivaValida != null && docVivaRef != null) {
                    ordenResultante = consolidarItemsEnTransaccion(
                        tx = tx,
                        docRef = docVivaRef,
                        snap = ordenVivaValida,
                        nuevosItems = itemsVigentes,
                        usuarioNombre = usuarioNombre,
                        ticketId = ticketId
                    )
                } else {
                    if (snapNuevo != null && snapNuevo.exists()) {
                        val ordenExistente = mapearPedido(snapNuevo)
                            ?: throw IllegalStateException("No se pudo leer la información de la orden creada previamente.")
                        if (itemsVigentes.isNotEmpty()) {
                            throw TicketYaProcesadoConPendientesException(
                                ticketId = ticketId,
                                numeroOrden = ordenExistente.numeroOrden,
                                itemsPendientes = itemsVigentes.size
                            )
                        }
                        ordenResultante = ordenExistente
                    } else {
                        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                        val fechaLegible = sdf.format(Date(ahoraMs))
                        val numFinal = numeroGenerado ?: ""
                        val itemsMap = itemsVigentes.map { item ->
                            mapOf(
                                "productoId" to item.productoId,
                                "productoNombre" to item.productoNombre,
                                "presentacion" to item.presentacion,
                                "categoria" to item.categoria,
                                "codigo" to item.codigo,
                                "precioCompra" to item.precioCompra,
                                "cantidad" to item.cantidad,
                                "cantidadRecibida" to item.cantidadRecibida,
                                "totalCostoRecibido" to item.totalCostoRecibido
                            )
                        }

                        val totalInv = Math.round(itemsVigentes.sumOf { it.subtotal } * 100.0) / 100.0
                        val ticketsList = if (ticketId.isNotBlank()) listOf(ticketId) else emptyList<String>()

                        val data = hashMapOf(
                            "id" to nuevoPedidoRef.id,
                            "numeroOrden" to numFinal,
                            "farmaciaId" to farmaciaId,
                            "sucursalId" to sucursalId,
                            "proveedorId" to proveedorId,
                            "proveedorNombre" to nombreProv,
                            "proveedorRuc" to proveedorRuc.trim(),
                            "proveedorTelefono" to proveedorTelefono.trim(),
                            "items" to itemsMap,
                            "recepciones" to emptyList<Map<String, Any>>(),
                            "totalProductos" to itemsVigentes.size,
                            "totalUnidades" to itemsVigentes.sumOf { it.cantidad },
                            "totalInversion" to totalInv,
                            "montoFacturadoReal" to 0.0,
                            "estado" to "ENVIADO",
                            "fechaEmision" to fechaLegible,
                            "fechaEmisionMs" to ahoraMs,
                            "fechaRecepcion" to "",
                            "notas" to "",
                            "usuarioEmisor" to usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } },
                            "bitacora" to listOf(
                                mapOf(
                                    "tipo" to "CREACION",
                                    "usuario" to usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } },
                                    "fecha" to fechaLegible,
                                    "fechaMs" to ahoraMs,
                                    "detalle" to "Pedido creado con ${itemsVigentes.size} productos y ${itemsVigentes.sumOf { it.cantidad }} unidades."
                                )
                            ),
                            "ticketsConsolidacion" to ticketsList,
                            "creadoEl" to FieldValue.serverTimestamp(),
                            "actualizadoEl" to FieldValue.serverTimestamp()
                        )

                        tx.set(nuevoPedidoRef, data)

                        if (lockRefElegido != null) {
                            tx.set(
                                lockRefElegido!!,
                                mapOf(
                                    "pedidoId" to nuevoPedidoRef.id,
                                    "numeroOrden" to numFinal,
                                    "proveedorId" to proveedorId,
                                    "proveedorNombre" to nombreProv,
                                    "creadoEl" to FieldValue.serverTimestamp()
                                )
                            )
                        }

                        tx.set(
                            punteroRef,
                            mapOf(
                                "pedidoId" to nuevoPedidoRef.id,
                                "proveedorId" to proveedorId,
                                "proveedorNombre" to nombreProv,
                                "estado" to "ENVIADO",
                                "actualizadoEl" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        )

                        ordenResultante = PedidoCompra(
                            id = nuevoPedidoRef.id,
                            numeroOrden = numFinal,
                            farmaciaId = farmaciaId,
                            sucursalId = sucursalId,
                            proveedorId = proveedorId,
                            proveedorNombre = nombreProv,
                            proveedorRuc = proveedorRuc.trim(),
                            proveedorTelefono = proveedorTelefono.trim(),
                            items = itemsVigentes,
                            recepciones = emptyList(),
                            totalProductos = itemsVigentes.size,
                            totalUnidades = itemsVigentes.sumOf { it.cantidad },
                            totalInversion = totalInv,
                            montoFacturadoReal = 0.0,
                            estado = "ENVIADO",
                            fechaEmision = fechaLegible,
                            fechaEmisionMs = ahoraMs,
                            fechaRecepcion = "",
                            notas = "",
                            usuarioEmisor = usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } },
                            ticketsConsolidacion = ticketsList
                        )
                    }
                }

                // ── FASE 3: BORRADO DEL CARRITO EN LA MISMA TRANSACCIÓN ──
                if (cartSnap.exists()) {
                    tx.delete(cartDocRef)
                }
                if (cartSnapLegacy != null && cartSnapLegacy.exists() && cartDocRefLegacy != null) {
                    tx.delete(cartDocRefLegacy)
                }

                ordenResultante
            }.await()

            Result.success(resultadoPedido)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error en enviarPedidoDesdeCarrito ($nombreProv): ${e.message}", e)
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
            obtenerFarmaciaYSucursal() ?: return ResultadoExisteCarrito.NO_SE_PUDO_VERIFICAR
        }
        val (farmaciaId, sucursalId) = ids
        return try {
            val col = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
            val docRef = if (!proveedorId.isNullOrBlank()) col.document(claveCarritoDocPorId(proveedorId)) else col.document(claveCarritoDoc(proveedorNombre))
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

    /**
     * Asienta de forma atómica y completa la recepción de mercadería física de una orden:
     * 1. Actualiza stock y lote FEFO de cada producto en inventario.
     * 2. Registra los movimientos en Kardex (ENTRADA_COMPRA).
     * 3. Crea o actualiza la factura en Cuentas por Pagar (compras_facturas).
     * 4. Registra el acta de entrega en la orden y actualiza su estado (RECIBIDO / ENTREGA_PARCIAL / COMPLETADA_AJUSTE).
     */
    suspend fun asentarRecepcionDirecta(
        pedidoId: String,
        numeroFactura: String,
        condicionPago: String,
        fechaVencimientoPago: String,
        fechaEmisionPapel: String = "",
        montoFactura: Double,
        montoPagado: Double = 0.0,
        metodoPago: String = "",
        pagosRecepcion: List<com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle> = emptyList(),
        saldoAFavorUsado: Double = 0.0,
        itemsRecepcion: List<ItemRecepcionEntrega>,
        cerrarConAjuste: Boolean = false,
        usuarioEmail: String = "",
        usuarioNombre: String = "",
        idempotenciaId: String = "",
        notasActa: String = "",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<Unit> {
        // Fuente única —” delega al repositorio unificado (1 tx para lote+stock+kardex+factura inmutable+pedido)
        return IngresoMercaderiaRepository(firestore).ingresar(
            pedidoId = pedidoId,
            numeroFactura = numeroFactura,
            condicionPago = condicionPago,
            fechaVencimientoPago = fechaVencimientoPago,
            fechaEmisionPapel = fechaEmisionPapel,
            montoFactura = montoFactura,
            montoPagadoEnRecepcion = montoPagado,
            metodoPago = metodoPago,
            pagosRecepcion = pagosRecepcion,
            saldoAFavorUsado = saldoAFavorUsado,
            items = itemsRecepcion,
            cerrarConAjuste = cerrarConAjuste,
            usuarioEmail = usuarioEmail,
            usuarioNombre = usuarioNombre,
            idempotenciaId = idempotenciaId,
            notasActa = notasActa,
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam
        )
    }

    /**
     * Cierra una orden con ajuste (cuando el proveedor quebró stock y no traerá el saldo).
     * Transaccional: relee el estado real antes de escribir para no pisar cambios concurrentes.
     */
    suspend fun cerrarOrdenConAjuste(
        pedidoId: String,
        motivo: String = "Quiebre de stock en proveedor",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            obtenerFarmaciaYSucursal()
                ?: return Result.failure(IllegalStateException("Sin sesión activa."))
        }
        val (farmaciaId, sucursalId) = ids

        return try {
            val docRef = FarmadonPaths.pedidosCompra(firestore, farmaciaId, sucursalId).document(pedidoId)
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val ahoraLegible = sdf.format(Date(HoraServidor.ahoraMs()))

            firestore.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("La orden no existe.")
                val pedido = mapearPedido(snap) ?: throw IllegalStateException("No se pudo leer el pedido.")
                if (!MaquinaEstadosPedido.puedeCerrarConAjuste(pedido.estado, pedido.totalEntregasFisicas)) {
                    throw IllegalStateException("No se puede cerrar con ajuste una orden en estado ${pedido.estado}. Solo aplica a entregas parciales con faltantes.")
                }
                if (!MaquinaEstadosPedido.puedeTransicionar(pedido.estado, "COMPLETADA_AJUSTE")) {
                    throw IllegalStateException("Transición prohibida: de '${pedido.estado}' a 'COMPLETADA_AJUSTE'.")
                }
                val punteroRef = FarmadonPaths.ordenViva(firestore, farmaciaId, sucursalId, pedido.proveedorId, pedido.proveedorNombre)
                val punteroSnap = tx.get(punteroRef)

                val notasAnteriores = snap.getString("notas") ?: ""
                val notasNuevas = if (notasAnteriores.isNotBlank()) "$notasAnteriores | Ajuste: $motivo" else motivo
                tx.update(
                    docRef,
                    mapOf(
                        "estado" to "COMPLETADA_AJUSTE",
                        "fechaRecepcion" to ahoraLegible,
                        "notas" to notasNuevas,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                val punteroPedidoId = if (punteroSnap.exists()) punteroSnap.getString("pedidoId") ?: "" else ""
                if (debeLiberarPuntero(punteroPedidoId, pedidoId, "COMPLETADA_AJUSTE")) {
                    tx.delete(punteroRef)
                }
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error cerrando orden con ajuste $pedidoId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Descarta quirúrgicamente un producto de un pedido enviado (por ejemplo si el proveedor quebró stock).
     * Transaccional: dos descartes simultáneos se aplican ambos sin perderse.
     *
     * Tres desenlaces honestos (el que llama los comunica tal cual):
     * - LINEA_RETIRADA: nada se había recibido de ese producto y se quita entero.
     * - FALTANTE_DESCARTADO: lo recibido se conserva y solo se entierra el resto.
     * - ORDEN_CANCELADA: era lo único que quedaba y nada se había recibido.
     */
    suspend fun descartarProductoDePedido(
        pedidoId: String,
        productoId: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<ResultadoDescarteProducto> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            obtenerFarmaciaYSucursal()
                ?: return Result.failure(IllegalStateException("Sin sesión activa."))
        }
        val (farmaciaId, sucursalId) = ids

        return try {
            val docRef = FarmadonPaths.pedidosCompra(firestore, farmaciaId, sucursalId).document(pedidoId)

            // El desenlace lo devuelve la transacción: siempre es del intento que
            // confirmó, jamás de uno abortado por carrera.
            val desenlace = firestore.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("La orden no existe.")
                val estado = snap.getString("estado") ?: ""
                if (estado !in listOf("ENVIADO", "ENTREGA_PARCIAL")) {
                    throw IllegalStateException("No se puede descartar productos de una orden en estado $estado.")
                }
                val pedido = mapearPedido(snap) ?: throw IllegalStateException("Pedido no encontrado.")
                val punteroRef = FarmadonPaths.ordenViva(firestore, farmaciaId, sucursalId, pedido.proveedorId, pedido.proveedorNombre)
                val punteroSnap = tx.get(punteroRef)

                val lineaPrevia = pedido.items.firstOrNull { it.productoId == productoId }
                    ?: throw IllegalStateException("El producto no pertenece a esta orden.")
                // Segundo toque sobre lo ya enterrado: verdad, no "no pertenece".
                if (lineaPrevia.cantidad == lineaPrevia.cantidadRecibida) {
                    throw IllegalStateException("El faltante de '${lineaPrevia.productoNombre.trim()}' ya fue descartado antes.")
                }
                val faltanteDescartado = (lineaPrevia.cantidad - lineaPrevia.cantidadRecibida).coerceAtLeast(0)
                val esRetiroTotal = lineaPrevia.cantidadRecibida == 0

                // Nada recibido de esta línea: se quita entera (no queda rastro en
                // items; la bitácora guarda qué se quitó). Lo recibido se conserva
                // y solo se entierra el resto.
                val itemsActualizados = pedido.items.mapNotNull { item ->
                    if (item.productoId == productoId) {
                        if (item.cantidadRecibida == 0) null
                        else item.copy(cantidad = item.cantidadRecibida)
                    } else item
                }

                if (itemsActualizados == pedido.items) {
                    throw IllegalStateException("El producto no pertenece a esta orden.")
                }

                // N4: la misma vara que cancelar/cerrar — solo las entregas FÍSICAS cuentan.
                val entregasFisicasPrevias = pedido.recepcionesFisicas.size
                // Estado honesto: virgen sigue virgen (no finge parcial), sin nada
                // queda cancelada (no ajustada), lo demás sigue su regla.
                val nuevoEstado = when {
                    itemsActualizados.isEmpty() && entregasFisicasPrevias == 0 -> "CANCELADO"
                    itemsActualizados.all { it.cantidadRecibida >= it.cantidad } -> "COMPLETADA_AJUSTE"
                    entregasFisicasPrevias > 0 -> "ENTREGA_PARCIAL"
                    else -> estado
                }
                if (nuevoEstado != estado && !MaquinaEstadosPedido.puedeTransicionar(estado, nuevoEstado)) {
                    throw IllegalStateException("Transición prohibida: de '$estado' a '$nuevoEstado'.")
                }

                val itemsMap = itemsActualizados.map { item ->
                    mapOf(
                        "productoId" to item.productoId,
                        "productoNombre" to item.productoNombre,
                        "presentacion" to item.presentacion,
                        "categoria" to item.categoria,
                        "codigo" to item.codigo,
                        "precioCompra" to item.precioCompra,
                        "cantidad" to item.cantidad,
                        "cantidadRecibida" to item.cantidadRecibida,
                        "totalCostoRecibido" to item.totalCostoRecibido
                    )
                }

                val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                val ahoraMs = HoraServidor.ahoraMs()
                val totalInval = Math.round(itemsActualizados.sumOf { it.subtotal } * 100.0) / 100.0
                // El descarte también firma: qué línea murió, cuánto faltante se entierra y quién lo decidió.
                @Suppress("UNCHECKED_CAST")
                val bitacoraActual = (snap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                val desenlaceTx = when {
                    nuevoEstado == "CANCELADO" -> ResultadoDescarteProducto.ORDEN_CANCELADA
                    esRetiroTotal -> ResultadoDescarteProducto.LINEA_RETIRADA
                    else -> ResultadoDescarteProducto.FALTANTE_DESCARTADO
                }
                val detalleBitacora = when (desenlaceTx) {
                    ResultadoDescarteProducto.ORDEN_CANCELADA ->
                        "Producto retirado (nada se había recibido): ${lineaPrevia.productoNombre.trim()} — solicitado ${lineaPrevia.cantidad}. La orden quedó sin nada que pedir y se canceló."
                    ResultadoDescarteProducto.LINEA_RETIRADA ->
                        "Producto retirado de la orden (nada se había recibido): ${lineaPrevia.productoNombre.trim()} — solicitado ${lineaPrevia.cantidad}."
                    ResultadoDescarteProducto.FALTANTE_DESCARTADO ->
                        "Faltante descartado (no vendrá): ${lineaPrevia.productoNombre.trim()} — solicitado ${lineaPrevia.cantidad} → ${lineaPrevia.cantidadRecibida}, recibido ${lineaPrevia.cantidadRecibida} ($faltanteDescartado und. enterradas)."
                }
                val nuevaEntrada = mapOf(
                    "tipo" to "EDICION",
                    "usuario" to SessionManager.nombreUsuario.ifBlank { "Administración" },
                    "fecha" to sdf.format(Date(ahoraMs)),
                    "fechaMs" to ahoraMs,
                    "detalle" to detalleBitacora
                )
                val updates = mutableMapOf<String, Any>(
                    "items" to itemsMap,
                    "estado" to nuevoEstado,
                    "totalProductos" to itemsActualizados.size,
                    "totalUnidades" to itemsActualizados.sumOf { it.cantidad },
                    "totalInversion" to totalInval,
                    "bitacora" to bitacoraActual + nuevaEntrada,
                    "actualizadoEl" to FieldValue.serverTimestamp()
                )
                if (nuevoEstado == "COMPLETADA_AJUSTE") {
                    updates["fechaRecepcion"] = sdf.format(Date(HoraServidor.ahoraMs()))
                }
                tx.update(docRef, updates)

                val punteroPedidoId = if (punteroSnap.exists()) punteroSnap.getString("pedidoId") ?: "" else ""
                if (debeLiberarPuntero(punteroPedidoId, pedidoId, nuevoEstado)) {
                    tx.delete(punteroRef)
                }

                desenlaceTx
            }.await()

            Result.success(desenlace)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error descartando producto $productoId de pedido $pedidoId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Cancela una orden que aún espera entrega. Transaccional: si otro usuario
     * ya recibió mercadería o cerró la orden, se rechaza con la verdad real.
     */
    /**
     * Índice de lotes EXISTENTES para los productos de una orden (lectura puntual al abrir
     * la recepción). Llave = número de lote en mayúsculas. Retorna Result:
     * el flujo de recepción continúa normal pero informa con veracidad si la lectura falló.
     */
    suspend fun cargarIndiceLotesDeProductos(productoIds: List<String>): Result<Map<String, List<LoteExistenteVista>>> {
        val ids = obtenerFarmaciaYSucursal() ?: return Result.failure(IllegalStateException("No hay sesión activa de farmacia y sucursal"))
        val (farmaciaId, sucursalId) = ids
        val indice = mutableMapOf<String, MutableList<LoteExistenteVista>>()
        return try {
            for (productoId in productoIds.distinct().filter { it.isNotBlank() }) {
                val snap = FarmadonPaths.sucursal(firestore, farmaciaId, sucursalId)
                    .collection("inventario").document(productoId).get().await()
                @Suppress("UNCHECKED_CAST")
                val lotesRaw = snap.get("lotes") as? Map<String, Any> ?: continue
                lotesRaw.forEach { (_, data) ->
                    val m = data as? Map<*, *> ?: return@forEach
                    val numero = (m["numero"] as? String)?.trim()?.uppercase() ?: ""
                    if (numero.isBlank()) return@forEach
                    val disp = (m["cantidad"] as? Number)?.toDouble() ?: 0.0
                    val bloq = (m["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                    val vista = LoteExistenteVista(
                        productoId = productoId,
                        productoNombre = snap.getString("nombre") ?: "",
                        numero = numero,
                        cantidad = disp + bloq,
                        vencimiento = (m["vencimiento"] as? String) ?: ""
                    )
                    indice.getOrPut(numero) { mutableListOf() }.add(vista)
                }
            }
            Result.success(indice)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error cargando índice de lotes: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun cancelarPedido(
        pedidoId: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        usuarioNombre: String = ""
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            obtenerFarmaciaYSucursal()
                ?: return Result.failure(IllegalStateException("Sin sesión activa."))
        }
        val (farmaciaId, sucursalId) = ids

        return try {
            val docRef = FarmadonPaths.pedidosCompra(firestore, farmaciaId, sucursalId).document(pedidoId)

            firestore.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("La orden no existe.")
                val pedido = mapearPedido(snap) ?: throw IllegalStateException("No se pudo leer la orden.")
                // C6: la misma verdad que la UI y el test (AnulacionHonestaRecalculoTest):
                // solo las entregas FÍSICAS cuentan. Un acta de anulación no impide cancelar.
                if (!MaquinaEstadosPedido.puedeCancelar(pedido.estado, pedido.totalEntregasFisicas)) {
                    throw IllegalStateException("No se puede cancelar una orden en estado ${pedido.estado} o que ya tiene entregas parciales.")
                }
                if (!MaquinaEstadosPedido.puedeTransicionar(pedido.estado, "CANCELADO")) {
                    throw IllegalStateException("Transición prohibida: de '${pedido.estado}' a 'CANCELADO'.")
                }
                val punteroRef = FarmadonPaths.ordenViva(firestore, farmaciaId, sucursalId, pedido.proveedorId, pedido.proveedorNombre)
                val punteroSnap = tx.get(punteroRef)

                // Firma de cancelación con hora de servidor (mismo patrón que creación/edición):
                // HoraServidor lleva el offset medido contra Firestore, jamás reloj local puro.
                // R10: dentro de la lista no va serverTimestamp, solo fechaMs + texto legible.
                val ahoraMs = HoraServidor.ahoraMs()
                val fechaLegible = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(ahoraMs))
                @Suppress("UNCHECKED_CAST")
                val bitacoraActual = (snap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                val nuevaEntrada = mapOf(
                    "tipo" to "CANCELACION",
                    "usuario" to usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } },
                    "fecha" to fechaLegible,
                    "fechaMs" to ahoraMs,
                    "detalle" to "Orden cancelada. No ingresó mercadería."
                )
                tx.set(
                    docRef,
                    mapOf(
                        "estado" to "CANCELADO",
                        "bitacora" to bitacoraActual + nuevaEntrada,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                )

                val punteroPedidoId = if (punteroSnap.exists()) punteroSnap.getString("pedidoId") ?: "" else ""
                if (debeLiberarPuntero(punteroPedidoId, pedidoId, "CANCELADO")) {
                    tx.delete(punteroRef)
                }
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error cancelando pedido $pedidoId: ${e.message}", e)
            Result.failure(e)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun mapearPedido(doc: com.google.firebase.firestore.DocumentSnapshot): PedidoCompra? {
        return try {
            val itemsRaw = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
            val items = itemsRaw.map { m ->
                ItemPedidoCompra(
                    productoId = m["productoId"] as? String ?: "",
                    productoNombre = m["productoNombre"] as? String ?: "",
                    presentacion = m["presentacion"] as? String ?: "Und",
                    categoria = m["categoria"] as? String ?: "",
                    codigo = m["codigo"] as? String ?: "",
                    precioCompra = (m["precioCompra"] as? Number)?.toDouble() ?: 0.0,
                    cantidad = (m["cantidad"] as? Number)?.toInt() ?: 0,
                    cantidadRecibida = (m["cantidadRecibida"] as? Number)?.toInt() ?: 0,
                    totalCostoRecibido = (m["totalCostoRecibido"] as? Number)?.toDouble() ?: 0.0
                )
            }

            val recepcionesRaw = doc.get("recepciones") as? List<Map<String, Any>> ?: emptyList()
            val recepciones = recepcionesRaw.map { r ->
                val rItemsRaw = r["items"] as? List<Map<String, Any>> ?: emptyList()
                val rItems = rItemsRaw.map { ri ->
                    ItemRecepcionEntrega(
                        productoId = ri["productoId"] as? String ?: "",
                        productoNombre = ri["productoNombre"] as? String ?: "",
                        presentacion = ri["presentacion"] as? String ?: "Und",
                        loteNumero = ri["loteNumero"] as? String ?: "",
                        vencimiento = ri["vencimiento"] as? String ?: "",
                        cantidadComprada = (ri["cantidadComprada"] as? Number)?.toInt() ?: 0,
                        bonificacionGratis = (ri["bonificacionGratis"] as? Number)?.toInt() ?: 0,
                        cantidadTotal = (ri["cantidadTotal"] as? Number)?.toInt() ?: 0,
                        costoUnitarioReal = (ri["costoUnitarioReal"] as? Number)?.toDouble() ?: 0.0,
                        costoTotalReal = (ri["costoTotalReal"] as? Number)?.toDouble() ?: 0.0,
                        // A6: sin leer estos campos, una recepción recargada perdía
                        // si la fila era adicional y el factor de presentación.
                        esAdicional = ri["esAdicional"] as? Boolean ?: false,
                        factorContenido = (ri["factorContenido"] as? Number)?.toDouble() ?: 1.0
                    )
                }

                RecepcionEntrega(
                    id = r["id"] as? String ?: "",
                    fechaLegible = r["fechaLegible"] as? String ?: "",
                    fechaMs = (r["fechaMs"] as? Number)?.toLong() ?: 0L,
                    usuarioNombre = r["usuarioNombre"] as? String ?: "",
                    usuarioEmail = r["usuarioEmail"] as? String ?: "",
                    numeroFactura = r["numeroFactura"] as? String ?: "",
                    fechaEmisionPapel = r["fechaEmisionPapel"] as? String ?: "",
                    condicionPago = r["condicionPago"] as? String ?: "Contado",
                    fechaVencimientoPago = r["fechaVencimientoPago"] as? String ?: "",
                    montoFactura = (r["montoFactura"] as? Number)?.toDouble() ?: 0.0,
                    montoPagado = (r["montoPagado"] as? Number)?.toDouble() ?: 0.0,
                    items = rItems,
                    notas = r["notas"] as? String ?: "",
                    cierreConAjuste = r["cierreConAjuste"] as? Boolean ?: false,
                    tipo = r["tipo"] as? String ?: "RECEPCION",
                    motivo = r["motivo"] as? String ?: "",
                    conDevolucion = r["conDevolucion"] as? Boolean ?: false,
                    unidadesDevueltas = (r["unidadesDevueltas"] as? Number)?.toInt() ?: 0
                )
            }

            val bitacoraRaw = doc.get("bitacora") as? List<Map<String, Any>> ?: emptyList()
            val bitacora = bitacoraRaw.map { b ->
                EntradaBitacoraPedido(
                    tipo = b["tipo"] as? String ?: "",
                    usuario = b["usuario"] as? String ?: "",
                    fecha = b["fecha"] as? String ?: "",
                    fechaMs = (b["fechaMs"] as? Number)?.toLong() ?: 0L,
                    detalle = b["detalle"] as? String ?: ""
                )
            }

            PedidoCompra(
                id = doc.getString("id") ?: doc.id,
                numeroOrden = doc.getString("numeroOrden") ?: "",
                farmaciaId = doc.getString("farmaciaId") ?: "",
                sucursalId = doc.getString("sucursalId") ?: "",
                proveedorId = doc.getString("proveedorId") ?: "",
                proveedorNombre = doc.getString("proveedorNombre") ?: "",
                proveedorRuc = doc.getString("proveedorRuc") ?: "",
                proveedorTelefono = doc.getString("proveedorTelefono") ?: "",
                items = items,
                recepciones = recepciones,
                totalProductos = doc.getLong("totalProductos")?.toInt() ?: items.size,
                totalUnidades = doc.getLong("totalUnidades")?.toInt() ?: items.sumOf { it.cantidad },
                // F1: el Total es SIEMPRE la suma de las líneas. El campo guardado
                // solo es un caché viejo; si no cuadra con las filas, mandan las filas.
                totalInversion = items.sumOf { it.subtotal },
                montoFacturadoReal = doc.getDouble("montoFacturadoReal") ?: 0.0,
                estado = run {
                    val rawEstado = doc.getString("estado").orEmpty().trim()
                    val st = EstadoPedidoCompra.desdeString(rawEstado)
                    if (st == EstadoPedidoCompra.DESCONOCIDO) "DESCONOCIDO" else st.id
                },
                fechaEmision = doc.getString("fechaEmision") ?: "",
                fechaEmisionMs = doc.getLong("fechaEmisionMs") ?: 0L,
                fechaRecepcion = doc.getString("fechaRecepcion") ?: "",
                notas = doc.getString("notas") ?: "",
                usuarioEmisor = doc.getString("usuarioEmisor") ?: "",
                bitacora = bitacora,
                ticketsConsolidacion = (doc.get("ticketsConsolidacion") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error crítico mapeando documento de pedido ${doc.id} en Firestore: ${e.message}", e)
            null
        }
    }
}
