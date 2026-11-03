package com.app.administradorfarmadon.facturacion.envio.datos

/**
 * Resultado estructurado del envío fiscal (F4-B).
 */
sealed class ResultadoEnvioFiscal {
    data class Aceptado(val docId: String, val cdrUrl: String, val pdfUrl: String) : ResultadoEnvioFiscal()
    data class Rechazado(val docId: String, val motivo: String, val numeroQuemado: Boolean = true) : ResultadoEnvioFiscal()
    data class Excepcion(val docId: String, val motivo: String) : ResultadoEnvioFiscal()
    data class Enviado(val docId: String, val docIdProveedor: String) : ResultadoEnvioFiscal()
    data class FallaRed(val docId: String, val error: String) : ResultadoEnvioFiscal()
    data class Invalido(val docId: String, val motivo: String) : ResultadoEnvioFiscal()
}

/**
 * Detalle individual de un comprobante procesado en un envío por lote (F5-C).
 */
data class ItemResultadoLote(
    val docId: String,
    val numeroCompleto: String,
    val exito: Boolean,
    val estado: String,
    val motivo: String
)

/**
 * Reporte consolidado de un envío por lote con lista individual de comprobantes (F5-C).
 * R12/Auditoría: exitosos contiene ÚNICAMENTE comprobantes ACEPTADOS con constancia.
 */
data class ReporteEnvioLote(
    val totalProcesados: Int = 0,
    val exitosos: List<ItemResultadoLote> = emptyList(),
    val enTramite: List<ItemResultadoLote> = emptyList(),
    val requierenAtencion: List<ItemResultadoLote> = emptyList()
)
