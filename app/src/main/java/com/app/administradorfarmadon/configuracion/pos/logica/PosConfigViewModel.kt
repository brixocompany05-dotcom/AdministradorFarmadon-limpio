package com.app.administradorfarmadon.configuracion.pos.logica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaMultisede
import com.app.administradorfarmadon.configuracion.metodospago.datos.SucursalCatalogo
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class PosConfigUiState(
    val cargando: Boolean = true,
    val guardando: Boolean = false,
    val sucursales: List<SucursalCatalogo> = emptyList(),
    val sucursalSeleccionadaId: String = "",
    val sucursalSeleccionadaNombre: String = "",
    // R1: configurar otra sede solo con puerta multi. Sin puerta, el selector
    // ni ofrece vecinas y el setter las ignora (imposibilidad, no error).
    val puedeElegirSede: Boolean = false,
    // Campos del formulario: NACEN VACÍOS. Nada pre-rellenado, nada decorativo:
    // lo que se ve escrito lo escribió el usuario o vino del servidor guardado.
    val maxPctStr: String = "",
    val maxMontoStr: String = "",
    val retiroMaxStr: String = "",
    val vueltoMaxStr: String = "",
    val entregaCiegaTurno: Boolean = false,
    val redondearEfectivo: Boolean = false,
    val copiasTicketStr: String = "",
    val pieTicket: String = "",
    val abrirCajonConEfectivo: Boolean = true,
    val exigirConfirmacionReceta: Boolean = false,
    val montoMinDocStr: String = "",
    // Devoluciones
    val plazoDevolucionDiasStr: String = "",
    // Topes avanzados de caja
    val ingresoMaxStr: String = "",
    val ajusteMaxStr: String = "",
    val retiroMaxDiarioStr: String = "",
    val fondoMaxStr: String = "",
    // Estado de permanencia en servidor
    val existeEnServidor: Boolean = false,
    val esBorrador: Boolean = true,
    val mostrarDialogoAplicarTodas: Boolean = false,
    val aplicandoATodas: Boolean = false,
    // Auditoría vigente
    val actualizadoPorNombre: String = "",
    val actualizadoPorRol: String = "",
    val actualizadoEnMs: Long = 0L,
    // Feedback
    val mensajeExito: String? = null,
    val error: String? = null
)

class PosConfigViewModel @JvmOverloads constructor(
    private val repository: PosConfigRepository = PosConfigRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PosConfigUiState())
    val uiState: StateFlow<PosConfigUiState> = _uiState.asStateFlow()

    private var configJob: Job? = null

    init {
        val actual = SessionManager.sucursalIdEfectiva.ifBlank { "principal" }
        val nombreInicial = SessionManager.sucursalNombre.ifBlank { "Sede" }
        _uiState.update {
            it.copy(
                sucursalSeleccionadaId = actual,
                sucursalSeleccionadaNombre = nombreInicial
            )
        }
        escucharConfiguracion(actual)
        cargarSucursales()
        viewModelScope.launch {
            val puerta = PuertaMultisede.puedeOperarMultisede()
            _uiState.update { it.copy(puedeElegirSede = puerta) }
            if (!puerta) {
                val sesion = SessionManager.sucursalIdEfectiva.ifBlank { "principal" }
                if (_uiState.value.sucursalSeleccionadaId != sesion) {
                    seleccionarSucursalForzada(sesion)
                }
            }
        }
    }

    private fun cargarSucursales() {
        viewModelScope.launch {
            repository.observarSucursales()
                .catch { e ->
                    _uiState.update { it.copy(error = "No se pudieron cargar las sucursales: ${e.message}") }
                }
                .collect { lista ->
                    val actual = SessionManager.sucursalIdEfectiva
                    val sucursalIdInicial = if (lista.any { it.id == actual }) actual else (lista.firstOrNull()?.id ?: "principal")
                    val sucursalNombreInicial = lista.firstOrNull { it.id == sucursalIdInicial }?.nombre
                        ?: SessionManager.sucursalNombre.ifBlank { "Sede" }

                    val cambioId = _uiState.value.sucursalSeleccionadaId != sucursalIdInicial
                    _uiState.update {
                        it.copy(
                            sucursales = lista,
                            sucursalSeleccionadaId = sucursalIdInicial,
                            sucursalSeleccionadaNombre = sucursalNombreInicial
                        )
                    }
                    if (cambioId) {
                        escucharConfiguracion(sucursalIdInicial)
                    }
                }
        }
    }

    fun seleccionarSucursal(id: String) {
        if (_uiState.value.sucursalSeleccionadaId == id) return
        // Sin puerta multi no hay camino a otra sede (ni siquiera programático).
        if (!_uiState.value.puedeElegirSede && id != SessionManager.sucursalIdEfectiva) return
        seleccionarSucursalForzada(id)
    }

    private fun seleccionarSucursalForzada(id: String) {
        val nombre = _uiState.value.sucursales.firstOrNull { it.id == id }?.nombre ?: id
        _uiState.update {
            it.copy(
                sucursalSeleccionadaId = id,
                sucursalSeleccionadaNombre = nombre,
                cargando = true,
                mensajeExito = null,
                error = null
            )
        }
        escucharConfiguracion(id)
    }

    private fun escucharConfiguracion(sucursalId: String) {
        configJob?.cancel()
        configJob = viewModelScope.launch {
            repository.observar(sucursalId)
                .catch { e ->
                    _uiState.update { it.copy(cargando = false, error = "Error al leer reglas de sede: ${e.message}") }
                }
                .collect { config ->
                    _uiState.update { current ->
                        // Sin documento guardado en el servidor: formulario VACÍO.
                        if (!config.existeEnServidor) {
                            current.copy(
                                cargando = false,
                                maxPctStr = "",
                                maxMontoStr = "",
                                retiroMaxStr = "",
                                vueltoMaxStr = "",
                                entregaCiegaTurno = false,
                                redondearEfectivo = false,
                                copiasTicketStr = "",
                                pieTicket = "",
                                abrirCajonConEfectivo = true,
                                exigirConfirmacionReceta = false,
                                montoMinDocStr = "",
                                plazoDevolucionDiasStr = "",
                                ingresoMaxStr = "",
                                ajusteMaxStr = "",
                                retiroMaxDiarioStr = "",
                                fondoMaxStr = "",
                                existeEnServidor = false,
                                esBorrador = true,
                                actualizadoPorNombre = "",
                                actualizadoPorRol = "",
                                actualizadoEnMs = 0L
                            )
                        } else {
                            current.copy(
                                cargando = false,
                                maxPctStr = if (config.descuento.maxPct % 1.0 == 0.0) config.descuento.maxPct.toInt().toString() else config.descuento.maxPct.toString(),
                                maxMontoStr = String.format(Locale.US, "%.2f", config.descuento.maxMonto),
                                retiroMaxStr = String.format(Locale.US, "%.2f", config.caja.retiroMax),
                                vueltoMaxStr = String.format(Locale.US, "%.2f", config.caja.vueltoMax),
                                entregaCiegaTurno = config.caja.entregaCiegaTurno,
                                redondearEfectivo = config.caja.redondearEfectivo,
                                copiasTicketStr = config.ticket.copias.toString(),
                                pieTicket = config.ticket.pie,
                                abrirCajonConEfectivo = config.ticket.abrirCajonConEfectivo,
                                exigirConfirmacionReceta = config.receta.exigirConfirmacion,
                                montoMinDocStr = String.format(Locale.US, "%.2f", config.documento.montoMinimoDocObligatorio),
                                plazoDevolucionDiasStr = if (config.devolucion.plazoDias > 0) config.devolucion.plazoDias.toString() else "0",
                                ingresoMaxStr = if (config.caja.ingresoMax > 0.0) String.format(Locale.US, "%.2f", config.caja.ingresoMax) else "",
                                ajusteMaxStr = if (config.caja.ajusteMax > 0.0) String.format(Locale.US, "%.2f", config.caja.ajusteMax) else "",
                                retiroMaxDiarioStr = if (config.caja.retiroMaxDiario > 0.0) String.format(Locale.US, "%.2f", config.caja.retiroMaxDiario) else "",
                                fondoMaxStr = if (config.caja.fondoMax > 0.0) String.format(Locale.US, "%.2f", config.caja.fondoMax) else "",
                                existeEnServidor = true,
                                esBorrador = config.esBorrador,
                                actualizadoPorNombre = config.actualizadoPorNombre,
                                actualizadoPorRol = config.actualizadoPorRol,
                                actualizadoEnMs = config.actualizadoEnMs
                            )
                        }
                    }
                }
        }
    }

    // Handlers de campos
    fun onMaxPctChange(v: String) = _uiState.update { it.copy(maxPctStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onMaxMontoChange(v: String) = _uiState.update { it.copy(maxMontoStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onRetiroMaxChange(v: String) = _uiState.update { it.copy(retiroMaxStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onVueltoMaxChange(v: String) = _uiState.update { it.copy(vueltoMaxStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onEntregaCiegaTurnoChange(v: Boolean) = _uiState.update { it.copy(entregaCiegaTurno = v) }
    fun onRedondearEfectivoChange(v: Boolean) = _uiState.update { it.copy(redondearEfectivo = v) }
    fun onCopiasTicketChange(v: String) = _uiState.update { it.copy(copiasTicketStr = PosConfigValidador.filtrarEntero(v, 1)) }
    fun onPieTicketChange(v: String) = _uiState.update { it.copy(pieTicket = v.take(80)) }
    fun onAbrirCajonConEfectivoChange(v: Boolean) = _uiState.update { it.copy(abrirCajonConEfectivo = v) }
    fun onExigirConfirmacionRecetaChange(v: Boolean) = _uiState.update { it.copy(exigirConfirmacionReceta = v) }
    fun onIngresoMaxChange(v: String) = _uiState.update { it.copy(ingresoMaxStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onAjusteMaxChange(v: String) = _uiState.update { it.copy(ajusteMaxStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onRetiroMaxDiarioChange(v: String) = _uiState.update { it.copy(retiroMaxDiarioStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onFondoMaxChange(v: String) = _uiState.update { it.copy(fondoMaxStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onMontoMinDocChange(v: String) = _uiState.update { it.copy(montoMinDocStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onPlazoDevolucionDiasChange(v: String) = _uiState.update { it.copy(plazoDevolucionDiasStr = PosConfigValidador.filtrarEntero(v, 3)) }

    fun guardarConfiguracion() {
        val s = _uiState.value
        if (s.guardando) return

        val resultadoValidacion = PosConfigValidador.validar(s, SessionManager.clienteIdGarantizado)
        val configAGuardar = when (resultadoValidacion) {
            is ResultadoValidacionPos.Valido -> resultadoValidacion.config
            is ResultadoValidacionPos.Error -> {
                _uiState.update { it.copy(error = resultadoValidacion.mensaje) }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(guardando = true, error = null, mensajeExito = null) }

            val uId = SessionManager.idCajera
            val uNombre = SessionManager.nombreUsuario.ifBlank { "Usuario" }
            val uRol = SessionManager.rol

            val resultado = repository.guardar(
                sucursalId = s.sucursalSeleccionadaId,
                config = configAGuardar,
                usuarioId = uId,
                usuarioNombre = uNombre,
                rolUsuario = uRol
            )

            resultado.onSuccess {
                _uiState.update {
                    it.copy(
                        guardando = false,
                        mensajeExito = "Reglas de POS guardadas correctamente para ${s.sucursalSeleccionadaNombre}."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        guardando = false,
                        error = "No se pudieron guardar las reglas: ${err.message}"
                    )
                }
            }
        }
    }

    fun abrirDialogoAplicarTodas() {
        _uiState.update { it.copy(mostrarDialogoAplicarTodas = true) }
    }

    fun cerrarDialogoAplicarTodas() {
        _uiState.update { it.copy(mostrarDialogoAplicarTodas = false) }
    }

    fun aplicarATodasLasSedes() {
        val s = _uiState.value
        val resultadoValidacion = PosConfigValidador.validar(s, SessionManager.clienteIdGarantizado)
        val configAGuardar = when (resultadoValidacion) {
            is ResultadoValidacionPos.Valido -> resultadoValidacion.config
            is ResultadoValidacionPos.Error -> {
                _uiState.update { it.copy(error = resultadoValidacion.mensaje) }
                return
            }
        }

        val uId = SessionManager.idCajera
        val uNombre = SessionManager.nombreUsuario.ifBlank { "Usuario" }
        val uRol = SessionManager.rol

        viewModelScope.launch {
            _uiState.update { it.copy(aplicandoATodas = true, mostrarDialogoAplicarTodas = false, error = null) }
            val res = repository.aplicarATodasLasSedes(configAGuardar, uId, uNombre, uRol)
            res.onSuccess { total ->
                _uiState.update {
                    it.copy(
                        aplicandoATodas = false,
                        mensajeExito = "Se aplicaron estas reglas exitosamente a las $total sedes registradas."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        aplicandoATodas = false,
                        error = "No se pudieron aplicar las reglas a todas las sedes. No se modificó ninguna sede. Reintenta. (${err.message})"
                    )
                }
            }
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(mensajeExito = null, error = null) }
    }
}
