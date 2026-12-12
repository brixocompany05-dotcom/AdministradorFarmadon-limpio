package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PedidoRitmo
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/**
 * Lee los pedidos reales de un proveedor para medir su ritmo de reposición.
 *
 * No escribe nada: solo toma `fechaEmisionMs` y la primera recepción física.
 * Si el pedido no tiene recepción, no cuenta para el tiempo de reposición.
 *
 * @param db Firestore inyectable para pruebas.
 */
class ProveedorRitmoRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /**
     * Carga los pedidos históricos del proveedor.
     *
     * Pide los pedidos MÁS RECIENTES del proveedor por `fechaEmisionMs`.
     *
     * Ese orden necesita un índice compuesto (`proveedorId` + fecha) que está
     * declarado en `firestore.indexes.json`. Mientras el índice termina de
     * desplegarse, se usa una muestra sin orden: la tarjeta sigue funcionando
     * y jamás se cae por una migración pendiente.
     *
     * @param farmaciaId Farmacia activa.
     * @param sucursalId Sucursal activa.
     * @param proveedorId Proveedor real del producto o de su lote.
     * @param limite Tope de pedidos a revisar.
     * @param soloServidor true en procesos automáticos: no confunde una caché
     *   vacía con "sin pedidos" (si no hay red, el llamador reintenta).
     * @return Pedidos con emisión y primera recepción; vacío si no hay datos.
     */
    suspend fun cargarPedidos(
        farmaciaId: String,
        sucursalId: String,
        proveedorId: String,
        limite: Long = 50,
        soloServidor: Boolean = false
    ): List<PedidoRitmo> {
        val id = proveedorId.trim()
        if (farmaciaId.isBlank() || sucursalId.isBlank() || id.isBlank()) return emptyList()

        val coleccion = FarmadonPaths.pedidosHistorial(db, farmaciaId, sucursalId)
        val tope = limite.coerceIn(1, 100)
        val consulta = coleccion
            .whereEqualTo("proveedorId", id)
            .orderBy("fechaEmisionMs", Query.Direction.DESCENDING)
            .limit(tope)
        val snapshot = try {
            if (soloServidor) consulta.get(Source.SERVER).await() else consulta.get().await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.FAILED_PRECONDITION) throw e
            android.util.Log.w(
                "ProveedorRitmo",
                "Índice compuesto pendiente; se usa una muestra sin orden: ${e.message}"
            )
            val respaldo = coleccion.whereEqualTo("proveedorId", id).limit(tope)
            if (soloServidor) respaldo.get(Source.SERVER).await() else respaldo.get().await()
        }

        return snapshot.documents.mapNotNull { doc ->
            val estado = doc.getString("estado").orEmpty().uppercase()
            if (estado == "CANCELADO" || estado == "ANULADO") return@mapNotNull null
            val emisionMs = (doc.get("fechaEmisionMs") as? Number)?.toLong() ?: 0L
            if (emisionMs <= 0L) return@mapNotNull null

            val recepciones = doc.get("recepciones") as? List<*> ?: return@mapNotNull null
            val primeraRecepcionMs = recepciones
                .mapNotNull { it as? Map<*, *> }
                .filter { recepcion ->
                    val tipo = (recepcion["tipo"] as? String).orEmpty().uppercase()
                    !tipo.startsWith("ANULACION") &&
                        !tipo.startsWith("DEVOLUCION") &&
                        !tipo.startsWith("NOTA_CREDITO")
                }
                .mapNotNull { recepcion -> (recepcion["fechaMs"] as? Number)?.toLong() }
                .filter { it > 0L }
                .minOrNull()
                ?: return@mapNotNull null

            PedidoRitmo(
                emisionMs = emisionMs,
                primeraRecepcionMs = primeraRecepcionMs
            )
        }.sortedBy { it.emisionMs }
    }
}
