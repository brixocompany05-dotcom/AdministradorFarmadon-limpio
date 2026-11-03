package com.app.administradorfarmadon.ventas.ventasdia.logica

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.DiagnosticoOperacionPos
import com.app.administradorfarmadon.ventas.compartido.logica.VerdadPapel
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.ventasdia.anulacion.logica.GestorAnulacionVentaDia
import com.app.administradorfarmadon.ventas.ventasdia.detalle.logica.GestorDetalleVentaDia
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date

/**
 * ViewModel orquestador para Ventas del Día (R4, R6, R8, R14).
 * Responsabilidad única: Coordinar la escucha viva de Firestore y delegar
 * el filtrado, impresión y anulación a sus respectivos gestores de subdominio.
 */
class VentasDiaViewModel @JvmOverloads constructor(
    private val ventasRepository: VentasRepository = VentasRepository(),
    private val cajaRepository: CajaRepository = CajaRepository(),
    private val gestorDetalle: GestorDetalleVentaDia = GestorDetalleVentaDia(ventasRepository),
    private val gestorAnulacion: GestorAnulacionVentaDia = GestorAnulacionVentaDia(ventasRepository)
) : ViewModel() {

    companion object {
        private const val TAG = "VentasDiaViewModel"
    }

    private val _uiState = MutableStateFlow(VentasDiaUiState())
    val uiState: StateFlow<VentasDiaUiState> = _uiState.asStateFlow()

    private var jobObservador: Job? = null
    private var sucursalObserverJob: Job? = null
    private var diaObservado: String = ""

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
                        _uiState.update {
                            it.copy(
                                ventas = emptyList(),
                                devolucionesDia = emptyList(),
                                ventaSeleccionada = null,
                                cargando = true
                            )
                        }
                        reconectar()
                    }
                }
        }
    }

    fun reconectarSiCambioDia() {
        val hoy = diaClaveHoy()
        if (hoy.isNotBlank() && hoy == diaObservado) {
            if (jobObservador?.isActive == true) return
            reconectar()
            return
        }
        if (diaObservado.isBlank() && jobObservador?.isActive == true && hoy.isNotBlank()) {
            diaObservado = hoy
            return
        }
        reconectar()
    }

    fun reconectar() {
        jobObservador?.cancel()
        diaObservado = diaClaveHoy()
        _uiState.update { it.copy(cargando = true, error = null) }

        val cajeroId = SessionManager.idCajera

        jobObservador = viewModelScope.launch {
            combine(
                ventasRepository.observarVentasDelDia(cajeroId),
                ventasRepository.observarDevolucionesDelDia(cajeroId),
                cajaRepository.observarEstadoCaja(cajeroId)
            ) { ventas, devs, estadoCaja -> Triple(ventas, devs, estadoCaja) }
                .catch { err ->
                    Log.e(TAG, "Error observando ventas del día: ${err.message}", err)
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            error = err.message ?: "No se pudieron cargar las ventas del día."
                        )
                    }
                }
                .collect { (listaVentas, listaDevs, estadoCaja) ->
                    _uiState.update { estadoPrevio ->
                        val selActualizada = estadoPrevio.ventaSeleccionada?.let { sel ->
                            listaVentas.firstOrNull { it.id == sel.id }
                        }
                        val anularActualizada = estadoPrevio.ventaAAnular?.let { a ->
                            listaVentas.firstOrNull { it.id == a.id }
                        }
                        val yaAnuladaPorOtro = anularActualizada != null && anularActualizada.estado == Venta.ESTADO_ANULADA
                        val cerrarDialogoAnular = estadoPrevio.mostrarDialogoAnular && yaAnuladaPorOtro
                        val errorNuevo = if (cerrarDialogoAnular && anularActualizada != null) {
                            "La venta '${anularActualizada.numeroCompleto}' ya fue anulada por otro usuario."
                        } else estadoPrevio.error

                        val filtroMetodoVigente = if (estadoPrevio.filtroMetodo != "TODOS") {
                            val metodosAhora = mutableSetOf<String>()
                            listaVentas.filter { it.estado != Venta.ESTADO_ANULADA }.forEach { v ->
                                v.pagos.forEach { metodosAhora.add(it.tipoId.trim().ifBlank { "SIN_ESPECIFICAR" }) }
                            }
                            listaDevs.forEach { metodosAhora.add(it.metodoReembolso.trim().ifBlank { "SIN_ESPECIFICAR" }) }
                            if (estadoPrevio.filtroMetodo in metodosAhora) estadoPrevio.filtroMetodo else "TODOS"
                        } else "TODOS"

                        estadoPrevio.copy(
                            ventas = listaVentas,
                            devolucionesDia = listaDevs,
                            estadoCaja = estadoCaja,
                            cargando = false,
                            ventaSeleccionada = selActualizada,
                            ventaAAnular = if (cerrarDialogoAnular) null else (anularActualizada ?: estadoPrevio.ventaAAnular),
                            mostrarDialogoAnular = if (cerrarDialogoAnular) false else estadoPrevio.mostrarDialogoAnular,
                            error = errorNuevo,
                            filtroMetodo = filtroMetodoVigente
                        )
                    }
                }
        }
    }

    fun seleccionarVenta(venta: Venta?) {
        _uiState.update { it.copy(ventaSeleccionada = venta) }
    }

    fun setFiltroTexto(texto: String) {
        _uiState.update { it.copy(filtroTexto = texto) }
    }

    fun setFiltroEstado(estado: String) {
        _uiState.update { it.copy(filtroEstado = estado) }
    }

    fun setFiltroMetodo(metodo: String) {
        _uiState.update { it.copy(filtroMetodo = metodo) }
    }

    fun abrirDialogoAnular(venta: Venta) {
        val validacion = gestorAnulacion.validarPrecondiciones(uiState.value.estadoCaja, venta)
        if (validacion.isFailure) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }
        _uiState.update { it.copy(mostrarDialogoAnular = true, ventaAAnular = venta, error = null) }
    }

    fun cerrarDialogoAnular() {
        _uiState.update {
            it.copy(
                mostrarDialogoAnular = false,
                ventaAAnular = null,
                motivoAnulacionPendiente = ""
            )
        }
    }

    fun anularVenta(ventaId: String, motivo: String) {
        if (uiState.value.procesandoAnulacion) return
        val estadoActual = uiState.value
        val venta = estadoActual.ventas.firstOrNull { it.id == ventaId } ?: return

        val validacion = gestorAnulacion.validarPrecondiciones(estadoActual.estadoCaja, venta)
        if (validacion.isFailure) {
            _uiState.update { it.copy(error = validacion.exceptionOrNull()?.message) }
            return
        }

        viewModelScope.launch {
            when (val evaluacion = gestorAnulacion.evaluarAprobacion(venta, motivo)) {
                is GestorAnulacionVentaDia.EvaluacionAnulacion.Bloqueado -> {
                    _uiState.update { it.copy(error = evaluacion.razon) }
                }
                is GestorAnulacionVentaDia.EvaluacionAnulacion.ProcederDirecto -> {
                    ejecutarAnulacionInterna(ventaId, motivo.trim())
                }
            }
        }
    }

    private fun ejecutarAnulacionInterna(
        ventaId: String,
        motivoLimpio: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(procesandoAnulacion = true, error = null) }
            val res = gestorAnulacion.ejecutarAnulacion(ventaId, motivoLimpio)
            res.onSuccess { ventaAnulada ->
                _uiState.update {
                    it.copy(
                        procesandoAnulacion = false,
                        mostrarDialogoAnular = false,
                        ventaAAnular = null,
                        motivoAnulacionPendiente = "",
                        ventaSeleccionada = ventaAnulada,
                        mensajeExito = "Venta ${ventaAnulada.numeroCompleto} anulada correctamente. Stock restituido a sus lotes."
                    )
                }
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                _uiState.update {
                    it.copy(
                        procesandoAnulacion = false,
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }

    fun imprimirTicket(context: Context, venta: Venta) {
        if (_uiState.value.imprimiendoVentaId != null) {
            _uiState.update { it.copy(error = "Impresión en curso, espera un momento.") }
            return
        }
        _uiState.update { it.copy(imprimiendoVentaId = venta.id, error = null, mensajeExito = null) }
        viewModelScope.launch {
            val res = gestorDetalle.imprimirTicket(context.applicationContext, venta)
            res.onSuccess { aviso ->
                val base = VerdadPapel.textoEnviadoBoleta(venta.numeroCompleto)
                val msg = if (!aviso.isNullOrBlank()) "$base ($aviso)" else base
                _uiState.update {
                    it.copy(
                        imprimiendoVentaId = null,
                        mensajeExito = msg
                    )
                }
            }.onFailure { err ->
                // Verdad real del papel (R9): sin impresora o fallo BT, la venta sigue intacta.
                val msg = try {
                    com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets
                        .mensajeSinPrefijo(err)
                } catch (_: Exception) {
                    err.message ?: "No se pudo imprimir."
                }
                Log.w(TAG, "Reimpresión falló (venta ${venta.id} intacta): $msg")
                _uiState.update {
                    it.copy(
                        imprimiendoVentaId = null,
                        error = msg
                    )
                }
            }
        }
    }

    fun imprimirConstanciaDevolucion(
        context: Context,
        venta: Venta,
        devolucion: com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta? = null
    ) {
        if (_uiState.value.imprimiendoVentaId != null) {
            _uiState.update { it.copy(error = "Impresión en curso, espera un momento.") }
            return
        }
        _uiState.update { it.copy(imprimiendoVentaId = venta.id, error = null, mensajeExito = null) }
        viewModelScope.launch {
            val res = gestorDetalle.imprimirConstanciaDevolucion(context.applicationContext, venta, devolucion)
            res.onSuccess { aviso ->
                val base = "Constancia de devolución enviada a la impresora."
                val msg = if (!aviso.isNullOrBlank()) "$base ($aviso)" else base
                _uiState.update {
                    it.copy(
                        imprimiendoVentaId = null,
                        mensajeExito = msg
                    )
                }
            }.onFailure { err ->
                val msg = try {
                    com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets
                        .mensajeSinPrefijo(err)
                } catch (_: Exception) {
                    err.message ?: "No se pudo imprimir la constancia."
                }
                Log.w(TAG, "Reimpresión de constancia falló (venta ${venta.id} intacta): $msg")
                _uiState.update {
                    it.copy(
                        imprimiendoVentaId = null,
                        error = msg
                    )
                }
            }
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(error = null, mensajeExito = null) }
    }

    private fun diaClaveHoy(): String = try {
        VentasRepository.formatoDiaClave().format(Date(HoraServidor.ahoraMs()))
    } catch (_: Exception) {
        ""
    }
}
