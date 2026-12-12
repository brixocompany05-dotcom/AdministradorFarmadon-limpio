package com.app.administradorfarmadon.facturacion.documentos.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FacturacionDocumentosRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val ventasRepo: VentasRepository = VentasRepository()
) {
    companion object {
        private const val TAG = "FacturacionDocsRepo"
    }

    data class MetricasFiscales(
        val totalDocumentos: Int = 0,
        val totalAceptados: Int = 0,
        val totalPendientes: Int = 0,
        val totalEnviados: Int = 0,
        val totalRequierenAtencion: Int = 0,
        val totalAnulados: Int = 0,
        val montoTotalFacturado: Double = 0.0,
        val baseGravadaTotal: Double = 0.0,
        val igvTotal: Double = 0.0,
        val totalBoletas: Int = 0,
        val totalFacturas: Int = 0,
        val totalNotasCredito: Int = 0,
        val totalBajas: Int = 0
    )

    /**
     * Calcula las métricas fiscales exclusivamente para la sede activa ([sucursalId]),
     * usando una única consulta filtrada por `sucursalId` (índice simple automático, R1)
     * para garantizar aislamiento estricto entre sedes y verdad exacta sin índices compuestos.
     */
    suspend fun obtenerMetricasFiscales(
        farmaciaId: String,
        sucursalId: String = "principal"
    ): MetricasFiscales {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return MetricasFiscales()
        return try {
            val query = FarmadonPaths.facturacionDocumentos(db, farmaciaId)
                .whereEqualTo("sucursalId", sucursalId)

            val snap = try {
                query.get(com.google.firebase.firestore.Source.SERVER).await()
            } catch (_: Exception) {
                query.get().await()
            }

            val docs = snap.documents.mapNotNull { parseDocumento(it.id, it.data) }
                .filter { it.sucursalId == sucursalId }

            if (docs.isEmpty()) return MetricasFiscales()

            var totalAceptados = 0
            var totalPendientes = 0
            var totalEnviados = 0
            var totalRechazados = 0
            var totalAnulados = 0
            var totalBoletas = 0
            var totalFacturas = 0
            var totalNotasCredito = 0
            var totalBajas = 0
            var montoFacturado = 0.0

            docs.forEach { d ->
                when {
                    d.reemplazadoPorDocId.isNotBlank() -> { /* Historial reemplazado: no cuenta como pendiente ni atención */ }
                    d.numeroQuemado || d.estadoEnvio == FacturacionDocumento.ESTADO_RECHAZADO -> totalRechazados++
                    d.estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO -> totalAceptados++
                    d.estadoEnvio == FacturacionDocumento.ESTADO_PENDIENTE -> totalPendientes++
                    d.estadoEnvio == FacturacionDocumento.ESTADO_ENVIADO -> totalEnviados++
                    d.estadoEnvio == FacturacionDocumento.ESTADO_ANULADO -> totalAnulados++
                }
                when (d.tipo.uppercase()) {
                    "BOLETA" -> totalBoletas++
                    "FACTURA" -> totalFacturas++
                    "NOTA_CREDITO" -> totalNotasCredito++
                    "COMUNICACION_BAJA" -> totalBajas++
                }
                if (d.estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO &&
                    !d.tipo.equals("NOTA_CREDITO", ignoreCase = true) &&
                    !d.tipo.equals("COMUNICACION_BAJA", ignoreCase = true)
                ) {
                    montoFacturado += d.total
                }
            }

            val montoRedondeado = kotlin.math.round(montoFacturado * 100.0) / 100.0
            val tasaRaw = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.impuestoTasa.takeIf { it >= 0 } ?: 18.0
            val tasaDoc = if (tasaRaw > 0.0 && tasaRaw < 1.0) kotlin.math.round(tasaRaw * 10000.0) / 100.0 else tasaRaw
            val baseGravada = kotlin.math.round((montoRedondeado / (1.0 + tasaDoc / 100.0)) * 100.0) / 100.0
            val igv = kotlin.math.round((montoRedondeado - baseGravada) * 100.0) / 100.0

            MetricasFiscales(
                totalDocumentos = docs.size,
                totalAceptados = totalAceptados,
                totalPendientes = totalPendientes,
                totalEnviados = totalEnviados,
                totalRequierenAtencion = totalRechazados,
                totalAnulados = totalAnulados,
                montoTotalFacturado = montoRedondeado,
                baseGravadaTotal = baseGravada,
                igvTotal = igv,
                totalBoletas = totalBoletas,
                totalFacturas = totalFacturas,
                totalNotasCredito = totalNotasCredito,
                totalBajas = totalBajas
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error calculando métricas fiscales para sede $sucursalId: ${e.message}", e)
            MetricasFiscales()
        }
    }

    /**
     * Escucha viva paginada de los documentos fiscales aislada estrictamente por [sucursalId] (R1, R8).
     * Ordena en memoria por `fechaMs` descendente para evitar requerir índices compuestos en Firestore.
     */
    fun observarDocumentos(
        farmaciaId: String,
        sucursalId: String = "principal",
        limite: Long = 50
    ): Flow<List<FacturacionDocumento>> = callbackFlow {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val ref = FarmadonPaths.facturacionDocumentos(db, farmaciaId)
            .whereEqualTo("sucursalId", sucursalId)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando facturacion_documentos ($sucursalId): ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val documentos = snapshot.documents
                    .mapNotNull { doc -> parseDocumento(doc.id, doc.data) }
                    .filter { it.sucursalId == sucursalId }
                    .sortedByDescending { it.fechaMs }
                    .take(limite.toInt().coerceAtLeast(1))
                trySend(documentos)
            } else {
                trySend(emptyList())
            }
        }

        awaitClose { listener.remove() }
    }

    /**
     * Refresca puntualmente los comprobantes recientes de [sucursalId] desde servidor
     * (o caché local si no hay red) para sincronizar manualmente la bandeja sin duplicar envíos.
     */
    suspend fun obtenerDocumentosRecientes(
        farmaciaId: String,
        sucursalId: String = "principal",
        limite: Long = 50
    ): List<FacturacionDocumento> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return emptyList()
        return try {
            val query = FarmadonPaths.facturacionDocumentos(db, farmaciaId)
                .whereEqualTo("sucursalId", sucursalId)
            val snap = try {
                query.get(com.google.firebase.firestore.Source.SERVER).await()
            } catch (_: Exception) {
                query.get().await()
            }
            snap.documents
                .mapNotNull { parseDocumento(it.id, it.data) }
                .filter { it.sucursalId == sucursalId }
                .sortedByDescending { it.fechaMs }
                .take(limite.toInt().coerceAtLeast(1))
        } catch (e: Exception) {
            Log.e(TAG, "Error refrescando comprobantes recientes ($sucursalId): ${e.message}", e)
            emptyList()
        }
    }

    /**
     * Carga el siguiente lote de comprobantes fiscales de [sucursalId] anteriores a [ultimoDocMs].
     */
    suspend fun cargarSiguientePagina(
        farmaciaId: String,
        sucursalId: String = "principal",
        ultimoDocMs: Long,
        limite: Long = 50
    ): List<FacturacionDocumento> {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || ultimoDocMs <= 0L) return emptyList()
        return try {
            val snap = FarmadonPaths.facturacionDocumentos(db, farmaciaId)
                .whereEqualTo("sucursalId", sucursalId)
                .get()
                .await()

            snap.documents
                .mapNotNull { parseDocumento(it.id, it.data) }
                .filter { it.sucursalId == sucursalId && it.fechaMs in 1 until ultimoDocMs }
                .sortedByDescending { it.fechaMs }
                .take(limite.toInt().coerceAtLeast(1))
        } catch (e: Exception) {
            Log.e(TAG, "Error cargando siguiente página fiscal ($sucursalId): ${e.message}", e)
            emptyList()
        }
    }

    /**
     * Obtiene el detalle de una venta vinculada a un comprobante fiscal.
     */
    suspend fun obtenerVentaVinculada(farmaciaId: String, sucursalId: String, ventaId: String): Venta? {
        if (farmaciaId.isBlank() || ventaId.isBlank()) return null
        return try {
            if (sucursalId.isNotBlank()) {
                val snap = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaId).get().await()
                if (snap.exists()) {
                    return ventasRepo.parseVenta(snap.id, snap.data)
                }
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error consultando venta vinculada $ventaId: ${e.message}", e)
            null
        }
    }

    /**
     * Obtiene el detalle de una devolución vinculada a una Nota de Crédito.
     */
    suspend fun obtenerDevolucionVinculada(farmaciaId: String, sucursalId: String, devolucionId: String): DevolucionVenta? {
        if (farmaciaId.isBlank() || devolucionId.isBlank() || sucursalId.isBlank()) return null
        return try {
            val snap = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId).document(devolucionId).get().await()
            if (!snap.exists()) return null
            val data = snap.data ?: return null

            @Suppress("UNCHECKED_CAST")
            val rawItems = data["items"] as? List<Map<String, Any?>> ?: emptyList()
            val parsedItems = rawItems.map { itm ->
                ItemDevolucion(
                    productoId = itm["productoId"] as? String ?: "",
                    nombreProducto = itm["nombreProducto"] as? String ?: "",
                    presentacionNombre = itm["presentacionNombre"] as? String ?: "",
                    cantidad = (itm["cantidad"] as? Number)?.toInt() ?: 1,
                    precioUnitario = (itm["precioUnitario"] as? Number)?.toDouble() ?: 0.0,
                    monto = (itm["monto"] as? Number)?.toDouble() ?: 0.0
                )
            }

            DevolucionVenta(
                id = snap.id,
                ventaId = data["ventaId"] as? String ?: "",
                numeroVenta = data["numeroVenta"] as? String ?: "",
                tipoDocumento = data["tipoDocumento"] as? String ?: "NOTA_CREDITO",
                serie = data["serie"] as? String ?: "",
                correlativo = (data["correlativo"] as? Number)?.toLong() ?: 0L,
                numeroCompleto = data["numeroCompleto"] as? String ?: "",
                estadoFiscal = data["estadoFiscal"] as? String ?: "PENDIENTE",
                items = parsedItems,
                montoReembolso = (data["montoReembolso"] as? Number)?.toDouble() ?: 0.0,
                metodoReembolso = data["metodoReembolso"] as? String ?: "EFECTIVO",
                motivo = data["motivo"] as? String ?: "",
                usuarioId = data["usuarioId"] as? String ?: "",
                usuarioNombre = data["usuarioNombre"] as? String ?: "",
                cajaSesionId = data["cajaSesionId"] as? String ?: "",
                fechaMs = (data["fechaMs"] as? Number)?.toLong() ?: 0L
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error consultando devolucion vinculada $devolucionId: ${e.message}", e)
            null
        }
    }

    private fun parseDocumento(id: String, data: Map<String, Any?>?): FacturacionDocumento? {
        if (data == null) return null
        return try {
            FacturacionDocumento(
                id = id,
                tipo = data["tipo"] as? String ?: "BOLETA",
                serie = data["serie"] as? String ?: "",
                correlativo = (data["correlativo"] as? Number)?.toLong() ?: 0L,
                numeroCompleto = data["numeroCompleto"] as? String ?: "",
                clienteTipoDoc = data["clienteTipoDoc"] as? String ?: "NINGUNO",
                clienteNumeroDoc = data["clienteNumeroDoc"] as? String ?: "",
                clienteNombre = data["clienteNombre"] as? String ?: "Consumidor Final",
                ventaId = data["ventaId"] as? String ?: "",
                devolucionId = data["devolucionId"] as? String ?: "",
                sucursalId = data["sucursalId"] as? String ?: "",
                total = (data["total"] as? Number)?.toDouble() ?: 0.0,
                estadoEnvio = data["estadoEnvio"] as? String ?: FacturacionDocumento.ESTADO_PENDIENTE,
                fechaMs = (data["fechaMs"] as? Number)?.toLong() ?: 0L,
                motivo = data["motivo"] as? String ?: "",
                moduloOrigen = data["moduloOrigen"] as? String ?: "POS",
                documentIdProveedor = data["documentIdProveedor"] as? String ?: "",
                xmlUrl = data["xmlUrl"] as? String ?: "",
                cdrUrl = data["cdrUrl"] as? String ?: "",
                pdfUrl = data["pdfUrl"] as? String ?: "",
                numeroQuemado = data["numeroQuemado"] as? Boolean ?: false,
                ultimoError = data["ultimoError"] as? String ?: "",
                responseTimeMs = (data["responseTimeMs"] as? Number)?.toLong() ?: 0L,
                reintentos = (data["reintentos"] as? Number)?.toInt() ?: 0,
                historialIntentos = @Suppress("UNCHECKED_CAST") (data["historialIntentos"] as? List<Map<String, Any?>> ?: emptyList()),
                reemplazaADocId = data["reemplazaADocId"] as? String ?: "",
                reemplazaANumero = data["reemplazaANumero"] as? String ?: "",
                reemplazadoPorDocId = data["reemplazadoPorDocId"] as? String ?: "",
                reemplazadoPorNumero = data["reemplazadoPorNumero"] as? String ?: ""
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando FacturacionDocumento $id: ${e.message}", e)
            null
        }
    }
}
