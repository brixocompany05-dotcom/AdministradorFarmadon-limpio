package com.app.administradorfarmadon.facturacion.envio.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.datos.FacturacionContrato
import com.app.administradorfarmadon.facturacion.datos.ReglaBajaSunatPeru
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Gestor especializado en la anulación fiscal y Comunicaciones de Baja (RA).
 * Desacopla la lógica de voidBill y anulaciones locales de FacturacionEnvioRepository.
 */
internal class FacturacionBajaFiscalHandler(
    private val db: FirebaseFirestore,
    private val apisunatClient: ApisunatClient
) {
    /**
     * Procesa la anulación fiscal de un comprobante vía voidBill o anulación local (Fix C-F2).
     */
    suspend fun procesarComunicacionBaja(
        farmaciaId: String,
        emisor: EmisorFiscal,
        docModelo: FacturacionDocumento,
        inicioMs: Long
    ): ResultadoEnvioFiscal {
        // 1. Buscar el comprobante original (BOLETA o FACTURA) emitido para esta venta
        val snapOriginal = FarmadonPaths.facturacionDocumentos(db, farmaciaId)
            .whereEqualTo("ventaId", docModelo.ventaId)
            .get()
            .await()

        val candidatosOriginal = snapOriginal.documents.filter { doc ->
            val tipo = (doc.getString("tipo") ?: "").uppercase()
            (tipo == "BOLETA" || tipo == "FACTURA") &&
                doc.getString("reemplazadoPorDocId").orEmpty().isBlank()
        }
        val docOriginalSnap = candidatosOriginal.firstOrNull {
            it.getString("estadoEnvio") == FacturacionDocumento.ESTADO_ACEPTADO
        } ?: candidatosOriginal.firstOrNull()

        if (docOriginalSnap == null) {
            return ResultadoEnvioFiscal.Invalido(
                docModelo.id,
                "No se encontró comprobante original (BOLETA/FACTURA) vinculado a la venta ${docModelo.ventaId}"
            )
        }

        val originalId = docOriginalSnap.id
        val docIdProveedorOriginal = docOriginalSnap.getString("documentIdProveedor").orEmpty()
        val estadoEnvioOriginal = docOriginalSnap.getString("estadoEnvio").orEmpty()

        // 2. CASO A: Si el documento original nunca fue transmitido a APISUNAT/SUNAT
        // (no tiene documentIdProveedor o no está ACEPTADO), no se puede hacer voidBill.
        // Se marca como ANULADO localmente (jamás ACEPTADO sin papel SUNAT).
        if (docIdProveedorOriginal.isBlank() || estadoEnvioOriginal != FacturacionDocumento.ESTADO_ACEPTADO) {
            val batch = db.batch()
            val bajaRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(docModelo.id)
            val originalRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(originalId)

            val motivoBajaLocal = "Anulación local: comprobante original no transmitido previamente a SUNAT."
            batch.set(
                bajaRef,
                FacturacionContrato.actualizacionBaja(
                    nuevoEstado = FacturacionContrato.ESTADO_ANULADO,
                    numeroQuemado = false,
                    motivo = motivoBajaLocal,
                    incrementarReintentos = false
                ),
                SetOptions.merge()
            )
            batch.set(
                originalRef,
                FacturacionContrato.actualizacionDocumentoOriginalAnulado(
                    motivo = "Anulado localmente antes de transmisión SUNAT"
                ),
                SetOptions.merge()
            )
            // Blindaje de atomicidad R9 y R25: sincronizar estadoFiscal de la venta vinculada en el mismo batch
            if (docModelo.ventaId.isNotBlank() && docModelo.sucursalId.isNotBlank()) {
                val ventaRef = FarmadonPaths.ventas(db, farmaciaId, docModelo.sucursalId).document(docModelo.ventaId)
                batch.set(
                    ventaRef,
                    FacturacionContrato.actualizacionVentaEstadoFiscal(FacturacionContrato.ESTADO_ANULADO),
                    SetOptions.merge()
                )
            }
            batch.commit().await()
            return ResultadoEnvioFiscal.Aceptado(docModelo.id, "", "")
        }

        // 3. CASO B: El comprobante original SÍ nació en APISUNAT/SUNAT.
        // Validar plazo legal de 7 días calendario antes de enviar voidBill oficial.
        val fechaOriginalMs = (docOriginalSnap.get("fechaMs") as? Number)?.toLong() ?: docModelo.fechaMs
        val evalBaja = ReglaBajaSunatPeru.evaluarAnulacionBaja(
            estadoEnvio = estadoEnvioOriginal,
            documentIdProveedor = docIdProveedorOriginal,
            fechaEmisionMs = fechaOriginalMs,
            ahoraMs = HoraServidor.ahoraMs()
        )
        if (!evalBaja.bajaPermitida) {
            val mensajeBloqueo = evalBaja.mensajeBloqueo
                ?: "Plazo SUNAT vencido (más de 7 días). Emite Nota de Crédito Electrónica."
            val bajaRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(docModelo.id)
            bajaRef.set(
                FacturacionContrato.actualizacionBaja(
                    nuevoEstado = FacturacionContrato.ESTADO_RECHAZADO,
                    numeroQuemado = false,
                    motivo = mensajeBloqueo,
                    ultimoError = mensajeBloqueo,
                    responseTimeMs = (HoraServidor.ahoraMs() - inicioMs).coerceAtLeast(0L)
                ),
                SetOptions.merge()
            ).await()
            return ResultadoEnvioFiscal.Invalido(docModelo.id, mensajeBloqueo)
        }

        // Enviar voidBill oficial.
        val payloadVoid = mapOf(
            "personaId" to emisor.personaId.trim(),
            "personaToken" to emisor.personaToken.trim(),
            "documentId" to docIdProveedorOriginal,
            "motivo" to docModelo.motivo.ifBlank { "ANULACIÓN DE LA OPERACIÓN" }
        )

        val resultadoHttp = apisunatClient.anularDocumento(payloadVoid)
        when (resultadoHttp) {
            is ApisunatResultado.Exito -> escribirEstadoFiscal(
                farmaciaId = farmaciaId,
                estadoTexto = "ESTABLE",
                conectado = true,
                ultimoError = null,
                ultimoDocumento = resultadoHttp.documentId.ifBlank { docIdProveedorOriginal }
            )
            is ApisunatResultado.ErrorProveedor -> escribirEstadoFiscal(
                farmaciaId = farmaciaId,
                estadoTexto = "ERROR",
                conectado = false,
                ultimoError = resultadoHttp.mensaje,
                ultimoDocumento = null
            )
            is ApisunatResultado.FallaRed -> escribirEstadoFiscal(
                farmaciaId = farmaciaId,
                estadoTexto = "ERROR_RED",
                conectado = false,
                ultimoError = resultadoHttp.mensaje,
                ultimoDocumento = null
            )
        }
        val duracionMs = (HoraServidor.ahoraMs() - inicioMs).coerceAtLeast(0L)

        return when (resultadoHttp) {
            is ApisunatResultado.Exito -> {
                val batch = db.batch()
                val bajaRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(docModelo.id)
                val originalRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(originalId)

                when (resultadoHttp.estadoSunat) {
                    "ACEPTADO" -> {
                        batch.set(
                            bajaRef,
                            FacturacionContrato.actualizacionBaja(
                                nuevoEstado = FacturacionContrato.ESTADO_ACEPTADO,
                                numeroQuemado = false,
                                motivo = resultadoHttp.mensajeRespuesta.ifBlank { "Comunicación de baja aceptada por SUNAT" },
                                documentIdProveedor = resultadoHttp.documentId,
                                xmlUrl = resultadoHttp.xmlUrl,
                                cdrUrl = resultadoHttp.cdrUrl,
                                pdfUrl = resultadoHttp.pdfUrl,
                                responseTimeMs = duracionMs
                            ),
                            SetOptions.merge()
                        )
                        batch.set(
                            originalRef,
                            FacturacionContrato.actualizacionDocumentoOriginalAnulado(
                                motivo = "Anulado oficialmente en SUNAT mediante Comunicación de Baja"
                            ),
                            SetOptions.merge()
                        )
                        // Blindaje de atomicidad R9 y R25: sincronizar venta vinculada en el mismo batch
                        if (docModelo.ventaId.isNotBlank() && docModelo.sucursalId.isNotBlank()) {
                            val ventaRef = FarmadonPaths.ventas(db, farmaciaId, docModelo.sucursalId).document(docModelo.ventaId)
                            batch.set(
                                ventaRef,
                                FacturacionContrato.actualizacionVentaEstadoFiscal(FacturacionContrato.ESTADO_ANULADO),
                                SetOptions.merge()
                            )
                        }
                        batch.commit().await()
                        ResultadoEnvioFiscal.Aceptado(docModelo.id, resultadoHttp.cdrUrl, resultadoHttp.pdfUrl)
                    }
                    "RECHAZADO" -> {
                        batch.set(
                            bajaRef,
                            FacturacionContrato.actualizacionBaja(
                                nuevoEstado = FacturacionContrato.ESTADO_RECHAZADO,
                                numeroQuemado = true,
                                motivo = resultadoHttp.mensajeRespuesta.ifBlank { "Comunicación de baja rechazada por SUNAT" },
                                ultimoError = resultadoHttp.mensajeRespuesta,
                                documentIdProveedor = resultadoHttp.documentId,
                                responseTimeMs = duracionMs
                            ),
                            SetOptions.merge()
                        )
                        batch.commit().await()
                        ResultadoEnvioFiscal.Rechazado(docModelo.id, resultadoHttp.mensajeRespuesta, numeroQuemado = true)
                    }
                    "EXCEPCION" -> {
                        batch.set(
                            bajaRef,
                            FacturacionContrato.actualizacionBaja(
                                nuevoEstado = FacturacionContrato.ESTADO_PENDIENTE,
                                numeroQuemado = false,
                                ultimoError = "Excepción técnica en baja: ${resultadoHttp.mensajeRespuesta}",
                                documentIdProveedor = resultadoHttp.documentId,
                                responseTimeMs = duracionMs
                            ),
                            SetOptions.merge()
                        )
                        batch.commit().await()
                        ResultadoEnvioFiscal.Excepcion(docModelo.id, resultadoHttp.mensajeRespuesta)
                    }
                    else -> {
                        // ENVIADO: La baja quedó en trámite ante SUNAT
                        batch.set(
                            bajaRef,
                            FacturacionContrato.actualizacionBaja(
                                nuevoEstado = FacturacionContrato.ESTADO_ENVIADO,
                                numeroQuemado = false,
                                motivo = resultadoHttp.mensajeRespuesta.ifBlank { "Comunicación de baja en trámite ante SUNAT" },
                                documentIdProveedor = resultadoHttp.documentId,
                                responseTimeMs = duracionMs
                            ),
                            SetOptions.merge()
                        )
                        batch.commit().await()
                        ResultadoEnvioFiscal.Enviado(docModelo.id, resultadoHttp.documentId)
                    }
                }
            }

            is ApisunatResultado.ErrorProveedor -> {
                val bajaRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(docModelo.id)
                bajaRef.set(
                    FacturacionContrato.actualizacionBaja(
                        nuevoEstado = FacturacionContrato.ESTADO_PENDIENTE,
                        numeroQuemado = false,
                        ultimoError = "Falla al tramitar baja en APISUNAT: ${resultadoHttp.mensaje}",
                        responseTimeMs = duracionMs
                    ),
                    SetOptions.merge()
                ).await()
                ResultadoEnvioFiscal.Excepcion(docModelo.id, resultadoHttp.mensaje)
            }

            is ApisunatResultado.FallaRed -> {
                val bajaRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(docModelo.id)
                bajaRef.set(
                    FacturacionContrato.actualizacionBaja(
                        nuevoEstado = FacturacionContrato.ESTADO_PENDIENTE,
                        numeroQuemado = false,
                        ultimoError = "Falla de red en baja: ${resultadoHttp.mensaje}. Queda en cola.",
                        responseTimeMs = duracionMs
                    ),
                    SetOptions.merge()
                ).await()
                ResultadoEnvioFiscal.FallaRed(docModelo.id, resultadoHttp.mensaje)
            }
        }
    }

    /**
     * Actualiza el estado fiscal de la farmacia en `facturacion_config/estado_actual`.
     * Reporta advertencias en log si ocurre algún fallo sin silenciar excepciones (R19).
     */
    private suspend fun escribirEstadoFiscal(
        farmaciaId: String,
        estadoTexto: String,
        conectado: Boolean,
        ultimoError: String? = null,
        ultimoDocumento: String? = null
    ) {
        if (farmaciaId.isBlank()) return
        try {
            val docRef = FarmadonPaths.facturacionConfig(db, farmaciaId).document(FacturacionContrato.DOC_ESTADO_ACTUAL)
            val datos = FacturacionContrato.estadoFiscal(
                conectado = conectado,
                estadoTexto = estadoTexto,
                ultimoError = ultimoError,
                ultimoDocumento = ultimoDocumento,
                actualizadoAt = HoraServidor.ahoraMs()
            )
            docRef.set(datos, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.w("FacturacionBajaFiscal", "No se pudo actualizar estado_actual fiscal en baja: ${e.message}", e)
        }
    }
}
