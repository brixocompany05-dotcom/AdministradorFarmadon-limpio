package com.app.administradorfarmadon.inventario.traslados.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.RetiroLoteContrato
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.app.administradorfarmadon.inventario.compartido.modelo.RetiroLote
import com.app.administradorfarmadon.inventario.traslados.modelo.EstadoTraslado
import com.app.administradorfarmadon.inventario.traslados.modelo.ItemTraslado
import com.app.administradorfarmadon.inventario.traslados.modelo.TrasladoSucursal
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

/**
 * Repositorio canónico de traslados de mercadería entre sucursales (R1, R9, R25).
 *
 * Todas las operaciones que mueven stock, lotes y kardex corren dentro de una
 * única transacción atómica en Firestore con idempotencia por [trasladoId].
 */
class TrasladosRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    /**
     * Escucha en tiempo real los últimos 60 traslados de la farmacia y devuelve
     * solo los que involucran a [sucursalId] como origen o destino.
     */
    fun observarTrasladosSucursal(
        farmaciaId: String,
        sucursalId: String
    ): Flow<List<TrasladoSucursal>> = callbackFlow {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener = FarmadonPaths.traslados(db, farmaciaId)
            .orderBy("creadoEnMs", Query.Direction.DESCENDING)
            .limit(150)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    cerrarPorErrorEscucha(err)
                    return@addSnapshotListener
                }
                val lista = snap?.documents.orEmpty()
                    .mapNotNull { parsearTraslado(it) }
                    .filter { it.sucursalOrigenId == sucursalId || it.sucursalDestinoId == sucursalId }
                trySend(lista)
            }

        awaitClose { listener.remove() }
    }

    /**
     * Envía un traslado desde [sucursalOrigenId] hacia [sucursalDestinoId].
     *
     * Descuenta atómicamente los lotes elegidos en la sede origen, registra la
     * salida en el Kardex y crea el documento Padre en estado `EN_TRANSITO`.
     */
    suspend fun enviarTraslado(
        trasladoId: String,
        farmaciaId: String,
        sucursalOrigenId: String,
        sucursalOrigenNombre: String,
        sucursalDestinoId: String,
        sucursalDestinoNombre: String,
        items: List<ItemTraslado>,
        nota: String,
        usuarioNombre: String
    ): Result<Unit> = runCatching {
        require(farmaciaId.isNotBlank()) { "Falta el identificador de la farmacia." }
        require(sucursalOrigenId.isNotBlank() && sucursalDestinoId.isNotBlank()) {
            "Selecciona la sede origen y destino."
        }
        require(sucursalOrigenId != sucursalDestinoId) {
            "La sede destino debe ser distinta a la sede actual."
        }
        require(items.isNotEmpty()) { "Agrega al menos un producto para trasladar." }
        require(items.size <= 200) { "Máximo 200 líneas por traslado para proteger el envío. Divide en 2 traslados." }

        val trasladoRef = FarmadonPaths.traslados(db, farmaciaId).document(trasladoId)
        val invOrigen = FarmadonPaths.inventario(db, farmaciaId, sucursalOrigenId)
        val movOrigen = FarmadonPaths.movimientos(db, farmaciaId, sucursalOrigenId)

        db.runTransaction { tx ->
            // 1. Idempotencia: si este traslado ya se envió, no descontar dos veces.
            val trasladoExistente = tx.get(trasladoRef)
            if (trasladoExistente.exists()) return@runTransaction

            // 2. Leer todos los productos únicos involucrados ANTES de escribir.
            val refsUnicas = items.map { it.productoIdOrigen }.distinct()
                .associateWith { prodId -> invOrigen.document(prodId) }
            val snapsPorProd = refsUnicas.mapValues { (_, ref) -> tx.get(ref) }

            val lotesPorProducto = mutableMapOf<String, MutableMap<Any?, Any?>>()
            val stockInicialPorProd = mutableMapOf<String, Double>()
            val empaquePorProd = mutableMapOf<String, String>()
            val maestroPorProd = mutableMapOf<String, String>()

            refsUnicas.keys.forEach { prodId ->
                val snap = snapsPorProd[prodId]
                    ?: throw IllegalStateException("No se encontró el producto en el inventario origen.")
                if (!snap.exists()) {
                    throw IllegalStateException("Uno de los productos ya no existe en esta sede.")
                }
                val lotes = (snap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf()
                lotesPorProducto[prodId] = lotes
                stockInicialPorProd[prodId] = snap.getDouble("stockTotal")
                    ?: snap.getDouble("stock")
                    ?: 0.0
                empaquePorProd[prodId] = (snap.getString("empaque") ?: "").trim()
                maestroPorProd[prodId] = (snap.getString("productoMaestroId") ?: "").trim()
            }

            // 3. Descontar cada ítem de su lote y preparar movimientos de salida.
            val movimientosSalida = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            var stockCorridoPorProd = stockInicialPorProd.toMutableMap()

            items.forEachIndexed { idx, item ->
                require(item.cantidad > 0.0) { "La cantidad de ${item.nombreProducto} debe ser mayor a cero." }
                val lotes = lotesPorProducto[item.productoIdOrigen]!!
                val resuelto = FechaVencimientoHelper.resolverLote(lotes, item.loteNumero)
                    ?: throw IllegalStateException(
                        "El lote ${item.loteNumero} de ${item.nombreProducto} ya no está disponible."
                    )
                val claveLote = resuelto.first
                val loteData = resuelto.second.toMutableMap()
                if (RetiroLoteContrato.estaRetirado(loteData)) {
                    throw IllegalStateException(
                        "El lote ${item.loteNumero} de ${item.nombreProducto} está retirado. No se puede trasladar."
                    )
                }
                val maestroItem = item.productoMaestroId.ifBlank {
                    maestroPorProd[item.productoIdOrigen].orEmpty()
                }.ifBlank { item.productoIdOrigen }
                val vencItem = (loteData["vencimiento"] as? String).orEmpty().ifBlank { item.fechaVencimiento }
                val retiroRef = FarmadonPaths.retirosLote(db, farmaciaId)
                    .document(RetiroLoteContrato.clave(maestroItem, item.loteNumero, vencItem))
                val retiroSnap = tx.get(retiroRef)
                if (retiroSnap.exists() && retiroSnap.getString("estado") == RetiroLote.ESTADO_ACTIVO) {
                    throw IllegalStateException(
                        "El lote ${item.loteNumero} de ${item.nombreProducto} tiene un retiro sanitario activo. No se puede trasladar."
                    )
                }
                val disponible = (loteData["cantidad"] as? Number)?.toDouble() ?: 0.0
                if (disponible + 0.0001 < item.cantidad) {
                    throw IllegalStateException(
                        "Stock insuficiente en ${item.nombreProducto} (lote ${item.loteNumero}: disponible $disponible)."
                    )
                }

                val restante = (disponible - item.cantidad).coerceAtLeast(0.0)
                val bloqueada = (loteData["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                if (restante <= 0.0001 && bloqueada <= 0.0001) {
                    lotes.remove(claveLote)
                } else {
                    loteData["cantidad"] = restante
                    lotes[claveLote] = loteData
                }

                val stockAnt = stockCorridoPorProd[item.productoIdOrigen] ?: 0.0
                val stockNuevo = (stockAnt - item.cantidad).coerceAtLeast(0.0)
                stockCorridoPorProd[item.productoIdOrigen] = stockNuevo

                val movRef = movOrigen.document("idem_traslado_sal_${trasladoId}_$idx")
                val movMap = mapOf<String, Any>(
                    "productoId" to item.productoIdOrigen,
                    "productoNombre" to item.nombreProducto,
                    "tipo" to "SALIDA_TRASLADO",
                    "cantidad" to item.cantidad,
                    "cantidadTotal" to -item.cantidad,
                    "stockAnterior" to stockAnt,
                    "stockNuevo" to stockNuevo,
                    "stockResultante" to stockNuevo,
                    "lote" to item.loteNumero,
                    "motivo" to "Traslado hacia $sucursalDestinoNombre",
                    "referenciaId" to trasladoId,
                    "empaque" to item.empaque.ifBlank { empaquePorProd[item.productoIdOrigen].orEmpty() },
                    "usuarioNombre" to usuarioNombre,
                    "fecha" to FieldValue.serverTimestamp(),
                    "fechaMs" to System.currentTimeMillis()
                )
                movimientosSalida.add(movRef to movMap)
            }

            // 4. Escribir actualizaciones en inventario origen, kardex y traslado Padre.
            lotesPorProducto.forEach { (prodId, lotesMutados) ->
                val updates = StockLotesContrato.paqueteStock(lotesMutados)
                tx.update(refsUnicas[prodId]!!, updates)
            }
            movimientosSalida.forEach { (ref, data) -> tx.set(ref, data) }

            val trasladoMap = mapOf<String, Any>(
                "id" to trasladoId,
                "farmaciaId" to farmaciaId,
                "sucursalOrigenId" to sucursalOrigenId,
                "sucursalOrigenNombre" to sucursalOrigenNombre,
                "sucursalDestinoId" to sucursalDestinoId,
                "sucursalDestinoNombre" to sucursalDestinoNombre,
                "sucursalesInvolucradas" to listOf(sucursalOrigenId, sucursalDestinoId),
                "estado" to EstadoTraslado.EN_TRANSITO.name,
                "nota" to nota.trim(),
                "creadoPor" to usuarioNombre,
                "creadoEnMs" to System.currentTimeMillis(),
                "recibidoPor" to "",
                "recibidoEnMs" to 0L,
                "items" to items.map { item ->
                    mapOf(
                        "productoIdOrigen" to item.productoIdOrigen,
                        "productoMaestroId" to item.productoMaestroId.ifBlank { maestroPorProd[item.productoIdOrigen].orEmpty() },
                        "nombreProducto" to item.nombreProducto,
                        "codigo" to item.codigo,
                        "empaque" to item.empaque,
                        "loteNumero" to item.loteNumero,
                        "fechaVencimiento" to item.fechaVencimiento,
                        "cantidad" to item.cantidad,
                        "costoUnitario" to item.costoUnitario
                    )
                }
            )
            tx.set(trasladoRef, trasladoMap)
        }.await()
    }

    /**
     * Confirma la recepción de un traslado en [sucursalDestinoId], ingresando los
     * lotes exactos al inventario destino y registrando la entrada en su Kardex.
     */
    suspend fun confirmarRecepcion(
        trasladoId: String,
        farmaciaId: String,
        sucursalDestinoId: String,
        recibidoPor: String,
        notaRecepcion: String = ""
    ): Result<Unit> = runCatching {
        val trasladoRef = FarmadonPaths.traslados(db, farmaciaId).document(trasladoId)
        val snapPre = trasladoRef.get().await()
        val traslado = parsearTraslado(snapPre)
            ?: throw IllegalStateException("No se encontró el traslado.")
        if (traslado.estado != EstadoTraslado.EN_TRANSITO) {
            throw IllegalStateException("Este traslado ya fue procesado (${traslado.estado.name}).")
        }
        if (traslado.sucursalDestinoId != sucursalDestinoId) {
            throw IllegalStateException("Este traslado corresponde a ${traslado.sucursalDestinoNombre}.")
        }

        val invDestino = FarmadonPaths.inventario(db, farmaciaId, sucursalDestinoId)
        val invOrigen = FarmadonPaths.inventario(db, farmaciaId, traslado.sucursalOrigenId)
        val movDestino = FarmadonPaths.movimientos(db, farmaciaId, sucursalDestinoId)

        // Pre-resolución de referencias de producto en la sede destino.
        val destinoRefPorItem = mutableMapOf<String, DocumentReference>()
        val origenRefPorProd = mutableMapOf<String, DocumentReference>()

        for (item in traslado.items) {
            if (destinoRefPorItem.containsKey(item.productoIdOrigen)) continue
            var encontrado: DocumentReference? = null

            if (item.productoMaestroId.isNotBlank()) {
                val qMaestro = invDestino.whereEqualTo("productoMaestroId", item.productoMaestroId).limit(1).get().await()
                if (!qMaestro.isEmpty) {
                    encontrado = qMaestro.documents.first().reference
                }
            }
            if (encontrado == null && item.codigo.isNotBlank()) {
                val qCodigo = invDestino.whereEqualTo("codigo", item.codigo).limit(1).get().await()
                if (!qCodigo.isEmpty) {
                    encontrado = qCodigo.documents.first().reference
                }
            }
            destinoRefPorItem[item.productoIdOrigen] = encontrado ?: invDestino.document()
            origenRefPorProd[item.productoIdOrigen] = invOrigen.document(item.productoIdOrigen)
        }

        db.runTransaction { tx ->
            val txTraslado = tx.get(trasladoRef)
            val estadoActual = EstadoTraslado.desdeTexto(txTraslado.getString("estado"))
            if (estadoActual != EstadoTraslado.EN_TRANSITO) {
                throw IllegalStateException("Otro usuario ya confirmó este traslado.")
            }

            // Leer todos los documentos ANTES de escribir.
            val snapsDestino = destinoRefPorItem.mapValues { (_, ref) -> tx.get(ref) }
            val snapsOrigen = origenRefPorProd.mapValues { (_, ref) -> tx.get(ref) }

            val lotesDestino = mutableMapOf<String, MutableMap<Any?, Any?>>()
            val stockCorridoDestino = mutableMapOf<String, Double>()
            val existeEnDestino = mutableMapOf<String, Boolean>()

            destinoRefPorItem.keys.forEach { prodOrigId ->
                val dSnap = snapsDestino[prodOrigId]!!
                existeEnDestino[prodOrigId] = dSnap.exists()
                val lotes = (dSnap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf()
                lotesDestino[prodOrigId] = lotes
                stockCorridoDestino[prodOrigId] = if (dSnap.exists()) {
                    dSnap.getDouble("stockTotal") ?: dSnap.getDouble("stock") ?: 0.0
                } else 0.0
            }

            val movsEntrada = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

            traslado.items.forEachIndexed { idx, item ->
                val lotes = lotesDestino[item.productoIdOrigen]!!
                val claveLote = item.loteNumero.trim().ifBlank { "SIN_LOTE" }
                val existente = FechaVencimientoHelper.resolverLote(lotes, claveLote)
                val keyFinal = existente?.first ?: claveLote
                val loteMap = (existente?.second?.toMutableMap() ?: mutableMapOf()).apply {
                    val cantActual = (this["cantidad"] as? Number)?.toDouble() ?: 0.0
                    put("numero", claveLote)
                    put("cantidad", cantActual + item.cantidad)
                    if (item.fechaVencimiento.isNotBlank()) put("vencimiento", item.fechaVencimiento)
                    if (item.costoUnitario > 0.0) {
                        put("costoUnitario", item.costoUnitario)
                        put("costoCompra", item.costoUnitario)
                    }
                }
                lotes[keyFinal] = loteMap

                val stockAnt = stockCorridoDestino[item.productoIdOrigen] ?: 0.0
                val stockNuevo = stockAnt + item.cantidad
                stockCorridoDestino[item.productoIdOrigen] = stockNuevo

                val destRef = destinoRefPorItem[item.productoIdOrigen]!!
                val movRef = movDestino.document("idem_traslado_ent_${trasladoId}_$idx")
                val notaLimpia = notaRecepcion.trim()
                val motivoEntrada = if (notaLimpia.isNotBlank()) {
                    "Recibido desde ${traslado.sucursalOrigenNombre} · $notaLimpia"
                } else {
                    "Recibido desde ${traslado.sucursalOrigenNombre}"
                }
                movsEntrada.add(
                    movRef to mapOf(
                        "productoId" to destRef.id,
                        "productoNombre" to item.nombreProducto,
                        "tipo" to "ENTRADA_TRASLADO",
                        "cantidad" to item.cantidad,
                        "cantidadTotal" to item.cantidad,
                        "stockAnterior" to stockAnt,
                        "stockNuevo" to stockNuevo,
                        "stockResultante" to stockNuevo,
                        "lote" to claveLote,
                        "motivo" to motivoEntrada,
                        "referenciaId" to trasladoId,
                        "empaque" to item.empaque,
                        "usuarioNombre" to recibidoPor.trim(),
                        "fecha" to FieldValue.serverTimestamp(),
                        "fechaMs" to System.currentTimeMillis()
                    )
                )
            }

            // Escribir productos destino (update si existe, set clonado si es nuevo en esta sede)
            // y vincular el maestro si la ficha es nueva en esta sede.
            destinoRefPorItem.forEach { (prodOrigId, destRef) ->
                val lotesFinales = lotesDestino[prodOrigId]!!
                val paquete = StockLotesContrato.paqueteStock(lotesFinales)
                if (existeEnDestino[prodOrigId] == true) {
                    tx.update(destRef, paquete)
                } else {
                    val origData = snapsOrigen[prodOrigId]?.data?.toMutableMap() ?: mutableMapOf()
                    val maestroId = (origData["productoMaestroId"] as? String).orEmpty().trim()
                    origData.remove("lotes")
                    origData.remove("stock")
                    origData.remove("stockTotal")
                    origData.remove("lotePrioritarioId")
                    origData["id"] = destRef.id
                    origData["sucursalId"] = sucursalDestinoId
                    origData["farmaciaId"] = farmaciaId
                    origData["activo"] = true
                    origData.putAll(paquete)
                    tx.set(destRef, origData)
                    if (maestroId.isNotBlank()) {
                        val maestroRef = FarmadonPaths.productoMaestro(db, farmaciaId, maestroId)
                        tx.update(maestroRef, mapOf("sedes.$sucursalDestinoId" to destRef.id))
                    }
                }
            }

            movsEntrada.forEach { (ref, data) -> tx.set(ref, data) }

            tx.update(
                trasladoRef,
                mapOf(
                    "estado" to EstadoTraslado.RECIBIDO.name,
                    "recibidoPor" to recibidoPor.trim(),
                    "notaRecepcion" to notaRecepcion.trim(),
                    "recibidoEnMs" to System.currentTimeMillis()
                )
            )
        }.await()
    }

    /**
     * Anula un traslado que sigue `EN_TRANSITO` desde la sede origen.
     *
     * Devuelve atómicamente cada ítem a su lote original en [sucursalOrigenId],
     * registra `ENTRADA_ANULACION_TRASLADO` en su Kardex y marca el documento
     * como `ANULADO`. Si la sede destino ya lo confirmó, falla sin duplicar.
     */
    suspend fun anularTraslado(
        trasladoId: String,
        farmaciaId: String,
        sucursalOrigenId: String,
        usuarioNombre: String
    ): Result<TrasladoSucursal> = runCatching {
        val trasladoRef = FarmadonPaths.traslados(db, farmaciaId).document(trasladoId)
        val invOrigen = FarmadonPaths.inventario(db, farmaciaId, sucursalOrigenId)
        val movOrigen = FarmadonPaths.movimientos(db, farmaciaId, sucursalOrigenId)

        var trasladoAnulado: TrasladoSucursal? = null

        db.runTransaction { tx ->
            val txTraslado = tx.get(trasladoRef)
            val traslado = parsearTraslado(txTraslado)
                ?: throw IllegalStateException("No se encontró el traslado.")
            if (traslado.estado != EstadoTraslado.EN_TRANSITO) {
                throw IllegalStateException("Este traslado ya no se puede anular (${traslado.estado.name}).")
            }
            if (traslado.sucursalOrigenId != sucursalOrigenId) {
                throw IllegalStateException("Solo la sede que envió el traslado puede anularlo.")
            }

            val refsUnicas = traslado.items.map { it.productoIdOrigen }.distinct()
                .associateWith { prodId -> invOrigen.document(prodId) }
            val snapsPorProd = refsUnicas.mapValues { (_, ref) -> tx.get(ref) }

            val lotesPorProducto = mutableMapOf<String, MutableMap<Any?, Any?>>()
            val stockCorridoPorProd = mutableMapOf<String, Double>()

            refsUnicas.keys.forEach { prodId ->
                val snap = snapsPorProd[prodId]
                    ?: throw IllegalStateException("No se encontró el producto en el inventario origen.")
                if (!snap.exists()) {
                    throw IllegalStateException("Uno de los productos ya no existe en esta sede.")
                }
                lotesPorProducto[prodId] = (snap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf()
                stockCorridoPorProd[prodId] = snap.getDouble("stockTotal")
                    ?: snap.getDouble("stock")
                    ?: 0.0
            }

            val movsRetorno = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

            traslado.items.forEachIndexed { idx, item ->
                val lotes = lotesPorProducto[item.productoIdOrigen]!!
                val claveLote = item.loteNumero.trim().ifBlank { "SIN_LOTE" }
                val existente = FechaVencimientoHelper.resolverLote(lotes, claveLote)
                val keyFinal = existente?.first ?: claveLote
                val loteMap = (existente?.second?.toMutableMap() ?: mutableMapOf()).apply {
                    val cantActual = (this["cantidad"] as? Number)?.toDouble() ?: 0.0
                    put("numero", claveLote)
                    put("cantidad", cantActual + item.cantidad)
                    if (item.fechaVencimiento.isNotBlank()) put("vencimiento", item.fechaVencimiento)
                    if (item.costoUnitario > 0.0) {
                        put("costoUnitario", item.costoUnitario)
                        put("costoCompra", item.costoUnitario)
                    }
                }
                lotes[keyFinal] = loteMap

                val stockAnt = stockCorridoPorProd[item.productoIdOrigen] ?: 0.0
                val stockNuevo = stockAnt + item.cantidad
                stockCorridoPorProd[item.productoIdOrigen] = stockNuevo

                val movRef = movOrigen.document("idem_traslado_anu_${trasladoId}_$idx")
                movsRetorno.add(
                    movRef to mapOf(
                        "productoId" to item.productoIdOrigen,
                        "productoNombre" to item.nombreProducto,
                        "tipo" to "ENTRADA_ANULACION_TRASLADO",
                        "cantidad" to item.cantidad,
                        "cantidadTotal" to item.cantidad,
                        "stockAnterior" to stockAnt,
                        "stockNuevo" to stockNuevo,
                        "stockResultante" to stockNuevo,
                        "lote" to claveLote,
                        "motivo" to "Anulación de traslado hacia ${traslado.sucursalDestinoNombre}",
                        "referenciaId" to trasladoId,
                        "empaque" to item.empaque,
                        "usuarioNombre" to usuarioNombre,
                        "fecha" to FieldValue.serverTimestamp(),
                        "fechaMs" to System.currentTimeMillis()
                    )
                )
            }

            lotesPorProducto.forEach { (prodId, lotesFinales) ->
                tx.update(refsUnicas[prodId]!!, StockLotesContrato.paqueteStock(lotesFinales))
            }
            movsRetorno.forEach { (ref, data) -> tx.set(ref, data) }

            tx.update(
                trasladoRef,
                mapOf(
                    "estado" to EstadoTraslado.ANULADO.name,
                    "recibidoPor" to usuarioNombre,
                    "recibidoEnMs" to System.currentTimeMillis()
                )
            )
            trasladoAnulado = traslado
        }.await()

        trasladoAnulado!!
    }

    private fun parsearTraslado(doc: DocumentSnapshot): TrasladoSucursal? {
        if (!doc.exists()) return null
        val rawItems = (doc.get("items") as? List<*>)?.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            ItemTraslado(
                productoIdOrigen = m["productoIdOrigen"] as? String ?: "",
                productoMaestroId = m["productoMaestroId"] as? String ?: "",
                nombreProducto = m["nombreProducto"] as? String ?: "",
                codigo = m["codigo"] as? String ?: "",
                empaque = m["empaque"] as? String ?: "",
                loteNumero = m["loteNumero"] as? String ?: "",
                fechaVencimiento = m["fechaVencimiento"] as? String ?: "",
                cantidad = (m["cantidad"] as? Number)?.toDouble() ?: 0.0,
                costoUnitario = (m["costoUnitario"] as? Number)?.toDouble() ?: 0.0
            )
        }.orEmpty()

        return TrasladoSucursal(
            id = doc.id,
            farmaciaId = doc.getString("farmaciaId") ?: "",
            sucursalOrigenId = doc.getString("sucursalOrigenId") ?: "",
            sucursalOrigenNombre = doc.getString("sucursalOrigenNombre") ?: "",
            sucursalDestinoId = doc.getString("sucursalDestinoId") ?: "",
            sucursalDestinoNombre = doc.getString("sucursalDestinoNombre") ?: "",
            estado = EstadoTraslado.desdeTexto(doc.getString("estado")),
            nota = doc.getString("nota") ?: "",
            items = rawItems,
            creadoPor = doc.getString("creadoPor") ?: "",
            creadoEnMs = doc.getLong("creadoEnMs") ?: 0L,
            recibidoPor = doc.getString("recibidoPor") ?: "",
            notaRecepcion = doc.getString("notaRecepcion") ?: "",
            recibidoEnMs = doc.getLong("recibidoEnMs") ?: 0L
        )
    }
}
