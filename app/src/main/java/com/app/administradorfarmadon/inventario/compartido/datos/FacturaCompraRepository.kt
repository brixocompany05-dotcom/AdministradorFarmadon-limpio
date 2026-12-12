package com.app.administradorfarmadon.inventario.compartido.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.modelo.DocumentoConError
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.RespuestaPlataAnulacion
import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.logica.RepartoDevolucionPedidoHelper
import com.app.administradorfarmadon.compras.modelo.esEstadoTerminalPedido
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
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "FacturaCompraRepository"

        /**
         * Tope de facturas en vivo: la escucha trae solo las recientes,
         * ordenadas por creación en el servidor. Nunca todo el historial.
         */
        internal const val LIMITE_FACTURAS_RECIENTES = 100

        /**
         * Normaliza el tope pedido: siempre entre 1 y LIMITE_FACTURAS_RECIENTES.
         *
         * @param pedido tope pedido por quien llama.
         * @return tope seguro dentro del rango permitido.
         */
        internal fun normalizarLimiteFacturas(pedido: Int): Int =
            pedido.coerceIn(1, LIMITE_FACTURAS_RECIENTES)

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
                val totalDoc = doc.getDouble("montoTotal") ?: 0.0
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

                        // El contenido de las presentaciones se congela al recibir la
                        // factura: una nota posterior no depende de cómo esté hoy el
                        // producto ni de que alguien haya editado sus presentaciones.
                        val presentacionesRaw = itemMap["contenidoPresentaciones"] as? Map<*, *>
                        val contenidoPresentaciones = presentacionesRaw
                            ?.mapNotNull { (clave, valor) ->
                                val nombre = (clave as? String)?.trim().orEmpty()
                                val contenido = (valor as? Number)?.toDouble() ?: 0.0
                                if (nombre.isNotBlank() && contenido > 0.0) nombre to contenido else null
                            }
                            ?.toMap()
                            ?: emptyMap()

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
                            costoUnitario = finalCostoUnit,
                            factorContenido = (itemMap["factorContenido"] as? Number)?.toDouble() ?: 0.0,
                            unidadContenido = itemMap["unidadContenido"] as? String ?: "",
                            contenidoPresentaciones = contenidoPresentaciones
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
                            motivoAnulacion = abMap["motivoAnulacion"] as? String ?: "",
                            huella = abMap["huella"] as? String ?: ""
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
                            usuarioEmail = aMap["usuarioEmail"] as? String ?: "",
                            productoId = aMap["productoId"] as? String ?: "",
                            productoNombre = aMap["productoNombre"] as? String ?: "",
                            loteNumero = aMap["loteNumero"] as? String ?: "",
                            cantidad = (aMap["cantidad"] as? Number)?.toDouble() ?: 0.0,
                            cantidadTexto = aMap["cantidadTexto"] as? String ?: "",
                            lineas = (aMap["lineas"] as? List<*>)?.mapNotNull { lMap ->
                                if (lMap is Map<*, *>) {
                                    com.app.administradorfarmadon.inventario.compartido.modelo.LineaAjusteFactura(
                                        productoId = lMap["productoId"] as? String ?: "",
                                        productoNombre = lMap["productoNombre"] as? String ?: "",
                                        empaque = lMap["empaque"] as? String ?: "",
                                        loteNumero = lMap["loteNumero"] as? String ?: "",
                                        cantidad = (lMap["cantidad"] as? Number)?.toDouble() ?: 0.0,
                                        costoUnitario = (lMap["costoUnitario"] as? Number)?.toDouble() ?: 0.0,
                                        monto = (lMap["monto"] as? Number)?.toDouble() ?: 0.0,
                                        cantidadTexto = lMap["cantidadTexto"] as? String ?: "",
                                        presentacion = lMap["presentacion"] as? String ?: "",
                                        cantidadEnEmpaque = (lMap["cantidadEnEmpaque"] as? Number)?.toDouble() ?: 0.0,
                                        contenidoPresentacion = (lMap["contenidoPresentacion"] as? Number)?.toDouble() ?: 0.0,
                                        unidadContenido = lMap["unidadContenido"] as? String ?: ""
                                    )
                                } else null
                            } ?: emptyList(),
                            huella = aMap["huella"] as? String ?: ""
                        )
                    } else null
                } ?: emptyList()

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
                val revisionMap = doc.get("revision") as? Map<*, *>
                val revision = if (revisionMap == null) null
                else com.app.administradorfarmadon.inventario.compartido.modelo.RevisionConciliacion(
                    revisadoPorNombre = revisionMap["revisadoPorNombre"] as? String ?: "",
                    revisadoPorEmail = revisionMap["revisadoPorEmail"] as? String ?: "",
                    fechaLegible = revisionMap["fechaLegible"] as? String ?: "",
                    fechaMs = (revisionMap["fechaMs"] as? Number)?.toLong() ?: 0L
                ).takeIf { it.revisadoPorNombre.isNotBlank() || it.revisadoPorEmail.isNotBlank() }

                val factura = FacturaCompra(
                    id = id,
                    numeroFactura = num,
                    proveedorId = provId,
                    proveedorNombre = provNombre,
                    rucProveedor = ruc,
                    condicionPago = condicion,
                    fechaVencimientoPago = vencPago,
                    estadoPago = estado,
                    montoTotal = totalDoc,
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
                    revision = revision,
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

    /**
     * Escucha en vivo solo las facturas recientes, ordenadas por creación en el
     * servidor y con tope. Las fichas que no se entienden se devuelven aparte
     * en documentosConError para avisarlas en pantalla (no se esconden).
     *
     * @param onErrorEscucha aviso opcional con la causa si la escucha falla.
     * @param limite cuántas recientes traer (se normaliza al tope permitido).
     */
    fun observarFacturasRecientes(
        onErrorEscucha: ((String) -> Unit)? = null,
        limite: Int = LIMITE_FACTURAS_RECIENTES
    ): Flow<ResultadoObservacionFacturas> = callbackFlow {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) {
            close(IllegalStateException("No hay una farmacia activa para cargar facturas."))
            return@callbackFlow
        }

        val ref = FarmadonPaths.comprasFacturas(db, clienteId, SessionManager.sucursalIdEfectiva)
        val consulta = ref.orderBy("creadoEl", Query.Direction.DESCENDING).limit(normalizarLimiteFacturas(limite).toLong())

        val listener = consulta.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando facturas: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                cerrarPorErrorEscucha(error)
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

    /**
     * Búsqueda puntual por N° de comprobante EXACTO, de a poco.
     *
     * La pestaña Facturas trae solo lo reciente del mes; cuando la persona escribe
     * un número que no está cargado, se consulta al servidor por ese número exacto
     * y con tope (nunca se descarga historial ni se hacen barridos). Si el formato
     * guardado usa separadores, se prueban esas variantes del mismo número.
     *
     * @param numero Lo que escribió la persona (se normaliza).
     * @param limite Tope de resultados devueltos (1..10).
     */
    suspend fun buscarPorNumeroExacto(numero: String, limite: Int = 5): Result<List<FacturaCompra>> {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una farmacia activa para buscar facturas."))
        }
        val limpio = numero.trim().uppercase()
        if (limpio.isBlank()) return Result.success(emptyList())
        val tope = limite.coerceIn(1, 10)
        val ref = FarmadonPaths.comprasFacturas(db, clienteId, SessionManager.sucursalIdEfectiva)
        val candidatos = listOf(
            limpio,
            limpio.replace("/", "-").replace(" ", "_"),
            limpio.replace("-", "").replace("_", "").replace(" ", "")
        ).distinct()
        return try {
            val encontradas = LinkedHashMap<String, FacturaCompra>()
            for (candidato in candidatos) {
                if (encontradas.size >= tope) break
                val snap = ref.whereEqualTo("numeroFactura", candidato).limit(tope.toLong()).get().await()
                snap.documents.forEach { doc ->
                    mapear(doc)?.let { factura ->
                        if (!encontradas.containsKey(factura.id)) encontradas[factura.id] = factura
                    }
                }
            }
            Result.success(encontradas.values.take(tope).toList())
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "Error buscando factura por número exacto: ${e.message}", e)
            Result.failure(e)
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
                cerrarPorErrorEscucha(error)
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



    /**
     * Nota de crédito: reduce el total del PAPEL con documento real del proveedor (R3/R12).
     * El papel original se conserva (totalPapel); la deuda viva baja y se recalcula el estado.
     * Historial append-only, con idempotencia para que un reintento de red no duplique el ajuste.
     */
    @Deprecated("Usa la puerta canónica AplicarNotaCreditoFactura (R5.1).", level = DeprecationLevel.ERROR)
    internal suspend fun registrarNotaCredito(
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
    ): ResultadoOperacionFinanciera {
        throw UnsupportedOperationException("Usa la puerta canónica AplicarNotaCreditoFactura (R5.1).")
    }

    @Deprecated(
        message = "Usar AplicarProrrogaVencimiento como única puerta canónica (R5.1).",
        level = DeprecationLevel.ERROR
    )
    internal suspend fun prorrogarVencimiento(
        facturaId: String,
        nuevaFechaVencimiento: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<Unit> {
        throw UnsupportedOperationException("Usar AplicarProrrogaVencimiento como única puerta canónica (R5.1).")
    }
}
