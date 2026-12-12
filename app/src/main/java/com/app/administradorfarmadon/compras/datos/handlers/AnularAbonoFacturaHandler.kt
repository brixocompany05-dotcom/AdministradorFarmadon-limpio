package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.AbonoContrato
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.datos.leerPedidoEnTx
import com.app.administradorfarmadon.compras.datos.versionIncrementada
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.recepcion.datos.RecepcionContrato
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler especializado para anular un abono de una factura de compra (R3, R9, R25).
 *
 * No borra el pago original: lo marca como anulado con quién, cuándo y por qué.
 * Recalcula el total abonado vigente, el saldo y el estado de la factura, y
 * sincroniza la recepción del pedido vinculado para que la orden y la factura
 * cuenten exactamente la misma verdad. Toda la operación es atómica e idempotente
 * mediante el journal de operaciones de compras.
 */
internal object AnularAbonoFacturaHandler {

    /**
     * Ejecuta la anulación auditada de un abono.
     *
     * @param db Firestore del negocio.
     * @param cmd Comando con factura, abono, motivo y responsable.
     * @param huella Huella única del contenido para idempotencia.
     * @return Resultado financiero honesto.
     */
    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.AnularAbonoFactura,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.facturaId.isBlank() || cmd.abonoId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La factura y el pago son obligatorios."),
                "No se puede anular un pago sin identificar la factura y el abono."
            )
        }
        val motivo = cmd.motivo.trim().ifBlank { "Corrección de pago registrado por error" }

        val docRef = FarmadonPaths.comprasFacturas(db, cmd.farmaciaId, cmd.sucursalId)
            .document(cmd.facturaId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId)
            .document(cmd.operacionId)

        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = "ANULAR_ABONO",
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
                "abonoId" to cmd.abonoId,
                "motivo" to motivo
            )
        )

        return try {
            db.runTransaction { tx ->
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada(
                            "La anulación del pago ya estaba registrada; no se aplicó dos veces."
                        )
                    } else {
                        ResultadoOperacionFinanciera.Conflicto(
                            "Existe una operación con el mismo ID pero distinto contenido."
                        )
                    }
                }

                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("La factura no existe.")
                val fact = FacturaCompraRepository.mapear(snap)
                    ?: throw IllegalStateException("No se pudo leer la factura.")

                if (fact.farmaciaId.isNotBlank() && fact.farmaciaId != cmd.farmaciaId) {
                    throw SecurityException("Aislamiento de farmacia: la factura pertenece a otra farmacia.")
                }
                if (fact.sucursalId.isNotBlank() && fact.sucursalId != cmd.sucursalId) {
                    throw SecurityException("Aislamiento de sede: la factura pertenece a otra sucursal.")
                }
                if (fact.esAnulada) {
                    throw IllegalStateException("La factura está anulada; no se puede corregir un pago sobre ella.")
                }

                // Lecturas de la reversión de caja (R9: lecturas antes de escrituras).
                // El egreso generado por el abono tiene id determinista mov_{abonoId};
                // si existe, esta anulación debe devolver el dinero a los libros de caja.
                val cajeroEjecutor = SessionManager.idCajera.trim()
                val movOriginalSnap = tx.get(
                    FarmadonPaths.cajaMovimientos(db, cmd.farmaciaId, cmd.sucursalId).document("mov_${cmd.abonoId}")
                )
                val montoEgresoOriginal = if (movOriginalSnap.exists() && movOriginalSnap.getString("tipo") == MovimientoCaja.TIPO_RETIRO) {
                    kotlin.math.abs(movOriginalSnap.getDouble("monto") ?: 0.0)
                } else {
                    0.0
                }
                var sesionReversion = ""
                var ingresosTurnoFinal = 0.0
                var punteroReversionRef: com.google.firebase.firestore.DocumentReference? = null
                if (montoEgresoOriginal > 0.0) {
                    // La reversión solo toca la sesión del egreso ORIGINAL si sigue abierta
                    // y pertenece al ejecutor; si el turno ya cerró, jamás reescribe el pasado:
                    // queda como movimiento de la fecha de la anulación (cero descuadres).
                    val puntero = CajaRepository.parseEstadoCaja(
                        tx.get(FarmadonPaths.estadoCaja(db, cmd.farmaciaId, cmd.sucursalId, cajeroEjecutor)).data
                    )
                    val sesionOriginal = movOriginalSnap.getString("cajaSesionId").orEmpty()
                    if (sesionOriginal.isNotBlank() &&
                        puntero.estado == CajaSesion.ESTADO_ABIERTA &&
                        puntero.sesionId == sesionOriginal
                    ) {
                        sesionReversion = puntero.sesionId
                        ingresosTurnoFinal = puntero.ingresos + montoEgresoOriginal
                        punteroReversionRef = FarmadonPaths.estadoCaja(db, cmd.farmaciaId, cmd.sucursalId, cajeroEjecutor)
                    }
                }

                @Suppress("UNCHECKED_CAST")
                val abonosActuales = (snap.get("abonos") as? List<Map<String, Any>>)
                    ?.map { it.toMutableMap() }
                    ?.toMutableList()
                    ?: mutableListOf()
                val indice = abonosActuales.indexOfFirst { it["id"]?.toString() == cmd.abonoId }
                if (indice < 0) {
                    throw IllegalStateException("El pago que intentas anular ya no existe en la factura.")
                }
                if (abonosActuales[indice]["anulado"] == true) {
                    return@runTransaction ResultadoOperacionFinanciera.YaAplicada(
                        "El pago ya estaba anulado; la factura conserva su saldo real."
                    )
                }

                val abonoOriginal = abonosActuales[indice]
                val montoAnulado = (abonoOriginal["monto"] as? Number)?.toDouble() ?: 0.0
                abonosActuales[indice] = AbonoContrato.anularAbono(
                    abonoMap = abonoOriginal,
                    usuarioNombre = cmd.usuarioNombre,
                    usuarioEmail = cmd.usuarioEmail,
                    fechaLegible = fechaLegible,
                    motivoAnulacion = motivo
                ).toMutableMap()

                val nuevoTotalAbonado = CalculoFinancieroFactura.calcularTotalAbonadoVigenteRaw(
                    abonosRaw = abonosActuales,
                    montoPagadoFallback = fact.totalAbonadoReal
                )
                val nuevoSaldo = CalculoFinancieroFactura.calcularSaldoPendiente(
                    totalEfectivo = fact.totalEfectivo,
                    totalAbonadoVigente = nuevoTotalAbonado,
                    esAnulada = false
                )
                val desglose = CalculoFinancieroFactura.desglosarPagosRaw(
                    abonosRaw = abonosActuales,
                    montoPagadoFallback = nuevoTotalAbonado
                )
                val nuevoEstado = CalculoFinancieroFactura.clasificarEstadoPago(
                    saldoPendiente = nuevoSaldo,
                    totalAbonadoVigente = nuevoTotalAbonado,
                    esAnulada = false,
                    totalPapel = fact.totalPapel,
                    totalAjustes = fact.totalAjustes,
                    dineroReal = desglose.dineroReal,
                    creditoAplicado = desglose.creditoAplicado
                )

                val pedidoId = fact.pedidoId.trim()
                val pedidoSnap = if (pedidoId.isNotBlank()) {
                    leerPedidoEnTx(
                        tx,
                        FarmadonPaths.pedidosAbiertos(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoId),
                        FarmadonPaths.pedidosHistorial(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoId)
                    )
                } else {
                    null
                }

                tx.update(
                    docRef,
                    mapOf(
                        "abonos" to abonosActuales,
                        "montoPagado" to nuevoTotalAbonado,
                        "estadoPago" to nuevoEstado,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                if (pedidoSnap != null && pedidoSnap.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val recepcionesPrevias = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>)
                        ?: emptyList()
                    val recepcionesSinc = RecepcionContrato.sincronizarMontoPagadoFactura(
                        recepcionesPrevias = recepcionesPrevias,
                        facturaId = fact.id,
                        numeroFactura = fact.numeroFactura,
                        nuevoMontoPagado = nuevoTotalAbonado
                    )
                    if (recepcionesSinc != null) {
                        tx.update(
                            pedidoSnap.reference,
                            mapOf(
                                "version" to versionIncrementada(pedidoSnap),
                                "recepciones" to recepcionesSinc,
                                "actualizadoEl" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                // Escritura de la reversión de caja (misma transacción: cero huérfanos, R25).
                if (montoEgresoOriginal > 0.0) {
                    punteroReversionRef?.let { tx.update(it, "ingresos", ingresosTurnoFinal) }
                    val idReversion = "mov_rev_${cmd.abonoId}"
                    tx.set(
                        FarmadonPaths.cajaMovimientos(db, cmd.farmaciaId, cmd.sucursalId).document(idReversion),
                        mapOf(
                            "id" to idReversion,
                            "farmaciaId" to cmd.farmaciaId,
                            "sucursalId" to cmd.sucursalId,
                            "cajaId" to if (cajeroEjecutor.isNotBlank()) "caja_$cajeroEjecutor" else "caja_principal",
                            "tipo" to MovimientoCaja.TIPO_INGRESO,
                            "direccion" to "",
                            "observacion" to "Reversión del egreso mov_${cmd.abonoId} por anulación del pago",
                            "metodoTipo" to "EFECTIVO",
                            "metodoNombre" to "Efectivo",
                            "monto" to montoEgresoOriginal,
                            "motivo" to "Reversión de pago a proveedor",
                            "referenciaId" to cmd.facturaId,
                            "referenciaNumero" to fact.numeroFactura,
                            "cajaSesionId" to sesionReversion,
                            "usuarioId" to cajeroEjecutor,
                            "usuarioNombre" to cmd.usuarioNombre,
                            "fechaMs" to ahoraMs
                        )
                    )
                }

                tx.set(opRef, journalData)

                val pagoTxt = String.format(Locale.US, "%.2f", montoAnulado)
                val saldoTxt = String.format(Locale.US, "%.2f", nuevoSaldo)
                val reversoTxt = if (montoEgresoOriginal > 0.0) " El egreso de caja quedó revertido." else ""
                ResultadoOperacionFinanciera.Aplicada(
                    "Pago de S/ $pagoTxt anulado. La factura vuelve a mostrar S/ $saldoTxt pendiente.$reversoTxt"
                )
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "No se pudo anular el pago de la factura."
            )
        }
    }
}
