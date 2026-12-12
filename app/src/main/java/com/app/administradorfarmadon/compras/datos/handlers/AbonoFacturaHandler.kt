package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.AbonoContrato
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.app.administradorfarmadon.compras.pagos.logica.EtiquetaMetodoPago
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler especializado para RegistrarAbonoFactura (R1, R3, R14).
 * Ejecuta la transacción atómica de abono, actualizando la factura, saldos y el registro durable
 * operaciones_compras/{operacionId} para garantizar idempotencia total.
 */
internal object AbonoFacturaHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.RegistrarAbonoFactura,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.facturaId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El ID de la factura es obligatorio."),
                "El ID de la factura es obligatorio."
            )
        }
        if (cmd.monto <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El monto a abonar debe ser mayor a 0."),
                "El monto a abonar debe ser mayor a 0."
            )
        }

        val pagosValidos = if (cmd.pagos.isNotEmpty()) {
            cmd.pagos.filter { it.monto > 0.0 }
        } else {
            listOf(
                PagoDetalle(
                    metodoPago = cmd.metodoPago.trim(),
                    monto = cmd.monto,
                    numeroOperacion = cmd.numeroOperacion.trim()
                )
            )
        }
        val sumaPagos = CalculoFinancieroFactura.redondear2(pagosValidos.sumOf { it.monto })
        if (!CalculoFinancieroFactura.sonMontosEquivalentes(sumaPagos, cmd.monto)) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La suma de los métodos de pago ($sumaPagos) no coincide con el total (${cmd.monto})."),
                "La suma de los métodos de pago ($sumaPagos) no coincide con el total a pagar (${cmd.monto})."
            )
        }

        val docRef = FarmadonPaths.comprasFacturas(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.facturaId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val metodosRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId).collection("catalogos").document("metodosPago")

        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val nuevoAbonoMap = AbonoContrato.abono(
            id = cmd.operacionId,
            fechaLegible = fechaLegible,
            fechaMs = ahoraMs,
            monto = cmd.monto,
            metodoPago = pagosValidos.first().metodoPago,
            numeroOperacion = pagosValidos.first().numeroOperacion,
            pagos = pagosValidos,
            usuarioNombre = cmd.usuarioNombre,
            usuarioEmail = cmd.usuarioEmail,
            notas = cmd.notas.trim(),
            anulado = false,
            huellaFija = huella
        )

        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = "REGISTRAR_ABONO",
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
                "monto" to cmd.monto
            )
        )

        return try {
            db.runTransaction { tx ->
                // 1. Verificación del registro durable de operaciones (R14)
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("El pago ya estaba registrado; no se sumó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                // 2. Lecturas canónicas (R9: todas las lecturas antes de las escrituras)
                val snap = tx.get(docRef)
                val metodosSnap = tx.get(metodosRef)

                // 2.b Egreso de caja automático: la porción en EFECTIVO sale del cajón
                // físico del ejecutor. Un pago = un registro: el abono genera su propio
                // movimiento de caja en esta misma transacción (R25), sin retiro manual.
                val montoEfectivoCaja = CalculoFinancieroFactura.redondear2(
                    pagosValidos.filter { EtiquetaMetodoPago.saleDelCajonFisico(it.metodoPago) }.sumOf { it.monto }
                )
                val cajeroEjecutor = SessionManager.idCajera.trim()
                val pointerRef = FarmadonPaths.estadoCaja(db, cmd.farmaciaId, cmd.sucursalId, cajeroEjecutor)
                var sesionEgreso = ""
                var retirosTurnoFinal = 0.0
                var hayTurnoEjecutor = false
                if (montoEfectivoCaja > 0.0) {
                    val puntero = CajaRepository.parseEstadoCaja(tx.get(pointerRef).data)
                    if (puntero.estado == CajaSesion.ESTADO_ABIERTA) {
                        val validacion = ReglaBloqueoTurnoCaja.validarOperacionMutante(
                            estadoCaja = puntero,
                            accion = "registrar la salida de efectivo del pago a proveedor",
                            cajeroIdEsperado = cajeroEjecutor,
                            ahoraMs = ahoraMs,
                            permiteVencido = true
                        )
                        if (validacion.isFailure) {
                            throw validacion.exceptionOrNull()
                                ?: IllegalStateException("Turno de caja no disponible para la salida de efectivo del pago.")
                        }
                        val saldoFinalEfectivo = puntero.efectivoEsperado - montoEfectivoCaja
                        if (saldoFinalEfectivo < 0.0) {
                            throw IllegalStateException(
                                "La caja no tiene efectivo suficiente para este pago (faltan ${String.format(Locale.US, "%.2f", -saldoFinalEfectivo)}). Usa otro método de pago o reduce la porción en efectivo."
                            )
                        }
                        sesionEgreso = puntero.sesionId
                        retirosTurnoFinal = puntero.retiros + montoEfectivoCaja
                        hayTurnoEjecutor = true
                    }
                }

                // 3. Validación de la factura
                if (!snap.exists()) throw IllegalStateException("La factura no existe.")
                val fact = FacturaCompraRepository.mapear(snap)
                    ?: throw IllegalStateException("No se pudo leer la factura.")

                val pedidoIdVinculado = fact.pedidoId.trim()
                val pedidoSnap = if (pedidoIdVinculado.isNotBlank()) {
                    val refAbierto = FarmadonPaths.pedidosAbiertos(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoIdVinculado)
                    val refHistorial = FarmadonPaths.pedidosHistorial(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoIdVinculado)
                    com.app.administradorfarmadon.compras.datos.leerPedidoEnTx(tx, refAbierto, refHistorial)
                } else null

                // Validación de pertenencia multi-tenant y multi-sede (R1)
                if (fact.farmaciaId.isNotBlank() && fact.farmaciaId != cmd.farmaciaId) {
                    throw SecurityException("Aislamiento de farmacia: la factura pertenece a otra farmacia.")
                }
                if (fact.sucursalId.isNotBlank() && fact.sucursalId != cmd.sucursalId) {
                    throw SecurityException("Aislamiento de sede: la factura pertenece a otra sucursal.")
                }

                // Rechazar facturas anuladas o totalmente pagadas
                if (fact.esAnulada) {
                    throw IllegalStateException("No se puede registrar el pago: la factura fue anulada en otra sesión.")
                }
                if (fact.esTotalmentePagada || CalculoFinancieroFactura.esCero(fact.saldoPendienteReal)) {
                    throw IllegalStateException("No se puede registrar el pago: la factura ya está totalmente pagada.")
                }

                // Idempotencia dentro del array de la factura
                val abonoPrevio = fact.abonos.firstOrNull { it.id == cmd.operacionId }
                if (abonoPrevio != null) {
                    val coincide = if (abonoPrevio.huella.isNotBlank()) {
                        abonoPrevio.huella == huella
                    } else {
                        CalculoFinancieroFactura.sonMontosEquivalentes(abonoPrevio.monto, cmd.monto) &&
                            abonoPrevio.metodoPago.equals(pagosValidos.first().metodoPago, ignoreCase = true)
                    }
                    return@runTransaction if (coincide) {
                        ResultadoOperacionFinanciera.YaAplicada("El pago ya estaba registrado; no se sumó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe un pago con el mismo identificador pero distinto contenido o monto.")
                    }
                }

                // 4. Validar métodos de pago activos
                if (metodosSnap.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val rawInstancias = (metodosSnap.get("instancias") as? Map<String, Any>) ?: emptyMap()
                    for (p in pagosValidos) {
                        val metodoLimpio = p.metodoPago.trim()
                        val nombreCorto = EtiquetaMetodoPago.nombreCorto(metodoLimpio)
                        val instanciasParaEsteMetodo = rawInstancias.values.filterIsInstance<Map<String, Any>>().filter { v ->
                            val tipoId = (v["tipoId"] as? String).orEmpty()
                            val tipo = TIPOS_PAGO_FIJOS.firstOrNull { it.id.equals(tipoId, ignoreCase = true) }
                            tipoId.equals(metodoLimpio, ignoreCase = true) ||
                                tipoId.equals(nombreCorto, ignoreCase = true) ||
                                tipo?.nombre.equals(metodoLimpio, ignoreCase = true) ||
                                tipo?.nombre.equals(nombreCorto, ignoreCase = true) ||
                                metodoLimpio.startsWith(tipoId, ignoreCase = true) ||
                                (tipo != null && metodoLimpio.startsWith(tipo.nombre, ignoreCase = true))
                        }
                        if (instanciasParaEsteMetodo.isNotEmpty() && instanciasParaEsteMetodo.none { it["activa"] == true }) {
                            throw IllegalStateException("El método de pago '$metodoLimpio' se encuentra desactivado para esta sede.")
                        }
                    }
                }

                // 5. Calcular el saldo actual y comprobar que el monto no lo exceda
                val saldoActual = fact.saldoPendienteReal
                if (cmd.monto > (saldoActual + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS)) {
                    throw IllegalArgumentException("El pago de ${cmd.monto} supera el saldo pendiente de ${String.format(Locale.US, "%.2f", saldoActual)}.")
                }

                val nuevoMontoPagado = CalculoFinancieroFactura.redondear2(fact.totalAbonadoReal + cmd.monto)
                val saldoRestante = CalculoFinancieroFactura.calcularSaldoPendiente(fact.totalEfectivo, nuevoMontoPagado, fact.esAnulada)

                @Suppress("UNCHECKED_CAST")
                val abonosEnSnap = (snap.get("abonos") as? List<Map<String, Any>>) ?: emptyList()
                val montoPagadoEnSnap = (snap.get("montoPagado") as? Number)?.toDouble() ?: 0.0

                val abonosParaDesglose: List<Map<String, Any>> = if (abonosEnSnap.isEmpty() && CalculoFinancieroFactura.tieneImporte(montoPagadoEnSnap)) {
                    val legacyAbonoMap = AbonoContrato.abono(
                        id = "abono-legado-${fact.id}",
                        fechaLegible = fact.fechaRegistro.ifBlank { fechaLegible },
                        fechaMs = ahoraMs,
                        monto = montoPagadoEnSnap,
                        metodoPago = "",
                        numeroOperacion = "",
                        pagos = emptyList(),
                        usuarioNombre = "Migración Histórica",
                        usuarioEmail = fact.usuarioRegistroEmail,
                        notas = "Abono histórico migrado automáticamente desde montoPagado; el método de pago no quedó registrado",
                        anulado = false,
                        huellaFija = "legacy-${fact.id}-$montoPagadoEnSnap"
                    )
                    listOf(legacyAbonoMap, nuevoAbonoMap)
                } else {
                    abonosEnSnap + listOf(nuevoAbonoMap)
                }

                val desglose = CalculoFinancieroFactura.desglosarPagosRaw(abonosParaDesglose, nuevoMontoPagado)
                val nuevoEstado = CalculoFinancieroFactura.clasificarEstadoPago(
                    saldoPendiente = saldoRestante,
                    totalAbonadoVigente = nuevoMontoPagado,
                    esAnulada = fact.esAnulada,
                    totalPapel = fact.totalPapel,
                    totalAjustes = fact.totalAjustes,
                    dineroReal = desglose.dineroReal,
                    creditoAplicado = desglose.creditoAplicado
                )

                val updates = mutableMapOf<String, Any>(
                    "montoPagado" to nuevoMontoPagado,
                    "estadoPago" to nuevoEstado,
                    "actualizadoEl" to FieldValue.serverTimestamp()
                )

                if (abonosEnSnap.isEmpty() && CalculoFinancieroFactura.tieneImporte(montoPagadoEnSnap)) {
                    updates["abonos"] = abonosParaDesglose
                } else {
                    updates["abonos"] = FieldValue.arrayUnion(nuevoAbonoMap)
                }

                // 3. Escrituras atómicas
                tx.update(docRef, updates)
                if (pedidoSnap != null && pedidoSnap.exists()) {
                    val estadoPedido = pedidoSnap.getString("estado")?.trim().orEmpty()
                    if (!estadoPedido.equals("DESCONOCIDO", ignoreCase = true)) {
                        @Suppress("UNCHECKED_CAST")
                        val recepcionesPrevias = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>) ?: emptyList()
                        val recepcionesSinc = com.app.administradorfarmadon.compras.recepcion.datos.RecepcionContrato.sincronizarMontoPagadoFactura(
                            recepcionesPrevias = recepcionesPrevias,
                            facturaId = cmd.facturaId,
                            numeroFactura = fact.numeroFactura,
                            nuevoMontoPagado = nuevoMontoPagado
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

                // 3.b Egreso de caja del abono (misma transacción: cero huérfanos, R25).
                if (montoEfectivoCaja > 0.0) {
                    if (hayTurnoEjecutor) {
                        tx.update(pointerRef, "retiros", retirosTurnoFinal)
                    }
                    tx.set(
                        FarmadonPaths.cajaMovimientos(db, cmd.farmaciaId, cmd.sucursalId).document("mov_${cmd.operacionId}"),
                        mapOf(
                            "id" to "mov_${cmd.operacionId}",
                            "farmaciaId" to cmd.farmaciaId,
                            "sucursalId" to cmd.sucursalId,
                            "cajaId" to if (cajeroEjecutor.isNotBlank()) "caja_$cajeroEjecutor" else "caja_principal",
                            "tipo" to MovimientoCaja.TIPO_RETIRO,
                            "direccion" to "",
                            "observacion" to "",
                            "metodoTipo" to "EFECTIVO",
                            "metodoNombre" to "Efectivo",
                            "monto" to -montoEfectivoCaja,
                            "motivo" to "Pago a proveedor",
                            "referenciaId" to cmd.facturaId,
                            "referenciaNumero" to fact.numeroFactura,
                            "cajaSesionId" to sesionEgreso,
                            "usuarioId" to cajeroEjecutor,
                            "usuarioNombre" to cmd.usuarioNombre,
                            "fechaMs" to ahoraMs
                        )
                    )
                }

                tx.set(opRef, journalData)

                val mensajeExito = if (montoEfectivoCaja > 0.0) {
                    val salidaTxt = String.format(Locale.US, "%.2f", montoEfectivoCaja)
                    "Pago registrado. Salida de efectivo de caja: ${SessionManager.monedaSimbolo.ifBlank { "S/" }} $salidaTxt."
                } else {
                    "Pago registrado con éxito."
                }
                ResultadoOperacionFinanciera.Aplicada(mensajeExito)
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al registrar el pago."
            )
        }
    }
}
