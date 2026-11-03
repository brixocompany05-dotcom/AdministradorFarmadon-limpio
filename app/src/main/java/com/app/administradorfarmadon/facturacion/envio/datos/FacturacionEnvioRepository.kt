package com.app.administradorfarmadon.facturacion.envio.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import com.app.administradorfarmadon.facturacion.datos.FacturacionContrato
import com.app.administradorfarmadon.facturacion.documentos.datos.FacturacionDocumentosRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class FacturacionEnvioRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val apisunatClient: ApisunatClient = ApisunatClient(),
    private val configRepo: FacturacionConfigRepository = FacturacionConfigRepository(db),
    private val docsRepo: FacturacionDocumentosRepository = FacturacionDocumentosRepository(db)
) {
    companion object {
        private const val TAG = "FacturacionEnvioRepo"
    }

    private val bajaHandler = FacturacionBajaFiscalHandler(db, apisunatClient)
    private val loteHandler = FacturacionLoteHandler(db)

    /**
     * Procesa el envío o consulta de un documento fiscal a APISUNAT/SUNAT
     * ejecutando la máquina de estados estricta sin pérdida ni invención.
     */
    suspend fun enviarDocumento(farmaciaId: String, documentoId: String): ResultadoEnvioFiscal = withContext(Dispatchers.IO) {
        val inicioMs = HoraServidor.ahoraMs()

        // 1. Obtener emisor fiscal de la farmacia
        val emisor = configRepo.obtenerEmisor(farmaciaId)
        if (emisor == null || !emisor.estaCompleta) {
            escribirEstadoFiscal(
                farmaciaId = farmaciaId,
                estadoTexto = "SIN_CONFIGURAR",
                conectado = false,
                ultimoError = "El emisor fiscal no está configurado o verificado.",
                ultimoDocumento = null
            )
            return@withContext ResultadoEnvioFiscal.Invalido(
                documentoId,
                "El emisor fiscal no está configurado o verificado. Configúralo en Sede Principal."
            )
        }

        // 2. Leer documento de Firestore
        val docRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(documentoId)
        val docSnap = docRef.get().await()
        if (!docSnap.exists()) {
            return@withContext ResultadoEnvioFiscal.Invalido(documentoId, "El documento $documentoId no existe en la bandeja.")
        }

        val data = docSnap.data ?: emptyMap()
        val estadoActual = data["estadoEnvio"] as? String ?: FacturacionDocumento.ESTADO_PENDIENTE
        val numeroQuemado = data["numeroQuemado"] as? Boolean ?: false

        // Regla madre SUNAT: correlativo quemado jamás se reintenta
        if (numeroQuemado) {
            val motivoRechazo = data["motivo"] as? String ?: "Correlativo quemado por rechazo SUNAT"
            return@withContext ResultadoEnvioFiscal.Rechazado(
                documentoId,
                "SUNAT quemó esta serie y número. No se puede reintentar: $motivoRechazo",
                numeroQuemado = true
            )
        }

        if (estadoActual == FacturacionDocumento.ESTADO_ACEPTADO) {
            return@withContext ResultadoEnvioFiscal.Aceptado(
                documentoId,
                data["cdrUrl"] as? String ?: "",
                data["pdfUrl"] as? String ?: ""
            )
        }

        // Pre-guards de serie, correlativo y total antes de quemar o consultar
        val serie = data["serie"] as? String ?: ""
        val correlativo = (data["correlativo"] as? Number)?.toLong() ?: 0L
        val total = (data["total"] as? Number)?.toDouble() ?: 0.0

        if (serie.isBlank()) {
            return@withContext ResultadoEnvioFiscal.Invalido(documentoId, "Serie del comprobante no configurada o vacía")
        }
        if (correlativo <= 0L) {
            return@withContext ResultadoEnvioFiscal.Invalido(documentoId, "Correlativo del comprobante ($correlativo) inválido (debe ser > 0)")
        }
        if (total <= 0.0) {
            return@withContext ResultadoEnvioFiscal.Invalido(documentoId, "Total del comprobante (S/ $total) inválido (debe ser > 0)")
        }

        val docModelo = FacturacionDocumento(
            id = documentoId,
            tipo = data["tipo"] as? String ?: "BOLETA",
            serie = serie,
            correlativo = correlativo,
            numeroCompleto = data["numeroCompleto"] as? String ?: "",
            clienteTipoDoc = data["clienteTipoDoc"] as? String ?: "NINGUNO",
            clienteNumeroDoc = data["clienteNumeroDoc"] as? String ?: "",
            clienteNombre = data["clienteNombre"] as? String ?: "Consumidor Final",
            ventaId = data["ventaId"] as? String ?: "",
            devolucionId = data["devolucionId"] as? String ?: "",
            sucursalId = data["sucursalId"] as? String ?: "",
            total = total,
            estadoEnvio = estadoActual,
            fechaMs = (data["fechaMs"] as? Number)?.toLong() ?: 0L,
            motivo = data["motivo"] as? String ?: "",
            moduloOrigen = data["moduloOrigen"] as? String ?: "POS"
        )

        // Si ya está ENVIADO con docIdProveedor, no se envía de nuevo: se consulta hasta obtener estado final
        val docIdProvGuardado = (data["documentIdProveedor"] as? String).orEmpty().trim()
        if (estadoActual == FacturacionDocumento.ESTADO_ENVIADO) {
            if (docIdProvGuardado.isBlank()) {
                return@withContext ResultadoEnvioFiscal.Invalido(
                    documentoId,
                    "Comprobante en estado ENVIADO sin identificador de proveedor para consultar."
                )
            }
            val consulta = apisunatClient.consultarDocumento(docIdProvGuardado, emisor.personaId, emisor.personaToken)
            when (consulta) {
                is ApisunatResultado.Exito -> escribirEstadoFiscal(
                    farmaciaId = farmaciaId,
                    estadoTexto = "ESTABLE",
                    conectado = true,
                    ultimoError = null,
                    ultimoDocumento = consulta.documentId.ifBlank { docIdProvGuardado }
                )
                is ApisunatResultado.ErrorProveedor -> escribirEstadoFiscal(
                    farmaciaId = farmaciaId,
                    estadoTexto = "ERROR",
                    conectado = false,
                    ultimoError = consulta.mensaje,
                    ultimoDocumento = null
                )
                is ApisunatResultado.FallaRed -> escribirEstadoFiscal(
                    farmaciaId = farmaciaId,
                    estadoTexto = "ERROR_RED",
                    conectado = false,
                    ultimoError = consulta.mensaje,
                    ultimoDocumento = null
                )
            }
            val duracionMs = (HoraServidor.ahoraMs() - inicioMs).coerceAtLeast(0L)
            return@withContext try {
                procesarResultadoEnvio(farmaciaId, docModelo, consulta, emisor, duracionMs, documentoId)
            } catch (e: Exception) {
                Log.e(TAG, "Falla crítica al persistir consulta fiscal del documento $documentoId: ${e.message}", e)
                ResultadoEnvioFiscal.FallaRed(documentoId, "Error al persistir estado fiscal atómico: ${e.message}")
            }
        }

        // 3. Ramificación según tipo de documento fiscal:
        val esBaja = docModelo.tipo.equals("COMUNICACION_BAJA", ignoreCase = true) ||
                docModelo.tipo.equals("BAJA", ignoreCase = true)

        if (esBaja) {
            return@withContext procesarComunicacionBaja(farmaciaId, emisor, docModelo, inicioMs)
        }

        // Obtener venta vinculada si existe
        val ventaVinculada = if (docModelo.ventaId.isNotBlank()) {
            docsRepo.obtenerVentaVinculada(farmaciaId, docModelo.sucursalId, docModelo.ventaId)
        } else null

        // Para Nota de Crédito, obtener la devolución vinculada para desglosar sus ítems reales
        var devolucionVinculada = if (docModelo.devolucionId.isNotBlank()) {
            docsRepo.obtenerDevolucionVinculada(farmaciaId, docModelo.sucursalId, docModelo.devolucionId)
        } else null

        // Anulación total de FACTURA (doc anul_* sin devolución): construir NC sintética desde la venta completa
        // para no dejar un comprobante imposible de enviar a SUNAT (pérdida fiscal).
        if (devolucionVinculada == null && docModelo.tipo.equals("NOTA_CREDITO", ignoreCase = true) && ventaVinculada != null) {
            devolucionVinculada = construirDevolucionSintetica(docModelo, ventaVinculada)
        }

        // 4. Construir payload oficial APISUNAT (sendBill)
        val payload = try {
            FacturacionPayloadBuilder.construirSendBillPayload(
                emisor = emisor,
                doc = docModelo,
                venta = ventaVinculada,
                devolucion = devolucionVinculada
            )
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Payload inválido para documento $documentoId: ${e.message}")
            return@withContext ResultadoEnvioFiscal.Invalido(documentoId, e.message ?: "Datos inválidos para comprobante")
        }

        // 5. Emitir llamada HTTP a APISUNAT
        val resultadoHttp = apisunatClient.emitirDocumento(payload)
        when (resultadoHttp) {
            is ApisunatResultado.Exito -> escribirEstadoFiscal(
                farmaciaId = farmaciaId,
                estadoTexto = "ESTABLE",
                conectado = true,
                ultimoError = null,
                ultimoDocumento = resultadoHttp.documentId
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

        return@withContext try {
            procesarResultadoEnvio(farmaciaId, docModelo, resultadoHttp, emisor, duracionMs, documentoId)
        } catch (e: Exception) {
            Log.e(TAG, "Falla crítica al persistir resultado fiscal del documento $documentoId: ${e.message}", e)
            ResultadoEnvioFiscal.FallaRed(documentoId, "Error al persistir estado fiscal atómico: ${e.message}")
        }
    }

    private suspend fun procesarResultadoEnvio(
        farmaciaId: String,
        docModelo: FacturacionDocumento,
        resultadoHttp: ApisunatResultado,
        emisor: EmisorFiscal,
        duracionMs: Long,
        documentoId: String
    ): ResultadoEnvioFiscal {
        return when (resultadoHttp) {
            is ApisunatResultado.Exito -> {
                var estadoFinal = resultadoHttp.estadoSunat
                var docIdProv = resultadoHttp.documentId
                var xmlUrl = resultadoHttp.xmlUrl
                var cdrUrl = resultadoHttp.cdrUrl
                var pdfUrl = resultadoHttp.pdfUrl
                var mensaje = resultadoHttp.mensajeRespuesta

                // Si quedó en ENVIADO con ID, realizamos hasta 2 consultas breves de estado (polling)
                if (estadoFinal == "ENVIADO" && docIdProv.isNotBlank()) {
                    repeat(2) {
                        delay(1200)
                        val consulta = apisunatClient.consultarDocumento(docIdProv, emisor.personaId, emisor.personaToken)
                        if (consulta is ApisunatResultado.Exito) {
                            estadoFinal = consulta.estadoSunat
                            if (consulta.xmlUrl.isNotBlank()) xmlUrl = consulta.xmlUrl
                            if (consulta.cdrUrl.isNotBlank()) cdrUrl = consulta.cdrUrl
                            if (consulta.pdfUrl.isNotBlank()) pdfUrl = consulta.pdfUrl
                            if (consulta.mensajeRespuesta.isNotBlank()) mensaje = consulta.mensajeRespuesta
                        }
                    }
                }

                return when (estadoFinal) {
                    "ACEPTADO" -> {
                        // ACEPTADO exige docId y constancia física (CDR o XML firmado). Prohibido éxito sin constancia.
                        if (docIdProv.isBlank() || (cdrUrl.isBlank() && xmlUrl.isBlank())) {
                            val msgError = "Respuesta ACEPTADO sin constancia física de SUNAT (falta CDR/XML). Queda en verificación."
                            actualizarDocumentoYVenta(
                                farmaciaId = farmaciaId,
                                sucursalId = docModelo.sucursalId,
                                docId = documentoId,
                                ventaId = docModelo.ventaId,
                                tipoDocumento = docModelo.tipo,
                                nuevoEstado = FacturacionDocumento.ESTADO_PENDIENTE,
                                numeroQuemado = false,
                                documentIdProv = docIdProv,
                                ultimoError = msgError,
                                responseTimeMs = duracionMs
                            )
                            ResultadoEnvioFiscal.Excepcion(documentoId, msgError)
                        } else {
                            actualizarDocumentoYVenta(
                                farmaciaId = farmaciaId,
                                sucursalId = docModelo.sucursalId,
                                docId = documentoId,
                                ventaId = docModelo.ventaId,
                                tipoDocumento = docModelo.tipo,
                                nuevoEstado = FacturacionDocumento.ESTADO_ACEPTADO,
                                numeroQuemado = false,
                                documentIdProv = docIdProv,
                                xmlUrl = xmlUrl,
                                cdrUrl = cdrUrl,
                                pdfUrl = pdfUrl,
                                motivo = mensaje.ifBlank { "Comprobante aceptado por SUNAT" },
                                ultimoError = "",
                                responseTimeMs = duracionMs
                            )
                            ResultadoEnvioFiscal.Aceptado(documentoId, cdrUrl, pdfUrl)
                        }
                    }

                    "RECHAZADO" -> {
                        // RECHAZADO: SUNAT quemó la numeración
                        val motivoRechazo = mensaje.ifBlank { "Rechazado por SUNAT" }
                        actualizarDocumentoYVenta(
                            farmaciaId = farmaciaId,
                            sucursalId = docModelo.sucursalId,
                            docId = documentoId,
                            ventaId = docModelo.ventaId,
                            tipoDocumento = docModelo.tipo,
                            nuevoEstado = FacturacionDocumento.ESTADO_RECHAZADO,
                            numeroQuemado = true,
                            documentIdProv = docIdProv,
                            xmlUrl = xmlUrl,
                            cdrUrl = cdrUrl,
                            pdfUrl = pdfUrl,
                            motivo = "SUNAT RECHAZÓ: $motivoRechazo",
                            ultimoError = motivoRechazo,
                            responseTimeMs = duracionMs
                        )
                        ResultadoEnvioFiscal.Rechazado(documentoId, motivoRechazo, numeroQuemado = true)
                    }

                    "EXCEPCION" -> {
                        // EXCEPCION previa a validación SUNAT: NO quema número, vuelve a PENDIENTE para corrección
                        val motivoExc = mensaje.ifBlank { "Excepción técnica previa a validación SUNAT" }
                        actualizarDocumentoYVenta(
                            farmaciaId = farmaciaId,
                            sucursalId = docModelo.sucursalId,
                            docId = documentoId,
                            ventaId = docModelo.ventaId,
                            tipoDocumento = docModelo.tipo,
                            nuevoEstado = FacturacionDocumento.ESTADO_PENDIENTE,
                            numeroQuemado = false,
                            documentIdProv = docIdProv,
                            xmlUrl = xmlUrl,
                            cdrUrl = cdrUrl,
                            pdfUrl = pdfUrl,
                            motivo = "",
                            ultimoError = "SUNAT EXCEPCIÓN: $motivoExc",
                            responseTimeMs = duracionMs
                        )
                        ResultadoEnvioFiscal.Excepcion(documentoId, motivoExc)
                    }

                    else -> {
                        // ENVIADO / EN_TRAMITE con ID: esperando respuesta definitiva
                        if (docIdProv.isBlank()) {
                            val msgError = "Respuesta ENVIADO sin identificador de proveedor para seguimiento."
                            actualizarDocumentoYVenta(
                                farmaciaId = farmaciaId,
                                sucursalId = docModelo.sucursalId,
                                docId = documentoId,
                                ventaId = docModelo.ventaId,
                                tipoDocumento = docModelo.tipo,
                                nuevoEstado = FacturacionDocumento.ESTADO_PENDIENTE,
                                numeroQuemado = false,
                                ultimoError = msgError,
                                responseTimeMs = duracionMs
                            )
                            ResultadoEnvioFiscal.Excepcion(documentoId, msgError)
                        } else {
                            actualizarDocumentoYVenta(
                                farmaciaId = farmaciaId,
                                sucursalId = docModelo.sucursalId,
                                docId = documentoId,
                                ventaId = docModelo.ventaId,
                                tipoDocumento = docModelo.tipo,
                                nuevoEstado = FacturacionDocumento.ESTADO_ENVIADO,
                                numeroQuemado = false,
                                documentIdProv = docIdProv,
                                xmlUrl = xmlUrl,
                                cdrUrl = cdrUrl,
                                pdfUrl = pdfUrl,
                                motivo = mensaje.ifBlank { "En trámite ante SUNAT (esperando CDR)" },
                                ultimoError = "",
                                responseTimeMs = duracionMs
                            )
                            ResultadoEnvioFiscal.Enviado(documentoId, docIdProv)
                        }
                    }
                }
            }

            is ApisunatResultado.ErrorProveedor -> {
                if (resultadoHttp.esRechazoSunat) {
                    actualizarDocumentoYVenta(
                        farmaciaId = farmaciaId,
                        sucursalId = docModelo.sucursalId,
                        docId = documentoId,
                        ventaId = docModelo.ventaId,
                        tipoDocumento = docModelo.tipo,
                        nuevoEstado = FacturacionDocumento.ESTADO_RECHAZADO,
                        numeroQuemado = true,
                        motivo = "SUNAT RECHAZÓ: ${resultadoHttp.mensaje}",
                        ultimoError = resultadoHttp.mensaje,
                        responseTimeMs = duracionMs
                    )
                    ResultadoEnvioFiscal.Rechazado(documentoId, resultadoHttp.mensaje, numeroQuemado = true)
                } else {
                    // Error 400 de formato, validación previa o pasarela: número LIBRE para corregir y reintentar
                    actualizarDocumentoYVenta(
                        farmaciaId = farmaciaId,
                        sucursalId = docModelo.sucursalId,
                        docId = documentoId,
                        ventaId = docModelo.ventaId,
                        tipoDocumento = docModelo.tipo,
                        nuevoEstado = FacturacionDocumento.ESTADO_PENDIENTE,
                        numeroQuemado = false,
                        ultimoError = resultadoHttp.mensaje,
                        responseTimeMs = duracionMs
                    )
                    ResultadoEnvioFiscal.Excepcion(documentoId, resultadoHttp.mensaje)
                }
            }

            is ApisunatResultado.FallaRed -> {
                // Sin internet o timeout: queda PENDIENTE con mensaje honesto
                actualizarDocumentoYVenta(
                    farmaciaId = farmaciaId,
                    sucursalId = docModelo.sucursalId,
                    docId = documentoId,
                    ventaId = docModelo.ventaId,
                    tipoDocumento = docModelo.tipo,
                    nuevoEstado = FacturacionDocumento.ESTADO_PENDIENTE,
                    numeroQuemado = false,
                    ultimoError = "Falla de red: ${resultadoHttp.mensaje}. Queda en cola de contingencia.",
                    responseTimeMs = duracionMs
                )
                ResultadoEnvioFiscal.FallaRed(documentoId, resultadoHttp.mensaje)
            }
        }
    }

    /**
     * Procesa la anulación fiscal de un comprobante vía voidBill o anulación local (Fix C-F2).
     */
    private suspend fun procesarComunicacionBaja(
        farmaciaId: String,
        emisor: EmisorFiscal,
        docModelo: FacturacionDocumento,
        inicioMs: Long
    ): ResultadoEnvioFiscal = bajaHandler.procesarComunicacionBaja(farmaciaId, emisor, docModelo, inicioMs)

    /**
     * Persiste atómicamente la actualización del documento fiscal y la venta vinculada (R9 y R25).
     * Si la mutación multirrama falla, se reporta honestamente el error sin cometer escrituras parciales.
     */
    private suspend fun actualizarDocumentoYVenta(
        farmaciaId: String,
        sucursalId: String,
        docId: String,
        ventaId: String,
        tipoDocumento: String,
        nuevoEstado: String,
        numeroQuemado: Boolean,
        documentIdProv: String = "",
        xmlUrl: String = "",
        cdrUrl: String = "",
        pdfUrl: String = "",
        motivo: String = "",
        ultimoError: String = "",
        responseTimeMs: Long = 0L
    ) {
        val updatesDoc = FacturacionContrato.actualizacionEnvio(
            nuevoEstado = nuevoEstado,
            numeroQuemado = numeroQuemado,
            motivo = motivo,
            ultimoError = ultimoError,
            documentIdProveedor = documentIdProv,
            xmlUrl = xmlUrl,
            cdrUrl = cdrUrl,
            pdfUrl = pdfUrl,
            responseTimeMs = responseTimeMs
        )

        val docRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(docId)
        val batch = db.batch()
        batch.set(docRef, updatesDoc, SetOptions.merge())

        // Sincronizar estadoFiscal en la venta vinculada ÚNICAMENTE para BOLETA o FACTURA
        val esComprobanteDirectoDeVenta = tipoDocumento.equals("BOLETA", ignoreCase = true) ||
                tipoDocumento.equals("FACTURA", ignoreCase = true)

        if (esComprobanteDirectoDeVenta && ventaId.isNotBlank() && sucursalId.isNotBlank()) {
            val ventaRef = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaId)
            batch.set(
                ventaRef,
                FacturacionContrato.actualizacionVentaEstadoFiscal(nuevoEstado),
                SetOptions.merge()
            )
        }

        try {
            batch.commit().await()
        } catch (e: Exception) {
            Log.e(TAG, "Error comiteando batch atómico fiscal doc $docId / venta $ventaId: ${e.message}", e)
            throw e
        }
    }

    /**
     * Envía todos los comprobantes pendientes o en trámite de forma secuencial.
     * R12/Auditoría: exitosos contiene SOLO comprobantes ACEPTADOS con constancia.
     * Comprobantes ENVIADO van a enTramite; rechazados van a requierenAtencion.
     */
    suspend fun enviarLotePendientes(farmaciaId: String): ReporteEnvioLote =
        loteHandler.enviarLotePendientes(farmaciaId) { fid, did -> enviarDocumento(fid, did) }

    private fun construirDevolucionSintetica(
        docModelo: FacturacionDocumento,
        v: com.app.administradorfarmadon.ventas.compartido.modelo.Venta
    ): com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta {
        val factorDesc = if (v.subtotal > 0.0) (v.total / v.subtotal).coerceAtLeast(0.0) else 1.0
        fun red2(x: Double) = kotlin.math.round(x * 100.0) / 100.0
        val itemsSint = v.items.map {
            val precioNeto = red2(it.precioUnitario * factorDesc)
            val montoLinea = red2(precioNeto * it.cantidad)
            val costoU = if (it.cantidad > 0) red2(it.costoTotalReal / it.cantidad.toDouble()) else 0.0
            com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucion(
                productoId = it.productoId,
                nombreProducto = it.nombreProducto,
                presentacionNombre = it.presentacionNombre,
                cantidad = it.cantidad,
                precioUnitario = precioNeto,
                monto = montoLinea,
                costoUnitarioReal = costoU,
                montoCosto = red2(it.costoTotalReal)
            )
        }
        return com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta(
            id = docModelo.devolucionId.ifBlank { "sint_${docModelo.id}" },
            ventaId = v.id,
            numeroVenta = v.numeroCompleto,
            serie = docModelo.serie,
            correlativo = docModelo.correlativo,
            numeroCompleto = docModelo.numeroCompleto,
            items = itemsSint,
            montoReembolso = docModelo.total,
            metodoReembolso = "EFECTIVO",
            motivo = docModelo.motivo.ifBlank { "ANULACIÓN TOTAL DE ${v.numeroCompleto}" },
            cajaSesionId = v.cajaSesionId,
            fechaMs = docModelo.fechaMs
        )
    }

    /**
     * Actualiza el estado fiscal de la farmacia en `facturacion_config/estado_actual` usando el contrato padre.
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
            Log.w(TAG, "No se pudo actualizar estado_actual fiscal: ${e.message}", e)
        }
    }
}
