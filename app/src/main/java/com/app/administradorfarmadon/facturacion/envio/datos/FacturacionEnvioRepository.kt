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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

        /**
         * Serializa los envíos fiscales dentro del proceso.
         *
         * El botón "Enviar pendientes" y el worker de contingencia pueden
         * dispararse a la vez sobre el mismo comprobante. Sin este candado
         * ambos llaman a `sendBill` con la misma numeración y APISUNAT
         * responde "Numeración repetida" (code 1033). Un solo envío a la vez
         * evita duplicados y conserva el documento ya creado.
         */
        private val mutexEnvio = Mutex()
    }

    private val bajaHandler = FacturacionBajaFiscalHandler(db, apisunatClient)
    private val loteHandler = FacturacionLoteHandler(db)

    /**
     * Procesa el envío o consulta de un documento fiscal a APISUNAT/SUNAT
     * ejecutando la máquina de estados estricta sin pérdida ni invención.
     */
    suspend fun enviarDocumento(farmaciaId: String, documentoId: String): ResultadoEnvioFiscal = withContext(Dispatchers.IO) {
        mutexEnvio.withLock {
            enviarDocumentoInterno(farmaciaId, documentoId, permitirAutoReemplazo = true)
        }
    }

    private suspend fun enviarDocumentoInterno(
        farmaciaId: String,
        documentoId: String,
        permitirAutoReemplazo: Boolean
    ): ResultadoEnvioFiscal {
        val inicioMs = HoraServidor.ahoraMs()

        // 1. Leer documento de Firestore primero para identificar su sucursal origen (R1)
        val docRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(documentoId)
        val docSnap = docRef.get().await()
        if (!docSnap.exists()) {
            return ResultadoEnvioFiscal.Invalido(documentoId, "El documento $documentoId no existe en la bandeja.")
        }

        val data = docSnap.data ?: emptyMap()
        val docSucursalId = (data["sucursalId"] as? String).orEmpty().ifBlank { "principal" }

        // 2. Obtener emisor fiscal específico de la sede (o credenciales de farmacia si la sede usa el mismo RUC)
        val emisor = configRepo.obtenerEmisorParaEnvio(farmaciaId, docSucursalId)
        if (emisor == null || !emisor.estaCompleta) {
            escribirEstadoFiscal(
                farmaciaId = farmaciaId,
                estadoTexto = "SIN_CONFIGURAR",
                conectado = false,
                ultimoError = "El emisor fiscal de esta sede no está configurado o verificado.",
                ultimoDocumento = null
            )
            return ResultadoEnvioFiscal.Invalido(
                documentoId,
                "El emisor fiscal de esta sede no está configurado o verificado. Configúralo en Emisor fiscal."
            )
        }
        val estadoActual = data["estadoEnvio"] as? String ?: FacturacionDocumento.ESTADO_PENDIENTE
        val numeroQuemado = data["numeroQuemado"] as? Boolean ?: false
        val reemplazadoPorDocId = (data["reemplazadoPorDocId"] as? String).orEmpty()
        val reemplazadoPorNumero = (data["reemplazadoPorNumero"] as? String).orEmpty()
        val reemplazaADocId = (data["reemplazaADocId"] as? String).orEmpty()
        val reemplazaANumero = (data["reemplazaANumero"] as? String).orEmpty()

        if (reemplazadoPorDocId.isNotBlank()) {
            return ResultadoEnvioFiscal.Rechazado(
                documentoId,
                "Este comprobante ya fue reemplazado automáticamente por $reemplazadoPorNumero.",
                numeroQuemado = true
            )
        }

        val serie = data["serie"] as? String ?: ""
        val correlativo = (data["correlativo"] as? Number)?.toLong() ?: 0L
        val total = (data["total"] as? Number)?.toDouble() ?: 0.0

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
            moduloOrigen = data["moduloOrigen"] as? String ?: "POS",
            monedaSimbolo = data["monedaSimbolo"] as? String ?: "S/",
            monedaCodigo = data["monedaCodigo"] as? String ?: "PEN",
            reemplazaADocId = reemplazaADocId,
            reemplazaANumero = reemplazaANumero,
            reemplazadoPorDocId = reemplazadoPorDocId,
            reemplazadoPorNumero = reemplazadoPorNumero
        )

        // Regla madre SUNAT: correlativo quemado jamás se reintenta (pero sí puede auto-reemplazarse 1 vez)
        if (numeroQuemado) {
            val motivoRechazo = data["motivo"] as? String ?: "Correlativo quemado por rechazo SUNAT"
            return intentarAutoReemplazoSiRechazado(
                farmaciaId = farmaciaId,
                docModelo = docModelo,
                resultado = ResultadoEnvioFiscal.Rechazado(
                    documentoId,
                    "SUNAT quemó esta serie y número. No se puede reintentar: $motivoRechazo",
                    numeroQuemado = true
                ),
                permitirAutoReemplazo = permitirAutoReemplazo
            )
        }

        if (estadoActual == FacturacionDocumento.ESTADO_ACEPTADO) {
            return ResultadoEnvioFiscal.Aceptado(
                documentoId,
                data["cdrUrl"] as? String ?: "",
                data["pdfUrl"] as? String ?: ""
            )
        }

        // Pre-guards de serie, correlativo y total antes de quemar o consultar
        if (serie.isBlank()) {
            return ResultadoEnvioFiscal.Invalido(documentoId, "Serie del comprobante no configurada o vacía")
        }
        if (correlativo <= 0L) {
            return ResultadoEnvioFiscal.Invalido(documentoId, "Correlativo del comprobante ($correlativo) inválido (debe ser > 0)")
        }
        if (total <= 0.0) {
            return ResultadoEnvioFiscal.Invalido(documentoId, "Total del comprobante (S/ $total) inválido (debe ser > 0)")
        }

        // Si ya existe un documentIdProveedor, el comprobante ya nació en APISUNAT:
        // se consulta su estado y NUNCA se vuelve a enviar. Reenviarlo produce
        // "Numeración repetida" (code 1033) y ensucia el estado fiscal.
        val docIdProvGuardado = (data["documentIdProveedor"] as? String).orEmpty().trim()
        if (docIdProvGuardado.isBlank() && estadoActual == FacturacionDocumento.ESTADO_ENVIADO) {
            return ResultadoEnvioFiscal.Invalido(
                documentoId,
                "Comprobante en estado ENVIADO sin identificador de proveedor para consultar."
            )
        }
        if (docIdProvGuardado.isNotBlank()) {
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
            val resConsulta = try {
                procesarResultadoEnvio(farmaciaId, docModelo, consulta, emisor, duracionMs, documentoId)
            } catch (e: Exception) {
                Log.e(TAG, "Falla crítica al persistir consulta fiscal del documento $documentoId: ${e.message}", e)
                return ResultadoEnvioFiscal.FallaRed(documentoId, "Error al persistir estado fiscal atómico: ${e.message}")
            }
            // Si APISUNAT ya cerró ese ticket con EXCEPCION, reconsultar getById nunca lo destraba:
            // intentar 1 reemplazo automático con el siguiente correlativo libre y payload corregido.
            if (resConsulta is ResultadoEnvioFiscal.Excepcion &&
                consulta is ApisunatResultado.Exito &&
                consulta.estadoSunat == "EXCEPCION"
            ) {
                return intentarAutoReemplazoSiRechazado(
                    farmaciaId = farmaciaId,
                    docModelo = docModelo,
                    resultado = ResultadoEnvioFiscal.Rechazado(
                        docId = documentoId,
                        motivo = resConsulta.motivo,
                        numeroQuemado = true
                    ),
                    permitirAutoReemplazo = permitirAutoReemplazo
                )
            }
            return intentarAutoReemplazoSiRechazado(farmaciaId, docModelo, resConsulta, permitirAutoReemplazo)
        }

        // 3. Ramificación según tipo de documento fiscal:
        val esBaja = docModelo.tipo.equals("COMUNICACION_BAJA", ignoreCase = true) ||
                docModelo.tipo.equals("BAJA", ignoreCase = true)

        if (esBaja) {
            return procesarComunicacionBaja(farmaciaId, emisor, docModelo, inicioMs)
        }

        // Obtener venta vinculada si existe
        var ventaVinculada = if (docModelo.ventaId.isNotBlank()) {
            docsRepo.obtenerVentaVinculada(farmaciaId, docModelo.sucursalId, docModelo.ventaId)
        } else null

        // Orden obligatorio SUNAT: una Nota de Crédito solo se envía cuando su comprobante origen ya fue aceptado.
        if (docModelo.tipo.equals("NOTA_CREDITO", ignoreCase = true) &&
            ventaVinculada != null &&
            ventaVinculada.estadoFiscal != FacturacionDocumento.ESTADO_ACEPTADO &&
            docModelo.ventaId.isNotBlank()
        ) {
            val origDocId = buscarDocumentoOrigenVigente(farmaciaId, docModelo.ventaId)
            if (origDocId != null && origDocId != documentoId) {
                enviarDocumentoInterno(farmaciaId, origDocId, permitirAutoReemplazo = true)
                ventaVinculada = docsRepo.obtenerVentaVinculada(farmaciaId, docModelo.sucursalId, docModelo.ventaId)
            }
            if (ventaVinculada != null && ventaVinculada.estadoFiscal != FacturacionDocumento.ESTADO_ACEPTADO) {
                val msgEspera = "El comprobante original aún no está aceptado en SUNAT; espera antes de enviar la Nota de Crédito."
                actualizarDocumentoYVenta(
                    farmaciaId = farmaciaId,
                    sucursalId = docModelo.sucursalId,
                    docId = documentoId,
                    ventaId = docModelo.ventaId,
                    tipoDocumento = docModelo.tipo,
                    nuevoEstado = FacturacionDocumento.ESTADO_PENDIENTE,
                    numeroQuemado = false,
                    ultimoError = msgEspera,
                    responseTimeMs = (HoraServidor.ahoraMs() - inicioMs).coerceAtLeast(0L)
                )
                return ResultadoEnvioFiscal.Excepcion(documentoId, msgEspera)
            }
        }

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
            return ResultadoEnvioFiscal.Invalido(documentoId, e.message ?: "Datos inválidos para comprobante")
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
            is ApisunatResultado.ErrorProveedor -> {
                // "Numeración repetida" no es una caída de conexión: el
                // comprobante ya existe en APISUNAT. Se conserva la conexión
                // estable y el documento queda para consulta, sin pintar un
                // error global falso en el panel.
                val duplicado = esNumeracionRepetida(resultadoHttp.mensaje)
                escribirEstadoFiscal(
                    farmaciaId = farmaciaId,
                    estadoTexto = if (duplicado) "ESTABLE" else "ERROR",
                    conectado = duplicado,
                    ultimoError = if (duplicado) null else resultadoHttp.mensaje,
                    ultimoDocumento = null
                )
            }
            is ApisunatResultado.FallaRed -> escribirEstadoFiscal(
                farmaciaId = farmaciaId,
                estadoTexto = "ERROR_RED",
                conectado = false,
                ultimoError = resultadoHttp.mensaje,
                ultimoDocumento = null
            )
        }
        val duracionMs = (HoraServidor.ahoraMs() - inicioMs).coerceAtLeast(0L)

        val resEnvio = try {
            procesarResultadoEnvio(farmaciaId, docModelo, resultadoHttp, emisor, duracionMs, documentoId)
        } catch (e: Exception) {
            Log.e(TAG, "Falla crítica al persistir resultado fiscal del documento $documentoId: ${e.message}", e)
            return ResultadoEnvioFiscal.FallaRed(documentoId, "Error al persistir estado fiscal atómico: ${e.message}")
        }
        return intentarAutoReemplazoSiRechazado(farmaciaId, docModelo, resEnvio, permitirAutoReemplazo)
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

        // Sincronizar estadoFiscal en la venta vinculada para BOLETA/FACTURA y también en anulación total por Nota de Crédito
        val idBaseAnul = docId.removePrefix("reemp_")
        val esComprobanteDirectoDeVenta = tipoDocumento.equals("BOLETA", ignoreCase = true) ||
                tipoDocumento.equals("FACTURA", ignoreCase = true)
        val esNotaCreditoAnulacionAceptada = idBaseAnul.startsWith("anul_") &&
                tipoDocumento.equals("NOTA_CREDITO", ignoreCase = true) &&
                nuevoEstado == FacturacionDocumento.ESTADO_ACEPTADO

        if (esComprobanteDirectoDeVenta && ventaId.isNotBlank() && sucursalId.isNotBlank()) {
            val ventaRef = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaId)
            batch.set(
                ventaRef,
                FacturacionContrato.actualizacionVentaEstadoFiscal(nuevoEstado),
                SetOptions.merge()
            )
        } else if (esNotaCreditoAnulacionAceptada) {
            val docOriginalId = idBaseAnul.removePrefix("anul_").ifBlank { ventaId }
            if (docOriginalId.isNotBlank()) {
                val origRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(docOriginalId)
                batch.set(
                    origRef,
                    FacturacionContrato.actualizacionDocumentoOriginalAnulado(
                        motivo = "Anulado con Nota de Crédito Electrónica"
                    ),
                    SetOptions.merge()
                )
            }
            if (ventaId.isNotBlank() && sucursalId.isNotBlank()) {
                val ventaRef = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaId)
                batch.set(
                    ventaRef,
                    FacturacionContrato.actualizacionVentaEstadoFiscal(FacturacionContrato.ESTADO_ANULADO),
                    SetOptions.merge()
                )
            }
        }

        try {
            batch.commit().await()
        } catch (e: Exception) {
            Log.e(TAG, "Error comiteando batch atómico fiscal doc $docId / venta $ventaId: ${e.message}", e)
            throw e
        }
    }

    /**
     * Envía los comprobantes pendientes o en trámite filtrados por [sucursalId] (R1).
     */
    suspend fun enviarLotePendientes(
        farmaciaId: String,
        sucursalId: String = "",
        onProgreso: (actual: Int, total: Int, numeroCompleto: String) -> Unit = { _, _, _ -> }
    ): ReporteEnvioLote =
        loteHandler.enviarLotePendientes(
            farmaciaId = farmaciaId,
            sucursalId = sucursalId,
            onProgreso = onProgreso
        ) { fid, did -> enviarDocumento(fid, did) }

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
     * Detecta el rechazo de APISUNAT por numeración ya existente (code 1033).
     * No es un fallo de red ni de conexión: el comprobante ya fue creado y
     * debe consultarse, nunca reenviarse.
     */
    private fun esNumeracionRepetida(mensaje: String): Boolean =
        mensaje.contains("Numeración repetida", ignoreCase = true) ||
            mensaje.contains("code=1033", ignoreCase = true) ||
            mensaje.contains("\"code\":1033", ignoreCase = true)

    private fun esErrorDatosClienteIrrecuperable(motivo: String): Boolean {
        val m = motivo.lowercase()
        return m.contains("2010") ||
            m.contains("ruc") && (m.contains("baja") || m.contains("no existe") || m.contains("inhabilit")) ||
            m.contains("dni") && m.contains("inválid")
    }

    private suspend fun buscarDocumentoOrigenVigente(farmaciaId: String, ventaId: String): String? {
        return try {
            val snap = FarmadonPaths.facturacionDocumentos(db, farmaciaId)
                .whereEqualTo("ventaId", ventaId)
                .get()
                .await()
            val candidatos = snap.documents.filter { d ->
                val tipo = (d.getString("tipo") ?: "").uppercase()
                (tipo == "BOLETA" || tipo == "FACTURA") &&
                    d.getString("reemplazadoPorDocId").orEmpty().isBlank()
            }
            candidatos.firstOrNull { it.getString("estadoEnvio") == FacturacionDocumento.ESTADO_ACEPTADO }?.id
                ?: candidatos.firstOrNull()?.id
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun intentarAutoReemplazoSiRechazado(
        farmaciaId: String,
        docModelo: FacturacionDocumento,
        resultado: ResultadoEnvioFiscal,
        permitirAutoReemplazo: Boolean
    ): ResultadoEnvioFiscal {
        if (!permitirAutoReemplazo || resultado !is ResultadoEnvioFiscal.Rechazado || !resultado.numeroQuemado) {
            return resultado
        }
        if (docModelo.reemplazaADocId.isNotBlank() || docModelo.id.startsWith("reemp_")) {
            return resultado
        }
        if (esErrorDatosClienteIrrecuperable(resultado.motivo)) {
            return resultado
        }
        val nuevoDocId = try {
            reemplazarDocumentoQuemadoAtomico(farmaciaId, docModelo)
        } catch (e: Exception) {
            Log.e(TAG, "Error reemplazando comprobante quemado ${docModelo.id}: ${e.message}", e)
            null
        } ?: return resultado

        return enviarDocumentoInterno(farmaciaId, nuevoDocId, permitirAutoReemplazo = false)
    }

    /**
     * Reemplaza atómicamente un comprobante rechazado/quemado asignando el siguiente
     * correlativo libre sin duplicar la venta, stock ni caja. Idempotente ante concurrencia.
     */
    private suspend fun reemplazarDocumentoQuemadoAtomico(
        farmaciaId: String,
        docModelo: FacturacionDocumento
    ): String? {
        val sucursalId = docModelo.sucursalId.ifBlank { "principal" }
        val oldDocRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(docModelo.id)
        val newDocId = "reemp_${docModelo.id}"
        val newDocRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(newDocId)
        val contadorRef = FarmadonPaths.contadores(db, farmaciaId, sucursalId).document("ventas")
        val sucursalRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
        val ventaRef = if (docModelo.ventaId.isNotBlank()) {
            FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(docModelo.ventaId)
        } else null
        val devRef = if (docModelo.devolucionId.isNotBlank()) {
            FarmadonPaths.devoluciones(db, farmaciaId, sucursalId).document(docModelo.devolucionId)
        } else null

        val ahoraMs = HoraServidor.ahoraMs()

        return db.runTransaction { tx ->
            // 1. TODAS LAS LECTURAS PRIMERO (09-blindaje-concurrencia)
            val oldSnap = tx.get(oldDocRef)
            val newSnap = tx.get(newDocRef)
            val contadorSnap = tx.get(contadorRef)
            val sucursalSnap = tx.get(sucursalRef)
            val ventaSnap = ventaRef?.let { tx.get(it) }
            val devSnap = devRef?.let { tx.get(it) }

            if (!oldSnap.exists()) return@runTransaction null
            val existente = oldSnap.getString("reemplazadoPorDocId").orEmpty()
            if (existente.isNotBlank()) return@runTransaction existente
            if (newSnap.exists()) return@runTransaction newDocId

            val tipoUpper = docModelo.tipo.uppercase()
            val (serie, campoContador) = when (tipoUpper) {
                "FACTURA" -> {
                    val s = sucursalSnap.getString("serieFactura")?.trim().orEmpty().ifBlank { docModelo.serie }
                    s to "ultimaFactura"
                }
                "NOTA_CREDITO" -> {
                    val esFac = docModelo.serie.startsWith("F", ignoreCase = true)
                    val s = sucursalSnap.getString(
                        if (esFac) "serieNotaCreditoFactura" else "serieNotaCreditoBoleta"
                    )?.trim().orEmpty().ifBlank { docModelo.serie }
                    s to if (esFac) "ultimaNcFactura" else "ultimaNcBoleta"
                }
                else -> {
                    val s = sucursalSnap.getString("serieBoleta")?.trim().orEmpty().ifBlank { docModelo.serie }
                    s to "ultimaBoleta"
                }
            }

            val ultimo = (contadorSnap.get(campoContador) as? Number)?.toLong() ?: 0L
            val nuevoCorrelativo = ultimo + 1L
            val nuevoNumCompleto = "$serie-${nuevoCorrelativo.toString().padStart(8, '0')}"

            // 2. TODAS LAS ESCRITURAS ATÓMICAS
            tx.set(contadorRef, mapOf(campoContador to nuevoCorrelativo), SetOptions.merge())
            tx.set(
                oldDocRef,
                FacturacionContrato.actualizacionDocumentoReemplazado(
                    reemplazadoPorDocId = newDocId,
                    reemplazadoPorNumero = nuevoNumCompleto
                ),
                SetOptions.merge()
            )
            tx.set(
                newDocRef,
                FacturacionContrato.documentoFiscal(
                    id = newDocId,
                    tipoDocumento = tipoUpper,
                    serie = serie,
                    correlativo = nuevoCorrelativo,
                    ventaId = docModelo.ventaId,
                    clienteNombre = docModelo.clienteNombre,
                    clienteDocumento = docModelo.clienteNumeroDoc,
                    total = docModelo.total,
                    monedaSimbolo = docModelo.monedaSimbolo.ifBlank { "S/" },
                    monedaCodigo = docModelo.monedaCodigo.ifBlank { "PEN" },
                    estadoEnvio = FacturacionContrato.ESTADO_PENDIENTE,
                    fechaMs = ahoraMs,
                    sucursalId = sucursalId,
                    devolucionId = docModelo.devolucionId,
                    motivo = docModelo.motivo,
                    moduloOrigen = docModelo.moduloOrigen,
                    numeroCompleto = nuevoNumCompleto,
                    clienteTipoDoc = docModelo.clienteTipoDoc,
                    reemplazaADocId = docModelo.id,
                    reemplazaANumero = docModelo.numeroCompleto
                )
            )

            if (ventaRef != null && ventaSnap != null && ventaSnap.exists()) {
                if (tipoUpper == "BOLETA" || tipoUpper == "FACTURA") {
                    tx.update(
                        ventaRef,
                        mapOf(
                            "serie" to serie,
                            "correlativo" to nuevoCorrelativo,
                            "numeroCompleto" to nuevoNumCompleto,
                            "estadoFiscal" to FacturacionContrato.ESTADO_PENDIENTE
                        )
                    )
                } else if (tipoUpper == "NOTA_CREDITO" && docModelo.id.startsWith("anul_")) {
                    tx.update(ventaRef, mapOf("numeroNotaCredito" to nuevoNumCompleto))
                }
            }
            if (devRef != null && devSnap != null && devSnap.exists() && tipoUpper == "NOTA_CREDITO") {
                tx.update(
                    devRef,
                    mapOf(
                        "serie" to serie,
                        "correlativo" to nuevoCorrelativo,
                        "numeroCompleto" to nuevoNumCompleto,
                        "estadoFiscal" to FacturacionContrato.ESTADO_PENDIENTE
                    )
                )
            }

            newDocId
        }.await()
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
