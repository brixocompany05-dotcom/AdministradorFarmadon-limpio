package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
import com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CostoLoteCalculator
import com.app.administradorfarmadon.inventario.compartido.logica.FacturaContrato
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Transaction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Lo que la fase de ítems deja para la factura: número final, filas y costo. */
internal data class ResultadoItems(
    val numFacturaFinal: String,
    val itemsFacturaList: List<Map<String, Any>>,
    val totalCostoCalculado: Double
)

/**
 * Aplica lote por lote al inventario: fusiona al lote vivo (o lo crea),
 * recalcula costo y stock, escribe el kardex y arma las filas de la factura.
 * ACUMULADOR POR PRODUCTO (R3, cero pérdida): una misma recepción puede traer
 * el MISMO producto en 2+ lotes distintos. Cada fila parte del mapa YA mutado
 * por la anterior — si cada una arrancara de la foto original, la segunda fila
 * BORRARÍA el lote de la primera al sobrescribir el campo "lotes".
 */
internal object FaseItemsInventario {

    fun aplicar(
        tx: Transaction,
        tiendaRef: DocumentReference,
        itemsConIngreso: List<ItemRecepcionEntrega>,
        productSnaps: Map<String, DocumentSnapshot>,
        contadorSinFacturaRef: DocumentReference?,
        contadorSinFacturaSnap: DocumentSnapshot?,
        numFacturaLimpio: String,
        debeGenerarSinFactura: Boolean,
        esRecepcionPedido: Boolean,
        pedidoId: String?,
        proveedorNombreTx: String,
        proveedorIdTx: String,
        condicionPago: String,
        usuarioEmail: String,
        usuarioNombre: String,
        ahoraMs: Long,
        fechaLegible: String
    ): ResultadoItems {
        // Blindaje en Firebase (R1, R9): verificar que ningún lote pertenezca a otro
        // producto, antes de cualquier escritura.
        for (item in itemsConIngreso) {
            val loteNorm = item.loteNumero.trim().uppercase()
            for ((otroId, snapOtro) in productSnaps) {
                if (otroId != item.productoId) {
                    val otrosLotes = snapOtro.get("lotes") as? Map<*, *> ?: continue
                    val resLoteOtro = FechaVencimientoHelper.resolverLote(otrosLotes, loteNorm)
                    if (resLoteOtro != null) {
                        val nombreOtro = snapOtro.getString("nombre") ?: "otro producto"
                        throw IllegalArgumentException(
                            "El lote '$loteNorm' ingresado para '${item.productoNombre}' ya existe en inventario y pertenece al producto '$nombreOtro'. No se puede asignar un lote existente a otro producto."
                        )
                    }
                }
            }
        }

        // ── 1. Número final (secuencia SIN-FACT si toca) ──
        val numFacturaFinal = if (debeGenerarSinFactura) {
            val valorActual = if (contadorSinFacturaSnap != null && contadorSinFacturaSnap.exists()) {
                contadorSinFacturaSnap.getLong("valor") ?: 0L
            } else 0L
            val nuevoValor = valorActual + 1L
            tx.set(
                contadorSinFacturaRef!!,
                mapOf(
                    "valor" to nuevoValor,
                    "actualizadoEl" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            val calHoy = Calendar.getInstance(ZonaComercial.horaria()).apply {
                timeInMillis = ahoraMs
            }
            val anio = calHoy.get(Calendar.YEAR)
            "SIN-FACT-$anio-${nuevoValor.toString().padStart(4, '0')}"
        } else {
            numFacturaLimpio
        }

        val itemsFacturaList = mutableListOf<Map<String, Any>>()
        var totalCostoCalculado = 0.0
        val lotesAcumuladosPorProducto = HashMap<String, MutableMap<Any?, Any?>>()

        for (item in itemsConIngreso) {
            val productRef = tiendaRef.collection("inventario").document(item.productoId)
            val productSnap = productSnaps[item.productoId]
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
            validarCompraSobreLoteExistente(item.loteNumero, loteActualData)
            val cantidadLoteAnterior = (loteActualData?.get("cantidad") as? Number)?.toDouble() ?: 0.0
            val nuevaCantidadLote = (cantidadLoteAnterior + item.cantidadTotal).coerceAtLeast(0.0)
            val cantBloqueadaExistente = (loteActualData?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0
            val motivoBloqueoExistente = loteActualData?.get("motivoBloqueo") as? String
            val estadoSanitarioExistente = loteActualData?.get("estadoSanitario") as? String
            val vencimientoOriginalRaw = (loteActualData?.get("vencimiento") as? String)?.takeIf { it.isNotBlank() }
            val vencimientoOriginal = vencimientoOriginalRaw?.let { FechaVencimientoHelper.normalizar(it) } ?: vencimientoOriginalRaw
            val rawItemVenc = item.vencimiento.trim()
            val vencimientoNormalizado = FechaVencimientoHelper.normalizar(rawItemVenc)
                ?: throw IllegalArgumentException("La fecha de vencimiento \"$rawItemVenc\" del lote ${item.loteNumero.trim().uppercase()} no es válida.\nUsa el formato mes/año, por ejemplo 05/2028.")
            if (loteActualData != null && vencimientoOriginal != null && vencimientoOriginal.isNotBlank() && vencimientoNormalizado.isNotBlank() && vencimientoOriginal != vencimientoNormalizado) {
                throw IllegalArgumentException("El lote ${item.loteNumero.trim().uppercase()} ya existe con vencimiento $vencimientoOriginal. Ingresaste $vencimientoNormalizado.")
            }
            val vencimientoFinalLote = vencimientoOriginal ?: vencimientoNormalizado
            val costoTotalItem = if (item.costoTotalReal > 0) CalculoFinancieroFactura.redondear2(item.costoTotalReal) else CalculoFinancieroFactura.redondear2(item.cantidadComprada * item.costoUnitarioReal)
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
            totalCostoCalculado = CalculoFinancieroFactura.redondear2(totalCostoCalculado + costoTotalItem)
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
                    "factura" to numFacturaFinal,
                    "cantidad" to item.cantidadTotal.toDouble(),
                    "costoUnitario" to CalculoFinancieroFactura.redondear2(item.costoUnitarioReal)
                )
            )
            val loteFinalData = mutableMapOf<String, Any>(
                "numero" to item.loteNumero.trim().uppercase(),
                "loteId" to FechaVencimientoHelper.llaveLote(item.loteNumero),
                "vencimiento" to vencimientoFinalLote,
                "cantidad" to nuevaCantidadLote,
                "proveedor" to (proveedorOriginal ?: proveedorNombreTx),
                "proveedorId" to (proveedorIdOriginal ?: proveedorIdTx),
                "factura" to (facturaOriginal ?: numFacturaFinal),
                "ultimaEntradaProveedor" to proveedorNombreTx,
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
            val productUpdates = StockLotesContrato.paqueteStock(currentLotes)
            val lotesParaCosto = currentLotes.values.mapNotNull { it as? Map<*, *> }
                .filter { l ->
                    val noVal = l["noValorizado"] == true
                    val costUn = (l["costoUnitario"] as? Number)?.toDouble() ?: 0.0
                    val origen = (l["origen"] as? String).orEmpty()
                    !noVal && costUn > 0.0 && !origen.startsWith("MUESTRA") && !origen.startsWith("DONACION") && !origen.startsWith("SOBRANTE")
                }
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
                productUpdates["precioCompra"] = CalculoFinancieroFactura.redondear2(costoPonderadoLotes / totalFisicoLotes)
            } else if (item.costoUnitarioReal > 0.0) {
                productUpdates["precioCompra"] = CalculoFinancieroFactura.redondear2(item.costoUnitarioReal)
            }
            // Auto-vinculación profesional: si el producto nació sin proveedor (vacío honesto R12),
            // el primer ingreso que lo trae lo deja atado para el próximo pedido. Cero trabajo extra.
            // Misma forma que la puerta única (ProveedorRepository): espejos, limpieza de
            // legados e historial. Si ya tiene proveedor, se respeta (no pisa).
            val esCompraSinProveedor = proveedorIdTx.isBlank() && esPlaceholderProveedor(proveedorNombreTx)
            val provActual = productSnap.getString("proveedor") ?: productSnap.getString("proveedorNombre") ?: productSnap.getString("proveedorBaseNombre") ?: ""
            val autoVincula = !esCompraSinProveedor && esPlaceholderProveedor(provActual) && proveedorNombreTx.isNotBlank()
            if (autoVincula) {
                val provIdVinculo = proveedorIdTx.ifBlank { productSnap.getString("proveedorId") ?: "" }
                val entradaVinculo = ProveedorRepository.entradaHistorialVinculo(
                    proveedorId = provIdVinculo,
                    proveedorNombre = proveedorNombreTx,
                    hastaEl = Timestamp(Date(ahoraMs)),
                    cambiadoPorEmail = usuarioEmail,
                    accion = "ASIGNACION_PROVEEDOR",
                    operacionId = "auto-${item.productoId}-$numFacturaFinal"
                )
                ProveedorRepository.camposVinculo(provIdVinculo, proveedorNombreTx, entradaVinculo)
                    .forEach { (campo, valor) -> productUpdates[campo] = valor }
            }
            // Memoria del costo REAL por proveedor + presentación. Sale de la
            // factura capturada, no de una deducción: la próxima compra de esa
            // presentación con ese proveedor puede precargar este precio.
            // En compras sin proveedor no se guarda memoria por proveedor ficticio.
            if (!esCompraSinProveedor && item.cantidadComprada > 0 && costoTotalItem > 0.0) {
                val costoPresentacion = CalculoFinancieroFactura.redondear2(
                    costoTotalItem / item.cantidadComprada
                )
                if (costoPresentacion > 0.0) {
                    val provRef = proveedorIdTx.ifBlank { proveedorNombreTx }
                    val presRef = item.presentacionId.ifBlank {
                        CalculoFinancieroFactura.nombrePresentacionVisible(item.presentacion)
                    }
                    val claveCosto = "$provRef|$presRef"
                    @Suppress("UNCHECKED_CAST")
                    val costosActuales = (
                        (productSnap.get("costosCompraPresentacion") as? Map<String, Any>)
                            ?: emptyMap()
                        ).toMutableMap()
                    costosActuales[claveCosto] = mapOf(
                        "costo" to costoPresentacion,
                        "fechaMs" to ahoraMs,
                        "fechaLegible" to fechaLegible,
                        "proveedorNombre" to proveedorNombreTx
                    )
                    productUpdates["costosCompraPresentacion"] = costosActuales
                }
            }
            tx.update(productRef, productUpdates)
            // Kardex
            val kardexProveedor = proveedorNombreTx
            val kardexFactura = numFacturaFinal
            val motivoKardex = if (esRecepcionPedido) {
                "Recepción de orden ${pedidoId.orEmpty()} (Comprobante $kardexFactura)"
            } else {
                "Ingreso por compra (Comprobante $kardexFactura)"
            }
            val detalleNotas = if (item.factorContenido > 1.0) {
                val desglose = if (item.bonificacionGratis > 0) {
                    "Compradas: ${item.cantidadComprada} ${item.presentacion} · Regalo/Bonificación: ${item.bonificacionGratis} ${item.presentacion}"
                } else {
                    "Compra: ${item.cantidadComprada} ${item.presentacion}"
                }
                "$desglose → ${PresentacionCompraHelper.formatearCantidad(item.cantidadTotal)} und. de estante " +
                    "(1 ${item.presentacion} = ${PresentacionCompraHelper.formatearCantidad(item.factorContenido)} ${item.unidadContenido.ifBlank { "de contenido" }})"
            } else if (item.bonificacionGratis > 0) {
                "Compradas: ${item.cantidadComprada} · Regalo/Bonificación: ${item.bonificacionGratis}"
            } else {
                "Compra de ${item.cantidadComprada} ${item.presentacion}"
            }
            val notasKardex = if (autoVincula) "$detalleNotas · Producto vinculado a $proveedorNombreTx" else detalleNotas
            val movimientoData = mapOf(
                "id" to movimientoId,
                "tipo" to if (esRecepcionPedido || numFacturaFinal.isNotBlank()) "ENTRADA_COMPRA" else "INVENTARIO_INICIAL",
                "productoId" to item.productoId,
                "productoNombre" to item.productoNombre,
                "empaque" to item.presentacion,
                "empaqueComercial" to item.presentacion,
                "cantidad" to item.cantidadTotal.toDouble(),
                "cantidadTotal" to item.cantidadTotal.toDouble(),
                "cantidadComercial" to item.cantidadComprada.toDouble(),
                "cantidadComprada" to item.cantidadComprada.toDouble(),
                "bonificacionGratis" to item.bonificacionGratis.toDouble(),
                "factorContenido" to item.factorContenido,
                "unidadContenido" to item.unidadContenido,
                "contenidoPresentaciones" to item.contenidoPresentaciones,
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
                "usuarioNombre" to usuarioFirmante(usuarioNombre),
                "pedidoId" to (pedidoId ?: ""),
                "origen" to if (esRecepcionPedido) "RECEPCION_PEDIDO" else "INGRESO_DIRECTO",
                "motivo" to motivoKardex,
                "notas" to notasKardex,
                "fecha" to FieldValue.serverTimestamp(),
                "fechaMs" to ahoraMs
            )
            tx.set(movimientoRef, movimientoData)
            itemsFacturaList.add(
                FacturaContrato.itemFactura(
                    productoId = item.productoId,
                    productoNombre = item.productoNombre,
                    empaque = item.presentacion,
                    loteNumero = item.loteNumero,
                    vencimiento = vencimientoFinalLote,
                    cantidadTotal = item.cantidadTotal.toDouble(),
                    cantidadComprada = item.cantidadComprada.toDouble(),
                    bonificacionGratis = item.bonificacionGratis.toDouble(),
                    costoTotal = costoTotalItem,
                    costoUnitario = item.costoUnitarioReal,
                    factorContenido = item.factorContenido,
                    unidadContenido = item.unidadContenido,
                    contenidoPresentaciones = item.contenidoPresentaciones
                )
            )
        }
        return ResultadoItems(
            numFacturaFinal = numFacturaFinal,
            itemsFacturaList = itemsFacturaList,
            totalCostoCalculado = totalCostoCalculado
        )
    }

    /**
     * Impide que una compra real se fusione con un lote de muestra o donación.
     *
     * Un lote sin valorizar no tiene costo de compra. Si la recepción sumara
     * mercadería comprada a ese lote, la marca `noValorizado` desaparecería,
     * las muestras quedarían vendibles y el costo de la compra se diluiría
     * entre unidades que nunca costaron nada. En ese caso se pide un número
     * de lote distinto para la mercadería comprada.
     *
     * @param numeroLote Número escrito en la recepción.
     * @param loteExistente Lote ya guardado con ese número, o null si es nuevo.
     * @throws IllegalArgumentException si el lote existente es una muestra o donación.
     */
    internal fun validarCompraSobreLoteExistente(numeroLote: String, loteExistente: Map<*, *>?) {
        if (loteExistente == null) return
        if (loteExistente["noValorizado"] == true) {
            throw IllegalArgumentException(
                "El lote ${numeroLote.trim().uppercase()} es una muestra o donación y no puede recibir mercadería comprada. " +
                    "Usa un número de lote distinto para la compra; así la muestra conserva su control y la compra su costo real."
            )
        }
    }
}