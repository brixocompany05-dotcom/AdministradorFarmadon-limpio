package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.AbonoContrato
import com.app.administradorfarmadon.inventario.compartido.logica.FacturaContrato
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.FacturaItemConsolidador
import com.app.administradorfarmadon.compras.logica.ReglaPagoParcial
import com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.app.administradorfarmadon.compras.recepcion.logica.VerdadFactura
import com.app.administradorfarmadon.compras.saldoafavor.datos.SaldoAFavorFirestore
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/** Usuario que firma, con reserva honesta cuando no hay sesión. */
internal fun usuarioFirmante(usuarioNombre: String): String =
    usuarioNombre.ifBlank { SessionManager.nombreUsuario }

/** Lo que la fase de factura deja para el acta: factura, verdad y pago de hoy. */
internal data class ResultadoFactura(
    val facturaRef: DocumentReference?,
    val effectiveFacturaId: String?,
    val esReusoFactura: Boolean,
    val verdadActa: VerdadFactura?,
    val montoPagadoEstaEntrega: Double,
    val montoTotalReuso: Double
)

/**
 * Asegura la factura inmutable: la crea una sola vez o reutiliza la del mismo
 * papel para anexar abonos (append-only, el papel jamás se reescribe).
 * Los pagos de hoy, el saldo a favor y la verdad papel-vs-recibido se resuelven
 * aquí con una sola receta para reúso y creación (dos caminos, una cuenta).
 */
internal object FaseFacturaIngreso {

    private fun crearAbonoRecepcion(
        idRecepcion: String,
        monto: Double,
        metodoPago: String,
        pagos: List<PagoDetalle>,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long,
        fechaLegible: String,
        facturaNumero: String
    ): Map<String, Any> {
        val efMetodo = pagos.firstOrNull()?.metodoPago ?: metodoPago
        val efOp = pagos.firstOrNull()?.numeroOperacion ?: ""
        val notas = if (pagos.isEmpty() && metodoPago.isBlank()) "Pago registrado junto con la recepción"
                    else "Pago registrado junto con la recepción: " + pagos.joinToString(" + ") { p ->
                        "${p.metodoPago} ${String.format(Locale.US, "%.2f", p.monto)}"
                    }
        return AbonoContrato.abono(
            id = "recepcion-$idRecepcion",
            fechaLegible = fechaLegible,
            fechaMs = ahoraMs,
            monto = monto,
            metodoPago = efMetodo,
            numeroOperacion = efOp,
            pagos = pagos,
            usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
            usuarioEmail = usuarioEmail,
            motivo = notas,
            facturaNumero = facturaNumero,
            notas = notas
        )
    }

    /** Porciones reales del pago de hoy (mixto, saldo o vacías). */
    private fun pagosFinalesDe(
        pagosRecepcion: List<PagoDetalle>,
        montoPagadoEnRecepcion: Double,
        metodoPago: String
    ): List<PagoDetalle> = if (pagosRecepcion.isNotEmpty()) pagosRecepcion
        else if (montoPagadoEnRecepcion > 0.0) listOf(
            PagoDetalle(
                metodoPago = metodoPago,
                monto = montoPagadoEnRecepcion
            )
        ) else emptyList()

    /** La distribución del pago debe cuadrar con el monto registrado. */
    private fun validarCuadrePagos(pagosFinales: List<PagoDetalle>, montoPagadoEnRecepcion: Double) {
        if (pagosFinales.isNotEmpty() && abs(pagosFinales.sumOf { it.monto } - montoPagadoEnRecepcion) > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
            throw IllegalArgumentException("La distribución del pago no cuadra con el monto registrado.")
        }
    }

    /** Abono de la recepción de hoy, o null si hoy no entró plata. */
    private fun abonoRecepcionSiCorresponde(
        idEntregaFinal: String,
        idempotenciaId: String,
        montoPagadoEnRecepcion: Double,
        metodoPago: String,
        pagosFinales: List<PagoDetalle>,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long,
        fechaLegible: String,
        facturaNumero: String
    ): Map<String, Any>? {
        if (montoPagadoEnRecepcion <= 0.0) return null
        return crearAbonoRecepcion(
            idRecepcion = idempotenciaId.ifBlank { UUID.randomUUID().toString() },
            monto = montoPagadoEnRecepcion,
            metodoPago = metodoPago,
            pagos = pagosFinales,
            usuarioNombre = usuarioNombre,
            usuarioEmail = usuarioEmail,
            ahoraMs = ahoraMs,
            fechaLegible = fechaLegible,
            facturaNumero = facturaNumero
        )
    }

    /** Abono de saldo a favor aplicado hoy, o null si no se usó saldo. */
    private fun abonoSaldoSiCorresponde(
        idEntregaFinal: String,
        saldoUsado: Double,
        numFacturaLimpio: String,
        motivo: String,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long,
        fechaLegible: String
    ): Map<String, Any>? {
        if (saldoUsado <= 0.0) return null
        val metodoCredito = CalculoFinancieroFactura.METODO_CREDITO_PROVEEDOR
        return AbonoContrato.abono(
            id = "saldo-" + (if (idEntregaFinal.isNotBlank()) "abono-saldo-$idEntregaFinal" else UUID.randomUUID().toString()),
            fechaLegible = fechaLegible,
            fechaMs = ahoraMs,
            monto = saldoUsado,
            metodoPago = metodoCredito,
            numeroOperacion = "",
            pagos = listOf(PagoDetalle(metodoPago = metodoCredito, monto = saldoUsado)),
            usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario }.ifBlank { "Administración" },
            usuarioEmail = usuarioEmail,
            motivo = motivo,
            facturaNumero = numFacturaLimpio,
            notas = motivo
        )
    }

    /** Descuenta el saldo del proveedor dentro de la transacción (una sola receta). */
    private fun descontarSaldoSiCorresponde(
        tx: Transaction,
        db: FirebaseFirestore,
        farmaciaId: String,
        sucursalId: String,
        saldoUsado: Double,
        proveedorIdTx: String,
        effectiveFacturaId: String,
        numFacturaLimpio: String,
        motivo: String,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long,
        fechaLegible: String,
        saldoSnap: com.google.firebase.firestore.DocumentSnapshot?,
        operacionId: String
    ) {
        if (saldoUsado <= 0.0) return
        if (proveedorIdTx.isBlank()) throw IllegalStateException("La factura no tiene proveedor vinculado; no se puede aplicar el saldo a favor.")
        SaldoAFavorFirestore.aplicarEnTransaccion(
            tx = tx,
            refSaldo = SaldoAFavorFirestore.refSaldo(db, farmaciaId, sucursalId, proveedorIdTx),
            saldoAUsar = saldoUsado,
            facturaId = effectiveFacturaId,
            facturaNumero = numFacturaLimpio,
            motivo = motivo,
            usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
            usuarioEmail = usuarioEmail,
            ahoraMs = ahoraMs,
            fechaLegible = fechaLegible,
            saldoSnapshot = saldoSnap,
            operacionId = operacionId
        )
    }

    /** Si lo recibido supera al papel sin causa válida, se frena con la verdad. */
    private fun exigirCausaSiAnomalo(verdad: VerdadFactura, causaDiferencia: String) {
        if (verdad.esAnomalo() &&
            !CausaDiferenciaPapel.esValida(causaDiferencia.trim())
        ) {
            throw IllegalArgumentException(
                "Entró " + String.format(Locale.US, "%.2f", abs(verdad.diferencia)) +
                    " más de lo que dice el comprobante (" + String.format(Locale.US, "%.2f", verdad.papel!!) +
                    "). Elige la causa: costo mal capturado o proveedor entregó de más."
            )
        }
    }
    fun asegurar(
        tx: Transaction,
        db: FirebaseFirestore,
        farmaciaId: String,
        sucursalId: String,
        cmd: ComandoIngresoMercaderia,
        pedido: PedidoFresco,
        foto: FotoResto,
        items: ResultadoItems,
        esFacturaFormal: Boolean,
        idEntregaFinal: String,
        ahoraMs: Long,
        fechaLegible: String
    ): ResultadoFactura {
        val numFacturaLimpio = cmd.numeroFactura.trim().uppercase()
        val numFacturaFinal = items.numFacturaFinal
        val totalCostoCalculado = items.totalCostoCalculado
        val itemsFacturaList = items.itemsFacturaList
        var verdadActa: VerdadFactura? = null
        var montoPagadoEstaEntrega = 0.0
        var montoTotalReuso = 0.0
        var facturaRef = foto.facturaRef
        var effectiveFacturaId = foto.effectiveFacturaId
        var esReusoFactura = false

        if ((esFacturaFormal) && effectiveFacturaId != null && facturaRef != null) {
            val saldoUsado = cmd.saldoAFavorUsado.coerceAtLeast(0.0)
            val hayPagoNuevo = cmd.montoPagadoEnRecepcion > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS || saldoUsado > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS || cmd.pagosRecepcion.isNotEmpty()
            val facturaSnap = foto.facturaSnap

            // ¿Mismo papel del mismo pedido? Se decide con la foto fresca.
            val existentePedidoId = facturaSnap?.getString("pedidoId") ?: ""
            val esMismoPedido = esFacturaFormal && existentePedidoId.isNotBlank() && existentePedidoId == cmd.pedidoId
            val legSnap = foto.legSnap
            val legPedidoId = legSnap?.getString("pedidoId") ?: ""
            val esMismoPedidoLegacy = esFacturaFormal && legPedidoId.isNotBlank() && legPedidoId == cmd.pedidoId

            if (facturaSnap != null && facturaSnap.exists()) {
                if (esMismoPedido) {
                    // Misma factura para entrega parcial del mismo pedido: el papel no se
                    // reescribe; los pagos de esta entrega se anexan como abonos (append-only).
                    esReusoFactura = true
                } else {
                    throw IllegalArgumentException("La factura ${numFacturaLimpio} ya fue registrada para ${if (foto.provKey.isNotBlank()) pedido.proveedorNombre else "este proveedor"}. Usa un número nuevo.")
                }
            } else if (legSnap != null && legSnap.exists()) {
                val legProvId = legSnap.getString("proveedorId") ?: ""
                val legProvNombre = legSnap.getString("proveedorNombre") ?: ""
                val same = (legProvId.isNotBlank() && legProvId == pedido.proveedorId) || legProvNombre.trim().equals(pedido.proveedorNombre.trim(), ignoreCase = true)
                if (same) {
                    if (esMismoPedidoLegacy) {
                        // Factura legada (id sin prefijo) de ESTE pedido: es el mismo papel.
                        // Se reutiliza para anexar pagos como abonos; si no, la plata de esta
                        // entrega quedaría sin asiento (datos a medias).
                        val legacyRefFijo = foto.legacyRef
                            ?: throw IllegalStateException("Falta la referencia legada de la factura dentro de la operación.")
                        facturaRef = legacyRefFijo
                        effectiveFacturaId = legacyRefFijo.id
                        esReusoFactura = true
                    } else {
                        throw IllegalArgumentException("La factura ${numFacturaLimpio} ya existe (registro legado) para ${pedido.proveedorNombre}. Usa número nuevo.")
                    }
                }
            }

            if (esReusoFactura) {
                // Entrega parcial de la MISMA factura: el papel ya existe y no se reescribe.
                // Los pagos reales de esta entrega se anexan como abonos (append-only),
                // igual que en Cuentas por Pagar; el saldo a favor se descuenta del proveedor.
                val snapFact = (if (esMismoPedido) facturaSnap else legSnap)
                    ?: throw IllegalStateException("La factura ${numFacturaLimpio} no se pudo leer dentro de la operación. No se asentó nada; intenta de nuevo.")
                if (!snapFact.exists()) throw IllegalStateException("La factura ${numFacturaLimpio} ya no existe; no se pudo registrar esta entrega. Regístrala desde Cuentas por Pagar.")
                if ((snapFact.getString("estadoPago") ?: "").equals("ANULADA", ignoreCase = true)) {
                    throw IllegalStateException("La factura ${numFacturaLimpio} fue ANULADA. No se puede recibir ni pagar sobre una factura anulada: usa un número de factura nuevo para esta entrega.")
                }
                montoTotalReuso = snapFact.getDouble("montoTotal")?.takeIf { it > 0 } ?: 0.0
                @Suppress("UNCHECKED_CAST")
                val abonosPrevios = (snapFact.get("abonos") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                val factExistente = FacturaCompraRepository.mapear(snapFact)
                // Cero = ausente: un montoTotal en 0 significa "sin total" y la
                // verdad la lleva lo recibido (montoAcumulado). Sin este trato,
                // la cadena se quedaría con el 0 y la factura quedaría en 0.
                val totalPapelFactura = factExistente?.totalPapel?.takeIf { it > 0 }
                    ?: snapFact.getDouble("montoTotal")?.takeIf { it > 0 }
                    ?: snapFact.getDouble("montoAcumulado")?.takeIf { it > 0 }
                    ?: cmd.montoFactura.takeIf { it > 0 }
                    ?: 0.0
                // Papel REAL (solo lo escrito por la persona, jamás lo recibido).
                val papelRealFactura = factExistente?.montoTotal?.takeIf { it > 0 }
                    ?: snapFact.getDouble("montoTotal")?.takeIf { it > 0 }
                    ?: 0.0
                val totalEfectivoFactura = factExistente?.totalEfectivo ?: totalPapelFactura
                val montoPagadoPrevio = factExistente?.totalAbonadoReal
                    ?: (snapFact.getDouble("montoPagado") ?: abonosPrevios.sumOf { (it["monto"] as? Number)?.toDouble() ?: 0.0 })
                val saldoPendientePrevio = factExistente?.saldoPendienteReal
                    ?: (totalEfectivoFactura - montoPagadoPrevio).coerceAtLeast(0.0)
                val facturaSinTotalFijo = factExistente?.esSinTotalFijo == true
                @Suppress("UNCHECKED_CAST")
                val itemsPreviosRaw = (snapFact.get("items") as? List<Map<String, Any>>) ?: emptyList()
                val itemsPrevios = FacturaItemConsolidador.consolidarItemsFactura(itemsPreviosRaw, itemsFacturaList)

                // Recibido previo y verdad del acta, calculados antes de validar el
                // pago: en un comprobante sin total fijo el pago de hoy se valida
                // contra lo que entra hoy, no contra el saldo actual de la factura.
                @Suppress("UNCHECKED_CAST")
                val recibidoPrevioTx = VerdadFactura.recibidoPrevio(
                    costosItems = itemsPreviosRaw.map { (it["costoTotal"] as? Number)?.toDouble() ?: 0.0 },
                    acumulado = snapFact.getDouble("montoAcumulado") ?: 0.0
                ).takeIf { it > 0.0 } ?: pedido.recepcionesPrevias
                    .filter { r ->
                        val num = (r["numeroFactura"] as? String).orEmpty()
                        val tipo = (r["tipo"] as? String ?: "RECEPCION").trim()
                        val esFisica = !tipo.startsWith("ANULACION", ignoreCase = true) &&
                            !tipo.startsWith("DEVOLUCION", ignoreCase = true) &&
                            !tipo.startsWith("NOTA_CREDITO", ignoreCase = true)
                        esFisica && num.trim().equals(numFacturaLimpio, ignoreCase = true)
                    }
                    .sumOf { r ->
                        val rItems = (r["items"] as? List<Map<String, Any>>).orEmpty()
                        rItems.sumOf { (it["costoTotalReal"] as? Number)?.toDouble() ?: 0.0 }
                    }.coerceAtLeast(0.0)
                val verdadReuso = VerdadFactura.calcular(
                    papel = papelRealFactura.takeIf { it > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS },
                    recibidoPrevio = recibidoPrevioTx,
                    recibidoHoy = totalCostoCalculado
                )
                verdadActa = verdadReuso
                val acumNuevo = verdadReuso.recibido
                exigirCausaSiAnomalo(verdadReuso, cmd.causaDiferencia)
                val totalEfectivoParaEstado = if (facturaSinTotalFijo) acumNuevo else totalEfectivoFactura

                val pagosFinales = pagosFinalesDe(cmd.pagosRecepcion, cmd.montoPagadoEnRecepcion, cmd.metodoPago)
                validarCuadrePagos(pagosFinales, cmd.montoPagadoEnRecepcion)
                val abonosNuevos = mutableListOf<Map<String, Any>>()
                abonoRecepcionSiCorresponde(
                    idEntregaFinal, cmd.idempotenciaId, cmd.montoPagadoEnRecepcion, cmd.metodoPago, pagosFinales,
                    cmd.usuarioNombre, cmd.usuarioEmail, ahoraMs, fechaLegible, numFacturaLimpio
                )?.let { abonosNuevos.add(it) }
                abonoSaldoSiCorresponde(
                    idEntregaFinal, saldoUsado, numFacturaLimpio,
                    "Saldo a favor aplicado en recepción de ${numFacturaLimpio}",
                    cmd.usuarioNombre, cmd.usuarioEmail, ahoraMs, fechaLegible
                )?.let { abonosNuevos.add(it) }
                descontarSaldoSiCorresponde(
                    tx, db, farmaciaId, sucursalId, saldoUsado, pedido.proveedorId, effectiveFacturaId, numFacturaLimpio,
                    "Saldo a favor aplicado en recepción de ${numFacturaLimpio}",
                    cmd.usuarioNombre, cmd.usuarioEmail, ahoraMs, fechaLegible, foto.saldoSnap, idEntregaFinal
                )
                val pagoNuevoTotal = if (hayPagoNuevo) cmd.montoPagadoEnRecepcion.coerceAtLeast(0.0) + saldoUsado else 0.0
                montoPagadoEstaEntrega = pagoNuevoTotal
                val saldoPermitidoPago = if (facturaSinTotalFijo) totalCostoCalculado else saldoPendientePrevio
                if (pagoNuevoTotal > saldoPermitidoPago + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                    val concepto = if (facturaSinTotalFijo) {
                        "el valor de la mercadería recibida hoy (S/ " +
                            String.format(Locale.US, "%.2f", totalCostoCalculado) + ")"
                    } else {
                        "el saldo pendiente de S/ " +
                            String.format(Locale.US, "%.2f", saldoPendientePrevio) +
                            " de la factura $numFacturaLimpio"
                    }
                    throw IllegalArgumentException(
                        "El pago de S/ " + String.format(Locale.US, "%.2f", pagoNuevoTotal) +
                            " supera $concepto."
                    )
                }
                val totalPagadoNuevo = CalculoFinancieroFactura.redondear2(montoPagadoPrevio + pagoNuevoTotal)
                val saldoRestante = CalculoFinancieroFactura.calcularSaldoPendiente(
                    totalEfectivo = totalEfectivoParaEstado,
                    totalAbonadoVigente = totalPagadoNuevo,
                    esAnulada = false
                )

                // FASE 1.5: Migración de abono legado si abonos está vacío y montoPagado > 0 (Blocker 2)
                val abonosFinales = if (abonosPrevios.isEmpty() && montoPagadoPrevio > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                    val notasLegado = "Abono histórico migrado automáticamente desde montoPagado; el método de pago no quedó registrado"
                    val legacyAbonoMap: Map<String, Any> = AbonoContrato.abono(
                        id = "abono-legado-${snapFact.id}",
                        fechaLegible = (factExistente?.fechaRegistro?.ifBlank { fechaLegible } ?: fechaLegible),
                        fechaMs = ahoraMs,
                        monto = montoPagadoPrevio,
                        metodoPago = "",
                        numeroOperacion = "",
                        pagos = emptyList(),
                        usuarioNombre = "Migración Histórica",
                        usuarioEmail = (factExistente?.usuarioRegistroEmail ?: ""),
                        motivo = notasLegado,
                        facturaNumero = numFacturaLimpio,
                        notas = notasLegado,
                        huellaFija = "legacy-${snapFact.id}-$montoPagadoPrevio"
                    )
                    listOf(legacyAbonoMap) + abonosNuevos
                } else {
                    abonosPrevios + abonosNuevos
                }

                val desglosePagosNuevo = CalculoFinancieroFactura.desglosarPagosRaw(
                    abonosRaw = abonosFinales,
                    montoPagadoFallback = totalPagadoNuevo
                )
                val totalPapelParaEstado = if (facturaSinTotalFijo) acumNuevo else totalPapelFactura
                val totalAjustesFactura = factExistente?.totalAjustes
                    ?: (totalPapelParaEstado - totalEfectivoParaEstado).coerceAtLeast(0.0)
                val nuevoEstado = CalculoFinancieroFactura.clasificarEstadoPago(
                    saldoPendiente = saldoRestante,
                    totalAbonadoVigente = totalPagadoNuevo,
                    esAnulada = false,
                    totalPapel = totalPapelParaEstado,
                    totalAjustes = totalAjustesFactura,
                    dineroReal = desglosePagosNuevo.dineroReal,
                    creditoAplicado = desglosePagosNuevo.creditoAplicado
                )

                tx.update(
                    facturaRef,
                    FacturaContrato.facturaReuso(
                        abonos = abonosFinales,
                        montoPagado = totalPagadoNuevo,
                        estadoPago = nuevoEstado,
                        items = itemsPrevios,
                        montoAcumulado = acumNuevo
                    )
                )
                // Un comprobante sin total fijo se cierra cuando la orden queda
                // completa: el total acumulado por las entregas pasa a ser el total
                // del papel y la factura deja de estar "abierta".
                val entregaCompleta = !ReglaPagoParcial.permitePagoParcialContado(
                    pedido.itemsRaw,
                    cmd.items
                )
                if ((snapFact.getDouble("montoTotal") ?: 0.0) <= 0.01 && entregaCompleta) {
                    tx.update(facturaRef, mapOf("montoTotal" to acumNuevo))
                }
            } else {
                        // ── CREACIÓN: factura nueva (una sola vez, inmutable) ──
                        // Paso 2: el total del papel deja de nacer del costo. Si la
                        // persona escribió el total, ese es el total. Si no, el campo
                        // queda en 0 (sin total) y la verdad la lleva lo recibido.
                        val montoTotalDoc = if (cmd.montoFactura > 0) cmd.montoFactura else 0.0
                        val costoHoyDoc = CalculoFinancieroFactura.redondear2(totalCostoCalculado)
                        // Para validar pagos y estado se usa el papel si existe y si
                        // no, lo que entra hoy (la deuda crece con lo recibido).
                        val totalReferenciaDoc = if (montoTotalDoc > 0) montoTotalDoc else costoHoyDoc
                        // Factura nueva nace con previo 0. Solo el exceso es
                        // anómalo y exige causa válida (misma regla que la pantalla).
                        val verdadNueva = VerdadFactura.calcular(
                            papel = montoTotalDoc.takeIf { it > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS },
                            recibidoPrevio = 0.0,
                            recibidoHoy = costoHoyDoc
                        )
                        verdadActa = verdadNueva
                        exigirCausaSiAnomalo(verdadNueva, cmd.causaDiferencia)
                        // Pago mixto real de la recepción: porciones + saldo a favor.
                        val pagosFinales = pagosFinalesDe(cmd.pagosRecepcion, cmd.montoPagadoEnRecepcion, cmd.metodoPago)
                        validarCuadrePagos(pagosFinales, cmd.montoPagadoEnRecepcion)
                        val totalPagado = cmd.montoPagadoEnRecepcion.coerceAtLeast(0.0) + saldoUsado
                        montoPagadoEstaEntrega = totalPagado
                        if (totalPagado > totalReferenciaDoc + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                            throw IllegalArgumentException("El pago registrado supera el total de la factura.")
                        }
                        // Contado: se paga completo al recibir, salvo que la entrega sea
                        // parcial. En ese caso se paga solo lo recibido y el saldo queda
                        // vivo para la próxima entrega, sin inventar un pago total.
                        if (cmd.condicionPago.contains("Contado", ignoreCase = true) &&
                            totalPagado < totalReferenciaDoc - CalculoFinancieroFactura.TOLERANCIA_CENTIMOS &&
                            !ReglaPagoParcial.permitePagoParcialContado(pedido.itemsRaw, cmd.items)
                        ) {
                            throw IllegalArgumentException(
                                "Factura al contado: registra el pago completo al recibir (faltan " +
                                    String.format(Locale.US, "%.2f", (totalReferenciaDoc - totalPagado)) +
                                    "). Si se pagará después, elige Crédito."
                            )
                        }
                        val saldoPendienteRec = CalculoFinancieroFactura.calcularSaldoPendiente(totalReferenciaDoc, totalPagado, false)
                        var dineroRecepcion = 0.0
                        var creditoRecepcion = saldoUsado
                        if (pagosFinales.isNotEmpty()) {
                            for (p in pagosFinales) {
                                if (CalculoFinancieroFactura.esMetodoCreditoProveedor(p.metodoPago)) {
                                    creditoRecepcion += p.monto.coerceAtLeast(0.0)
                                } else {
                                    dineroRecepcion += p.monto.coerceAtLeast(0.0)
                                }
                            }
                        } else if (cmd.montoPagadoEnRecepcion > 0.0) {
                            if (CalculoFinancieroFactura.esMetodoCreditoProveedor(cmd.metodoPago)) {
                                creditoRecepcion += cmd.montoPagadoEnRecepcion.coerceAtLeast(0.0)
                            } else {
                                dineroRecepcion += cmd.montoPagadoEnRecepcion.coerceAtLeast(0.0)
                            }
                        }
                        val estadoPago = CalculoFinancieroFactura.clasificarEstadoPago(
                            saldoPendiente = saldoPendienteRec,
                            totalAbonadoVigente = totalPagado,
                            esAnulada = false,
                            totalPapel = totalReferenciaDoc,
                            totalAjustes = 0.0,
                            dineroReal = CalculoFinancieroFactura.redondear2(dineroRecepcion),
                            creditoAplicado = CalculoFinancieroFactura.redondear2(creditoRecepcion)
                        )

                        val abonosNuevos = mutableListOf<Map<String, Any>>()
                        abonoRecepcionSiCorresponde(
                            idEntregaFinal, cmd.idempotenciaId, cmd.montoPagadoEnRecepcion, cmd.metodoPago, pagosFinales,
                            cmd.usuarioNombre, cmd.usuarioEmail, ahoraMs, fechaLegible, numFacturaLimpio
                        )?.let { abonosNuevos.add(it) }
                        abonoSaldoSiCorresponde(
                            idEntregaFinal, saldoUsado, numFacturaLimpio,
                            "Saldo a favor aplicado en la recepción",
                            cmd.usuarioNombre, cmd.usuarioEmail, ahoraMs, fechaLegible
                        )?.let { abonosNuevos.add(it) }

                        // El saldo a favor SOLO se descuenta aquí, al guardar la recepción
                        // (nunca al tocar el interruptor). Si el proveedor ya no tiene saldo,
                        // la transacción aborta y no se asienta nada.
                        descontarSaldoSiCorresponde(
                            tx, db, farmaciaId, sucursalId, saldoUsado, pedido.proveedorId, effectiveFacturaId, numFacturaLimpio,
                            "Saldo a favor aplicado en la recepción",
                            cmd.usuarioNombre, cmd.usuarioEmail, ahoraMs, fechaLegible, foto.saldoSnap, idEntregaFinal
                        )

                        val tipoDocCalculado = when {
                            numFacturaLimpio.startsWith("F") -> "FACTURA"
                            numFacturaLimpio.startsWith("B") -> "BOLETA"
                            numFacturaLimpio.startsWith("G") -> "GUIA"
                            else -> "FACTURA"
                        }
                        val serieCalculada = if (numFacturaLimpio.contains("-")) numFacturaLimpio.substringBefore("-") else ""
                        val correlativoCalculado = if (numFacturaLimpio.contains("-")) numFacturaLimpio.substringAfter("-") else (numFacturaLimpio)

                        val facturaData = FacturaContrato.facturaCreacion(
                            id = effectiveFacturaId,
                            numeroFactura = numFacturaLimpio,
                            tipoDoc = tipoDocCalculado,
                            serie = serieCalculada,
                            correlativo = correlativoCalculado,
                            fechaEmision = (if (cmd.fechaEmisionPapel.trim().isNotBlank()) cmd.fechaEmisionPapel.trim() else ""),
                            fechaRecepcion = fechaLegible,
                            proveedorId = pedido.proveedorId,
                            proveedorNombre = pedido.proveedorNombre,
                            rucProveedor = pedido.proveedorRuc,
                            pedidoId = (cmd.pedidoId ?: ""),
                            pedidoNumeroOrden = pedido.numeroOrden,
                            condicionPago = cmd.condicionPago,
                            fechaVencimientoPago = cmd.fechaVencimientoPago,
                            estadoPago = estadoPago,
                            montoTotal = montoTotalDoc,
                            montoAcumulado = CalculoFinancieroFactura.redondear2(totalCostoCalculado),
                            montoPagado = totalPagado,
                            abonos = abonosNuevos,
                            items = itemsFacturaList,
                            usuarioRegistroEmail = cmd.usuarioEmail
                        )
                        tx.set(facturaRef, facturaData)
                    }
                }

                return ResultadoFactura(
                    facturaRef = facturaRef,
                    effectiveFacturaId = effectiveFacturaId,
                    esReusoFactura = esReusoFactura,
                    verdadActa = verdadActa,
                    montoPagadoEstaEntrega = montoPagadoEstaEntrega,
                    montoTotalReuso = montoTotalReuso
                )
            }
        }