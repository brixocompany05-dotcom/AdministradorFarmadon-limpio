package com.app.administradorfarmadon.configuracion.metodospago.logica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaMultisede
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel para la configuración de Métodos de Cobro y Pago con arquitectura Padre-Hijos (R25 / UDF).
 *
 * Mantiene un único `StateFlow<MetodosPagoUiState>` inmutable y actualiza el estado de manera
 * atómica con `_uiState.update { ... }`.
 */
class MetodosPagoViewModel @JvmOverloads constructor(
    private val repository: MetodosPagoRepository = MetodosPagoRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(MetodosPagoUiState())
    val uiState: StateFlow<MetodosPagoUiState> = _uiState.asStateFlow()

    private var jobSucursales: Job? = null
    private var jobMetodos: Job? = null

    init {
        val sesionSucursal = SessionManager.sucursalIdEfectiva
        val inicial = if (sesionSucursal.isBlank() || sesionSucursal == "todas") "principal" else sesionSucursal
        _uiState.update { it.copy(sucursalConfiguradaId = inicial) }

        viewModelScope.launch {
            val puedeMulti = PuertaMultisede.puedeOperarConVariasSedes()
            _uiState.update { current ->
                val sesionActiva = sesionSucursal.ifBlank { "principal" }
                val puedeMostrarVarias = puedeMulti && (current.sucursales.isEmpty() || current.sucursales.count { it.activa } > 1)
                val nuevoId = if (!puedeMostrarVarias && current.sucursalConfiguradaId != sesionActiva) {
                    sesionActiva
                } else {
                    current.sucursalConfiguradaId
                }
                current.copy(
                    puedeConfigurarMultisede = puedeMulti,
                    sucursalConfiguradaId = nuevoId
                )
            }
        }
        iniciarObservacionSucursales()
        iniciarObservacionMetodos(inicial)
    }

    private fun iniciarObservacionSucursales() {
        jobSucursales?.cancel()
        jobSucursales = viewModelScope.launch {
            repository.observarSucursales()
                .catch { e ->
                    _uiState.update {
                        it.copy(errorCarga = "No se pudieron cargar las sucursales: ${e.message ?: "error de red"}")
                    }
                }
                .collect { lista ->
                    _uiState.update { current ->
                        val actual = current.sucursalConfiguradaId
                        val necesitaFallback = actual != null && actual != "principal" && lista.isNotEmpty() && lista.none { it.id == actual }
                        val idValido = if (necesitaFallback) "principal" else actual
                        current.copy(
                            sucursales = lista,
                            errorCarga = null,
                            sucursalConfiguradaId = idValido
                        )
                    }
                }
        }
    }

    private fun iniciarObservacionMetodos(sucursalId: String) {
        jobMetodos?.cancel()
        _uiState.update { it.copy(cargando = true) }
        jobMetodos = viewModelScope.launch {
            repository.observarMetodosPago(sucursalId)
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            errorCarga = "No se pudieron cargar los métodos de pago: ${e.message ?: "error de red"}"
                        )
                    }
                }
                .collect { lista ->
                    _uiState.update { current ->
                        val selId = current.seleccionTipoId ?: TIPOS_PAGO_FIJOS.firstOrNull()?.id
                        val cuenta = lista.firstOrNull { it.tipoId == selId }
                        val datosFormulario = if (!current.hayCambiosFormulario) {
                            cuenta?.datos ?: emptyMap()
                        } else {
                            current.formularioDatos
                        }
                        current.copy(
                            instancias = lista,
                            seleccionTipoId = selId,
                            formularioDatos = datosFormulario,
                            cargando = false,
                            errorCarga = null
                        )
                    }
                }
        }
    }

    /** Reintenta la carga tras un fallo de red o permisos (R3: todo error tiene salida). */
    fun reintentarCarga() {
        _uiState.update { it.copy(errorCarga = null) }
        iniciarObservacionSucursales()
        iniciarObservacionMetodos(_uiState.value.sucursalConfiguradaId ?: "principal")
    }

    /** El administrador elige qué sucursal configurar. Cada una tiene sus propios métodos. */
    fun seleccionarSucursal(sucursalId: String) {
        val current = _uiState.value
        if (sucursalId == current.sucursalConfiguradaId) return
        if (!current.puedeConfigurarMultisede && sucursalId != SessionManager.sucursalIdEfectiva) return
        _uiState.update {
            it.copy(
                sucursalConfiguradaId = sucursalId,
                seleccionTipoId = null,
                procesandoId = null,
                mensajeError = null,
                mensajeExito = null,
                formularioDatos = emptyMap()
            )
        }
        iniciarObservacionMetodos(sucursalId)
    }

    fun seleccionarTipo(id: String) {
        _uiState.update { current ->
            val cuenta = current.instancias.firstOrNull { it.tipoId == id }
            current.copy(
                seleccionTipoId = id,
                formularioDatos = cuenta?.datos ?: emptyMap(),
                mensajeError = null,
                mensajeExito = null
            )
        }
    }

    fun limpiarSeleccion() {
        _uiState.update { it.copy(seleccionTipoId = null, formularioDatos = emptyMap()) }
    }

    /** Actualiza un campo en el formulario reactivo del UDF. */
    fun onFormularioDatoChanged(campoId: String, valor: String) {
        _uiState.update { current ->
            current.copy(
                formularioDatos = current.formularioDatos + (campoId to valor)
            )
        }
    }

    /** Guarda la configuración del formulario reactivo para la cuenta actual o una nueva. */
    fun guardarFormularioActual() {
        val current = _uiState.value
        val tipoId = current.seleccionTipoId ?: return
        val cuenta = current.cuentaActual
        if (cuenta != null) {
            guardarDatosInstancia(cuenta.id, current.formularioDatos)
        } else {
            agregarInstancia(tipoId, current.formularioDatos)
        }
    }

    fun agregarInstancia(tipoId: String, datos: Map<String, String>) {
        val current = _uiState.value
        if (current.procesandoId != null) return
        val sucursal = current.sucursalConfiguradaId ?: return
        val sucursalOrigen = sucursal
        val limpios = datos.mapValues { (_, v) -> v.trim() }

        // Regla de negocio: UNA sola cuenta por tipo de pago (Yape = una, Plin = una…).
        if (current.instancias.any { it.tipoId == tipoId }) {
            _uiState.update {
                it.copy(mensajeError = "Este tipo de pago ya tiene una cuenta registrada. Solo se permite una: edítala en vez de duplicarla.")
            }
            return
        }
        if (current.instancias.any { it.tipoId == tipoId && it.datos == limpios }) {
            _uiState.update {
                it.copy(mensajeError = "Ya existe una cuenta con estos datos en esta sucursal. No se duplica.")
            }
            return
        }

        _uiState.update {
            it.copy(
                procesandoId = "nueva-$tipoId",
                mensajeError = null,
                mensajeExito = null
            )
        }

        viewModelScope.launch {
            repository.agregarInstancia(sucursal, tipoId, limpios).fold(
                onSuccess = {
                    aplicarResultado(sucursalOrigen) { state ->
                        state.copy(
                            mensajeExito = "Cuenta agregada en ${state.nombreSucursal}",
                            formularioDatos = limpios
                        )
                    }
                },
                onFailure = { e ->
                    aplicarResultado(sucursalOrigen) { state ->
                        state.copy(mensajeError = e.message ?: "No se pudo agregar la cuenta.")
                    }
                }
            )
        }
    }

    /**
     * Tipos ÚNICOS (Efectivo, POS): no se crean cuentas. Encender = crear la
     * instancia única activa en la sucursal configurada; apagar = eliminarla.
     */
    fun setTipoUnicoActivo(tipoId: String, activo: Boolean) {
        val current = _uiState.value
        if (current.procesandoId != null) return
        val sucursal = current.sucursalConfiguradaId ?: return
        val sucursalOrigen = sucursal
        val nombre = TIPOS_PAGO_FIJOS.firstOrNull { it.id == tipoId }?.nombre ?: tipoId

        if (!activo) {
            val instancia = current.instancias.firstOrNull { it.tipoId == tipoId } ?: return
            _uiState.update {
                it.copy(
                    procesandoId = "unico-$tipoId",
                    mensajeError = null,
                    mensajeExito = null
                )
            }
            viewModelScope.launch {
                repository.eliminarInstancia(sucursal, instancia.id).fold(
                    onSuccess = {
                        aplicarResultado(sucursalOrigen) { state ->
                            state.copy(mensajeExito = "$nombre desactivado en ${state.nombreSucursal}")
                        }
                    },
                    onFailure = { e ->
                        aplicarResultado(sucursalOrigen) { state ->
                            state.copy(mensajeError = e.message ?: "No se pudo desactivar $nombre.")
                        }
                    }
                )
            }
            return
        }

        val instancia = current.instancias.firstOrNull { it.tipoId == tipoId }
        if (instancia != null) {
            if (instancia.activa) return
            setInstanciaActiva(instancia.id, true)
            return
        }

        _uiState.update {
            it.copy(
                procesandoId = "unico-$tipoId",
                mensajeError = null,
                mensajeExito = null
            )
        }
        viewModelScope.launch {
            repository.agregarInstancia(sucursal, tipoId, emptyMap()).fold(
                onSuccess = {
                    aplicarResultado(sucursalOrigen) { state ->
                        state.copy(mensajeExito = "$nombre activado en ${state.nombreSucursal}")
                    }
                },
                onFailure = { e ->
                    aplicarResultado(sucursalOrigen) { state ->
                        state.copy(mensajeError = e.message ?: "No se pudo activar $nombre.")
                    }
                }
            )
        }
    }

    fun setInstanciaActiva(id: String, activa: Boolean) {
        val current = _uiState.value
        if (current.procesandoId != null) return
        val sucursal = current.sucursalConfiguradaId ?: return
        val sucursalOrigen = sucursal

        _uiState.update {
            it.copy(
                procesandoId = "activa-$id",
                mensajeError = null,
                mensajeExito = null
            )
        }
        viewModelScope.launch {
            repository.setInstanciaActiva(sucursal, id, activa).fold(
                onSuccess = {
                    aplicarResultado(sucursalOrigen) { state ->
                        state.copy(
                            mensajeExito = if (activa) "Cuenta activada en ${state.nombreSucursal}" else "Cuenta desactivada en ${state.nombreSucursal}"
                        )
                    }
                },
                onFailure = { e ->
                    aplicarResultado(sucursalOrigen) { state ->
                        state.copy(mensajeError = e.message ?: "No se pudo actualizar la cuenta.")
                    }
                }
            )
        }
    }

    fun guardarDatosInstancia(id: String, datos: Map<String, String>) {
        val current = _uiState.value
        if (current.procesandoId != null) return
        val sucursal = current.sucursalConfiguradaId ?: return
        val sucursalOrigen = sucursal
        val limpios = datos.mapValues { (_, v) -> v.trim() }

        _uiState.update {
            it.copy(
                procesandoId = "datos-$id",
                mensajeError = null,
                mensajeExito = null
            )
        }
        viewModelScope.launch {
            repository.guardarDatosInstancia(sucursal, id, limpios).fold(
                onSuccess = {
                    aplicarResultado(sucursalOrigen) { state ->
                        state.copy(
                            mensajeExito = "Datos guardados en ${state.nombreSucursal}",
                            formularioDatos = limpios
                        )
                    }
                },
                onFailure = { e ->
                    aplicarResultado(sucursalOrigen) { state ->
                        state.copy(mensajeError = e.message ?: "No se pudieron guardar los datos.")
                    }
                }
            )
        }
    }

    fun eliminarInstancia(id: String) {
        val current = _uiState.value
        if (current.procesandoId != null) return
        val sucursal = current.sucursalConfiguradaId ?: return
        val sucursalOrigen = sucursal

        _uiState.update {
            it.copy(
                procesandoId = "eliminar-$id",
                mensajeError = null,
                mensajeExito = null
            )
        }
        viewModelScope.launch {
            repository.eliminarInstancia(sucursal, id).fold(
                onSuccess = {
                    aplicarResultado(sucursalOrigen) { state ->
                        state.copy(
                            mensajeExito = "Cuenta eliminada de ${state.nombreSucursal}",
                            formularioDatos = emptyMap()
                        )
                    }
                },
                onFailure = { e ->
                    aplicarResultado(sucursalOrigen) { state ->
                        state.copy(mensajeError = e.message ?: "No se pudo eliminar la cuenta.")
                    }
                }
            )
        }
    }

    private fun aplicarResultado(sucursalOrigen: String, actualizador: (MetodosPagoUiState) -> MetodosPagoUiState) {
        _uiState.update { current ->
            val libre = current.copy(procesandoId = null)
            if (libre.sucursalConfiguradaId != sucursalOrigen) {
                libre.copy(mensajeError = null, mensajeExito = null)
            } else {
                actualizador(libre)
            }
        }
    }

    fun limpiarFeedback() {
        _uiState.update { it.copy(mensajeError = null, mensajeExito = null) }
    }

    override fun onCleared() {
        jobSucursales?.cancel()
        jobMetodos?.cancel()
        super.onCleared()
    }
}
