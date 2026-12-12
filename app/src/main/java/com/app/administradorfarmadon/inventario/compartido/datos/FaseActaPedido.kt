package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compras.datos.aplicarEstadoYUbicar
import com.app.administradorfarmadon.compras.datos.versionIncrementada
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.logica.debeLiberarPuntero
import com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.recepcion.datos.RecepcionContrato
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction

/**
 * Asienta el acta de entrega en el pedido: congela lo recibido de hoy sobre
 * las líneas, calcula el estado nuevo (RECIBIDO / ENTREGA_PARCIAL /
 * COMPLETADA_AJUSTE), acumula el monto facturado y libera el puntero de orden
 * viva si el pedido quedó terminal. Solo toca lo pendiente: lo ya ocurrido
 * queda intacto.
 */
internal object FaseActaPedido {

    /**
     * Asienta de forma atómica en transacción Firestore el acta de entrega sobre el pedido,
     * congelando costos reales de hoy, actualizando líneas, recalculando totales y liberando
     * el puntero de orden viva si la orden alcanza estado terminal (R25, R9).
     */
    fun asentar(
        tx: Transaction,
        db: FirebaseFirestore,
        farmaciaId: String,
        sucursalId: String,
        cmd: ComandoIngresoMercaderia,
        pedido: PedidoFresco,
        items: ResultadoItems,
        factura: ResultadoFactura,
        itemsConIngreso: List<ItemRecepcionEntrega>,
        idEntregaFinal: String,
        esFacturaFormal: Boolean,
        ahoraMs: Long,
        fechaLegible: String
    ) {
        val pedidoId = cmd.pedidoId.orEmpty()
        // Costo REAL de hoy por producto (lo facturado en esta recepción,
        // no el precio mutable de la línea): es lo que se congela.
        // Si el proveedor trajo una presentación distinta, al pedido solo se le
        // asigna el costo de las unidades equivalentes que cubren lo pedido;
        // el resto vive en la factura y el stock, no en la línea del pedido.
        val costoRealHoyPorProducto = itemsConIngreso
            .groupBy { it.productoId.trim() }
            .mapValues { (_, lineas) ->
                lineas.sumOf { item ->
                    if (item.presentacionCambiada) {
                        val factorPedido = item.factorPedido.takeIf { it > 0.0 } ?: 1.0
                        val unidadesBaseRecibidas =
                            (item.cantidadComprada + item.bonificacionGratis) * item.factorContenido
                        val unidadesBaseCubiertas = item.cantidadPedidoEquivalente * factorPedido
                        if (unidadesBaseRecibidas > 0.0) {
                            item.costoTotalReal * (unidadesBaseCubiertas / unidadesBaseRecibidas)
                        } else 0.0
                    } else {
                        item.costoTotalReal
                    }
                }
            }
        val updatedItemsList = pedido.itemsRaw.map { rawMap ->
            val prodId = (rawMap["productoId"] as? String ?: "").trim()
            // C5 (raíz): solo las unidades COMPRADAS cierran el saldo del pedido.
            // El regalo entra al stock como mercadería física, pero no da por
            // surtida una línea que el proveedor aún no entregó pagada.
            val unidadesRecibidasHoy = itemsConIngreso
                .filter { it.productoId.trim().equals(prodId, ignoreCase = true) }
                .sumOf { item ->
                    if (item.presentacionCambiada) {
                        item.cantidadPedidoEquivalente
                    } else {
                        item.cantidadComprada
                    }
                }
            val unidadesRegaladasHoy = itemsConIngreso
                .filter { it.productoId.trim().equals(prodId, ignoreCase = true) }
                .sumOf { it.bonificacionGratis }
            val prev = (rawMap["cantidadRecibida"] as? Number)?.toInt()
                ?: (rawMap["cantidadRecibida"] as? String)?.toIntOrNull()
                ?: 0
            val prevRegalada = (rawMap["cantidadRegalada"] as? Number)?.toInt()
                ?: (rawMap["cantidadRegalada"] as? String)?.toIntOrNull()
                ?: 0
            val nuevo = prev + unidadesRecibidasHoy
            val nuevaRegalada = prevRegalada + unidadesRegaladasHoy
            val precioLinea = (rawMap["precioCompra"] as? Number)?.toDouble() ?: 0.0
            // Legado: si el documento no tiene totalCostoRecibido pero ya había
            // recibido unidades, se estima AHORA al precio de la línea porque el
            // costo real de ese pasado ya no se puede recuperar. Sin esto,
            // la primera recepción posterior borraría el costo de lo ya entrado.
            val costoRecibidoPrev = (rawMap["totalCostoRecibido"] as? Number)?.toDouble()
                ?: if (prev > 0) prev * precioLinea else 0.0
            // Congelado con el costo REAL de hoy (S/7 facturado, no S/5 de línea):
            // lo ya ocurrido no se reescribe cuando el precio cambia después.
            val costoRecibidoNuevo = CalculoFinancieroFactura.redondear2(
                (costoRecibidoPrev + (costoRealHoyPorProducto[prodId] ?: 0.0)).coerceAtLeast(0.0)
            )
            rawMap.toMutableMap().apply {
                put("cantidadRecibida", nuevo)
                put("cantidadRegalada", nuevaRegalada)
                put("totalCostoRecibido", costoRecibidoNuevo)
            }
        }
        // Paso 6: la diferencia queda como dato estructurado, no como texto
        // perdido. Es la misma verdad ya verificada arriba: sin papel o
        // sin descuadre no se persiste diferencia.
        val causaActaTx = cmd.causaDiferencia.trim()
        val causaValidaActaTx = CausaDiferenciaPapel.esValida(causaActaTx)
        val verdadActa = factura.verdadActa
        val papelActaTx = verdadActa?.papel ?: 0.0
        val recibidoActaTx = verdadActa?.recibido ?: 0.0
        val descuadreActaTx = verdadActa?.diferencia ?: 0.0
        val hayDescuadreActaTx = verdadActa != null && kotlin.math.abs(descuadreActaTx) > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
        val itemsEntregaMap = itemsConIngreso.map { it2 ->
            RecepcionContrato.itemRecepcion(it2)
        }
        val entregaData = RecepcionContrato.recepcionEntrega(
            id = idEntregaFinal,
            fechaLegible = fechaLegible,
            fechaMs = ahoraMs,
            usuarioNombre = usuarioFirmante(cmd.usuarioNombre),
            usuarioEmail = cmd.usuarioEmail,
            numeroFactura = items.numFacturaFinal,
            facturaId = if (esFacturaFormal) (factura.effectiveFacturaId ?: "") else "",
            fechaEmisionPapel = if (cmd.fechaEmisionPapel.trim().isNotBlank()) cmd.fechaEmisionPapel.trim() else "",
            condicionPago = cmd.condicionPago,
            fechaVencimientoPago = cmd.fechaVencimientoPago,
            montoFactura = if (cmd.montoFactura > 0) cmd.montoFactura else CalculoFinancieroFactura.redondear2(items.totalCostoCalculado),
            montoPagado = if (esFacturaFormal) factura.montoPagadoEstaEntrega else 0.0,
            cierreConAjuste = cmd.cerrarConAjuste,
            origen = "RECEPCION_PEDIDO",
            tipo = "RECEPCION",
            motivo = "",
            conDevolucion = false,
            unidadesDevueltas = 0,
            notas = cmd.notasActa.trim(),
            papelMonto = if (hayDescuadreActaTx) papelActaTx else 0.0,
            recibidoAcumulado = if (hayDescuadreActaTx) recibidoActaTx else 0.0,
            diferenciaPapel = if (hayDescuadreActaTx) descuadreActaTx else 0.0,
            causaDiferencia = if (hayDescuadreActaTx && causaValidaActaTx) causaActaTx else "",
            detalleDiferencia = if (hayDescuadreActaTx) cmd.detalleDiferencia.trim() else "",
            items = itemsEntregaMap
        )
        val itemsConDescarte = if (cmd.faltantesDescartados.isNotEmpty()) {
            updatedItemsList.map { item ->
                val prodId = (item["productoId"] as? String ?: "").trim()
                if (prodId in cmd.faltantesDescartados) {
                    val recibida = (item["cantidadRecibida"] as? Number)?.toInt()
                        ?: (item["cantidadRecibida"] as? String)?.toIntOrNull()
                        ?: 0
                    item.toMutableMap().apply { put("cantidad", recibida) }
                } else item
            }
        } else updatedItemsList
        val todasCompletas = itemsConDescarte.all {
            val pedida = (it["cantidad"] as? Number)?.toInt()
                ?: (it["cantidad"] as? String)?.toIntOrNull()
                ?: 0
            val recibida = (it["cantidadRecibida"] as? Number)?.toInt()
                ?: (it["cantidadRecibida"] as? String)?.toIntOrNull()
                ?: 0
            pedida <= 0 || recibida >= pedida
        }
        val nuevoEstado = when {
            cmd.cerrarConAjuste -> "COMPLETADA_AJUSTE"
            todasCompletas -> "RECIBIDO"
            else -> "ENTREGA_PARCIAL"
        }
        if (!MaquinaEstadosPedido.puedeTransicionar(pedido.estadoActual, nuevoEstado)) {
            throw IllegalStateException("Transición de estado prohibida: '${pedido.estadoActual}' no puede cambiar a '$nuevoEstado'.")
        }
        val montoPrevio = pedido.snap.getDouble("montoFacturadoReal") ?: 0.0
        val montoEstaEntrega = if (cmd.faltantesDescartados.isNotEmpty()) {
            CalculoFinancieroFactura.redondear2(items.totalCostoCalculado)
        } else if (cmd.montoFactura > 0) cmd.montoFactura else CalculoFinancieroFactura.redondear2(items.totalCostoCalculado)
        // S/C = ingreso sin papel contable ni deuda. No altera montoFacturadoReal.
        // Paso 3: la orden acumula lo mismo que la factura — el papel si
        // existe, y si no, lo que va entrando. Antes, el reuso se quedaba
        // con el monto de la primera y la orden contradecía a la factura.
        val nuevoMontoFacturado = if (!esFacturaFormal) {
            montoPrevio
        } else if (factura.esReusoFactura) {
            val papelOrdenTx = factura.montoTotalReuso.takeIf { it > 0.0 }
            if (papelOrdenTx != null && papelOrdenTx > 0.0) {
                if (montoPrevio > 0.0) montoPrevio else CalculoFinancieroFactura.redondear2(papelOrdenTx)
            } else {
                CalculoFinancieroFactura.redondear2(
                    montoPrevio + CalculoFinancieroFactura.redondear2(items.totalCostoCalculado)
                )
            }
        } else {
            CalculoFinancieroFactura.redondear2(montoPrevio + montoEstaEntrega)
        }
        // Lista concreta (no arrayUnion): el doc puede moverse a historial en la misma tx.
        val itemsFinales = if (cmd.faltantesDescartados.isNotEmpty()) itemsConDescarte else updatedItemsList
        val refPedidoAbierto = FarmadonPaths.pedidosAbiertos(db, farmaciaId, sucursalId).document(pedidoId)
        val refPedidoHistorial = FarmadonPaths.pedidosHistorial(db, farmaciaId, sucursalId).document(pedidoId)
        val updatesRecepcion = mutableMapOf<String, Any>(
            "items" to itemsFinales,
            "recepciones" to pedido.recepcionesPrevias + entregaData,
            "montoFacturadoReal" to nuevoMontoFacturado,
            "estado" to nuevoEstado,
            "fechaRecepcion" to fechaLegible,
            "recepcionEditandoPor" to "",
            "recepcionEditandoMs" to 0L,
            "actualizadoEl" to FieldValue.serverTimestamp()
        )
        if (cmd.faltantesDescartados.isNotEmpty()) {
            val totalProd = itemsFinales.size
            val totalUni = itemsFinales.sumOf {
                (it["cantidad"] as? Number)?.toInt()
                    ?: (it["cantidad"] as? String)?.toIntOrNull()
                    ?: 0
            }
            val totalInv = CalculoFinancieroFactura.redondear2(
                itemsFinales.sumOf { itMap ->
                    val cant = (itMap["cantidad"] as? Number)?.toInt()
                        ?: (itMap["cantidad"] as? String)?.toIntOrNull()
                        ?: 0
                    val cantRec = (itMap["cantidadRecibida"] as? Number)?.toInt()
                        ?: (itMap["cantidadRecibida"] as? String)?.toIntOrNull()
                        ?: 0
                    val precio = (itMap["precioCompra"] as? Number)?.toDouble() ?: 0.0
                    val costoRec = (itMap["totalCostoRecibido"] as? Number)?.toDouble() ?: 0.0
                    val pendiente = (cant - cantRec).coerceAtLeast(0)
                    costoRec + (pendiente * precio)
                }
            )
            updatesRecepcion["totalProductos"] = totalProd
            updatesRecepcion["totalUnidades"] = totalUni
            updatesRecepcion["totalInversion"] = totalInv
        }
        updatesRecepcion["version"] = versionIncrementada(pedido.snap)
        aplicarEstadoYUbicar(tx, refPedidoAbierto, refPedidoHistorial, pedido.snap, updatesRecepcion)
        if (pedido.punteroRef != null && pedido.punteroSnap != null) {
            val punteroPedidoId = if (pedido.punteroSnap.exists()) pedido.punteroSnap.getString("pedidoId") ?: "" else ""
            if (debeLiberarPuntero(punteroPedidoId, pedidoId, nuevoEstado)) {
                tx.delete(pedido.punteroRef)
            }
        }
    }
}