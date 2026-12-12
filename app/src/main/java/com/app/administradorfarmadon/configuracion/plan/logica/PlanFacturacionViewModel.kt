package com.app.administradorfarmadon.configuracion.plan.logica

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.configuracion.plan.datos.BrixoCanalesPagoInfo
import com.app.administradorfarmadon.configuracion.plan.datos.GuiaRenovacionRepository
import com.app.administradorfarmadon.configuracion.plan.datos.HistorialPagoItem
import com.app.administradorfarmadon.configuracion.plan.datos.PlanCatalogoItem
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionInfo
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionRepository
import com.app.administradorfarmadon.configuracion.plan.datos.SolicitudPagoInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Contenedor de datos sincronizados para actualización atómica del estado (R25 / Concurrencia).
 */
private data class DatosSincronizados(
    val planInfo: PlanFacturacionInfo,
    val historial: List<HistorialPagoItem>,
    val canales: BrixoCanalesPagoInfo,
    val catalogo: List<PlanCatalogoItem>,
    val ultimaSolicitud: SolicitudPagoInfo?
)

/**
 * ViewModel para la gestión del plan y facturación con mutaciones atómicas thread-safe (R25 / Freno F2).
 */
class PlanFacturacionViewModel @JvmOverloads constructor(
    private val repository: PlanFacturacionRepository = PlanFacturacionRepository(),
    private val guiaRepository: GuiaRenovacionRepository = GuiaRenovacionRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "PlanFacturacionVM"
    }

    private val _uiState = MutableStateFlow(PlanFacturacionUiState())
    val uiState: StateFlow<PlanFacturacionUiState> = _uiState.asStateFlow()

    // Escucha viva del acuse de la guía del ciclo actual. Se cancela y reinicia cuando el
    // ciclo cambia (al renovar), así la guía renace como notificación nueva.
    private var guiaJob: Job? = null
    /** El colector principal (combine de 5 flujos) vive aquí para poder cancelarlo al salir. */
    private var tiempoRealJob: Job? = null
    private var clienteIdActual: String = ""
    private var acuseActual: String = ""

    init {
        iniciarEscuchaTiempoReal()
    }

    /**
     * Desmontaje total al cerrar sesión: cancela la escucha de la guía y
     * devuelve el estado a su valor inicial, sin datos del plan ajeno.
     */
    fun alCerrarSesion() {
        tiempoRealJob?.cancel()
        tiempoRealJob = null
        guiaJob?.cancel()
        guiaJob = null
        clienteIdActual = ""
        acuseActual = ""
        _uiState.value = PlanFacturacionUiState()
    }

    fun iniciarEscuchaTiempoReal() {
        tiempoRealJob?.cancel()
        tiempoRealJob = viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val clienteId = repository.resolverClienteId()
                if (clienteId.isBlank()) {
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            error = "No se pudo identificar la farmacia en sesión."
                        )
                    }
                    return@launch
                }
                clienteIdActual = clienteId

                // Catálogo y canales son secciones secundarias (el upgrade va por
                // WhatsApp a BRIXO, no son datos de la suscripción del cliente).
                // Si fallan, NO tumban la pantalla: se guarda el error en su campo
                // propio y se emite valor vacío para que el combine no se trabe.
                val flujoCatalogo = repository.observarCatalogoPlanes()
                    .catch { e ->
                        emit(emptyList<PlanCatalogoItem>())
                        _uiState.update { it.copy(catalogoError = e.message ?: "No se pudo cargar el catálogo de BRIXO") }
                    }
                val flujoCanales = repository.observarCanalesPagoBrixo()
                    .catch { e ->
                        emit(BrixoCanalesPagoInfo())
                        _uiState.update { it.copy(canalesError = e.message ?: "No se pudo cargar los canales de pago") }
                    }
                val flujoSolicitud = repository.observarUltimaSolicitudPago(clienteId)
                    .catch { _ ->
                        emit(null)
                        _uiState.update {
                            it.copy(
                                solicitudPagoError = "No pudimos cargar tu último comprobante. Revisa tu conexión."
                            )
                        }
                    }

                combine(
                    repository.observarPlanInfo(clienteId),
                    repository.observarHistorialPagos(clienteId),
                    flujoCanales,
                    flujoCatalogo,
                    flujoSolicitud
                ) { planInfo, historial, canales, catalogo, ultimaSolicitud ->
                    DatosSincronizados(planInfo, historial, canales, catalogo, ultimaSolicitud)
                }.catch { e ->
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            error = e.message ?: "Error al sincronizar datos de facturación"
                        )
                    }
                }.collect { datos ->
                    _uiState.update { current ->
                        current.copy(
                            cargando = false,
                            error = null,
                            planInfo = datos.planInfo,
                            historialPagos = datos.historial,
                            canalesPago = datos.canales,
                            catalogoPlanes = datos.catalogo,
                            ultimaSolicitudPago = datos.ultimaSolicitud
                        )
                    }
                }

                // El acuse de la guía es una escucha propia, no un efecto dentro de la
                // transformación de datos: así cada flujo escribe solo lo que le toca y no
                // hay dos caminos compitiendo por el mismo estado.
                observarAcuseGuia(clienteId)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        error = e.message ?: "Fallo de conexión al cargar plan"
                    )
                }
            }
        }
    }

    fun abrirModalPlanes() {
        _uiState.update { it.copy(mostrarModalPlanes = true) }
    }

    fun cerrarModalPlanes() {
        _uiState.update { it.copy(mostrarModalPlanes = false) }
    }

    fun seleccionarPagoParaDetalle(pago: HistorialPagoItem?) {
        _uiState.update { it.copy(pagoSeleccionado = pago) }
    }

    /**
     * Escucha única del acuse de la guía. Deriva el id del ciclo desde el plan vivo (regla
     * pura) y escucha la marca de ESE ciclo. Al renovar, la fecha cambia, el id cambia y la
     * guía vuelve a nacer. Un solo flujo, un solo escritor del estado.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observarAcuseGuia(clienteId: String) {
        guiaJob?.cancel()
        guiaJob = repository.observarPlanInfo(clienteId)
            .flatMapLatest { planInfo ->
                val acuseId = GuiaRenovacionEstado.idAcuse(planInfo.fechaFin, planInfo.fechaFinMs)
                acuseActual = acuseId
                guiaRepository.observarAtendidaCiclo(clienteId, acuseId)
            }
            .onEach { atendida ->
                _uiState.update { it.copy(guiaAtendida = atendida, guiaError = null) }
            }
            .catch { e ->
                // R19: el fallo NO se pinta como "no atendida" (eso sería un estado falso) ni se
                // traga. Se guarda como error visible; la guía sigue mostrando su último estado
                // real conocido y la persona ve que algo no se pudo verificar.
                Log.w(TAG, "No se pudo verificar el acuse de la guía: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        guiaError = "No pudimos verificar si ya atendiste esta renovación."
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    /**
     * La persona atendió la guía de ESTE ciclo. Se marca para todo el negocio: deja de
     * aparecer para cualquiera y no vuelve hasta que el ciclo cambie al renovar.
     */
    fun marcarGuiaAtendida() {
        val acuse = acuseActual
        if (clienteIdActual.isBlank() || acuse.isBlank()) return
        // Optimista y honesto: se oculta ya en pantalla, se limpia el error pendiente y se
        // guarda el acuse único por ciclo.
        _uiState.update { it.copy(guiaAtendida = true, guiaError = null) }
        guiaRepository.marcarAtendida(clienteIdActual, acuse)
    }

    override fun onCleared() {
        super.onCleared()
        tiempoRealJob?.cancel()
        guiaJob?.cancel()
    }
}
