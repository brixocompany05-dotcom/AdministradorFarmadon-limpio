package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.AbonoContrato
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.saldoafavor.datos.ContratoSaldoProveedor
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.datos.mapearMovimientoHistorial
import com.app.administradorfarmadon.inventario.compartido.modelo.CreditoDisponibleNota
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler canónico para la gestión integral del saldo y créditos del proveedor (R1, R3, R5.1, R14).
 * Permite:
 * 1. Aplicar crédito por nota a otra factura del mismo proveedor (atómico: proveedor + factura + journal).
 * 2. Registrar reembolso seleccionando notas específicas con comprobante de respaldo.
 * 3. Declarar pérdida seleccionando notas específicas con motivo justificado.
 *
 * Cumple estrictamente con las reglas de Firestore (todas las lecturas antes de las escrituras)
 * e idempotencia SHA-256 en operaciones_compras.
 */
internal object SaldoProveedorHandler {

    internal fun obtenerCreditosDisponibles(
        historialRaw: List<Map<String, Any>>?,
        saldoActual: Double = 0.0
    ): List<CreditoDisponibleNota> {
        if (historialRaw.isNullOrEmpty()) return emptyList()
        val movimientos = historialRaw.mapNotNull { map ->
            mapearMovimientoHistorial(map)
        }
        val tempProv = Proveedor(
            saldoAFavor = saldoActual,
            historialSaldoAFavor = movimientos
        )
        return tempProv.calcularCreditosDisponibles()
    }

    suspend fun ejecutarAplicarCredito(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.AplicarCreditoFactura,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.proveedorId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El ID del proveedor es obligatorio."),
                "El ID del proveedor es obligatorio."
            )
        }
        if (cmd.facturaDestinoId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La factura destino es obligatoria."),
                "La factura destino es obligatoria."
            )
        }
        if (cmd.consumosNotas.isEmpty() || cmd.montoTotal <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Debes seleccionar al menos una nota de crédito con monto mayor a 0."),
                "Debes seleccionar al menos una nota de crédito con monto mayor a 0."
            )
        }

        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val provRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
            .collection("proveedores").document(cmd.proveedorId)
        val facturaRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
            .collection("compras_facturas").document(cmd.facturaDestinoId)

        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val journalData = ContratoSaldoProveedor.crearJournalAplicarCredito(cmd, huella, ahoraMs, fechaLegible)

        return try {
            db.runTransaction { tx ->
                // 1. Lectura de operaciones_compras (idempotencia)
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("La aplicación de crédito ya estaba registrada; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                // 2. Lectura del Proveedor
                val provSnap = tx.get(provRef)
                if (!provSnap.exists()) {
                    throw IllegalStateException("El proveedor '${cmd.proveedorId}' no existe en esta sucursal.")
                }
                val saldoActual = provSnap.getDouble("saldoAFavor") ?: 0.0
                if (cmd.montoTotal > saldoActual + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                    throw IllegalStateException("El proveedor solo tiene ${String.format(Locale.US, "%.2f", saldoActual)} de saldo a favor; no puedes aplicar ${String.format(Locale.US, "%.2f", cmd.montoTotal)}.")
                }
                @Suppress("UNCHECKED_CAST")
                val historialRaw = (provSnap.get("historialSaldoAFavor") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                val creditosDisponibles = obtenerCreditosDisponibles(historialRaw, saldoActual)

                // Validar cada nota consumida agrupadas por creditoId
                val consumosAgrupados = cmd.consumosNotas.groupBy { it.creditoId.trim().lowercase() }
                for ((credId, consumos) in consumosAgrupados) {
                    val totalConsumoNota = consumos.sumOf { it.monto }
                    if (totalConsumoNota <= 0.0) {
                        throw IllegalArgumentException("El monto a consumir de cada nota debe ser mayor a 0.")
                    }
                    val notaDisp = creditosDisponibles.find { it.creditoId.trim().equals(credId, ignoreCase = true) }
                        ?: throw IllegalStateException("La nota de crédito '$credId' no existe o no tiene saldo disponible.")
                    if (totalConsumoNota > notaDisp.montoDisponible + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                        throw IllegalStateException("La nota '${notaDisp.numeroDocumento.ifBlank { credId }}' solo tiene ${String.format(Locale.US, "%.2f", notaDisp.montoDisponible)} disponible; intentas consumir ${String.format(Locale.US, "%.2f", totalConsumoNota)}.")
                    }
                }

                // 3. Lectura de Factura Destino
                val facSnap = tx.get(facturaRef)
                if (!facSnap.exists()) {
                    throw IllegalStateException("La factura destino '${cmd.facturaDestinoId}' no existe.")
                }
                val fact = com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository.mapear(facSnap)
                    ?: throw IllegalStateException("No se pudo interpretar la factura destino.")
                val provFactura = fact.proveedorId
                if (provFactura.isNotBlank() && provFactura != cmd.proveedorId) {
                    throw IllegalStateException("La factura pertenece a otro proveedor ('$provFactura'). Solo se puede usar crédito del mismo proveedor.")
                }
                if (fact.esAnulada) {
                    throw IllegalStateException("La factura está anulada; no admite pagos ni crédito.")
                }
                val totalFac = fact.totalEfectivo
                val totalPapel = fact.totalPapel
                val totalAjustes = fact.totalAjustes
                val montoPagadoActual = fact.montoPagado
                val saldoPendiente = fact.saldoPendienteReal
                if (cmd.montoTotal > saldoPendiente + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                    throw IllegalStateException("El crédito a aplicar (${String.format(Locale.US, "%.2f", cmd.montoTotal)}) excede el saldo pendiente (${String.format(Locale.US, "%.2f", saldoPendiente)}).")
                }

                val pedidoIdVinculado = fact.pedidoId.trim()
                val pedidoSnap = if (pedidoIdVinculado.isNotBlank()) {
                    val refAbierto = FarmadonPaths.pedidosAbiertos(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoIdVinculado)
                    val refHistorial = FarmadonPaths.pedidosHistorial(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoIdVinculado)
                    com.app.administradorfarmadon.compras.datos.leerPedidoEnTx(tx, refAbierto, refHistorial)
                } else null

                // --- ESCRITURAS ATÓMICAS (DESPUÉS DE TODAS LAS LECTURAS) ---

                // Escritura Proveedor
                val nuevoHistorialProv = historialRaw.toMutableList()
                val numFactura = fact.numeroFactura.ifBlank { cmd.facturaDestinoId }
                for (consumo in cmd.consumosNotas) {
                    val movId = "uso-${cmd.operacionId}-${consumo.creditoId}"
                    nuevoHistorialProv.add(
                        ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                            id = movId,
                            tipo = "USO_CREDITO_FACTURA",
                            monto = consumo.monto,
                            facturaId = cmd.facturaDestinoId,
                            facturaNumero = numFactura,
                            facturaOrigen = numFactura,
                            creditoId = consumo.creditoId,
                            notaCreditoId = consumo.notaCreditoId,
                            numeroDocumento = consumo.numeroDocumento,
                            documento = consumo.numeroDocumento.ifBlank { numFactura },
                            origenNota = consumo.numeroDocumento,
                            motivo = cmd.notas.ifBlank { "Crédito de nota ${consumo.numeroDocumento} aplicado a factura $numFactura" },
                            fechaLegible = fechaLegible,
                            fechaMs = ahoraMs,
                            usuarioNombre = cmd.usuarioNombre,
                            usuarioEmail = cmd.usuarioEmail
                        )
                    )
                }
                val nuevoSaldoAFavor = (saldoActual - cmd.montoTotal).coerceAtLeast(0.0)
                tx.update(
                    provRef,
                    mapOf(
                        "saldoAFavor" to nuevoSaldoAFavor,
                        "historialSaldoAFavor" to nuevoHistorialProv,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                // Escritura Factura Destino
                @Suppress("UNCHECKED_CAST")
                val abonosActuales = (facSnap.get("abonos") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                // Conservar montoPagado histórico si abonos está vacío antes de añadir el nuevo abono
                if (abonosActuales.isEmpty() && CalculoFinancieroFactura.tieneImporte(montoPagadoActual)) {
                    abonosActuales.add(
                        AbonoContrato.abono(
                            id = "abono-historico-previo",
                            fechaLegible = fechaLegible,
                            fechaMs = ahoraMs,
                            monto = montoPagadoActual,
                            metodoPago = "Pago anterior registrado",
                            numeroOperacion = "",
                            pagos = emptyList(),
                            usuarioNombre = "Registro previo",
                            usuarioEmail = "",
                            notas = "Monto pagado histórico conservado",
                            anulado = false,
                            huellaFija = "legacy-previo-${cmd.facturaDestinoId}-$montoPagadoActual"
                        )
                    )
                }

                val abonoId = "abono-credito-${cmd.operacionId}"
                if (abonosActuales.none { it["id"] == abonoId }) {
                    val opsConsumos = cmd.consumosNotas.joinToString(", ") { it.numeroDocumento.ifBlank { it.creditoId } }
                    val nuevoAbono = AbonoContrato.abono(
                        id = abonoId,
                        fechaLegible = fechaLegible,
                        fechaMs = ahoraMs,
                        monto = cmd.montoTotal,
                        metodoPago = CalculoFinancieroFactura.METODO_CREDITO_PROVEEDOR,
                        numeroOperacion = opsConsumos,
                        pagos = listOf(
                            PagoDetalle(
                                metodoPago = CalculoFinancieroFactura.METODO_CREDITO_PROVEEDOR,
                                monto = cmd.montoTotal,
                                numeroOperacion = opsConsumos
                            )
                        ),
                        usuarioNombre = cmd.usuarioNombre,
                        usuarioEmail = cmd.usuarioEmail,
                        notas = cmd.notas,
                        motivo = "Crédito de proveedor aplicado",
                        facturaNumero = numFactura,
                        anulado = false,
                        huellaFija = huella
                    )
                    abonosActuales.add(nuevoAbono)
                }
                val nuevoTotalAbonado = CalculoFinancieroFactura.calcularTotalAbonadoVigenteRaw(abonosActuales, montoPagadoActual + cmd.montoTotal)
                val desglose = CalculoFinancieroFactura.desglosarPagosRaw(abonosActuales, nuevoTotalAbonado)
                val nuevoSaldoPendiente = CalculoFinancieroFactura.calcularSaldoPendiente(totalFac, nuevoTotalAbonado, false)
                val nuevoEstado = CalculoFinancieroFactura.clasificarEstadoPago(
                    saldoPendiente = nuevoSaldoPendiente,
                    totalAbonadoVigente = nuevoTotalAbonado,
                    esAnulada = false,
                    totalPapel = totalPapel,
                    totalAjustes = totalAjustes,
                    dineroReal = desglose.dineroReal,
                    creditoAplicado = desglose.creditoAplicado
                )
                tx.update(
                    facturaRef,
                    mapOf(
                        "montoPagado" to nuevoTotalAbonado,
                        "abonos" to abonosActuales,
                        "estadoPago" to nuevoEstado,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                if (pedidoSnap != null && pedidoSnap.exists()) {
                    val estadoPedido = pedidoSnap.getString("estado")?.trim().orEmpty()
                    if (!estadoPedido.equals("DESCONOCIDO", ignoreCase = true)) {
                        @Suppress("UNCHECKED_CAST")
                        val recepcionesPrevias = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>) ?: emptyList()
                        val recepcionesSinc = com.app.administradorfarmadon.compras.recepcion.datos.RecepcionContrato.sincronizarMontoPagadoFactura(
                            recepcionesPrevias = recepcionesPrevias,
                            facturaId = cmd.facturaDestinoId,
                            numeroFactura = numFactura,
                            nuevoMontoPagado = nuevoTotalAbonado
                        )
                        if (recepcionesSinc != null) {
                            tx.update(
                                pedidoSnap.reference,
                                mapOf(
                                    "version" to com.app.administradorfarmadon.compras.datos.versionIncrementada(pedidoSnap),
                                    "recepciones" to recepcionesSinc,
                                    "actualizadoEl" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }

                // Escritura Journal
                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Crédito de ${String.format(Locale.US, "%.2f", cmd.montoTotal)} aplicado exitosamente a factura $numFactura.")
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al aplicar crédito a la factura."
            )
        }
    }

    suspend fun ejecutarReembolso(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.RegistrarReembolsoSaldo,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.proveedorId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El ID del proveedor es obligatorio."),
                "El ID del proveedor es obligatorio."
            )
        }
        if (cmd.montoTotal <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El monto a reembolsar debe ser mayor a 0."),
                "El monto a reembolsar debe ser mayor a 0."
            )
        }
        if (cmd.comprobante.trim().isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Indica el comprobante o referencia del reembolso."),
                "Indica el comprobante o referencia del reembolso."
            )
        }

        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val provRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
            .collection("proveedores").document(cmd.proveedorId)

        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val journalData = ContratoSaldoProveedor.crearJournalReembolso(cmd, huella, ahoraMs, fechaLegible)

        return try {
            db.runTransaction { tx ->
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("El reembolso ya estaba registrado; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                val provSnap = tx.get(provRef)
                if (!provSnap.exists()) {
                    throw IllegalStateException("El proveedor '${cmd.proveedorId}' no existe en esta sucursal.")
                }
                val saldoActual = provSnap.getDouble("saldoAFavor") ?: 0.0
                if (cmd.montoTotal > saldoActual + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                    throw IllegalStateException("El proveedor solo tiene ${String.format(Locale.US, "%.2f", saldoActual)} de saldo a favor; no puedes reembolsar ${String.format(Locale.US, "%.2f", cmd.montoTotal)}.")
                }
                @Suppress("UNCHECKED_CAST")
                val historialRaw = (provSnap.get("historialSaldoAFavor") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()

                if (cmd.consumosNotas.isNotEmpty()) {
                    val creditosDisponibles = obtenerCreditosDisponibles(historialRaw, saldoActual)
                    val consumosAgrupados = cmd.consumosNotas.groupBy { it.creditoId.trim().lowercase() }
                    for ((credId, consumos) in consumosAgrupados) {
                        val totalConsumoNota = consumos.sumOf { it.monto }
                        if (totalConsumoNota <= 0.0) {
                            throw IllegalArgumentException("El monto a reembolsar de cada nota debe ser mayor a 0.")
                        }
                        val notaDisp = creditosDisponibles.find { it.creditoId.trim().equals(credId, ignoreCase = true) }
                            ?: throw IllegalStateException("La nota de crédito '$credId' no existe o no tiene saldo disponible.")
                        if (totalConsumoNota > notaDisp.montoDisponible + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                            throw IllegalStateException("La nota '${notaDisp.numeroDocumento.ifBlank { credId }}' solo tiene ${String.format(Locale.US, "%.2f", notaDisp.montoDisponible)} disponible; intentas reembolsar ${String.format(Locale.US, "%.2f", totalConsumoNota)}.")
                        }
                    }
                }

                // Escrituras
                val nuevoHistorial = historialRaw.toMutableList()
                if (cmd.consumosNotas.isNotEmpty()) {
                    for (consumo in cmd.consumosNotas) {
                        nuevoHistorial.add(
                            ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                                id = "reembolso-${cmd.operacionId}-${consumo.creditoId}",
                                tipo = "REEMBOLSO_CREDITO",
                                monto = consumo.monto,
                                documento = cmd.comprobante.trim().uppercase(),
                                motivo = cmd.motivo.ifBlank { "Reembolso con comprobante ${cmd.comprobante}" },
                                creditoId = consumo.creditoId,
                                notaCreditoId = consumo.notaCreditoId,
                                numeroDocumento = consumo.numeroDocumento,
                                origenNota = consumo.numeroDocumento,
                                fechaLegible = fechaLegible,
                                fechaMs = ahoraMs,
                                usuarioNombre = cmd.usuarioNombre,
                                usuarioEmail = cmd.usuarioEmail
                            )
                        )
                    }
                } else {
                    nuevoHistorial.add(
                        ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                            id = "salida-${cmd.operacionId}",
                            tipo = "SALDO_COBRADO_EFECTIVO",
                            monto = cmd.montoTotal,
                            documento = cmd.comprobante.trim().uppercase(),
                            motivo = cmd.motivo.ifBlank { "Reembolso con comprobante ${cmd.comprobante}" },
                            fechaLegible = fechaLegible,
                            fechaMs = ahoraMs,
                            usuarioNombre = cmd.usuarioNombre,
                            usuarioEmail = cmd.usuarioEmail
                        )
                    )
                }

                val nuevoSaldo = (saldoActual - cmd.montoTotal).coerceAtLeast(0.0)
                tx.update(
                    provRef,
                    mapOf(
                        "saldoAFavor" to nuevoSaldo,
                        "historialSaldoAFavor" to nuevoHistorial,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Reembolso por ${String.format(Locale.US, "%.2f", cmd.montoTotal)} registrado con éxito.")
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al registrar reembolso."
            )
        }
    }

    suspend fun ejecutarPerdida(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.DeclararPerdidaSaldo,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.proveedorId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El ID del proveedor es obligatorio."),
                "El ID del proveedor es obligatorio."
            )
        }
        if (cmd.montoTotal <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El monto debe ser mayor a 0."),
                "El monto debe ser mayor a 0."
            )
        }
        if (cmd.motivo.trim().length < 5) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo de la pérdida debe tener al menos 5 caracteres para auditoría."),
                "El motivo de la pérdida debe tener al menos 5 caracteres para auditoría."
            )
        }

        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val provRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
            .collection("proveedores").document(cmd.proveedorId)

        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val journalData = ContratoSaldoProveedor.crearJournalDeclararPerdida(cmd, huella, ahoraMs, fechaLegible)

        return try {
            db.runTransaction { tx ->
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("La declaración de pérdida ya estaba registrada; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                val provSnap = tx.get(provRef)
                if (!provSnap.exists()) {
                    throw IllegalStateException("El proveedor '${cmd.proveedorId}' no existe en esta sucursal.")
                }
                val saldoActual = provSnap.getDouble("saldoAFavor") ?: 0.0
                if (cmd.montoTotal > saldoActual + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                    throw IllegalStateException("El proveedor solo tiene ${String.format(Locale.US, "%.2f", saldoActual)} de saldo a favor; no puedes declarar como pérdida ${String.format(Locale.US, "%.2f", cmd.montoTotal)}.")
                }
                @Suppress("UNCHECKED_CAST")
                val historialRaw = (provSnap.get("historialSaldoAFavor") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()

                if (cmd.consumosNotas.isNotEmpty()) {
                    val creditosDisponibles = obtenerCreditosDisponibles(historialRaw, saldoActual)
                    val consumosAgrupados = cmd.consumosNotas.groupBy { it.creditoId.trim().lowercase() }
                    for ((credId, consumos) in consumosAgrupados) {
                        val totalConsumoNota = consumos.sumOf { it.monto }
                        if (totalConsumoNota <= 0.0) {
                            throw IllegalArgumentException("El monto de cada nota debe ser mayor a 0.")
                        }
                        val notaDisp = creditosDisponibles.find { it.creditoId.trim().equals(credId, ignoreCase = true) }
                            ?: throw IllegalStateException("La nota de crédito '$credId' no existe o no tiene saldo disponible.")
                        if (totalConsumoNota > notaDisp.montoDisponible + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                            throw IllegalStateException("La nota '${notaDisp.numeroDocumento.ifBlank { credId }}' solo tiene ${String.format(Locale.US, "%.2f", notaDisp.montoDisponible)} disponible; intentas perder ${String.format(Locale.US, "%.2f", totalConsumoNota)}.")
                        }
                    }
                }

                val nuevoHistorial = historialRaw.toMutableList()
                if (cmd.consumosNotas.isNotEmpty()) {
                    for (consumo in cmd.consumosNotas) {
                        nuevoHistorial.add(
                            ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                                id = "perdida-${cmd.operacionId}-${consumo.creditoId}",
                                tipo = "SALDO_DECLARADO_PERDIDO",
                                monto = consumo.monto,
                                documento = "PERDIDA",
                                motivo = cmd.motivo.trim(),
                                creditoId = consumo.creditoId,
                                notaCreditoId = consumo.notaCreditoId,
                                numeroDocumento = consumo.numeroDocumento,
                                origenNota = consumo.numeroDocumento,
                                fechaLegible = fechaLegible,
                                fechaMs = ahoraMs,
                                usuarioNombre = cmd.usuarioNombre,
                                usuarioEmail = cmd.usuarioEmail
                            )
                        )
                    }
                } else {
                    nuevoHistorial.add(
                        ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                            id = "salida-${cmd.operacionId}",
                            tipo = "SALDO_DECLARADO_PERDIDO",
                            monto = cmd.montoTotal,
                            documento = "PERDIDA",
                            motivo = cmd.motivo.trim(),
                            fechaLegible = fechaLegible,
                            fechaMs = ahoraMs,
                            usuarioNombre = cmd.usuarioNombre,
                            usuarioEmail = cmd.usuarioEmail
                        )
                    )
                }

                val nuevoSaldo = (saldoActual - cmd.montoTotal).coerceAtLeast(0.0)
                tx.update(
                    provRef,
                    mapOf(
                        "saldoAFavor" to nuevoSaldo,
                        "historialSaldoAFavor" to nuevoHistorial,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Pérdida de saldo declarada por ${String.format(Locale.US, "%.2f", cmd.montoTotal)} con éxito.")
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al declarar pérdida de saldo."
            )
        }
    }
}
