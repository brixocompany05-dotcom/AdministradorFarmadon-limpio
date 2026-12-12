package com.app.administradorfarmadon.autenticacion.login.logica

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.autenticacion.login.datos.LoginRepository
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteAccion
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteUi
import com.app.administradorfarmadon.autenticacion.login.modelo.VerificacionInicial
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel orquestador central (Padre SSOT - R25) del flujo de autenticación y acceso de Farmadon.
 *
 * Responsabilidades bajo Clean Architecture y las 7 Reglas Supremanentes:
 * 1. **Modelo Padre-Hijos (R25 / SSOT):** Mantiene el único `StateFlow<LoginUiState>` Padre. Los componentes
 *    de UI ([com.app.administradorfarmadon.autenticacion.login.ui.LoginScreen], etc.) observan proyecciones
 *    y notifican eventos; el ViewModel actualiza el estado en cascada sin dejar huérfanos ni estados desincronizados.
 * 2. **Ingreso Verificado (R21):** Coordina la verificación de acceso integral (usuario activo, farmacia no suspendida,
 *    asignación de sede válida y suscripción verificada contra el servidor con reintentos de red R10).
 * 3. **Un solo camino de orquestación (R5.1):** Delega responsabilidades especializadas en gestores cohesivos:
 *    - [GestorInicioSesion]: Autenticación y evaluación de perfil/solicitud.
 *    - [GestorSesionInicial]: Verificación de sesión al arrancar la app.
 *    - [GestorVigilanciaSesion]: Escucha en vivo del estado de la cuenta mientras la app está abierta y único punto que cierra sesión.
 *    - [SolicitudAccesoGestor]: Observación de solicitudes pendientes de aprobación ante la central BRIXO.
 *    - [GestorRecuperacionContrasena]: Envío seguro de enlaces de recuperación.
 * 4. **Honestidad de fallos y sin fallos mudos (R3, R19):** Todo error real se traduce en un incidente tipificado
 *    mostrado transparentemente al usuario con una acción de recuperación clara.
 *
 * @param application Contexto de aplicación para acceso a recursos del sistema de forma segura.
 * @param repository Repositorio canónico de datos de autenticación y acceso ([LoginRepository]).
 */
class LoginViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: LoginRepository = LoginRepository()
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val solicitudGestor: SolicitudAccesoGestor by lazy {
        SolicitudAccesoGestor(
            repository = repository,
            scope = viewModelScope,
            context = getApplication(),
            actualizarEstado = ::actualizarEstado,
            onLoginExitoso = ::loginExitoso,
            onAccesoRestringido = { motivo ->
                // Denegación definitiva: único lugar que cierra la sesión.
                vigilanciaGestor.negarAcceso(motivo, "Acceso Restringido")
            }
        )
    }

    private val vigilanciaGestor: GestorVigilanciaSesion by lazy {
        GestorVigilanciaSesion(
            repository = repository,
            context = getApplication(),
            actualizarEstado = ::actualizarEstado
        )
    }

    private val sesionInicialGestor: GestorSesionInicial by lazy {
        GestorSesionInicial(
            repository = repository,
            scope = viewModelScope,
            context = getApplication(),
            solicitudGestor = solicitudGestor,
            actualizarEstado = ::actualizarEstado,
            negarAcceso = vigilanciaGestor::negarAcceso
        )
    }

    private val inicioGestor: GestorInicioSesion by lazy {
        GestorInicioSesion(
            repository = repository,
            scope = viewModelScope,
            context = getApplication(),
            solicitudGestor = solicitudGestor,
            actualizarEstado = ::actualizarEstado,
            alDenegar = vigilanciaGestor::negarAcceso,
            alNoVerificable = vigilanciaGestor::reportarNoVerificable,
            alExito = ::loginExitoso
        )
    }

    private val recuperacionGestor: GestorRecuperacionContrasena by lazy {
        GestorRecuperacionContrasena(
            repository = repository,
            scope = viewModelScope,
            actualizarEstado = ::actualizarEstado
        )
    }

    private var loginEnProceso = false
    private val TAG = "LoginViewModel"
    private var limpiado = false

    private fun actualizarEstado(transform: (LoginUiState) -> LoginUiState) {
        if (!limpiado) _uiState.update(transform)
    }

    private val authStateListener: FirebaseAuth.AuthStateListener by lazy {
        FirebaseAuth.AuthStateListener { firebaseAuth ->
            val firebaseUser = firebaseAuth.currentUser
            Log.d(TAG, "[STARTUP] AuthStateListener disparado: user=${firebaseUser != null}")
            if (NetworkHealthMonitor.status.value.sinConexionReal) {
                return@AuthStateListener
            }
            if (firebaseUser != null) {
                Log.d(TAG, "[STARTUP] Sesión activa en Firebase Auth: ${firebaseUser.email}")
                actualizarEstado {
                    it.copy(
                        sesionInicialResuelta = true,
                        resolucionSesionFallida = false,
                        errorResolucionSesion = null,
                        usuarioAutenticadoEmail = firebaseUser.email
                    )
                }
                return@AuthStateListener
            }
            actualizarEstado {
                it.copy(
                    sesionInicialResuelta = true,
                    resolucionSesionFallida = false,
                    errorResolucionSesion = null,
                    loginExitoso = false,
                    usuarioAutenticadoEmail = null,
                    verificacionInicial = VerificacionInicial.Pendiente
                )
            }
        }
    }

    init {
        FirebaseAuth.getInstance().addAuthStateListener(authStateListener)
        viewModelScope.launch {
            val ultimoCorreo = withContext(Dispatchers.IO) {
                getApplication<Application>()
                    .getSharedPreferences(PREFS_LOGIN, Context.MODE_PRIVATE)
                    .getString(KEY_ULTIMO_CORREO, "")
                    .orEmpty()
            }
            if (ultimoCorreo.isNotBlank() && _uiState.value.usuario.isBlank()) {
                actualizarEstado { it.copy(usuario = ultimoCorreo) }
            }
        }
        viewModelScope.launch {
            NetworkHealthMonitor.status.collect { status ->
                actualizarEstado { it.copy(estadoRed = status) }
            }
        }
    }

    /**
     * Actualiza el valor del usuario en el estado Padre (SSOT) y limpia incidentes previos.
     *
     * @param nuevoUsuario Correo o identificador ingresado.
     */
    fun onUsuarioChange(nuevoUsuario: String) {
        actualizarEstado { it.copy(usuario = nuevoUsuario, incidente = null) }
    }

    /**
     * Actualiza el valor de la contraseña en el estado Padre (SSOT) y limpia incidentes previos.
     *
     * @param nuevaContrasena Clave ingresada.
     */
    fun onContrasenaChange(nuevaContrasena: String) {
        actualizarEstado { it.copy(contrasena = nuevaContrasena, incidente = null) }
    }

    /**
     * Descarta el incidente activo en la burbuja de aviso del estado Padre.
     */
    fun descartarIncidente() {
        actualizarEstado { it.copy(incidente = null) }
    }

    /**
     * Cierra el diálogo modal informativo en el estado Padre.
     */
    fun descartarDialogo() {
        actualizarEstado { it.copy(mensajeDialogo = null) }
    }

    /**
     * Cierra el overlay de estado de solicitud Brixo y cancela su escucha.
     */
    fun descartarEstadoSolicitud() {
        solicitudGestor.descartar()
        loginEnProceso = false
        actualizarEstado { it.copy(estadoSolicitud = null) }
    }

    /**
     * Limpia la señal de login exitoso tras completar la navegación hacia la pantalla principal.
     */
    fun clearLoginSuccess() {
        loginEnProceso = false
        actualizarEstado { it.copy(loginExitoso = false, loginExitosoReciente = false) }
    }

    /**
     * Restablece el estado de autenticación a la pantalla de login principal.
     * Cancela solicitudes en curso, detiene la vigilancia de acceso activa y
     * purga credenciales temporales y el estado de verificación inicial.
     */
    fun volverALogin() {
        solicitudGestor.cancelar()
        vigilanciaGestor.detener()
        loginEnProceso = false
        actualizarEstado {
            it.copy(
                estadoPantalla = LoginScreenState.LOGIN,
                cargando = false,
                detalleCarga = "",
                loginExitoso = false,
                loginExitosoReciente = false,
                usuarioAutenticadoEmail = null,
                mensajeRestringido = null,
                contrasena = "",
                incidente = null,
                mensajeDialogo = null,
                estadoSolicitud = null,
                verificacionInicial = VerificacionInicial.Pendiente
            )
        }
    }

    /**
     * Escape del overlay de carga: corta la operación en vuelo (clave, perfil,
     * solicitud o recuperación), cierra cualquier sesión a medias y devuelve al
     * formulario con lo escrito intacto para reintentar. Nadie queda encerrado
     * en "Conectando con el servidor...".
     */
    fun cancelarCarga() {
        inicioGestor.cancelar()
        solicitudGestor.cancelar()
        recuperacionGestor.cancelar()
        loginEnProceso = false
        repository.cerrarSesion()
        actualizarEstado {
            it.copy(
                estadoPantalla = LoginScreenState.LOGIN,
                cargando = false,
                detalleCarga = "",
                loginExitoso = false,
                loginExitosoReciente = false,
                mensajeRestringido = null,
                incidente = null,
                mensajeDialogo = null,
                estadoSolicitud = null
            )
        }
    }

    // ── VIGILANCIA EN VIVO DEL ACCESO ──
    // Vive en logica/GestorVigilanciaSesion.kt; aquí solo se deriva para
    // conservar una sola puerta pública hacia la pantalla.

    /**
     * Inicia la escucha en tiempo real sobre los permisos de acceso y vigencia del usuario y farmacia (R21).
     *
     * @param uid Identificador único de autenticación de Firebase del usuario.
     */
    fun iniciarVigilanciaAcceso(uid: String) = vigilanciaGestor.iniciar(uid)

    /**
     * Reintenta conectar la vigilancia en vivo tras una desconexión o fallo temporal.
     */
    fun reintentarVigilanciaAcceso() = vigilanciaGestor.reintentar()

    /**
     * Detiene las escuchas activas de vigilancia de acceso.
     */
    fun detenerVigilanciaAcceso() = vigilanciaGestor.detener()

    // ── VERIFICACIÓN DE SESIÓN AL ABRIR LA APP ──
    // Vive en logica/GestorSesionInicial.kt; aquí solo se deriva.

    /**
     * Ejecuta la verificación de la sesión existente al iniciar la app (R21).
     * Confirma validez de credenciales, existencia de usuario, vigencia de farmacia y sede asignada.
     */
    fun verificarSesionInicial() = sesionInicialGestor.verificar()

    /**
     * Orquesta el proceso de inicio de sesión con correo y contraseña.
     *
     * @param usuarioInput Correo o identificador ingresado (por defecto el guardado en el estado Padre).
     * @param contrasenaInput Contraseña ingresada (por defecto la guardada en el estado Padre).
     */
    fun iniciarSesion(
        usuarioInput: String = _uiState.value.usuario,
        contrasenaInput: String = _uiState.value.contrasena
    ) = inicioGestor.iniciar(usuarioInput, contrasenaInput) { _uiState.value.cargando }

    /**
     * Abre el chat directo con Soporte BRIXO para recuperar la contraseña olvidada.
     */
    fun abrirChatRecuperacion(emailInput: String = _uiState.value.usuario) {
        recuperacionGestor.abrirChat(getApplication(), emailInput)
        recuperacionGestor.sincronizarSnapshot(_uiState.value.chatRecuperacion)
    }

    fun cerrarChatRecuperacion() = recuperacionGestor.cerrarChat()

    fun onChatRecuperacionEmailChange(valor: String) {
        recuperacionGestor.actualizarEmail(valor)
        recuperacionGestor.sincronizarSnapshot(_uiState.value.chatRecuperacion)
    }

    fun onChatRecuperacionNombreChange(valor: String) {
        recuperacionGestor.actualizarNombre(valor)
        recuperacionGestor.sincronizarSnapshot(_uiState.value.chatRecuperacion)
    }

    fun onChatRecuperacionBorradorChange(valor: String) {
        recuperacionGestor.actualizarBorrador(valor)
        recuperacionGestor.sincronizarSnapshot(_uiState.value.chatRecuperacion)
    }

    fun enviarMensajeRecuperacion() {
        recuperacionGestor.sincronizarSnapshot(_uiState.value.chatRecuperacion)
        recuperacionGestor.enviarMensaje(getApplication())
    }

    fun nuevaConsultaRecuperacion() {
        recuperacionGestor.sincronizarSnapshot(_uiState.value.chatRecuperacion)
        recuperacionGestor.iniciarNuevaConsulta(getApplication())
    }

    /**
     * Aplica la clave recuperada directamente en el formulario de Login y cierra el chat (R33).
     */
    fun usarClaveRecuperadaEnLogin(email: String, clave: String) {
        val correoLimpio = email.trim()
        val claveLimpia = clave.trim()
        _uiState.update { st ->
            st.copy(
                usuario = if (correoLimpio.isNotBlank()) correoLimpio else st.usuario,
                contrasena = if (claveLimpia.isNotBlank()) claveLimpia else st.contrasena,
                incidente = null,
                mensajeDialogo = null
            )
        }
        recuperacionGestor.cerrarChat()
    }

    /**
     * Actualiza el estado Padre (SSOT) al completarse exitosamente la autenticación y verificación.
     */
    private fun loginExitoso(uid: String, email: String) {
        val correoLimpio = email.trim()
        if (correoLimpio.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                getApplication<Application>()
                    .getSharedPreferences(PREFS_LOGIN, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_ULTIMO_CORREO, correoLimpio)
                    .apply()
            }
        }
        actualizarEstado {
            it.copy(
                cargando = false,
                sesionInicialResuelta = true,
                loginExitosoReciente = true,
                loginExitoso = true,
                usuarioAutenticadoEmail = email
            )
        }
    }

    private companion object {
        const val PREFS_LOGIN = "farmadon_login_prefs"
        const val KEY_ULTIMO_CORREO = "ultimo_correo_login"
    }

    /**
     * Ejecuta la acción seleccionada por el usuario desde la burbuja de aviso de incidente.
     *
     * @param incidente Incidente actual o nulo.
     * @param accion Tipo de acción solicitada ([LoginIncidenteAccion]).
     * @param onIrARegistro Navega hacia la pantalla de registro.
     * @param onContactarSoporte Abre canal de soporte técnico con el incidente contextualizado.
     * @param onCorregirSolicitud Callback opcional para subsanar solicitud observada con el id del expediente.
     */
    fun ejecutarAccionIncidente(
        incidente: LoginIncidenteUi?,
        accion: LoginIncidenteAccion,
        onIrARegistro: () -> Unit,
        onContactarSoporte: (LoginIncidenteUi) -> Unit,
        onCorregirSolicitud: ((String) -> Unit)? = null
    ) {
        when (accion) {
            LoginIncidenteAccion.Reintentar -> {
                descartarIncidente()
                iniciarSesion()
            }
            LoginIncidenteAccion.IrARegistro -> onIrARegistro()
            // La sesión sigue viva a propósito: el registro reanuda con la
            // misma cuenta en lugar de crear otra.
            LoginIncidenteAccion.CompletarRegistro -> onIrARegistro()
            LoginIncidenteAccion.CorregirSolicitud -> {
                // El id de la solicitud (doc RUC) es la llave que el corrector
                // acepta de forma nativa; el auth uid queda como respaldo.
                val uid = _uiState.value.estadoSolicitud?.uid?.takeIf { it.isNotBlank() }
                    ?: repository.obtenerUsuarioActualUid()
                    ?: ""
                if (uid.isNotBlank() && onCorregirSolicitud != null) {
                    onCorregirSolicitud(uid)
                } else {
                    onIrARegistro()
                }
            }
            LoginIncidenteAccion.ContactarSoporte -> incidente?.let(onContactarSoporte)
            LoginIncidenteAccion.LimpiarCampos -> {
                actualizarEstado { it.copy(usuario = "", contrasena = "") }
            }
            else -> descartarIncidente()
        }
    }

    override fun onCleared() {
        super.onCleared()
        limpiado = true
        solicitudGestor.cancelar()
        recuperacionGestor.cancelar()
        repository.detenerVigilanciaAcceso()
        FirebaseAuth.getInstance().removeAuthStateListener(authStateListener)
    }
}
