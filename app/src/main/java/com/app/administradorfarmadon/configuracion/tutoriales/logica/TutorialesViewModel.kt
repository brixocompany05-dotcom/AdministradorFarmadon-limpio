package com.app.administradorfarmadon.configuracion.tutoriales.logica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PermisosSesion
import com.app.administradorfarmadon.configuracion.tutoriales.datos.TutorialesEstadoRepository
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.EstadoOperativoFarmacia
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.PermisosUsuarioTutorial
import com.app.administradorfarmadon.configuracion.usuarios.datos.HerramientasPlanResueltas
import com.app.administradorfarmadon.modulos.domain.ModulosResueltos
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel único del Centro de Tutoriales (UDF estricto, R7).
 *
 * Observa en tiempo real el plan contratado, los permisos de la persona y el
 * estado operativo de la sede activa para mostrar guías pertinentes y sin ruido.
 */
class TutorialesViewModel @JvmOverloads constructor(
    private val repository: TutorialesEstadoRepository = TutorialesEstadoRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(TutorialesUiState())
    val uiState: StateFlow<TutorialesUiState> = _uiState.asStateFlow()

    private val permisosModulosFlow = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private var observacionJob: Job? = null
    private var seleccionManualUsuario: Boolean = false

    init {
        iniciarObservacion()
    }

    /**
     * Recibe los módulos habilitados para la persona actual desde la sesión viva,
     * evitando abrir escuchas redundantes al documento del usuario.
     */
    fun actualizarPermisosModulos(permisosModulos: Map<String, Boolean>) {
        if (permisosModulosFlow.value != permisosModulos) {
            permisosModulosFlow.value = permisosModulos
        }
    }

    /** Reinicia las escuchas ante recuperación de red o reintento manual. */
    fun recargar() {
        seleccionManualUsuario = false
        _uiState.update { it.copy(cargando = true, error = null) }
        iniciarObservacion()
    }

    fun seleccionarTutorial(id: String) {
        seleccionManualUsuario = true
        _uiState.update { it.copy(selectedTutorialId = id) }
    }

    fun actualizarBusqueda(texto: String) {
        _uiState.update { it.copy(busqueda = texto) }
    }

    fun alternarSoloPendientes() {
        _uiState.update { it.copy(filtroSoloPendientes = !it.filtroSoloPendientes) }
    }

    private fun iniciarObservacion() {
        observacionJob?.cancel()

        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val sedeNombre = SessionManager.sucursalNombre

        if (farmaciaId.isBlank()) {
            _uiState.update {
                it.copy(
                    cargando = false,
                    error = "Inicia sesión en una farmacia para cargar los tutoriales de tu plan."
                )
            }
            return
        }

        observacionJob = viewModelScope.launch {
            combine(
                repository.observarHerramientasDelPlan(farmaciaId),
                repository.observarEstadoOperativo(farmaciaId, sucursalId, sedeNombre),
                permisosModulosFlow
            ) { planResuelto: HerramientasPlanResueltas, estadoOp: EstadoOperativoFarmacia, permisosMap ->
                Triple(planResuelto, estadoOp, permisosMap)
            }.collect { (planResuelto, estadoOp, permisosMap) ->
                if (planResuelto.error) {
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            error = "No pudimos consultar los módulos de tu plan. Verifica tu conexión e intenta nuevamente."
                        )
                    }
                    return@collect
                }

                val permisosSesion = PermisosUsuarioTutorial(
                    esDueno = PermisosSesion.esDueno,
                    configurarPos = PermisosSesion.configurarPos,
                    configurarPagos = PermisosSesion.configurarPagos,
                    configurarFacturacion = PermisosSesion.configurarFacturacion,
                    gestionarPersonal = PermisosSesion.gestionarPersonal,
                    gestionarSedes = PermisosSesion.gestionarSedes,
                    operarDinero = PermisosSesion.operarDinero
                )

                val modulosUsuario = ModulosResueltos.filtrarPorPermisos(
                    resueltos = planResuelto.herramientas,
                    permisos = permisosMap,
                    esDueno = permisosSesion.esDueno
                )

                val resueltos = MotorTutoriales.resolver(
                    catalogoBase = CatalogoTutorialesBase.todos,
                    modulosDelPlan = planResuelto.herramientas,
                    modulosVisiblesUsuario = modulosUsuario,
                    permisos = permisosSesion,
                    estadoOperativo = estadoOp
                )

                _uiState.update { actual ->
                    val seleccionValida = if (seleccionManualUsuario) {
                        actual.selectedTutorialId?.takeIf { id ->
                            resueltos.any { it.definicion.id == id }
                        }
                    } else {
                        null
                    } ?: resueltos.firstOrNull { it.estaPendiente }?.definicion?.id
                        ?: resueltos.firstOrNull()?.definicion?.id

                    actual.copy(
                        cargando = false,
                        error = null,
                        planNombre = planResuelto.planNombre,
                        tutoriales = resueltos,
                        selectedTutorialId = seleccionValida,
                        estadoOperativo = estadoOp
                    )
                }
            }
        }
    }
}
