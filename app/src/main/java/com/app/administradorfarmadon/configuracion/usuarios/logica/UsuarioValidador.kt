package com.app.administradorfarmadon.configuracion.usuarios.logica

import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.usuarios.datos.UsuarioFarmacia

/**
 * Un pendiente para poder guardar: qué falta y en qué pestaña se completa.
 *
 * @param texto Etiqueta corta del pendiente (ej. "Clave").
 * @param pestana Pestaña donde se completa ([PestanasUsuarioFormulario]).
 */
data class PendienteGuardado(
    val texto: String,
    val pestana: Int
)

object UsuarioValidador {

    private val ETIQUETAS_PENDIENTE = mapOf(
        "nombre" to "Nombre",
        "dni" to "DNI",
        "telefono" to "Teléfono",
        "email" to "Correo",
        "rol" to "Rol",
        "sucursal" to "Sede",
        "password" to "Clave"
    )

    private val ORDEN_PENDIENTES = listOf(
        "nombre", "dni", "telefono", "email", "rol", "sucursal", "password"
    )

    fun normalizarDni(value: String): String =
        value.filter { it.isDigit() }.take(12)

    fun normalizarTelefono(value: String): String =
        value.filter { it.isDigit() || it == '+' }.take(15)

    fun normalizarEmail(value: String): String =
        value.trim().lowercase().take(60)

    fun sanitizarNombre(value: String): String =
        value.trim().split("\\s+".toRegex())
            .filter { it.isNotBlank() }
            .joinToString(" ") { palabra ->
                palabra.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }

    /**
     * Genera una sugerencia limpia de correo desde el nombre ingresado
     * (p. ej. "María José Pérez" -> "maria.perez@gmail.com") para ahorrar tecleo.
     */
    fun sugerirCorreoDesdeNombre(nombre: String, dominio: String = "@gmail.com"): String {
        val palabras = java.text.Normalizer.normalize(nombre.trim().lowercase(), java.text.Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            .split("\\s+".toRegex())
            .map { it.filter { c -> c in 'a'..'z' || c in '0'..'9' } }
            .filter { it.isNotBlank() }
        if (palabras.isEmpty()) return ""
        val base = when (palabras.size) {
            1 -> palabras.first()
            else -> "${palabras.first()}.${palabras.last()}"
        }.take(32)
        val domLimpio = if (dominio.startsWith("@")) dominio else "@$dominio"
        return "$base$domLimpio"
    }

    /**
     * Genera una clave inicial legible y segura (>= 6 caracteres, sin símbolos
     * ambiguos) para que crear un colaborador tome un solo toque.
     */
    fun generarClaveFacil(nombre: String): String {
        val palabras = java.text.Normalizer.normalize(nombre.trim(), java.text.Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            .split("\\s+".toRegex())
            .map { it.filter { c -> c in 'a'..'z' || c in 'A'..'Z' } }
            .filter { it.isNotBlank() }
        val prefijoCrudo = (palabras.firstOrNull() ?: "Farma").take(5)
        val prefijo = prefijoCrudo.lowercase().replaceFirstChar { it.uppercase() }
            .padEnd(4, 'x')
        val digitos = kotlin.random.Random.nextInt(100, 999)
        return "$prefijo$digitos"
    }

    private val CORREO_VALIDO = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$".toRegex()

    /**
     * Única regla de formato de correo (100% Kotlin, sin Android).
     *
     * Vive aquí para que la pantalla, la puerta de guardado y el envío de
     * restablecimiento opinen lo mismo y para que se pueda probar en JVM.
     *
     * @param email Correo ya normalizado (sin espacios, en minúsculas).
     * @return `true` si tiene forma de correo válido.
     */
    fun esEmailValido(email: String): Boolean = CORREO_VALIDO.matches(email)

    /**
     * Revisa un DNI ya normalizado (solo dígitos).
     *
     * Única definición del mínimo y sus mensajes: la usan el formulario en
     * vivo y la puerta de guardado antes de tocar la red.
     *
     * @param dniNormalizado DNI con solo dígitos.
     * @return Mensaje del problema, o null si está bien.
     */
    fun validarDniBasico(dniNormalizado: String): String? = when {
        dniNormalizado.isBlank() -> "El DNI o documento es obligatorio"
        dniNormalizado.length < 6 -> "El documento debe tener al menos 6 dígitos"
        else -> null
    }

    /**
     * Revisa un teléfono ya normalizado.
     *
     * Única definición del obligatorio y su mensaje: la usan el formulario
     * en vivo y la puerta de guardado antes de tocar la red.
     *
     * @param telefonoNormalizado Teléfono con dígitos (y '+' si lo trae).
     * @return Mensaje del problema, o null si está bien.
     */
    fun validarTelefonoBasico(telefonoNormalizado: String): String? = when {
        telefonoNormalizado.isBlank() -> "El teléfono móvil es obligatorio"
        else -> null
    }

    /**
     * Revisa un correo ya normalizado (formato, no duplicados).
     *
     * Única definición del obligatorio, el formato y sus mensajes: la usan
     * el formulario en vivo y la puerta de guardado antes de tocar la red.
     *
     * @param emailNormalizado Correo sin espacios y en minúsculas.
     * @return Mensaje del problema, o null si está bien.
     */
    fun validarEmailBasico(emailNormalizado: String): String? = when {
        emailNormalizado.isBlank() -> "El correo electrónico es obligatorio para el acceso"
        !esEmailValido(emailNormalizado) -> "Ingresa un correo válido (ej. usuario@gmail.com)"
        else -> null
    }

    /**
     * Revisa la clave inicial al crear un colaborador.
     *
     * Única definición del obligatorio, el mínimo y sus mensajes: la usan el
     * formulario en vivo y la puerta de guardado antes de crear la credencial.
     *
     * @param passwordLimpia Clave sin espacios al borde.
     * @return Mensaje del problema, o null si está bien.
     */
    fun validarPasswordCreacion(passwordLimpia: String): String? = when {
        passwordLimpia.isBlank() -> "Define una contraseña de acceso para el colaborador"
        passwordLimpia.length < 6 -> "La contraseña debe tener al menos 6 caracteres"
        else -> null
    }

    /**
     * Busca si el DNI ya lo usa otro colaborador ACTIVO.
     *
     * Regla BRIXO (14/10): el DNI se libera al dar de baja, así que las fichas
     * archivadas nunca bloquean. Solo choca contra la lista activa.
     *
     * @param dni DNI a revisar.
     * @param idActual Ficha que se está editando (no choca consigo misma).
     * @param usuarios Lista visible (puede incluir dados de baja).
     * @return Mensaje de choque, o null si está libre.
     */
    fun buscarDuplicadoDni(dni: String, idActual: String, usuarios: List<UsuarioFarmacia>): String? {
        val norm = normalizarDni(dni)
        val chocaConActivo = norm.isNotBlank() &&
            usuarios.any { !it.dadoDeBaja && normalizarDni(it.dni) == norm && it.id != idActual }
        return if (chocaConActivo) "Ya existe un usuario registrado con este DNI" else null
    }

    /**
     * Busca si el teléfono ya lo usa otro colaborador ACTIVO.
     *
     * Regla BRIXO (14/10): el teléfono se libera al dar de baja, así que las
     * fichas archivadas nunca bloquean. Solo choca contra la lista activa.
     *
     * @param telefono Teléfono a revisar.
     * @param idActual Ficha que se está editando (no choca consigo misma).
     * @param usuarios Lista visible (puede incluir dados de baja).
     * @return Mensaje de choque, o null si está libre.
     */
    fun buscarDuplicadoTelefono(telefono: String, idActual: String, usuarios: List<UsuarioFarmacia>): String? {
        val norm = normalizarTelefono(telefono)
        val chocaConActivo = norm.isNotBlank() &&
            usuarios.any { !it.dadoDeBaja && normalizarTelefono(it.telefono) == norm && it.id != idActual }
        return if (chocaConActivo) "Este teléfono ya está registrado con otro usuario" else null
    }

    /**
     * Busca si el correo ya lo usa otro colaborador.
     *
     * A diferencia del DNI y el teléfono, el correo NUNCA se libera: sigue
     * atado a la cuenta dada de baja para poder recontratar. Si el correo
     * pertenece a una ficha archivada, se guía a recontratar en vez de bloquear
     * en seco.
     *
     * @param email Correo a revisar.
     * @param idActual Ficha que se está editando (no choca consigo misma).
     * @param usuarios Lista visible (puede incluir dados de baja).
     * @return Mensaje de choque o de guía, o null si está libre.
     */
    fun buscarDuplicadoEmail(email: String, idActual: String, usuarios: List<UsuarioFarmacia>): String? {
        val norm = normalizarEmail(email)
        if (norm.isBlank()) return null
        val chocaConActivo = usuarios.any { !it.dadoDeBaja && normalizarEmail(it.email) == norm && it.id != idActual }
        if (chocaConActivo) return "Ya existe un usuario registrado con este correo"
        val atadoABaja = usuarios.any { it.dadoDeBaja && normalizarEmail(it.email) == norm && it.id != idActual }
        return if (atadoABaja) {
            "Ese correo sigue atado a una cuenta dada de baja. Recontrata esa ficha o usa otro correo."
        } else null
    }

    /**
     * Revisa duplicados mientras la persona escribe, con las mismas reglas que al guardar.
     *
     * Delega en los tres buscadores: una sola definición de qué choca y qué
     * mensaje sale, aquí y al guardar.
     *
     * @param state Estado actual del formulario y la lista visible.
     * @return Errores por campo (vacío si no hay choques).
     */
    fun revalidarDuplicadosEnTiempoReal(state: UsuariosUiState): Map<String, String> {
        val usuarioActualId = state.usuarioSeleccionado?.id ?: ""
        val errores = mutableMapOf<String, String>()
        buscarDuplicadoDni(state.formDni, usuarioActualId, state.usuarios)?.let { errores["dni"] = it }
        buscarDuplicadoTelefono(state.formTelefono, usuarioActualId, state.usuarios)?.let { errores["telefono"] = it }
        buscarDuplicadoEmail(state.formEmail, usuarioActualId, state.usuarios)?.let { errores["email"] = it }
        return errores
    }

    fun validarFormulario(state: UsuariosUiState): Map<String, String> {
        val errores = mutableMapOf<String, String>()
        val nombreSanitizado = sanitizarNombre(state.formNombre)
        val dniTrim = normalizarDni(state.formDni)
        val emailTrim = normalizarEmail(state.formEmail)
        val passTrim = state.formPassword.trim()
        val idAguardar = if (state.esModoCreacion) "" else (state.usuarioSeleccionado?.id ?: "")

        if (nombreSanitizado.isBlank()) {
            errores["nombre"] = "El nombre y apellidos son obligatorios"
        } else if (nombreSanitizado.length < 3) {
            errores["nombre"] = "El nombre debe tener al menos 3 caracteres"
        }

        validarDniBasico(dniTrim)?.let { errores["dni"] = it }
            ?: buscarDuplicadoDni(dniTrim, idAguardar, state.usuarios)?.let { errores["dni"] = it }

        val telefonoTrim = normalizarTelefono(state.formTelefono)
        validarTelefonoBasico(telefonoTrim)?.let { errores["telefono"] = it }
            ?: buscarDuplicadoTelefono(telefonoTrim, idAguardar, state.usuarios)?.let { errores["telefono"] = it }

        validarEmailBasico(emailTrim)?.let { errores["email"] = it }
            ?: buscarDuplicadoEmail(emailTrim, idAguardar, state.usuarios)?.let { errores["email"] = it }

        if (state.esModoCreacion) {
            validarPasswordCreacion(passTrim)?.let { errores["password"] = it }
        }

        if (state.formRolId.isBlank()) {
            errores["rol"] = "Selecciona un rol para el colaborador"
        }

        if (state.formSucursalId.isBlank()) {
            errores["sucursal"] = "Asigna una sede al colaborador"
        } else if (state.formSucursalId == "todas" && !state.planPermiteMultiSede) {
            errores["sucursal"] = "Tu plan actual solo permite operar en una sede. Asigna una sede fija."
        }

        return errores
    }

    fun mapearErrorDeCampo(e: Exception): Map<String, String> {
        val msg = e.message ?: ""
        return when {
            msg.contains("DNI", ignoreCase = true) -> mapOf("dni" to msg)
            msg.contains("teléfono", ignoreCase = true) || msg.contains("telefono", ignoreCase = true) -> mapOf("telefono" to msg)
            msg.contains("correo", ignoreCase = true) || msg.contains("email", ignoreCase = true) -> mapOf("email" to msg)
            else -> emptyMap()
        }
    }

    fun traducirError(e: Exception, accionDefecto: String): String {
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

    fun procesarCambioCampo(currentState: UsuariosUiState, field: String, value: String): UsuariosUiState {
        val nextErrors = currentState.formErrores.toMutableMap().apply { remove(field) }
        val usuarioActualId = currentState.usuarioSeleccionado?.id ?: ""
        return when (field) {
            "nombre" -> currentState.copy(formNombre = value.take(60), formErrores = nextErrors, mensajeError = null)
            "dni" -> {
                val dni = normalizarDni(value)
                val duplicate = buscarDuplicadoDni(dni, usuarioActualId, currentState.usuarios)
                val errors = nextErrors.apply { if (duplicate != null) put("dni", duplicate) else remove("dni") }
                currentState.copy(formDni = dni, formErrores = errors, mensajeError = null)
            }
            "telefono" -> {
                val telefono = normalizarTelefono(value)
                val duplicate = buscarDuplicadoTelefono(telefono, usuarioActualId, currentState.usuarios)
                val errors = nextErrors.apply { if (duplicate != null) put("telefono", duplicate) else remove("telefono") }
                currentState.copy(formTelefono = telefono, formErrores = errors, mensajeError = null)
            }
            "email" -> {
                val email = normalizarEmail(value)
                val duplicate = buscarDuplicadoEmail(email, usuarioActualId, currentState.usuarios)
                val errors = nextErrors.apply { if (duplicate != null) put("email", duplicate) else remove("email") }
                currentState.copy(formEmail = email, formErrores = errors, mensajeError = null)
            }
            "password" -> currentState.copy(formPassword = value.trim().take(40), formErrores = nextErrors, mensajeError = null)
            else -> currentState
        }
    }

    fun mapearFormularioDesdeUsuario(state: UsuariosUiState, usuario: UsuarioFarmacia): UsuariosUiState {
        val permisosInit = if (usuario.permisosModulos.isNotEmpty()) {
            usuario.permisosModulos
        } else emptyMap()
        val especialesInit = if (usuario.permisosEspeciales.isNotEmpty()) {
            usuario.permisosEspeciales
        } else {
            PresetPermisosRol.permisosEspecialesPara(usuario.rolNombre, usuario.esDueno)
        }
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
            formPermisosModulos = permisosInit,
            formPermisosEspeciales = especialesInit
        )
    }

    /**
     * Candado de conexión antes de guardar (prevención, no maquillaje).
     *
     * Decide si tiene sentido intentar una escritura (crear, editar, suspender,
     * dar de baja o restablecer) con el estado de red medido en vivo. Usa la
     * misma verdad que la pantalla global sin-conexión ([EstadoApp.desdeEstadoRed]):
     * solo bloquea cuando no hay salida real; con conexión lenta o degradada se
     * intenta igual y Firebase decide (R11). Bloquear a tiempo evita crear una
     * clave de acceso que luego no se puede completar ni deshacer (correo huérfano).
     *
     * @param estadoRed Estado de red medido por el monitor de salud de red.
     * @return true si tiene sentido intentar la escritura, false si no hay salida.
     */
    fun puedeIntentarGuardado(estadoRed: NetworkStatus): Boolean =
        NetworkHealthMonitor.tieneSalidaInternet(estadoRed)

    /**
     * Vigía de sede viva para el formulario abierto.
     *
     * Si la sede elegida desaparece de la lista en vivo (otro administrador la
     * eliminó mientras se llenaba el formulario), devuelve el mensaje para el
     * campo sede antes de que la persona apriete guardar. No opina cuando no
     * tiene certeza: lista aún vacía (cargando), sede sin elegir o camino
     * itinerante, que pertenecen a otras validaciones.
     *
     * @param formSucursalId Sede elegida en el formulario.
     * @param sucursales Lista en vivo de sedes de la farmacia.
     * @return Mensaje para el campo sede, o null si no hay nada que advertir.
     */
    fun validarSedeSigueViva(formSucursalId: String, sucursales: List<Sucursal>): String? {
        if (formSucursalId.isBlank() || formSucursalId == "todas") return null
        if (sucursales.isEmpty()) return null
        return if (sucursales.any { it.id == formSucursalId }) {
            null
        } else {
            "La sede elegida ya no existe. Elige otra sede para guardar."
        }
    }

    /**
     * Pestaña donde vive cada campo del formulario.
     *
     * Las claves desconocidas caen en la primera pestaña, para que el salto
     * automático nunca se quede sin destino.
     *
     * @param campo Clave del campo (ej. "password").
     * @return Índice de la pestaña ([PestanasUsuarioFormulario]).
     */
    fun pestanaDeCampo(campo: String): Int = when (campo) {
        "nombre", "dni", "telefono", "email" -> PestanasUsuarioFormulario.IDENTIDAD
        "rol", "sucursal" -> PestanasUsuarioFormulario.ACCESO
        "password" -> PestanasUsuarioFormulario.SEGURIDAD
        else -> PestanasUsuarioFormulario.IDENTIDAD
    }

    /**
     * Lista ordenada de lo que falta para poder guardar.
     *
     * Une los errores de validación con los errores activos en pantalla (ej. la
     * sede que desapareció), en orden de pestaña, para que el botón gris siempre
     * se explique solo. Con el formulario válido la lista sale vacía.
     *
     * @param state Estado único del módulo de personal.
     * @return Pendientes ordenados por pestaña; vacío si no falta nada.
     */
    fun pendientesParaGuardar(state: UsuariosUiState): List<PendienteGuardado> {
        val claves = (validarFormulario(state).keys + state.formErrores.keys)
            .filter { ETIQUETAS_PENDIENTE.containsKey(it) }
        return ORDEN_PENDIENTES
            .filter { it in claves }
            .map { PendienteGuardado(ETIQUETAS_PENDIENTE.getValue(it), pestanaDeCampo(it)) }
    }

    /**
     * Primera pestaña con error, para el salto automático al fallar el guardado.
     *
     * @param errores Mapa de errores por campo.
     * @return Índice de la primera pestaña con error, o null si no hay errores.
     */
    fun primeraPestanaConError(errores: Map<String, String>): Int? =
        ORDEN_PENDIENTES
            .firstOrNull { it in errores }
            ?.let { pestanaDeCampo(it) }
}
