package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.datos.PedidoContrato
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.recepcion.datos.RecepcionContrato
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.saldoafavor.datos.ContratoSaldoProveedor
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository
import com.app.administradorfarmadon.inventario.compartido.logica.FacturaContrato
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler canónico para RegistrarNotaCreditoFactura (R1, R3, R5.1, R14).
 * Orden estricto de lecturas antes de escrituras:
 * 1. journal (operaciones_compras);
 * 2. factura (compras_facturas);
 * 3. proveedor (proveedores), si la nota genera crédito a favor;
 * 4. pedido (pedidosAbiertos / pedidosHistorial), si la factura proviene de una orden.
 * 5. Escrituras conjuntas y atómicas: ajuste de factura, crédito de proveedor, pedido y journal.
 * La salida física se registra exclusivamente en Inventario; la NC jamás descuenta stock físico.
 */
internal object NotaCreditoHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.RegistrarNotaCreditoFactura,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.facturaId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El ID de la factura es obligatorio."),
                "El ID de la factura es obligatorio."
            )
        }
        val numDoc = cmd.numeroDocumento.trim().uppercase()
        if (numDoc.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El número de la nota de crédito es obligatorio."),
                "El número de la nota de crédito es obligatorio."
            )
        }
        if (cmd.monto <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El monto de la nota de crédito debe ser mayor a 0."),
                "El monto de la nota de crédito debe ser mayor a 0."
            )
        }
        if (cmd.motivo.trim().length < 5) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo debe tener al menos 5 caracteres."),
                "El motivo debe tener al menos 5 caracteres."
            )
        }

        val tiendaRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
        val docRef = FarmadonPaths.comprasFacturas(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.facturaId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)

        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val nuevoAjusteMap = FacturaContrato.ajusteFactura(
            id = cmd.operacionId,
            tipo = "NOTA_CREDITO",
            numeroDocumento = numDoc,
            monto = cmd.monto,
            motivo = cmd.motivo.trim(),
            fechaLegible = fechaLegible,
            fechaMs = ahoraMs,
            usuarioNombre = cmd.usuarioNombre,
            usuarioEmail = cmd.usuarioEmail,
            productoId = cmd.productoId,
            productoNombre = cmd.productoNombre,
            loteNumero = cmd.loteNumero,
            cantidad = cmd.cantidad,
            facturaId = cmd.facturaId,
            huella = huella
        )

        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = "REGISTRAR_NOTA_CREDITO",
            operacionId = cmd.operacionId,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            huella = huella,
            fechaMs = ahoraMs,
            fechaLegible = fechaLegible,
            datosAdicionales = mapOf(
                "facturaId" to cmd.facturaId,
                "numeroDocumento" to numDoc,
                "monto" to cmd.monto,
                "productoId" to cmd.productoId,
                "productoNombre" to cmd.productoNombre,
                "loteNumero" to cmd.loteNumero,
                "cantidad" to cmd.cantidad
            )
        )

        return try {
            db.runTransaction { tx ->
                // 1. Lectura del registro durable de operaciones (R14)
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("La nota de crédito $numDoc ya estaba registrada; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                // 2. Lectura y validación de la factura
                val snapFactura = tx.get(docRef)
                if (!snapFactura.exists()) throw IllegalStateException("La factura no existe.")
                val fact = FacturaCompraRepository.mapear(snapFactura)
                    ?: throw IllegalStateException("No se pudo leer la factura.")

                // Validación de pertenencia multi-tenant y multi-sede (R1)
                if (fact.farmaciaId.isNotBlank() && fact.farmaciaId != cmd.farmaciaId) {
                    throw SecurityException("Aislamiento de farmacia: la factura pertenece a otra farmacia.")
                }
                if (fact.sucursalId.isNotBlank() && fact.sucursalId != cmd.sucursalId) {
                    throw SecurityException("Aislamiento de sede: la factura pertenece a otra sucursal.")
                }

                if (fact.esAnulada) throw IllegalStateException("No se puede ajustar una factura anulada.")
                if (fact.totalPapel <= CalculoFinancieroFactura.TOLERANCIA_RESIDUO) throw IllegalStateException("La factura no tiene un importe válido para aplicar una nota de crédito.")

                // Idempotencia dentro de la factura por número y por ID
                val ajusteMismoNumero = fact.ajustesFactura.firstOrNull {
                    it.numeroDocumento.trim().equals(numDoc, ignoreCase = true)
                }
                if (ajusteMismoNumero != null && ajusteMismoNumero.id != cmd.operacionId) {
                    return@runTransaction ResultadoOperacionFinanciera.Conflicto(
                        "La nota de crédito $numDoc ya está registrada en esta factura con otro identificador."
                    )
                }

                val ajusteMismoId = fact.ajustesFactura.firstOrNull { it.id == cmd.operacionId }
                if (ajusteMismoId != null) {
                    val coincide = if (ajusteMismoId.huella.isNotBlank()) {
                        ajusteMismoId.huella == huella
                    } else {
                        CalculoFinancieroFactura.sonMontosEquivalentes(ajusteMismoId.monto, cmd.monto) &&
                            ajusteMismoId.numeroDocumento.trim().equals(numDoc, ignoreCase = true)
                    }
                    return@runTransaction if (coincide) {
                        ResultadoOperacionFinanciera.YaAplicada("La nota de crédito $numDoc ya estaba registrada; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una nota de crédito con el mismo identificador pero distintos datos.")
                    }
                }

                val totalAjustesActual = fact.totalAjustes
                val maximoAjustable = (fact.totalPapel - totalAjustesActual).coerceAtLeast(0.0)
                if (cmd.monto > maximoAjustable + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                    throw IllegalArgumentException(
                        "La nota de crédito de ${String.format(Locale.US, "%.2f", cmd.monto)} supera el total ajustable de ${String.format(Locale.US, "%.2f", maximoAjustable)}."
                    )
                }

                // Validación de cantidades por ítem si la nota afecta a un producto (R13, R26)
                if (cmd.productoId.isNotBlank()) {
                    if (cmd.cantidad <= 0.0) {
                        throw IllegalArgumentException(
                            "La cantidad a ajustar para el producto '${cmd.productoNombre.ifBlank { cmd.productoId }}' debe ser mayor a 0."
                        )
                    }
                    val item = CalculoFinancieroFactura.buscarItemFactura(fact.items, cmd.productoId, cmd.loteNumero)
                        ?: throw IllegalArgumentException(
                            "El producto '${cmd.productoNombre.ifBlank { cmd.productoId }}' no existe en esta factura."
                        )

                    val maxAcreditable = CalculoFinancieroFactura.calcularMaximoAcreditableItem(
                        cantidadComprada = item.cantidadComprada,
                        cantidadTotal = item.cantidadTotal
                    )
                    val yaAjustado = CalculoFinancieroFactura.calcularUnidadesAjustadasDeLinea(
                        item = item,
                        itemsFactura = fact.items,
                        ajustes = fact.ajustesFactura
                    )
                    val disp = (maxAcreditable - yaAjustado).coerceAtLeast(0.0)
                    if (cmd.cantidad > disp + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                        val loteTexto = if (item.loteNumero.isNotBlank()) " (Lote ${item.loteNumero})" else ""
                        throw IllegalArgumentException(
                            "La cantidad de la nota (${String.format(Locale.US, "%.2f", cmd.cantidad)}) supera las unidades disponibles de '${item.productoNombre}$loteTexto' (${String.format(Locale.US, "%.2f", disp)} disponibles)."
                        )
                    }
                }

                // Cálculos contables y de saldo a favor generado
                val desglose = fact.desglosePagos
                val totalAbonado = desglose.totalAbonado
                val creditoNuevo = CalculoFinancieroFactura.calcularCreditoNuevoPorNotaCredito(
                    totalPapel = fact.totalPapel,
                    totalAjustesPrevios = totalAjustesActual,
                    montoNuevaNc = cmd.monto,
                    totalAbonadoVigente = totalAbonado
                )

                // 3. Lectura de Proveedor ANTES de escrituras (si genera crédito)
                val provRef = if (creditoNuevo > 0.00) {
                    val provId = fact.proveedorId.trim()
                    if (provId.isBlank()) {
                        throw IllegalStateException(
                            "La nota de crédito deja plata pagada de más y esta factura no tiene proveedor vinculado; vincula el proveedor primero."
                        )
                    }
                    tiendaRef.collection("proveedores").document(provId)
                } else null
                val provSnap = provRef?.let { tx.get(it) }

                if (creditoNuevo > 0.00) {
                    if (provSnap == null || !provSnap.exists()) {
                        throw IllegalStateException(
                            "El proveedor '${fact.proveedorNombre.ifBlank { fact.proveedorId }}' no existe en el sistema. No se puede generar crédito a favor."
                        )
                    }
                }

                // 4. Lectura de Pedido ANTES de escrituras (si existe orden asociada).
                // Dos nodos: abiertos primero (caso normal), historial después. Sin queries en tx.
                val pedidoId = fact.pedidoId.trim()
                val refPedidoAbierto = if (pedidoId.isNotBlank()) FarmadonPaths.pedidosAbiertos(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoId) else null
                val refPedidoHistorial = if (pedidoId.isNotBlank()) FarmadonPaths.pedidosHistorial(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoId) else null
                val pedidoSnap = if (refPedidoAbierto != null && refPedidoHistorial != null) com.app.administradorfarmadon.compras.datos.leerPedidoEnTx(tx, refPedidoAbierto, refPedidoHistorial) else null

                // ── 5. ESCRITURAS ATÓMICAS (ninguna lectura posterior) ──

                // 5.1. Actualización de la Factura
                val nuevoTotalAjustes = totalAjustesActual + cmd.monto
                val nuevoTotalEfectivo = CalculoFinancieroFactura.calcularTotalEfectivo(fact.totalPapel, nuevoTotalAjustes)
                val saldoRestante = CalculoFinancieroFactura.calcularSaldoPendiente(nuevoTotalEfectivo, totalAbonado, fact.esAnulada)
                val nuevoEstado = CalculoFinancieroFactura.clasificarEstadoPago(
                    saldoPendiente = saldoRestante,
                    totalAbonadoVigente = totalAbonado,
                    esAnulada = fact.esAnulada,
                    totalPapel = fact.totalPapel,
                    totalAjustes = nuevoTotalAjustes,
                    dineroReal = desglose.dineroReal,
                    creditoAplicado = desglose.creditoAplicado
                )

                val ajustesActualizados = fact.ajustesFactura.map { a ->
                    FacturaContrato.ajusteFactura(a, productoNombre = a.productoNombre, facturaId = fact.id)
                }.toMutableList()
                ajustesActualizados.add(nuevoAjusteMap)

                tx.update(
                    docRef,
                    mapOf(
                        "ajustesFactura" to ajustesActualizados,
                        "estadoPago" to nuevoEstado,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                // 5.2. Actualización del Proveedor (si genera crédito)
                if (creditoNuevo > 0.00 && provRef != null && provSnap != null) {
                    val saldoActual = provSnap.getDouble("saldoAFavor") ?: 0.0
                    val nuevoSaldo = CalculoFinancieroFactura.redondear2(saldoActual + creditoNuevo)
                    val entradaSaldo = ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                        id = cmd.operacionId,
                        tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                        monto = creditoNuevo,
                        facturaId = cmd.facturaId,
                        facturaNumero = fact.numeroFactura,
                        facturaOrigen = fact.numeroFactura,
                        creditoId = cmd.operacionId,
                        notaCreditoId = cmd.operacionId,
                        numeroDocumento = numDoc,
                        documento = numDoc,
                        origenNota = numDoc,
                        motivo = cmd.motivo.trim(),
                        fechaLegible = fechaLegible,
                        fechaMs = ahoraMs,
                        usuarioNombre = cmd.usuarioNombre,
                        usuarioEmail = cmd.usuarioEmail,
                        creditoAnterior = saldoActual,
                        creditoNuevo = creditoNuevo
                    )
                    @Suppress("UNCHECKED_CAST")
                    val historial = (provSnap.get("historialSaldoAFavor") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                    historial.add(entradaSaldo)
                    tx.update(
                        provRef,
                        mapOf(
                            "saldoAFavor" to nuevoSaldo,
                            "historialSaldoAFavor" to historial,
                            "actualizadoEl" to FieldValue.serverTimestamp()
                        )
                    )
                }

                // 5.3. Actualización de Orden de Compra asociada (si existe).
                // Sin cambio de estado: se escribe donde esté (abiertos o historial).
                if (pedidoSnap != null && pedidoSnap.exists()) {
                    val estadoPedido = pedidoSnap.getString("estado")?.trim().orEmpty()
                    if (!estadoPedido.equals("DESCONOCIDO", ignoreCase = true)) {
                        val montoPrevio = pedidoSnap.getDouble("montoFacturadoReal") ?: 0.0
                        @Suppress("UNCHECKED_CAST")
                        val bitacora = (pedidoSnap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                        @Suppress("UNCHECKED_CAST")
                        val recepciones = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>) ?: emptyList()

                        val actaNc = RecepcionContrato.actaNotaCredito(
                            id = cmd.operacionId,
                            fechaLegible = fechaLegible,
                            fechaMs = ahoraMs,
                            usuarioNombre = cmd.usuarioNombre,
                            usuarioEmail = cmd.usuarioEmail,
                            numeroNotaCredito = numDoc,
                            numeroFactura = fact.numeroFactura,
                            facturaId = fact.id,
                            monto = cmd.monto,
                            motivo = cmd.motivo.trim(),
                            productoId = cmd.productoId,
                            productoNombre = cmd.productoNombre,
                            loteNumero = cmd.loteNumero,
                            cantidad = cmd.cantidad
                        )

                        val updatesPedido = mutableMapOf<String, Any>(
                            "version" to com.app.administradorfarmadon.compras.datos.versionIncrementada(pedidoSnap),
                            "montoFacturadoReal" to CalculoFinancieroFactura.redondear2((montoPrevio - cmd.monto).coerceAtLeast(0.0)),
                            "recepciones" to recepciones + actaNc,
                            "bitacora" to bitacora + PedidoContrato.entradaBitacora(
                                tipo = "EDICION",
                                usuario = cmd.usuarioNombre,
                                fechaLegible = fechaLegible,
                                ahoraMs = ahoraMs,
                                detalle = "Nota de crédito $numDoc: FACTURADO baja ${String.format(Locale.US, "%.2f", cmd.monto)}."
                            ),
                            "actualizadoEl" to FieldValue.serverTimestamp()
                        )
                        tx.update(pedidoSnap.reference, updatesPedido)
                    }
                }

                // 5.4. Registro durable en operaciones_compras
                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Nota de crédito registrada con éxito.")
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al registrar la nota de crédito."
            )
        }
    }
}
