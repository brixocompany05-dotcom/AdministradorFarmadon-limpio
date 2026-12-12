@file:Suppress("UNCHECKED_CAST")

package com.app.administradorfarmadon.compras.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.RepartoDevolucionPedidoHelper
import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.estadoTrasDevolucion
import com.app.administradorfarmadon.compras.modelo.esEstadoTerminalPedido
import com.app.administradorfarmadon.compras.recepcion.datos.RecepcionContrato
import com.app.administradorfarmadon.compras.saldoafavor.datos.SaldoAFavorFirestore
import com.app.administradorfarmadon.compras.datos.ResultadoAnulacionFactura
import com.app.administradorfarmadon.inventario.compartido.logica.FacturaContrato
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/**
 * Implementación de datos para la anulación de facturas de compra.
 * Anula factura inmutable de forma quirúrgica — 1 tx o nada.
 * Si conDevolucion=false → solo anula deuda (factura ANULADA + kardex ANULACION sin tocar stock)
 * Si conDevolucion=true → descuenta stock: si lote nació solo por esa factura se borra, si ya existía se descuenta.
 * Nunca deja fantasma 0u sin entradas.
 */
class AnulacionFacturaRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "AnulacionFacturaRepo"
    }

    private fun obtenerIds(): Pair<String, String>? {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return null
        return Pair(f, s)
    }

    /**
     * Marca las recepciones físicas que quedaron sin papel porque su factura fue anulada
     * y la mercadería sigue en el estante. Con esa marca la orden vuelve a estar
     * esperando el comprobante correcto y la pantalla ofrece registrarlo (R3, R14).
     *
     * Solo se usa en la anulación administrativa: si la mercadería se devuelve, no hay
     * comprobante nuevo que esperar.
     */
    private fun marcarRecepcionesSinComprobante(
        recepciones: List<Map<String, Any>>,
        facturaId: String,
        numeroFactura: String
    ): List<Map<String, Any>> = recepciones.map { rec ->
        val tipo = (rec["tipo"] as? String ?: "RECEPCION").trim().uppercase()
        val esEntregaFisica = !tipo.startsWith("ANULACION") &&
            !tipo.startsWith("DEVOLUCION") &&
            !tipo.startsWith("NOTA_CREDITO")
        if (!esEntregaFisica) return@map rec
        val coincideId = facturaId.isNotBlank() &&
            (rec["facturaId"] as? String).orEmpty().trim() == facturaId.trim()
        val coincideNumero = numeroFactura.isNotBlank() &&
            (rec["numeroFactura"] as? String).orEmpty().trim().equals(numeroFactura.trim(), ignoreCase = true)
        if (!coincideId && !coincideNumero) rec
        else rec.toMutableMap().apply { put("comprobanteAnulado", true) }
    }

    internal suspend fun anularFactura(
        facturaId: String,
        motivo: String,
        conDevolucion: Boolean,
        devolverRetenidas: Boolean = false,
        usuarioEmail: String = "",
        usuarioNombre: String = "",
        respuestaPlata: String = "",
        metodoDevolucion: String = "",
        referenciaDevolucion: String = "",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        opRef: com.google.firebase.firestore.DocumentReference? = null,
        journalData: Map<String, Any>? = null,
        huellaEsperada: String? = null
    ): Result<ResultadoAnulacionFactura> {
        if (motivo.trim().isBlank()) return Result.failure(IllegalArgumentException("El motivo de anulación es obligatorio."))
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            obtenerIds() ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        }
        val (farmaciaId, sucursalId) = ids
        if (facturaId.isBlank()) return Result.failure(IllegalArgumentException("ID de factura inválido."))
        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
            val facturaRef = tiendaRef.collection("compras_facturas").document(facturaId)
            val ahoraMs = HoraServidor.ahoraMs()
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val fechaLegible = sdf.format(Date(ahoraMs))
            val resultado = db.runTransaction { tx ->
                if (opRef != null) {
                    val opSnap = tx.get(opRef)
                    if (opSnap.exists()) {
                        val huellaOp = opSnap.getString("huella").orEmpty()
                        if (huellaOp == huellaEsperada) {
                            return@runTransaction ResultadoAnulacionFactura(
                                totalDevueltoFisico = 0.0,
                                totalYaVendido = 0.0,
                                yaAplicada = true
                            )
                        } else {
                            throw IllegalStateException("Existe una operación con el mismo ID pero distinto contenido.")
                        }
                    }
                }
                val facturaSnap = tx.get(facturaRef)
                if (!facturaSnap.exists()) throw IllegalStateException("La factura no existe.")
                val estado = facturaSnap.getString("estadoPago") ?: ""
                if (estado.equals("ANULADA", true)) throw IllegalStateException("La factura ya está anulada.")
                if (motivo.trim().length < 5) throw IllegalArgumentException("El motivo debe tener al menos 5 caracteres.")
                val numeroFactura = facturaSnap.getString("numeroFactura") ?: facturaId
                val pedidoId = facturaSnap.getString("pedidoId") ?: ""
                val abonos = facturaSnap.get("abonos") as? List<*> ?: emptyList<Any>()
                val montoPagado = facturaSnap.getDouble("montoPagado") ?: 0.0
                val plataPagada = if (abonos.isNotEmpty()) {
                    abonos.filterNot { (it as? Map<*, *>)?.get("anulado") == true }
                        .sumOf { (it as? Map<*, *>)?.let { m -> (m["monto"] as? Number)?.toDouble() ?: 0.0 } ?: 0.0 }
                } else montoPagado
                var proveedorIdSaldo: String? = null
                var saldoSnapAnulacion: com.google.firebase.firestore.DocumentSnapshot? = null
                val proveedorIdFactura = facturaSnap.getString("proveedorId") ?: ""
                var yaAcreditadoPorNotas = 0.0
                if (plataPagada > 0.01 && proveedorIdFactura.isNotBlank()) {
                    val provDocAnul = tx.get(tiendaRef.collection("proveedores").document(proveedorIdFactura))
                    val histAnul = (provDocAnul.get("historialSaldoAFavor") as? List<Map<String, Any>>) ?: emptyList()
                    yaAcreditadoPorNotas = histAnul
                        .filter { (it["tipo"] as? String) == "SALDO_A_FAVOR_NOTA_CREDITO" && (it["facturaId"] as? String) == facturaId }
                        .sumOf { (it["monto"] as? Number)?.toDouble() ?: 0.0 }
                }
                val plataDevolvible = (plataPagada - yaAcreditadoPorNotas).coerceAtLeast(0.0)
                if (plataDevolvible > 0.01) {
                    val respuesta = respuestaPlata.trim().uppercase()
                    when (respuesta) {
                        "SALDO_A_FAVOR" -> {
                            val proveedorId = facturaSnap.getString("proveedorId") ?: ""
                            if (proveedorId.isBlank()) {
                                throw IllegalStateException("La factura no tiene proveedor vinculado; no se puede registrar el saldo a favor.")
                            }
                            proveedorIdSaldo = proveedorId
                            saldoSnapAnulacion = tx.get(SaldoAFavorFirestore.refSaldo(db, farmaciaId, sucursalId, proveedorId))
                            if (!saldoSnapAnulacion.exists()) {
                                val nombreProv = facturaSnap.getString("proveedorNombre")?.takeIf { it.isNotBlank() }?.trim() ?: proveedorId
                                throw IllegalStateException(
                                    "El proveedor '$nombreProv' ya no existe (fue eliminado), así que no se puede " +
                                        "registrar el saldo a favor sin su ficha. Elige 'devolución recibida' del dinero o " +
                                        "declara la pérdida; o registra primero al proveedor de nuevo y reintenta la anulación."
                                )
                            }
                        }
                        "DEVOLUCION_RECIBIDA" -> {
                            if (metodoDevolucion.trim().isBlank()) {
                                throw IllegalStateException("Indica en qué medio te devolvieron el dinero (efectivo, transferencia, cheque u otro).")
                            }
                        }
                        "PERDIDA" -> { }
                        else -> throw IllegalStateException("Indica qué pasa con el dinero ya pagado: saldo a favor, devolución recibida o pérdida.")
                    }
                }
                val itemsRaw = facturaSnap.get("items") as? List<Map<String, Any>> ?: emptyList()
                if (itemsRaw.isEmpty() && conDevolucion) throw IllegalStateException("La factura no tiene productos para devolver.")

                val productoSnapsDev = HashMap<String, com.google.firebase.firestore.DocumentSnapshot>()
                if (conDevolucion) {
                    for (itemMap in itemsRaw) {
                        val productoId = itemMap["productoId"] as? String ?: ""
                        if (productoId.isBlank()) continue
                        val cantidadTotal = (itemMap["cantidadTotal"] as? Number)?.toDouble() ?: 0.0
                        if (cantidadTotal <= 0) continue
                        if (productoSnapsDev.containsKey(productoId)) continue
                        val snapProd = tx.get(tiendaRef.collection("inventario").document(productoId))
                        if (!snapProd.exists()) throw IllegalStateException("El producto $productoId de la factura ya no existe en inventario.")
                        productoSnapsDev[productoId] = snapProd
                    }
                }
                val refPedidoAnulacionAbierto = if (pedidoId.isNotBlank()) FarmadonPaths.pedidosAbiertos(db, farmaciaId, sucursalId).document(pedidoId) else null
                val refPedidoAnulacionHistorial = if (pedidoId.isNotBlank()) FarmadonPaths.pedidosHistorial(db, farmaciaId, sucursalId).document(pedidoId) else null
                val pedidoSnapAnulacion = if (refPedidoAnulacionAbierto != null && refPedidoAnulacionHistorial != null) leerPedidoEnTx(tx, refPedidoAnulacionAbierto, refPedidoAnulacionHistorial) else null

                if (proveedorIdSaldo != null && plataDevolvible > 0.01) {
                    SaldoAFavorFirestore.registrarIngresoEnTransaccion(
                        tx = tx,
                        refSaldo = SaldoAFavorFirestore.refSaldo(db, farmaciaId, sucursalId, proveedorIdSaldo),
                        monto = plataDevolvible,
                        tipo = "SALDO_A_FAVOR_ANULACION",
                        documento = numeroFactura,
                        motivo = "Saldo a favor por anulación de la factura $numeroFactura",
                        usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                        usuarioEmail = usuarioEmail,
                        ahoraMs = ahoraMs,
                        fechaLegible = fechaLegible,
                        facturaId = facturaId,
                        saldoSnapshot = saldoSnapAnulacion
                    )
                }

                val lotesAcumuladosAnulacion = HashMap<String, MutableMap<Any?, Any?>>()
                val devueltoRealPorProducto = mutableMapOf<String, Double>()
                val facturadoPorProducto = mutableMapOf<String, Double>()
                val ordenDevueltasPorProducto = mutableMapOf<String, Int>()
                var totalDevueltoGlobal = 0.0
                var totalFacturadoGlobal = 0.0

                if (conDevolucion) {
                    for (itemMap in itemsRaw) {
                        val productoId = itemMap["productoId"] as? String ?: ""
                        if (productoId.isBlank()) continue
                        val loteNumero = itemMap["loteNumero"] as? String ?: ""
                        val cantidadTotal = (itemMap["cantidadTotal"] as? Number)?.toDouble() ?: 0.0
                        if (cantidadTotal <= 0) continue

                        totalFacturadoGlobal += cantidadTotal
                        facturadoPorProducto[productoId] = (facturadoPorProducto[productoId] ?: 0.0) + cantidadTotal

                        val productRef = tiendaRef.collection("inventario").document(productoId)
                        val productSnap = productoSnapsDev[productoId]
                            ?: throw IllegalStateException("No se pudo leer el producto $productoId dentro de la anulación.")
                        val currentLotes = lotesAcumuladosAnulacion.getOrPut(productoId) {
                            ((productSnap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>())
                        }
                        val res = FechaVencimientoHelper.resolverLote(currentLotes, loteNumero)
                        val key = res?.first
                        val loteData = res?.second as? Map<*, *>
                        val cantidadActual = (loteData?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                        val cantBloq = (loteData?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0
                        // La retención es mercadería física, pero solo se mueve
                        // si la persona eligió devolverla. Por defecto, queda bloqueada.
                        val cantidadFisica = cantidadActual + if (devolverRetenidas) cantBloq else 0.0
                        val cantidadADescontar = if (res != null) minOf(cantidadFisica, cantidadTotal) else 0.0
                        val cantidadEfectiva = if (cantidadADescontar > 0.001) cantidadADescontar else 0.0
                        val yaVendidas = (cantidadTotal - cantidadActual - cantBloq).coerceAtLeast(0.0)
                        val retenidasDevueltas = if (devolverRetenidas) minOf(cantBloq, cantidadEfectiva) else 0.0
                        val retenidasNoDevueltas = if (!devolverRetenidas) cantBloq else 0.0

                        devueltoRealPorProducto[productoId] = (devueltoRealPorProducto[productoId] ?: 0.0) + cantidadEfectiva
                        totalDevueltoGlobal += cantidadEfectiva

                        val pagadoLinea = ((itemMap["cantidadComprada"] as? Number)?.toDouble() ?: 0.0).toInt()
                        val regaloLinea = ((itemMap["bonificacionGratis"] as? Number)?.toDouble() ?: 0.0).toInt()
                        val totalOrdenLinea = pagadoLinea + regaloLinea
                        val totalBaseLinea = cantidadTotal
                        val factorLinea = if (totalOrdenLinea > 0 && totalBaseLinea > 0) {
                            totalBaseLinea / totalOrdenLinea
                        } else 1.0
                        val unidadesOrdenDevueltas = if (factorLinea > 0) {
                            Math.round(cantidadEfectiva / factorLinea).toInt()
                        } else 0
                        ordenDevueltasPorProducto[productoId] =
                            (ordenDevueltasPorProducto[productoId] ?: 0) + unidadesOrdenDevueltas

                        val prodNombre = (itemMap["productoNombre"] as? String ?: "")
                        val empItem = (itemMap["empaque"] as? String ?: "")
                        val movRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())

                        if (cantidadEfectiva <= 0.001) {
                            val motivoFisico = buildString {
                                if (yaVendidas > 0.001) append("${yaVendidas.toInt()} ya vendidas")
                                if (cantBloq > 0.001) {
                                    if (isNotEmpty()) append(", ")
                                    append("${cantBloq.toInt()} en retención")
                                }
                                if (isEmpty()) append("sin stock físico")
                            }
                            val movData = mapOf(
                                "id" to movRef.id,
                                "tipo" to "EGRESO_ANULACION_FACTURA",
                                "productoId" to productoId,
                                "productoNombre" to prodNombre,
                                "empaque" to empItem,
                                "empaqueComercial" to empItem,
                                "cantidad" to 0.0,
                                "cantidadTotal" to 0.0,
                                "cantidadComercial" to 0.0,
                                "loteNumero" to loteNumero,
                                "facturaNumero" to numeroFactura,
                                "referenciaNumero" to numeroFactura,
                                "motivo" to motivo.trim(),
                                "notas" to "Anulación de comprobante $numeroFactura: ${motivo.trim()} ($motivoFisico, 0 devueltas)",
                                "usuarioEmail" to usuarioEmail,
                                "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                                "fecha" to FieldValue.serverTimestamp(),
                                "fechaMs" to ahoraMs
                            )
                            tx.set(movRef, movData)
                            continue
                        }

                        val entradas = (loteData?.get("entradas") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                        val esUnicoDeEstaFactura = entradas.size == 1 && (entradas[0]["factura"] as? String)?.equals(numeroFactura, true) == true
                        // Deducción física: primero lo retenido (no se libera a la
                        // venta por error), luego lo disponible.
                        var restoDevolucion = cantidadEfectiva
                        val descuentoBloqueado = if (devolverRetenidas) minOf(cantBloq, restoDevolucion) else 0.0
                        val restoBloqueado = (cantBloq - descuentoBloqueado).coerceAtLeast(0.0)
                        restoDevolucion -= descuentoBloqueado
                        val restoDisponible = (cantidadActual - restoDevolucion).coerceAtLeast(0.0)

                        if (esUnicoDeEstaFactura && restoDisponible < 0.001 && restoBloqueado < 0.001) {
                            currentLotes.remove(key)
                        } else {
                            // Si quedan retenidas de esta factura, conservamos su
                            // entrada y su costo para que no queden valorizadas en cero.
                            var retenidoAsignado = false
                            val entradasActualizadas = mutableListOf<Map<String, Any>>()
                            for (e in entradas) {
                                val esDeEstaFactura = (e["factura"] as? String)?.equals(numeroFactura, true) == true
                                if (!esDeEstaFactura) {
                                    entradasActualizadas.add(e)
                                } else if (!retenidoAsignado && restoBloqueado > 0.001) {
                                    retenidoAsignado = true
                                    entradasActualizadas.add(
                                        e.toMutableMap().apply { put("cantidad", restoBloqueado) }
                                    )
                                }
                            }
                            var costoRestante = 0.0
                            var cantidadRestante = 0.0
                            for (e in entradasActualizadas) {
                                val c = (e["cantidad"] as? Number)?.toDouble() ?: 0.0
                                val cu = (e["costoUnitario"] as? Number)?.toDouble() ?: 0.0
                                costoRestante += c * cu
                                cantidadRestante += c
                            }
                            val costoUnitarioPrevio = (loteData?.get("costoUnitario") as? Number)?.toDouble() ?: 0.0
                            val nuevoCostoUnit = if (cantidadRestante > 0) costoRestante / cantidadRestante else costoUnitarioPrevio
                            val loteNuevo = (loteData as Map<String, Any>).toMutableMap()
                            loteNuevo["cantidad"] = restoDisponible
                            if (entradasActualizadas.isEmpty()) {
                                loteNuevo.remove("entradas")
                            } else {
                                loteNuevo["entradas"] = entradasActualizadas
                            }
                            if (restoBloqueado > 0.001) {
                                loteNuevo["cantidadBloqueada"] = restoBloqueado
                            } else {
                                loteNuevo.remove("cantidadBloqueada")
                            }
                            loteNuevo["costoUnitario"] = nuevoCostoUnit
                            loteNuevo["costoCompra"] = nuevoCostoUnit * (restoDisponible + restoBloqueado)
                            loteNuevo["ultimaEntrada"] = Timestamp(Date(ahoraMs))
                            if (restoDisponible < 0.001 && restoBloqueado < 0.001) {
                                currentLotes.remove(key)
                            } else {
                                currentLotes[key] = loteNuevo
                            }
                        }
                        val lotesParaCosto = currentLotes.values.mapNotNull { it as? Map<*, *> }
                            .filter { l ->
                                val noVal = l["noValorizado"] == true
                                val costUn = (l["costoUnitario"] as? Number)?.toDouble() ?: 0.0
                                val origen = (l["origen"] as? String).orEmpty()
                                !noVal && costUn > 0.0 && !origen.startsWith("MUESTRA") && !origen.startsWith("DONACION") && !origen.startsWith("SOBRANTE")
                            }
                        val totalFis = lotesParaCosto.sumOf {
                            val cd = (it["cantidad"] as? Number)?.toDouble() ?: 0.0
                            val cb = (it["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                            cd + cb
                        }
                        val costoPond = lotesParaCosto.sumOf {
                            val cd = (it["cantidad"] as? Number)?.toDouble() ?: 0.0
                            val cb = (it["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                            val cu = (it["costoUnitario"] as? Number)?.toDouble() ?: 0.0
                            (cd + cb) * cu
                        }
                        // R25: el paquete de stock sale del Padre único (antes se armaba a mano y omitía actualizadoEn).
                        val updates = StockLotesContrato.paqueteStock(currentLotes)
                        if (totalFis > 0 && costoPond > 0) updates["precioCompra"] = CalculoFinancieroFactura.redondear2(costoPond / totalFis)
                        val principalActual = productSnap.getString("lotePrioritarioId") ?: ""
                        if (principalActual.isNotBlank()) {
                            val resPrio = FechaVencimientoHelper.resolverLote(currentLotes, principalActual)
                            val cantPrio = (resPrio?.second?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                            if (cantPrio < 0.001) {
                                StockLotesContrato.limpiarLotePrincipal(updates)
                            }
                        }
                        tx.update(productRef, updates)
                        val detalleVendidas = if (yaVendidas > 0.001) " (${yaVendidas.toInt()} ya vendidas en mostrador, solo ${cantidadEfectiva.toInt()} devueltas)" else ""
                        val detalleRetenidas = if (retenidasDevueltas > 0.001) " (${retenidasDevueltas.toInt()} en retención devueltas)" else ""
                        val detalleRetenidasQuedan = if (retenidasNoDevueltas > 0.001) " (${retenidasNoDevueltas.toInt()} quedan en retención)" else ""
                        val movData = mapOf(
                            "id" to movRef.id,
                            "tipo" to "EGRESO_ANULACION_FACTURA",
                            "productoId" to productoId,
                            "productoNombre" to prodNombre,
                            "empaque" to empItem,
                            "empaqueComercial" to empItem,
                            "cantidad" to -cantidadEfectiva,
                            "cantidadTotal" to -cantidadEfectiva,
                            "cantidadComercial" to -cantidadEfectiva,
                            "loteNumero" to loteNumero,
                            "facturaNumero" to numeroFactura,
                            "referenciaNumero" to numeroFactura,
                            "motivo" to motivo.trim(),
                            "notas" to "Egreso de stock por anulación de comprobante $numeroFactura: ${motivo.trim()} (Devueltas ${cantidadEfectiva.toInt()} und. físicas de estante)$detalleRetenidas$detalleRetenidasQuedan$detalleVendidas",
                            "usuarioEmail" to usuarioEmail,
                            "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                            "fecha" to FieldValue.serverTimestamp(),
                            "fechaMs" to ahoraMs
                        )
                        tx.set(movRef, movData)
                    }
                } else {
                    for (itemMap in itemsRaw) {
                        val movRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())
                        val prodNombre = (itemMap["productoNombre"] as? String ?: "")
                        val empItem = (itemMap["empaque"] as? String ?: "")
                        val movData = mapOf(
                            "id" to movRef.id,
                            "tipo" to "ANULACION_FACTURA_SIN_DEVOLUCION",
                            "productoId" to (itemMap["productoId"] as? String ?: ""),
                            "productoNombre" to prodNombre,
                            "empaque" to empItem,
                            "empaqueComercial" to empItem,
                            "cantidad" to 0.0,
                            "cantidadTotal" to 0.0,
                            "cantidadComercial" to 0.0,
                            "loteNumero" to (itemMap["loteNumero"] as? String ?: ""),
                            "facturaNumero" to numeroFactura,
                            "referenciaNumero" to numeroFactura,
                            "motivo" to motivo.trim(),
                            "notas" to "Anulación contable de comprobante $numeroFactura sin devolución física de stock: ${motivo.trim()}",
                            "usuarioEmail" to usuarioEmail,
                            "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                            "fecha" to FieldValue.serverTimestamp(),
                            "fechaMs" to ahoraMs
                        )
                        tx.set(movRef, movData)
                    }
                }

                if (refPedidoAnulacionAbierto != null && refPedidoAnulacionHistorial != null && pedidoSnapAnulacion != null) {
                    val pedidoSnap = pedidoSnapAnulacion
                    if (pedidoSnap.exists()) {
                        if ((pedidoSnap.getString("estado")?.trim().orEmpty()).equals("DESCONOCIDO", ignoreCase = true)) {
                            throw IllegalStateException("La orden está en revisión (estado no reconocido); corrige su estado antes de anular el comprobante.")
                        }
                        val factMapeada = com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository.mapear(facturaSnap)
                        val totalEfectivoFactura = factMapeada?.totalEfectivo
                            ?: run {
                                val totalPapelCalc = CalculoFinancieroFactura.calcularTotalPapel(
                                    montoTotal = facturaSnap.getDouble("montoTotal") ?: 0.0,
                                    montoAcumulado = facturaSnap.getDouble("montoAcumulado") ?: 0.0,
                                    itemsCostoTotal = itemsRaw.sumOf { (it["costoTotal"] as? Number)?.toDouble() ?: 0.0 }
                                )
                                val ajustesList = (facturaSnap.get("ajustesFactura") as? List<*>) ?: emptyList<Any>()
                                val totalAjustesCalc = CalculoFinancieroFactura.calcularTotalAjustes(
                                    ajustesMontos = ajustesList.mapNotNull { (it as? Map<*, *>)?.get("monto") as? Number }.map { it.toDouble() }
                                )
                                CalculoFinancieroFactura.calcularTotalEfectivo(totalPapelCalc, totalAjustesCalc)
                            }
                        val montoPrevio = pedidoSnap.getDouble("montoFacturadoReal") ?: 0.0
                        val nuevoMonto = CalculoFinancieroFactura.redondear2((montoPrevio - totalEfectivoFactura).coerceAtLeast(0.0))
                        if (conDevolucion) {
                            val estadoPedidoPrevio = pedidoSnap.getString("estado")?.trim().orEmpty()
                            val esTerminal = esEstadoTerminalPedido(estadoPedidoPrevio)
                            val totalDevueltoEnPedido = devueltoRealPorProducto.values.sumOf { it }.toInt()
                            val totalFactEnPedido = facturadoPorProducto.values.sumOf { it }.toInt()
                            val yaVendidasEnPedido = (totalFactEnPedido - totalDevueltoEnPedido).coerceAtLeast(0)
                            val notaActa = buildString {
                                append(motivo.trim())
                                if (totalDevueltoEnPedido > 0) {
                                    append(" · se devolvieron $totalDevueltoEnPedido und.")
                                }
                                if (yaVendidasEnPedido > 0) {
                                    append(" · $yaVendidasEnPedido ya vendidas se quedan")
                                }
                                if (esTerminal) {
                                    append(" · el pedido queda como estaba")
                                }
                            }
                            val actaAnulacion = RecepcionContrato.actaAnulacion(
                                id = UUID.randomUUID().toString(),
                                fechaLegible = fechaLegible,
                                fechaMs = ahoraMs,
                                usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                                usuarioEmail = usuarioEmail,
                                numeroFactura = numeroFactura,
                                tipo = "ANULACION",
                                motivo = notaActa,
                                conDevolucion = true,
                                unidadesDevueltas = totalDevueltoEnPedido,
                                unidadesYaVendidas = yaVendidasEnPedido
                            )
                            if (esTerminal) {
                                val bitacoraTerm = (pedidoSnap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                                val recepcionesTerm = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                                recepcionesTerm.add(actaAnulacion)
                                val updatesAnulTerm = mutableMapOf<String, Any>(
                                    "estado" to estadoPedidoPrevio,
                                    "montoFacturadoReal" to nuevoMonto,
                                    "recepciones" to recepcionesTerm,
                                    "bitacora" to bitacoraTerm + PedidoContrato.entradaBitacora(
                                        tipo = "CANCELACION",
                                        usuario = usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } },
                                        fechaLegible = fechaLegible,
                                        ahoraMs = ahoraMs,
                                        detalle = "Anulación de factura $numeroFactura: se devolvieron $totalDevueltoEnPedido und. El pedido queda como estaba."
                                    ),
                                    "actualizadoEl" to FieldValue.serverTimestamp()
                                )
                                aplicarEstadoYUbicar(tx, refPedidoAnulacionAbierto, refPedidoAnulacionHistorial, pedidoSnap, updatesAnulTerm)
                            } else {
                                val itemsPed = (pedidoSnap.get("items") as? List<Map<String, Any>>) ?: emptyList()
                                val remanentePorProducto = ordenDevueltasPorProducto.toMutableMap()
                                val updatedItems = itemsPed.map { raw ->
                                    val pid = raw["productoId"] as? String ?: ""
                                    val prev = (raw["cantidadRecibida"] as? Number)?.toInt() ?: 0
                                    val prevRegalo = (raw["cantidadRegalada"] as? Number)?.toInt() ?: 0
                                    val porRestar = remanentePorProducto[pid] ?: 0
                                    val costoPrev = (raw["totalCostoRecibido"] as? Number)?.toDouble()
                                        ?: if (prev > 0) prev * ((raw["precioCompra"] as? Number)?.toDouble() ?: 0.0) else 0.0
                                    val precioLinea = (raw["precioCompra"] as? Number)?.toDouble() ?: 0.0

                                    val reparto = RepartoDevolucionPedidoHelper.calcularRepartoItem(
                                        cantidadRecibidaPrevia = prev,
                                        cantidadRegaladaPrevia = prevRegalo,
                                        totalCostoRecibidoPrevio = costoPrev,
                                        precioCompraFallback = precioLinea,
                                        unidadesADevolver = porRestar
                                    )
                                    remanentePorProducto[pid] = (porRestar - reparto.unidadesTotalesDevueltas).coerceAtLeast(0)
                                    raw.toMutableMap().apply {
                                        put("cantidadRecibida", reparto.nuevaCantidadRecibida)
                                        put("cantidadRegalada", reparto.nuevaCantidadRegalada)
                                        put("totalCostoRecibido", reparto.nuevoTotalCostoRecibido)
                                    }
                                }
                                val itemsComoModelo = updatedItems.map { m ->
                                    ItemPedidoCompra(
                                        productoId = m["productoId"] as? String ?: "",
                                        cantidad = (m["cantidad"] as? Number)?.toInt() ?: 0,
                                        cantidadRecibida = (m["cantidadRecibida"] as? Number)?.toInt() ?: 0,
                                        precioCompra = (m["precioCompra"] as? Number)?.toDouble() ?: 0.0,
                                        totalCostoRecibido = (m["totalCostoRecibido"] as? Number)?.toDouble() ?: 0.0,
                                        cantidadRegalada = (m["cantidadRegalada"] as? Number)?.toInt() ?: 0
                                    )
                                }
                                val nuevoEstadoPedido = estadoTrasDevolucion(
                                    estadoActual = estadoPedidoPrevio,
                                    items = itemsComoModelo
                                )
                                val nuevoTotalInversion = CalculoFinancieroFactura.redondear2(itemsComoModelo.sumOf { it.subtotal })
                                val bitacoraAbr = (pedidoSnap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                                val recepcionesAbr = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                                recepcionesAbr.add(actaAnulacion)
                                val updatesAnulAbr = mutableMapOf<String, Any>(
                                    "items" to updatedItems,
                                    "estado" to nuevoEstadoPedido,
                                    "totalInversion" to nuevoTotalInversion,
                                    "montoFacturadoReal" to nuevoMonto,
                                    "recepciones" to recepcionesAbr,
                                    "bitacora" to bitacoraAbr + PedidoContrato.entradaBitacora(
                                        tipo = "CANCELACION",
                                        usuario = usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } },
                                        fechaLegible = fechaLegible,
                                        ahoraMs = ahoraMs,
                                        detalle = "Anulación de factura $numeroFactura: se devolvieron $totalDevueltoEnPedido und. Estado pasa a $nuevoEstadoPedido."
                                    ),
                                    "actualizadoEl" to FieldValue.serverTimestamp()
                                )
                                aplicarEstadoYUbicar(tx, refPedidoAnulacionAbierto, refPedidoAnulacionHistorial, pedidoSnap, updatesAnulAbr)
                            }
                        } else {
                            val actaAnulacion = RecepcionContrato.actaAnulacion(
                                id = UUID.randomUUID().toString(),
                                fechaLegible = fechaLegible,
                                fechaMs = ahoraMs,
                                usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                                usuarioEmail = usuarioEmail,
                                numeroFactura = numeroFactura,
                                tipo = "ANULACION_SIN_DEVOLUCION",
                                motivo = motivo.trim(),
                                conDevolucion = false,
                                unidadesDevueltas = 0,
                                unidadesYaVendidas = 0
                            )
                            val recepcionesDeuda = marcarRecepcionesSinComprobante(
                                (pedidoSnap.get("recepciones") as? List<Map<String, Any>>) ?: emptyList(),
                                facturaId = facturaId,
                                numeroFactura = numeroFactura
                            ).toMutableList()
                            recepcionesDeuda.add(actaAnulacion)
                            val bitacoraActual = (pedidoSnap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                            val firmaUsuario = usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } }
                            val entradaBitacora = PedidoContrato.entradaBitacora(
                                tipo = "CANCELACION",
                                usuario = firmaUsuario,
                                fechaLegible = fechaLegible,
                                ahoraMs = ahoraMs,
                                detalle = "Anulación de factura $numeroFactura sin devolución de mercadería. Deuda recalculada."
                            )
                            tx.update(pedidoSnap.reference, mapOf(
                                "version" to versionIncrementada(pedidoSnap),
                                "montoFacturadoReal" to nuevoMonto,
                                "recepciones" to recepcionesDeuda,
                                "bitacora" to bitacoraActual + entradaBitacora,
                                "actualizadoEl" to FieldValue.serverTimestamp()
                            ))
                        }
                    }
                }

                // R25 / R3: Marcar en cascada atómica cada abono de la factura como anulado
                val abonosActualizados: List<Map<String, Any>> = if (abonos.isNotEmpty()) {
                    abonos.mapNotNull { ab ->
                        val map = ab as? Map<String, Any> ?: return@mapNotNull null
                        AbonoContrato.anularAbono(
                            abonoMap = map,
                            usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                            usuarioEmail = usuarioEmail,
                            fechaLegible = fechaLegible,
                            motivoAnulacion = motivo.trim()
                        )
                    }
                } else if (montoPagado > 0.01) {
                    listOf(
                        AbonoContrato.abono(
                            id = "abono-legado-$facturaId",
                            fechaLegible = fechaLegible,
                            fechaMs = ahoraMs,
                            monto = montoPagado,
                            metodoPago = "",
                            numeroOperacion = "",
                            pagos = emptyList(),
                            usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                            usuarioEmail = usuarioEmail,
                            notas = "Abono histórico anulado automáticamente",
                            anulado = true,
                            anuladoPorNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                            anuladoPorEmail = usuarioEmail,
                            anuladoElLegible = fechaLegible,
                            motivoAnulacion = motivo.trim(),
                            huellaFija = "anulacion-legacy-$facturaId-$montoPagado"
                        )
                    )
                } else {
                    emptyList()
                }

                val anulacionPlataMap: Map<String, Any>? = if (plataPagada > 0.01) {
                    FacturaContrato.anulacionPlata(
                        decision = if (plataDevolvible > 0.01) respuestaPlata.trim().uppercase() else "CREDITO_PREVIO_NOTAS_CREDITO",
                        monto = if (plataDevolvible > 0.01) plataDevolvible else yaAcreditadoPorNotas,
                        montoTotalPagado = plataPagada,
                        yaAcreditadoPorNotas = yaAcreditadoPorNotas,
                        metodoDevolucion = metodoDevolucion.trim(),
                        referenciaDevolucion = referenciaDevolucion.trim(),
                        fechaLegible = fechaLegible,
                        fechaMs = ahoraMs,
                        usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                        usuarioEmail = usuarioEmail
                    )
                } else null

                val facturaAnulada = FacturaContrato.facturaAnulacion(
                    motivoAnulacion = motivo.trim(),
                    anuladoPorEmail = usuarioEmail,
                    anuladoPorNombre = usuarioNombre,
                    abonos = abonosActualizados,
                    anulacionPlata = anulacionPlataMap
                )
                tx.update(facturaRef, facturaAnulada)

                if (opRef != null && journalData != null) {
                    tx.set(opRef, journalData)
                }

                ResultadoAnulacionFactura(
                    totalDevueltoFisico = totalDevueltoGlobal,
                    totalYaVendido = (totalFacturadoGlobal - totalDevueltoGlobal).coerceAtLeast(0.0),
                    // Sin devolución la mercadería sigue en estante: la orden espera el
                    // comprobante correcto y la pantalla ofrece registrarlo (R3, R14).
                    ordenEsperaComprobante = !conDevolucion && pedidoSnapAnulacion != null && pedidoSnapAnulacion.exists()
                )
            }.await()
            Result.success(resultado)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error anulando factura $facturaId: ${e.message}", e)
            Result.failure(e)
        }
    }
}
