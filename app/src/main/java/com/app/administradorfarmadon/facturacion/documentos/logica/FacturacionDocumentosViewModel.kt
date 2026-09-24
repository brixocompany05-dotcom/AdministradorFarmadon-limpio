package com.app.administradorfarmadon.facturacion.documentos.logica

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import com.app.administradorfarmadon.facturacion.documentos.datos.FacturacionDocumentosRepository
import com.app.administradorfarmadon.facturacion.envio.datos.FacturacionEnvioRepository
import com.app.administradorfarmadon.facturacion.envio.datos.ResultadoEnvioFiscal
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FacturacionDocumentosViewModel(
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
                        val docSeleccionadoActualizado = if (current.documentoSeleccionado != null) {
                            lista.firstOrNull { it.id == current.documentoSeleccionado.id } ?: current.documentoSeleccionado
                        } else null

                        current.copy(
                            cargando = false,
                            documentos = lista,
                            documentoSeleccionado = docSeleccionadoActualizado,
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

    fun seleccionarDocumento(doc: FacturacionDocumento?) {
        _uiState.update {
            it.copy(
                documentoSeleccionado = doc,
                ventaVinculada = null,
                cargandoVentaVinculada = doc != null && doc.ventaId.isNotBlank()
            )
        }
        if (doc != null && doc.ventaId.isNotBlank()) {
            cargarVentaVinculada(doc)
        }
    }

    private fun cargarVentaVinculada(doc: FacturacionDocumento) {
        viewModelScope.launch {
            val venta = docsRepository.obtenerVentaVinculada(farmaciaId, doc.sucursalId, doc.ventaId)
            _uiState.update {
                it.copy(
                    ventaVinculada = venta,
                    cargandoVentaVinculada = false
                )
            }
        }
    }

    fun solicitarConfirmacionEnvio(doc: FacturacionDocumento) {
        _uiState.update { it.copy(documentoAConfirmarEnvio = doc) }
    }

    fun cancelarConfirmacionEnvio() {
        _uiState.update { it.copy(documentoAConfirmarEnvio = null) }
    }

    fun solicitarConfirmacionLote() {
        _uiState.update { it.copy(mostrarDialogoConfirmarLote = true) }
    }

    fun cancelarConfirmacionLote() {
        _uiState.update { it.copy(mostrarDialogoConfirmarLote = false) }
    }

    fun cerrarDialogoResultadoLote() {
        _uiState.update { it.copy(resultadoLoteReciente = null) }
    }

    fun enviarDocumento(docId: String, onFallaRed: (() -> Unit)? = null) {
        if (docId.isBlank() || farmaciaId.isBlank()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    enviandoDocId = docId,
                    documentoAConfirmarEnvio = null,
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
                            mensajeExito = "Comprobante aceptado por SUNAT con CDR firmado."
                        )
                    }
                }
                is ResultadoEnvioFiscal.Rechazado -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            mensajeError = "Comprobante rechazado por SUNAT (número quemado): ${res.motivo}"
                        )
                    }
                }
                is ResultadoEnvioFiscal.Excepcion -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            mensajeError = "Excepción técnica en SUNAT: ${res.motivo}. La numeración no se quemó."
                        )
                    }
                }
                is ResultadoEnvioFiscal.Enviado -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            mensajeExito = "Comprobante en trámite ante SUNAT (ID: ${res.docIdProveedor}). Esperando CDR."
                        )
                    }
                }
                is ResultadoEnvioFiscal.FallaRed -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            mensajeError = "Sin conexión: el comprobante quedó en cola de contingencia para reintento automático."
                        )
                    }
                    onFallaRed?.invoke()
                }
                is ResultadoEnvioFiscal.Invalido -> {
                    _uiState.update {
                        it.copy(
                            enviandoDocId = null,
                            mensajeError = res.motivo
                        )
                    }
                }
            }
        }
    }

    fun enviarLotePendientes(onFallaRed: (() -> Unit)? = null) {
        if (farmaciaId.isBlank() || _uiState.value.enviandoLote) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    enviandoLote = true,
                    mostrarDialogoConfirmarLote = false,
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
                    resultadoLoteReciente = reporte,
                    mensajeExito = if (exitosos > 0) "Envío completado: $exitosos aceptados por SUNAT con CDR." else if (enTramite > 0) "$enTramite comprobantes quedaron en trámite." else null,
                    mensajeError = if (exitosos == 0 && fallidos > 0) "$fallidos comprobantes requieren atención." else null
                )
            }
            if (fallidos > 0) {
                onFallaRed?.invoke()
            }
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(mensajeExito = null, mensajeError = null, error = null) }
    }
}
