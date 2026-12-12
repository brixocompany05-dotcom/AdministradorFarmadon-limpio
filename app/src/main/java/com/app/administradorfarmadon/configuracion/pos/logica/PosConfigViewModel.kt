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
    // Campos del formulario: nacen con los valores por defecto de la farmacia.
    // Los topes en 0 significan "sin límite"; el dueño los ajusta cuando quiera.
    val maxPctStr: String = "0",
    val maxMontoStr: String = "0.00",
    val retiroMaxStr: String = "0.00",
    val retiroMaxDiarioStr: String = "0.00",
    val redondearEfectivo: Boolean = false,
    val permitirPagoMixto: Boolean = true,
    val copiasTicketStr: String = "1",
    val pieTicket: String = "Gracias por su compra",
    val abrirCajonConEfectivo: Boolean = true,
    val exigirConfirmacionReceta: Boolean = true,
    val montoMinDocStr: String = "0.00",
    // Devoluciones
    val plazoDevolucionDiasStr: String = "0",
    val soloEmpaqueSelladoParaReingreso: Boolean = true,
    val bloquearReingresoCadenaFrio: Boolean = true,
    val bloquearDevolucionRecetaOControlados: Boolean = true,
    val permitirCambioProducto: Boolean = true,
    val permitirCambioMenorValorConVuelto: Boolean = true,
    val exigirAutorizacionEncargadoDev: Boolean = false,
    val montoTopeDevolucionSinAuthStr: String = "0.00",
    val preferirMismoMedioPagoDev: Boolean = true,
    // Estado de permanencia en servidor
    val existeEnServidor: Boolean = false,
    val esBorrador: Boolean = true,
    /** Última configuración leída o guardada, para saber si el formulario cambió. */
    val configOriginal: PosConfig? = null,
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
            val puerta = PuertaMultisede.puedeOperarConVariasSedes()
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
                        current.copy(
                            cargando = false,
                            maxPctStr = if (config.descuento.maxPct % 1.0 == 0.0) config.descuento.maxPct.toInt().toString() else config.descuento.maxPct.toString(),
                            maxMontoStr = String.format(Locale.US, "%.2f", config.descuento.maxMonto),
                            retiroMaxStr = String.format(Locale.US, "%.2f", config.caja.retiroMax),
                            retiroMaxDiarioStr = String.format(Locale.US, "%.2f", config.caja.retiroMaxDiario),
                            redondearEfectivo = config.caja.redondearEfectivo,
                            permitirPagoMixto = config.pagos.permitirPagoMixto,
                            copiasTicketStr = config.ticket.copias.toString(),
                            pieTicket = config.ticket.pie,
                            abrirCajonConEfectivo = config.ticket.abrirCajonConEfectivo,
                            exigirConfirmacionReceta = config.receta.exigirConfirmacion,
                            montoMinDocStr = String.format(Locale.US, "%.2f", config.documento.montoMinimoDocObligatorio),
                            plazoDevolucionDiasStr = if (config.devolucion.plazoDias > 0) config.devolucion.plazoDias.toString() else "0",
                            soloEmpaqueSelladoParaReingreso = config.devolucion.soloEmpaqueSelladoParaReingreso,
                            bloquearReingresoCadenaFrio = config.devolucion.bloquearReingresoCadenaFrio,
                            bloquearDevolucionRecetaOControlados = config.devolucion.bloquearDevolucionRecetaOControlados,
                            permitirCambioProducto = config.devolucion.permitirCambioProducto,
                            permitirCambioMenorValorConVuelto = config.devolucion.permitirCambioMenorValorConVuelto,
                            exigirAutorizacionEncargadoDev = config.devolucion.exigirAutorizacionEncargado,
                            montoTopeDevolucionSinAuthStr = String.format(Locale.US, "%.2f", config.devolucion.montoTopeSinAutorizacion),
                            preferirMismoMedioPagoDev = config.devolucion.preferirMismoMedioPago,
                            existeEnServidor = config.existeEnServidor,
                            esBorrador = config.esBorrador,
                            configOriginal = config,
                            actualizadoPorNombre = config.actualizadoPorNombre,
                            actualizadoPorRol = config.actualizadoPorRol,
                            actualizadoEnMs = config.actualizadoEnMs
                        )
                    }
                }
        }
    }

    // Handlers de campos
    fun onMaxPctChange(v: String) = _uiState.update { it.copy(maxPctStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onMaxMontoChange(v: String) = _uiState.update { it.copy(maxMontoStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onRetiroMaxChange(v: String) = _uiState.update { it.copy(retiroMaxStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onRetiroMaxDiarioChange(v: String) = _uiState.update { it.copy(retiroMaxDiarioStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onRedondearEfectivoChange(v: Boolean) = _uiState.update { it.copy(redondearEfectivo = v) }
    fun onPermitirPagoMixtoChange(v: Boolean) = _uiState.update { it.copy(permitirPagoMixto = v) }
    fun onCopiasTicketChange(v: String) = _uiState.update { it.copy(copiasTicketStr = PosConfigValidador.filtrarEntero(v, 1)) }
    fun onPieTicketChange(v: String) = _uiState.update { it.copy(pieTicket = v.take(80)) }
    fun onAbrirCajonConEfectivoChange(v: Boolean) = _uiState.update { it.copy(abrirCajonConEfectivo = v) }
    fun onExigirConfirmacionRecetaChange(v: Boolean) = _uiState.update { it.copy(exigirConfirmacionReceta = v) }
    fun onMontoMinDocChange(v: String) = _uiState.update { it.copy(montoMinDocStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onPlazoDevolucionDiasChange(v: String) = _uiState.update { it.copy(plazoDevolucionDiasStr = PosConfigValidador.filtrarEntero(v, 3)) }
    fun onSoloEmpaqueSelladoDevChange(v: Boolean) = _uiState.update { it.copy(soloEmpaqueSelladoParaReingreso = v) }
    fun onBloquearCadenaFrioDevChange(v: Boolean) = _uiState.update { it.copy(bloquearReingresoCadenaFrio = v) }
    fun onBloquearRecetaControladosDevChange(v: Boolean) = _uiState.update { it.copy(bloquearDevolucionRecetaOControlados = v) }
    fun onPermitirCambioProductoDevChange(v: Boolean) = _uiState.update { it.copy(permitirCambioProducto = v) }
    fun onPermitirCambioMenorValorDevChange(v: Boolean) = _uiState.update { it.copy(permitirCambioMenorValorConVuelto = v) }
    fun onExigirAutorizacionEncargadoDevChange(v: Boolean) = _uiState.update { it.copy(exigirAutorizacionEncargadoDev = v) }
    fun onMontoTopeDevolucionSinAuthChange(v: String) = _uiState.update { it.copy(montoTopeDevolucionSinAuthStr = PosConfigValidador.filtrarDecimal(v)) }
    fun onPreferirMismoMedioPagoDevChange(v: Boolean) = _uiState.update { it.copy(preferirMismoMedioPagoDev = v) }

    /**
     * Ajusta el tope de retiro en caja de una forma única y comprensible,
     * limpiando el tope diario legado si se elige "Sin límite".
     */
    fun seleccionarTopeRetiro(monto: Double) {
        val formateado = if (monto <= 0.0) "0.00" else String.format(Locale.US, "%.2f", monto)
        _uiState.update {
            it.copy(
                retiroMaxStr = formateado,
                retiroMaxDiarioStr = if (monto <= 0.0) "0.00" else it.retiroMaxDiarioStr
            )
        }
    }

    /** Ajusta copias de ticket en el rango válido (1..5) sin exigir teclado numérico. */
    fun ajustarCopiasTicket(delta: Int) {
        _uiState.update { actual ->
            val vigente = actual.copiasTicketStr.toIntOrNull() ?: 1
            val nuevo = (vigente + delta).coerceIn(1, 5)
            actual.copy(copiasTicketStr = nuevo.toString())
        }
    }

    /** Ajusta el porcentaje máximo de descuento por pasos enteros (0% = sin límite). */
    fun ajustarDescuentoPct(delta: Int) {
        _uiState.update { actual ->
            val vigente = actual.maxPctStr.toDoubleOrNull()?.toInt() ?: 0
            val nuevo = (vigente + delta).coerceIn(0, 100)
            actual.copy(maxPctStr = nuevo.toString())
        }
    }

    /** Define en un solo toque quién puede aprobar devoluciones sin confusión entre topes. */
    fun seleccionarAprobacionDevolucion(siempreEncargado: Boolean, topeSinEncargado: Double) {
        _uiState.update {
            it.copy(
                exigirAutorizacionEncargadoDev = siempreEncargado,
                montoTopeDevolucionSinAuthStr = if (siempreEncargado || topeSinEncargado <= 0.0) {
                    "0.00"
                } else {
                    String.format(Locale.US, "%.2f", topeSinEncargado)
                }
            )
        }
    }

    fun guardarConfiguracion() {
        val s = _uiState.value
        if (s.guardando) return
        // Sin cambios reales no se escribe ni se anuncia una acción que no ocurrió.
        if (!PosConfigValidador.hayCambios(s)) return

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
                        configOriginal = configAGuardar,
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
                        configOriginal = configAGuardar,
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
