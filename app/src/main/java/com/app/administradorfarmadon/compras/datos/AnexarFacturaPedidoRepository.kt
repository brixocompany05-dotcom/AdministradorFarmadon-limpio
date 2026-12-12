@file:Suppress("UNCHECKED_CAST")

package com.app.administradorfarmadon.compras.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.AbonoContrato
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel
import com.app.administradorfarmadon.compras.recepcion.datos.RecepcionContrato
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.inventario.compartido.logica.FacturaContrato
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Implementación de datos para el anexado de factura a una orden ya recibida (S/C).
 * Crea la factura PENDIENTE en Cuentas por Pagar SIN mover stock, kardex ni cantidades:
 * lo físico ya entró; aquí solo nace la deuda. La orden firma el evento en su bitácora.
 * Transaccional: factura + orden se escriben juntas o no se escribe nada.
 */
class AnexarFacturaPedidoRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "AnexarFacturaPedidoRepo"
    }

    private fun obtenerIds(): Pair<String, String>? {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return null
        return Pair(f, s)
    }

    /**
     * Anexa un comprobante tardío a una orden previamente recibida sin comprobante (S/C).
     * Crea la factura en compras_facturas usando [FacturaContrato.facturaCreacion],
     * asienta el abono si fue pagada al contado con [AbonoContrato.abono], y sincroniza
     * las actas de recepción de la orden en una sola transacción atómica (R25, R9).
     */
    internal suspend fun anexarFacturaAOrden(
        pedidoId: String,
        numeroFactura: String,
        montoTotal: Double,
        condicionPago: String = "Crédito",
        fechaVencimientoPago: String = "",
        fechaEmisionPapel: String = "",
        metodoPago: String = "",
        numeroOperacionPago: String = "",
        usuarioEmail: String = "",
        usuarioNombre: String = "",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        opRef: com.google.firebase.firestore.DocumentReference? = null,
        journalData: Map<String, Any>? = null,
        huellaEsperada: String? = null,
        causaDiferencia: String = ""
    ): Result<ResultadoOperacionFinanciera> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            obtenerIds() ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        }
        val (farmaciaId, sucursalId) = ids

        val numFacturaLimpio = numeroFactura.trim().uppercase()
        if (pedidoId.isBlank()) return Result.failure(IllegalArgumentException("La orden no tiene identificador."))
        if (numFacturaLimpio.isBlank() || RecepcionMercaderiaEstado.esSinComprobante(numFacturaLimpio)) {
            return Result.failure(IllegalArgumentException("Escribe el número real del comprobante (ej. F001-1234), no un código provisorio (S/C, SC-, SIN-FACT)."))
        }
        if (montoTotal <= 0.0) return Result.failure(IllegalArgumentException("El total del comprobante debe ser mayor a 0."))

        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
            val ahoraMs = HoraServidor.ahoraMs()
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val fechaLegible = sdf.format(Date(ahoraMs))
            val cleanFacturaNumero = numFacturaLimpio.replace("/", "-").replace(" ", "_")
            val montoTotalDoc = CalculoFinancieroFactura.redondear2(montoTotal)

            val resultado = db.runTransaction { tx ->
                if (opRef != null) {
                    val opSnap = tx.get(opRef)
                    if (opSnap.exists()) {
                        val huellaOp = opSnap.getString("huella").orEmpty()
                        return@runTransaction if (huellaOp == huellaEsperada) {
                            ResultadoOperacionFinanciera.YaAplicada("La factura ya estaba anexada a la orden; no se duplicó.")
                        } else {
                            ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID pero distinto contenido.")
                        }
                    }
                }
                val refPedidoAnexoAbierto = FarmadonPaths.pedidosAbiertos(db, farmaciaId, sucursalId).document(pedidoId)
                val refPedidoAnexoHistorial = FarmadonPaths.pedidosHistorial(db, farmaciaId, sucursalId).document(pedidoId)
                val pedidoSnap = leerPedidoEnTx(tx, refPedidoAnexoAbierto, refPedidoAnexoHistorial)
                if (pedidoSnap == null || !pedidoSnap.exists()) throw IllegalStateException("La orden ya no existe.")
                val estadoOrden = pedidoSnap.getString("estado") ?: ""
                if (estadoOrden == "CANCELADO") throw IllegalStateException("La orden está CANCELADA; no admite facturas.")
                if (estadoOrden == "BORRADOR") throw IllegalStateException("La orden aún es borrador; no admite facturas.")
                if (estadoOrden.trim().equals("DESCONOCIDO", ignoreCase = true)) throw IllegalStateException("La orden está en revisión (estado no reconocido); no admite facturas hasta corregirla.")
                val recepcionesPrevias = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>) ?: emptyList()
                if (recepcionesPrevias.isEmpty()) throw IllegalStateException("La orden aún no recibe mercadería; la factura nace con la recepción.")
                fun esActaNoFisica(tipo: String): Boolean {
                    val t = tipo.trim().uppercase()
                    return t.startsWith("ANULACION") || t.startsWith("DEVOLUCION") || t.startsWith("NOTA_CREDITO")
                }
                val indicesPendientes = recepcionesPrevias.mapIndexedNotNull { idx, rec ->
                    val tipo = (rec["tipo"] as? String ?: "RECEPCION")
                    if (esActaNoFisica(tipo)) null
                    else {
                        val fid = (rec["facturaId"] as? String ?: "").trim()
                        val num = (rec["numeroFactura"] as? String ?: "")
                        // Una recepción cuya factura fue anulada (y la mercadería sigue en
                        // estante) vuelve a estar pendiente del comprobante correcto (R3).
                        val comprobanteAnulado = rec["comprobanteAnulado"] as? Boolean ?: false
                        when {
                            comprobanteAnulado -> idx
                            fid.isNotBlank() -> null
                            RecepcionMercaderiaEstado.esSinComprobante(num) -> idx
                            else -> null
                        }
                    }
                }
                if (indicesPendientes.isEmpty()) throw IllegalStateException("La orden ya tiene factura anexada. Revisa Cuentas por Pagar; no se puede facturar dos veces la misma recepción.")
                val proveedorIdTx = pedidoSnap.getString("proveedorId") ?: ""
                val proveedorNombreTx = pedidoSnap.getString("proveedorNombre") ?: ""
                val proveedorRucTx = pedidoSnap.getString("proveedorRuc") ?: ""
                val numeroOrdenTx = pedidoSnap.getString("numeroOrden") ?: ""
                val esCompraSinProveedor = proveedorIdTx.isBlank() &&
                    com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(proveedorNombreTx)
                if (esCompraSinProveedor && condicionPago.contains("Crédito", ignoreCase = true)) {
                    throw IllegalArgumentException(
                        "Un pedido sin proveedor no admite crédito; registra el comprobante al contado."
                    )
                }

                val provKey = when {
                    proveedorIdTx.isNotBlank() -> proveedorIdTx.trim()
                    esCompraSinProveedor -> "SIN_PROV_${pedidoId.trim()}"
                    proveedorNombreTx.isNotBlank() -> proveedorNombreTx.trim().uppercase().replace("/", "-").replace(" ", "_").replace(".", "__DOT__")
                    else -> ""
                }
                val facturaId = if (provKey.isNotBlank()) "${provKey}__${cleanFacturaNumero}" else cleanFacturaNumero
                val facturaRef = tiendaRef.collection("compras_facturas").document(facturaId)
                if (tx.get(facturaRef).exists()) {
                    throw IllegalArgumentException("La factura $numFacturaLimpio ya está registrada. Revisa Cuentas por Pagar.")
                }
                if (provKey.isNotBlank()) {
                    val legacyRef = tiendaRef.collection("compras_facturas").document(cleanFacturaNumero)
                    if (legacyRef.id != facturaRef.id && tx.get(legacyRef).exists()) {
                        throw IllegalArgumentException("La factura $numFacturaLimpio ya existe (registro anterior). Revisa Cuentas por Pagar.")
                    }
                }

                val itemsFacturaSinConsolidar = mutableListOf<Map<String, Any>>()
                indicesPendientes.forEach { idx ->
                    val rec = recepcionesPrevias[idx]
                    val recItems = (rec["items"] as? List<Map<String, Any>>) ?: emptyList()
                    recItems.forEach { ri ->
                        val vtoFinal = run {
                            val vtoRaw = (ri["vencimiento"] as? String)?.trim().orEmpty()
                            val vtoNorm = FechaVencimientoHelper.normalizar(vtoRaw)
                            if (vtoRaw.isBlank() || vtoNorm == null) {
                                val loteNom = (ri["loteNumero"] as? String)?.trim().orEmpty()
                                val prodNom = (ri["productoNombre"] as? String)?.trim().orEmpty()
                                throw IllegalArgumentException("El lote '$loteNom' del producto '$prodNom' en la recepción previa no tiene una fecha de vencimiento válida (dato corrupto).")
                            }
                            vtoNorm
                        }
                        val contenidoPresentacionesRaw = ri["contenidoPresentaciones"] as? Map<*, *>
                        val contenidoPresentaciones = contenidoPresentacionesRaw
                            ?.mapNotNull { (clave, valor) ->
                                val nombre = (clave as? String)?.trim().orEmpty()
                                val contenido = (valor as? Number)?.toDouble() ?: 0.0
                                if (nombre.isNotBlank() && contenido > 0.0) nombre to contenido else null
                            }
                            ?.toMap()
                            ?: emptyMap()
                        itemsFacturaSinConsolidar.add(
                            FacturaContrato.itemFactura(
                                productoId = ri["productoId"] as? String ?: "",
                                productoNombre = ri["productoNombre"] as? String ?: "",
                                empaque = ri["presentacion"] as? String ?: "Und",
                                loteNumero = ri["loteNumero"] as? String ?: "",
                                vencimiento = vtoFinal,
                                cantidadTotal = ((ri["cantidadTotal"] as? Number)?.toDouble() ?: 0.0),
                                cantidadComprada = ((ri["cantidadComprada"] as? Number)?.toDouble() ?: 0.0),
                                bonificacionGratis = ((ri["bonificacionGratis"] as? Number)?.toDouble() ?: 0.0),
                                costoTotal = ((ri["costoTotalReal"] as? Number)?.toDouble() ?: 0.0),
                                costoUnitario = ((ri["costoUnitarioReal"] as? Number)?.toDouble() ?: 0.0),
                                factorContenido = ((ri["factorContenido"] as? Number)?.toDouble() ?: 0.0),
                                unidadContenido = ri["unidadContenido"] as? String ?: "",
                                contenidoPresentaciones = contenidoPresentaciones
                            )
                        )
                    }
                }
                val itemsFacturaList = com.app.administradorfarmadon.compras.logica.FacturaItemConsolidador.consolidarItemsFactura(
                    emptyList(),
                    itemsFacturaSinConsolidar
                )

                val tipoDocCalculado = when {
                    numFacturaLimpio.startsWith("F") -> "FACTURA"
                    numFacturaLimpio.startsWith("B") -> "BOLETA"
                    numFacturaLimpio.startsWith("G") -> "GUIA"
                    else -> "FACTURA"
                }
                val acumuladoReal = CalculoFinancieroFactura.redondear2(itemsFacturaList.sumOf { (it["costoTotal"] as? Number)?.toDouble() ?: 0.0 })
                val diferenciaPapelDoc = CalculoFinancieroFactura.redondear2(montoTotalDoc - acumuladoReal)
                val hayDescuadreFinanciero = kotlin.math.abs(diferenciaPapelDoc) > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
                if (hayDescuadreFinanciero && !CausaDiferenciaPapel.esValida(causaDiferencia.trim())) {
                    throw IllegalArgumentException("El total del comprobante ($montoTotalDoc) no coincide con la mercadería recibida ($acumuladoReal). Selecciona la causa del descuadre para continuar.")
                }
                val serieCalculada = if (numFacturaLimpio.contains("-")) numFacturaLimpio.substringBefore("-") else ""
                val correlativoCalculado = if (numFacturaLimpio.contains("-")) numFacturaLimpio.substringAfter("-") else numFacturaLimpio
                val emisionFinal = fechaEmisionPapel.trim().ifBlank {
                    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(ahoraMs))
                }
                val esContado = condicionPago.trim().contains("Contado", ignoreCase = true)
                val tieneComprobante = esContado && numeroOperacionPago.trim().isNotBlank()
                val montoPagadoAnexo = if (tieneComprobante) montoTotalDoc else 0.0
                val saldoPendienteAnexo = if (tieneComprobante) 0.0 else montoTotalDoc
                val estadoPagoAnexo = CalculoFinancieroFactura.clasificarEstadoPago(
                    saldoPendiente = saldoPendienteAnexo,
                    totalAbonadoVigente = montoPagadoAnexo,
                    esAnulada = false,
                    totalPapel = montoTotalDoc,
                    totalAjustes = 0.0,
                    dineroReal = montoPagadoAnexo,
                    creditoAplicado = 0.0
                )
                val abonosAnexo: List<Map<String, Any>> = if (tieneComprobante) {
                    val notasAbono = "Pago realizado con comprobante ${numeroOperacionPago.trim()}; el papel se anexó después."
                    listOf(
                        AbonoContrato.abono(
                            id = "anexo-${facturaId}",
                            fechaLegible = fechaLegible,
                            fechaMs = ahoraMs,
                            monto = montoTotalDoc,
                            metodoPago = metodoPago.trim(),
                            numeroOperacion = numeroOperacionPago.trim(),
                            pagos = emptyList(),
                            usuarioNombre = usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                            usuarioEmail = usuarioEmail,
                            motivo = notasAbono,
                            facturaNumero = numFacturaLimpio,
                            notas = notasAbono
                        )
                    )
                } else emptyList()

                val facturaData = FacturaContrato.facturaCreacion(
                    id = facturaId,
                    numeroFactura = numFacturaLimpio,
                    tipoDoc = tipoDocCalculado,
                    serie = serieCalculada,
                    correlativo = correlativoCalculado,
                    fechaEmision = emisionFinal,
                    fechaRecepcion = fechaLegible,
                    proveedorId = proveedorIdTx,
                    proveedorNombre = proveedorNombreTx,
                    rucProveedor = proveedorRucTx,
                    pedidoId = pedidoId,
                    pedidoNumeroOrden = numeroOrdenTx,
                    condicionPago = condicionPago.trim().ifBlank { "Crédito" },
                    fechaVencimientoPago = fechaVencimientoPago.trim(),
                    estadoPago = estadoPagoAnexo,
                    montoTotal = montoTotalDoc,
                    montoAcumulado = acumuladoReal,
                    montoPagado = montoPagadoAnexo,
                    abonos = abonosAnexo,
                    items = itemsFacturaList,
                    usuarioRegistroEmail = usuarioEmail
                )
                tx.set(facturaRef, facturaData)

                val montoPrevio = pedidoSnap.getDouble("montoFacturadoReal") ?: 0.0
                val bitacoraActual = (pedidoSnap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                val firmaUsuario = usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } }
                val moneda = SessionManager.monedaSimboloEfectivo
                val primerIndicePendiente = indicesPendientes.first()
                val recepcionesActualizadas: List<Map<String, Any>> = recepcionesPrevias.mapIndexed { idx, rec ->
                    if (!indicesPendientes.contains(idx)) rec
                    else {
                        val esPrimeraPendiente = idx == primerIndicePendiente
                        RecepcionContrato.anexarComprobante(
                            mapaPrevio = rec,
                            numeroFactura = numFacturaLimpio,
                            facturaId = facturaId,
                            condicionPago = condicionPago,
                            fechaVencimientoPago = fechaVencimientoPago,
                            tieneComprobante = tieneComprobante && esPrimeraPendiente,
                            montoPagado = if (esPrimeraPendiente) montoPagadoAnexo else 0.0,
                            papelMonto = montoTotalDoc,
                            diferenciaPapel = diferenciaPapelDoc,
                            causaDiferencia = if (hayDescuadreFinanciero) causaDiferencia.trim() else ""
                        )
                    }
                }
                val detalleBitacora = if (hayDescuadreFinanciero) {
                    "Factura $numFacturaLimpio anexada por $moneda ${String.format(Locale.US, "%.2f", montoTotalDoc)} (mercadería $moneda ${String.format(Locale.US, "%.2f", acumuladoReal)}, causa: ${CausaDiferenciaPapel.etiqueta(causaDiferencia)}; sin movimiento de stock)."
                } else {
                    "Factura $numFacturaLimpio anexada por $moneda ${String.format(Locale.US, "%.2f", montoTotalDoc)} (papel llegado después; sin movimiento de stock)."
                }
                tx.update(
                    pedidoSnap.reference,
                    mapOf(
                        "version" to com.app.administradorfarmadon.compras.datos.versionIncrementada(pedidoSnap),
                        "montoFacturadoReal" to CalculoFinancieroFactura.redondear2(montoPrevio + montoTotalDoc),
                        "recepciones" to recepcionesActualizadas,
                        "bitacora" to bitacoraActual + PedidoContrato.entradaBitacora(
                            tipo = "EDICION",
                            usuario = firmaUsuario,
                            fechaLegible = fechaLegible,
                            ahoraMs = ahoraMs,
                            detalle = detalleBitacora
                        ),
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                if (opRef != null && journalData != null) {
                    tx.set(opRef, journalData)
                }

                ResultadoOperacionFinanciera.Aplicada("Factura $numFacturaLimpio anexada a la orden con éxito.")
            }.await()

            Result.success(resultado)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error anexando factura $numeroFactura a pedido $pedidoId: ${e.message}", e)
            Result.failure(e)
        }
    }
}
