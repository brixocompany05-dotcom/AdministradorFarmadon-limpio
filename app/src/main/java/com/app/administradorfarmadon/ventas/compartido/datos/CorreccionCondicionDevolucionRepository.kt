package com.app.administradorfarmadon.ventas.compartido.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.round

/**
 * Corrige una devolución que se marcó como dañada/vencida cuando el producto
 * estaba en buen estado.
 *
 * Qué hace, en UNA sola transacción:
 * 1. Devuelve la mercadería al lote original (o lo recrea con su costo).
 * 2. Anula la merma que esa devolución había generado.
 * 3. Cambia la condición de la devolución a "Apto" para que el costo vuelva al
 *    inventario en los reportes.
 *
 * Qué NO hace, a propósito: no toca el dinero ya reembolsado ni la nota de
 * crédito emitida. Esa decisión es del dueño y tiene su propio flujo fiscal.
 */
class CorreccionCondicionDevolucionRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {

    /** Resultado honesto de la corrección. */
    data class ResultadoCorreccion(
        val cantidadFisica: Double,
        val cantidadComercial: Int,
        val empaque: String,
        val lotes: String,
        val condicionAnterior: String
    )

    /**
     * Aplica la corrección de condición a un producto de una devolución.
     *
     * @param devolucionId Id real de la devolución (movimiento.referenciaId).
     * @param productoId Producto cuya condición se corrige.
     * @param motivo Explicación escrita por la persona (auditoría).
     * @return Resultado con lo que volvió al estante, o el error real.
     */
    suspend fun corregir(
        devolucionId: String,
        productoId: String,
        motivo: String
    ): Result<ResultadoCorreccion> {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        }
        if (devolucionId.isBlank()) {
            return Result.failure(IllegalArgumentException("La devolución no está identificada."))
        }
        if (productoId.isBlank()) {
            return Result.failure(IllegalArgumentException("El producto no está identificado."))
        }
        val motivoLimpio = motivo.trim().ifBlank { MOTIVO_POR_DEFECTO }

        val devRef = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId).document(devolucionId)
        val prodRef = FarmadonPaths.inventario(db, farmaciaId, sucursalId).document(productoId)
        val movimientos = FarmadonPaths.movimientos(db, farmaciaId, sucursalId)
        val correccionRef = movimientos.document("correccion_${devolucionId}_${productoId}")
        val mermaRef = movimientos.document("merma_${devolucionId}_${productoId}")

        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            var resultado: ResultadoCorreccion? = null

            db.runTransaction { tx ->
                // ── 1. LECTURAS (todas antes de cualquier escritura) ──
                val correccionSnap = tx.get(correccionRef)
                if (correccionSnap.exists()) {
                    throw IllegalStateException("Esta devolución ya fue corregida antes. No se vuelve a escribir.")
                }
                val devSnap = tx.get(devRef)
                if (!devSnap.exists()) {
                    throw IllegalStateException("La devolución ya no existe en el servidor.")
                }
                val devolucion = VentasParser.parseDevolucion(devolucionId, devSnap.data)
                    ?: throw IllegalStateException("No se pudo leer la devolución.")
                if (devolucion.ventaId.isBlank()) {
                    throw IllegalStateException("La devolución no tiene venta de origen: no se puede saber a qué lote volvió.")
                }
                val ventaSnap = tx.get(FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(devolucion.ventaId))
                val venta = VentasParser.parseVenta(devolucion.ventaId, ventaSnap.data)
                    ?: throw IllegalStateException("No se pudo leer la venta de origen de la devolución.")

                val itemsACorregir = devolucion.items.filter {
                    it.productoId == productoId && !CondicionDevolucion.esAptaParaReventa(it.condicion)
                }
                if (itemsACorregir.isEmpty()) {
                    throw IllegalStateException("Esta devolución ya está marcada como producto apto. No hay nada que corregir.")
                }
                val mermaSnap = tx.get(mermaRef)
                if (!mermaSnap.exists()) {
                    throw IllegalStateException(
                        "No se encontró la merma de esta devolución. Sin ella no se puede devolver el stock sin inventarlo."
                    )
                }
                val prodSnap = tx.get(prodRef)
                if (!prodSnap.exists()) {
                    throw IllegalStateException("El producto ya no existe en el inventario.")
                }

                // ── 2. CÁLCULO: cuánto vuelve y a qué lote ──
                val lotesTrabajo = leerLotes(prodSnap.data)
                var totalFisico = 0.0
                var totalComercial = 0
                var costoTotal = 0.0
                val lotesTocados = linkedSetOf<String>()
                val etiquetaAnterior = itemsACorregir
                    .map { CondicionDevolucion.etiquetas()[it.condicion] ?: it.condicion }
                    .distinct()
                    .joinToString(" y ")

                for (itemDev in itemsACorregir) {
                    val itemVenta = venta.items.firstOrNull {
                        it.productoId == itemDev.productoId && it.presentacionId == itemDev.presentacionId
                    } ?: throw IllegalStateException(
                        "La venta original no tiene la presentación devuelta. No se puede ubicar el lote."
                    )
                    if (itemVenta.cantidad <= 0) continue
                    val proporcion = itemDev.cantidad.toDouble() / itemVenta.cantidad.toDouble()
                    totalComercial += itemDev.cantidad
                    costoTotal += itemDev.montoCosto

                    for (lc in itemVenta.lotesConsumidos) {
                        val cantARestituir = redondear2(lc.cantidadFisica * proporcion)
                        if (cantARestituir <= 0.0) continue
                        totalFisico += cantARestituir
                        devolverAlLote(lotesTrabajo, lc.loteId, lc.loteNumero, lc.vencimiento, cantARestituir, lc.costoUnitarioReal, ahoraMs)
                        if (lc.loteNumero.isNotBlank()) lotesTocados.add(lc.loteNumero)
                    }
                }
                if (totalFisico <= 0.0) {
                    throw IllegalStateException("La devolución no tiene unidades para devolver al estante.")
                }

                // ── 3. ESCRITURAS ──
                // 3.1 Devolución: condición real corregida + rastro de quién y por qué.
                val itemsDevActualizados = devolucion.items.map { item ->
                    if (item.productoId == productoId && !CondicionDevolucion.esAptaParaReventa(item.condicion)) {
                        mapOf(
                            "productoId" to item.productoId,
                            "nombreProducto" to item.nombreProducto,
                            "presentacionId" to item.presentacionId,
                            "presentacionNombre" to item.presentacionNombre,
                            "cantidad" to item.cantidad,
                            "precioUnitario" to item.precioUnitario,
                            "monto" to item.monto,
                            "costoUnitarioReal" to item.costoUnitarioReal,
                            "montoCosto" to item.montoCosto,
                            "condicion" to CondicionDevolucion.APTA
                        )
                    } else {
                        mapOf(
                            "productoId" to item.productoId,
                            "nombreProducto" to item.nombreProducto,
                            "presentacionId" to item.presentacionId,
                            "presentacionNombre" to item.presentacionNombre,
                            "cantidad" to item.cantidad,
                            "precioUnitario" to item.precioUnitario,
                            "monto" to item.monto,
                            "costoUnitarioReal" to item.costoUnitarioReal,
                            "montoCosto" to item.montoCosto,
                            "condicion" to item.condicion
                        )
                    }
                }
                tx.update(
                    devRef,
                    mapOf(
                        "items" to itemsDevActualizados,
                        "correccionesCondicion" to FieldValue.arrayUnion(
                            mapOf(
                                "productoId" to productoId,
                                "condicionAnterior" to etiquetaAnterior,
                                "condicionNueva" to (CondicionDevolucion.etiquetas()[CondicionDevolucion.APTA] ?: "Apto"),
                                "cantidad" to totalComercial,
                                "motivo" to motivoLimpio,
                                "usuarioEmail" to SessionManager.email,
                                "usuarioNombre" to SessionManager.nombreUsuario,
                                "fechaMs" to ahoraMs
                            )
                        ),
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                // 3.2 Inventario: la mercadería vuelve al lote con su costo real.
                val (nuevoStock, nuevoStockTotal, vencMasCercano) = FechaVencimientoHelper.resumenStockYFefo(lotesTrabajo)
                val updatesProd = mutableMapOf<String, Any>(
                    "lotes" to lotesTrabajo,
                    "stock" to nuevoStock,
                    "stockTotal" to nuevoStockTotal,
                    "vencimientoMasCercano" to vencMasCercano,
                    "actualizadoEl" to FieldValue.serverTimestamp()
                )
                ActividadProductoHelper.aplicarMarcaActividad(updatesProd)
                tx.update(prodRef, updatesProd)

                // 3.3 Kardex: una entrada que dice exactamente qué pasó.
                val empaque = itemsACorregir.firstOrNull()?.presentacionNombre
                    ?.takeIf { it.isNotBlank() }
                    ?: (prodSnap.getString("empaque") ?: "Unidad")
                tx.set(
                    correccionRef,
                    mapOf(
                        "id" to correccionRef.id,
                        "tipo" to TIPO_MOVIMIENTO,
                        "productoId" to productoId,
                        "productoNombre" to (prodSnap.getString("nombre") ?: ""),
                        "empaqueComercial" to empaque,
                        "empaque" to empaque,
                        "presentacionNombre" to empaque,
                        "cantidadTotal" to totalFisico,
                        "cantidadComercial" to totalComercial,
                        "cantidad" to totalComercial,
                        "costoTotal" to redondear2(costoTotal),
                        "loteNumero" to lotesTocados.joinToString(", "),
                        "condicion" to (CondicionDevolucion.etiquetas()[CondicionDevolucion.APTA] ?: "Apto"),
                        "referenciaNumero" to "${devolucion.numeroCompleto} (${devolucion.numeroVenta})",
                        "referenciaId" to devolucionId,
                        "ventaId" to devolucion.ventaId,
                        "ventaNumero" to devolucion.numeroVenta,
                        "usuarioId" to SessionManager.idCajera,
                        "usuarioNombre" to SessionManager.nombreUsuario,
                        "usuarioEmail" to SessionManager.email,
                        "origen" to ORIGEN,
                        "motivo" to "Corrección de devolución: $motivoLimpio",
                        "notas" to "Se corrigió la condición ($etiquetaAnterior → Apto) de la devolución " +
                            "${devolucion.numeroCompleto}. La merma quedó anulada.",
                        "fecha" to FieldValue.serverTimestamp(),
                        "fechaMs" to ahoraMs
                    )
                )

                // 3.4 La merma original deja de contar: se marca anulada, no se borra.
                tx.update(
                    mermaRef,
                    mapOf(
                        "anulada" to true,
                        "anuladaEnMs" to ahoraMs,
                        "anuladaPorEmail" to SessionManager.email,
                        "anuladaPorNombre" to SessionManager.nombreUsuario,
                        "motivoAnulacion" to "Se corrigió la condición de la devolución a producto apto.",
                        "movimientoCorreccionId" to correccionRef.id
                    )
                )

                resultado = ResultadoCorreccion(
                    cantidadFisica = redondear2(totalFisico),
                    cantidadComercial = totalComercial,
                    empaque = empaque,
                    lotes = lotesTocados.joinToString(", "),
                    condicionAnterior = etiquetaAnterior
                )
                null
            }.await()

            val res = resultado ?: return Result.failure(IllegalStateException("La corrección no se pudo confirmar."))
            Result.success(res)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Lee el mapa de lotes del producto como mapas mutables de trabajo.
     *
     * @param data Documento del producto.
     * @return Lotes listos para editar (nunca el mapa del snapshot).
     */
    private fun leerLotes(data: Map<String, Any>?): MutableMap<String, MutableMap<String, Any>> {
        val lotesRaw = data?.get("lotes") as? Map<*, *> ?: return mutableMapOf()
        val salida = mutableMapOf<String, MutableMap<String, Any>>()
        for ((clave, valor) in lotesRaw) {
            val key = clave as? String ?: continue
            val mapa = (valor as? Map<*, *>) ?: continue
            val mutable = mutableMapOf<String, Any>()
            for ((k, v) in mapa) {
                if (k is String) mutable[k] = v as Any
            }
            salida[key] = mutable
        }
        return salida
    }

    /**
     * Suma unidades a un lote existente o recrea el lote original con su costo.
     *
     * Misma regla que usa la devolución apta: nunca se pierde el costo real,
     * porque un lote sin costo rompe la próxima venta.
     */
    private fun devolverAlLote(
        lotes: MutableMap<String, MutableMap<String, Any>>,
        loteId: String,
        loteNumero: String,
        vencimiento: String,
        cantidad: Double,
        costoUnitario: Double,
        ahoraMs: Long
    ) {
        val entrada = buscarLote(lotes, loteId, loteNumero)
        if (entrada != null) {
            val (key, lote) = entrada
            val actual = (lote["cantidad"] as? Number)?.toDouble() ?: 0.0
            lote["cantidad"] = actual + cantidad
            val vendidas = (lote["ventasRegistradas"] as? Number)?.toDouble() ?: 0.0
            lote["ventasRegistradas"] = (vendidas - cantidad).coerceAtLeast(0.0)
            lotes[key] = lote
        } else {
            val key = loteId.ifBlank { FechaVencimientoHelper.llaveLote(loteNumero) }
            lotes[key] = mutableMapOf(
                "numero" to loteNumero,
                "loteId" to key,
                "vencimiento" to vencimiento,
                "cantidad" to cantidad,
                "ventasRegistradas" to 0.0,
                "costoCompraUnitario" to costoUnitario,
                "costoUltimoIngreso" to redondear2(costoUnitario * cantidad),
                "fecha" to SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ahoraMs)),
                "fechaMs" to ahoraMs
            )
        }
    }

    /**
     * Busca un lote por llave, por su id interno o por su número.
     *
     * @param lotes Lotes de trabajo.
     * @param loteId Id interno del lote.
     * @param loteNumero Número visible del lote.
     * @return La llave y el mapa del lote, o null si no existe.
     */
    private fun buscarLote(
        lotes: MutableMap<String, MutableMap<String, Any>>,
        loteId: String,
        loteNumero: String
    ): Pair<String, MutableMap<String, Any>>? {
        lotes[loteId]?.let { return loteId to it }
        lotes.entries.firstOrNull { (_, v) ->
            (v["loteId"] as? String)?.equals(loteId, ignoreCase = true) == true
        }?.let { return it.key to it.value }
        if (loteNumero.isNotBlank()) {
            lotes.entries.firstOrNull { (_, v) ->
                (v["numero"] as? String)?.equals(loteNumero, ignoreCase = true) == true
            }?.let { return it.key to it.value }
        }
        return null
    }

    /** Redondeo monetario/físico a dos decimales, sin arrastrar ruido binario. */
    private fun redondear2(valor: Double): Double = round(valor * 100.0) / 100.0

    companion object {
        /** Tipo de movimiento que deja la corrección en el Kardex. */
        const val TIPO_MOVIMIENTO = "ANULACION_MERMA_DEVOLUCION"

        /** Origen técnico del movimiento corregido. */
        const val ORIGEN = "CORRECCION_DEVOLUCION"

        /** Motivo mínimo si la persona no escribe uno. */
        const val MOTIVO_POR_DEFECTO = "el producto estaba en buen estado"

        /**
         * Dice si un movimiento del Kardex es la corrección de una devolución.
         *
         * @param tipo Tipo del movimiento.
         * @return true si es una corrección de condición.
         */
        fun esCorreccion(tipo: String): Boolean = tipo.uppercase() == TIPO_MOVIMIENTO
    }
}
