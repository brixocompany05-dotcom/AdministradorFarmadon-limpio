package com.app.administradorfarmadon.ventas.cierrecaja.logica

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.ventas.cierrecaja.apertura.logica.GestorAperturaCaja
import com.app.administradorfarmadon.ventas.cierrecaja.arqueo.logica.CalculadoraArqueoPos
import com.app.administradorfarmadon.ventas.cierrecaja.cierre.logica.GestorCierreTurno
import com.app.administradorfarmadon.ventas.cierrecaja.historial.logica.GestorHistorialCaja
import com.app.administradorfarmadon.ventas.cierrecaja.movimientos.logica.GestorMovimientosCaja
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.DiagnosticoOperacionPos
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel orquestador del Cierre y Control de Caja (R4, R6, R8, R14).
 * Responsabilidad única: Coordinar las escuchas vivas de Firestore y delegar
 * la apertura, arqueo, movimientos, cierre e historial a sus gestores dedicados.
 */
class CierreCajaViewModel @JvmOverloads constructor(
    private val cajaRepository: CajaRepository = CajaRepository(),
    private val posConfigRepository: PosConfigRepository = PosConfigRepository(),
    private val ventasRepository: VentasRepository = VentasRepository(),
    private val gestorApertura: GestorAperturaCaja = GestorAperturaCaja(cajaRepository),
    private val gestorMovimientos: GestorMovimientosCaja = GestorMovimientosCaja(cajaRepository),
    private val gestorCierre: GestorCierreTurno = GestorCierreTurno(cajaRepository),
    private val gestorHistorial: GestorHistorialCaja = GestorHistorialCaja(cajaRepository),
    private val gestorReporteCierre: GestorReporteCierre = GestorReporteCierre(ventasRepository)
) : ViewModel() {

    companion object {
        private const val TAG = "CierreCajaViewModel"

        val DENOMINACIONES_BILLETES = CalculadoraArqueoPos.DENOMINACIONES_BILLETES
        val DENOMINACIONES_MONEDAS = CalculadoraArqueoPos.DENOMINACIONES_MONEDAS
    }

    private val _uiState = MutableStateFlow(CierreCajaUiState())
    val uiState: StateFlow<CierreCajaUiState> = _uiState.asStateFlow()

    private var jobMovimientos: Job? = null
    private var jobEstadoCaja: Job? = null
    private var jobHistorial: Job? = null
    private var jobDetalleHistorial: Job? = null
    private var jobPosConfig: Job? = null
    private var jobPausas: Job? = null
    private var sucursalObserverJob: Job? = null

    init {
        observarCambiosDeSucursal()
    }

    private fun observarCambiosDeSucursal() {
        sucursalObserverJob?.cancel()
        sucursalObserverJob = viewModelScope.launch {
            var ultimaSucursal: String? = null
            var ultimoCajero: String? = null
            combine(
                SessionManager.sucursalFlow,
                SessionManager.cajeroFlow
            ) { suc, caj -> suc to caj }
                .collect { (sucursal, cajero) ->
                    if (sucursal != ultimaSucursal || cajero != ultimoCajero) {
                        ultimaSucursal = sucursal
                        ultimoCajero = cajero
                        jobMovimientos?.cancel()
                        jobMovimientos = null
                        jobHistorial?.cancel()
                        jobHistorial = null
                        jobPosConfig?.cancel()
                        jobPosConfig = null
                        jobPausas?.cancel()
                        jobPausas = null
                        _uiState.update {
                            it.copy(
                                cargando = true,
                                estadoCaja = EstadoCaja(),
                                posConfig = PosConfig(),
                                movimientos = emptyList(),
                                historialSesiones = emptyList(),
                                conteoDenominaciones = emptyMap(),
                                error = null,
                                mensajeExito = null
                            )
                        }
                        iniciarObservacionEstadoCaja()
                        iniciarObservacionHistorial()
                        iniciarObservacionPosConfig(sucursal)
                        iniciarObservacionPausas()
                    }
                }
        }
    }

    private fun iniciarObservacionPosConfig(sucursalId: String) {
        jobPosConfig?.cancel()
        if (sucursalId.isBlank()) return
        jobPosConfig = viewModelScope.launch {
            posConfigRepository.observar(sucursalId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando posConfig: ${e.message}", e)
                    _uiState.update {
                        it.copy(error = "No se pudo leer la configuración del turno (${e.message ?: "sin conexión"}). Se mantiene conteo a ciegas por seguridad.")
                    }
                }
                .collect { config ->
                    _uiState.update { it.copy(posConfig = config) }
                }
        }
    }

    private fun iniciarObservacionHistorial() {
        jobHistorial?.cancel()
        jobHistorial = viewModelScope.launch {
            gestorHistorial.observarHistorial(50)
                .catch { e ->
                    Log.e(TAG, "Error escuchando historial de caja: ${e.message}", e)
                    if (_uiState.value.historialSesiones.isEmpty()) {
                        _uiState.update {
                            it.copy(error = "No se pudo cargar el historial de turnos (${e.message ?: "sin conexión"}). Reintenta al recuperar señal.")
                        }
                    }
                }
                .collect { historial ->
                    _uiState.update { it.copy(historialSesiones = historial) }
                }
        }
    }

    fun togglePestanaHistorial(mostrar: Boolean? = null) {
        _uiState.update { it.copy(pestanaHistorialActiva = mostrar ?: !it.pestanaHistorialActiva) }
    }

    fun cargarDetalleTurnoHistorial(sesionId: String, forzar: Boolean = false) {
        if (sesionId.isBlank()) return
        if (!forzar && _uiState.value.detalleTurnoHistorial.sesionId == sesionId && !_uiState.value.detalleTurnoHistorial.cargando) {
            return
        }
        jobDetalleHistorial?.cancel()
        jobDetalleHistorial = viewModelScope.launch {
            _uiState.update {
                it.copy(detalleTurnoHistorial = DetalleTurnoCerrado(sesionId = sesionId, cargando = true))
            }
            val res = cajaRepository.obtenerDetalleTurnoCerrado(sesionId)
            res.onSuccess { detalle ->
                _uiState.update { it.copy(detalleTurnoHistorial = detalle) }
            }.onFailure {
                _uiState.update {
                    it.copy(detalleTurnoHistorial = DetalleTurnoCerrado(sesionId = sesionId, cargando = false))
                }
            }
        }
    }

    fun setObservacionesTexto(texto: String) {
        _uiState.update { it.copy(observacionesTexto = texto) }
    }

    /** R8: al re-entrar a la pestaña se reanima la escucha si murió; botón REINTENTAR la invoca. */
    fun reconectar() {
        // Reinicia SOLO las escuchas muertas: una sana no se toca (sin
        // parpadeo ni re-suscripciones) y una caída por error transitorio
        // vuelve a escuchar sola al volver a la pestaña.
        if (jobEstadoCaja?.isActive != true) {
            iniciarObservacionEstadoCaja()
        }
        if (jobHistorial?.isActive != true) {
            iniciarObservacionHistorial()
        }
        if (jobPosConfig?.isActive != true) {
            iniciarObservacionPosConfig(SessionManager.sucursalIdEfectiva)
        }
        if (jobPausas?.isActive != true) {
            iniciarObservacionPausas()
        }
        val estadoActual = _uiState.value.estadoCaja
        if (jobMovimientos?.isActive != true &&
            estadoActual.estado == CajaSesion.ESTADO_ABIERTA &&
            estadoActual.sesionId.isNotBlank()
        ) {
            conectarMovimientosSesion(estadoActual.sesionId)
        }
        // El detalle del turno abierto en Historial se relee fresco al volver
        // a la pestaña: nunca queda la foto del momento en que se abrió.
        val sesionDetalle = _uiState.value.detalleTurnoHistorial.sesionId
        if (sesionDetalle.isNotBlank()) {
            cargarDetalleTurnoHistorial(sesionDetalle, forzar = true)
        }
    }

    private fun iniciarObservacionPausas() {
        jobPausas?.cancel()
        val cajeroId = SessionManager.idCajera
        jobPausas = viewModelScope.launch {
            ventasRepository.observarSuspendidas(cajeroId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando pausas para cierre: ${e.message}", e)
                }
                .collect { pausas ->
                    _uiState.update { it.copy(ventasEnPausa = pausas.size) }
                }
        }
    }

    private fun iniciarObservacionEstadoCaja() {
        jobEstadoCaja?.cancel()
        val cajeroId = SessionManager.idCajera
        jobEstadoCaja = viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            cajaRepository.observarEstadoCaja(cajeroId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando estado de caja: ${e.message}", e)
                    _uiState.update { it.copy(cargando = false, error = e.message) }
                }
                .collect { nuevoEstado ->
                    val estadoPrevio = _uiState.value

                    var cerrarDialogoCierre = false
                    var cerrarDialogoApertura = false
                    var cerrarDialogoMovimiento = false
                    var cerrarDialogoAjuste = false
                    var mensajeAviso: String? = null

                    if (estadoPrevio.mostrarDialogoConfirmarCierre && nuevoEstado.estado != CajaSesion.ESTADO_ABIERTA) {
                        cerrarDialogoCierre = true
                        mensajeAviso = "El turno de caja ya fue cerrado desde otra terminal."
                    }

                    if (estadoPrevio.mostrarDialogoApertura && nuevoEstado.estado == CajaSesion.ESTADO_ABIERTA) {
                        cerrarDialogoApertura = true
                        val responsable = nuevoEstado.abiertoPorNombre.ifBlank { "otro usuario" }
                        mensajeAviso = "La caja ya fue abierta por $responsable."
                    }

                    if (estadoPrevio.mostrarDialogoMovimiento && nuevoEstado.estado != CajaSesion.ESTADO_ABIERTA) {
                        cerrarDialogoMovimiento = true
                        if (mensajeAviso == null) {
                            mensajeAviso = "No se puede registrar movimientos porque la caja fue cerrada desde otra terminal."
                        }
                    }
                    if (estadoPrevio.mostrarDialogoAjusteCierre && nuevoEstado.estado != CajaSesion.ESTADO_ABIERTA) {
                        cerrarDialogoAjuste = true
                        if (mensajeAviso == null) {
                            mensajeAviso = "No se puede registrar ajustes porque la caja fue cerrada desde otra terminal."
                        }
                    }

                    val conteoLimpio = if (nuevoEstado.estado != CajaSesion.ESTADO_ABIERTA) emptyMap() else estadoPrevio.conteoDenominaciones

                    _uiState.update {
                        it.copy(
                            cargando = false,
                            estadoCaja = nuevoEstado,
                            mostrarDialogoConfirmarCierre = if (cerrarDialogoCierre) false else it.mostrarDialogoConfirmarCierre,
                            mostrarDialogoApertura = if (cerrarDialogoApertura) false else it.mostrarDialogoApertura,
                            mostrarDialogoMovimiento = if (cerrarDialogoMovimiento) false else it.mostrarDialogoMovimiento,
                            mostrarDialogoAjusteCierre = if (cerrarDialogoAjuste) false else it.mostrarDialogoAjusteCierre,
                            conteoDenominaciones = conteoLimpio,
                            error = mensajeAviso ?: it.error
                        )
                    }

                    if (nuevoEstado.estado == CajaSesion.ESTADO_ABIERTA && nuevoEstado.sesionId.isNotBlank()) {
                        conectarMovimientosSesion(nuevoEstado.sesionId)
                    } else {
                        jobMovimientos?.cancel()
                        jobMovimientos = null
                        _uiState.update { it.copy(movimientos = emptyList()) }
                    }
                }
        }
    }

    private fun conectarMovimientosSesion(sesionId: String) {
        jobMovimientos?.cancel()
        jobMovimientos = viewModelScope.launch {
            cajaRepository.observarMovimientosSesion(sesionId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando movimientos de sesión $sesionId: ${e.message}", e)
                }
                .collect { listaMovs ->
                    _uiState.update { it.copy(movimientos = listaMovs) }
                }
        }
    }

    // ───────────────────────────── APERTURA ─────────────────────────────

    fun abrirDialogoApertura() {
        if (_uiState.value.procesandoAccion) return
        val validacion = gestorApertura.validarPrecondiciones(_uiState.value.estadoCaja, 0.0)
        if (validacion.isFailure) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }
        _uiState.update { it.copy(mostrarDialogoApertura = true, error = null, mensajeExito = null) }
    }

    fun cerrarDialogoApertura() {
        _uiState.update { it.copy(mostrarDialogoApertura = false) }
    }

    fun abrirCaja(fondoInicial: Double) {
        val validacion = gestorApertura.validarPrecondiciones(_uiState.value.estadoCaja, fondoInicial)
        if (validacion.isFailure) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }
        if (_uiState.value.procesandoAccion) return

        viewModelScope.launch {
            _uiState.update { it.copy(procesandoAccion = true, error = null, mensajeExito = null) }
            val result = gestorApertura.abrirCaja(fondoInicial)
            result.onSuccess {
                val simApertura = try {
                    SessionManager.monedaSimbolo.ifBlank { "S/" }
                } catch (_: Exception) { "S/" }
                _uiState.update {
                    it.copy(
                        procesandoAccion = false,
                        mostrarDialogoApertura = false,
                        mensajeExito = "Caja abierta exitosamente con fondo inicial de $simApertura ${String.format(java.util.Locale.US, "%.2f", fondoInicial)}",
                        conteoDenominaciones = emptyMap()
                    )
                }
            }.onFailure { err ->
                if (CajaRepository.esAperturaYaResuelta(err)) {
                    _uiState.update {
                        it.copy(
                            procesandoAccion = false,
                            mostrarDialogoApertura = false,
                            mensajeExito = "Tu turno ya está abierto y listo para vender."
                        )
                    }
                } else {
                    val diag = DiagnosticoOperacionPos.analizar(err)
                    _uiState.update {
                        it.copy(
                            procesandoAccion = false,
                            mostrarDialogoConfirmarCierre = false,
                            error = diag.mensajeCompleto()
                        )
                    }
                }
            }
        }
    }

    // ───────────────────────────── MOVIMIENTOS Y AJUSTES ─────────────────────────────

    fun abrirDialogoMovimiento(tipo: String, montoSugerido: Double? = null) {
        if (_uiState.value.procesandoAccion) return
        val validacion = gestorMovimientos.validarMovimientoManual(_uiState.value.estadoCaja, tipo, 1.0, "Prueba", "")
        if (validacion.isFailure && validacion.exceptionOrNull() !is IllegalArgumentException) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }
        _uiState.update {
            it.copy(
                mostrarDialogoMovimiento = true,
                tipoMovimientoManual = tipo,
                montoSugeridoMovimiento = montoSugerido?.takeIf { m -> m > 0.0 },
                movimientoEditando = null,
                error = null,
                mensajeExito = null
            )
        }
    }

    fun abrirEditarMovimiento(movimiento: MovimientoCaja) {
        if (_uiState.value.procesandoAccion) return
        if (movimiento.metodoNombre == CuentaCorrienteContrato.NOMBRE_VISIBLE) {
            _uiState.update {
                it.copy(error = "Un abono de fiado no se edita desde caja: corrígelo desde Cuentas por cobrar.")
            }
            return
        }
        _uiState.update {
            it.copy(
                mostrarDialogoMovimiento = true,
                tipoMovimientoManual = movimiento.tipo,
                montoSugeridoMovimiento = kotlin.math.abs(movimiento.monto),
                movimientoEditando = movimiento,
                error = null,
                mensajeExito = null
            )
        }
    }

    fun cerrarDialogoMovimiento() {
        _uiState.update {
            it.copy(
                mostrarDialogoMovimiento = false,
                montoSugeridoMovimiento = null,
                movimientoEditando = null,
                error = null
            )
        }
    }

    fun registrarMovimientoManual(monto: Double, motivo: String, observacion: String = "", tipoEspecifico: String? = null) {
        val movEdit = _uiState.value.movimientoEditando
        if (movEdit != null) {
            if (_uiState.value.procesandoAccion) return
            viewModelScope.launch {
                _uiState.update { it.copy(procesandoAccion = true, error = null, mensajeExito = null) }
                val res = cajaRepository.editarMovimientoManual(
                    movimientoId = movEdit.id,
                    nuevoMonto = monto,
                    nuevoMotivo = motivo,
                    nuevaObservacion = observacion
                )
                res.onSuccess {
                    _uiState.update {
                        it.copy(
                            procesandoAccion = false,
                            mostrarDialogoMovimiento = false,
                            montoSugeridoMovimiento = null,
                            movimientoEditando = null,
                            mensajeExito = "Movimiento actualizado."
                        )
                    }
                }.onFailure { err ->
                    val diag = DiagnosticoOperacionPos.analizar(err)
                    _uiState.update {
                        it.copy(
                            procesandoAccion = false,
                            error = diag.mensajeCompleto()
                        )
                    }
                }
            }
            return
        }

        val tipo = tipoEspecifico ?: _uiState.value.tipoMovimientoManual
        val validacion = gestorMovimientos.validarMovimientoManual(_uiState.value.estadoCaja, tipo, monto, motivo, observacion)
        if (validacion.isFailure) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }
        if (_uiState.value.procesandoAccion) return

        viewModelScope.launch {
            _uiState.update { it.copy(procesandoAccion = true, error = null, mensajeExito = null) }
            val result = gestorMovimientos.registrarMovimientoManual(tipo, monto, motivo, observacion)
            result.onSuccess {
                val tipoLegible = if (tipo == MovimientoCaja.TIPO_INGRESO) "Ingreso" else "Retiro"
                val simMov = try {
                    SessionManager.monedaSimbolo.ifBlank { "S/" }
                } catch (_: Exception) { "S/" }
                _uiState.update {
                    it.copy(
                        procesandoAccion = false,
                        mostrarDialogoMovimiento = false,
                        montoSugeridoMovimiento = null,
                        mensajeExito = "$tipoLegible de $simMov ${String.format(java.util.Locale.US, "%.2f", monto)} registrado correctamente."
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoAccion = false,
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun eliminarMovimientoManual(movimiento: MovimientoCaja) {
        if (_uiState.value.procesandoAccion || movimiento.id.isBlank()) return
        if (movimiento.metodoNombre == CuentaCorrienteContrato.NOMBRE_VISIBLE) {
            _uiState.update {
                it.copy(error = "Un abono de fiado no se borra desde caja: corrígelo desde Cuentas por cobrar.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    procesandoAccion = true,
                    movimientoEliminandoId = movimiento.id,
                    error = null,
                    mensajeExito = null
                )
            }
            val res = cajaRepository.eliminarMovimientoManual(movimiento.id)
            res.onSuccess {
                _uiState.update {
                    it.copy(
                        procesandoAccion = false,
                        movimientoEliminandoId = null,
                        mensajeExito = "Movimiento eliminado."
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoAccion = false,
                        movimientoEliminandoId = null,
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun abrirDialogoAjusteCierre() {
        if (_uiState.value.procesandoAccion) return
        _uiState.update {
            it.copy(
                mostrarDialogoAjusteCierre = true,
                direccionAjusteCierre = MovimientoCaja.AJUSTE_SUMA,
                error = null,
                mensajeExito = null
            )
        }
    }

    fun cerrarDialogoAjusteCierre() {
        if (_uiState.value.procesandoAccion) return
        _uiState.update {
            it.copy(
                mostrarDialogoAjusteCierre = false,
                ajustePendienteDireccion = "",
                ajustePendienteMonto = 0.0,
                ajustePendienteMotivo = "",
                ajustePendienteObservacion = ""
            )
        }
    }

    fun setDireccionAjusteCierre(direccion: String) {
        if (_uiState.value.procesandoAccion) return
        if (direccion != MovimientoCaja.AJUSTE_SUMA && direccion != MovimientoCaja.AJUSTE_RESTA) return
        _uiState.update { it.copy(direccionAjusteCierre = direccion) }
    }

    fun registrarAjusteCierre(direccion: String, monto: Double, motivo: String, observacion: String) {
        if (_uiState.value.procesandoAccion) return

        viewModelScope.launch {
            when (val eval = gestorMovimientos.evaluarAjusteCierre(_uiState.value.estadoCaja, direccion, monto, motivo, observacion)) {
                is GestorMovimientosCaja.EvaluacionAjuste.Bloqueado -> {
                    _uiState.update { it.copy(error = eval.razon) }
                }
                is GestorMovimientosCaja.EvaluacionAjuste.ProcederDirecto -> {
                    ejecutarAjusteCierreInterno(direccion, monto, motivo, observacion)
                }
            }
        }
    }

    private fun ejecutarAjusteCierreInterno(
        direccion: String,
        monto: Double,
        motivo: String,
        observacion: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(procesandoAccion = true, error = null, mensajeExito = null) }
            val result = gestorMovimientos.registrarAjusteCierre(
                direccion = direccion,
                monto = monto,
                motivo = motivo,
                observacion = observacion
            )
            result.onSuccess {
                val dirLegible = if (direccion == MovimientoCaja.AJUSTE_SUMA) "suma" else "resta"
                val simAjuste = try {
                    SessionManager.monedaSimbolo.ifBlank { "S/" }
                } catch (_: Exception) { "S/" }
                _uiState.update {
                    it.copy(
                        procesandoAccion = false,
                        mostrarDialogoAjusteCierre = false,
                        ajustePendienteDireccion = "",
                        ajustePendienteMonto = 0.0,
                        ajustePendienteMotivo = "",
                        ajustePendienteObservacion = "",
                        mensajeExito = "Ajuste de cierre registrado: $dirLegible $simAjuste ${String.format(java.util.Locale.US, "%.2f", monto)}."
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoAccion = false,
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    // ───────────────────────────── CONTEO FÍSICO ─────────────────────────────

    fun actualizarDenominacion(denominacion: String, cantidad: Int) {
        if (_uiState.value.procesandoAccion) return
        val cantFinal = cantidad.coerceAtLeast(0)
        val nuevoMapa = _uiState.value.conteoDenominaciones.toMutableMap()
        if (cantFinal == 0) {
            nuevoMapa.remove(denominacion)
        } else {
            nuevoMapa[denominacion] = cantFinal
        }
        _uiState.update { it.copy(conteoDenominaciones = nuevoMapa) }
    }

    fun limpiarConteo() {
        if (_uiState.value.procesandoAccion) return
        _uiState.update { it.copy(conteoDenominaciones = emptyMap()) }
    }

    // ───────────────────────────── CIERRE DE CAJA ─────────────────────────────

    fun abrirDialogoConfirmarCierre() {
        if (_uiState.value.procesandoAccion) return
        val validacion = gestorCierre.validarPrecondiciones(_uiState.value)
        if (validacion.isFailure) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }
        _uiState.update { it.copy(mostrarDialogoConfirmarCierre = true, error = null) }
    }

    fun cerrarDialogoConfirmarCierre() {
        _uiState.update { it.copy(mostrarDialogoConfirmarCierre = false) }
    }

    fun cerrarCaja(observaciones: String) {
        if (_uiState.value.procesandoAccion) return
        val validacion = gestorCierre.validarPrecondiciones(_uiState.value)
        if (validacion.isFailure) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(procesandoAccion = true, error = null, mensajeExito = null) }
            val result = gestorCierre.cerrarTurno(_uiState.value, observaciones)
            result.onSuccess { sesionCerrada ->
                _uiState.update {
                    it.copy(
                        procesandoAccion = false,
                        mostrarDialogoConfirmarCierre = false,
                        sesionCerradaResultado = sesionCerrada,
                        conteoDenominaciones = emptyMap(),
                        observacionesTexto = "",
                        mensajeExito = "Caja cerrada exitosamente."
                    )
                }
            }.onFailure { err ->
                if (CajaRepository.esCierreYaResuelto(err)) {
                    _uiState.update {
                        it.copy(
                            procesandoAccion = false,
                            mostrarDialogoConfirmarCierre = false,
                            mensajeExito = "El turno ya quedó cerrado. Revisa el historial para ver el arqueo asentado."
                        )
                    }
                } else {
                    val diag = DiagnosticoOperacionPos.analizar(err)
                    _uiState.update {
                        it.copy(
                            procesandoAccion = false,
                            mostrarDialogoConfirmarCierre = true,
                            error = diag.mensajeCompleto()
                        )
                    }
                }
            }
        }
    }

    fun imprimirReporteCierre(context: Context, sesion: CajaSesion) {
        if (_uiState.value.imprimiendoReporte) return
        viewModelScope.launch {
            _uiState.update { it.copy(imprimiendoReporte = true, error = null, mensajeExito = null) }
            val res = gestorReporteCierre.imprimir(context, sesion)
            res.onSuccess { msg ->
                _uiState.update { it.copy(imprimiendoReporte = false, mensajeExito = msg) }
            }.onFailure { err ->
                _uiState.update { it.copy(imprimiendoReporte = false, error = err.message ?: "Error al imprimir reporte") }
            }
        }
    }

    fun descartarResultadoCierre() {
        _uiState.update { it.copy(sesionCerradaResultado = null, observacionesTexto = "") }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(error = null, mensajeExito = null) }
    }

    fun limpiarNotificaciones() {
        _uiState.update { it.copy(error = null, mensajeExito = null) }
    }

    override fun onCleared() {
        super.onCleared()
        jobMovimientos?.cancel()
        jobEstadoCaja?.cancel()
        jobHistorial?.cancel()
        jobPosConfig?.cancel()
        jobPausas?.cancel()
        sucursalObserverJob?.cancel()
    }
}
