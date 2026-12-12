package com.app.administradorfarmadon.facturacion.envio.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Gestor del procesamiento secuencial por lotes de comprobantes fiscales pendientes y en trámite.
 * Desacopla la orquestación masiva y construcción de reportes de FacturacionEnvioRepository.
 */
internal class FacturacionLoteHandler(
    private val db: FirebaseFirestore
) {
    /**
     * Envía todos los comprobantes pendientes o en trámite de forma secuencial.
     * R12/Auditoría: exitosos contiene SOLO comprobantes ACEPTADOS con constancia.
     * Comprobantes ENVIADO van a enTramite; rechazados van a requierenAtencion.
     */
    suspend fun enviarLotePendientes(
        farmaciaId: String,
        sucursalId: String = "",
        onProgreso: (actual: Int, total: Int, numeroCompleto: String) -> Unit = { _, _, _ -> },
        enviarDocumento: suspend (String, String) -> ResultadoEnvioFiscal
    ): ReporteEnvioLote = withContext(Dispatchers.IO) {
        val todosLosDocs = if (sucursalId.isNotBlank()) {
            FarmadonPaths.facturacionDocumentos(db, farmaciaId)
                .whereEqualTo("sucursalId", sucursalId)
                .get()
                .await()
                .documents
                .filter { doc ->
                    val estado = doc.getString("estadoEnvio").orEmpty()
                    val reemplazado = doc.getString("reemplazadoPorDocId").orEmpty().isNotBlank()
                    !reemplazado && (
                        estado == FacturacionDocumento.ESTADO_PENDIENTE ||
                            estado == FacturacionDocumento.ESTADO_ENVIADO
                        )
                }
        } else {
            val snapPendientes = FarmadonPaths.facturacionDocumentos(db, farmaciaId)
                .whereEqualTo("estadoEnvio", FacturacionDocumento.ESTADO_PENDIENTE)
                .get()
                .await()

            val snapEnviados = FarmadonPaths.facturacionDocumentos(db, farmaciaId)
                .whereEqualTo("estadoEnvio", FacturacionDocumento.ESTADO_ENVIADO)
                .get()
                .await()

            (snapPendientes.documents + snapEnviados.documents)
                .distinctBy { it.id }
                .filter { it.getString("reemplazadoPorDocId").orEmpty().isBlank() }
        }.sortedBy { (it.get("fechaMs") as? Number)?.toLong() ?: Long.MAX_VALUE }

        val listaExitosos = mutableListOf<ItemResultadoLote>()
        val listaEnTramite = mutableListOf<ItemResultadoLote>()
        val listaRequierenAtencion = mutableListOf<ItemResultadoLote>()

        val total = todosLosDocs.size
        for ((index, doc) in todosLosDocs.withIndex()) {
            val quemado = doc.getBoolean("numeroQuemado") == true
            val numero = doc.getString("numeroCompleto") ?: doc.id
            onProgreso(index + 1, total, numero)
            if (quemado) {
                listaRequierenAtencion.add(
                    ItemResultadoLote(
                        docId = doc.id,
                        numeroCompleto = numero,
                        exito = false,
                        estado = "RECHAZADO",
                        motivo = "Número quemado por SUNAT previamente. Requiere emitir nuevo comprobante."
                    )
                )
                continue
            }

            val res = enviarDocumento(farmaciaId, doc.id)
            when (res) {
                is ResultadoEnvioFiscal.Aceptado -> {
                    listaExitosos.add(
                        ItemResultadoLote(
                            docId = doc.id,
                            numeroCompleto = numero,
                            exito = true,
                            estado = "ACEPTADO",
                            motivo = "Aceptado oficialmente por SUNAT con CDR firmado"
                        )
                    )
                }
                is ResultadoEnvioFiscal.Enviado -> {
                    listaEnTramite.add(
                        ItemResultadoLote(
                            docId = doc.id,
                            numeroCompleto = numero,
                            exito = false,
                            estado = "ENVIADO",
                            motivo = "En trámite ante SUNAT (ID: ${res.docIdProveedor}). Esperando CDR final."
                        )
                    )
                }
                is ResultadoEnvioFiscal.Rechazado -> {
                    listaRequierenAtencion.add(
                        ItemResultadoLote(
                            docId = doc.id,
                            numeroCompleto = numero,
                            exito = false,
                            estado = "RECHAZADO",
                            motivo = res.motivo
                        )
                    )
                }
                is ResultadoEnvioFiscal.Excepcion -> {
                    listaRequierenAtencion.add(
                        ItemResultadoLote(
                            docId = doc.id,
                            numeroCompleto = numero,
                            exito = false,
                            estado = "EXCEPCIÓN",
                            motivo = res.motivo
                        )
                    )
                }
                is ResultadoEnvioFiscal.FallaRed -> {
                    listaRequierenAtencion.add(
                        ItemResultadoLote(
                            docId = doc.id,
                            numeroCompleto = numero,
                            exito = false,
                            estado = "FALLA_RED",
                            motivo = "Error de conexión: ${res.error}. Quedó en cola de contingencia."
                        )
                    )
                }
                is ResultadoEnvioFiscal.Invalido -> {
                    listaRequierenAtencion.add(
                        ItemResultadoLote(
                            docId = doc.id,
                            numeroCompleto = numero,
                            exito = false,
                            estado = "INVÁLIDO",
                            motivo = res.motivo
                        )
                    )
                }
            }
        }

        ReporteEnvioLote(
            totalProcesados = todosLosDocs.size,
            exitosos = listaExitosos,
            enTramite = listaEnTramite,
            requierenAtencion = listaRequierenAtencion
        )
    }
}
