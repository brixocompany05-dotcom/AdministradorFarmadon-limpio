package com.app.administradorfarmadon.facturacion.documentos.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.documentos.datos.FacturacionDocumentosRepository
import com.app.administradorfarmadon.facturacion.envio.datos.ReporteEnvioLote
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.util.Calendar

/**
 * Estado inmutable de la bandeja de facturación electrónica bajo UDF estricto y SSOT (R25).
 * Los comprobantes seleccionados se almacenan por ID y se resuelven reactivamente sobre la lista oficial de documentos
 * para garantizar consistencia absoluta y evitar snapshots desfasados.
 */
data class FacturacionDocumentosUiState(
    val cargando: Boolean = true,
    val cargandoMas: Boolean = false,
    val finDeLista: Boolean = false,
    val documentos: List<FacturacionDocumento> = emptyList(),
    val metricasServidor: FacturacionDocumentosRepository.MetricasFiscales? = null,
    val emisor: EmisorFiscal? = null,
    val pestanaActual: Int = 0, // 0: Documentos, 1: Resumen, 2: Emisor
    val filtroEstado: String = "TODOS", // TODOS, PENDIENTE, ENVIADO, ATENCION, ACEPTADO, ANULADO
    val filtroFechaMs: Long? = null,
    val busquedaTexto: String = "",
    val documentoSeleccionadoId: String? = null,
    val ventaVinculada: Venta? = null,
    val cargandoVentaVinculada: Boolean = false,
    val enviandoDocId: String? = null,
    val enviandoLote: Boolean = false,
    val progresoLoteActual: Int = 0,
    val progresoLoteTotal: Int = 0,
    val progresoLoteNumero: String = "",
    val documentoAConfirmarEnvioId: String? = null,
    val mostrarDialogoConfirmarLote: Boolean = false,
    val resultadoLoteReciente: ReporteEnvioLote? = null,
    val mensajeExito: String? = null,
    val mensajeError: String? = null,
    val error: String? = null,
    val sucursalActivaId: String = "principal",
    val sucursalActivaNombre: String = "Sede principal",
    val anulandoDocId: String? = null,
    val sincronizando: Boolean = false
) {
    /**
     * SSOT / R25: Comprobante seleccionado resuelto reactivamente desde la lista oficial [documentos].
     * Proyecta actualizaciones de CDR, constancias o estado sin depender de copias locales congeladas.
     */
    val documentoSeleccionado: FacturacionDocumento?
        get() = documentos.find { it.id == documentoSeleccionadoId }

    /**
     * SSOT / R25: Comprobante a confirmar envío resuelto en tiempo real desde la lista oficial [documentos].
     */
    val documentoAConfirmarEnvio: FacturacionDocumento?
        get() = documentos.find { it.id == documentoAConfirmarEnvioId }

    // ── Métricas 100% computadas de la verdad real del servidor (Regla R12) ──
    // Si ya cargaron las métricas escalares de Firestore, reflejan la totalidad de la farmacia (ej: 200, 1500).
    // Si aún están cargando, computan sobre los documentos actualmente visibles para jamás mostrar ceros o blanks.
    val totalDocumentos: Int
        get() = metricasServidor?.totalDocumentos ?: documentos.size

    val totalSoloPendientes: Int
        get() = metricasServidor?.totalPendientes ?: documentos.count { it.estadoEnvio == FacturacionDocumento.ESTADO_PENDIENTE && !it.numeroQuemado }

    val totalEnviados: Int
        get() = metricasServidor?.totalEnviados ?: documentos.count { it.estadoEnvio == FacturacionDocumento.ESTADO_ENVIADO && !it.numeroQuemado }

    /** Alias semántico de [totalSoloPendientes] para compatibilidad de interfaz y tableros. */
    val totalPendientesEnCola: Int
        get() = totalSoloPendientes

    val totalRequierenAtencion: Int
        get() = metricasServidor?.totalRequierenAtencion ?: documentos.count {
            (it.numeroQuemado || it.estadoEnvio == FacturacionDocumento.ESTADO_RECHAZADO) &&
                it.reemplazadoPorDocId.isBlank()
        }

    val totalAceptados: Int
        get() = metricasServidor?.totalAceptados ?: documentos.count { it.estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO }

    val totalAnulados: Int
        get() = metricasServidor?.totalAnulados ?: documentos.count { it.estadoEnvio == FacturacionDocumento.ESTADO_ANULADO }

    /** Alias semántico canónico de [totalSoloPendientes]. */
    val totalPendientes: Int get() = totalSoloPendientes

    /** Alias semántico canónico de [totalRequierenAtencion]. */
    val totalRechazados: Int get() = totalRequierenAtencion

    /**
     * R12/SUNAT: Monto facturado computa ÚNICAMENTE comprobantes ACEPTADOS con constancia.
     * Documentos en cola, rechazados o anulados no suman ingresos fiscales.
     */
    val montoTotalFacturado: Double
        get() = metricasServidor?.montoTotalFacturado ?: kotlin.math.round(
            documentos.filter {
                it.estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO &&
                        it.tipo != "NOTA_CREDITO" &&
                        it.tipo != "COMUNICACION_BAJA"
            }.sumOf { it.total } * 100.0
        ) / 100.0

    val baseGravadaTotal: Double
        get() = metricasServidor?.baseGravadaTotal ?: run {
            // Desglose con la tasa vigente de la farmacia (ficha PUBLICADA o legado explícito).
            val tasaRaw = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.impuestoTasa.takeIf { it >= 0 } ?: 18.0
            val tasaUi = if (tasaRaw > 0.0 && tasaRaw < 1.0) kotlin.math.round(tasaRaw * 10000.0) / 100.0 else tasaRaw
            (kotlin.math.round((montoTotalFacturado / (1.0 + tasaUi / 100.0)) * 100.0) / 100.0)
        }

    val igvTotal: Double
        get() = metricasServidor?.igvTotal ?: (kotlin.math.round((montoTotalFacturado - baseGravadaTotal) * 100.0) / 100.0)

    val totalBoletas: Int
        get() = metricasServidor?.totalBoletas ?: documentos.count { it.tipo.equals("BOLETA", ignoreCase = true) }

    val totalFacturas: Int
        get() = metricasServidor?.totalFacturas ?: documentos.count { it.tipo.equals("FACTURA", ignoreCase = true) }

    val totalNotasCredito: Int
        get() = metricasServidor?.totalNotasCredito ?: documentos.count { it.tipo.equals("NOTA_CREDITO", ignoreCase = true) }

    val totalBajas: Int
        get() = metricasServidor?.totalBajas ?: documentos.count { it.tipo.equals("COMUNICACION_BAJA", ignoreCase = true) }

    val documentosFiltrados: List<FacturacionDocumento>
        get() {
            val q = busquedaTexto.trim().lowercase()
            return documentos.filter { doc ->
                val coincideEstado = when (filtroEstado) {
                    "TODOS" -> true
                    "PENDIENTE" -> doc.estadoEnvio == FacturacionDocumento.ESTADO_PENDIENTE && !doc.numeroQuemado
                    FacturacionDocumento.ESTADO_ENVIADO -> doc.estadoEnvio == FacturacionDocumento.ESTADO_ENVIADO && !doc.numeroQuemado
                    "ATENCION", "RECHAZADO" -> (doc.numeroQuemado || doc.estadoEnvio == FacturacionDocumento.ESTADO_RECHAZADO) &&
                        doc.reemplazadoPorDocId.isBlank()
                    FacturacionDocumento.ESTADO_ACEPTADO -> doc.estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO
                    FacturacionDocumento.ESTADO_ANULADO -> doc.estadoEnvio == FacturacionDocumento.ESTADO_ANULADO
                    else -> doc.estadoEnvio.equals(filtroEstado, ignoreCase = true)
                }

                val coincideFecha = if (filtroFechaMs == null || filtroFechaMs <= 0L) {
                    true
                } else {
                    val calDoc = Calendar.getInstance().apply { timeInMillis = doc.fechaMs }
                    val calFiltro = Calendar.getInstance().apply { timeInMillis = filtroFechaMs }
                    calDoc.get(Calendar.YEAR) == calFiltro.get(Calendar.YEAR) &&
                            calDoc.get(Calendar.DAY_OF_YEAR) == calFiltro.get(Calendar.DAY_OF_YEAR)
                }

                val coincideBusqueda = if (q.isBlank()) {
                    true
                } else {
                    doc.numeroCompleto.lowercase().contains(q) ||
                            doc.clienteNombre.lowercase().contains(q) ||
                            doc.clienteNumeroDoc.lowercase().contains(q) ||
                            doc.serie.lowercase().contains(q) ||
                            doc.motivo.lowercase().contains(q)
                }

                coincideEstado && coincideFecha && coincideBusqueda
            }
        }
}
