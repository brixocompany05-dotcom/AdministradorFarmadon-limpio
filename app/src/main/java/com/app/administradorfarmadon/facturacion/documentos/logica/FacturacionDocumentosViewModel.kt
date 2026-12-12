package com.app.administradorfarmadon.facturacion.documentos.logica

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import com.app.administradorfarmadon.facturacion.documentos.datos.FacturacionDocumentosRepository
import com.app.administradorfarmadon.facturacion.envio.datos.FacturacionEnvioRepository
import com.app.administradorfarmadon.facturacion.envio.datos.ResultadoEnvioFiscal
import com.app.administradorfarmadon.facturacion.envio.worker.FacturacionEnvioWorker
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel central de la bandeja de facturación electrónica.
 * Administra el estado reactivo bajo UDF y SSOT (R25), aislamiento estricto por sucursal activa (R1),
 * candados de concurrencia contra doble toque, y transmisión / anulación fiscal ante SUNAT.
 */
class FacturacionDocumentosViewModel @JvmOverloads constructor(
    private val docsRepository: FacturacionDocumentosRepository = FacturacionDocumentosRepository(),
    private val configRepository: FacturacionConfigRepository = FacturacionConfigRepository(),
    private val envioRepository: FacturacionEnvioRepository = FacturacionEnvioRepository(),
    private val ventasRepository: VentasRepository = VentasRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(FacturacionDocumentosUiState())
    val uiState: StateFlow<FacturacionDocumentosUiState> = _uiState.asStateFlow()

    private var observacionSedeJob: Job? = null

    private val farmaciaId: String
        get() = SessionManager.clienteIdGarantizado

    private val sucursalActivaId: String
        get() = _uiState.value.sucursalActivaId.ifBlank {
            SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId.ifBlank { "principal" } }
        }

    init {
        observarCambiosDeSede()
    }

    private fun observarCambiosDeSede() {
        viewModelScope.launch {
            combine(SessionManager.sucursalFlow, SessionManager.sessionEpoch) { sucursal, epoch ->
                val sede = sucursal.ifBlank { SessionManager.sucursalIdEfectiva.ifBlank { "principal" } }
                sede to epoch
            }
                .distinctUntilChanged()
                .collect { (sedeActiva, _) ->
                    recargarParaSede(sedeActiva)
                }
        }
    }

    private fun recargarParaSede(sedeActiva: String) {
        observacionSedeJob?.cancel()

        val pestanaConservada = _uiState.value.pestanaActual
        val nombreSede = SessionManager.sucursalNombre.ifBlank {
            if (sedeActiva.equals("principal", ignoreCase = true)) "Sede principal" else sedeActiva
        }

        // Reinicio total del estado al cambiar de sede para impedir fuga visual entre sucursales (R1).
        _uiState.value = FacturacionDocumentosUiState(
            cargando = true,
            pestanaActual = pestanaConservada,
            sucursalActivaId = sedeActiva,
            sucursalActivaNombre = nombreSede
        )

        val fId = farmaciaId
        if (fId.isBlank()) {
            _uiState.update {
                it.copy(
                    cargando = false,
                    error = "No se encontró sesión de farmacia activa."
                )
            }
            return
        }

        observacionSedeJob = viewModelScope.launch {
            // 1. Métricas iniciales de la sede
            launch(Dispatchers.IO) {
                try {
                    val metricas = docsRepository.obtenerMetricasFiscales(fId, sedeActiva)
                    _uiState.update { it.copy(metricasServidor = metricas) }
                } catch (e: Exception) {
                    Log.e("FacturacionDocsVM", "Error al obtener métricas fiscales ($sedeActiva): ${e.message}", e)
                }
            }

            // 2. Escucha viva de documentos fiscales filtrada estrictamente por sede (R1, R8)
            launch {
                docsRepository.observarDocumentos(fId, sucursalId = sedeActiva, limite = 50)
                    .catch { e ->
                        _uiState.update {
                            it.copy(
                                cargando = false,
                                error = "Error al conectar con la bandeja de facturación: ${e.message}"
                            )
                        }
                    }
                    .collect { lista ->
                        var docAAutoseleccionar: FacturacionDocumento? = null
                        _uiState.update { current ->
                            docAAutoseleccionar = null
                            val sigueExistiendo = current.documentoSeleccionadoId != null &&
                                lista.any { it.id == current.documentoSeleccionadoId }
                            val seleccionadoId = if (sigueExistiendo) current.documentoSeleccionadoId else null
                            current.copy(
                                cargando = false,
                                documentos = lista,
                                documentoSeleccionadoId = seleccionadoId,
                                ventaVinculada = if (sigueExistiendo) current.ventaVinculada else null,
                                cargandoVentaVinculada = false,
                                error = null
                            )
                        }
                        docAAutoseleccionar?.let { doc ->
                            if (doc.ventaId.isNotBlank()) {
                                cargarVentaVinculada(doc)
                            }
                        }
                        recargarMetricasServidor()
                    }
            }

            // 3. Emisor fiscal exclusivo de la sede activa
            launch {
                configRepository.observarEmisor(fId, sedeActiva)
                    .catch { /* Falla tolerada en complementario */ }
                    .collect { emisor ->
                        _uiState.update { it.copy(emisor = emisor) }
                    }
            }
        }
    }

    fun recargarMetricasServidor() {
        val fId = farmaciaId
        val sId = sucursalActivaId
        if (fId.isBlank() || sId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val metricas = docsRepository.obtenerMetricasFiscales(fId, sId)
                _uiState.update { it.copy(metricasServidor = metricas) }
            } catch (e: Exception) {
                Log.e("FacturacionDocsVM", "Error al obtener métricas fiscales agregadas ($sId): ${e.message}", e)
            }
        }
    }

    fun cargarMas() {
        val fId = farmaciaId
        val sId = sucursalActivaId
        if (fId.isBlank() || sId.isBlank() || _uiState.value.cargandoMas || _uiState.value.finDeLista) return
        val docsActuales = _uiState.value.documentos
        val ultimoDoc = docsActuales.lastOrNull() ?: return

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(cargandoMas = true) }
            try {
                val siguientes = docsRepository.cargarSiguientePagina(fId, sId, ultimoDoc.fechaMs, 50)
                _uiState.update { current ->
                    if (siguientes.isEmpty()) {
                        current.copy(cargandoMas = false, finDeLista = true)
                    } else {
                        val idsExistentes = current.documentos.map { it.id }.toSet()
                        val nuevos = siguientes.filter { it.id !in idsExistentes }
                        current.copy(
                            cargandoMas = false,
                            documentos = current.documentos + nuevos,
                            finDeLista = siguientes.size < 50
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("FacturacionDocsVM", "Error cargando más documentos ($sId): ${e.message}", e)
                _uiState.update { it.copy(cargandoMas = false) }
            }
        }
    }

    fun setPestanaActual(index: Int) {
        _uiState.update { it.copy(pestanaActual = index) }
    }

    fun setPestana(index: Int) = setPestanaActual(index)
    fun cerrarReporteLote() = cerrarDialogoResultadoLote()
    fun cerrarDetalle() = seleccionarDocumento(null)

    fun setFiltroEstado(estado: String) {
        var nuevoDocParaCargar: FacturacionDocumento? = null
        _uiState.update { current ->
            nuevoDocParaCargar = null
            val actualizado = current.copy(filtroEstado = estado)
            val filtrados = actualizado.documentosFiltrados
            val sigueVisible = actualizado.documentoSeleccionadoId != null &&
                filtrados.any { it.id == actualizado.documentoSeleccionadoId }
            if (sigueVisible) {
                actualizado
            } else {
                actualizado.copy(
                    documentoSeleccionadoId = null,
                    ventaVinculada = null,
                    cargandoVentaVinculada = false
                )
            }
        }
        nuevoDocParaCargar?.let { doc ->
            if (doc.ventaId.isNotBlank()) {
                cargarVentaVinculada(doc)
            }
        }
    }

    /**
     * Refresca únicamente la bandeja activa: comprobantes recientes, métricas del servidor,
     * emisor fiscal de la sede y venta asociada al comprobante seleccionado.
     */
    fun refrescarBandeja() {
        val fId = farmaciaId
        val sId = sucursalActivaId
        if (fId.isBlank() || sId.isBlank() || _uiState.value.sincronizando) return

        viewModelScope.launch {
            _uiState.update { it.copy(sincronizando = true, error = null) }
            try {
                val recientes = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    docsRepository.obtenerDocumentosRecientes(fId, sId, limite = 50)
                }
                val metricas = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    docsRepository.obtenerMetricasFiscales(fId, sId)
                }
                val emisorActualizado = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    try {
                        configRepository.obtenerEmisor(fId, sId)
                    } catch (_: Exception) {
                        null
                    }
                }

                var docSeleccionadoActual: FacturacionDocumento? = null
                _uiState.update { current ->
                    val listaFinal = if (recientes.isNotEmpty() || current.documentos.isEmpty()) recientes else current.documentos
                    val sigueSeleccionado = current.documentoSeleccionadoId != null &&
                        listaFinal.any { it.id == current.documentoSeleccionadoId }
                    val seleccionadoId = when {
                        sigueSeleccionado -> current.documentoSeleccionadoId
                        listaFinal.isNotEmpty() -> listaFinal.first().id
                        else -> null
                    }
                    docSeleccionadoActual = listaFinal.find { it.id == seleccionadoId }
                    current.copy(
                        documentos = listaFinal,
                        metricasServidor = metricas,
                        emisor = emisorActualizado ?: current.emisor,
                        documentoSeleccionadoId = seleccionadoId,
                        sincronizando = false
                    )
                }
                docSeleccionadoActual?.let { doc ->
                    if (doc.ventaId.isNotBlank()) {
                        _uiState.update { it.copy(cargandoVentaVinculada = true) }
                        cargarVentaVinculada(doc)
                    }
                }
            } catch (e: Exception) {
                Log.e("FacturacionDocsVM", "Error al refrescar bandeja ($sId): ${e.message}", e)
                _uiState.update { it.copy(sincronizando = false) }
            }
        }
    }

    fun setFiltroFecha(fechaMs: Long?) {
        _uiState.update { it.copy(filtroFechaMs = fechaMs) }
    }

    fun setBusquedaTexto(texto: String) {
        _uiState.update { it.copy(busquedaTexto = texto) }
    }

    /**
     * Selecciona un comprobante fiscal para inspección de detalle y carga su venta asociada.
     * Almacena únicamente el [docId] bajo el modelo SSOT (R25).
     */
    fun seleccionarDocumento(doc: FacturacionDocumento?) {
        _uiState.update {
            it.copy(
                documentoSeleccionadoId = doc?.id,
                ventaVinculada = null,
                cargandoVentaVinculada = doc != null && doc.ventaId.isNotBlank()
            )
        }
        if (doc != null && doc.ventaId.isNotBlank()) {
            cargarVentaVinculada(doc)
        }
    }

    /**
     * Carga la venta asociada al comprobante fiscal desde Firestore.
     * Previene condiciones de carrera verificando que el comprobante siga seleccionado al responder.
     */
    private fun cargarVentaVinculada(doc: FacturacionDocumento) {
        viewModelScope.launch {
            val venta = docsRepository.obtenerVentaVinculada(farmaciaId, doc.sucursalId, doc.ventaId)
            _uiState.update { current ->
                if (current.documentoSeleccionadoId == doc.id) {
                    current.copy(
                        ventaVinculada = venta,
                        cargandoVentaVinculada = false
                    )
                } else {
                    current
                }
            }
        }
    }

    /**
     * Abre el modal de confirmación para el envío fiscal individual de un comprobante.
     */
    fun solicitarConfirmacionEnvio(doc: FacturacionDocumento) {
        _uiState.update { it.copy(documentoAConfirmarEnvioId = doc.id) }
    }

    /**
     * Cierra el modal de confirmación individual protegiendo contra cierres prematuros en pleno envío.
     */
    fun cancelarConfirmacionEnvio() {
        if (_uiState.value.enviandoDocId != null) return
        _uiState.update { it.copy(documentoAConfirmarEnvioId = null) }
    }

    /**
     * Abre el diálogo de confirmación para el envío en lote de todos los comprobantes pendientes.
     */
    fun solicitarConfirmacionLote() {
        _uiState.update { it.copy(mostrarDialogoConfirmarLote = true) }
    }

    /**
     * Cancela el diálogo de lote verificando que no haya transmisión en curso.
     */
    fun cancelarConfirmacionLote() {
        if (_uiState.value.enviandoLote) return
        _uiState.update { it.copy(mostrarDialogoConfirmarLote = false) }
    }

    /**
     * Cierra el diálogo con el resumen de la transmisión de comprobantes en lote.
     */
    fun cerrarDialogoResultadoLote() {
        _uiState.update { it.copy(resultadoLoteReciente = null) }
    }

    /**
     * Transmite un comprobante fiscal individual a SUNAT con candados estrictos contra doble toque (R25).
     * Encola en segundo plano el worker de contingencia ante fallas de red sin acoplar la UI a SessionManager.
     *
     * @param docId Identificador único del comprobante a transmitir.
     * @param context Contexto de Android opcional para registrar el WorkManager de reintento en contingencia.
     * @param onFallaRed Callback opcional invocado al presentarse fallo de red transitorio.
     */
    fun enviarDocumento(
        docId: String,
        context: Context? = null,
        onFallaRed: (() -> Unit)? = null
    ) {
        if (docId.isBlank() || farmaciaId.isBlank() || _uiState.value.enviandoDocId != null || _uiState.value.enviandoLote) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    enviandoDocId = docId,
                    mensajeError = null,
                    mensajeExito = null
                )
            }
            val res = envioRepository.enviarDocumento(farmaciaId, docId)
            when (res) {
                is ResultadoEnvioFiscal.Aceptado -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            documentoAConfirmarEnvioId = null,
                            mensajeExito = "Comprobante aceptado por SUNAT con CDR firmado."
                        )
                    }
                }
                is ResultadoEnvioFiscal.Rechazado -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            documentoAConfirmarEnvioId = null,
                            mensajeError = "Comprobante rechazado por SUNAT (número quemado): ${res.motivo}"
                        )
                    }
                }
                is ResultadoEnvioFiscal.Excepcion -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            documentoAConfirmarEnvioId = null,
                            mensajeError = "Excepción técnica en SUNAT: ${res.motivo}. La numeración no se quemó."
                        )
                    }
                }
                is ResultadoEnvioFiscal.Enviado -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            documentoAConfirmarEnvioId = null,
                            mensajeExito = "Comprobante en trámite ante SUNAT (ID: ${res.docIdProveedor}). Esperando CDR."
                        )
                    }
                }
                is ResultadoEnvioFiscal.FallaRed -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            documentoAConfirmarEnvioId = null,
                            mensajeError = "Sin conexión: el comprobante quedó en cola de contingencia para reintento automático."
                        )
                    }
                    context?.let { ctx ->
                        FacturacionEnvioWorker.encolarReintento(ctx.applicationContext, farmaciaId)
                    }
                    onFallaRed?.invoke()
                }
                is ResultadoEnvioFiscal.Invalido -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            documentoAConfirmarEnvioId = null,
                            mensajeError = res.motivo
                        )
                    }
                }
            }
        }
    }

    /**
     * Transmite de manera secuencial todos los comprobantes pendientes a SUNAT.
     * Posee candados estrictos contra ejecuciones paralelas o solapadas.
     * Mantiene el diálogo de confirmación abierto con estado de carga hasta finalizar la operación.
     *
     * @param context Contexto de Android opcional para registrar el WorkManager si quedan fallas de red.
     * @param onFallaRed Callback opcional invocado si se registran fallas de red durante el lote.
     */
    fun enviarLotePendientes(
        context: Context? = null,
        onFallaRed: (() -> Unit)? = null
    ) {
        if (farmaciaId.isBlank() || _uiState.value.enviandoLote || _uiState.value.enviandoDocId != null || _uiState.value.anulandoDocId != null) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    enviandoLote = true,
                    progresoLoteActual = 0,
                    progresoLoteTotal = 0,
                    progresoLoteNumero = "",
                    mensajeError = null,
                    mensajeExito = null
                )
            }
            val reporte = envioRepository.enviarLotePendientes(
                farmaciaId = farmaciaId,
                sucursalId = sucursalActivaId
            ) { actual, total, numero ->
                _uiState.update {
                    it.copy(
                        progresoLoteActual = actual,
                        progresoLoteTotal = total,
                        progresoLoteNumero = numero
                    )
                }
            }
            val exitosos = reporte.exitosos.size
            val enTramite = reporte.enTramite.size
            val fallidos = reporte.requierenAtencion.size

            _uiState.update {
                it.copy(
                    enviandoLote = false,
                    progresoLoteActual = 0,
                    progresoLoteTotal = 0,
                    progresoLoteNumero = "",
                    mostrarDialogoConfirmarLote = false,
                    resultadoLoteReciente = reporte,
                    mensajeExito = if (exitosos > 0) "Envío completado: $exitosos aceptados por SUNAT con CDR." else if (enTramite > 0) "$enTramite comprobantes quedaron en trámite." else null,
                    mensajeError = if (exitosos == 0 && fallidos > 0) "$fallidos comprobantes requieren atención." else null
                )
            }
            val tieneFallasRed = reporte.requierenAtencion.any { it.estado == "FALLA_RED" || it.estado == "EXCEPCIÓN" }
            if (tieneFallasRed) {
                context?.let { ctx ->
                    FacturacionEnvioWorker.encolarReintento(ctx.applicationContext, farmaciaId)
                }
                onFallaRed?.invoke()
            }
        }
    }

    /**
     * Ejecuta la anulación fiscal o emisión de Nota de Crédito Electrónica del comprobante [doc]
     * directamente desde Facturación Electrónica, devolviendo el stock si aplica y transmitiendo
     * el documento resultante ante APISUNAT/SUNAT.
     */
    fun anularComprobanteFiscal(
        doc: FacturacionDocumento,
        motivo: String,
        emitirNotaCredito: Boolean,
        context: Context? = null,
        onResultado: (exito: Boolean, mensaje: String) -> Unit = { _, _ -> }
    ) {
        if (farmaciaId.isBlank() ||
            _uiState.value.anulandoDocId != null ||
            _uiState.value.enviandoDocId != null ||
            _uiState.value.enviandoLote
        ) {
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    anulandoDocId = doc.id,
                    mensajeError = null,
                    mensajeExito = null
                )
            }

            val resTransaccion = ventasRepository.anularComprobanteDesdeFacturacion(
                doc = doc,
                motivo = motivo,
                emitirNotaCredito = emitirNotaCredito
            )

            val docGeneradoId = resTransaccion.getOrNull()
            if (resTransaccion.isFailure || docGeneradoId.isNullOrBlank()) {
                val msgError = resTransaccion.exceptionOrNull()?.message
                    ?: "No se pudo registrar la anulación fiscal del comprobante."
                _uiState.update {
                    it.copy(
                        anulandoDocId = null,
                        mensajeError = msgError
                    )
                }
                onResultado(false, msgError)
                return@launch
            }

            // Transmitir el documento de baja / Nota de Crédito generado a APISUNAT/SUNAT
            val resEnvio = envioRepository.enviarDocumento(farmaciaId, docGeneradoId)
            recargarMetricasServidor()

            when (resEnvio) {
                is ResultadoEnvioFiscal.Aceptado -> {
                    val etiqueta = if (emitirNotaCredito || doc.tipo.equals("FACTURA", ignoreCase = true)) {
                        "Nota de Crédito emitida y aceptada por SUNAT (${doc.numeroCompleto}). Stock actualizado."
                    } else {
                        "Anulación y Comunicación de Baja aceptadas por SUNAT (${doc.numeroCompleto})."
                    }
                    _uiState.update {
                        it.copy(
                            anulandoDocId = null,
                            mensajeExito = etiqueta
                        )
                    }
                    onResultado(true, etiqueta)
                }
                is ResultadoEnvioFiscal.Enviado -> {
                    val msg = "Documento registrado y en trámite ante SUNAT (ID: ${resEnvio.docIdProveedor})."
                    _uiState.update {
                        it.copy(
                            anulandoDocId = null,
                            mensajeExito = msg
                        )
                    }
                    onResultado(true, msg)
                }
                is ResultadoEnvioFiscal.FallaRed -> {
                    val msg = "Anulación guardada en caja/inventario; quedó en cola SUNAT por falta de conexión."
                    _uiState.update {
                        it.copy(
                            anulandoDocId = null,
                            mensajeExito = msg
                        )
                    }
                    context?.let { ctx ->
                        FacturacionEnvioWorker.encolarReintento(ctx.applicationContext, farmaciaId)
                    }
                    onResultado(true, msg)
                }
                is ResultadoEnvioFiscal.Rechazado -> {
                    val msg = "SUNAT rechazó la baja/NC: ${resEnvio.motivo}"
                    _uiState.update {
                        it.copy(
                            anulandoDocId = null,
                            mensajeError = msg
                        )
                    }
                    onResultado(false, msg)
                }
                is ResultadoEnvioFiscal.Excepcion -> {
                    val msg = "Excepción SUNAT al transmitir baja/NC: ${resEnvio.motivo}. Puedes reintentar desde Documentos."
                    _uiState.update {
                        it.copy(
                            anulandoDocId = null,
                            mensajeError = msg
                        )
                    }
                    onResultado(false, msg)
                }
                is ResultadoEnvioFiscal.Invalido -> {
                    val msg = "Documento de baja/NC inválido: ${resEnvio.motivo}"
                    _uiState.update {
                        it.copy(
                            anulandoDocId = null,
                            mensajeError = msg
                        )
                    }
                    onResultado(false, msg)
                }
            }
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(mensajeExito = null, mensajeError = null, error = null) }
    }
}
