@file:Suppress("UNCHECKED_CAST")

package com.app.administradorfarmadon.inventario.compartido.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.logica.debeLiberarPuntero
import com.app.administradorfarmadon.compras.modelo.esEstadoTerminalPedido
import com.app.administradorfarmadon.compras.modelo.estadoTrasDevolucion
import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.pagadoDevueltoAlCerrar
import com.app.administradorfarmadon.compras.modelo.totalCostoRecibidoTrasDevolucion
import com.app.administradorfarmadon.compras.modelo.totalCostoRecibidoTrasIngreso
import com.app.administradorfarmadon.compras.saldoafavor.datos.SaldoAFavorFirestore
import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CostoLoteCalculator
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.abs

/**
 * Fuente única de verdad para TODO ingreso de mercadería (R1/R3/R8/R10).
 * Reemplaza la duplicación entre PedidoCompraRepository y StockEntryRepository.
 * Un solo runTransaction: producto+lote+stock + kardex + factura INMUTABLE + pedido (si viene pedidoId).
 * Sin arrayUnion en factura — una factura es un papel inmutable, no se edita.
 * Sin conciliar parche — si viene pedidoId es recepción, si no es ingreso suelto.
 */
data class ResultadoAnulacionFactura(
    val totalDevueltoFisico: Double,
    val totalYaVendido: Double
)

class IngresoMercaderiaRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "IngresoMercaderiaRepository"

        /** Redondeo a centavos exactos: los montos guardados jamás arrastran ruido flotante. */
        fun redondear2(valor: Double): Double = Math.round(valor * 100.0) / 100.0
        fun redondear4(valor: Double): Double = Math.round(valor * 10000.0) / 10000.0

        /**
         * Consolidación de ítems por producto + lote + vencimiento (R1/R3):
         * Dos entregas del mismo producto con el mismo lote y vencimiento se consolidan sumando
         * cantidades y costos; si el lote o vencimiento es distinto, permanecen como filas separadas.
         */
        fun consolidarItemsFactura(
            itemsPrevios: List<Map<String, Any>>,
            itemsNuevos: List<Map<String, Any>>
        ): List<Map<String, Any>> {
            val resultado = itemsPrevios.map { it.toMutableMap() }.toMutableList()

            fun claveItemFactura(m: Map<String, Any>): String {
                val pId = (m["productoId"] as? String).orEmpty().trim()
                val lote = (m["loteNumero"] as? String).orEmpty().trim().uppercase()
                val vtoRaw = (m["vencimiento"] as? String).orEmpty().trim()
                val vto = com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper.normalizar(vtoRaw) ?: vtoRaw
                return "$pId|$lote|$vto"
            }

            for (nuevo in itemsNuevos) {
                val claveNueva = claveItemFactura(nuevo)
                val idxExistente = resultado.indexOfFirst { claveItemFactura(it) == claveNueva }
                if (idxExistente >= 0) {
                    val existente = resultado[idxExistente]
                    val cantTotPrev = (existente["cantidadTotal"] as? Number)?.toDouble() ?: 0.0
                    val cantTotNueva = (nuevo["cantidadTotal"] as? Number)?.toDouble() ?: 0.0
                    val cantTotFinal = cantTotPrev + cantTotNueva

                    val cantCompPrev = (existente["cantidadComprada"] as? Number)?.toDouble() ?: 0.0
                    val cantCompNueva = (nuevo["cantidadComprada"] as? Number)?.toDouble() ?: 0.0
                    val cantCompFinal = cantCompPrev + cantCompNueva

                    val bonifPrev = (existente["bonificacionGratis"] as? Number)?.toDouble() ?: 0.0
                    val bonifNueva = (nuevo["bonificacionGratis"] as? Number)?.toDouble() ?: 0.0
                    val bonifFinal = bonifPrev + bonifNueva

                    val costoTotPrev = (existente["costoTotal"] as? Number)?.toDouble() ?: 0.0
                    val costoTotNuevo = (nuevo["costoTotal"] as? Number)?.toDouble() ?: 0.0
                    val costoTotFinal = redondear2(costoTotPrev + costoTotNuevo)

                    val costoUnitFinal = if (cantTotFinal > 0) redondear4(costoTotFinal / cantTotFinal) else ((existente["costoUnitario"] as? Number)?.toDouble() ?: 0.0)

                    existente["cantidadTotal"] = cantTotFinal
                    existente["cantidadComprada"] = cantCompFinal
                    existente["bonificacionGratis"] = bonifFinal
                    existente["costoTotal"] = costoTotFinal
                    existente["costoUnitario"] = costoUnitFinal
                } else {
                    resultado.add(nuevo.toMutableMap())
                }
            }
            return resultado
        }
    }

    private fun crearAbonoRecepcion(
        idRecepcion: String,
        monto: Double,
        metodoPago: String,
        pagos: List<com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle>,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long,
        fechaLegible: String
    ): Map<String, Any> = mapOf(
        "id" to "recepcion-$idRecepcion",
        "fechaLegible" to fechaLegible,
        "fechaMs" to ahoraMs,
        "monto" to monto,
        "metodoPago" to (pagos.firstOrNull()?.metodoPago ?: metodoPago),
        "numeroOperacion" to (pagos.firstOrNull()?.numeroOperacion ?: ""),
        "pagos" to pagos.map { p ->
            mapOf(
                "metodoPago" to p.metodoPago,
                "monto" to p.monto,
                "numeroOperacion" to p.numeroOperacion
            )
        },
        "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
        "usuarioEmail" to usuarioEmail,
        "notas" to if (pagos.isEmpty() && metodoPago.isBlank()) "Pago registrado junto con la recepción"
                else "Pago registrado junto con la recepción: " + pagos.joinToString(" + ") { p ->
                    "${p.metodoPago} ${String.format(java.util.Locale.US, "%.2f", p.monto)}"
                }
    )

    private fun obtenerIds(): Pair<String, String>? {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return null
        return Pair(f, s)
    }

    /**
     * Ingreso atómico. Si pedidoId != null → recepción de pedido (valida saldos, factura obligatoria, acta en pedido).
     * Si pedidoId == null → ingreso directo suelto (S/C permitido, no toca pedidos).
     */
    suspend fun ingresar(
        pedidoId: String? = null,
        numeroFactura: String = "",
        condicionPago: String = "Contado",
        fechaVencimientoPago: String = "",
        fechaEmisionPapel: String = "",
        montoFactura: Double = 0.0,
        montoPagadoEnRecepcion: Double = 0.0,
        metodoPago: String = "",
        pagosRecepcion: List<com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle> = emptyList(),
        saldoAFavorUsado: Double = 0.0,
        items: List<ItemRecepcionEntrega>,
        cerrarConAjuste: Boolean = false,
        usuarioEmail: String = "",
        usuarioNombre: String = "",
        idempotenciaId: String = "",
        stockMinimoNuevoPorProducto: Map<String, Double> = emptyMap(),
        proveedorIdFactura: String = "",
        proveedorNombreFactura: String = "",
        rucProveedorFactura: String = "",
        notasActa: String = "",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            obtenerIds() ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        }
        val (farmaciaId, sucursalId) = ids

        val esRecepcionPedido = !pedidoId.isNullOrBlank()
        val numFacturaLimpio = numeroFactura.trim().uppercase()

        // Validaciones raíz — antes de tocar Firestore
        if (numFacturaLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("El número de comprobante no puede estar vacío. Escribe el número de factura o 'S/C' si ingresa sin comprobante."))
        }
        if (fechaEmisionPapel.trim().isNotBlank()) {
            val fechaPapelLimpia = fechaEmisionPapel.trim()
            try {
                val sdfVerif = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
                    isLenient = false
                    timeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria()
                }
                val datePapel = sdfVerif.parse(fechaPapelLimpia)
                val msPapel = datePapel?.time ?: 0L
                val calHoyLima = Calendar.getInstance(com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria()).apply {
                    timeInMillis = HoraServidor.ahoraMs()
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                val finDeHoyMs = calHoyLima.timeInMillis
                if (msPapel > finDeHoyMs) {
                    return Result.failure(IllegalArgumentException("La fecha de emisión del documento ($fechaPapelLimpia) no puede ser posterior a la fecha de hoy."))
                }
            } catch (e: Exception) {
                return Result.failure(IllegalArgumentException("La fecha de emisión '$fechaPapelLimpia' debe tener formato válido dd/MM/yyyy."))
            }
        }
        val itemsConIngreso = items.filter { it.cantidadTotal > 0 }
        if (itemsConIngreso.isEmpty()) {
            return Result.failure(IllegalArgumentException("No llegaron unidades en esta recepción. Si nada llegó, CANCELA o DESCARTA la orden; no se puede asentar un ingreso vacío."))
        }
        val hayDineroSinFactura = montoPagadoEnRecepcion > 0.01 || pagosRecepcion.isNotEmpty() || saldoAFavorUsado > 0.01
        if ((numFacturaLimpio == "S/C" || numFacturaLimpio.startsWith("S/C")) && hayDineroSinFactura) {
            return Result.failure(IllegalArgumentException(
                "Ingreso S/C sin comprobante no puede tener pagos registrados ni saldo a favor. Registra el número de factura para pagar o deja el pago en 0.00."
            ))
        }
        // El regalo solo acompaña una compra YA recibida. Si el pedido no ha recibido
        // nada, un ingreso solo de REG no tiene sentido (¿regalo de qué?). La regla
        // completa (¿hay recibido?) se revalida dentro de la transacción con el saldo fresco.
        for (item in itemsConIngreso) {
            if (item.loteNumero.trim().isBlank()) return Result.failure(IllegalArgumentException("El lote para '${item.productoNombre}' es obligatorio."))
            if (item.cantidadComprada > 0 && item.costoUnitarioReal <= 0.0) return Result.failure(IllegalArgumentException("El producto '${item.productoNombre}' necesita un costo unitario real mayor a 0. Mercadería sin costo no se asienta."))
            val vtoNorm = FechaVencimientoHelper.normalizar(item.vencimiento.trim()) ?: item.vencimiento.trim()
            if (vtoNorm.isBlank()) return Result.failure(IllegalArgumentException("La fecha de vencimiento para '${item.productoNombre}' es obligatoria (formato MM/AAAA)."))
            val dias = FechaVencimientoHelper.diasHastaVencer(vtoNorm)
                ?: return Result.failure(IllegalArgumentException("La fecha de vencimiento '${item.vencimiento}' para '${item.productoNombre}' no es válida."))
            if (dias <= 0) return Result.failure(IllegalArgumentException("La fecha de vencimiento '${item.vencimiento}' para '${item.productoNombre}' ya está vencida."))
        }

        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
            val ahoraMs = HoraServidor.ahoraMs()
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val fechaLegible = sdf.format(Date(ahoraMs))
            val cleanFacturaNumero = numFacturaLimpio.replace("/", "-").replace(" ", "_")
            val idEntregaFinal = if (idempotenciaId.isNotBlank()) idempotenciaId.trim() else UUID.randomUUID().toString()

            // Para factura inmutable: id = proveedorKey__numero. Si existe, no se edita — se rechaza.
            // Proveedor para factura viene del pedido (recepción) o del primer item (directo). Se resuelve dentro de tx.

            db.runTransaction { tx ->
                // ── Pedido (si es recepción) ──
                val pedidoRef = if (esRecepcionPedido) tiendaRef.collection("pedidos_compra").document(pedidoId.orEmpty()) else null
                val pedidoSnap = pedidoRef?.let { tx.get(it) }
                var proveedorIdTx = ""
                var proveedorNombreTx = ""
                var proveedorRucTx = ""
                var currentItemsRaw: List<Map<String, Any>> = emptyList()
                var pedidoEstadoActual = ""
                var recepcionesPrevias: List<Map<String, Any>> = emptyList()
                var punteroRef: com.google.firebase.firestore.DocumentReference? = null
                var punteroSnap: com.google.firebase.firestore.DocumentSnapshot? = null
                val esFacturaFormal = numFacturaLimpio != "S/C" && !numFacturaLimpio.startsWith("S/C")

                if (esRecepcionPedido) {
                    if (pedidoSnap == null || !pedidoSnap.exists()) throw IllegalStateException("La orden de compra no existe en la sucursal actual.")
                    val rawEstado = pedidoSnap.getString("estado")?.trim()
                    if (rawEstado.isNullOrBlank()) {
                        throw IllegalStateException("La orden no tiene estado legible; no se asienta nada.")
                    }
                    pedidoEstadoActual = rawEstado
                    if (!com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido.puedeRecibir(pedidoEstadoActual)) {
                        val msj = when (pedidoEstadoActual) {
                            "CANCELADO" -> "La orden fue CANCELADA por otro usuario mientras preparabas la recepción. No se asentó nada."
                            "RECIBIDO" -> "Esta orden ya fue RECIBIDA por completo por otro usuario en otra terminal. No se puede duplicar el ingreso."
                            "COMPLETADA_AJUSTE" -> "Esta orden ya fue CERRADA con ajuste por otro usuario en otra terminal."
                            else -> "Esta orden no permite recibir mercadería en su estado actual ($pedidoEstadoActual)."
                        }
                        throw IllegalStateException(msj)
                    }
                    @Suppress("UNCHECKED_CAST")
                    currentItemsRaw = (pedidoSnap.get("items") as? List<Map<String, Any>>) ?: emptyList()
                    val saldosFrescos = currentItemsRaw.associate { raw ->
                        val pedida = (raw["cantidad"] as? Number)?.toInt() ?: 0
                        val recibida = (raw["cantidadRecibida"] as? Number)?.toInt() ?: 0
                        (raw["productoId"] as? String ?: "") to (pedida - recibida)
                    }
                    @Suppress("UNCHECKED_CAST")
                    val itemsPedRaw = currentItemsRaw
                    val algunaRecibida = itemsPedRaw.any {
                        ((it["cantidadRecibida"] as? Number)?.toInt() ?: 0) > 0
                    }
                    if (esRecepcionPedido && itemsConIngreso.all { it.cantidadComprada == 0 } && !algunaRecibida) {
                        throw IllegalArgumentException("Los regalos acompañan una compra: el pedido todavía no ha recibido nada. Incluye al menos una unidad comprada.")
                    }
                    for (item in itemsConIngreso) {
                        val esAdicional = item.esAdicional || !saldosFrescos.containsKey(item.productoId)
                        if (esAdicional) {
                            // Ítem adicional facturado por el proveedor pero que no estaba en la orden original
                            continue
                        }
                        val saldo = saldosFrescos[item.productoId] ?: 0
                        if (item.cantidadTotal > 0 && saldo <= 0 && !(item.cantidadComprada == 0 && item.bonificacionGratis > 0)) throw IllegalArgumentException("'${item.productoNombre}' ya está COMPLETO en esta orden. No puede recibir más unidades compradas (evita duplicar stock). Si es regalo, ponlo solo en REG.")
                        if (item.cantidadComprada > saldo) throw IllegalArgumentException("'${item.productoNombre}' solo quedan $saldo por recibir. Ingresaste ${item.cantidadComprada} compradas. Si ${item.cantidadComprada - saldo} son de regalo, ponlas en REG no en CANT.")
                    }

                    @Suppress("UNCHECKED_CAST")
                    recepcionesPrevias = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>) ?: emptyList()
                    if (recepcionesPrevias.any { (it["id"] as? String) == idEntregaFinal }) return@runTransaction
                    proveedorIdTx = pedidoSnap.getString("proveedorId") ?: ""
                    proveedorNombreTx = pedidoSnap.getString("proveedorNombre") ?: ""
                    proveedorRucTx = pedidoSnap.getString("proveedorRuc") ?: ""
                    punteroRef = FarmadonPaths.ordenViva(db, farmaciaId, sucursalId, proveedorIdTx, proveedorNombreTx)
                    punteroSnap = tx.get(punteroRef)
                } else {
                    // Directo suelto — proveedor viene de los params de factura
                    proveedorIdTx = proveedorIdFactura.trim()
                    proveedorNombreTx = proveedorNombreFactura.trim()
                    proveedorRucTx = rucProveedorFactura.trim()
                    if (proveedorNombreTx.isBlank() || com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(proveedorNombreTx)) {
                        throw IllegalArgumentException("Selecciona un proveedor real con documento fiscal de empresa para asentar el ingreso.")
                    }
                    val paisIng = try {
                        com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso
                    } catch (_: Exception) { "" }
                    if (esFacturaFormal && !com.app.administradorfarmadon.compartido.logica.ConfigNacional.esDocumentoEmpresa(proveedorRucTx.filter { it.isDigit() }, paisIng)) {
                        throw IllegalArgumentException("Un comprobante formal ($numFacturaLimpio) exige el documento fiscal de empresa del proveedor (${com.app.administradorfarmadon.compartido.logica.ConfigNacional.descripcionDocs(paisIng)}).")
                    }
                }

                var facturaRef: com.google.firebase.firestore.DocumentReference? = null
                var facturaSnapExists = false
                var effectiveFacturaId: String? = null
                var esReusoFactura = false
                var facturaSnapReuso: com.google.firebase.firestore.DocumentSnapshot? = null
                var provKey = ""
                if (esFacturaFormal) {
                    provKey = when {
                        proveedorIdTx.isNotBlank() -> proveedorIdTx.trim()
                        proveedorNombreTx.isNotBlank() -> proveedorNombreTx.trim().uppercase().replace("/", "-").replace(" ", "_").replace(".", "__DOT__")
                        else -> ""
                    }
                    effectiveFacturaId = if (provKey.isNotBlank()) "${provKey}__${cleanFacturaNumero}" else cleanFacturaNumero
                    facturaRef = tiendaRef.collection("compras_facturas").document(effectiveFacturaId)
                    val snap = tx.get(facturaRef)
                    facturaSnapExists = snap.exists()
                    if (facturaSnapExists) {
                        val existentePedidoId = snap.getString("pedidoId") ?: ""
                        val esMismoPedido = esRecepcionPedido && existentePedidoId.isNotBlank() && existentePedidoId == pedidoId
                        if (esMismoPedido) {
                            // Misma factura para entrega parcial del mismo pedido: el papel no se
                            // reescribe; los pagos de esta entrega se anexan como abonos (append-only).
                            esReusoFactura = true
                            facturaSnapExists = false
                            facturaSnapReuso = snap
                        } else {
                            throw IllegalArgumentException("La factura $numFacturaLimpio ya fue registrada para ${if (provKey.isNotBlank()) proveedorNombreTx else "este proveedor"}. Usa un número nuevo.")
                        }
                    }
                    // Legacy fallback: si no existe con prefijo pero existe sin prefijo y mismo proveedor, también es duplicado
                    if (!esReusoFactura && !facturaSnapExists && provKey.isNotBlank()) {
                        val legacyRef = tiendaRef.collection("compras_facturas").document(cleanFacturaNumero)
                        if (legacyRef != facturaRef) {
                            val legSnap = tx.get(legacyRef)
                            if (legSnap.exists()) {
                                val legProvId = legSnap.getString("proveedorId") ?: ""
                                val legProvNombre = legSnap.getString("proveedorNombre") ?: ""
                                val legPedidoId = legSnap.getString("pedidoId") ?: ""
                                val same = (legProvId.isNotBlank() && legProvId == proveedorIdTx) || legProvNombre.trim().equals(proveedorNombreTx.trim(), ignoreCase = true)
                                if (same) {
                                    val esMismoPedidoLegacy = esRecepcionPedido && legPedidoId.isNotBlank() && legPedidoId == pedidoId
                                    if (esMismoPedidoLegacy) {
                                        // Factura legada (id sin prefijo) de ESTE pedido: es el mismo papel.
                                        // Se reutiliza para anexar pagos como abonos; si no, la plata de esta
                                        // entrega quedaría sin asiento (datos a medias).
                                        facturaRef = legacyRef
                                        effectiveFacturaId = legacyRef.id
                                        esReusoFactura = true
                                        facturaSnapExists = false
                                        facturaSnapReuso = legSnap
                                    } else {
                                        throw IllegalArgumentException("La factura $numFacturaLimpio ya existe (registro legado) para $proveedorNombreTx. Usa número nuevo.")
                                    }
                                }
                            }
                        }
                    }
                }

                // ══ FASE DE LECTURAS (Firestore: TODAS las lecturas antes de cualquier escritura) ══
                // Foto fresca de CADA producto de la recepción (con 2+ productos, leer dentro
                // del bucle de escrituras abortaría la transacción entera: "reads before writes").
                val productoSnaps = HashMap<String, com.google.firebase.firestore.DocumentSnapshot>(itemsConIngreso.size)
                for (item in itemsConIngreso) {
                    if (productoSnaps.containsKey(item.productoId)) continue
                    val snapProducto = tx.get(tiendaRef.collection("inventario").document(item.productoId))
                    if (!snapProducto.exists()) throw IllegalStateException("El producto '${item.productoNombre}' (ID: ${item.productoId}) no existe en inventario.")
                    productoSnaps[item.productoId] = snapProducto
                }
                // Foto fresca del saldo a favor SI se va a descontar en esta operación.
                val saldoSnap = if (saldoAFavorUsado > 0.01) {
                    if (proveedorIdTx.isBlank()) throw IllegalStateException("La factura no tiene proveedor vinculado; no se puede aplicar el saldo a favor.")
                    tx.get(SaldoAFavorFirestore.refSaldo(db, farmaciaId, sucursalId, proveedorIdTx))
                } else null

                // ── 1. Actualizar cada producto + kardex (fase de escrituras) ──
                val itemsFacturaList = mutableListOf<Map<String, Any>>()
                var totalCostoCalculado = 0.0
                // ACUMULADOR POR PRODUCTO (R3, cero pérdida): una misma recepción puede
                // traer el MISMO producto en 2+ lotes distintos. Cada fila debe partir
                // del mapa YA mutado por la fila anterior — si cada una arrancara de la
                // foto original, la segunda fila BORRARÍA el lote de la primera al
                // sobrescribir el campo "lotes".
                val lotesAcumuladosPorProducto = HashMap<String, MutableMap<Any?, Any?>>()

                for (item in itemsConIngreso) {
                    val productRef = tiendaRef.collection("inventario").document(item.productoId)
                    val productSnap = productoSnaps[item.productoId]
                        ?: throw IllegalStateException("No se pudo leer el producto '${item.productoNombre}' dentro de la operación.")
                    val movimientoId = UUID.randomUUID().toString()
                    val movimientoRef = tiendaRef.collection("movimientos").document(movimientoId)
                    val cleanLoteKey = FechaVencimientoHelper.llaveLote(item.loteNumero)
                    val currentLotes = lotesAcumuladosPorProducto.getOrPut(item.productoId) {
                        @Suppress("UNCHECKED_CAST")
                        ((productSnap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>())
                    }
                    val resLote = FechaVencimientoHelper.resolverLote(currentLotes, item.loteNumero)
                    val keyLoteDestino = resLote?.first ?: cleanLoteKey
                    val loteActualData = resLote?.second as? Map<*, *>
                    val cantidadLoteAnterior = (loteActualData?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                    val nuevaCantidadLote = (cantidadLoteAnterior + item.cantidadTotal).coerceAtLeast(0.0)
                    val cantBloqueadaExistente = (loteActualData?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0
                    val motivoBloqueoExistente = loteActualData?.get("motivoBloqueo") as? String
                    val estadoSanitarioExistente = loteActualData?.get("estadoSanitario") as? String
                    val vencimientoOriginalRaw = (loteActualData?.get("vencimiento") as? String)?.takeIf { it.isNotBlank() }
                    val vencimientoOriginal = vencimientoOriginalRaw?.let { FechaVencimientoHelper.normalizar(it) } ?: vencimientoOriginalRaw
                    val vencimientoNormalizado = FechaVencimientoHelper.normalizar(item.vencimiento.trim()) ?: item.vencimiento.trim()
                    if (loteActualData != null && vencimientoOriginal != null && vencimientoOriginal.isNotBlank() && vencimientoNormalizado.isNotBlank() && vencimientoOriginal != vencimientoNormalizado) {
                        throw IllegalArgumentException("El lote ${item.loteNumero.trim().uppercase()} ya existe con vencimiento $vencimientoOriginal. Ingresaste $vencimientoNormalizado.")
                    }
                    val vencimientoFinalLote = vencimientoOriginal ?: vencimientoNormalizado
                    val costoTotalItem = if (item.costoTotalReal > 0) item.costoTotalReal else item.cantidadComprada * item.costoUnitarioReal
                    val costoUnitarioAnterior = (loteActualData?.get("costoUnitario") as? Number)?.toDouble() ?: 0.0
                    val resCosto = CostoLoteCalculator.calcular(
                        cantidadDisponibleAnterior = cantidadLoteAnterior,
                        cantidadBloqueadaAnterior = cantBloqueadaExistente,
                        costoUnitarioAnterior = costoUnitarioAnterior,
                        cantidadTotalNueva = item.cantidadTotal.toDouble(),
                        cantidadCompradaNueva = item.cantidadComprada.toDouble(),
                        costoTotalNuevo = costoTotalItem,
                        costoUnitarioNuevo = item.costoUnitarioReal
                    )
                    val costoUnitarioFinalLote = resCosto.costoUnitarioFinal
                    val costoTotalFinalLote = resCosto.costoTotalFinal
                    totalCostoCalculado += costoTotalItem
                    val proveedorOriginal = (loteActualData?.get("proveedor") as? String)?.takeIf { it.isNotBlank() }
                    val proveedorIdOriginal = (loteActualData?.get("proveedorId") as? String)?.takeIf { it.isNotBlank() }
                    val facturaOriginal = (loteActualData?.get("factura") as? String)?.takeIf { it.isNotBlank() }
                    @Suppress("UNCHECKED_CAST")
                    val historialEntradas = (loteActualData?.get("entradas") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                    historialEntradas.add(
                        mapOf(
                            "fechaLegible" to fechaLegible,
                            "fechaMs" to ahoraMs,
                            "proveedorNombre" to (if (esRecepcionPedido) proveedorNombreTx else proveedorIdTx.ifBlank { proveedorNombreTx }),
                            "proveedorId" to proveedorIdTx,
                            "factura" to numFacturaLimpio.ifBlank { "S/C" },
                            "cantidad" to item.cantidadTotal.toDouble(),
                            "costoUnitario" to item.costoUnitarioReal
                        )
                    )
                    val loteFinalData = mutableMapOf<String, Any>(
                        "numero" to item.loteNumero.trim().uppercase(),
                        "loteId" to FechaVencimientoHelper.llaveLote(item.loteNumero),
                        "vencimiento" to vencimientoFinalLote,
                        "cantidad" to nuevaCantidadLote,
                        "proveedor" to (proveedorOriginal ?: proveedorNombreTx),
                        "proveedorId" to (proveedorIdOriginal ?: proveedorIdTx),
                        "factura" to (facturaOriginal ?: numFacturaLimpio.ifBlank { "S/C" }),
                        "ultimaEntradaProveedor" to (if (esRecepcionPedido) proveedorNombreTx else proveedorNombreTx),
                        "entradas" to historialEntradas,
                        "costoCompra" to costoTotalFinalLote,
                        "costoUnitario" to costoUnitarioFinalLote,
                        "ultimaEntrada" to Timestamp(Date(ahoraMs))
                    )
                    if (cantBloqueadaExistente > 0) loteFinalData["cantidadBloqueada"] = cantBloqueadaExistente
                    if (!motivoBloqueoExistente.isNullOrBlank()) loteFinalData["motivoBloqueo"] = motivoBloqueoExistente
                    if (!estadoSanitarioExistente.isNullOrBlank()) loteFinalData["estadoSanitario"] = estadoSanitarioExistente
                    // Preservar la trazabilidad sanitaria y el nacimiento real del lote:
                    // si un lote ya vendió, esa verdad no puede perderse al recibir más unidades.
                    (loteActualData?.get("ventasRegistradas") as? Number)?.let { loteFinalData["ventasRegistradas"] = it.toDouble() }
                    loteActualData?.get("fechaIngreso")?.let { loteFinalData["fechaIngreso"] = it }
                    loteActualData?.get("createdAt")?.let { loteFinalData["createdAt"] = it }
                    if (loteActualData == null) loteFinalData["fechaIngreso"] = Timestamp(Date(ahoraMs))
                    currentLotes[keyLoteDestino] = loteFinalData
                    val nuevoStockDisponible = currentLotes.values.sumOf { (it as? Map<*, *>)?.get("cantidad") as? Double ?: (it as? Map<*, *>)?.get("cantidad")?.let { n -> (n as? Number)?.toDouble() } ?: 0.0 }
                    val nuevoStockTotal = currentLotes.values.sumOf {
                        val d = it as? Map<*, *>
                        val cDisp = (d?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                        val cBloq = (d?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0
                        cDisp + cBloq
                    }
                    val vencimientoMasCercano = FechaVencimientoHelper.vencimientoMasCercano(currentLotes)
                    val productUpdates = mutableMapOf<String, Any>(
                        "lotes" to currentLotes,
                        "stock" to nuevoStockDisponible,
                        "stockTotal" to nuevoStockTotal,
                        "vencimientoMasCercano" to vencimientoMasCercano,
                        "actualizadoEl" to FieldValue.serverTimestamp(),
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    )
                    ActividadProductoHelper.aplicarMarcaActividad(productUpdates)
                    val lotesParaCosto = currentLotes.values.mapNotNull { it as? Map<*, *> }
                    val totalFisicoLotes = lotesParaCosto.sumOf { l ->
                        val disp = (l["cantidad"] as? Number)?.toDouble() ?: 0.0
                        val bloq = (l["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                        disp + bloq
                    }
                    val costoPonderadoLotes = lotesParaCosto.sumOf { l ->
                        val disp = (l["cantidad"] as? Number)?.toDouble() ?: 0.0
                        val bloq = (l["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                        val costUn = (l["costoUnitario"] as? Number)?.toDouble() ?: 0.0
                        (disp + bloq) * costUn
                    }
                    if (totalFisicoLotes > 0.0 && costoPonderadoLotes > 0.0) {
                        productUpdates["precioCompra"] = redondear2(costoPonderadoLotes / totalFisicoLotes)
                    } else if (item.costoUnitarioReal > 0.0) {
                        productUpdates["precioCompra"] = redondear2(item.costoUnitarioReal)
                    }
                    // Stock mínimo solo si se pidió y el servidor aún no tiene
                    val stockMinimoNuevo = stockMinimoNuevoPorProducto[item.productoId] ?: 0.0
                    if (stockMinimoNuevo >= 1.0) {
                        val minimoEnServidor = productSnap.getDouble("stockMinimo") ?: productSnap.getDouble("stockMinimoBase") ?: 0.0
                        if (minimoEnServidor <= 0.0) {
                            productUpdates["stockMinimo"] = stockMinimoNuevo
                            productUpdates["stockMinimoBase"] = stockMinimoNuevo
                        }
                    }
                    // Auto-vinculación profesional: si el producto nació sin proveedor (vacío honesto R12),
                    // el primer ingreso que lo trae lo deja atado para el próximo pedido. Cero trabajo extra.
                    // Si ya tiene proveedor, se respeta (no pisa).
                    val provActual = productSnap.getString("proveedor") ?: productSnap.getString("proveedorNombre") ?: productSnap.getString("proveedorBaseNombre") ?: ""
                    val provEsPlaceholder = provActual.isBlank() || listOf("N/A", "NA", "Genérico", "Sin asignar", "Sin Asignar")
                        .any { it.equals(provActual.trim(), ignoreCase = true) }
                    val esVacio = provEsPlaceholder
                    if (esVacio && proveedorNombreTx.isNotBlank()) {
                        productUpdates["proveedor"] = proveedorNombreTx
                        productUpdates["proveedorNombre"] = proveedorNombreTx
                        if (proveedorIdTx.isNotBlank()) productUpdates["proveedorId"] = proveedorIdTx
                    }
                    tx.update(productRef, productUpdates)
                    // Kardex
                    val kardexProveedor = proveedorNombreTx
                    val kardexFactura = numFacturaLimpio.ifBlank { "S/C" }
                    val motivoKardex = if (esRecepcionPedido) {
                        "Recepción de orden ${pedidoId.orEmpty()} (Comprobante $kardexFactura)"
                    } else {
                        "Ingreso por compra (Comprobante $kardexFactura)"
                    }
                    val detalleNotas = if (item.factorContenido > 1.0) {
                        "Ingreso por compra: ${item.cantidadComprada + item.bonificacionGratis} ${item.presentacion} → ${item.cantidadTotal} und. de estante (1 ${item.presentacion} = ${item.factorContenido.toInt()} de contenido)"
                    } else if (item.bonificacionGratis > 0) {
                        "Compradas: ${item.cantidadComprada} · Regalo/Bonificación: ${item.bonificacionGratis}"
                    } else {
                        "Compra de ${item.cantidadComprada} ${item.presentacion}"
                    }
                    val movimientoData = mapOf(
                        "id" to movimientoId,
                        "tipo" to if (esRecepcionPedido || numFacturaLimpio.isNotBlank()) "ENTRADA_COMPRA" else "INVENTARIO_INICIAL",
                        "productoId" to item.productoId,
                        "productoNombre" to item.productoNombre,
                        "empaque" to item.presentacion,
                        "empaqueComercial" to item.presentacion,
                        "cantidad" to item.cantidadTotal.toDouble(),
                        "cantidadTotal" to item.cantidadTotal.toDouble(),
                        "cantidadComercial" to item.cantidadComprada.toDouble(),
                        "cantidadComprada" to item.cantidadComprada.toDouble(),
                        "bonificacionGratis" to item.bonificacionGratis.toDouble(),
                        "costoTotal" to costoTotalItem,
                        "costoUnitario" to item.costoUnitarioReal,
                        "loteNumero" to item.loteNumero.trim().uppercase(),
                        "vencimiento" to vencimientoFinalLote,
                        "esLoteExistente" to (loteActualData != null),
                        "proveedorNombre" to kardexProveedor,
                        "facturaNumero" to kardexFactura,
                        "referenciaNumero" to kardexFactura,
                        "condicionPago" to condicionPago,
                        "usuarioEmail" to usuarioEmail,
                        "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                        "pedidoId" to (pedidoId ?: ""),
                        "origen" to if (esRecepcionPedido) "RECEPCION_PEDIDO" else "INGRESO_DIRECTO",
                        "motivo" to motivoKardex,
                        "notas" to detalleNotas,
                        "fecha" to FieldValue.serverTimestamp(),
                        "fechaMs" to ahoraMs
                    )
                    tx.set(movimientoRef, movimientoData)
                    itemsFacturaList.add(
                        mapOf(
                            "productoId" to item.productoId,
                            "productoNombre" to item.productoNombre,
                            "empaque" to item.presentacion,
                            "loteNumero" to item.loteNumero.trim().uppercase(),
                            "vencimiento" to vencimientoFinalLote,
                            "cantidadTotal" to item.cantidadTotal.toDouble(),
                            "cantidadComprada" to item.cantidadComprada.toDouble(),
                            "bonificacionGratis" to item.bonificacionGratis.toDouble(),
                            "costoTotal" to costoTotalItem,
                            "costoUnitario" to item.costoUnitarioReal
                        )
                    )
                }

                // ── 2. Factura inmutable ──
                if (esFacturaFormal && effectiveFacturaId != null && facturaRef != null && !facturaSnapExists) {
                    val saldoUsado = saldoAFavorUsado.coerceAtLeast(0.0)
                    val hayPagoNuevo = montoPagadoEnRecepcion > 0.01 || saldoUsado > 0.01 || pagosRecepcion.isNotEmpty()

                    if (esReusoFactura) {
                        // Entrega parcial de la MISMA factura: el papel ya existe y no se reescribe.
                        // Los pagos reales de esta entrega se anexan como abonos (append-only),
                        // igual que en Cuentas por Pagar; el saldo a favor se descuenta del proveedor.
                        val snapFact = facturaSnapReuso
                            ?: throw IllegalStateException("La factura $numFacturaLimpio no se pudo leer dentro de la operación. No se asentó nada; intenta de nuevo.")
                        if (!snapFact.exists()) throw IllegalStateException("La factura $numFacturaLimpio ya no existe; no se pudo registrar esta entrega. Regístrala desde Cuentas por Pagar.")
                        if ((snapFact.getString("estadoPago") ?: "").equals("ANULADA", ignoreCase = true)) {
                            throw IllegalStateException("La factura $numFacturaLimpio fue ANULADA. No se puede recibir ni pagar sobre una factura anulada: usa un número de factura nuevo para esta entrega.")
                        }
                        @Suppress("UNCHECKED_CAST")
                        val abonosPrevios = (snapFact.get("abonos") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                        val montoTotalFactura = snapFact.getDouble("montoTotal") ?: snapFact.getDouble("montoAcumulado") ?: montoFactura
                        val montoPagadoPrevio = snapFact.getDouble("montoPagado") ?: abonosPrevios.sumOf { (it["monto"] as? Number)?.toDouble() ?: 0.0 }
                        val abonosNuevos = mutableListOf<Map<String, Any>>()
                        if (hayPagoNuevo) {
                            val pagosFinales = if (pagosRecepcion.isNotEmpty()) pagosRecepcion
                                else if (montoPagadoEnRecepcion > 0.0) listOf(
                                    com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle(
                                        metodoPago = metodoPago,
                                        monto = montoPagadoEnRecepcion
                                    )
                                ) else emptyList()
                            if (pagosFinales.isNotEmpty() && kotlin.math.abs(pagosFinales.sumOf { it.monto } - montoPagadoEnRecepcion) > 0.01) {
                                throw IllegalArgumentException("La distribución del pago no cuadra con el monto registrado.")
                            }
                            if (montoPagadoEnRecepcion > 0.0) {
                                abonosNuevos.add(crearAbonoRecepcion(
                                    idRecepcion = idempotenciaId.ifBlank { UUID.randomUUID().toString() },
                                    monto = montoPagadoEnRecepcion,
                                    metodoPago = metodoPago,
                                    pagos = pagosFinales,
                                    usuarioNombre = usuarioNombre,
                                    usuarioEmail = usuarioEmail,
                                    ahoraMs = ahoraMs,
                                    fechaLegible = fechaLegible
                                ))
                            }
                            if (saldoUsado > 0.0) {
                                abonosNuevos.add(SaldoAFavorFirestore.crearAbonoSaldoAFavor(
                                    id = UUID.randomUUID().toString(),
                                    monto = saldoUsado,
                                    facturaNumero = numFacturaLimpio,
                                    motivo = "Saldo a favor aplicado en recepción de $numFacturaLimpio",
                                    usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                                    usuarioEmail = usuarioEmail,
                                    ahoraMs = ahoraMs,
                                    fechaLegible = fechaLegible
                                ))
                            }
                            if (saldoUsado > 0.0) {
                                if (proveedorIdTx.isBlank()) throw IllegalStateException("La factura no tiene proveedor vinculado; no se puede aplicar el saldo a favor.")
                                SaldoAFavorFirestore.aplicarEnTransaccion(
                                    tx = tx,
                                    refSaldo = SaldoAFavorFirestore.refSaldo(db, farmaciaId, sucursalId, proveedorIdTx),
                                    saldoAUsar = saldoUsado,
                                    facturaId = effectiveFacturaId,
                                    facturaNumero = numFacturaLimpio,
                                    motivo = "Saldo a favor aplicado en recepción de $numFacturaLimpio",
                                    usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                                    usuarioEmail = usuarioEmail,
                                    ahoraMs = ahoraMs,
                                    fechaLegible = fechaLegible,
                                    saldoSnapshot = saldoSnap
                                )
                            }
                        }
                        val totalPagadoNuevo = montoPagadoPrevio + (if (hayPagoNuevo) montoPagadoEnRecepcion.coerceAtLeast(0.0) + saldoUsado else 0.0)
                        if (totalPagadoNuevo > montoTotalFactura + 0.01) {
                            throw IllegalArgumentException("El pago supera el total de la factura $numFacturaLimpio.")
                        }
                        val nuevoEstado = when {
                            totalPagadoNuevo >= montoTotalFactura - 0.01 -> "PAGADA"
                            totalPagadoNuevo > 0.01 -> "ABONADO_PARCIAL"
                            else -> snapFact.getString("estadoPago") ?: "PENDIENTE"
                        }
                        // El papel cubre TODAS sus entregas: se consolidan los ítems sumando cantidades
                        // y costos por producto + lote + vencimiento (R1/R3). Si el lote o vencimiento
                        // difiere, se mantienen como filas separadas para no destruir la verdad de lotes.
                        @Suppress("UNCHECKED_CAST")
                        val itemsPreviosRaw = (snapFact.get("items") as? List<Map<String, Any>>) ?: emptyList()
                        val itemsPrevios = consolidarItemsFactura(itemsPreviosRaw, itemsFacturaList)

                        val acumPrevio = snapFact.getDouble("montoAcumulado") ?: 0.0
                        val acumNuevo = redondear2((acumPrevio + totalCostoCalculado).coerceAtMost(montoTotalFactura))
                        tx.update(
                            facturaRef,
                            mapOf(
                                "abonos" to abonosPrevios + abonosNuevos,
                                "montoPagado" to totalPagadoNuevo,
                                "estadoPago" to nuevoEstado,
                                "items" to itemsPrevios,
                                "montoAcumulado" to acumNuevo,
                                "actualizadoEl" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        // ── CREACIÓN: factura nueva (una sola vez, inmutable) ──
                        val montoTotalDoc = if (montoFactura > 0) montoFactura else redondear2(totalCostoCalculado)

                        // Pago mixto real de la recepción: porciones + saldo a favor.
                        val pagosFinales = if (pagosRecepcion.isNotEmpty()) pagosRecepcion
                            else if (montoPagadoEnRecepcion > 0.0) listOf(
                                com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle(
                                    metodoPago = metodoPago,
                                    monto = montoPagadoEnRecepcion
                                )
                            ) else emptyList()
                        if (pagosFinales.isNotEmpty() && kotlin.math.abs(pagosFinales.sumOf { it.monto } - montoPagadoEnRecepcion) > 0.01) {
                            throw IllegalArgumentException("La distribución del pago no cuadra con el monto registrado.")
                        }
                        val totalPagado = montoPagadoEnRecepcion.coerceAtLeast(0.0) + saldoUsado
                        if (totalPagado > montoTotalDoc + 0.01) {
                            throw IllegalArgumentException("El pago registrado supera el total de la factura.")
                        }
                        // Contado = se paga completo al recibir. Jamás una factura "PAGADA" sin plata registrada.
                        if (condicionPago.contains("Contado", ignoreCase = true) && totalPagado < montoTotalDoc - 0.01) {
                            throw IllegalArgumentException(
                                "Factura al contado: registra el pago completo al recibir (faltan " +
                                    String.format(java.util.Locale.US, "%.2f", (montoTotalDoc - totalPagado)) +
                                    "). Si se pagará después, elige Crédito."
                            )
                        }
                        val estadoPago = when {
                            totalPagado <= 0.01 -> "PENDIENTE"
                            totalPagado >= montoTotalDoc - 0.01 -> "PAGADA"
                            else -> "ABONADO_PARCIAL"
                        }

                        val abonosNuevos = mutableListOf<Map<String, Any>>()
                        if (montoPagadoEnRecepcion > 0.0) {
                            abonosNuevos.add(crearAbonoRecepcion(
                                idRecepcion = idempotenciaId.ifBlank { UUID.randomUUID().toString() },
                                monto = montoPagadoEnRecepcion,
                                metodoPago = metodoPago,
                                pagos = pagosFinales,
                                usuarioNombre = usuarioNombre,
                                usuarioEmail = usuarioEmail,
                                ahoraMs = ahoraMs,
                                fechaLegible = fechaLegible
                            ))
                        }
                        if (saldoUsado > 0.0) {
                            abonosNuevos.add(SaldoAFavorFirestore.crearAbonoSaldoAFavor(
                                id = UUID.randomUUID().toString(),
                                monto = saldoUsado,
                                facturaNumero = numFacturaLimpio,
                                motivo = "Saldo a favor aplicado en la recepción",
                                usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                                usuarioEmail = usuarioEmail,
                                ahoraMs = ahoraMs,
                                fechaLegible = fechaLegible
                            ))
                        }

                        // El saldo a favor SOLO se descuenta aquí, al guardar la recepción
                        // (nunca al tocar el interruptor). Si el proveedor ya no tiene saldo,
                        // la transacción aborta y no se asienta nada.
                        if (saldoUsado > 0.0) {
                            if (proveedorIdTx.isBlank()) throw IllegalStateException("La factura no tiene proveedor vinculado; no se puede aplicar el saldo a favor.")
                            SaldoAFavorFirestore.aplicarEnTransaccion(
                                tx = tx,
                                refSaldo = SaldoAFavorFirestore.refSaldo(db, farmaciaId, sucursalId, proveedorIdTx),
                                saldoAUsar = saldoUsado,
                                facturaId = effectiveFacturaId,
                                facturaNumero = numFacturaLimpio,
                                motivo = "Saldo a favor aplicado en la recepción",
                                usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                                usuarioEmail = usuarioEmail,
                                ahoraMs = ahoraMs,
                                fechaLegible = fechaLegible,
                                saldoSnapshot = saldoSnap
                            )
                        }

                        val tipoDocCalculado = when {
                            numFacturaLimpio.startsWith("F") -> "FACTURA"
                            numFacturaLimpio.startsWith("B") -> "BOLETA"
                            numFacturaLimpio.startsWith("G") -> "GUIA"
                            else -> "FACTURA"
                        }
                        val serieCalculada = if (numFacturaLimpio.contains("-")) numFacturaLimpio.substringBefore("-") else ""
                        val correlativoCalculado = if (numFacturaLimpio.contains("-")) numFacturaLimpio.substringAfter("-") else numFacturaLimpio
                        // 3.10: Si la tasa de la farmacia no está bien, avisar y frenar factura formal; no inventar 18%
                        val tasaProv = if (tipoDocCalculado == "FACTURA") {
                            val tasaConfigurada = SessionManager.impuestoTasa
                            if (tasaConfigurada < 0.0) {
                                throw IllegalStateException("No se puede registrar la factura formal '$numFacturaLimpio': la tasa de impuesto de la farmacia no está configurada o es inválida. Configura los impuestos antes de asentar comprobantes tributarios.")
                            }
                            tasaConfigurada
                        } else 0.0
                        val baseCalculada = if (tipoDocCalculado == "FACTURA") Math.round((montoTotalDoc / (1.0 + tasaProv / 100.0)) * 100.0) / 100.0 else montoTotalDoc
                        val igvCalculado = if (tipoDocCalculado == "FACTURA") Math.round((montoTotalDoc - baseCalculada) * 100.0) / 100.0 else 0.0

                        val facturaData = mapOf(
                            "id" to effectiveFacturaId,
                            "numeroFactura" to numFacturaLimpio,
                            "tipoDoc" to tipoDocCalculado,
                            "serie" to serieCalculada,
                            "correlativo" to correlativoCalculado,
                            "montoBase" to baseCalculada,
                            "montoIgv" to igvCalculado,
                            "fechaEmision" to (if (fechaEmisionPapel.trim().isNotBlank()) fechaEmisionPapel.trim() else ""),
                            "fechaRecepcion" to fechaLegible,
                            "proveedorId" to proveedorIdTx,
                            "proveedorNombre" to proveedorNombreTx,
                            "rucProveedor" to proveedorRucTx,
                            "pedidoId" to (pedidoId ?: ""),
                            "condicionPago" to condicionPago,
                            "fechaVencimientoPago" to fechaVencimientoPago,
                            "estadoPago" to estadoPago,
                            "montoTotal" to montoTotalDoc,
                            "montoAcumulado" to redondear2(totalCostoCalculado),
                            "montoPagado" to totalPagado,
                            "abonos" to abonosNuevos,
                            "items" to itemsFacturaList,
                            "usuarioRegistroEmail" to usuarioEmail,
                            "creadoEl" to FieldValue.serverTimestamp(),
                            "actualizadoEl" to FieldValue.serverTimestamp()
                        )
                        tx.set(facturaRef, facturaData)
                    }
                } else if (numFacturaLimpio.isNotBlank() && facturaSnapExists) {
                    // Ya existe → no se edita (inmutable). El throw arriba ya habría abortado, pero si llegó aquí por carrera, no tocar.
                }

                // ── 3. Pedido (si es recepción) ──
                if (esRecepcionPedido && pedidoRef != null) {
                    val updatedItemsList = currentItemsRaw.map { rawMap ->
                        val prodId = (rawMap["productoId"] as? String ?: "").trim()
                        // C5 (raíz): solo las unidades COMPRADAS cierran el saldo del pedido.
                        // El regalo entra al stock como mercadería física, pero no da por
                        // surtida una línea que el proveedor aún no entregó pagada.
                        val unidadesRecibidasHoy = itemsConIngreso
                            .filter { it.productoId.trim().equals(prodId, ignoreCase = true) }
                            .sumOf { it.cantidadComprada }
                        val prev = (rawMap["cantidadRecibida"] as? Number)?.toInt()
                            ?: (rawMap["cantidadRecibida"] as? String)?.toIntOrNull()
                            ?: 0
                        val nuevo = prev + unidadesRecibidasHoy
                        val precioLinea = (rawMap["precioCompra"] as? Number)?.toDouble() ?: 0.0
                        // Legado: si el documento no tiene totalCostoRecibido pero ya había
                        // recibido unidades, se congela AHORA al precio de la línea. Sin esto,
                        // la primera recepción posterior borraría el costo de lo ya entrado.
                        val costoRecibidoPrev = (rawMap["totalCostoRecibido"] as? Number)?.toDouble()
                            ?: if (prev > 0) prev * precioLinea else 0.0
                        val costoRecibidoNuevo = totalCostoRecibidoTrasIngreso(
                            totalCostoRecibidoPrevio = costoRecibidoPrev,
                            unidadesPagadasHoy = unidadesRecibidasHoy,
                            precioCompraLinea = precioLinea
                        )
                        rawMap.toMutableMap().apply {
                            put("cantidadRecibida", nuevo)
                            put("totalCostoRecibido", costoRecibidoNuevo)
                        }
                    }
                    val entregaData = mapOf(
                        "id" to idEntregaFinal,
                        "fechaLegible" to fechaLegible,
                        "fechaMs" to ahoraMs,
                        "usuarioNombre" to (usuarioNombre.ifBlank { SessionManager.nombreUsuario }),
                        "usuarioEmail" to usuarioEmail,
                        "numeroFactura" to numFacturaLimpio,
                        "fechaEmisionPapel" to (if (fechaEmisionPapel.trim().isNotBlank()) fechaEmisionPapel.trim() else ""),
                        "condicionPago" to condicionPago,
                        "fechaVencimientoPago" to fechaVencimientoPago,
                        "montoFactura" to (if (montoFactura > 0) montoFactura else redondear2(totalCostoCalculado)),
                        "cierreConAjuste" to cerrarConAjuste,
                        "origen" to "RECEPCION_PEDIDO",
                        // C4: constancia real del acta (descuadre confirmado, motivo, etc.).
                        "notas" to notasActa.trim(),
                        "items" to itemsConIngreso.map { it2 ->
                            mapOf(
                                "productoId" to it2.productoId,
                                "productoNombre" to it2.productoNombre,
                                "presentacion" to it2.presentacion,
                                "loteNumero" to it2.loteNumero.trim().uppercase(),
                                "vencimiento" to it2.vencimiento.trim(),
                                "cantidadComprada" to it2.cantidadComprada,
                                "bonificacionGratis" to it2.bonificacionGratis,
                                "cantidadTotal" to it2.cantidadTotal,
                                "costoUnitarioReal" to it2.costoUnitarioReal,
                                "costoTotalReal" to it2.costoTotalReal,
                                // A6: se persisten para que el detalle histórico de la
                                // recepción no pierda el factor de presentación ni el
                                // carácter adicional al recargarse desde Firestore.
                                "esAdicional" to it2.esAdicional,
                                "factorContenido" to it2.factorContenido
                            )
                        }
                    )
                    val todasCompletas = updatedItemsList.all {
                        val pedida = (it["cantidad"] as? Number)?.toInt()
                            ?: (it["cantidad"] as? String)?.toIntOrNull()
                            ?: 0
                        val recibida = (it["cantidadRecibida"] as? Number)?.toInt()
                            ?: (it["cantidadRecibida"] as? String)?.toIntOrNull()
                            ?: 0
                        pedida <= 0 || recibida >= pedida
                    }
                    val nuevoEstado = when {
                        cerrarConAjuste -> "COMPLETADA_AJUSTE"
                        todasCompletas -> "RECIBIDO"
                        else -> "ENTREGA_PARCIAL"
                    }
                    if (!com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido.puedeTransicionar(pedidoEstadoActual, nuevoEstado)) {
                        throw IllegalStateException("Transición de estado prohibida: '$pedidoEstadoActual' no puede cambiar a '$nuevoEstado'.")
                    }
                    val montoPrevio = pedidoSnap?.getDouble("montoFacturadoReal") ?: 0.0
                    val montoEstaEntrega = if (montoFactura > 0) montoFactura else redondear2(totalCostoCalculado)
                    // S/C = ingreso sin papel contable ni deuda. No altera montoFacturadoReal.
                    // Factura ya existente (reuso en entrega parcial): el papel ya contabilizó su total.
                    val nuevoMontoFacturado = if (!esFacturaFormal) {
                        montoPrevio
                    } else if (esReusoFactura) {
                        if (montoPrevio > 0.0) montoPrevio else montoEstaEntrega
                    } else {
                        redondear2(montoPrevio + montoEstaEntrega)
                    }
                    if (recepcionesPrevias.any { (it["id"] as? String) == idEntregaFinal }) {
                        return@runTransaction
                    }
                    tx.update(
                        pedidoRef,
                        mapOf(
                            "items" to updatedItemsList,
                            "recepciones" to FieldValue.arrayUnion(entregaData),
                            "montoFacturadoReal" to nuevoMontoFacturado,
                            "estado" to nuevoEstado,
                            "fechaRecepcion" to fechaLegible,
                            "actualizadoEl" to FieldValue.serverTimestamp()
                        )
                    )
                    if (punteroRef != null && punteroSnap != null) {
                        val punteroPedidoId = if (punteroSnap.exists()) punteroSnap.getString("pedidoId") ?: "" else ""
                        if (debeLiberarPuntero(punteroPedidoId, pedidoId.orEmpty(), nuevoEstado)) {
                            tx.delete(punteroRef)
                        }
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error ingresando mercadería pedidoId=$pedidoId factura=$numeroFactura: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Lotes ACTUALES de cada producto (foto del estante para la anulación):
     * productoId → { númeroLote → { cantidad, vencimiento, … } }.
     * Si falla la lectura se retorna vacío: la anulación continúa sin inventario comparado.
     */
    suspend fun leerLotesDeProductos(productoIds: List<String>): Map<String, Map<String, Any>>? {
        val ids = obtenerIds() ?: return null
        val (farmaciaId, sucursalId) = ids
        val resultado = mutableMapOf<String, Map<String, Any>>()
        return try {
            for (productoId in productoIds.distinct().filter { it.isNotBlank() }) {
                val snap = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
                    .collection("inventario").document(productoId).get().await()
                @Suppress("UNCHECKED_CAST")
                val lotes = snap.get("lotes") as? Map<String, Any> ?: continue
                resultado[productoId] = lotes
            }
            resultado
        } catch (e: Exception) {
            Log.e(TAG, "Error leyendo lotes para anulación: ${e.message}", e)
            // R9: jamás convertir un error de lectura en "no existe". La pantalla debe
            // decir la verdad: no se pudo leer el estante, no que el producto falta.
            null
        }
    }

    /**
     * Anula factura inmutable de forma quirúrgica — 1 tx o nada.
     * Si conDevolucion=false → solo anula deuda (factura ANULADA + kardex ANULACION sin tocar stock)
     * Si conDevolucion=true → descuenta stock: si lote nació solo por esa factura se borra, si ya existía se descuenta.
     * Nunca deja fantasma 0u sin entradas.
     */
    suspend fun anularFactura(
        facturaId: String,
        motivo: String,
        conDevolucion: Boolean,
        usuarioEmail: String = "",
        usuarioNombre: String = "",
        respuestaPlata: String = "",
        metodoDevolucion: String = "",
        referenciaDevolucion: String = "",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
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
                    // Misma regla que el modelo (totalAbonadoReal): solo abonos VIGENTES.
                    abonos.filterNot { (it as? Map<*, *>)?.get("anulado") == true }
                        .sumOf { (it as? Map<*, *>)?.let { m -> (m["monto"] as? Number)?.toDouble() ?: 0.0 } ?: 0.0 }
                } else montoPagado
                // ══ FASE DE LECTURAS (Firestore: TODAS las lecturas antes de cualquier
                // escritura — si no, la transacción aborta y la anulación sería imposible) ══
                var proveedorIdSaldo: String? = null
                var saldoSnapAnulacion: com.google.firebase.firestore.DocumentSnapshot? = null
                // ══ CERO PLATA DUPLICADA ══
                // Si esta factura ya generó saldo a favor con notas de crédito, esa
                // parte YA se acreditó: lo que queda por decidir es solo el resto.
                // Sin esto, anular tras una nota acreditaba lo mismo dos veces.
                // Se calcula ANTES del gate: la vara exigir decidir es plataDevolvible,
                // no la plata pagada bruta (misma regla que la pantalla y el VM).
                val proveedorIdFactura = facturaSnap.getString("proveedorId") ?: ""
                var yaAcreditadoPorNotas = 0.0
                if (plataPagada > 0.01 && proveedorIdFactura.isNotBlank()) {
                    val provDocAnul = tx.get(tiendaRef.collection("proveedores").document(proveedorIdFactura))
                    @Suppress("UNCHECKED_CAST")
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
                            // La ficha del proveedor (donde vive el saldo a favor) puede haber sido
                            // eliminada mientras la factura seguía viva. Un tx.update sobre esa ficha
                            // fallaría con un error técnico y encallaría la anulación entera sin
                            // explicar nada. Aquí se corta con la verdad humana y las opciones reales.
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
                        "PERDIDA" -> { /* Pérdida declarada: queda registrada en la factura con quién, cuándo y por qué. */ }
                        else -> throw IllegalStateException("Indica qué pasa con el dinero ya pagado: saldo a favor, devolución recibida o pérdida.")
                    }
                }
                @Suppress("UNCHECKED_CAST")
                val itemsRaw = facturaSnap.get("items") as? List<Map<String, Any>> ?: emptyList()
                if (itemsRaw.isEmpty() && conDevolucion) throw IllegalStateException("La factura no tiene productos para devolver.")

                // Foto fresca de CADA producto a devolver (se lee TODO antes de escribir).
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
                // El pedido asociado también se lee en la zona de lecturas.
                val pedidoRefAnulacion = if (pedidoId.isNotBlank()) tiendaRef.collection("pedidos_compra").document(pedidoId) else null
                val pedidoSnapAnulacion = pedidoRefAnulacion?.let { tx.get(it) }

                // ══ FASE DE ESCRITURAS ══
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
                        saldoSnapshot = saldoSnapAnulacion
                    )
                }

                // Si con devolución, validar y descontar stock por cada item.
                // Misma regla anti-pérdida que en la recepción: la factura puede traer el
                // MISMO producto en 2+ lotes; cada fila parte del mapa ya mutado.
                val lotesAcumuladosAnulacion = HashMap<String, MutableMap<Any?, Any?>>()
                val devueltoRealPorProducto = mutableMapOf<String, Double>()
                val facturadoPorProducto = mutableMapOf<String, Double>()
                // C5 raíz: cantidadRecibida del pedido solo crece con lo COMPRADO. Por eso
                // la anulación solo puede restar la porción COMPRADA de lo devuelto. El
                // regalo nunca cerró el pedido y tampoco lo reabre al devolverlo.
                val pagadoDevueltoPorProducto = mutableMapOf<String, Double>()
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
                            @Suppress("UNCHECKED_CAST")
                            ((productSnap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>())
                        }
                        val res = FechaVencimientoHelper.resolverLote(currentLotes, loteNumero)
                        val key = res?.first
                        val loteData = res?.second as? Map<*, *>
                        val cantidadActual = (loteData?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                        val cantBloq = (loteData?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0
                        val cantidadADescontar = if (res != null) minOf(cantidadActual, cantidadTotal) else 0.0
                        val cantidadEfectiva = if (cantidadADescontar > 0.001) cantidadADescontar else 0.0
                        val yaVendidas = (cantidadTotal - cantidadEfectiva).coerceAtLeast(0.0)

                        devueltoRealPorProducto[productoId] = (devueltoRealPorProducto[productoId] ?: 0.0) + cantidadEfectiva
                        totalDevueltoGlobal += cantidadEfectiva

                        // N3 raíz: resto ENTERO, regalo primero. Nada de proporción
                        // global que se trunca a cero con toInt().
                        // unidades de PEDIDO que se devuelven de ESTA línea de factura:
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
                        val pagadoDevueltoLinea = pagadoDevueltoAlCerrar(
                            pagadoLinea = pagadoLinea,
                            regaloLinea = regaloLinea,
                            unidadesQueSeDevuelven = unidadesOrdenDevueltas
                        )
                        pagadoDevueltoPorProducto[productoId] =
                            (pagadoDevueltoPorProducto[productoId] ?: 0.0) + pagadoDevueltoLinea

                        val prodNombre = (itemMap["productoNombre"] as? String ?: "")
                        val empItem = (itemMap["empaque"] as? String ?: "")
                        val movRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())

                        if (cantidadEfectiva <= 0.001) {
                            // Lote agotado por completo por ventas previas en mostrador: no hay stock que restar
                            // pero se escribe kardex egreso 0 con nota explicativa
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
                                "notas" to "Anulación de comprobante $numeroFactura: ${motivo.trim()} (${cantidadTotal.toInt()} ya vendidas en mostrador, 0 devueltas)",
                                "usuarioEmail" to usuarioEmail,
                                "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                                "fecha" to FieldValue.serverTimestamp(),
                                "fechaMs" to ahoraMs
                            )
                            tx.set(movRef, movData)
                            continue
                        }

                        // Descontar del estante la cantidad que realmente queda
                        @Suppress("UNCHECKED_CAST")
                        val entradas = (loteData?.get("entradas") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                        val esUnicoDeEstaFactura = entradas.size == 1 && (entradas[0]["factura"] as? String)?.equals(numeroFactura, true) == true
                        if (esUnicoDeEstaFactura && abs(cantidadActual - cantidadEfectiva) < 0.001 && cantBloq < 0.001) {
                            // Lote nació solo por esta factura y se devuelve todo lo que quedaba -> se borra
                            currentLotes.remove(key)
                        } else {
                            // Lote se descuenta en la cantidad que realmente queda en el estante
                            val nuevaCantidad = (cantidadActual - cantidadEfectiva).coerceAtLeast(0.0)
                            entradas.removeAll { (it["factura"] as? String)?.equals(numeroFactura, true) == true }
                            // Recalcular costo promedio con lo que queda
                            var costoRestante = 0.0
                            var cantidadRestante = 0.0
                            for (e in entradas) {
                                val c = (e["cantidad"] as? Number)?.toDouble() ?: 0.0
                                val cu = (e["costoUnitario"] as? Number)?.toDouble() ?: 0.0
                                costoRestante += c * cu
                                cantidadRestante += c
                            }
                            // Si quedan otras entradas, promedia; si no, usa costo del lote restante (0)
                            val nuevoCostoUnit = if (cantidadRestante > 0) costoRestante / cantidadRestante else 0.0
                            val loteNuevo = (loteData as Map<String, Any>).toMutableMap()
                            loteNuevo["cantidad"] = nuevaCantidad
                            loteNuevo["entradas"] = entradas
                            if (entradas.isEmpty()) loteNuevo.remove("entradas")
                            loteNuevo["costoUnitario"] = nuevoCostoUnit
                            loteNuevo["costoCompra"] = nuevoCostoUnit * (nuevaCantidad + cantBloq)
                            loteNuevo["ultimaEntrada"] = Timestamp(Date(ahoraMs))
                            if (kotlin.math.abs(nuevaCantidad) < 0.001 && cantBloq < 0.001) {
                                currentLotes.remove(key)
                            } else {
                                currentLotes[key] = loteNuevo
                            }
                        }
                        val nuevoStockDisp = currentLotes.values.sumOf { (it as? Map<*, *>)?.let { m -> (m["cantidad"] as? Number)?.toDouble() ?: 0.0 } ?: 0.0 }
                        val nuevoStockTotal = currentLotes.values.sumOf { item ->
                            val d = item as? Map<*, *>
                            val cd = (d?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                            val cb = (d?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0
                            cd + cb
                        }
                        val vencMasCercano = FechaVencimientoHelper.vencimientoMasCercano(currentLotes)
                        val lotesParaCosto = currentLotes.values.mapNotNull { it as? Map<*, *> }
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
                        val updates = mutableMapOf<String, Any>(
                            "lotes" to currentLotes,
                            "stock" to nuevoStockDisp,
                            "stockTotal" to nuevoStockTotal,
                            "vencimientoMasCercano" to vencMasCercano,
                            "actualizadoEl" to FieldValue.serverTimestamp()
                        )
                        ActividadProductoHelper.aplicarMarcaActividad(updates)
                        if (totalFis > 0 && costoPond > 0) updates["precioCompra"] = costoPond / totalFis
                        val principalActual = productSnap.getString("lotePrioritarioId") ?: ""
                        if (principalActual.isNotBlank()) {
                            val resPrio = FechaVencimientoHelper.resolverLote(currentLotes, principalActual)
                            val cantPrio = (resPrio?.second?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                            if (cantPrio < 0.001) {
                                updates["lotePrioritarioId"] = ""
                                updates["lotePrioritarioPor"] = ""
                                updates["lotePrioritarioPorRol"] = ""
                            }
                        }
                        tx.update(productRef, updates)
                        // Kardex egreso por anulación
                        val detalleVendidas = if (yaVendidas > 0.001) " (${yaVendidas.toInt()} ya vendidas en mostrador, solo ${cantidadEfectiva.toInt()} devueltas)" else ""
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
                            "notas" to "Egreso de stock por anulación de comprobante $numeroFactura: ${motivo.trim()} (Devueltas ${cantidadEfectiva.toInt()} und. físicas de estante)$detalleVendidas",
                            "usuarioEmail" to usuarioEmail,
                            "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                            "fecha" to FieldValue.serverTimestamp(),
                            "fechaMs" to ahoraMs
                        )
                        tx.set(movRef, movData)
                    }
                } else {
                    // Sin devolución: solo kardex informativo por cada producto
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

                // Si tenía pedido, revertir solo si conDevolucion (si solo anulas deuda, pedido queda como recibido)
                // La foto del pedido se tomó en la fase de lecturas (jamás se lee tras escribir).
                if (pedidoRefAnulacion != null && pedidoSnapAnulacion != null) {
                    val pedidoRef = pedidoRefAnulacion
                    val pedidoSnap = pedidoSnapAnulacion
                    if (pedidoSnap.exists()) {
                        val montoFactRaw = facturaSnap.getDouble("montoTotal") ?: facturaSnap.getDouble("montoAcumulado") ?: 0.0
                        val totalFact = if (montoFactRaw > 0) montoFactRaw else itemsRaw.sumOf { (it["costoTotal"] as? Number)?.toDouble() ?: (it["montoTotal"] as? Number)?.toDouble() ?: 0.0 }
                        // Monto siempre se revierte (deuda anulada) aunque no devuelvas stock
                        val montoPrevio = pedidoSnap.getDouble("montoFacturadoReal") ?: 0.0
                        val nuevoMonto = redondear2((montoPrevio - totalFact).coerceAtLeast(0.0))
                        if (conDevolucion) {
                            val estadoPedidoPrevio = pedidoSnap.getString("estado")?.trim().orEmpty()
                            val esTerminal = com.app.administradorfarmadon.compras.modelo.esEstadoTerminalPedido(estadoPedidoPrevio)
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
                                // Sin jerga: solo lo que la persona necesita saber.
                                if (esTerminal) {
                                    append(" · el pedido queda como estaba")
                                }
                            }
                            // MODELO PROFESIONAL: la historia no se reescribe.
                            // - Pedido TERMINAL (RECIBIDO/AJUSTE/CANCELADO): solo se agrega el acta
                            //   de devolución y se revierte el monto facturado. Los items y el
                            //   estado quedan tal como estaban (lo que pasó, pasó).
                            // - Pedido ABIERTO (ENVIADO/ENTREGA_PARCIAL): la devolución hace que
                            //   SIGA FALTANDO más; sí se mueve cantidadRecibida y el estado
                            //   (solo entre estados abiertos, pasando por la máquina).
                            val actaAnulacion = mapOf(
                                "id" to UUID.randomUUID().toString(),
                                "fechaLegible" to fechaLegible,
                                "fechaMs" to ahoraMs,
                                "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                                "usuarioEmail" to usuarioEmail,
                                "numeroFactura" to numeroFactura,
                                "tipo" to "ANULACION",
                                "motivo" to notaActa,
                                "conDevolucion" to true,
                                "unidadesDevueltas" to totalDevueltoEnPedido,
                                "unidadesYaVendidas" to yaVendidasEnPedido
                            )
                            if (esTerminal) {
                                tx.update(pedidoRef, mapOf(
                                    "montoFacturadoReal" to nuevoMonto,
                                    "recepciones" to FieldValue.arrayUnion(actaAnulacion),
                                    "actualizadoEl" to FieldValue.serverTimestamp()
                                ))
                            } else {
                                @Suppress("UNCHECKED_CAST")
                                val itemsPed = (pedidoSnap.get("items") as? List<Map<String, Any>>) ?: emptyList()
                                // Solo lo pagado reabre el saldo (regalo primero). Nada de cantidadTotal crudo.
                                val remanentePorProducto = pagadoDevueltoPorProducto.mapValues { it.value.toInt() }.toMutableMap()
                                val updatedItems = itemsPed.map { raw ->
                                    val pid = raw["productoId"] as? String ?: ""
                                    val prev = (raw["cantidadRecibida"] as? Number)?.toInt() ?: 0
                                    val porRestar = remanentePorProducto[pid] ?: 0
                                    val aRestar = minOf(prev, porRestar)
                                    remanentePorProducto[pid] = porRestar - aRestar
                                    val costoPrev = (raw["totalCostoRecibido"] as? Number)?.toDouble()
                                        ?: if (prev > 0) prev * ((raw["precioCompra"] as? Number)?.toDouble() ?: 0.0) else 0.0
                                    val costoNuevo = totalCostoRecibidoTrasDevolucion(costoPrev, prev, aRestar)
                                    raw.toMutableMap().apply {
                                        put("cantidadRecibida", (prev - aRestar).coerceAtLeast(0))
                                        put("totalCostoRecibido", costoNuevo)
                                    }
                                }
                                val itemsComoModelo = updatedItems.map { m ->
                                    ItemPedidoCompra(
                                        productoId = m["productoId"] as? String ?: "",
                                        cantidad = (m["cantidad"] as? Number)?.toInt() ?: 0,
                                        cantidadRecibida = (m["cantidadRecibida"] as? Number)?.toInt() ?: 0,
                                        precioCompra = (m["precioCompra"] as? Number)?.toDouble() ?: 0.0,
                                        totalCostoRecibido = (m["totalCostoRecibido"] as? Number)?.toDouble() ?: 0.0
                                    )
                                }
                                val nuevoEstadoPedido = com.app.administradorfarmadon.compras.modelo.estadoTrasDevolucion(
                                    estadoActual = estadoPedidoPrevio,
                                    items = itemsComoModelo
                                )
                                // F1: el Total del pedido se recalcula con las líneas (no se queda viejo).
                                val nuevoTotalInversion = redondear2(itemsComoModelo.sumOf { it.subtotal })
                                tx.update(pedidoRef, mapOf(
                                    "items" to updatedItems,
                                    "estado" to nuevoEstadoPedido,
                                    "totalInversion" to nuevoTotalInversion,
                                    "montoFacturadoReal" to nuevoMonto,
                                    "recepciones" to FieldValue.arrayUnion(actaAnulacion),
                                    "actualizadoEl" to FieldValue.serverTimestamp()
                                ))
                            }
                        } else {
                            // Solo deuda: no toca cantidadRecibida ni estado, solo monto y acta
                            val actaAnulacion = mapOf(
                                "id" to UUID.randomUUID().toString(),
                                "fechaLegible" to fechaLegible,
                                "fechaMs" to ahoraMs,
                                "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                                "usuarioEmail" to usuarioEmail,
                                "numeroFactura" to numeroFactura,
                                "tipo" to "ANULACION_SIN_DEVOLUCION",
                                "motivo" to motivo.trim()
                            )
                            tx.update(pedidoRef, mapOf(
                                "montoFacturadoReal" to nuevoMonto,
                                "recepciones" to FieldValue.arrayUnion(actaAnulacion),
                                "actualizadoEl" to FieldValue.serverTimestamp()
                            ))
                        }
                    }
                }

                // Factura a ANULADA (inmutable, no se borra)
                val facturaAnulada = mutableMapOf<String, Any>(
                    "estadoPago" to "ANULADA",
                    "motivoAnulacion" to motivo.trim(),
                    "anuladoPorEmail" to usuarioEmail,
                    "anuladoPorNombre" to usuarioNombre,
                    "anuladoEl" to FieldValue.serverTimestamp(),
                    "actualizadoEl" to FieldValue.serverTimestamp()
                )
                if (plataPagada > 0.01) {
                    facturaAnulada["anulacionPlata"] = mapOf(
                        "decision" to respuestaPlata.trim().uppercase(),
                        "monto" to plataPagada,
                        "metodoDevolucion" to metodoDevolucion.trim(),
                        "referenciaDevolucion" to referenciaDevolucion.trim(),
                        "fechaLegible" to fechaLegible,
                        "fechaMs" to ahoraMs,
                        "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                        "usuarioEmail" to usuarioEmail
                    )
                }
                tx.update(facturaRef, facturaAnulada)

                ResultadoAnulacionFactura(
                    totalDevueltoFisico = totalDevueltoGlobal,
                    totalYaVendido = (totalFacturadoGlobal - totalDevueltoGlobal).coerceAtLeast(0.0)
                )
            }.await()
            Result.success(resultado)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error anulando factura $facturaId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Anexa el papel tardío a una orden que ya recibió mercadería sin comprobante (S/C).
     * Crea la factura PENDIENTE en Cuentas por Pagar SIN mover stock, kardex ni cantidades:
     * lo físico ya entró; aquí solo nace la deuda. La orden firma el evento en su bitácora.
     * Transaccional: factura + orden se escriben juntas o no se escribe nada.
     */
    @Suppress("UNCHECKED_CAST")
    suspend fun anexarFacturaAOrden(
        pedidoId: String,
        numeroFactura: String,
        montoTotal: Double,
        condicionPago: String = "Crédito",
        fechaVencimientoPago: String = "",
        fechaEmisionPapel: String = "",
        usuarioEmail: String = "",
        usuarioNombre: String = "",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            obtenerIds() ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        }
        val (farmaciaId, sucursalId) = ids

        val numFacturaLimpio = numeroFactura.trim().uppercase()
        if (pedidoId.isBlank()) return Result.failure(IllegalArgumentException("La orden no tiene identificador."))
        if (numFacturaLimpio.isBlank() || numFacturaLimpio == "S/C" || numFacturaLimpio.startsWith("S/C")) {
            return Result.failure(IllegalArgumentException("Escribe el número real del comprobante que llegó."))
        }
        if (montoTotal <= 0.0) return Result.failure(IllegalArgumentException("El total del comprobante debe ser mayor a 0."))

        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
            val ahoraMs = HoraServidor.ahoraMs()
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val fechaLegible = sdf.format(Date(ahoraMs))
            val cleanFacturaNumero = numFacturaLimpio.replace("/", "-").replace(" ", "_")
            val montoTotalDoc = redondear2(montoTotal)

            db.runTransaction { tx ->
                // ── Orden: debe existir, haber recibido algo y seguir con papel pendiente ──
                val pedidoRef = tiendaRef.collection("pedidos_compra").document(pedidoId)
                val pedidoSnap = tx.get(pedidoRef)
                if (!pedidoSnap.exists()) throw IllegalStateException("La orden ya no existe.")
                val estadoOrden = pedidoSnap.getString("estado") ?: ""
                if (estadoOrden == "CANCELADO") throw IllegalStateException("La orden está CANCELADA; no admite facturas.")
                if (estadoOrden == "BORRADOR") throw IllegalStateException("La orden aún es borrador; no admite facturas.")
                val recepcionesPrevias = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>) ?: emptyList()
                if (recepcionesPrevias.isEmpty()) throw IllegalStateException("La orden aún no recibe mercadería; la factura nace con la recepción.")
                val proveedorIdTx = pedidoSnap.getString("proveedorId") ?: ""
                val proveedorNombreTx = pedidoSnap.getString("proveedorNombre") ?: ""
                val proveedorRucTx = pedidoSnap.getString("proveedorRuc") ?: ""
                val numeroOrdenTx = pedidoSnap.getString("numeroOrden") ?: ""

                // ── Factura: id inmutable proveedor__número; duplicado = rechazo veraz ──
                val provKey = when {
                    proveedorIdTx.isNotBlank() -> proveedorIdTx.trim()
                    proveedorNombreTx.isNotBlank() -> proveedorNombreTx.trim().uppercase().replace("/", "-").replace(" ", "_").replace(".", "__DOT__")
                    else -> ""
                }
                val facturaId = if (provKey.isNotBlank()) "${provKey}__${cleanFacturaNumero}" else cleanFacturaNumero
                val facturaRef = tiendaRef.collection("compras_facturas").document(facturaId)
                if (tx.get(facturaRef).exists()) {
                    throw IllegalArgumentException("La factura $numFacturaLimpio ya está registrada. Revisa Cuentas por Pagar.")
                }
                // Legadas sin prefijo: el mismo papel con id viejo también bloquea (cero duplicados).
                if (provKey.isNotBlank()) {
                    val legacyRef = tiendaRef.collection("compras_facturas").document(cleanFacturaNumero)
                    if (legacyRef.id != facturaRef.id && tx.get(legacyRef).exists()) {
                        throw IllegalArgumentException("La factura $numFacturaLimpio ya existe (registro anterior). Revisa Cuentas por Pagar.")
                    }
                }

                // Ítems de referencia: lo que realmente llegó (actas), con su lote y costo.
                val itemsFacturaList = mutableListOf<Map<String, Any>>()
                recepcionesPrevias.forEach { rec ->
                    if ((rec["tipo"] as? String)?.startsWith("ANULACION") == true) return@forEach
                    val recItems = (rec["items"] as? List<Map<String, Any>>) ?: emptyList()
                    recItems.forEach { ri ->
                        itemsFacturaList.add(
                            mapOf(
                                "productoId" to (ri["productoId"] as? String ?: ""),
                                "productoNombre" to (ri["productoNombre"] as? String ?: ""),
                                "empaque" to (ri["presentacion"] as? String ?: "Und"),
                                "loteNumero" to (ri["loteNumero"] as? String ?: ""),
                                "vencimiento" to (ri["vencimiento"] as? String ?: ""),
                                "cantidadTotal" to ((ri["cantidadTotal"] as? Number)?.toDouble() ?: 0.0),
                                "cantidadComprada" to ((ri["cantidadComprada"] as? Number)?.toDouble() ?: 0.0),
                                "bonificacionGratis" to ((ri["bonificacionGratis"] as? Number)?.toDouble() ?: 0.0),
                                "costoTotal" to ((ri["costoTotalReal"] as? Number)?.toDouble() ?: 0.0),
                                "costoUnitario" to ((ri["costoUnitarioReal"] as? Number)?.toDouble() ?: 0.0)
                            )
                        )
                    }
                }

                val tipoDocCalculado = when {
                    numFacturaLimpio.startsWith("F") -> "FACTURA"
                    numFacturaLimpio.startsWith("B") -> "BOLETA"
                    numFacturaLimpio.startsWith("G") -> "GUIA"
                    else -> "FACTURA"
                }
                // Acumulado = suma REAL de lo llegado (igual que en recepción normal).
                // Declarar el total del papel como acumulado mentiría "100% probado".
                val acumuladoReal = redondear2(itemsFacturaList.sumOf { (it["costoTotal"] as? Number)?.toDouble() ?: 0.0 })
                val serieCalculada = if (numFacturaLimpio.contains("-")) numFacturaLimpio.substringBefore("-") else ""
                val correlativoCalculado = if (numFacturaLimpio.contains("-")) numFacturaLimpio.substringAfter("-") else numFacturaLimpio
                // 3.10: Si la tasa de la farmacia no está bien, avisar y frenar factura formal; no inventar 18%
                val tasaProv2 = if (tipoDocCalculado == "FACTURA") {
                    val tasaConfigurada = SessionManager.impuestoTasa
                    if (tasaConfigurada < 0.0) {
                        throw IllegalStateException("No se puede anexar la factura formal '$numFacturaLimpio': la tasa de impuesto de la farmacia no está configurada o es inválida. Configura los impuestos antes de asentar comprobantes tributarios.")
                    }
                    tasaConfigurada
                } else 0.0
                val baseCalculada = if (tipoDocCalculado == "FACTURA") Math.round((montoTotalDoc / (1.0 + tasaProv2 / 100.0)) * 100.0) / 100.0 else montoTotalDoc
                val igvCalculado = if (tipoDocCalculado == "FACTURA") Math.round((montoTotalDoc - baseCalculada) * 100.0) / 100.0 else 0.0
                val emisionFinal = fechaEmisionPapel.trim().ifBlank {
                    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(ahoraMs))
                }
                // F1: si el papel dice CONTADO, ya se pagó. Nunca nace como deuda:
                // eso diría "debes lo que ya pagaste".
                val esContado = condicionPago.trim().contains("Contado", ignoreCase = true)
                val estadoPagoAnexo = if (esContado) "PAGADA" else "PENDIENTE"
                val montoPagadoAnexo = if (esContado) montoTotalDoc else 0.0
                val abonosAnexo: List<Map<String, Any>> = if (esContado) {
                    listOf(
                        mapOf(
                            "id" to "anexo-${facturaId}",
                            "fechaLegible" to fechaLegible,
                            "fechaMs" to ahoraMs,
                            "monto" to montoTotalDoc,
                            "metodoPago" to "Contado (pagado al recibir la mercadería)",
                            "numeroOperacion" to "",
                            "pagos" to emptyList<Map<String, Any>>(),
                            "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                            "usuarioEmail" to usuarioEmail,
                            "notas" to "Pago ya realizado; el papel se anexó después."
                        )
                    )
                } else emptyList()

                tx.set(
                    facturaRef,
                    mapOf(
                        "id" to facturaId,
                        "numeroFactura" to numFacturaLimpio,
                        "tipoDoc" to tipoDocCalculado,
                        "serie" to serieCalculada,
                        "correlativo" to correlativoCalculado,
                        "montoBase" to baseCalculada,
                        "montoIgv" to igvCalculado,
                        "fechaEmision" to emisionFinal,
                        "fechaRecepcion" to fechaLegible,
                        "proveedorId" to proveedorIdTx,
                        "proveedorNombre" to proveedorNombreTx,
                        "rucProveedor" to proveedorRucTx,
                        "pedidoId" to pedidoId,
                        "pedidoNumeroOrden" to numeroOrdenTx,
                        "condicionPago" to condicionPago.trim().ifBlank { "Crédito" },
                        "fechaVencimientoPago" to fechaVencimientoPago.trim(),
                        "estadoPago" to estadoPagoAnexo,
                        "montoTotal" to montoTotalDoc,
                        "montoAcumulado" to acumuladoReal,
                        "montoPagado" to montoPagadoAnexo,
                        "abonos" to abonosAnexo,
                        "items" to itemsFacturaList,
                        "usuarioRegistroEmail" to usuarioEmail,
                        "notas" to "Papel anexado después: la mercadería ya había ingresado S/C.",
                        "creadoEl" to FieldValue.serverTimestamp(),
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                // ── Orden: solo firma + deuda. Stock, kardex y cantidades NO se tocan. ──
                val montoPrevio = pedidoSnap.getDouble("montoFacturadoReal") ?: 0.0
                val bitacoraActual = (pedidoSnap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                val firmaUsuario = usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } }
                val moneda = SessionManager.monedaSimbolo.ifBlank { "S/" }
                tx.update(
                    pedidoRef,
                    mapOf(
                        "montoFacturadoReal" to redondear2(montoPrevio + montoTotalDoc),
                        "bitacora" to bitacoraActual + mapOf(
                            "tipo" to "EDICION",
                            "usuario" to firmaUsuario,
                            "fecha" to fechaLegible,
                            "fechaMs" to ahoraMs,
                            "detalle" to "Factura $numFacturaLimpio anexada por $moneda ${String.format(Locale.US, "%.2f", montoTotalDoc)} (papel llegado después; sin movimiento de stock)."
                        ),
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error anexando factura $numeroFactura a pedido $pedidoId: ${e.message}", e)
            Result.failure(e)
        }
    }
}
