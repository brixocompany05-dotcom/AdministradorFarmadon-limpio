package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.datos.PedidoContrato
import com.app.administradorfarmadon.compras.logica.RepartoDevolucionPedidoHelper
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Handler especializado para RegistrarDevolucionProveedor (R1, R3, R14).
 * Registra ÚNICAMENTE el hecho físico de la devolución al proveedor:
 * - Descuenta unidades de stock y lote.
 * - Registra la salida en Kardex (SALIDA_DEVOLUCION_PROVEEDOR).
 * - Guarda guía y motivo en expediente provisional (reclamos_proveedores).
 * - Actualiza el historial físico del pedido (si proviene de una orden).
 * - Deja constancia en operaciones_compras.
 * NUNCA registra pagos, no modifica facturas, no genera nota de crédito ni crea saldo a favor.
 */
internal object DevolucionProveedorHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.RegistrarDevolucionProveedor,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.productId.isBlank() || cmd.loteNumero.isBlank() || cmd.cantidadDevuelta <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Datos insuficientes para la devolución."),
                "Datos insuficientes para registrar la devolución."
            )
        }
        if (!cmd.cantidadDevuelta.isFinite() || cmd.cantidadDevuelta <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La cantidad devuelta debe ser mayor a 0."),
                "La cantidad devuelta debe ser mayor a 0."
            )
        }
        if (cmd.motivo.trim().isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo de devolución es obligatorio."),
                "El motivo de devolución es obligatorio."
            )
        }

        val tiendaRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val productRef = tiendaRef.collection("inventario").document(cmd.productId)
        val reclamoRef = tiendaRef.collection("reclamos_proveedores").document(cmd.operacionId)
        val movRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())

        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = "REGISTRAR_DEVOLUCION_PROVEEDOR",
            operacionId = cmd.operacionId,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            huella = huella,
            fechaMs = ahoraMs,
            fechaLegible = fechaLegible,
            datosAdicionales = mapOf(
                "productoId" to cmd.productId,
                "loteNumero" to cmd.loteNumero.trim().uppercase(),
                "cantidadDevuelta" to cmd.cantidadDevuelta,
                "guiaRetiro" to cmd.guiaRetiro.trim().uppercase()
            )
        )

        val loteNorm = cmd.loteNumero.trim().uppercase()
        val modNorm = cmd.modalidadCompensacion.trim().uppercase()
        val reclamoAbiertoId = try {
            tiendaRef.collection("reclamos_proveedores")
                .whereEqualTo("productoId", cmd.productId)
                .get()
                .await()
                .documents
                .firstOrNull { doc ->
                    val docEstado = (doc.getString("estado") ?: "").trim().uppercase()
                    val docLote = (doc.getString("loteNumero") ?: "").trim().uppercase()
                    val docMod = (doc.getString("modalidadCompensacion") ?: "").trim().uppercase()
                    docEstado == "PENDIENTE_NOTA_CREDITO" &&
                        docLote == loteNorm &&
                        docMod == modNorm
                }
                ?.id
        } catch (_: Exception) {
            null
        }

        return try {
            db.runTransaction { tx ->
                // 1. Verificación del registro durable de operaciones (R14)
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("Esta devolución ya estaba registrada; el stock no se descontó otra vez.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                // 2. Lectura del producto y lote
                val snapProduct = tx.get(productRef)
                if (!snapProduct.exists()) throw IllegalStateException("El producto no existe en inventario.")

                @Suppress("UNCHECKED_CAST")
                val lotesMap = ((snapProduct.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()) as MutableMap<Any?, Any?>
                val resLote = FechaVencimientoHelper.resolverLote(lotesMap, cmd.loteNumero)
                    ?: throw IllegalStateException("El lote '${cmd.loteNumero}' ya no existe en inventario.")

                val cleanKey = resLote.first
                @Suppress("UNCHECKED_CAST")
                val loteData = resLote.second as MutableMap<Any?, Any?>

                val cantDisponible = (loteData["cantidad"] as? Number)?.toDouble() ?: 0.0
                val cantBloqueada = (loteData["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0

                if (cmd.cantidadDevuelta > cantDisponible + cantBloqueada + 0.001) {
                    throw IllegalArgumentException(
                        "Solo hay ${cantDisponible + cantBloqueada} unidades en el lote ${cmd.loteNumero} " +
                            "($cantDisponible disponibles + $cantBloqueada en cuarentena)."
                    )
                }

                val proveedorIdLote = (loteData["proveedorId"] as? String)?.trim().orEmpty()
                val proveedorNombreLote = ((loteData["proveedor"] as? String) ?: (loteData["proveedorNombre"] as? String) ?: "").trim()
                val facturaNumeroLote = ProductoParser.leerFacturaLote(loteData)

                val esFacturaFormal = ProductoParser.esFacturaFormal(facturaNumeroLote)

                // Lectura opcional de la factura en Cuentas por Pagar (solo si es factura formal)
                // para enlazar pedidoId. Si el lote ingresó sin factura (SIN-FACT-..., S/C) o
                // la compensación es reembolso/reposición, no se bloquea la devolución.
                var snapFactura: com.google.firebase.firestore.DocumentSnapshot? = null
                if (esFacturaFormal) {
                    val cleanFactura = facturaNumeroLote.replace("/", "-").replace(" ", "_")
                    val provKey = if (proveedorIdLote.isNotBlank()) proveedorIdLote else proveedorNombreLote.replace("/", "-").replace(" ", "_")
                    val candidatas = listOf(
                        tiendaRef.collection("compras_facturas").document("${provKey}__${cleanFactura}"),
                        tiendaRef.collection("compras_facturas").document(cleanFactura)
                    )
                    for (ref in candidatas) {
                        val s = tx.get(ref)
                        if (s.exists()) {
                            snapFactura = s
                            break
                        }
                    }
                }

                val pedidoIdLote = (loteData["pedidoId"] as? String)?.trim()?.takeIf { it.isNotBlank() }
                    ?: snapFactura?.getString("pedidoId")?.trim().orEmpty()
                val refPedidoAbierto = if (pedidoIdLote.isNotBlank()) FarmadonPaths.pedidosAbiertos(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoIdLote) else null
                val refPedidoHistorial = if (pedidoIdLote.isNotBlank()) FarmadonPaths.pedidosHistorial(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoIdLote) else null
                val pedidoSnapDev = if (refPedidoAbierto != null && refPedidoHistorial != null) com.app.administradorfarmadon.compras.datos.leerPedidoEnTx(tx, refPedidoAbierto, refPedidoHistorial) else null

                val costoUnitarioLote = CostoRealLote.costoUnitario(loteData)
                val montoTotalReclamo = CostoRealLote.monto(cmd.cantidadDevuelta, costoUnitarioLote)

                val reclamoExistenteRef = if (!reclamoAbiertoId.isNullOrBlank()) {
                    tiendaRef.collection("reclamos_proveedores").document(reclamoAbiertoId)
                } else null
                val snapReclamoExistente = if (reclamoExistenteRef != null) tx.get(reclamoExistenteRef) else null
                val puedeConsolidarReclamo = snapReclamoExistente != null &&
                    snapReclamoExistente.exists() &&
                    (snapReclamoExistente.getString("estado") ?: "").trim().uppercase() == "PENDIENTE_NOTA_CREDITO" &&
                    (snapReclamoExistente.getString("loteNumero") ?: "").trim().uppercase() == loteNorm &&
                    (snapReclamoExistente.getString("modalidadCompensacion") ?: "").trim().uppercase() == modNorm

                // 3. FASE DE ESCRITURAS (multidocumento atómica)
                // 3.1. Deducción de stock: primero lo retenido (si la devolución
                // nace de una cuarentena), luego lo disponible. Así una unidad
                // apartada para el proveedor no se libera a la venta por error.
                var restoDevolucion = cmd.cantidadDevuelta
                val descuentoBloqueado = minOf(cantBloqueada, restoDevolucion)
                val restoBloqueado = (cantBloqueada - descuentoBloqueado).coerceAtLeast(0.0)
                restoDevolucion -= descuentoBloqueado
                val restoDisponible = (cantDisponible - restoDevolucion).coerceAtLeast(0.0)
                val loteAgotado = restoDisponible < 0.001 && restoBloqueado < 0.001

                if (loteAgotado) {
                    lotesMap.remove(cleanKey)
                } else {
                    loteData["cantidad"] = restoDisponible
                    if (restoBloqueado > 0.001) {
                        loteData["cantidadBloqueada"] = restoBloqueado
                    } else {
                        loteData.remove("cantidadBloqueada")
                        loteData["estadoSanitario"] = "ACTIVO_DISPONIBLE"
                    }
                    loteData["ultimaDevolucion"] = Timestamp(Date(ahoraMs))
                    lotesMap[cleanKey] = loteData
                }

                // R25: el paquete de stock sale del Padre único; si su forma cambia, este camino cambia solo.
                val updatesProducto = StockLotesContrato.paqueteStock(lotesMap)
                tx.update(productRef, updatesProducto)

                // 3.2. Kardex
                val refDoc = cmd.guiaRetiro.trim().uppercase().ifBlank { facturaNumeroLote }
                val movData = mapOf(
                    "id" to movRef.id,
                    "tipo" to "SALIDA_DEVOLUCION_PROVEEDOR",
                    "productoId" to cmd.productId,
                    "productoNombre" to (snapProduct.getString("nombre") ?: ""),
                    "empaque" to (snapProduct.getString("empaque") ?: ""),
                    "cantidadComercial" to -cmd.cantidadDevuelta,
                    "cantidadTotal" to -cmd.cantidadDevuelta,
                    "cantidad" to -cmd.cantidadDevuelta,
                    "loteNumero" to cmd.loteNumero.trim().uppercase(),
                    "referenciaNumero" to refDoc,
                    "costoTotal" to montoTotalReclamo,
                    "costoUnitario" to costoUnitarioLote,
                    "proveedorNombre" to proveedorNombreLote,
                    "facturaNumero" to facturaNumeroLote,
                    "guiaRetiro" to cmd.guiaRetiro.trim().uppercase(),
                    "motivo" to cmd.motivo.trim(),
                    "notas" to "Devolución a proveedor · ${cmd.motivo.trim()}",
                    "modalidadCompensacion" to cmd.modalidadCompensacion.trim(),
                    "usuarioEmail" to cmd.usuarioEmail,
                    "fecha" to FieldValue.serverTimestamp(),
                    "fechaMs" to ahoraMs
                )
                tx.set(movRef, movData)

                // 3.3. Reclamo al proveedor: si ya hay uno pendiente del mismo lote y
                // misma modalidad (ej. 2da botella del mismo lote a Reembolso/Nota),
                // se suma al expediente abierto para no duplicar tarjetas.
                if (puedeConsolidarReclamo && reclamoExistenteRef != null && snapReclamoExistente != null) {
                    val cantPrevia = (snapReclamoExistente.get("cantidadDevuelta") as? Number)?.toDouble() ?: 0.0
                    val montoPrevio = (snapReclamoExistente.get("montoTotal") as? Number)?.toDouble() ?: 0.0
                    val nuevaCantidad = cantPrevia + cmd.cantidadDevuelta
                    val nuevoMonto = kotlin.math.round((montoPrevio + montoTotalReclamo) * 100.0) / 100.0
                    val guiaPrevia = (snapReclamoExistente.getString("guiaRetiro") ?: "").trim().uppercase()
                    val guiaNueva = cmd.guiaRetiro.trim().uppercase()
                    val guiaCombinada = listOf(guiaPrevia, guiaNueva)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" · ")
                    val motivoPrevio = (snapReclamoExistente.getString("motivo") ?: "").trim()
                    val motivoCombinado = listOf(motivoPrevio, cmd.motivo.trim())
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" · ")
                    tx.update(
                        reclamoExistenteRef,
                        mapOf(
                            "cantidadDevuelta" to nuevaCantidad,
                            "montoTotal" to nuevoMonto,
                            "guiaRetiro" to guiaCombinada,
                            "motivo" to motivoCombinado,
                            "actualizadoEl" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val reclamoData = mapOf(
                        "id" to reclamoRef.id,
                        "clienteId" to cmd.farmaciaId,
                        "sucursalId" to cmd.sucursalId,
                        "productoId" to cmd.productId,
                        "productoNombre" to (snapProduct.getString("nombre") ?: ""),
                        "loteNumero" to loteNorm,
                        "cantidadDevuelta" to cmd.cantidadDevuelta,
                        "costoUnitario" to costoUnitarioLote,
                        "montoTotal" to montoTotalReclamo,
                        "proveedorId" to proveedorIdLote,
                        "proveedorNombre" to proveedorNombreLote,
                        "facturaOrigen" to facturaNumeroLote,
                        "condicionPago" to cmd.condicionPagoFactura.trim()
                            .ifBlank { (loteData["condicionPago"] as? String).orEmpty() },
                        "vencimientoPago" to cmd.vencimientoPagoFactura.trim()
                            .ifBlank { (loteData["fechaVencimientoPago"] as? String).orEmpty() },
                        "guiaRetiro" to cmd.guiaRetiro.trim().uppercase(),
                        "motivo" to cmd.motivo.trim(),
                        "modalidadCompensacion" to cmd.modalidadCompensacion.trim(),
                        "estado" to "PENDIENTE_NOTA_CREDITO",
                        "usuarioRegistroEmail" to cmd.usuarioEmail,
                        "creadoEl" to FieldValue.serverTimestamp()
                    )
                    tx.set(reclamoRef, reclamoData)
                }

                // 3.4. Actualización del historial físico del pedido (si proviene de una orden).
                // Lista concreta (no arrayUnion): el doc puede moverse a historial en la misma tx.
                if (refPedidoAbierto != null && refPedidoHistorial != null && pedidoSnapDev != null && pedidoSnapDev.exists()) {
                    val estadoPedido = pedidoSnapDev.getString("estado")?.trim().orEmpty()
                    val itemsPedido = (pedidoSnapDev.get("items") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                    val resDev = RepartoDevolucionPedidoHelper.aplicarDevolucionEnOrden(
                        itemsRaw = itemsPedido,
                        productoIdDevolver = cmd.productId,
                        unidadesADevolver = cmd.cantidadDevuelta.toInt(),
                        estadoActualPedido = estadoPedido
                    )
                    val updatesPedido = mutableMapOf<String, Any>(
                        "items" to resDev.itemsActualizadosMap,
                        "estado" to resDev.nuevoEstadoPedido,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                    val devolucionHistorial = PedidoContrato.devolucionProveedor(
                        id = cmd.operacionId,
                        tipo = "DEVOLUCION_FISICA",
                        productoId = cmd.productId,
                        productoNombre = (snapProduct.getString("nombre") ?: ""),
                        loteNumero = cmd.loteNumero,
                        cantidadDevuelta = cmd.cantidadDevuelta,
                        guiaRetiro = cmd.guiaRetiro,
                        motivo = cmd.motivo,
                        fechaLegible = fechaLegible,
                        fechaMs = ahoraMs,
                        usuarioEmail = cmd.usuarioEmail
                    )
                    @Suppress("UNCHECKED_CAST")
                    val devolucionesPrevias = (pedidoSnapDev.get("devoluciones") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                    devolucionesPrevias.add(devolucionHistorial)
                    updatesPedido["devoluciones"] = devolucionesPrevias
                    com.app.administradorfarmadon.compras.datos.aplicarEstadoYUbicar(tx, refPedidoAbierto, refPedidoHistorial, pedidoSnapDev, updatesPedido)
                }

                // 3.5. Registro durable en operaciones_compras
                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Devolución registrada; stock actualizado.")
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al registrar la devolución.",
                mensajeFallbackReintentable = "No se pudo confirmar si la devolución fue guardada."
            )
        }
    }
}
