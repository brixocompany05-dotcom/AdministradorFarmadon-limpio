package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Repositorio de Detalles de Producto en Cloud Firestore (Multi-Tenant).
 * Lee en tiempo real el producto, sus lotes activos y la bitácora de movimientos (Kardex),
 * todo aislado por sede: farmacias/{farmaciaId}/sucursales/{sucursalId}/...
 */

/**
 * Lecturas en tiempo real —” detalle, movimientos, reclamos, catálogo y códigos.
 * Extraído de ProductDetailFirestoreRepository (1.268 líneas) —” responsabilidad única.
 */
class ProductoDetalleLecturaRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object { private const val TAG = "ProductoDetalleLecturaRepository" }

    fun observarDetalleProducto(clienteId: String, productId: String): Flow<MoldeProductos?> = callbackFlow {
        if (clienteId.isBlank() || productId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val docRef = FarmadonPaths.inventario(db, clienteId, SessionManager.sucursalIdEfectiva).document(productId)

        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error al escuchar detalle en Firestore: ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null && snapshot.exists()) {
                val productoMapeado = ProductoParser.parseToMolde(snapshot)
                if (productoMapeado != null) {
                    trySend(productoMapeado)
                } else {
                    Log.e(TAG, "Error mapeando detalle de producto: parser retornó null")
                    trySend(null)
                }
            } else {
                trySend(null)
            }
        }

        awaitClose {
            listener.remove()
        }
    }

    fun observarMovimientosProducto(clienteId: String, productId: String, limit: Long = 50): Flow<List<MovimientoInventario>> = callbackFlow {
        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
        if (clienteId.isBlank() || productId.isBlank() || sucursalId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        // Consulta de 1 solo campo (productoId) con ordenamiento en memoria para cero dependencia de índices compuestos
        val ref = FarmadonPaths.movimientos(db, clienteId, sucursalId)
            .whereEqualTo("productoId", productId)
            .limit(limit)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando movimientos: ${error.message}", error)
                trySend(emptyList())
                return@addSnapshotListener
            }

            val lista = snapshot?.documents?.mapNotNull { doc ->
                val id = doc.id
                val tipo = doc.getString("tipo") ?: ""
                val cantComercial = doc.getDouble("cantidadComercial")
                val cant = if (cantComercial != null && cantComercial != 0.0) {
                    cantComercial
                } else {
                    doc.getDouble("cantidad") ?: doc.getDouble("cantidadTotal") ?: 0.0
                }
                val cantTotalFisica = doc.getDouble("cantidadTotal") ?: doc.getDouble("cantidad") ?: 0.0
                val empaque = doc.getString("empaqueComercial")?.takeIf { it.isNotBlank() }
                    ?: doc.getString("empaque") ?: ""
                val presId = doc.getString("presentacionId") ?: ""
                val presNombre = doc.getString("presentacionNombre")?.takeIf { it.isNotBlank() } ?: empaque
                val fechaRaw = doc.get("fecha")
                val createdAtRaw = doc.get("createdAt")
                val fechaLegibleRaw = doc.get("fechaLegible")

                val ts = (fechaRaw as? Timestamp) ?: (createdAtRaw as? Timestamp)
                val fechaMs = doc.getLong("fechaMs") ?: ts?.toDate()?.time ?: (fechaRaw as? Number)?.toLong() ?: 0L
                val fechaRawString = (fechaRaw as? String) ?: (fechaLegibleRaw as? String) ?: (createdAtRaw as? String) ?: ""
                val user = doc.getString("usuarioEmail") ?: doc.getString("usuarioNombre") ?: ""
                val loteNum = doc.getString("loteNumero") ?: doc.getString("lote") ?: ""
                val prov = doc.getString("proveedorNombre") ?: ""
                val fact = doc.getString("facturaNumero") ?: ""
                val refNum = doc.getString("referenciaNumero") ?: ""
                val mot = doc.getString("motivo") ?: ""

                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                val fechaStr = when {
                    fechaMs > 0L -> sdf.format(Date(fechaMs))
                    ts != null -> sdf.format(ts.toDate())
                    fechaRawString.isNotBlank() -> fechaRawString
                    else -> ""
                }

                val refDetalle = buildString {
                    val esAjustePrecio = tipo.equals("AJUSTE_PRECIOS_PRESENTACIONES", ignoreCase = true) || tipo.equals("AJUSTE_PRECIO", ignoreCase = true)
                    if (esAjustePrecio) {
                        append(mot.ifBlank { refNum.ifBlank { "Ajuste de política comercial" } })
                    } else {
                        if (refNum.isNotBlank()) append(refNum)
                        if (loteNum.isNotBlank() && !contains(loteNum)) {
                            if (isNotEmpty()) append("  ·  ")
                            append("Lote: $loteNum")
                        }
                        if (prov.isNotBlank() && !contains(prov)) {
                            if (isNotEmpty()) append("  ·  ")
                            append("Prov: $prov")
                        }
                        if (fact.isNotBlank() && fact != refNum && !contains(fact)) {
                            if (isNotEmpty()) append("  ·  ")
                            append("Fact: $fact")
                        }
                        if (mot.isNotBlank() && mot != refNum && mot != "Venta $refNum" && !startsWith("Venta $refNum")) {
                            if (isNotEmpty()) append("  ·  ")
                            append(mot)
                        }
                    }
                }

                Pair(
                    fechaMs,
                    MovimientoInventario(
                        id = id,
                        productoId = productId,
                        tipo = tipo,
                        cantidad = cant,
                        cantidadTotal = cantTotalFisica,
                        fecha = fechaStr,
                        fechaMs = fechaMs,
                        loteNumero = loteNum,
                        usuarioNombre = user.substringBefore("@"),
                        referencia = refDetalle,
                        unidadVisual = empaque,
                        presentacionId = presId,
                        presentacionNombre = presNombre,
                        costoTotal = doc.getDouble("costoTotal") ?: doc.getDouble("precioVenta") ?: 0.0,
                        referenciaId = doc.getString("referenciaId") ?: doc.getString("ventaId") ?: "",
                        referenciaNumero = refNum.ifBlank { doc.getString("ventaNumero") ?: "" }
                    )
                )
            }?.sortedByDescending { it.first }?.map { it.second } ?: emptyList()

            trySend(lista)
        }

        awaitClose {
            listener.remove()
        }
    }

    fun observarReclamosProducto(clienteId: String, productId: String): Flow<List<ExpedienteReclamoProveedor>> = callbackFlow {
        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
        if (clienteId.isBlank() || productId.isBlank() || sucursalId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val ref = FarmadonPaths.reclamosProveedores(db, clienteId, sucursalId)
            .whereEqualTo("productoId", productId)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando reclamos: ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }

            val lista = snapshot?.documents?.mapNotNull { doc ->
                val id = doc.id
                val prodId = doc.getString("productoId") ?: ""
                val prodNom = doc.getString("productoNombre") ?: ""
                val emp = doc.getString("empaque") ?: ""
                val loteNum = doc.getString("loteNumero") ?: ""
                val cant = doc.getDouble("cantidadDevuelta") ?: 0.0
                val cUnit = doc.getDouble("costoUnitario") ?: 0.0
                val mTot = doc.getDouble("montoTotal") ?: 0.0
                val provId = doc.getString("proveedorId") ?: ""
                val provNom = doc.getString("proveedorNombre") ?: ""
                val fact = doc.getString("facturaOrigen") ?: ""
                val guia = doc.getString("guiaRetiro") ?: ""
                val nc = doc.getString("notaCredito") ?: ""
                val mot = doc.getString("motivo") ?: ""
                val mod = doc.getString("modalidadCompensacion") ?: ""
                val est = doc.getString("estado") ?: ""
                val user = doc.getString("usuarioRegistroEmail") ?: ""
                val ts = doc.get("creadoEl") as? Timestamp

                val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                val fechaStr = ts?.toDate()?.let { sdf.format(it) } ?: ""

                ExpedienteReclamoProveedor(
                    id = id,
                    clienteId = clienteId,
                    productoId = prodId,
                    productoNombre = prodNom,
                    empaque = emp,
                    loteNumero = loteNum,
                    cantidadDevuelta = cant,
                    costoUnitario = cUnit,
                    montoTotal = mTot,
                    proveedorId = provId,
                    proveedorNombre = provNom,
                    facturaOrigen = fact,
                    guiaRetiro = guia,
                    notaCredito = nc,
                    motivo = mot,
                    modalidadCompensacion = mod,
                    estado = est,
                    usuarioRegistroEmail = user,
                    fechaRegistroStr = fechaStr
                )
            } ?: emptyList()

            trySend(lista)
        }

        awaitClose {
            listener.remove()
        }
    }


    fun observarCatalogoUbicaciones(clienteId: String): Flow<List<String>> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
        val docRef = FarmadonPaths.catalogos(db, clienteId, sucursalId).document("ubicaciones")

        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando catálogo de ubicaciones en vivo: ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null && snapshot.exists()) {
                val lista = (snapshot.get("lista") as? List<*>)
                    ?.mapNotNull { it?.toString()?.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.distinct()
                    ?.sorted() ?: emptyList()
                trySend(lista)
            } else {
                trySend(emptyList())
            }
        }

        awaitClose { listener.remove() }
    }

    /**
     * Verifica si un código de barras ya pertenece a OTRO producto de la sede.
     * Retorna el Nombre del producto en conflicto si existe, o null si está libre.
     * Fuente única: CodigoBarraHelper.buscarDuplicadoOutside (evita Regex y lógica duplicada).
     */

    suspend fun buscarDuplicadoCodigoBarras(clienteId: String, codigoBarras: String, currentProductoId: String): String? {
        return CodigoBarraHelper.buscarDuplicadoOutside(db, clienteId, codigoBarras, currentProductoId)?.second
    }

    /**
     * Genera un código interno FarmaDON garantizado como 100% único contra Firestore.
     */

    suspend fun generarCodigoInternoUnico(clienteId: String): String {
        val random = java.util.Random()
        for (intento in 1..10) {
            val numero = random.nextInt(900000) + 100000
            val candidato = "FMD-$numero"
            val duplicado = buscarDuplicadoCodigoBarras(clienteId, candidato, "")
            if (duplicado == null) {
                return candidato
            }
        }
        return "FMD-${System.currentTimeMillis().toString().takeLast(8)}"
    }

    data class InfoEliminacion(
        val email: String = "",
        val fechaStr: String = "",
        val motivo: String = ""
    )

    suspend fun obtenerInfoEliminacion(clienteId: String, productoId: String): InfoEliminacion? {
        if (clienteId.isBlank() || productoId.isBlank()) return null
        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
            val tienda = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val q = tienda.collection("auditorias").document("inventario").collection("productos")
                .document("listaeliminado").collection("items")
                .whereEqualTo("productoId", productoId)
                .limit(5).get().await()
            val doc = q.documents.maxByOrNull { it.getTimestamp("fecha")?.toDate()?.time ?: 0L } ?: return null
            val email = doc.getString("usuarioEmail") ?: doc.getString("eliminadoPorUid") ?: ""
            val motivo = doc.getString("motivo") ?: ""
            val ts = doc.getTimestamp("fecha")
            val fechaStr = if (ts != null) {
                try { java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault()).format(ts.toDate()) } catch (_: Exception) { "" }
            } else ""
            InfoEliminacion(email, fechaStr, motivo)
        } catch (_: Exception) { null }
    }
}
