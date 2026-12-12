package com.app.administradorfarmadon.configuracion.sucursales.logica

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.sucursales.datos.ManejoPersonalEliminacion
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.sucursales.datos.SucursalesRepository
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class SucursalesViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: SucursalesRepository = SucursalesRepository(),
    private val facturacionRepository: FacturacionConfigRepository = FacturacionConfigRepository()
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SucursalesUiState())
    val uiState: StateFlow<SucursalesUiState> = _uiState.asStateFlow()

    // Escuchas en vivo (R8): se cancelan limpio al salir de la pantalla.
    private val jobsObservacion = mutableListOf<Job>()

    init {
        cargarDatos()
    }

    override fun onCleared() {
        jobsObservacion.forEach { it.cancel() }
        jobsObservacion.clear()
        super.onCleared()
    }

    private fun esSedePrincipalActual(): Boolean {
        val sucursalActiva = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }
        return sucursalActiva.equals("principal", ignoreCase = true)
    }

    private fun esDuenoActual(): Boolean {
        return com.app.administradorfarmadon.compartido.logica.PermisosSesion.gestionarSedes
    }

    /**
     * Guardián de pantalla: espejo del permiso canónico [PermisoSucursales].
     *
     * Solo el dueño parado en la Sede Principal entra al módulo; cualquier
     * otro caso deja la pantalla en acceso restringido con la causa real
     * (rol primero, sede después), sin cargar ni mostrar sedes.
     */
    private fun bloquearSiNoEsPrincipal(): Boolean {
        val motivo = PermisoSucursales.mensajeBloqueo(esDuenoActual(), esSedePrincipalActual())
        if (motivo == null) {
            _uiState.update { it.copy(accesoRestringido = false, mensajeError = null) }
            return false
        }
        _uiState.update {
            it.copy(
                cargando = false,
                guardando = false,
                esModoCreacion = false,
                sucursalSeleccionada = null,
                formErrores = emptyMap(),
                sucursales = emptyList(),
                accesoRestringido = true,
                mensajeError = motivo
            )
        }
        return true
    }

    fun cargarDatos() {
        jobsObservacion.forEach { it.cancel() }
        jobsObservacion.clear()

        if (bloquearSiNoEsPrincipal()) {
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, accesoRestringido = false, mensajeError = null) }
            val clienteId = repository.resolverClienteId()
            if (clienteId.isBlank()) {
                _uiState.update { it.copy(cargando = false, mensajeError = "No se pudo identificar la farmacia.") }
                return@launch
            }

            _uiState.update { it.copy(clienteId = clienteId) }

            // Reserva temprana del 001 para la Principal: si alguna sede nació
            // sin serie, se le asigna aquí al abrir el módulo (el guardado
            // vuelve a protegerlo dentro de su transacción). Segundo plano,
            // nunca bloquea la pantalla.
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    repository.asegurarSeriesFaltantes(clienteId)
                } catch (e: Exception) {
                    Log.w("SucursalesViewModel", "Advertencia en reserva de series fiscales: ${e.message}")
                }
            }

            // Observar Plan y Cupos
            jobsObservacion += launch {
                repository.observarInfoPlan(clienteId)
                    .catch { e ->
                        Log.e("SucursalesViewModel", "Error observando plan: ${e.message}", e)
                        _uiState.update { it.copy(mensajeError = "No se pudo cargar el plan de la farmacia: ${e.message}") }
                    }
                    .collect { infoPlan ->
                        _uiState.update {
                            it.copy(
                                planNombre = infoPlan.planNombre,
                                maxSucursales = infoPlan.maxSucursales,
                                limiteNoConfigurado = infoPlan.limiteNoConfigurado
                            )
                        }
                    }
            }

            // Observar Emisor Fiscal (FASE F2: candado de orden)
            jobsObservacion += launch {
                facturacionRepository.observarEmisor(clienteId)
                    .catch { e ->
                        Log.e("SucursalesViewModel", "Error observando emisor fiscal: ${e.message}", e)
                    }
                    .collect { emisor ->
                        val completo = emisor?.estaCompleta == true
                        _uiState.update { it.copy(emisorFiscalCompleto = completo) }
                    }
            }

            // Observar Sucursales (fuente de verdad en vivo: subcolección real)
            jobsObservacion += launch {
                repository.observarSucursales(clienteId)
                    .catch { e ->
                        Log.e("SucursalesViewModel", "Error observando sucursales: ${e.message}", e)
                        _uiState.update {
                            it.copy(
                                cargando = false,
                                mensajeError = "No se pudo cargar la lista de sedes: ${e.message}"
                            )
                        }
                    }
                    .collect { lista ->
                        // Orden de creación: la más antigua primero (SEDE-01, SEDE-02…).
                        // El código interno es secuencial y nunca miente sobre el orden.
                        val ordenada = lista.sortedBy { it.codigoInterno }
                        _uiState.update { currentState ->
                            val seleccionada = if (currentState.esModoCreacion) {
                                null
                            } else {
                                currentState.sucursalSeleccionada?.let { sel ->
                                    lista.find { it.id == sel.id }
                                }
                            }

                            val updated = currentState.copy(
                                sucursales = ordenada,
                                cargando = false,
                                mensajeError = if (ordenada.isNotEmpty() && currentState.mensajeError?.contains("cargar", ignoreCase = true) == true) null else currentState.mensajeError,
                                sucursalSeleccionada = seleccionada
                            )

                            if (!currentState.esModoCreacion && seleccionada != null) {
                                if (!currentState.hayCambiosSinGuardar) {
                                    cargarFormularioDesdeSucursal(updated, seleccionada)
                                } else {
                                    updated
                                }
                            } else if (!currentState.esModoCreacion && currentState.sucursalSeleccionada != null) {
                                // La sede fue eliminada remotamente por otro dispositivo mientras el usuario la visualizaba o tenía su diálogo abierto
                                updated.copy(
                                    sucursalSeleccionada = null,
                                    mostrarDialogoEliminar = false,
                                    pasoEliminarSede = 0,
                                    mensajeError = "La sede que estabas visualizando fue eliminada por otro usuario o dispositivo."
                                )
                            } else {
                                updated
                            }
                        }
                    }
            }

        }
    }

    private var sucursalPendiente: Sucursal? = null
    private var accionPendienteDescartar: (() -> Unit)? = null

    fun solicitarSeleccionarSucursal(sucursal: Sucursal) {
        if (_uiState.value.hayCambiosSinGuardar && _uiState.value.sucursalSeleccionada?.id != sucursal.id) {
            sucursalPendiente = sucursal
            accionPendienteDescartar = null
            _uiState.update { it.copy(mostrarDialogoDescartar = true) }
        } else {
            seleccionarSucursal(sucursal)
        }
    }

    fun solicitarIniciarNuevaSucursal() {
        if (bloquearSiNoEsPrincipal()) {
            return
        }
        if (_uiState.value.hayCambiosSinGuardar && !_uiState.value.esModoCreacion) {
            sucursalPendiente = null
            accionPendienteDescartar = { iniciarNuevaSucursal() }
            _uiState.update { it.copy(mostrarDialogoDescartar = true) }
        } else {
            iniciarNuevaSucursal()
        }
    }

    fun solicitarCerrarPanel() {
        if (_uiState.value.hayCambiosSinGuardar) {
            sucursalPendiente = null
            accionPendienteDescartar = { cerrarPanel() }
            _uiState.update { it.copy(mostrarDialogoDescartar = true) }
        } else {
            cerrarPanel()
        }
    }

    fun avanzarPasoCreacion() {
        val s = _uiState.value
        // El paso actual debe cumplir las reglas completas antes de avanzar:
        // si algo falla, la persona se queda aquí viendo el aviso en el campo.
        val erroresPaso = SucursalValidador.validarPaso(s, s.pasoActual)
        if (erroresPaso.isNotEmpty()) {
            _uiState.update { it.copy(formErrores = it.formErrores + erroresPaso) }
            return
        }
        val clavesSuperadas = SucursalValidador.clavesDelPaso(s.pasoActual)
        _uiState.update {
            it.copy(
                formErrores = it.formErrores - clavesSuperadas,
                pasoActual = (it.pasoActual + 1).coerceAtMost(3)
            )
        }
    }

    fun retrocederPasoCreacion() {
        _uiState.update { it.copy(pasoActual = (it.pasoActual - 1).coerceAtLeast(1)) }
    }

    fun cerrarPanel() {
        _uiState.update {
            it.copy(
                esModoCreacion = false,
                sucursalSeleccionada = null,
                formErrores = emptyMap(),
                pasoActual = 1
            )
        }
    }

    fun solicitarVolver(onVolver: () -> Unit) {
        if (_uiState.value.hayCambiosSinGuardar) {
            sucursalPendiente = null
            accionPendienteDescartar = onVolver
            _uiState.update { it.copy(mostrarDialogoDescartar = true) }
        } else {
            onVolver()
        }
    }

    fun seguirEditando() {
        sucursalPendiente = null
        accionPendienteDescartar = null
        _uiState.update { it.copy(mostrarDialogoDescartar = false) }
    }

    fun confirmarDescartar() {
        _uiState.update { it.copy(mostrarDialogoDescartar = false) }
        val accion = accionPendienteDescartar
        accionPendienteDescartar = null
        val pendiente = sucursalPendiente
        sucursalPendiente = null

        when {
            accion != null -> accion()
            pendiente != null -> seleccionarSucursal(pendiente)
            else -> cerrarPanel()
        }
    }

    fun seleccionarSucursal(sucursal: Sucursal) {
        _uiState.update { currentState ->
            val updated = currentState.copy(
                sucursalSeleccionada = sucursal,
                esModoCreacion = false,
                formErrores = emptyMap(),
                mensajeExito = null,
                mensajeError = null,
                errorGuardado = null
            )
            cargarFormularioDesdeSucursal(updated, sucursal)
        }
    }

    fun iniciarNuevaSucursal() {
        val s = _uiState.value

        // FASE F2: Candado de orden - NO se puede crear sede sin emisor fiscal completo y verificado
        if (!s.emisorFiscalCompleto) {
            _uiState.update { it.copy(mostrarDialogoEmisorIncompleto = true) }
            return
        }

        // Verdad honesta: si BRIXO no configuró el límite, no se simula un cupo falso.
        if (s.limiteNoConfigurado) {
            _uiState.update { it.copy(mensajeError = "El límite de sedes de tu plan no está configurado por BRIXO. Contacta a soporte para habilitarlo.") }
            return
        }
        if (!s.puedeCrearMas) {
            _uiState.update { it.copy(mostrarDialogoLimite = true) }
            return
        }

        // Paridad con el servidor: el código sugerido usa el mismo algoritmo de max numérico + 1
        // (no size+1 que colisiona tras borrar una sede intermedia — Bug 4 corregido).
        val codigoSugerido = SucursalValidador.sugerirSiguienteCodigo(s.sucursales)

        _uiState.update {
            it.copy(
                esModoCreacion = true,
                sucursalSeleccionada = null,
                pasoActual = 1,
                formNombre = "",
                formDireccion = "",
                formTelefono = "",
                formResponsable = "",
                formCodigoInterno = codigoSugerido,
                formLatitud = null,
                formLongitud = null,
                formActiva = true,
                formPagosSeleccionados = com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS.map { it.id }.toSet(),
                formErrores = emptyMap(),
                mensajeExito = null,
                mensajeError = null,
                errorGuardado = null
            )
        }
    }

    fun onFieldChanged(field: String, value: String) {
        _uiState.update { currentState ->
            val nextErrors = currentState.formErrores.toMutableMap().apply { remove(field) }
            when (field) {
                "nombre" -> currentState.copy(formNombre = value, formErrores = nextErrors, mensajeError = null, errorGuardado = null)
                "direccion" -> currentState.copy(formDireccion = value, formErrores = nextErrors, mensajeError = null, errorGuardado = null)
                "telefono" -> currentState.copy(formTelefono = value.filter { it.isDigit() || it == '+' || it == ' ' }, formErrores = nextErrors, mensajeError = null, errorGuardado = null)
                "responsable" -> currentState.copy(formResponsable = value, formErrores = nextErrors, mensajeError = null, errorGuardado = null)
                "codigoInterno" -> currentState.copy(formCodigoInterno = value.uppercase(), formErrores = nextErrors, mensajeError = null, errorGuardado = null)
                else -> currentState
            }
        }
    }

    fun onActivaChanged(activa: Boolean) {
        if (bloquearSiNoEsPrincipal()) {
            return
        }
        _uiState.update { it.copy(formActiva = activa) }
    }

    fun onPagoSeleccionadoChanged(tipoId: String, seleccionado: Boolean) {
        _uiState.update { current ->
            val actuales = current.formPagosSeleccionados.toMutableSet()
            if (seleccionado) actuales.add(tipoId) else actuales.remove(tipoId)
            current.copy(formPagosSeleccionados = actuales)
        }
    }

    fun setFiltroEstado(estado: String) {
        _uiState.update { it.copy(filtroEstado = estado) }
    }

    fun onAddressSelected(direccion: String, latitud: Double?, longitud: Double?) {
        _uiState.update { currentState ->
            val nextErrors = currentState.formErrores.toMutableMap().apply { remove("direccion") }
            currentState.copy(
                formDireccion = direccion,
                formLatitud = latitud,
                formLongitud = longitud,
                formErrores = nextErrors
            )
        }
    }

    fun guardarSucursal() {
        if (bloquearSiNoEsPrincipal()) {
            return
        }
        val s = _uiState.value
        if (!s.esModoCreacion && !s.hayCambiosSinGuardar) return

        val errores = SucursalValidador.validarFormulario(s)
        if (errores.isNotEmpty()) {
            // En creación: regresar al paso del primer error para que la persona
            // vea el aviso justo en el campo por corregir (cero botón mudo).
            // Todo lo escrito se conserva intacto para corregir y reintentar.
            val pasoDestino = if (s.esModoCreacion) SucursalValidador.pasoDelPrimerError(errores) else s.pasoActual
            _uiState.update { it.copy(formErrores = errores, pasoActual = pasoDestino) }
            return
        }

        val nombreTrim = s.formNombre.trim()
        val direccionTrim = s.formDireccion.trim()
        val telefonoTrim = s.formTelefono.trim()
        val responsableTrim = s.formResponsable.trim()
        val idAguardar = if (s.esModoCreacion) "" else (s.sucursalSeleccionada?.id ?: "")

        if (s.esModoCreacion && !s.emisorFiscalCompleto) {
            _uiState.update {
                it.copy(
                    mensajeError = "Debes configurar y verificar la Facturación Electrónica en la Sede Principal antes de crear nuevas sedes.",
                    mostrarDialogoEmisorIncompleto = true
                )
            }
            return
        }

        if (s.esModoCreacion && !s.puedeCrearMas) {
            _uiState.update {
                it.copy(
                    mensajeError = "Has alcanzado el límite de ${s.maxSucursales} sedes contratadas en tu plan. Contacta a BRIXO para ampliar tu cobertura.",
                    mostrarDialogoLimite = true
                )
            }
            return
        }

        // Reactivar una sede en mantenimiento no libera ni consume cupo extra:
        // la sede nunca dejó de existir ni de ocupar su lugar en el plan.
        // Solo eliminar una sede libera cupo (R25).

        val clienteId = s.clienteId
        if (clienteId.isBlank()) {
            _uiState.update { it.copy(mensajeError = "No se pudo identificar la sesión de la farmacia.") }
            return
        }

        val esSedePrincipal = !s.esModoCreacion && s.sucursalSeleccionada?.esPrincipal == true
        val codigoFijo = if (esSedePrincipal) "SEDE-01" else (s.sucursalSeleccionada?.codigoInterno?.ifBlank { s.formCodigoInterno } ?: s.formCodigoInterno).trim()
        val estadoActivoReal = if (esSedePrincipal) true else s.formActiva
        val pagosSucursalNueva: Set<String>? = if (s.esModoCreacion) {
            s.formPagosSeleccionados
        } else null

        // Bloqueo inmediato del botón (<50ms)
        _uiState.update { it.copy(guardando = true, mensajeError = null, mensajeExito = null) }

        viewModelScope.launch {
            try {
                val sucursalAguardar = Sucursal(
                    id = idAguardar,
                    nombre = nombreTrim,
                    direccion = direccionTrim,
                    telefono = telefonoTrim,
                    latitud = s.formLatitud,
                    longitud = s.formLongitud,
                    esPrincipal = esSedePrincipal,
                    activa = estadoActivoReal,
                    responsable = responsableTrim,
                    codigoInterno = codigoFijo
                )

                repository.guardarSucursal(clienteId, sucursalAguardar, pagosSucursalNueva)

                _uiState.update {
                    it.copy(
                        guardando = false,
                        esModoCreacion = false,
                        sucursalSeleccionada = null,
                        errorGuardado = null,
                        mensajeExito = if (s.esModoCreacion) "¡Sede registrada exitosamente!" else "Cambios guardados correctamente."
                    )
                }
            } catch (e: Exception) {
                Log.e("SucursalesViewModel", "Error al guardar sucursal: ${e.message}", e)
                val esLimite = e.message?.contains("LIMITE_ALCANZADO") == true
                val error = SucursalValidador.traducirErrorGuardado(e)
                _uiState.update {
                    it.copy(
                        guardando = false,
                        // Si es límite, el diálogo detallado es la única fuente (evita Toast redundante/contradictorio).
                        // Para el resto, el aviso lleva la causa real ya clasificada (R28).
                        mensajeError = if (esLimite) null else error.mensaje,
                        errorGuardado = if (esLimite) null else error,
                        mostrarDialogoLimite = esLimite
                    )
                }
            }
        }
    }

    fun solicitarEliminar() {
        if (bloquearSiNoEsPrincipal()) {
            return
        }
        val s = _uiState.value
        val sel = s.sucursalSeleccionada ?: return
        if (sel.esPrincipal) {
            _uiState.update { it.copy(mensajeError = "La Sede Principal no puede ser eliminada.") }
            return
        }

        viewModelScope.launch {
            try {
                val listaColaboradores = repository.obtenerColaboradoresDeSucursal(s.clienteId, sel.id)

                // Sede de destino por defecto (primera sede activa distinta a la que se elimina, o "principal")
                val sedeDefecto = s.sucursales.firstOrNull { it.id != sel.id && it.activa }?.id ?: "principal"
                val mapaInicial = listaColaboradores.associate { it.id to sedeDefecto }

                _uiState.update {
                    it.copy(
                        mostrarDialogoEliminar = true,
                        colaboradoresAsignados = listaColaboradores,
                        colaboradoresAsignadosNombres = listaColaboradores.map { c -> c.nombre },
                        pasoEliminarSede = if (listaColaboradores.isNotEmpty()) 1 else 2,
                        opcionMacroEliminarPersonal = if (listaColaboradores.isNotEmpty()) "REUBICAR" else "SIN_PERSONAL",
                        subOpcionReubicar = "TODOS_IGUAL",
                        sedeDestinoTodosId = sedeDefecto,
                        mapaDestinoIndividual = mapaInicial
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        mensajeError = "No se pudo verificar quiénes trabajan en la sede (${e.message ?: "error de red"}). " +
                            "No se elimina nada hasta poder confirmarlo. Revisa tu conexión e intenta de nuevo."
                    )
                }
            }
        }
    }

    fun seleccionarOpcionMacroEliminarPersonal(opcion: String) {
        _uiState.update {
            it.copy(
                opcionMacroEliminarPersonal = opcion,
                pasoEliminarSede = 2
            )
        }
    }

    fun setSubOpcionReubicar(subOpcion: String) {
        _uiState.update { it.copy(subOpcionReubicar = subOpcion) }
    }

    fun setSedeDestinoTodos(sucursalId: String) {
        _uiState.update { it.copy(sedeDestinoTodosId = sucursalId) }
    }

    fun setSedeDestinoIndividual(colaboradorId: String, sucursalId: String) {
        _uiState.update {
            val mapa = it.mapaDestinoIndividual.toMutableMap()
            mapa[colaboradorId] = sucursalId
            it.copy(mapaDestinoIndividual = mapa)
        }
    }

    fun volverPasoEliminarSede() {
        _uiState.update {
            if (it.pasoEliminarSede == 2 && it.colaboradoresAsignados.isNotEmpty()) {
                it.copy(pasoEliminarSede = 1)
            } else {
                it.copy(mostrarDialogoEliminar = false, pasoEliminarSede = 0)
            }
        }
    }

    fun confirmarEliminar() {
        if (bloquearSiNoEsPrincipal()) {
            return
        }
        val s = _uiState.value
        val sel = s.sucursalSeleccionada ?: return
        val clienteId = s.clienteId
        if (clienteId.isBlank()) return

        // Construir modelo de manejo de personal según la selección en 2 pasos
        val manejoPersonal = SucursalValidador.construirManejoPersonal(s)

        _uiState.update { it.copy(guardando = true, mostrarDialogoEliminar = false, pasoEliminarSede = 0) }

        viewModelScope.launch {
            try {
                repository.eliminarSucursal(clienteId, sel.id, manejoPersonal)
                _uiState.update {
                    it.copy(
                        guardando = false,
                        sucursalSeleccionada = null,
                        mensajeExito = SucursalValidador.mensajeExitoEliminacion(
                            sel.nombre,
                            manejoPersonal,
                            s.colaboradoresAsignados.size
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        guardando = false,
                        mensajeError = e.message ?: "Error al eliminar sucursal."
                    )
                }
            }
        }
    }

    fun cerrarDialogos() {
        sucursalPendiente = null
        accionPendienteDescartar = null
        _uiState.update {
            it.copy(
                mostrarDialogoLimite = false,
                mostrarDialogoEliminar = false,
                mostrarDialogoDescartar = false,
                mostrarDialogoEmisorIncompleto = false
            )
        }
    }

    fun cerrarDialogoEmisorIncompleto() {
        _uiState.update { it.copy(mostrarDialogoEmisorIncompleto = false) }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(mensajeExito = null, mensajeError = null, errorGuardado = null) }
    }

    fun reintentarCarga() {
        _uiState.update { it.copy(mensajeError = null, cargando = true) }
        cargarDatos()
    }

    private fun cargarFormularioDesdeSucursal(state: SucursalesUiState, sucursal: Sucursal): SucursalesUiState {
        return state.copy(
            formNombre = sucursal.nombre,
            formDireccion = sucursal.direccion,
            formTelefono = sucursal.telefono,
            formResponsable = sucursal.responsable,
            formCodigoInterno = sucursal.codigoInterno,
            formLatitud = sucursal.latitud,
            formLongitud = sucursal.longitud,
            formActiva = sucursal.activa,
            formErrores = emptyMap()
        )
    }
}
