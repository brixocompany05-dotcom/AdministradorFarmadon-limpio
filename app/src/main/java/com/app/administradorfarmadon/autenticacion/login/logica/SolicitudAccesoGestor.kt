package com.app.administradorfarmadon.autenticacion.login.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.LoginErrorHandler
import com.app.administradorfarmadon.autenticacion.login.datos.LoginRepository
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteTipo
import com.app.administradorfarmadon.autenticacion.login.modelo.PuertaResultado
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Gestor responsable de observar solicitudes de acceso Brixo en tiempo real (R21, R25).
 *
 * Cumplimiento de Principios Arquitectónicos:
 * - **R25 (Modelo Padre-Hijos / SSOT):** Procesa los cambios en vivo del estado de la solicitud (pendiente,
 *   en revisión, aprobada, observada o rechazada) y actualiza atómicamente [LoginUiState.estadoSolicitud].
 * - **Cero Huérfanos:** Al aprobarse la solicitud, sincroniza el perfil del usuario leyendo la ficha del
 *   servidor y ejecutando la puerta de verificación oficial ([LoginRepository.intentarEntrarFarmacia])
 *   sin dejar registros incompletos o sesiones a medias.
 */
class SolicitudAccesoGestor(
    private val repository: LoginRepository,
    private val scope: CoroutineScope,
    private val context: Context,
    private val actualizarEstado: ((LoginUiState) -> LoginUiState) -> Unit,
    private val onLoginExitoso: (String, String) -> Unit,
    private val onAccesoRestringido: (String) -> Unit
) {
    private var solicitudListener: ListenerRegistration? = null
    private var verificacionJob: Job? = null
    private var loginEnProceso = false

    companion object {
        private const val TAG = "SolicitudAccesoGestor"
    }

    /**
     * Denegación DEFINITIVA del servidor. El cierre de sesión ocurre en un único
     * lugar (el callback que esta clase recibió), nunca por una duda.
     */
    private fun aplicarDenegacion(motivo: String) {
        onAccesoRestringido(motivo)
    }

    /**
     * Observa en vivo el estado de la solicitud del usuario (R21, R25).
     *
     * @param uid Identificador de Firebase del postulante.
     * @param solicitudInicial Documento ya leído por la puerta de arranque
     *   ([GestorSesionInicial]). Si llega, se pinta de inmediato y se evita una
     *   segunda lectura al servidor.
     */
    fun observarSolicitudEnTiempoReal(
        uid: String,
        solicitudInicial: DocumentSnapshot? = null
    ) {
        solicitudListener?.remove()
        verificacionJob?.cancel()
        verificacionJob = null

        if (solicitudInicial != null && solicitudInicial.exists()) {
            procesarEstadoSolicitud(solicitudInicial, uid)
        } else {
            leerSolicitudInicial(uid)
        }

        solicitudListener = repository.observarSolicitud(
            uid = uid,
            onCambio = { doc -> procesarEstadoSolicitud(doc, uid) },
            onError = { error -> informarFallaEscucha(error) }
        )
    }

    /**
     * Lectura inicial de la solicitud contra el servidor, usada cuando la
     * puerta de arranque no entregó el documento ya leído.
     *
     * @param uid Identificador de Firebase del postulante.
     */
    private fun leerSolicitudInicial(uid: String) {
        verificacionJob = scope.launch {
            // La lectura se reintenta sola en la puerta de datos (R10): un
            // parpadeo de red no llega a la persona. Solo un fallo real se informa.
            val doc = try {
                repository.consultarSolicitud(uid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Lectura de solicitud falló tras los reintentos", e)
                val causa = repository.clasificarCausaVerificacion(e)
                actualizarEstado {
                    it.copy(
                        cargando = false,
                        estadoSolicitud = null,
                        incidente = LoginErrorHandler.crearIncidente(
                            tipo = LoginErrorHandler.mapearError(e),
                            errorOriginal = e,
                            customMensaje = "No pudimos consultar el estado de tu solicitud.\n\n" +
                                "Causa informada: ${causa.codigo}\n\n${causa.detalle}"
                        )
                    )
                }
                return@launch
            }

            if (doc == null || !doc.exists()) {
                // Cuenta con sesión viva pero sin expediente: no se manda al
                // registro a crear otra cuenta; se ofrece completar.
                actualizarEstado {
                    it.copy(
                        cargando = false,
                        estadoSolicitud = null,
                        incidente = LoginErrorHandler.crearIncidente(LoginIncidenteTipo.REGISTRO_INCOMPLETO)
                    )
                }
                return@launch
            }

            procesarEstadoSolicitud(doc, uid)
        }
    }

    /**
     * La escucha en vivo falló: se informa la CAUSA REAL y se actúa según ella.
     * Nunca se deja a la persona mirando un estado que ya no se está actualizando.
     */
    private fun informarFallaEscucha(error: Exception?) {
        val causa = repository.clasificarCausaVerificacion(error)
        Log.w(TAG, "Escucha de solicitud caída: ${causa.codigo} — ${causa.detalle}")
        actualizarEstado {
            it.copy(
                cargando = false,
                estadoSolicitud = null,
                incidente = LoginErrorHandler.crearIncidente(
                    LoginIncidenteTipo.ERROR_BASE_DATOS,
                    customMensaje = "No pudimos seguir el estado de tu solicitud en vivo.\n\n" +
                        "Causa informada por Firebase: ${causa.codigo}\n\n${causa.detalle}"
                )
            )
        }
        if (!causa.reintentable) {
            solicitudListener?.remove()
            solicitudListener = null
        }
    }

    fun procesarEstadoSolicitud(
        doc: DocumentSnapshot?,
        uid: String
    ) {
        if (doc == null || !doc.exists()) {
            if (loginEnProceso) return
            loginEnProceso = true
            resolverSesionUsuario(uid, repository.obtenerUsuarioActualEmail() ?: "Usuario")
            return
        }
        val rucDocId = doc.getString("ruc") ?: doc.id
        val estado = doc.getString("estado") ?: "pendiente"
        if (estado == "aprobada") {
            if (loginEnProceso) return
            loginEnProceso = true
            actualizarEstado {
                it.copy(
                    cargando = false,
                    estadoSolicitud = SolicitudEstadoUi(
                        estado = "aprobada",
                        mensajeBrixo = "¡Tu cuenta fue aprobada! Ingresando...",
                        uid = rucDocId
                    )
                )
            }
            resolverSesionUsuario(uid, doc.getString("email") ?: "Usuario")
        } else {
            actualizarEstado {
                it.copy(
                    cargando = false,
                    estadoSolicitud = SolicitudEstadoUi(
                        estado = estado,
                        mensajeBrixo = doc.getString("mensajeBrixo") ?: doc.getString("motivoRechazo") ?: doc.getString("motivoObservacion") ?: "",
                        uid = rucDocId,
                        correccionSolicitada = doc.getBoolean("correccionSolicitada") ?: false,
                        fechaCorreccion = doc.getString("fechaCorreccion") ?: ""
                    )
                )
            }
        }
    }

    /**
     * Resuelve la sesión del usuario una vez que su solicitud fue aprobada (o
     * que la solicitud desapareció): lee su ficha, verifica el acceso y entra.
     * La ficha se pide SIEMPRE al servidor: una copia vieja del teléfono no
     * decide quién entra (misma regla que el login y la reapertura de la app).
     *
     * @param uid      auth uid del postulante aprobado.
     * @param email    correo de la sesión para la ficha verificada.
     * @param reintentos intentos ya hechos para esperar la sincronización del perfil.
     */
    fun resolverSesionUsuario(
        uid: String,
        email: String,
        reintentos: Int = 0
    ) {
        scope.launch {
            try {
                val userDoc = repository.consultarUsuarioFarmacia(uid)
                if (!userDoc.exists()) {
                    // La cuenta fue aprobada pero el perfil aún no aparece: la sesión
                    // NO se destruye. Se informa la causa real y se reintenta.
                    Log.w(TAG, "[LOGIN] Perfil aún no sincronizado en usuarios_farmacia para uid=$uid")
                    loginEnProceso = false
                    actualizarEstado {
                        it.copy(
                            cargando = false,
                            estadoSolicitud = null,
                            incidente = LoginErrorHandler.crearIncidente(
                                LoginIncidenteTipo.ERROR_BASE_DATOS,
                                customMensaje = "Tu cuenta fue aprobada pero tus datos aún no " +
                                    "terminan de sincronizar.\n\nCausa informada: PERFIL_AUN_NO_SINCRONIZADO\n\n" +
                                    "Espera unos segundos e intenta ingresar de nuevo."
                            )
                        )
                    }
                    return@launch
                }

                val resultado = repository.intentarEntrarFarmacia(
                    uid = uid,
                    userDoc = userDoc,
                    emailSesion = email,
                    context = context,
                    onAccesoDenegado = { motivo, _ ->
                        aplicarDenegacion(motivo)
                    },
                    onNoVerificable = { causa ->
                        // No se pudo verificar: la sesión se conserva y se ve la causa real.
                        Log.w(TAG, "Verificación incompleta: ${causa.codigo}")
                        actualizarEstado {
                            it.copy(
                                cargando = false,
                                incidente = LoginErrorHandler.crearIncidente(
                                    LoginIncidenteTipo.ERROR_BASE_DATOS,
                                    customMensaje = "No pudimos verificar el acceso de tu cuenta.\n\n" +
                                        "Causa informada: ${causa.codigo}\n\n${causa.detalle}"
                                )
                            )
                        }
                    },
                    onExito = onLoginExitoso
                )

                when (resultado) {
                    PuertaResultado.ENTRO -> Unit
                    PuertaResultado.ACCESO_DENEGADO -> {
                        loginEnProceso = false
                        actualizarEstado { it.copy(estadoSolicitud = null) }
                    }
                    PuertaResultado.NO_VERIFICABLE -> {
                        // No se pudo verificar: la sesión sigue en pie, la causa ya se mostró.
                        loginEnProceso = false
                        actualizarEstado { it.copy(estadoSolicitud = null) }
                    }
                    PuertaResultado.PERFIL_EN_PROCESO -> {
                        if (reintentos >= 5) {
                            Log.e(TAG, "[LOGIN] Perfil nunca sincronizó tras aprobación (uid=$uid)")
                            loginEnProceso = false
                            actualizarEstado {
                                it.copy(
                                    cargando = false,
                                    estadoSolicitud = null,
                                    incidente = LoginErrorHandler.crearIncidente(
                                        LoginIncidenteTipo.ERROR_BASE_DATOS,
                                        customMensaje = "Tu cuenta fue aprobada pero sus datos aún no terminan de sincronizar. Espera unos segundos e ingresa con tu correo y contraseña."
                                    )
                                )
                            }
                        } else {
                            Log.w(TAG, "[LOGIN] Perfil activado aún sin clienteId sincronizado (uid=$uid); reintentando")
                            delay(1500)
                            resolverSesionUsuario(uid, email, reintentos + 1)
                        }
                    }
                }
            } catch (e: Exception) {
                // Duda, no denegación: la sesión se conserva y se muestra la causa real.
                Log.e(TAG, "Error al consultar perfil de usuario: ${e.message}", e)
                loginEnProceso = false
                val causa = repository.clasificarCausaVerificacion(e)
                val tipo = when (e) {
                    is FirebaseNetworkException -> LoginIncidenteTipo.SIN_INTERNET
                    is FirebaseFirestoreException -> {
                        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) LoginIncidenteTipo.SIN_INTERNET
                        else LoginIncidenteTipo.ERROR_BASE_DATOS
                    }
                    else -> LoginIncidenteTipo.ERROR_BASE_DATOS
                }
                actualizarEstado {
                    it.copy(
                        cargando = false,
                        estadoSolicitud = null,
                        incidente = LoginErrorHandler.crearIncidente(
                            tipo,
                            customMensaje = "No pudimos cargar tus datos de acceso.\n\n" +
                                "Causa informada: ${causa.codigo}\n\n${causa.detalle}"
                        )
                    )
                }
            }
        }
    }

    fun descartar() {
        solicitudListener?.remove()
        solicitudListener = null
        verificacionJob?.cancel()
        verificacionJob = null
        loginEnProceso = false
    }

    fun cancelar() {
        descartar()
    }
}
