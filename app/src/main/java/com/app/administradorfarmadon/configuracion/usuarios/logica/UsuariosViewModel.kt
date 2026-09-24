package com.app.administradorfarmadon.configuracion.usuarios.logica

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
    private var accionPendienteVolver: (() -> Unit)? = null
    private var observadoresJob: Job? = null
    private var jobHerramientas: Job? = null

    init {
        iniciarObservadores()
    }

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
                        _uiState.update { it.copy(sucursales = sucursales) }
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

                        val erroresActualizados = revalidarDuplicadosEnTiempoReal(actualizado)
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
                            val todosTrue = resueltas.herramientas.associate { it.modulo to true }
                            _uiState.update { it.copy(formPermisosModulos = todosTrue) }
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
                formErrores = emptyMap()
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
        val pendiente = usuarioPendiente
        if (pendiente != null) {
            usuarioPendiente = null
            seleccionarUsuario(pendiente)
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
                mensajeError = null
            )
            cargarFormularioDesdeUsuario(updated, usuario)
        }
    }

    fun iniciarNuevoUsuario() {
        val s = _uiState.value
        val primerRol = s.roles.firstOrNull { it.nombre.equals("Cajero", ignoreCase = true) } ?: s.roles.firstOrNull()
        val primeraSede = s.sucursales.firstOrNull { it.esPrincipal } ?: s.sucursales.firstOrNull()
        // R1: sin plan multi el itinerante no existe ni como default.
        val sedeInicialId = if (s.planPermiteMultiSede) (primeraSede?.id ?: "todas") else (primeraSede?.id ?: "")
        val sedeInicialNombre = if (s.planPermiteMultiSede) (primeraSede?.nombre ?: "Todas las Sedes") else (primeraSede?.nombre ?: "")

        // Inicializar permisos con todo lo del plan habilitado (herencia base)
        val permisosIniciales = _uiState.value.herramientasPlan.associate { it.modulo to true }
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
                formPermisosModulos = permisosIniciales
            )
        }
    }

    fun onFieldChanged(field: String, value: String) {
        _uiState.update { currentState ->
            val nextErrors = currentState.formErrores.toMutableMap().apply { remove(field) }
            val usuarioActualId = currentState.usuarioSeleccionado?.id ?: ""
            val normalizedState = when (field) {
                "nombre" -> currentState.copy(formNombre = value.take(60), formErrores = nextErrors, mensajeError = null)
                "dni" -> {
                    val dni = normalizarDni(value)
                    val duplicate = if (dni.isNotBlank() && currentState.usuarios.any { it.dni == dni && it.id != usuarioActualId }) {
                        "Ya existe un usuario registrado con este DNI"
                    } else null
                    val errors = nextErrors.apply { if (duplicate != null) put("dni", duplicate) else remove("dni") }
                    currentState.copy(formDni = dni, formErrores = errors, mensajeError = null)
                }
                "telefono" -> {
                    val telefono = normalizarTelefono(value)
                    val duplicate = if (telefono.isNotBlank() && currentState.usuarios.any { normalizarTelefono(it.telefono) == telefono && it.id != usuarioActualId }) {
                        "Este teléfono ya está registrado con otro usuario"
                    } else null
                    val errors = nextErrors.apply { if (duplicate != null) put("telefono", duplicate) else remove("telefono") }
                    currentState.copy(formTelefono = telefono, formErrores = errors, mensajeError = null)
                }
                "email" -> {
                    val email = normalizarEmail(value)
                    val duplicate = if (email.isNotBlank() && currentState.usuarios.any { normalizarEmail(it.email) == email && it.id != usuarioActualId }) {
                        "Ya existe un usuario registrado con este correo"
                    } else null
                    val errors = nextErrors.apply { if (duplicate != null) put("email", duplicate) else remove("email") }
                    currentState.copy(formEmail = email, formErrores = errors, mensajeError = null)
                }
                "password" -> currentState.copy(formPassword = value.trim().take(40), formErrores = nextErrors, mensajeError = null)
                else -> currentState
            }
            normalizedState
        }
    }

    fun onRolSelected(rolId: String, rolNombre: String) {
        _uiState.update { it.copy(formRolId = rolId, formRolNombre = rolNombre) }
    }

    fun onSucursalSelected(sucursalId: String, sucursalNombre: String) {
        // Defensa en profundidad: el panel ya oculta "todas" sin plan multi,
        // pero ningún camino programático puede crear un itinerante sin plan.
        if (sucursalId == "todas" && !_uiState.value.planPermiteMultiSede) {
            _uiState.update {
                it.copy(mensajeError = "Tu plan actual solo permite operar en una sede.")
            }
            return
        }
        _uiState.update { it.copy(formSucursalId = sucursalId, formSucursalNombre = sucursalNombre) }
    }

    fun onAccesoChanged(acceso: Boolean) {
        _uiState.update { it.copy(formAcceso = acceso) }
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

    fun setFiltroRol(rol: String?) {
        _uiState.update { it.copy(filtroRol = rol, verDadasDeBaja = false) }
    }

    fun setBusquedaQuery(query: String) {
        _uiState.update { it.copy(busquedaQuery = query) }
    }

    fun guardarUsuario() {
        val s = _uiState.value
        if (s.guardando) return
        if (!s.esModoCreacion && !s.hayCambiosSinGuardar) return

        val errores = mutableMapOf<String, String>()
        val nombreTrim = s.formNombre.trim()
        val dniTrim = normalizarDni(s.formDni)
        val emailTrim = normalizarEmail(s.formEmail)
        val passTrim = s.formPassword.trim()
        val idAguardar = if (s.esModoCreacion) "" else (s.usuarioSeleccionado?.id ?: "")

        val nombreSanitizado = nombreTrim.split("\\s+".toRegex())
            .filter { it.isNotBlank() }
            .joinToString(" ") { palabra ->
                palabra.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }

        if (nombreSanitizado.isBlank()) {
            errores["nombre"] = "El nombre y apellidos son obligatorios"
        } else if (nombreSanitizado.length < 3) {
            errores["nombre"] = "El nombre debe tener al menos 3 caracteres"
        }

        if (dniTrim.isBlank()) {
            errores["dni"] = "El DNI o documento es obligatorio"
        } else if (dniTrim.length < 6) {
            errores["dni"] = "El documento debe tener al menos 6 dígitos"
        } else if (s.usuarios.any { it.dni.trim() == dniTrim && it.id != idAguardar }) {
            errores["dni"] = "Ya existe un usuario registrado con este DNI"
        }

        val telefonoTrim = normalizarTelefono(s.formTelefono)
        if (telefonoTrim.isBlank()) {
            errores["telefono"] = "El teléfono móvil es obligatorio"
        } else if (s.usuarios.any { it.telefono.trim().filter { c -> c.isDigit() || c == '+' } == telefonoTrim && it.id != idAguardar }) {
            errores["telefono"] = "Este teléfono ya está registrado con otro usuario"
        }

        if (emailTrim.isBlank()) {
            errores["email"] = "El correo electrónico es obligatorio para el acceso"
        } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(emailTrim).matches()) {
            errores["email"] = "Ingresa un correo válido (ej. usuario@gmail.com)"
        } else if (s.usuarios.any { it.email.trim().equals(emailTrim, ignoreCase = true) && it.id != idAguardar }) {
            errores["email"] = "Ya existe un usuario registrado con este correo"
        }

        // Validación de Contraseña de Acceso (Solo en creación)
        if (s.esModoCreacion) {
            if (passTrim.isBlank()) {
                errores["password"] = "Define una contraseña de acceso para el colaborador"
            } else if (passTrim.length < 6) {
                errores["password"] = "La contraseña debe tener al menos 6 caracteres"
            }
        }

        if (s.formRolId.isBlank()) {
            errores["rol"] = "Selecciona un rol para el colaborador"
        }

        // R1: la sede es obligatoria y "todas" exige plan multi. Sin camino
        // alternativo: no se defaultea en silencio a Principal al guardar.
        if (s.formSucursalId.isBlank()) {
            errores["sucursal"] = "Asigna una sede al colaborador"
        } else if (s.formSucursalId == "todas" && !s.planPermiteMultiSede) {
            errores["sucursal"] = "Tu plan actual solo permite operar en una sede. Asigna una sede fija."
        }

        if (errores.isNotEmpty()) {
            _uiState.update { it.copy(formErrores = errores) }
            return
        }

        // R1: nadie se otorga pases a sí mismo. El panel ya bloquea los controles,
        // pero ningún camino programático puede elevar rol, sede ni herramientas propias.
        if (!s.esModoCreacion) {
            val yo = s.usuarioSeleccionado
            if (yo != null && yo.id == s.usuarioActualUid &&
                (s.formRolId != yo.rolId || s.formSucursalId != yo.sucursalId || s.formPermisosModulos != yo.permisosModulos)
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
                repository.guardarUsuario(
                    clienteId = s.clienteId,
                    usuarioId = if (s.esModoCreacion) null else s.usuarioSeleccionado?.id,
                    nombre = nombreSanitizado,
                    dni = dniTrim,
                    telefono = s.formTelefono.trim().filter { it.isDigit() || it == '+' },
                    email = emailTrim,
                    password = passTrim.ifBlank { null },
                    rolId = s.formRolId,
                    rolNombre = s.formRolNombre,
                    sucursalId = s.formSucursalId,
                    sucursalNombre = s.formSucursalNombre,
                    acceso = s.formAcceso,
                    permisosModulos = permisosFiltrados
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
                val erroresDeCampo = mapearErrorDeCampo(e)
                val mensaje = if (erroresDeCampo.isNotEmpty()) {
                    erroresDeCampo.values.first()
                } else {
                    traducirError(e, "Error al guardar colaborador.")
                }
                _uiState.update {
                    it.copy(
                        guardando = false,
                        formErrores = if (erroresDeCampo.isNotEmpty()) it.formErrores + erroresDeCampo else it.formErrores,
                        mensajeError = mensaje
                    )
                }
            }
        }
    }

    fun solicitarSuspender() {
        _uiState.update { it.copy(mostrarDialogoSuspender = true) }
    }

    fun solicitarEliminar() {
        _uiState.update { it.copy(mostrarDialogoEliminar = true) }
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
                mensajeExito = "Modo recontratación: actualiza los datos y guarda para reactivar su acceso. Usa el envío de restablecimiento si no recuerda su clave."
            )
        }
    }

    fun confirmarEliminar(motivo: String) {
        val s = _uiState.value
        val usuario = s.usuarioSeleccionado ?: return
        val motivoLimpio = motivo.trim()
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
                        mensajeError = traducirError(e, "Error al dar de baja al colaborador.")
                    )
                }
            }
        }
    }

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
                        mensajeError = traducirError(e, "Error al cambiar estado de acceso.")
                    )
                }
            }
        }
    }

    fun cerrarDialogos() {
        usuarioPendiente = null
        accionPendienteVolver = null
        _uiState.update {
            it.copy(
                mostrarDialogoSuspender = false,
                mostrarDialogoEliminar = false,
                mostrarDialogoDescartar = false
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

    fun solicitarEnviarRestablecimiento() {
        val s = _uiState.value
        if (s.guardando) return
        val email = s.formEmail.trim().lowercase()
        if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _uiState.update { it.copy(mensajeError = "Ingresa un correo electrónico válido para enviar el restablecimiento.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(guardando = true, mensajeError = null) }
            try {
                repository.enviarRestablecimientoPassword(email)
                _uiState.update {
                    it.copy(
                        guardando = false,
                        mensajeExito = "Se ha enviado un correo a $email para restablecer la contraseña."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error enviando restablecimiento de contraseña: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        guardando = false,
                        mensajeError = traducirError(e, "No se pudo enviar el correo de restablecimiento.")
                    )
                }
            }
        }
    }

    private fun normalizarDni(value: String): String = value.filter { it.isDigit() }.take(12)
    private fun normalizarTelefono(value: String): String = value.filter { it.isDigit() || it == '+' }.take(15)
    private fun normalizarEmail(value: String): String = value.trim().lowercase().take(60)

    private fun mapearErrorDeCampo(e: Exception): Map<String, String> {
        val msg = e.message ?: ""
        return when {
            msg.contains("DNI", ignoreCase = true) -> mapOf("dni" to msg)
            msg.contains("teléfono", ignoreCase = true) || msg.contains("telefono", ignoreCase = true) -> mapOf("telefono" to msg)
            msg.contains("correo", ignoreCase = true) || msg.contains("email", ignoreCase = true) -> mapOf("email" to msg)
            else -> emptyMap()
        }
    }

    private fun revalidarDuplicadosEnTiempoReal(state: UsuariosUiState): Map<String, String> {
        val usuarioActualId = state.usuarioSeleccionado?.id ?: ""
        val errores = mutableMapOf<String, String>()

        val dni = normalizarDni(state.formDni)
        if (dni.isNotBlank() && state.usuarios.any { normalizarDni(it.dni) == dni && it.id != usuarioActualId }) {
            errores["dni"] = "Ya existe un usuario registrado con este DNI"
        }

        val telefono = normalizarTelefono(state.formTelefono)
        if (telefono.isNotBlank() && state.usuarios.any { normalizarTelefono(it.telefono) == telefono && it.id != usuarioActualId }) {
            errores["telefono"] = "Este teléfono ya está registrado con otro usuario"
        }

        val email = normalizarEmail(state.formEmail)
        if (email.isNotBlank() && state.usuarios.any { normalizarEmail(it.email) == email && it.id != usuarioActualId }) {
            errores["email"] = "Ya existe un usuario registrado con este correo"
        }

        return errores
    }

    private fun traducirError(e: Exception, accionDefecto: String): String {
        val msg = e.message ?: ""
        return when {
            msg.contains("PERMISSION_DENIED", ignoreCase = true) ->
                "No tienes permisos suficientes para realizar esta acción. Tus permisos fueron actualizados por la administración."
            msg.contains("UNAVAILABLE", ignoreCase = true) || msg.contains("offline", ignoreCase = true) ->
                "Sin conexión con el servidor. Verifica tu conexión a internet."
            msg.isNotBlank() -> msg
            else -> accionDefecto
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
        // RAÍZ: si usuario ya tiene mapa explícito, es la verdad. Si está vacío (migrado),
        // NO inventar todo true —” dejar vacío para heredar del rol (coherente con Sidebar).
        // El UI mostrará switches según efectivo (ver onPermisoModuloChanged).
        val permisosInit = if (usuario.permisosModulos.isNotEmpty()) {
            usuario.permisosModulos
        } else emptyMap()
        return state.copy(
            formNombre = usuario.nombre,
            formDni = usuario.dni,
            formTelefono = usuario.telefono,
            formEmail = usuario.email,
            formPassword = "",
            formRolId = usuario.rolId,
            formRolNombre = usuario.rolNombre,
            formSucursalId = usuario.sucursalId,
            formSucursalNombre = usuario.sucursalNombre,
            formAcceso = usuario.acceso,
            formErrores = emptyMap(),
            formPermisosModulos = permisosInit
        )
    }
}
