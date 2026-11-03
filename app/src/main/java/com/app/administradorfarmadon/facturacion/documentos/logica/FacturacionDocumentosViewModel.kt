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
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel central de la bandeja de facturación electrónica.
 * Administra el estado reactivo bajo UDF y SSOT (R25), candados de concurrencia contra doble toque,
 * y desacoplamiento limpio de la UI respecto a workers de contingencia.
 */
class FacturacionDocumentosViewModel @JvmOverloads constructor(
    private val docsRepository: FacturacionDocumentosRepository = FacturacionDocumentosRepository(),
    private val configRepository: FacturacionConfigRepository = FacturacionConfigRepository(),
    private val envioRepository: FacturacionEnvioRepository = FacturacionEnvioRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(FacturacionDocumentosUiState())
    val uiState: StateFlow<FacturacionDocumentosUiState> = _uiState.asStateFlow()

    private val farmaciaId: String
        get() = SessionManager.clienteIdGarantizado

    init {
        recargarMetricasServidor()
        iniciarEscuchaDocumentos()
        cargarDatosComplementarios()
    }

    fun recargarMetricasServidor() {
        val fId = farmaciaId
        if (fId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val metricas = docsRepository.obtenerMetricasFiscales(fId)
                _uiState.update { it.copy(metricasServidor = metricas) }
            } catch (e: Exception) {
                Log.e("FacturacionDocsVM", "Error al obtener métricas fiscales agregadas del servidor: ${e.message}", e)
            }
        }
    }

    fun cargarMas() {
        val fId = farmaciaId
        if (fId.isBlank() || _uiState.value.cargandoMas || _uiState.value.finDeLista) return
        val docsActuales = _uiState.value.documentos
        val ultimoDoc = docsActuales.lastOrNull() ?: return

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(cargandoMas = true) }
            try {
                val siguientes = docsRepository.cargarSiguientePagina(fId, ultimoDoc.fechaMs, 50)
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
                Log.e("FacturacionDocsVM", "Error cargando más documentos: ${e.message}", e)
                _uiState.update { it.copy(cargandoMas = false) }
            }
        }
    }

    private fun iniciarEscuchaDocumentos() {
        if (farmaciaId.isBlank()) {
            _uiState.update { it.copy(cargando = false, error = "No se encontró sesión de farmacia activa.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true) }
            docsRepository.observarDocumentos(farmaciaId, limite = 50)
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            error = "Error al conectar con la bandeja de facturación: ${e.message}"
                        )
                    }
                }
                .collect { lista ->
                    _uiState.update { current ->
                        current.copy(
                            cargando = false,
                            documentos = lista,
                            error = null
                        )
                    }
                    // Mantener las métricas globales del servidor sincronizadas al recibir nuevos comprobantes
                    recargarMetricasServidor()
                }
        }
    }

    private fun cargarDatosComplementarios() {
        if (farmaciaId.isBlank()) return

        viewModelScope.launch {
            configRepository.observarEmisor(farmaciaId)
                .catch { /* Falla tolerada en complementario */ }
                .collect { emisor ->
                    _uiState.update { it.copy(emisor = emisor) }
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
        _uiState.update { it.copy(filtroEstado = estado) }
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
        if (farmaciaId.isBlank() || _uiState.value.enviandoLote || _uiState.value.enviandoDocId != null) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    enviandoLote = true,
                    mensajeError = null,
                    mensajeExito = null
                )
            }
            val reporte = envioRepository.enviarLotePendientes(farmaciaId)
            val exitosos = reporte.exitosos.size
            val enTramite = reporte.enTramite.size
            val fallidos = reporte.requierenAtencion.size

            _uiState.update {
                it.copy(
                    enviandoLote = false,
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

    fun limpiarMensajes() {
        _uiState.update { it.copy(mensajeExito = null, mensajeError = null, error = null) }
    }
}
