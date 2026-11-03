package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import kotlinx.coroutines.flow.*
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.*
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.logica.Paso1Validator
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.logica.EnviarCorreccionUseCase
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.logica.EnviarCorreccionUseCaseImpl
import com.app.administradorfarmadon.autenticacion.registro.paso2_plan.datos.PlanesRepository

/**
 * Orquestador reactivo único del flujo de registro de farmacia (R25, UDF).
 *
 * Mantiene como Única Fuente de la Verdad (SSOT) el estado Padre [RegistroFarmaciaUiState].
 * Los sub-gestores (formulario, catálogo, borrador, avisos, incidentes) actualizan
 * exclusivamente este estado padre a través de `_state.update`, garantizando que
 * todas las proyecciones visuales reciban las mutaciones en cascada inmediata sin estados
 * huérfanos ni copias desincronizadas.
 */
class RegistroFarmaciaViewModel @JvmOverloads constructor(

    application: Application,
    internal val planesRepository: PlanesRepository = PlanesRepository(),
    internal val enviarCorreccionUseCase: EnviarCorreccionUseCase = EnviarCorreccionUseCaseImpl()
) : AndroidViewModel(application) {
    internal val _state = MutableStateFlow(RegistroFarmaciaUiState())
    val state: StateFlow<RegistroFarmaciaUiState> = _state.asStateFlow()

    internal var enviando = false

    private val catalogoGestor: GestorCatalogoPlanes by lazy {
        GestorCatalogoPlanes(
            scope = viewModelScope,
            planesRepository = planesRepository,
            actualizar = _state::update,
            avisoParaError = { avisosGestor.avisoParaError(it) }
        )
    }

    private val formularioGestor: GestorFormularioRegistro by lazy {
        GestorFormularioRegistro(
            actualizar = _state::update,
            context = getApplication(),
            recalcularCatalogo = ::actualizarPlanesDisponibles,
            alElegirPlan = ::verificarAvisoPlan
        )
    }

    private val incidentesGestor: GestorIncidentesRegistro by lazy {
        GestorIncidentesRegistro(
            leer = _state::value,
            actualizar = _state::update,
            // Reintentar repite la acción del paso actual (nextStep la decide
            // por paso y por modo): en corrección vuelve a enviar la corrección,
            // jamás intenta crear una cuenta nueva.
            alReintentar = ::nextStep,
            alRecargarSolicitud = ::precargarSolicitudCorreccion
        )
    }

    private val borradorGestor: GestorBorradorRegistro by lazy {
        GestorBorradorRegistro(
            scope = viewModelScope,
            context = getApplication(),
            estados = state,
            actualizar = _state::update,
            recalcularCatalogo = ::actualizarPlanesDisponibles
        )
    }

    private val avisosGestor: GestorAvisosRegistro by lazy {
        GestorAvisosRegistro(
            scope = viewModelScope,
            leer = _state::value,
            actualizar = _state::update
        )
    }

    init {
        catalogoGestor.observar()
        borradorGestor.observarAutoguardado()
    }

    /** Escucha viva del catálogo de planes (ver GestorCatalogoPlanes). */
    internal fun observarPlanes() = catalogoGestor.observar()

    /** El aspirante toca REINTENTAR tras un fallo de lectura del catálogo. */
    fun reintentarCargaPlanes() = catalogoGestor.observar()

    internal fun actualizarPlanesDisponibles(currentState: RegistroFarmaciaUiState): RegistroFarmaciaUiState =
        catalogoGestor.actualizarDisponibles(currentState)

    fun hayBorrador(): Boolean = borradorGestor.hayBorrador()

    fun limpiarBorradorYReiniciar() = borradorGestor.limpiarYReiniciar()

    fun restaurarDesdeBorrador() = borradorGestor.restaurar()

    internal fun borrarBorrador() {
        RegistroDraftManager.clearDraft(getApplication())
    }

    /** País → moneda/prefijo derivan del catálogo (jamás se editan a mano). */
    fun setPaisSeleccionado(iso: String, monedaIso: String, simboloMoneda: String) =
        formularioGestor.setPais(iso, monedaIso, simboloMoneda)

    fun onFieldChanged(field: String, value: String) =
        formularioGestor.onFieldChanged(field, value)

    fun onAddressSelected(direccion: String, latitud: Double?, longitud: Double?) =
        formularioGestor.onAddressSelected(direccion, latitud, longitud)

    fun onLocationManual(latitud: Double, longitud: Double) =
        formularioGestor.onLocationManual(latitud, longitud)

    fun onPlanSelected(plan: PlanSuscripcion) = formularioGestor.elegirPlan(plan)

    fun nextStep() {
        val currentState = _state.value
        val step = currentState.pasoActual

        val errores = when (step) {
            1 -> Paso1Validator.validar(currentState.paso1, currentState.esCorreccion)
            else -> emptyMap()
        }

        if (errores.isNotEmpty()) {
            _state.update { 
                val p1 = it.paso1.copy(erroresCampos = errores)
                it.copy(paso1 = p1) 
            }
            return
        }

        when (step) {
            1 -> {
                val soloFormulario = currentState.esCorreccion &&
                    currentState.camposACorregir.none { it == "planId" || it == "plan" }
                if (soloFormulario) {
                    enviarCorreccion()
                } else {
                    _state.update { it.copy(pasoActual = 2, incidenteActual = null, paso2 = it.paso2.copy(aviso = null)) }
                    verificarAvisoTemprano(currentState.paso1.ruc)
                }
            }

            2 -> {
                if (currentState.esCorreccion) {
                    enviarCorreccion()
                } else {
                    registrarFarmacia()
                }
            }
        }
    }

    fun previousStep() {
        _state.update {
            if (it.pasoActual > 1) it.copy(
                pasoActual = it.pasoActual - 1,
                paso1 = it.paso1.copy(erroresCampos = emptyMap())
            )
            else it
        }
    }

    fun registrarFarmacia() {
        if (enviando || _state.value.cargando || _state.value.exitoso || _state.value.incidenteActual != null) {
            return
        }
        val errores = validar()
        if (errores.isNotEmpty()) {
            _state.update { it.copy(paso1 = it.paso1.copy(erroresCampos = errores)) }
            return
        }

        enviando = true
        ejecutarRegistroConFirebaseImpl()
    }

    fun descartarIncidente() = incidentesGestor.descartar()

    fun ejecutarAccionIncidente(
        accion: RegistroIncidenteAccion,
        navigateToLogin: () -> Unit,
        onSoporteClick: (RegistroIncidenteUi) -> Unit
    ) = incidentesGestor.ejecutar(accion, navigateToLogin, onSoporteClick)

    fun precargarSolicitudCorreccion(uid: String) = precargarSolicitudCorreccionImpl(uid)

    fun enviarCorreccion() = enviarCorreccionImpl()

    private fun validar(): Map<String, String> {
        val currentState = _state.value
        val errores = mutableMapOf<String, String>().apply {
            putAll(Paso1Validator.validar(currentState.paso1, currentState.esCorreccion))
        }

        val planRequerido = !currentState.esCorreccion ||
            currentState.camposACorregir.any { it == "planId" || it == "plan" }
        if (planRequerido && currentState.paso2.planSeleccionado == null) {
            errores["plan"] = "Debe seleccionar un plan"
        }

        return errores
    }

    internal fun verificarAvisoTemprano(ruc: String) = avisosGestor.verificarTemprano(ruc)

    internal fun verificarAvisoPlan(plan: PlanSuscripcion) = avisosGestor.verificarPlan(plan)
}
