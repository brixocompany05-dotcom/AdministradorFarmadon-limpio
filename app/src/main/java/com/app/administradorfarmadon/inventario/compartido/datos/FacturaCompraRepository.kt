package com.app.administradorfarmadon.inventario.compartido.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.modelo.DocumentoConError
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.RespuestaPlataAnulacion
import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale

data class ResultadoObservacionFacturas(
    val facturasOk: List<FacturaCompra>,
    val documentosConError: List<DocumentoConError>
)

sealed interface ResultadoMapeoFactura {
    data class Exito(val factura: FacturaCompra) : ResultadoMapeoFactura
    data class Error(val docError: DocumentoConError) : ResultadoMapeoFactura
}

/**
 * Repositorio Oficial de Facturas de Compra (Cuentas por Pagar Multi-Tenant).
 * Colección: farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sucursalId}/compras_facturas
 */
class FacturaCompraRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    companion object {
        private const val TAG = "FacturaCompraRepository"

        fun mapearDetallado(doc: com.google.firebase.firestore.DocumentSnapshot): ResultadoMapeoFactura {
            return try {
                val id = doc.id
                val num = doc.getString("numeroFactura") ?: id
                val provId = doc.getString("proveedorId") ?: ""
                val provNombre = doc.getString("proveedorNombre") ?: ""
                val ruc = doc.getString("rucProveedor") ?: ""
                val condicion = doc.getString("condicionPago") ?: "Contado"
                val vencPago = doc.getString("fechaVencimientoPago") ?: ""
                val estado = doc.getString("estadoPago") ?: "PENDIENTE"
                val totalDoc = doc.getDouble("montoTotal")
                    ?: doc.getDouble("total")
                    ?: doc.getDouble("monto")
                    ?: doc.getDouble("montoFactura")
                    ?: 0.0
                val montoAcumulado = doc.getDouble("montoAcumulado") ?: 0.0
                val usuario = doc.getString("usuarioRegistroEmail") ?: ""
                val notas = doc.getString("notas") ?: ""

                val creadoTimestamp = doc.getTimestamp("creadoEl")
                val fechaRegistroStr = if (creadoTimestamp != null) {
                    val sdf = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
                    sdf.format(creadoTimestamp.toDate())
                } else {
                    (doc.get("fechaEmision") as? String) ?: (doc.get("fecha") as? String) ?: ""
                }

                val itemsRaw = doc.get("items") as? List<*>
                val itemsList = itemsRaw?.mapNotNull { itemMap ->
                    if (itemMap is Map<*, *>) {
                        val pNombre = (itemMap["productoNombre"] as? String)
                            ?: (itemMap["nombre"] as? String)
                            ?: (itemMap["descripcion"] as? String)
                            ?: "Producto"
                        val cantComp = (itemMap["cantidadComprada"] as? Number)?.toDouble()
                            ?: (itemMap["cantidad"] as? Number)?.toDouble()
                            ?: (itemMap["unidades"] as? Number)?.toDouble()
                            ?: 0.0
                        val cantTot = (itemMap["cantidadTotal"] as? Number)?.toDouble() ?: cantComp
                        val cTot = (itemMap["costoTotal"] as? Number)?.toDouble()
                            ?: (itemMap["subtotal"] as? Number)?.toDouble()
                            ?: (itemMap["monto"] as? Number)?.toDouble()
                            ?: (itemMap["total"] as? Number)?.toDouble()
                            ?: 0.0
                        val cUnit = (itemMap["costoUnitario"] as? Number)?.toDouble()
                            ?: (itemMap["precioUnitario"] as? Number)?.toDouble()
                            ?: (itemMap["precioCompra"] as? Number)?.toDouble()
                            ?: (itemMap["costo"] as? Number)?.toDouble()
                            ?: 0.0

                        val finalCostoUnit = if (cUnit > 0) cUnit else if (cantComp > 0 && cTot > 0) cTot / cantComp else 0.0
                        val finalCostoTot = if (cTot > 0) cTot else if (cUnit > 0 && cantComp > 0) cUnit * cantComp else 0.0

                        ItemFacturaCompra(
                            productoId = itemMap["productoId"] as? String ?: (itemMap["id"] as? String ?: ""),
                            productoNombre = pNombre,
                            empaque = itemMap["empaque"] as? String ?: (itemMap["presentacion"] as? String ?: ""),
                            loteNumero = itemMap["loteNumero"] as? String ?: (itemMap["lote"] as? String ?: ""),
                            vencimiento = itemMap["vencimiento"] as? String ?: (itemMap["fechaVencimiento"] as? String ?: ""),
                            cantidadTotal = cantTot,
                            cantidadComprada = cantComp,
                            bonificacionGratis = (itemMap["bonificacionGratis"] as? Number)?.toDouble() ?: 0.0,
                            costoTotal = finalCostoTot,
                            costoUnitario = finalCostoUnit
                        )
                    } else null
                } ?: emptyList()

                val montoPagado = doc.getDouble("montoPagado") ?: 0.0

                val abonosRaw = doc.get("abonos") as? List<*>
                val abonosList = abonosRaw?.mapNotNull { abMap ->
                    if (abMap is Map<*, *>) {
                        @Suppress("UNCHECKED_CAST")
                        val pagosRaw = abMap["pagos"] as? List<Map<String, Any>>
                        val pagosList = pagosRaw?.mapNotNull { p ->
                            if (p is Map<*, *>) {
                                com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle(
                                    metodoPago = p["metodoPago"] as? String ?: "",
                                    monto = (p["monto"] as? Number)?.toDouble() ?: 0.0,
                                    numeroOperacion = p["numeroOperacion"] as? String ?: ""
                                )
                            } else null
                        } ?: emptyList()
                        val metodoLegacy = abMap["metodoPago"] as? String ?: ""
                        val opLegacy = abMap["numeroOperacion"] as? String ?: ""
                        com.app.administradorfarmadon.inventario.compartido.modelo.AbonoFactura(
                            id = abMap["id"] as? String ?: "",
                            fechaLegible = abMap["fechaLegible"] as? String ?: "",
                            fechaMs = (abMap["fechaMs"] as? Number)?.toLong() ?: 0L,
                            monto = (abMap["monto"] as? Number)?.toDouble() ?: 0.0,
                            metodoPago = metodoLegacy,
                            numeroOperacion = opLegacy,
                            pagos = if (pagosList.isNotEmpty()) pagosList
                                    else if (metodoLegacy.isNotBlank()) listOf(
                                        com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle(
                                            metodoPago = metodoLegacy,
                                            monto = (abMap["monto"] as? Number)?.toDouble() ?: 0.0,
                                            numeroOperacion = opLegacy
                                        )
                                    ) else emptyList(),
                            usuarioNombre = abMap["usuarioNombre"] as? String ?: "",
                            usuarioEmail = abMap["usuarioEmail"] as? String ?: "",
                            notas = abMap["notas"] as? String ?: "",
                            anulado = abMap["anulado"] == true,
                            anuladoPorNombre = abMap["anuladoPorNombre"] as? String ?: "",
                            anuladoPorEmail = abMap["anuladoPorEmail"] as? String ?: "",
                            anuladoElLegible = abMap["anuladoElLegible"] as? String ?: "",
                            motivoAnulacion = abMap["motivoAnulacion"] as? String ?: ""
                        )
                    } else null
                } ?: emptyList()

                val ajustesRaw = doc.get("ajustesFactura") as? List<*>
                val ajustesList = ajustesRaw?.mapNotNull { aMap ->
                    if (aMap is Map<*, *>) {
                        AjusteFactura(
                            id = aMap["id"] as? String ?: "",
                            tipo = aMap["tipo"] as? String ?: "NOTA_CREDITO",
                            numeroDocumento = aMap["numeroDocumento"] as? String ?: "",
                            monto = (aMap["monto"] as? Number)?.toDouble() ?: 0.0,
                            motivo = aMap["motivo"] as? String ?: "",
                            fechaLegible = aMap["fechaLegible"] as? String ?: "",
                            fechaMs = (aMap["fechaMs"] as? Number)?.toLong() ?: 0L,
                            usuarioNombre = aMap["usuarioNombre"] as? String ?: "",
                            usuarioEmail = aMap["usuarioEmail"] as? String ?: ""
                        )
                    } else null
                } ?: emptyList()

                val totalFinal = when {
                    totalDoc > 0.0 -> totalDoc
                    montoAcumulado > 0.0 -> montoAcumulado
                    else -> itemsList.sumOf { it.costoTotal }
                }

                val motivoAnulacion = doc.getString("motivoAnulacion") ?: ""
                val anuladoPorEmail = doc.getString("anuladoPorEmail") ?: ""
                val anuladoPorNombre = doc.getString("anuladoPorNombre") ?: ""
                val anuladoElLegible = doc.getTimestamp("anuladoEl")?.let { ts ->
                    val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
                    sdf.format(ts.toDate())
                } ?: ""
                val anulacionPlataMap = doc.get("anulacionPlata") as? Map<*, *>
                val anulacionPlata = if (anulacionPlataMap != null) RespuestaPlataAnulacion(
                    decision = anulacionPlataMap["decision"] as? String ?: "",
                    monto = (anulacionPlataMap["monto"] as? Number)?.toDouble() ?: 0.0,
                    metodoDevolucion = anulacionPlataMap["metodoDevolucion"] as? String ?: "",
                    referenciaDevolucion = anulacionPlataMap["referenciaDevolucion"] as? String ?: "",
                    fechaLegible = anulacionPlataMap["fechaLegible"] as? String ?: "",
                    fechaMs = (anulacionPlataMap["fechaMs"] as? Number)?.toLong() ?: 0L,
                    usuarioNombre = anulacionPlataMap["usuarioNombre"] as? String ?: "",
                    usuarioEmail = anulacionPlataMap["usuarioEmail"] as? String ?: ""
                ) else null

                val tipoDoc = doc.getString("tipoDoc") ?: "FACTURA"
                val serie = doc.getString("serie") ?: (if (num.contains("-")) num.substringBefore("-") else "")
                val correlativo = doc.getString("correlativo") ?: (if (num.contains("-")) num.substringAfter("-") else num)
                val fEmision = (doc.get("fechaEmision") as? String) ?: (doc.get("fecha") as? String) ?: ""
                val mBase = doc.getDouble("montoBase") ?: 0.0
                val mIgv = doc.getDouble("montoIgv") ?: 0.0

                val sucursalId = doc.getString("sucursalId") ?: doc.reference.parent.parent?.id ?: ""
                val farmaciaId = doc.getString("farmaciaId") ?: doc.reference.parent.parent?.parent?.parent?.id ?: ""
                val pedidoId = doc.getString("pedidoId") ?: ""
                val pedidoNumeroOrden = doc.getString("pedidoNumeroOrden") ?: ""

                val factura = FacturaCompra(
                    id = id,
                    numeroFactura = num,
                    proveedorId = provId,
                    proveedorNombre = provNombre,
                    rucProveedor = ruc,
                    condicionPago = condicion,
                    fechaVencimientoPago = vencPago,
                    estadoPago = estado,
                    montoTotal = totalFinal,
                    montoAcumulado = montoAcumulado,
                    montoPagado = montoPagado,
                    abonos = abonosList,
                    items = itemsList,
                    usuarioRegistroEmail = usuario,
                    notas = notas,
                    fechaRegistro = fechaRegistroStr,
                    tipoDoc = tipoDoc,
                    serie = serie,
                    correlativo = correlativo,
                    montoBase = mBase,
                    montoIgv = mIgv,
                    fechaEmision = fEmision,
                    ajustesFactura = ajustesList,
                    motivoAnulacion = motivoAnulacion,
                    anuladoPorEmail = anuladoPorEmail,
                    anuladoPorNombre = anuladoPorNombre,
                    anuladoElLegible = anuladoElLegible,
                    anulacionPlata = anulacionPlata,
                    sucursalId = sucursalId,
                    farmaciaId = farmaciaId,
                    pedidoId = pedidoId,
                    pedidoNumeroOrden = pedidoNumeroOrden,
                    creadoElTimestamp = creadoTimestamp
                )
                ResultadoMapeoFactura.Exito(factura)
            } catch (e: Exception) {
                val motivo = e.message ?: "Error al interpretar datos de la factura"
                Log.e(TAG, "Error mapeando factura ${doc.id}: $motivo", e)
                val fecha = try {
                    doc.getTimestamp("creadoEl")?.toDate()?.let {
                        val sdf = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
                        sdf.format(it)
                    } ?: (doc.get("fechaEmision") as? String) ?: (doc.get("fecha") as? String) ?: ""
                } catch (_: Exception) { "" }
                ResultadoMapeoFactura.Error(
                    DocumentoConError(
                        id = doc.id,
                        motivo = motivo,
                        fecha = fecha
                    )
                )
            }
        }

        fun mapear(doc: com.google.firebase.firestore.DocumentSnapshot): FacturaCompra? {
            return when (val res = mapearDetallado(doc)) {
                is ResultadoMapeoFactura.Exito -> res.factura
                is ResultadoMapeoFactura.Error -> null
            }
        }

        fun parsearFechaSegura(fecha: String): Long {
            val limpia = fecha.trim()
            if (limpia.isBlank()) return 0L
            val patron = if (limpia.length > 10) "dd/MM/yyyy HH:mm" else "dd/MM/yyyy"
            return try {
                java.text.SimpleDateFormat(patron, java.util.Locale.getDefault()).parse(limpia)?.time ?: 0L
            } catch (_: Exception) {
                try {
                    java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).parse(limpia)?.time ?: 0L
                } catch (_: Exception) {
                    0L
                }
            }
        }
    }

    private fun getClienteId(): String {
        // Solo la farmacia real de la sesión es válida como contenedor (R1): jamás
        // el uid de un usuario, que no es una farmacia y mezclaría datos.
        return SessionManager.clienteIdGarantizado
    }

    fun observarFacturasRecientes(onErrorEscucha: ((String) -> Unit)? = null): Flow<ResultadoObservacionFacturas> = callbackFlow {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) {
            close(IllegalStateException("No hay una farmacia activa para cargar facturas."))
            return@callbackFlow
        }

        val ref = FarmadonPaths.comprasFacturas(db, clienteId, SessionManager.sucursalIdEfectiva)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando facturas: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                close(error)
                return@addSnapshotListener
            }

            val facturasOk = mutableListOf<FacturaCompra>()
            val documentosConError = mutableListOf<DocumentoConError>()

            snapshot?.documents?.forEach { doc ->
                when (val res = mapearDetallado(doc)) {
                    is ResultadoMapeoFactura.Exito -> facturasOk.add(res.factura)
                    is ResultadoMapeoFactura.Error -> documentosConError.add(res.docError)
                }
            }

            facturasOk.sortByDescending {
                it.creadoElTimestamp?.toDate()?.time
                    ?: parsearFechaSegura(it.fechaEmision).takeIf { ms -> ms > 0L }
                    ?: parsearFechaSegura(it.fechaRegistro)
            }

            trySend(ResultadoObservacionFacturas(facturasOk = facturasOk, documentosConError = documentosConError))
        }

        awaitClose {
            listener.remove()
        }
    }

    private fun mapearFactura(doc: com.google.firebase.firestore.DocumentSnapshot): FacturaCompra? = mapear(doc)

    /**
     * Escucha viva en tiempo real de una factura de compra específica por su ID (R8).
     * Permite que diálogos o vistas de detalle se actualicen en vivo ante abonos, ajustes o anulaciones.
     */
    fun observarFacturaPorId(
        facturaId: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Flow<FacturaCompra?> = callbackFlow {
        val clienteId = farmaciaIdParam?.takeIf { it.isNotBlank() } ?: getClienteId()
        val sucursalId = sucursalIdParam?.takeIf { it.isNotBlank() } ?: SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || facturaId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val docRef = FarmadonPaths.comprasFacturas(db, clienteId, sucursalId).document(facturaId)
        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando factura viva ($facturaId): ${error.message}", error)
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val f = mapear(snapshot)
                trySend(f)
            } else {
                trySend(null)
            }
        }

        awaitClose {
            listener.remove()
        }
    }

    suspend fun registrarAbono(
        facturaId: String,
        monto: Double,
        metodoPago: String,
        numeroOperacion: String,
        pagos: List<com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle> = emptyList(),
        usuarioNombre: String,
        usuarioEmail: String,
        notas: String,
        idempotenciaId: String = "",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<Boolean> {
        val clienteId = farmaciaIdParam?.takeIf { it.isNotBlank() } ?: getClienteId()
        val sucursalId = sucursalIdParam?.takeIf { it.isNotBlank() } ?: SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || facturaId.isBlank()) {
            return Result.failure(IllegalStateException("Sesión no válida o ID de factura ausente."))
        }
        if (monto <= 0.0) {
            return Result.failure(IllegalArgumentException("El monto a abonar debe ser mayor a 0."))
        }
        val pagosFinales = if (pagos.isNotEmpty()) pagos else listOf(
            com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle(
                metodoPago = metodoPago,
                monto = monto,
                numeroOperacion = numeroOperacion.trim().uppercase()
            )
        )
        val sumaPagos = pagosFinales.sumOf { it.monto }
        if (kotlin.math.abs(sumaPagos - monto) > 0.01) {
            return Result.failure(IllegalArgumentException("La suma de los pagos ($sumaPagos) no coincide con el monto del abono ($monto)."))
        }

        return try {
            val docRef = FarmadonPaths.comprasFacturas(db, clienteId, sucursalId).document(facturaId)
            // Hora del servidor: la fecha del abono jamás depende del reloj del celular.
            val ahoraMs = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
            val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
            val fechaLegible = sdf.format(java.util.Date(ahoraMs))

            val huellaAbono = "abono_${facturaId}_${String.format(Locale.US, "%.2f", monto)}_${pagosFinales.first().metodoPago}_${pagosFinales.first().numeroOperacion}"
            val idAbono = idempotenciaId.trim().ifBlank {
                "abn_" + Math.abs(huellaAbono.hashCode()).toString()
            }
            val nuevoAbonoMap = mapOf(
                "id" to idAbono,
                "fechaLegible" to fechaLegible,
                "fechaMs" to ahoraMs,
                "monto" to monto,
                "metodoPago" to pagosFinales.first().metodoPago,
                "numeroOperacion" to pagosFinales.first().numeroOperacion,
                "pagos" to pagosFinales.map { p ->
                    mapOf(
                        "metodoPago" to p.metodoPago,
                        "monto" to p.monto,
                        "numeroOperacion" to p.numeroOperacion
                    )
                },
                "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                "usuarioEmail" to usuarioEmail,
                "notas" to notas.trim(),
                "anulado" to false,
                "anuladoPorNombre" to "",
                "anuladoPorEmail" to "",
                "anuladoElLegible" to "",
                "motivoAnulacion" to ""
            )

            // true = abono aplicado; false = ese intento ya estaba registrado (no se sumó).
            val aplicado: Boolean = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("La factura no existe.")

                val fact = mapearFactura(snap) ?: throw IllegalStateException("No se pudo leer la factura.")
                if (fact.esAnulada) throw IllegalStateException("No se puede registrar el abono: esta factura fue anulada en otra sesión.")

                // Si la respuesta de Firebase se perdió, el mismo intento puede volver a
                // llegar. El abono ya escrito NO se suma otra vez: se avisa como duplicado.
                if (fact.abonos.any { it.id == idAbono }) {
                    return@runTransaction false
                }

                val saldoActual = fact.saldoPendienteReal

                val moneda = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
                if (monto > (saldoActual + 0.01)) {
                    throw IllegalArgumentException("El abono de $moneda $monto supera el saldo pendiente de $moneda ${String.format(java.util.Locale.US, "%.2f", saldoActual)}.")
                }

                val nuevoMontoPagado = fact.totalAbonadoReal + monto
                val saldoRestante = (fact.totalEfectivo - nuevoMontoPagado).coerceAtLeast(0.0)
                val nuevoEstado = if (saldoRestante <= 0.01) "PAGADA" else "ABONADO_PARCIAL"

                tx.update(
                    docRef,
                    mapOf(
                        "montoPagado" to nuevoMontoPagado,
                        "abonos" to com.google.firebase.firestore.FieldValue.arrayUnion(nuevoAbonoMap),
                        "estadoPago" to nuevoEstado,
                        "actualizadoEl" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                )
                true
            }.await()

            Result.success(aplicado)
        } catch (e: Exception) {
            Log.e(TAG, "Error registrando abono en factura $facturaId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Nota de crédito: reduce el total del PAPEL con documento real del proveedor (R3/R12).
     * El papel original se conserva (totalPapel); la deuda viva baja y se recalcula el estado.
     * Historial append-only, con idempotencia para que un reintento de red no duplique el ajuste.
     */
    suspend fun registrarNotaCredito(
        facturaId: String,
        numeroDocumento: String,
        monto: Double,
        motivo: String,
        usuarioNombre: String,
        usuarioEmail: String,
        idempotenciaId: String = "",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        // Puente stock (opcional): si la mercadería SE VA (devolución/daño), sale del lote
        // en la MISMA transacción que baja la deuda. Vacío = solo dinero (precio, faltante).
        salidaProductoId: String = "",
        salidaProductoNombre: String = "",
        salidaLote: String = "",
        salidaCantidad: Double = 0.0
    ): Result<Boolean> {
        val clienteId = farmaciaIdParam?.takeIf { it.isNotBlank() } ?: getClienteId()
        if (clienteId.isBlank() || facturaId.isBlank()) {
            return Result.failure(IllegalStateException("Sesión no válida o ID de factura ausente."))
        }
        val sucursalId = sucursalIdParam?.takeIf { it.isNotBlank() } ?: SessionManager.sucursalIdEfectiva
        val numDoc = numeroDocumento.trim().uppercase()
        if (numDoc.isBlank()) {
            return Result.failure(IllegalArgumentException("El número de la nota de crédito es obligatorio."))
        }
        if (monto <= 0.0) {
            return Result.failure(IllegalArgumentException("El monto de la nota de crédito debe ser mayor a 0."))
        }
        if (motivo.trim().length < 5) {
            return Result.failure(IllegalArgumentException("El motivo debe tener al menos 5 caracteres."))
        }
        // Puente stock: si se pide salida, los tres datos son obligatorios desde ya.
        val pideSalida = salidaCantidad > 0.0
        val loteSalidaLimpio = salidaLote.trim().uppercase()
        if (pideSalida && (salidaProductoId.isBlank() || loteSalidaLimpio.isBlank())) {
            return Result.failure(IllegalArgumentException("Para sacar mercadería elige el producto y su lote."))
        }

        return try {
            val docRef = FarmadonPaths.comprasFacturas(db, clienteId, sucursalId).document(facturaId)
            val ahoraMs = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
            val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
            val fechaLegible = sdf.format(java.util.Date(ahoraMs))

            // La huella del reintento cubre también el puente de stock: mismo número con
            // otro lote/cantidad es OTRA nota y jamás reutiliza este id (G2).
            val huellaNota = "nota_${facturaId}_${numDoc}_${String.format(Locale.US, "%.2f", monto)}_${motivo.trim()}_${salidaProductoId.trim()}_${loteSalidaLimpio}_${salidaCantidad}"
            val idAjuste = idempotenciaId.trim().ifBlank {
                "nc_" + Math.abs(huellaNota.hashCode()).toString()
            }
            val nuevoAjusteMap = mapOf(
                "id" to idAjuste,
                "tipo" to "NOTA_CREDITO",
                "numeroDocumento" to numDoc,
                "monto" to monto,
                "motivo" to motivo.trim(),
                "fechaLegible" to fechaLegible,
                "fechaMs" to ahoraMs,
                "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                "usuarioEmail" to usuarioEmail
            )

            // true = nota aplicada; false = ese intento ya estaba registrado (no se repite).
            val aplicado: Boolean = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("La factura no existe.")
                val fact = mapearFactura(snap) ?: throw IllegalStateException("No se pudo leer la factura.")
                if (fact.esAnulada) throw IllegalStateException("No se puede ajustar una factura anulada.")

                // 1) El NÚMERO manda primero (G2): mismo número con OTRO intento (otro lote,
                // otro motivo, otra terminal) es un choque real y se bloquea con la verdad —
                // jamás sale como éxito con el texto del lote nuevo.
                val ajusteMismoNumero = fact.ajustesFactura.firstOrNull {
                    it.numeroDocumento.trim().equals(numDoc, ignoreCase = true)
                }
                if (ajusteMismoNumero != null && ajusteMismoNumero.id != idAjuste) {
                    throw IllegalArgumentException("La nota de crédito $numDoc ya está registrada en esta factura.")
                }
                // 2) Reintento de red del MISMO intento: el ajuste ya escrito significa que
                // estaba todo bien; no se suma otra vez ni se mueve stock otra vez.
                if (fact.ajustesFactura.any { it.id == idAjuste }) {
                    return@runTransaction false
                }

                val totalAjustesActual = fact.totalAjustes
                val maximoAjustable = (fact.totalPapel - totalAjustesActual).coerceAtLeast(0.0)
                if (monto > maximoAjustable + 0.01) {
                    throw IllegalArgumentException(
                        "La nota de crédito de " + String.format(java.util.Locale.US, "%.2f", monto) +
                            " supera el total ajustable de " + String.format(java.util.Locale.US, "%.2f", maximoAjustable) + "."
                    )
                }

                // Puente stock (lectura aquí: reads-before-writes). Si el lote ya no tiene
                // lo pedido —se vendió entre tanto— se aborta TODO con la cifra real.
                val tiendaRefNc = FarmadonPaths.sucursal(db, clienteId, sucursalId)
                val productRefNc = if (pideSalida) tiendaRefNc.collection("inventario").document(salidaProductoId) else null
                val productSnapNc = productRefNc?.let { tx.get(it) }
                var loteKeyNc: Any? = null
                var loteDataNc: MutableMap<Any?, Any?>? = null
                var currentLotesNc: MutableMap<Any?, Any?>? = null
                var costoUnitSalida = 0.0
                if (pideSalida) {
                    if (productSnapNc == null || !productSnapNc.exists()) {
                        throw IllegalStateException("El producto '${salidaProductoNombre.ifBlank { "elegido" }}' ya no existe en inventario.")
                    }
                    @Suppress("UNCHECKED_CAST")
                    currentLotesNc = ((productSnapNc.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()) as MutableMap<Any?, Any?>
                    val resLoteNc = com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper.resolverLote(currentLotesNc, loteSalidaLimpio)
                        ?: throw IllegalArgumentException("El lote $loteSalidaLimpio ya no existe en inventario.")
                    loteKeyNc = resLoteNc.first
                    // Copia mutable fresca del lote (resolverLote ya la entrega así): se escribe
                    // de vuelta al mapa al final; mutarla sola no cambia nada.
                    val loteFrescoNc: MutableMap<String, Any> = resLoteNc.second
                    @Suppress("UNCHECKED_CAST")
                    loteDataNc = loteFrescoNc as MutableMap<Any?, Any?>
                    val dispNc = ((loteDataNc["cantidad"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
                    if (salidaCantidad > dispNc + 0.001) {
                        throw IllegalArgumentException("Solo hay $dispNc unidades disponibles en el lote $loteSalidaLimpio.")
                    }
                    // Costo de referencia desde la propia factura (línea del producto/lote).
                    costoUnitSalida = fact.items.firstOrNull { li ->
                        li.productoId == salidaProductoId &&
                            (li.loteNumero.isBlank() || li.loteNumero.trim().equals(loteSalidaLimpio, ignoreCase = true))
                    }?.costoUnitario ?: 0.0
                }

                val nuevoTotalEfectivo = (fact.totalPapel - totalAjustesActual - monto).coerceAtLeast(0.0)
                val totalAbonado = fact.totalAbonadoReal

                // La orden también baja su FACTURADO: si no, el pedido muestra deuda vieja
                // mientras el papel ya vale menos (monto falso en historial). Lectura aquí
                // (antes de escribir: Firestore exige reads-before-writes).
                val pedidoIdNc = fact.pedidoId.trim()
                val pedidoRefNc = if (pedidoIdNc.isNotBlank()) {
                    FarmadonPaths.pedidosCompra(db, clienteId, sucursalId).document(pedidoIdNc)
                } else null
                val pedidoSnapNc = pedidoRefNc?.let { tx.get(it) }

                // ══ CERO PLATA QUE SE EVAPORA (R3) ══
                // Si ya pagamos MÁS de lo que la factura vale tras la nota de crédito,
                // la diferencia es plata que el proveedor nos debe: nace como saldo a
                // favor del proveedor en la MISMA transacción, jamás se aplana a cero.
                val excesoPagado = (totalAbonado - nuevoTotalEfectivo).coerceAtLeast(0.0)
                var provRefNc: com.google.firebase.firestore.DocumentReference? = null
                var provSnapNc: com.google.firebase.firestore.DocumentSnapshot? = null
                if (excesoPagado > 0.01) {
                    val proveedorIdNc = fact.proveedorId
                    if (proveedorIdNc.isBlank()) {
                        throw IllegalStateException(
                            "La nota de crédito deja plata pagada de más y esta factura no tiene proveedor vinculado; " +
                            "esa plata quedaría sin dueño. Vincula el proveedor en la ficha de la factura y reintenta."
                        )
                    }
                    provRefNc = FarmadonPaths.sucursal(db, clienteId, sucursalId).collection("proveedores").document(proveedorIdNc)
                    provSnapNc = tx.get(provRefNc!!)
                }

                val ajustesActualizados = fact.ajustesFactura.map { a ->
                    mapOf(
                        "id" to a.id,
                        "tipo" to a.tipo,
                        "numeroDocumento" to a.numeroDocumento,
                        "monto" to a.monto,
                        "motivo" to a.motivo,
                        "fechaLegible" to a.fechaLegible,
                        "fechaMs" to a.fechaMs,
                        "usuarioNombre" to a.usuarioNombre,
                        "usuarioEmail" to a.usuarioEmail
                    )
                }.toMutableList()
                ajustesActualizados.add(nuevoAjusteMap)

                val saldoRestante = (nuevoTotalEfectivo - totalAbonado).coerceAtLeast(0.0)
                val nuevoEstado = when {
                    saldoRestante <= 0.01 -> "PAGADA"
                    totalAbonado > 0.01 -> "ABONADO_PARCIAL"
                    else -> "PENDIENTE"
                }

                tx.update(
                    docRef,
                    mapOf(
                        "ajustesFactura" to ajustesActualizados,
                        "estadoPago" to nuevoEstado,
                        "actualizadoEl" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                )

                // Orden espejo: baja su FACTURADO en lo mismo y lo firma. Si la orden ya no
                // existe, no se frena la nota (la verdad del dinero vive en la factura).
                if (pedidoRefNc != null && pedidoSnapNc != null && pedidoSnapNc.exists()) {
                    val montoPrevioNc = pedidoSnapNc.getDouble("montoFacturadoReal") ?: 0.0
                    @Suppress("UNCHECKED_CAST")
                    val bitacoraNc = (pedidoSnapNc.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                    val firmaNc = usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } }
                    tx.update(
                        pedidoRefNc,
                        mapOf(
                            "montoFacturadoReal" to Math.round((montoPrevioNc - monto).coerceAtLeast(0.0) * 100.0) / 100.0,
                            "bitacora" to bitacoraNc + mapOf(
                                "tipo" to "EDICION",
                                "usuario" to firmaNc,
                                "fecha" to fechaLegible,
                                "fechaMs" to ahoraMs,
                                "detalle" to "Nota de crédito $numDoc: FACTURADO baja ${SessionManager.monedaSimbolo.ifBlank { "S/" }} " +
                                    String.format(java.util.Locale.US, "%.2f", monto) + "."
                            ),
                            "actualizadoEl" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                        )
                    )
                }

                if (provRefNc != null && provSnapNc != null) {
                    val entradaSaldo = mapOf(
                        "id" to idAjuste,
                        "tipo" to "SALDO_A_FAVOR_NOTA_CREDITO",
                        "monto" to excesoPagado,
                        "facturaId" to facturaId,
                        "facturaNumero" to fact.numeroFactura,
                        "motivo" to "Exceso pagado sobre la factura ${fact.numeroFactura} tras la nota de crédito $numDoc",
                        "fechaLegible" to fechaLegible,
                        "fechaMs" to ahoraMs,
                        "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                        "usuarioEmail" to usuarioEmail
                    )
                    if (provSnapNc.exists()) {
                        val saldoActual = provSnapNc.getDouble("saldoAFavor") ?: 0.0
                        @Suppress("UNCHECKED_CAST")
                        val historial = (provSnapNc.get("historialSaldoAFavor") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                        historial.add(entradaSaldo)
                        tx.update(
                            provRefNc,
                            mapOf(
                                "saldoAFavor" to saldoActual + excesoPagado,
                                "historialSaldoAFavor" to historial,
                                "actualizadoEl" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        val moneda = SessionManager.monedaSimbolo.ifBlank { "S/" }
                        throw IllegalStateException(
                            "El proveedor '${fact.proveedorNombre.ifBlank { "de esta factura" }}' fue eliminado y la nota deja $moneda " +
                                String.format(java.util.Locale.US, "%.2f", excesoPagado) +
                                " pagados de más sin dónde guardarse. Crea de nuevo la ficha del proveedor y reintenta: nada se guardó."
                        )
                    }
                }

                // Puente stock: la mercadería SE VA del lote + kardex, en la misma transacción
                // que baja la deuda. Si esto falla, la nota tampoco se escribe (cero mitades).
                if (pideSalida && productRefNc != null && currentLotesNc != null && loteDataNc != null && loteKeyNc != null) {
                    val dispSalida = ((loteDataNc["cantidad"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
                    val bloqSalida = ((loteDataNc["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
                    val nuevaCantSalida = (dispSalida - salidaCantidad).coerceAtLeast(0.0)
                    if (nuevaCantSalida < 0.001 && bloqSalida < 0.001) {
                        currentLotesNc.remove(loteKeyNc)
                    } else {
                        loteDataNc["cantidad"] = nuevaCantSalida
                        currentLotesNc[loteKeyNc] = loteDataNc
                    }
                    val stockDispNc = currentLotesNc.values.sumOf { (it as? Map<*, *>)?.let { m -> (m["cantidad"] as? Number)?.toDouble() ?: 0.0 } ?: 0.0 }
                    val stockTotNc = currentLotesNc.values.sumOf {
                        val d = it as? Map<*, *>
                        ((d?.get("cantidad") as? Number)?.toDouble() ?: 0.0) + ((d?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0)
                    }
                    val updatesProdNc = mutableMapOf<String, Any>(
                        "lotes" to currentLotesNc,
                        "stock" to stockDispNc,
                        "stockTotal" to stockTotNc,
                        "vencimientoMasCercano" to com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper.vencimientoMasCercano(currentLotesNc),
                        "actualizadoEl" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                    ActividadProductoHelper.aplicarMarcaActividad(updatesProdNc)
                    if (nuevaCantSalida < 0.001 && productSnapNc != null) {
                        val princNc = productSnapNc.getString("lotePrioritarioId") ?: ""
                        if (princNc.isNotBlank() &&
                            (princNc.equals(com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper.llaveLote(loteSalidaLimpio), true) || princNc.equals(loteSalidaLimpio, true))
                        ) {
                            updatesProdNc["lotePrioritarioId"] = ""
                            updatesProdNc["lotePrioritarioPor"] = ""
                            updatesProdNc["lotePrioritarioPorRol"] = ""
                        }
                    }
                    val empaqueNc = (loteDataNc["empaque"] as? String ?: productSnapNc?.getString("empaque") ?: "").trim()
                    tx.update(productRefNc, updatesProdNc)
                    tx.set(
                        tiendaRefNc.collection("movimientos").document("salida_$idAjuste"),
                        mapOf(
                            "id" to "salida_$idAjuste",
                            "tipo" to "SALIDA_DEVOLUCION_PROVEEDOR",
                            "productoId" to salidaProductoId,
                            "productoNombre" to salidaProductoNombre.ifBlank { fact.items.firstOrNull { it.productoId == salidaProductoId }?.productoNombre ?: "" },
                            "empaque" to empaqueNc,
                            "empaqueComercial" to empaqueNc,
                            "cantidad" to -salidaCantidad,
                            "cantidadTotal" to -salidaCantidad,
                            "cantidadComercial" to -salidaCantidad,
                            "costoTotal" to salidaCantidad * costoUnitSalida,
                            "costoUnitario" to costoUnitSalida,
                            "loteNumero" to loteSalidaLimpio,
                            "vencimiento" to (loteDataNc["vencimiento"] as? String ?: ""),
                            "referenciaNumero" to numDoc,
                            "usuarioEmail" to usuarioEmail,
                            "usuarioNombre" to usuarioNombre.ifBlank { SessionManager.nombreUsuario },
                            "pedidoId" to fact.pedidoId,
                            "origen" to "NOTA_CREDITO_DEVOLUCION",
                            "facturaNumero" to fact.numeroFactura,
                            "motivo" to "Devolución con NC $numDoc (${motivo.trim()})",
                            "notas" to "Devolución con NC $numDoc: ${motivo.trim()}",
                            "fecha" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                            "fechaMs" to ahoraMs
                        )
                    )
                }
                true
            }.await()

            Result.success(aplicado)
        } catch (e: Exception) {
            Log.e(TAG, "Error registrando nota de crédito en factura $facturaId: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun prorrogarVencimiento(
        facturaId: String,
        nuevaFechaVencimiento: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<Unit> {
        val clienteId = farmaciaIdParam?.takeIf { it.isNotBlank() } ?: getClienteId()
        val sucursalId = sucursalIdParam?.takeIf { it.isNotBlank() } ?: SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || facturaId.isBlank()) {
            return Result.failure(IllegalStateException("Parámetros no válidos para prorrogar."))
        }
        val fechaLimpia = nuevaFechaVencimiento.trim()
        if (fechaLimpia.isBlank()) return Result.failure(IllegalStateException("Elige la nueva fecha de pago antes de guardar."))
        if (!fechaLimpia.matches(Regex("\\d{2}/\\d{2}/\\d{4}"))) return Result.failure(IllegalStateException("Fecha no válida. Usa día/mes/año."))

        return try {
            val docRef = FarmadonPaths.comprasFacturas(db, clienteId, sucursalId).document(facturaId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("La factura no existe.")

                val fact = mapearFactura(snap) ?: throw IllegalStateException("No se pudo leer la factura.")
                if (fact.esAnulada) throw IllegalStateException("No se puede prorrogar: esta factura fue anulada en otra sesión.")
                // Misma vara que la pantalla: pagada o contado no tienen plazo que estirar.
                if (fact.estadoPago.equals("PAGADA", ignoreCase = true) || fact.esContado) {
                    throw IllegalStateException("Esta factura ya está pagada: no hay vencimiento que prorrogar.")
                }
                // Misma vara que la pantalla: la nueva fecha debe superar lo más
                // adelante entre el vencimiento vigente y hoy (nunca estira hacia atrás).
                val sdfVto = java.text.SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { isLenient = false }
                val nuevaFecha = try {
                    sdfVto.parse(fechaLimpia)
                } catch (e: Exception) { null }
                    ?: throw IllegalStateException("Fecha no válida. Usa día/mes/año.")
                val hoyCeroMs = java.util.Calendar.getInstance().apply {
                    timeInMillis = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
                    set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                }.timeInMillis
                // Vencimiento actual releído en la misma tx (vacío o inválido = solo hoy).
                val vencCeroMs: Long? = fact.fechaVencimientoPago.trim().takeIf { it.isNotBlank() }?.let {
                    try { sdfVto.parse(it) } catch (e: Exception) { null }
                }?.let { venc ->
                    java.util.Calendar.getInstance().apply {
                        time = venc
                        set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                        set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                    }.timeInMillis
                }
                val usaVencimiento = vencCeroMs != null && vencCeroMs >= hoyCeroMs
                val minimoMs = vencCeroMs?.takeIf { usaVencimiento } ?: hoyCeroMs
                if (nuevaFecha.time <= minimoMs) {
                    throw IllegalStateException(
                        if (usaVencimiento) {
                            "La prórroga debe ser posterior al vencimiento actual (${fact.fechaVencimientoPago})."
                        } else {
                            "La prórroga debe ser una fecha futura (después de hoy)."
                        }
                    )
                }

                tx.update(
                    docRef,
                    mapOf(
                        "fechaVencimientoPago" to fechaLimpia,
                        "actualizadoEl" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error prorrogando vencimiento: ${e.message}", e)
            Result.failure(e)
        }
    }
}
