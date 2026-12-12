@file:Suppress("UNCHECKED_CAST")

package com.app.administradorfarmadon.inventario.compartido.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Resultado estructurado del ingreso de mercaderÃ­a en almacÃ©n/compras (R1, R3, R5.1).
 * Reporta si la transacciÃ³n fue una aplicaciÃ³n nueva o idempotente, junto con el
 * nÃºmero de comprobante definitivo (formal o SIN-FACT generado atÃ³micamente).
 */
data class IngresoResultado(
    val fueNuevo: Boolean,
    val numeroComprobanteFinal: String
)

/**
 * Fuente Ãºnica de verdad para TODO ingreso de mercaderÃ­a (R1/R3/R8/R10).
 * Reemplaza la duplicaciÃ³n entre PedidoCompraRepository y StockEntryRepository.
 * Un solo runTransaction: producto+lote+stock + kardex + factura INMUTABLE + pedido (si viene pedidoId).
 * Sin arrayUnion en factura â€” una factura es un papel inmutable, no se edita.
 * Sin conciliar parche â€” si viene pedidoId es recepciÃ³n, si no es ingreso suelto.
 */
class IngresoMercaderiaRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "IngresoMercaderiaRepository"
    }

    private fun obtenerIds(): Pair<String, String>? {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return null
        return Pair(f, s)
    }

    /**
     * Ingreso atÃ³mico. Si pedidoId != null â†’ recepciÃ³n de pedido (valida saldos, factura obligatoria, acta en pedido).
     * Si pedidoId == null â†’ ingreso directo suelto (S/C permitido, no toca pedidos).
     * Retorna Result.success(true) si fue una operaciÃ³n nueva, o Result.success(false) si ya estaba aplicada.
     */
    internal suspend fun ingresar(
        pedidoId: String? = null,
        numeroFactura: String = "",
        condicionPago: String = "Contado",
        fechaVencimientoPago: String = "",
        fechaEmisionPapel: String = "",
        montoFactura: Double = 0.0,
        montoPagadoEnRecepcion: Double = 0.0,
        metodoPago: String = "",
        pagosRecepcion: List<com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle> = emptyList(),
        saldoAFavorUsado: Double = 0.0,
        items: List<ItemRecepcionEntrega>,
        cerrarConAjuste: Boolean = false,
        usuarioEmail: String = "",
        usuarioNombre: String = "",
        terminalIdParam: String? = null,
        idempotenciaId: String = "",
        notasActa: String = "",
        causaDiferencia: String = "",
        detalleDiferencia: String = "",
        faltantesDescartados: List<String> = emptyList(),
        versionPedidoAlAbrir: Long? = null,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        huella: String = ""
    ): Result<IngresoResultado> {
        val cmd = ComandoIngresoMercaderia(
            pedidoId = pedidoId,
            numeroFactura = numeroFactura,
            condicionPago = condicionPago,
            fechaVencimientoPago = fechaVencimientoPago,
            fechaEmisionPapel = fechaEmisionPapel,
            montoFactura = montoFactura,
            montoPagadoEnRecepcion = montoPagadoEnRecepcion,
            metodoPago = metodoPago,
            pagosRecepcion = pagosRecepcion,
            saldoAFavorUsado = saldoAFavorUsado,
            items = items,
            cerrarConAjuste = cerrarConAjuste,
            usuarioEmail = usuarioEmail,
            usuarioNombre = usuarioNombre,
            terminalIdParam = terminalIdParam,
            idempotenciaId = idempotenciaId,
            notasActa = notasActa,
            causaDiferencia = causaDiferencia,
            detalleDiferencia = detalleDiferencia,
            faltantesDescartados = faltantesDescartados,
            versionPedidoAlAbrir = versionPedidoAlAbrir,
            farmaciaIdParam = farmaciaIdParam,
            sucursalIdParam = sucursalIdParam,
            huella = huella
        )
        val ids = if (cmd.farmaciaIdParam != null && cmd.sucursalIdParam != null) {
            Pair(cmd.farmaciaIdParam, cmd.sucursalIdParam)
        } else {
            obtenerIds() ?: return Result.failure(IllegalStateException("No hay sesiÃ³n de farmacia activa."))
        }
        val (farmaciaId, sucursalId) = ids

        val esRecepcionPedido = !cmd.pedidoId.isNullOrBlank()
        val numFacturaLimpio = cmd.numeroFactura.trim().uppercase()

        // Fase 0: esta puerta solo asienta recepciones contra una orden de compra.
        // El ingreso suelto sin pedido no tiene llamadores y se retirÃ³.
        if (!esRecepcionPedido) {
            return Result.failure(IllegalStateException("El ingreso suelto sin orden de compra no estÃ¡ habilitado. Toda mercaderÃ­a entra contra una orden de compra."))
        }
        val ahoraMs = HoraServidor.ahoraMs()
        val itemsConIngreso = cmd.items.filter { it.cantidadTotal > 0 }
        ValidadorPrevioIngreso.validar(
            numFacturaLimpio = numFacturaLimpio,
            fechaEmisionPapel = cmd.fechaEmisionPapel,
            itemsConIngreso = itemsConIngreso,
            montoPagadoEnRecepcion = cmd.montoPagadoEnRecepcion,
            pagosRecepcion = cmd.pagosRecepcion,
            saldoAFavorUsado = cmd.saldoAFavorUsado,
            ahoraMs = ahoraMs
        )?.let { return Result.failure(IllegalArgumentException(it)) }
        val esSinPapel = numFacturaLimpio.isBlank() || numFacturaLimpio == "S/C" || numFacturaLimpio.startsWith("S/C") || numFacturaLimpio.startsWith("SIN-FACT") || numFacturaLimpio.startsWith("SC-")
        val esFacturaFormal = !esSinPapel
        val esFormatoSecuenciaCompleto = numFacturaLimpio.startsWith("SIN-FACT-") && numFacturaLimpio.length >= 14
        val debeGenerarSinFactura = !esFormatoSecuenciaCompleto && (numFacturaLimpio.isBlank() || numFacturaLimpio == "S/C" || numFacturaLimpio.startsWith("S/C") || numFacturaLimpio == "SIN-FACT" || numFacturaLimpio == "SC-")

        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val fechaLegible = sdf.format(Date(ahoraMs))
            val cleanFacturaNumero = numFacturaLimpio.replace("/", "-").replace(" ", "_")
            val idEntregaFinal = if (cmd.idempotenciaId.isNotBlank()) cmd.idempotenciaId.trim() else UUID.randomUUID().toString()

            val resIngreso = db.runTransaction { tx ->
                val opRef = if (idEntregaFinal.isNotBlank()) {
                    FarmadonPaths.operacionesCompras(db, farmaciaId, sucursalId).document(idEntregaFinal)
                } else null
                val opSnap = opRef?.let { tx.get(it) }
                if (opSnap != null && opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    if (cmd.huella.isNotBlank() && huellaOp != cmd.huella) {
                        throw IllegalStateException("Existe una operaciÃ³n con el mismo ID '$idEntregaFinal' pero distinto contenido.")
                    }
                    val numDocYaExistente = opSnap.getString("numeroFactura").orEmpty().ifBlank { numFacturaLimpio }
                    return@runTransaction IngresoResultado(fueNuevo = false, numeroComprobanteFinal = numDocYaExistente)
                }

                // â”€â”€ Pedido: foto fresca con guardas (estado, versiÃ³n, presencia, saldos) â”€â”€
                val pedido = when (val lec = FotoFrescaIngreso.leerPedido(
                    tx = tx,
                    db = db,
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    pedidoId = cmd.pedidoId.orEmpty(),
                    versionPedidoAlAbrir = cmd.versionPedidoAlAbrir,
                    terminalIdParam = cmd.terminalIdParam,
                    usuarioNombre = cmd.usuarioNombre,
                    usuarioEmail = cmd.usuarioEmail,
                    ahoraMs = ahoraMs,
                    itemsConIngreso = itemsConIngreso,
                    numFacturaLimpio = numFacturaLimpio,
                    idEntregaFinal = idEntregaFinal
                )) {
                    is ResultadoLecturaPedido.YaAplicado ->
                        return@runTransaction IngresoResultado(fueNuevo = false, numeroComprobanteFinal = lec.numeroComprobante)
                    is ResultadoLecturaPedido.Fresco -> lec.pedido
                }

                // â”€â”€ Foto fresca restante: factura, productos, saldo y contador â”€â”€
                // (todas las lecturas antes de cualquier escritura)
                val esCompraSinProveedor = pedido.proveedorId.isBlank() &&
                    com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(pedido.proveedorNombre)
                if (esCompraSinProveedor && cmd.condicionPago.contains("CrÃ©dito", ignoreCase = true)) {
                    throw IllegalArgumentException(
                        "Un pedido sin proveedor no admite crÃ©dito; regÃ­stralo al contado o sin comprobante."
                    )
                }

                val foto = FotoFrescaIngreso.leerRestoFoto(
                    tx = tx,
                    db = db,
                    tiendaRef = tiendaRef,
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    esFacturaFormal = esFacturaFormal,
                    cleanFacturaNumero = cleanFacturaNumero,
                    pedidoId = cmd.pedidoId.orEmpty(),
                    proveedorIdTx = pedido.proveedorId,
                    proveedorNombreTx = pedido.proveedorNombre,
                    itemsConIngreso = itemsConIngreso,
                    saldoAFavorUsado = cmd.saldoAFavorUsado,
                    debeGenerarSinFactura = debeGenerarSinFactura
                )

                // â”€â”€ 1. Ãtems al inventario: lotes, costo, stock y kardex â”€â”€
                val items = FaseItemsInventario.aplicar(
                    tx = tx,
                    tiendaRef = tiendaRef,
                    itemsConIngreso = itemsConIngreso,
                    productSnaps = foto.productSnaps,
                    contadorSinFacturaRef = foto.contadorSinFacturaRef,
                    contadorSinFacturaSnap = foto.contadorSinFacturaSnap,
                    numFacturaLimpio = numFacturaLimpio,
                    debeGenerarSinFactura = debeGenerarSinFactura,
                    esRecepcionPedido = esRecepcionPedido,
                    pedidoId = cmd.pedidoId,
                    proveedorNombreTx = pedido.proveedorNombre,
                    proveedorIdTx = pedido.proveedorId,
                    condicionPago = cmd.condicionPago,
                    usuarioEmail = cmd.usuarioEmail,
                    usuarioNombre = cmd.usuarioNombre,
                    ahoraMs = ahoraMs,
                    fechaLegible = fechaLegible
                )

                // â”€â”€ 2. Factura inmutable (crea o reutiliza el papel) â”€â”€
                val factura = FaseFacturaIngreso.asegurar(
                    tx = tx,
                    db = db,
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    cmd = cmd,
                    pedido = pedido,
                    foto = foto,
                    items = items,
                    esFacturaFormal = esFacturaFormal,
                    idEntregaFinal = idEntregaFinal,
                    ahoraMs = ahoraMs,
                    fechaLegible = fechaLegible
                )

                // â”€â”€ 3. Acta en el pedido â”€â”€
                FaseActaPedido.asentar(
                    tx = tx,
                    db = db,
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    cmd = cmd,
                    pedido = pedido,
                    items = items,
                    factura = factura,
                    itemsConIngreso = itemsConIngreso,
                    idEntregaFinal = idEntregaFinal,
                    esFacturaFormal = esFacturaFormal,
                    ahoraMs = ahoraMs,
                    fechaLegible = fechaLegible
                )

                if (opRef != null) {
                    val journalData = mapOf(
                        "id" to idEntregaFinal,
                        "tipo" to (if (esRecepcionPedido) "RECEPCION_PEDIDO" else "INGRESO_DIRECTO"),
                        "farmaciaId" to farmaciaId,
                        "sucursalId" to sucursalId,
                        "pedidoId" to cmd.pedidoId.orEmpty(),
                        "numeroFactura" to items.numFacturaFinal,
                        "montoFactura" to (if (cmd.montoFactura > 0) cmd.montoFactura else CalculoFinancieroFactura.redondear2(items.totalCostoCalculado)),
                        "huella" to cmd.huella,
                        "usuarioEmail" to cmd.usuarioEmail,
                        "usuarioNombre" to (cmd.usuarioNombre.ifBlank { SessionManager.nombreUsuario }),
                        "creadoEl" to FieldValue.serverTimestamp(),
                        "fechaMs" to ahoraMs,
                        "fechaLegible" to fechaLegible
                    )
                    tx.set(opRef, journalData)
                }
                IngresoResultado(
                    fueNuevo = true,
                    numeroComprobanteFinal = items.numFacturaFinal
                )
            }.await()
            Result.success(resIngreso)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error ingresando mercaderÃ­a pedidoId=$pedidoId factura=$numeroFactura: ${e.message}", e)
            Result.failure(e)
        }
    }

}
