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
        if ((cmd.cantidadDevuelta % 1.0) != 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La cantidad devuelta debe ser un número entero (no se admiten fracciones: ${cmd.cantidadDevuelta})."),
                "La cantidad devuelta debe ser un número entero (no se admiten fracciones: ${cmd.cantidadDevuelta})."
            )
        }
        if (cmd.motivo.trim().isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo de devolución es obligatorio."),
                "El motivo de devolución es obligatorio."
            )
        }
        if (cmd.guiaRetiro.trim().isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La guía de retiro o comprobante físico es obligatorio."),
                "La guía de retiro o comprobante físico es obligatorio."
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

                if (cmd.cantidadDevuelta > cantDisponible) {
                    throw IllegalArgumentException("Solo hay $cantDisponible unidades disponibles en el lote ${cmd.loteNumero} ($cantBloqueada en cuarentena).")
                }

                val proveedorIdLote = (loteData["proveedorId"] as? String)?.trim().orEmpty()
                val proveedorNombreLote = ((loteData["proveedor"] as? String) ?: (loteData["proveedorNombre"] as? String) ?: "").trim()
                val facturaNumeroLote = ProductoParser.leerFacturaLote(loteData)

                val esSC = !ProductoParser.esFacturaFormal(facturaNumeroLote) && (facturaNumeroLote.equals("S/C", ignoreCase = true) || facturaNumeroLote.startsWith("S/C", ignoreCase = true))

                // Si el lote es formal y no tiene factura válida, detenerse antes de descontar stock
                if (!esSC && facturaNumeroLote.isBlank()) {
                    throw IllegalStateException("El lote formal '${cmd.loteNumero}' no cuenta con número de factura válido. No se puede procesar la devolución física.")
                }

                // Lectura de la factura y del pedido ANTES de cualquier escritura (Firestore: reads before writes)
                var snapFactura: com.google.firebase.firestore.DocumentSnapshot? = null
                if (!esSC && facturaNumeroLote.isNotBlank()) {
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
                    if (snapFactura == null) {
                        throw IllegalStateException("La factura $facturaNumeroLote no existe en Cuentas por Pagar. No se puede procesar la devolución física.")
                    }
                }

                val pedidoIdLote = (loteData["pedidoId"] as? String)?.trim()?.takeIf { it.isNotBlank() }
                    ?: snapFactura?.getString("pedidoId")?.trim().orEmpty()
                val refPedidoAbierto = if (pedidoIdLote.isNotBlank()) FarmadonPaths.pedidosAbiertos(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoIdLote) else null
                val refPedidoHistorial = if (pedidoIdLote.isNotBlank()) FarmadonPaths.pedidosHistorial(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoIdLote) else null
                val pedidoSnapDev = if (refPedidoAbierto != null && refPedidoHistorial != null) com.app.administradorfarmadon.compras.datos.leerPedidoEnTx(tx, refPedidoAbierto, refPedidoHistorial) else null

                val costoUnitarioLote = CostoRealLote.costoUnitario(loteData)
                val montoTotalReclamo = CostoRealLote.monto(cmd.cantidadDevuelta, costoUnitarioLote)

                // 3. FASE DE ESCRITURAS (multidocumento atómica)
                // 3.1. Deducción de stock y marca de actividad (R13)
                val restoDisponible = (cantDisponible - cmd.cantidadDevuelta).coerceAtLeast(0.0)
                val loteAgotado = restoDisponible < 0.001 && cantBloqueada < 0.001

                if (loteAgotado) {
                    lotesMap.remove(cleanKey)
                } else {
                    loteData["cantidad"] = restoDisponible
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

                // 3.3. Reclamo provisional (PENDIENTE_NOTA_CREDITO - sin tocar finanzas de la factura)
                val reclamoData = mapOf(
                    "id" to reclamoRef.id,
                    "clienteId" to cmd.farmaciaId,
                    "sucursalId" to cmd.sucursalId,
                    "productoId" to cmd.productId,
                    "productoNombre" to (snapProduct.getString("nombre") ?: ""),
                    "loteNumero" to cmd.loteNumero.trim().uppercase(),
                    "cantidadDevuelta" to cmd.cantidadDevuelta,
                    "costoUnitario" to costoUnitarioLote,
                    "montoTotal" to montoTotalReclamo,
                    "proveedorId" to proveedorIdLote,
                    "proveedorNombre" to proveedorNombreLote,
                    "facturaOrigen" to facturaNumeroLote,
                    "guiaRetiro" to cmd.guiaRetiro.trim().uppercase(),
                    "motivo" to cmd.motivo.trim(),
                    "modalidadCompensacion" to cmd.modalidadCompensacion.trim(),
                    "estado" to "PENDIENTE_NOTA_CREDITO",
                    "usuarioRegistroEmail" to cmd.usuarioEmail,
                    "creadoEl" to FieldValue.serverTimestamp()
                )
                tx.set(reclamoRef, reclamoData)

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

                ResultadoOperacionFinanciera.Aplicada("Devolución registrada; stock actualizado. Nota de crédito pendiente.")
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
