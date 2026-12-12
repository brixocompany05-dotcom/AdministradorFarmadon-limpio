package com.app.administradorfarmadon.configuracion.usuarios.logica

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.usuarios.datos.UsuarioFarmacia
import com.app.administradorfarmadon.configuracion.usuarios.datos.UsuariosRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UsuariosViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: UsuariosRepository = UsuariosRepository()
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(UsuariosUiState())
    val uiState: StateFlow<UsuariosUiState> = _uiState.asStateFlow()

    private val TAG = "UsuariosViewModel"

    private var usuarioPendiente: UsuarioFarmacia? = null
    private var recontratacionPendiente: Boolean = false
    private var alternarBajasPendiente: Boolean = false
    private var accionPendienteVolver: (() -> Unit)? = null
    private var observadoresJob: Job? = null
    private var jobHerramientas: Job? = null

    init {
        iniciarObservadores()
    }

    /**
     * Pone en marcha las escuchas en vivo de la pantalla (red, roles, plan,
     * sedes y colaboradores). Se cancela y relanza al reintentar la carga.
     */
    private fun iniciarObservadores() {
        observadoresJob?.cancel()
        observadoresJob = viewModelScope.launch {
            _uiState.update { it.copy(cargando = true) }

            val clienteId = repository.obtenerClienteIdActual()
            val currentUid = repository.obtenerUsuarioActualUid()
            _uiState.update { it.copy(clienteId = clienteId, usuarioActualUid = currentUid) }

            if (clienteId.isBlank()) {
                Log.w(TAG, "No se encontró clienteId para el usuario actual.")
                _uiState.update { it.copy(cargando = false, mensajeError = "No se pudo identificar la farmacia activa.") }
                return@launch
            }

            // 0. Red en vivo (precedente: LoginViewModel): alimenta el candado
            // de guardado para no intentar escrituras sin salida real.
            launch {
                NetworkHealthMonitor.status.collect { status ->
                    _uiState.update { it.copy(estadoRed = status) }
                }
            }

            // 1. Escuchar Roles de Farmacia (Excluyendo Dueño)
            launch {
                repository.observarRoles().collect { roles ->
                    _uiState.update { currentState ->
                        val rolPorDefecto = roles.firstOrNull { it.nombre.equals("Cajero", ignoreCase = true) } ?: roles.firstOrNull()
                        val formRolId = if (currentState.formRolId.isBlank()) (rolPorDefecto?.id ?: "") else currentState.formRolId
                        val formRolNombre = if (currentState.formRolNombre.isBlank()) (rolPorDefecto?.nombre ?: "") else currentState.formRolNombre
                        currentState.copy(
                            roles = roles,
                            formRolId = formRolId,
                            formRolNombre = formRolNombre
                        )
                    }
                }
            }

            // 2. Escuchar Herramientas del Plan Contratado (para selector por usuario) — R8 vivo
            observarHerramientasDelPlan(clienteId)

            // 3. Escuchar Sucursales de la Farmacia + puerta multi-sede del plan.
            // Sin plan multi no existe "todas" (imposibilidad, no error).
            launch {
                repository.observarPlanMultiSede(clienteId)
                    .catch { emit(false) }
                    .collect { permite ->
                        _uiState.update { it.copy(planPermiteMultiSede = permite) }
                        if (!permite) {
                            val actual = _uiState.value
                            if (actual.esModoCreacion && actual.formSucursalId == "todas") {
                                val principal = actual.sucursales.firstOrNull { it.esPrincipal }
                                    ?: actual.sucursales.firstOrNull()
                                if (principal != null) {
                                    _uiState.update {
                                        it.copy(
                                            formSucursalId = principal.id,
                                            formSucursalNombre = principal.nombre
                                        )
                                    }
                                }
                            }
                        }
                    }
            }
            launch {
                repository.observarSucursales(clienteId)
                    .catch { e ->
                        emit(emptyList<Sucursal>())
                        _uiState.update { it.copy(mensajeError = "No se pudieron cargar las sedes: ${e.message}", cargando = false) }
                    }
                    .collect { sucursales ->
                        _uiState.update { actual ->
                            val conSedes = actual.copy(sucursales = sucursales)
                            // Vigía de sede viva: si la sede elegida desapareció de la
                            // lista en vivo, se advierte en el campo antes de guardar.
                            // Solo gobierna su caso; con sede en blanco o itinerante
                            // no toca los errores (pertenecen a otras validaciones).
                            if (conSedes.formSucursalId.isBlank() || conSedes.formSucursalId == "todas") {
                                conSedes
                            } else {
                                val avisoSede = UsuarioValidador.validarSedeSigueViva(
                                    conSedes.formSucursalId,
                                    sucursales
                                )
                                val errores = conSedes.formErrores.toMutableMap()
                                if (avisoSede != null) errores["sucursal"] = avisoSede else errores.remove("sucursal")
                                conSedes.copy(formErrores = errores)
                            }
                        }
                    }
            }

            // 4. Escuchar Usuarios en Tiempo Real (incluye dados de baja para la sección de recontratación)
            launch {
                repository.observarUsuarios(clienteId, incluirDadasDeBaja = true)
                    .catch { e ->
                        emit(emptyList<UsuarioFarmacia>())
                        _uiState.update { it.copy(mensajeError = "No se pudieron cargar los colaboradores: ${e.message}", cargando = false) }
                    }
                    .collect { usuarios ->
                        _uiState.update { currentState ->
                        val seleccionActual = currentState.usuarioSeleccionado
                        val seleccionActualizada = if (seleccionActual != null) {
                            usuarios.find { it.id == seleccionActual.id }
                        } else {
                            null
                        }

                        val actualizado = currentState.copy(
                            usuarios = usuarios,
                            usuarioSeleccionado = if (!currentState.esModoCreacion) seleccionActualizada else currentState.usuarioSeleccionado,
                            cargando = false,
                            mensajeError = if (usuarios.isNotEmpty() && currentState.mensajeError?.contains("cargar", ignoreCase = true) == true) null else currentState.mensajeError
                        )

                        val erroresActualizados = UsuarioValidador.revalidarDuplicadosEnTiempoReal(actualizado)
                        val conErroresReactivos = actualizado.copy(
                            formErrores = actualizado.formErrores.filterKeys { it !in setOf("dni", "telefono", "email") } + erroresActualizados
                        )

                        if (!currentState.esModoCreacion && seleccionActualizada != null) {
                            if (!currentState.hayCambiosSinGuardar) {
                                cargarFormularioDesdeUsuario(conErroresReactivos, seleccionActualizada)
                            } else {
                                conErroresReactivos
                            }
                        } else if (!currentState.esModoCreacion && seleccionActual != null && seleccionActualizada == null) {
                            // El colaborador seleccionado fue dado de baja remotamente
                            conErroresReactivos.copy(
                                usuarioSeleccionado = null,
                                mensajeError = "El colaborador \"${seleccionActual.nombre}\" ya no está disponible (fue dado de baja)."
                            )
                        } else {
                            conErroresReactivos
                        }
                    }
                }
            }
        }
    }

    private fun observarHerramientasDelPlan(clienteId: String) {
        jobHerramientas?.cancel()
        if (clienteId.isBlank()) {
            _uiState.update { it.copy(herramientasPlan = emptyList(), cargandoHerramientas = false) }
            return
        }
        jobHerramientas = viewModelScope.launch {
            repository.observarHerramientasDelPlan(clienteId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando herramientas del plan: ${e.message}", e)
                    _uiState.update { it.copy(errorHerramientas = true, cargandoHerramientas = false) }
                }
                .collect { resueltas ->
                    if (resueltas.error) {
                        _uiState.update { it.copy(errorHerramientas = true, cargandoHerramientas = false) }
                    } else {
                        _uiState.update {
                            it.copy(
                                herramientasPlan = resueltas.herramientas,
                                planNombre = resueltas.planNombre,
                                cargandoHerramientas = false,
                                errorHerramientas = false
                            )
                        }
                        val s = _uiState.value
                        if (s.esModoCreacion && s.formPermisosModulos.isEmpty() && resueltas.herramientas.isNotEmpty()) {
                            val preset = PresetPermisosRol.permisosPara(s.formRolNombre, resueltas.herramientas)
                            _uiState.update { it.copy(formPermisosModulos = preset) }
                        }
                        if (s.esModoCreacion && s.formPermisosEspeciales.isEmpty()) {
                            val especiales = PresetPermisosRol.permisosEspecialesPara(s.formRolNombre)
                            _uiState.update { it.copy(formPermisosEspeciales = especiales) }
                        }
                    }
                }
        }
    }

    /** Reintenta la carga del plan contratado tras un fallo de red o permisos (R3: todo error tiene salida). */
    fun reintentarHerramientas() {
        val clienteId = _uiState.value.clienteId
        if (clienteId.isBlank()) return
        _uiState.update { it.copy(cargandoHerramientas = true, errorHerramientas = false) }
        observarHerramientasDelPlan(clienteId)
    }

    override fun onCleared() {
        jobHerramientas?.cancel()
        observadoresJob?.cancel()
        super.onCleared()
    }

    fun solicitarSeleccionarUsuario(usuario: UsuarioFarmacia) {
        if (_uiState.value.guardando) return
        if (usuario.esDueno) {
            _uiState.update {
                it.copy(mensajeError = "La cuenta del dueño es intocable: no se puede editar, suspender ni dar de baja.")
            }
            return
        }
        if (_uiState.value.hayCambiosSinGuardar && _uiState.value.usuarioSeleccionado?.id != usuario.id) {
            usuarioPendiente = usuario
            _uiState.update { it.copy(mostrarDialogoDescartar = true) }
        } else {
            seleccionarUsuario(usuario)
        }
    }

    fun solicitarIniciarNuevoUsuario() {
        if (_uiState.value.guardando) return
        if (_uiState.value.hayCambiosSinGuardar && !_uiState.value.esModoCreacion) {
            usuarioPendiente = null
            _uiState.update { it.copy(mostrarDialogoDescartar = true) }
        } else {
            iniciarNuevoUsuario()
        }
    }

    fun solicitarVolver(onVolver: () -> Unit) {
        if (_uiState.value.guardando) return
        if (_uiState.value.hayCambiosSinGuardar) {
            accionPendienteVolver = onVolver
            _uiState.update { it.copy(mostrarDialogoDescartar = true) }
        } else {
            onVolver()
        }
    }

    fun solicitarCerrarPanel() {
        if (_uiState.value.guardando) return
        if (_uiState.value.hayCambiosSinGuardar) {
            usuarioPendiente = null
            _uiState.update { it.copy(mostrarDialogoDescartar = true) }
        } else {
            cerrarPanel()
        }
    }

    fun cerrarPanel() {
        _uiState.update {
            it.copy(
                esModoCreacion = false,
                usuarioSeleccionado = null,
                formPassword = "",
                formErrores = emptyMap(),
                pestanaActiva = 0
            )
        }
    }

    fun confirmarDescartar() {
        _uiState.update { it.copy(mostrarDialogoDescartar = false) }
        val accionVolver = accionPendienteVolver
        if (accionVolver != null) {
            accionPendienteVolver = null
            accionVolver()
            return
        }
        if (alternarBajasPendiente) {
            alternarBajasPendiente = false
            usuarioPendiente = null
            recontratacionPendiente = false
            toggleVerDadasDeBaja()
            return
        }
        val pendiente = usuarioPendiente
        if (pendiente != null) {
            usuarioPendiente = null
            if (recontratacionPendiente) {
                recontratacionPendiente = false
                abrirRecontratacion(pendiente)
            } else {
                seleccionarUsuario(pendiente)
            }
        } else {
            cerrarPanel()
        }
    }

    fun seleccionarUsuario(usuario: UsuarioFarmacia) {
        if (usuario.esDueno) {
            _uiState.update {
                it.copy(mensajeError = "La cuenta del dueño es intocable: no se puede editar, suspender ni dar de baja.")
            }
            return
        }
        _uiState.update { currentState ->
            val updated = currentState.copy(
                usuarioSeleccionado = usuario,
                esModoCreacion = false,
                formPassword = "",
                formErrores = emptyMap(),
                mensajeExito = null,
                mensajeError = null,
                solicitandoClaveSoporte = false,
                solicitudClaveEnviadaEmail = null,
                pestanaActiva = 0
            )
            cargarFormularioDesdeUsuario(updated, usuario)
        }
    }

    fun iniciarNuevoUsuario() {
        val s = _uiState.value
        val primerRol = s.roles.firstOrNull { it.nombre.equals("Cajero", ignoreCase = true) } ?: s.roles.firstOrNull()
        val primeraSede = s.sucursales.firstOrNull { it.esPrincipal } ?: s.sucursales.firstOrNull()
        val multisedeOperativa = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
            .hayOtrasSedesOperativas(s.planPermiteMultiSede, s.sucursales.count { it.activa })
        // R1: sin plan multi ni >1 sede activa, el itinerante no existe ni como default.
        val sedeInicialId = if (multisedeOperativa) (primeraSede?.id ?: "todas") else (primeraSede?.id ?: "")
        val sedeInicialNombre = if (multisedeOperativa) (primeraSede?.nombre ?: "Todas las Sedes") else (primeraSede?.nombre ?: "")

        // Inicializar permisos con la matriz profesional del rol elegido.
        // Si el plan aún está cargando, el observador aplicará el preset cuando
        // lleguen las herramientas (nunca se deja al cajero con todo encendido).
        val permisosIniciales = PresetPermisosRol.permisosPara(
            rolNombre = primerRol?.nombre ?: "Cajero",
            herramientas = s.herramientasPlan
        )
        _uiState.update {
            it.copy(
                esModoCreacion = true,
                usuarioSeleccionado = null,
                formNombre = "",
                formDni = "",
                formTelefono = "",
                formEmail = "",
                formPassword = "",
                formRolId = primerRol?.id ?: "",
                formRolNombre = primerRol?.nombre ?: "Cajero",
                formSucursalId = sedeInicialId,
                formSucursalNombre = sedeInicialNombre,
                formAcceso = true,
                formErrores = emptyMap(),
                mensajeExito = null,
                mensajeError = null,
                solicitandoClaveSoporte = false,
                solicitudClaveEnviadaEmail = null,
                formPermisosModulos = permisosIniciales,
                formPermisosEspeciales = PresetPermisosRol.permisosEspecialesPara(
                    rolNombre = primerRol?.nombre ?: "Cajero"
                ),
                pestanaActiva = 0
            )
        }
    }

    fun onFieldChanged(field: String, value: String) {
        _uiState.update { currentState ->
            UsuarioValidador.procesarCambioCampo(currentState, field, value)
        }
    }

    fun onRolSelected(rolId: String, rolNombre: String) {
        _uiState.update { current ->
            // El rol trae su matriz profesional tanto al crear como al cambiar
            // de rol en una ficha existente. El dueño puede ajustar después
            // con los switches o volver a aplicar los recomendados.
            val permisos = if (current.herramientasPlan.isNotEmpty()) {
                PresetPermisosRol.permisosPara(rolNombre, current.herramientasPlan)
            } else {
                current.formPermisosModulos
            }
            val especiales = PresetPermisosRol.permisosEspecialesPara(rolNombre)
            current.copy(
                formRolId = rolId,
                formRolNombre = rolNombre,
                formPermisosModulos = permisos,
                formPermisosEspeciales = especiales
            )
        }
    }

    fun onSucursalSelected(sucursalId: String, sucursalNombre: String) {
        val actual = _uiState.value
        val multisedeOperativa = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
            .hayOtrasSedesOperativas(actual.planPermiteMultiSede, actual.sucursales.count { it.activa })
        // Defensa en profundidad: el panel ya oculta "todas" si no hay varias sedes activas en plan multi,
        // pero ningún camino programático puede crear un itinerante cuando solo opera 1 sede.
        if (sucursalId == "todas" && !multisedeOperativa) {
            val motivo = if (!actual.planPermiteMultiSede) {
                "Tu plan actual solo permite operar en una sede."
            } else {
                "Solo tienes una sede activa. Crea otra sede para asignar personal itinerante."
            }
            _uiState.update { it.copy(mensajeError = motivo) }
            return
        }
        _uiState.update { it.copy(formSucursalId = sucursalId, formSucursalNombre = sucursalNombre) }
    }

    fun onAccesoChanged(acceso: Boolean) {
        _uiState.update { it.copy(formAcceso = acceso) }
    }

    /** Aplica en un toque el correo sugerido a partir del nombre del colaborador. */
    fun aplicarSugerenciaCorreo(correoSugerido: String) {
        if (correoSugerido.isBlank()) return
        onFieldChanged("email", correoSugerido)
    }

    /** Genera en un toque una contraseña inicial legible para evitar fatiga al crear cuentas. */
    fun generarClaveFacilInicial() {
        val clave = UsuarioValidador.generarClaveFacil(_uiState.value.formNombre)
        onFieldChanged("password", clave)
    }

    fun onPermisoModuloChanged(modulo: String, habilitado: Boolean) {
        _uiState.update { current ->
            // Si es primera edición de usuario migrado (mapa vacío), inicializar con
            // todas las herramientas del plan en true, luego aplicar el toggle.
            // Así no se deja mapa con una sola clave y el resto huérfano.
            val base = if (current.formPermisosModulos.isEmpty() && current.herramientasPlan.isNotEmpty()) {
                current.herramientasPlan.associate { it.modulo to true }.toMutableMap()
            } else {
                current.formPermisosModulos.toMutableMap()
            }
            base[modulo] = habilitado
            // Limpiar permisos que no están en el plan (higiene)
            val planModulos = current.herramientasPlan.map { it.modulo }.toSet()
            val limpio = base.filterKeys { it in planModulos }
            current.copy(formPermisosModulos = limpio)
        }
    }

    fun onToggleTodosPermisos(habilitarTodos: Boolean) {
        _uiState.update { current ->
            val todos = current.herramientasPlan.associate { it.modulo to habilitarTodos }
            current.copy(formPermisosModulos = todos)
        }
    }

    /**
     * Vuelve a cargar la matriz recomendada del rol elegido.
     *
     * Sirve tanto al crear como al editar una ficha existente: si el dueño
     * cambió el rol o movió switches a mano, este botón devuelve el punto de
     * partida profesional sin guardar todavía. Después puede ajustar de nuevo.
     */
    fun aplicarRecomendadosDelRol() {
        _uiState.update { current ->
            if (current.formRolNombre.isBlank()) return@update current
            val modulos = if (current.herramientasPlan.isNotEmpty()) {
                PresetPermisosRol.permisosPara(current.formRolNombre, current.herramientasPlan)
            } else {
                current.formPermisosModulos
            }
            val especiales = PresetPermisosRol.permisosEspecialesPara(current.formRolNombre)
            current.copy(
                formPermisosModulos = modulos,
                formPermisosEspeciales = especiales
            )
        }
    }

    /**
     * Enciende o apaga un permiso especial de la persona.
     *
     * @param clave Clave canónica de [com.app.administradorfarmadon.compartido.logica.PermisosEspeciales].
     * @param habilitado Nuevo estado del interruptor.
     */
    fun onPermisoEspecialChanged(clave: String, habilitado: Boolean) {
        _uiState.update { current ->
            val base = if (current.formPermisosEspeciales.isEmpty()) {
                PresetPermisosRol.permisosEspecialesPara(
                    rolNombre = current.formRolNombre,
                    esDueno = false
                ).toMutableMap()
            } else {
                current.formPermisosEspeciales.toMutableMap()
            }
            base[clave] = habilitado
            current.copy(formPermisosEspeciales = base)
        }
    }

    fun setFiltroRol(rol: String?) {
        _uiState.update { it.copy(filtroRol = rol, verDadasDeBaja = false) }
    }

    fun setBusquedaQuery(query: String) {
        _uiState.update { it.copy(busquedaQuery = query) }
    }

    /**
     * Candado de conexión antes de escribir (evita las causas 1 y 4 del alta).
     *
     * Si no hay salida real, devuelve la guía para la persona y la escritura no
     * se intenta: así no se crea una clave de acceso a medias (correo huérfano).
     * Con conexión lenta o degradada no bloquea: Firebase decide (R11).
     *
     * @return Guía para la persona si no hay salida, o null si se puede intentar.
     */
    private fun bloqueoSinConexion(): String? {
        return if (UsuarioValidador.puedeIntentarGuardado(_uiState.value.estadoRed)) {
            null
        } else {
            NetworkHealthMonitor.mensajePersonalSinConexion()
        }
    }

    /**
     * Guarda la ficha del colaborador (crear o editar).
     *
     * Orden: candado de conexión primero (no se regaña por campos cuando nada
     * se puede guardar), luego validación del formulario y finalmente la
     * escritura por la puerta canónica. Si falla, el formulario se conserva.
     * Si la validación falla, sugiere la primera pestaña con pendiente para que
     * la UI salte sola hasta el problema.
     */
    fun guardarUsuario() {
        val s = _uiState.value
        if (s.guardando) return
        if (!s.esModoCreacion && !s.hayCambiosSinGuardar) return

        val bloqueoRed = bloqueoSinConexion()
        if (bloqueoRed != null) {
            _uiState.update { it.copy(mensajeError = bloqueoRed) }
            return
        }

        val errores = UsuarioValidador.validarFormulario(s)
        if (errores.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    formErrores = errores,
                    pestanaSugerida = UsuarioValidador.primeraPestanaConError(errores)
                )
            }
            return
        }

        // R1: nadie se otorga pases a sí mismo. El panel ya bloquea los controles,
        // pero ningún camino programático puede elevar rol, sede ni herramientas propias.
        if (!s.esModoCreacion) {
            val yo = s.usuarioSeleccionado
            if (yo != null && yo.id == s.usuarioActualUid &&
                (s.formRolId != yo.rolId || s.formSucursalId != yo.sucursalId ||
                    s.formPermisosModulos != yo.permisosModulos ||
                    (yo.permisosEspeciales.isNotEmpty() && s.formPermisosEspeciales != yo.permisosEspeciales))
            ) {
                _uiState.update {
                    it.copy(mensajeError = "No puedes cambiar tu propio rol, sede ni herramientas. Pide a otro administrador o al dueño.")
                }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(guardando = true, mensajeError = null) }
            try {
                // Filtrar permisos solo a módulos del plan (raíz: no guardar basura)
                val permisosFiltrados = s.formPermisosModulos.filterKeys { k -> s.herramientasPlan.any { it.modulo == k } }
                val eraCreacion = s.esModoCreacion
                val passTrim = s.formPassword.trim()
                repository.guardarUsuario(
                    clienteId = s.clienteId,
                    usuarioId = if (s.esModoCreacion) null else s.usuarioSeleccionado?.id,
                    nombre = UsuarioValidador.sanitizarNombre(s.formNombre),
                    dni = UsuarioValidador.normalizarDni(s.formDni),
                    telefono = UsuarioValidador.normalizarTelefono(s.formTelefono),
                    email = UsuarioValidador.normalizarEmail(s.formEmail),
                    password = passTrim.ifBlank { null },
                    rolId = s.formRolId,
                    rolNombre = s.formRolNombre,
                    sucursalId = s.formSucursalId,
                    sucursalNombre = s.formSucursalNombre,
                    acceso = s.formAcceso,
                    permisosModulos = permisosFiltrados,
                    permisosEspeciales = s.formPermisosEspeciales
                )

                _uiState.update {
                    it.copy(
                        guardando = false,
                        esModoCreacion = false,
                        usuarioSeleccionado = null,
                        mensajeExito = if (eraCreacion) "Colaborador registrado exitosamente." else "Datos del colaborador actualizados."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error guardando colaborador: ${e.message}", e)
                val erroresDeCampo = UsuarioValidador.mapearErrorDeCampo(e)
                val mensaje = if (erroresDeCampo.isNotEmpty()) {
                    erroresDeCampo.values.first()
                } else {
                    UsuarioValidador.traducirError(e, "Error al guardar colaborador.")
                }
                _uiState.update {
                    it.copy(
                        guardando = false,
                        formErrores = if (erroresDeCampo.isNotEmpty()) it.formErrores + erroresDeCampo else it.formErrores,
                        mensajeError = mensaje,
                        pestanaSugerida = UsuarioValidador.primeraPestanaConError(erroresDeCampo)
                    )
                }
            }
        }
    }

    fun solicitarSuspender() {
        _uiState.update { it.copy(mostrarDialogoSuspender = true) }
    }

    fun solicitarEliminar() {
        _uiState.update { it.copy(mostrarDialogoEliminar = true, motivoBaja = "") }
    }

    fun setMotivoBaja(motivo: String) {
        _uiState.update { it.copy(motivoBaja = motivo) }
    }

    fun setPestanaActiva(pestana: Int) {
        _uiState.update { it.copy(pestanaActiva = pestana) }
    }

    /**
     * Pide cambiar a la pestaña DADOS DE BAJA (o volver) protegiendo lo escrito.
     *
     * Si el formulario tiene cambios sin guardar, pregunta con el mismo diálogo
     * de descarte que usan volver y cambiar de usuario, en vez de cerrar en seco.
     */
    fun solicitarToggleDadasDeBaja() {
        if (_uiState.value.guardando) return
        if (_uiState.value.hayCambiosSinGuardar) {
            alternarBajasPendiente = true
            _uiState.update { it.copy(mostrarDialogoDescartar = true) }
        } else {
            toggleVerDadasDeBaja()
        }
    }

    fun toggleVerDadasDeBaja() {
        _uiState.update {
            it.copy(
                verDadasDeBaja = !it.verDadasDeBaja,
                usuarioSeleccionado = null,
                esModoCreacion = false,
                filtroRol = null,
                mensajeExito = null,
                mensajeError = null
            )
        }
    }

    /**
     * U1 —” Recontratar: abre la ficha sellada en modo edición.
     * Guardar escribirá dadoDeBaja=false + acceso según formulario, con la MISMA
     * identidad (uid/correo), evitando el choque "correo ya registrado".
     */
    fun recontratarUsuario(usuario: UsuarioFarmacia) {
        if (_uiState.value.guardando) return
        if (_uiState.value.hayCambiosSinGuardar && _uiState.value.usuarioSeleccionado?.id != usuario.id) {
            usuarioPendiente = usuario
            recontratacionPendiente = true
            _uiState.update { it.copy(mostrarDialogoDescartar = true) }
            return
        }
        abrirRecontratacion(usuario)
    }

    /**
     * Abre la ficha sellada en modo edición, sin preguntar (la confirmación de
     * descarte, si hacía falta, ya se resolvió antes de llegar aquí).
     */
    private fun abrirRecontratacion(usuario: UsuarioFarmacia) {
        if (_uiState.value.guardando) return
        if (usuario.esDueno) {
            _uiState.update {
                it.copy(mensajeError = "La cuenta del dueño es intocable: no se puede editar, suspender ni dar de baja.")
            }
            return
        }
        seleccionarUsuario(usuario)
        _uiState.update {
            it.copy(
                formAcceso = true,
                verDadasDeBaja = true,
                mensajeError = null,
                mensajeExito = null,
            )
        }
    }

    /**
     * Confirma la baja del colaborador seleccionado con su motivo.
     *
     * Respeta el candado de conexión como los demás caminos de escritura: sin
     * salida no se intenta y se guía a la persona.
     *
     * @param motivo Motivo de la baja escrito en el diálogo.
     */
    fun confirmarEliminar(motivo: String = _uiState.value.motivoBaja) {
        val s = _uiState.value
        val usuario = s.usuarioSeleccionado ?: return
        val motivoLimpio = motivo.trim().ifBlank { s.motivoBaja.trim() }
        if (motivoLimpio.isBlank()) return

        if (s.guardando) return
        if (usuario.id == s.usuarioActualUid) {
            _uiState.update {
                it.copy(
                    mostrarDialogoEliminar = false,
                    mensajeError = "Operación inválida: No puedes dar de baja tu propia cuenta activa."
                )
            }
            return
        }

        viewModelScope.launch {
            val bloqueoRed = bloqueoSinConexion()
            if (bloqueoRed != null) {
                _uiState.update { it.copy(mostrarDialogoEliminar = false, mensajeError = bloqueoRed) }
                return@launch
            }
            _uiState.update { it.copy(guardando = true, mostrarDialogoEliminar = false, mensajeError = null, mensajeExito = null) }
            try {
                repository.darDeBajaUsuario(
                    clienteId = s.clienteId,
                    usuarioId = usuario.id,
                    nombreUsuario = usuario.nombre,
                    motivo = motivoLimpio
                )

                _uiState.update {
                    it.copy(
                        guardando = false,
                        esModoCreacion = false,
                        usuarioSeleccionado = null,
                        motivoBaja = "",
                        mensajeError = null,
                        mensajeExito = "${usuario.nombre} fue dado de baja. Puedes recontratarlo desde la sección DADOS DE BAJA."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error dando de baja colaborador: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        guardando = false,
                        mensajeExito = null,
                        mensajeError = UsuarioValidador.traducirError(e, "Error al dar de baja al colaborador.")
                    )
                }
            }
        }
    }

    /**
     * Confirma suspender o reactivar el acceso del colaborador seleccionado.
     *
     * Respeta el candado de conexión como los demás caminos de escritura: sin
     * salida no se intenta y se guía a la persona.
     *
     * @param nuevoAcceso true para reactivar, false para suspender.
     */
    fun confirmarCambioAcceso(nuevoAcceso: Boolean) {
        val s = _uiState.value
        val usuario = s.usuarioSeleccionado ?: return
        if (s.guardando) return

        if (usuario.id == s.usuarioActualUid && !nuevoAcceso) {
            _uiState.update {
                it.copy(
                    mostrarDialogoSuspender = false,
                    mensajeError = "Operación inválida: No puedes suspender tu propia cuenta activa."
                )
            }
            return
        }

        viewModelScope.launch {
            val bloqueoRed = bloqueoSinConexion()
            if (bloqueoRed != null) {
                _uiState.update { it.copy(mostrarDialogoSuspender = false, mensajeError = bloqueoRed) }
                return@launch
            }
            _uiState.update { it.copy(guardando = true, mostrarDialogoSuspender = false, mensajeError = null, mensajeExito = null) }
            try {
                val motivo = if (nuevoAcceso) "Reactivación de acceso por administración" else "Suspensión de acceso al punto de venta"
                repository.cambiarEstadoAcceso(s.clienteId, usuario.id, nuevoAcceso, motivo)

                _uiState.update {
                    it.copy(
                        guardando = false,
                        formAcceso = nuevoAcceso,
                        mensajeError = null,
                        mensajeExito = if (nuevoAcceso) "Acceso reactivado correctamente." else "Acceso suspendido correctamente."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error cambiando acceso de colaborador: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        guardando = false,
                        mensajeExito = null,
                        mensajeError = UsuarioValidador.traducirError(e, "Error al cambiar estado de acceso.")
                    )
                }
            }
        }
    }

    fun cerrarDialogos() {
        recontratacionPendiente = false
        alternarBajasPendiente = false
        usuarioPendiente = null
        accionPendienteVolver = null
        _uiState.update {
            it.copy(
                mostrarDialogoSuspender = false,
                mostrarDialogoEliminar = false,
                mostrarDialogoDescartar = false,
                motivoBaja = ""
            )
        }
    }

    fun aplicarDominioEmail(dominio: String) {
        // Candado: el dominio solo aplica en creación. En edición el correo de acceso
        // es la identidad real del colaborador y no se toca desde esta pantalla.
        if (!_uiState.value.esModoCreacion) return
        _uiState.update { currentState ->
            val actual = currentState.formEmail.trim()
            val usuarioParte = if (actual.contains("@")) {
                actual.substringBefore("@")
            } else {
                actual
            }
            val nuevoEmail = if (usuarioParte.isNotBlank()) {
                "$usuarioParte$dominio".lowercase()
            } else {
                dominio.lowercase()
            }
            val nextErrors = currentState.formErrores.toMutableMap().apply { remove("email") }
            currentState.copy(formEmail = nuevoEmail, formErrores = nextErrors)
        }
    }

    /**
     * Envía el correo de restablecimiento de clave al colaborador.
     *
     * Respeta el candado de conexión como los demás caminos de escritura: sin
     * salida no se intenta y se guía a la persona.
     */
    fun solicitarEnviarRestablecimiento() {
        val s = _uiState.value
        if (s.guardando || s.solicitandoClaveSoporte) return
        val email = s.formEmail.trim().lowercase()
        if (email.isBlank() || !UsuarioValidador.esEmailValido(email)) {
            _uiState.update { it.copy(mensajeError = "Ingresa un correo electrónico válido para enviar el restablecimiento.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(solicitandoClaveSoporte = true, mensajeError = null) }
            try {
                val bloqueoRed = bloqueoSinConexion()
                if (bloqueoRed != null) {
                    _uiState.update { it.copy(solicitandoClaveSoporte = false, mensajeError = bloqueoRed) }
                    return@launch
                }
                repository.solicitarClaveASoporte(s.formNombre, email, s.formRolNombre)
                _uiState.update {
                    it.copy(
                        solicitandoClaveSoporte = false,
                        solicitudClaveEnviadaEmail = email,
                        mensajeExito = "Solicitud abierta en Soporte BRIXO para $email. Revisa Soporte al Cliente para ver la clave."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error abriendo soporte de clave: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        solicitandoClaveSoporte = false,
                        mensajeError = UsuarioValidador.traducirError(e, "No se pudo abrir la solicitud en Soporte BRIXO.")
                    )
                }
            }
        }
    }

    /**
     * Consume el salto sugerido de pestaña.
     *
     * La UI lo llama después de saltar, para que la sugerencia sea de un solo
     * uso y no reaparezca en cada recomposición.
     */
    fun consumirPestanaSugerida() {
        val sugerida = _uiState.value.pestanaSugerida
        if (sugerida != null) {
            _uiState.update { it.copy(pestanaSugerida = null, pestanaActiva = sugerida) }
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(mensajeExito = null, mensajeError = null) }
    }

    /** Reintenta cargar toda la pantalla (roles, sucursales, usuarios) si la
     *  carga inicial falló por red o clienteId no resuelto. Sin esto el usuario
     *  quedaría atrapado en un error sin salida (estancamiento). */
    fun reintentarCarga() {
        _uiState.update { it.copy(mensajeError = null, cargando = true) }
        iniciarObservadores()
    }

    private fun cargarFormularioDesdeUsuario(state: UsuariosUiState, usuario: UsuarioFarmacia): UsuariosUiState {
        return UsuarioValidador.mapearFormularioDesdeUsuario(state, usuario)
    }
}
