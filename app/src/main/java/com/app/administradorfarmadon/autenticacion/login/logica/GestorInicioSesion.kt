package com.app.administradorfarmadon.autenticacion.login.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.LoginErrorHandler
import com.app.administradorfarmadon.autenticacion.login.datos.LoginRepository
import com.app.administradorfarmadon.autenticacion.login.modelo.CausaVerificacion
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteTipo
import com.app.administradorfarmadon.autenticacion.login.modelo.PuertaResultado
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Gestor del flujo de inicio de sesión con correo y contraseña (R21, R25).
 *
 * Cumplimiento de Principios Arquitectónicos:
 * - **R21 (Puerta de Ingreso Verificada):** Valida formato con [ValidadorLogin], autentica contra Firebase Auth,
 *   verifica listas de exclusión ([ListaNegraRepository]), evalúa el perfil del usuario en la base de datos
 *   y confirma el estado operativo de la farmacia.
 * - **R25 (Modelo Padre-Hijos / SSOT):** Reporta todas las transiciones exclusivamente a través de la función
 *   `actualizarEstado`, mutando el [LoginUiState] Padre de manera atómica para evitar estados visuales desfasados.
 * - **Manejo de cuentas huérfanas:** Si un usuario existe en autenticación pero su expediente no terminó de registrarse,
 *   ofrece la recuperación guiada ([LoginIncidenteTipo.REGISTRO_INCOMPLETO]) para no dejar al usuario en un estado irrecuperable.
 */
class GestorInicioSesion(
    private val repository: LoginRepository,
    private val scope: CoroutineScope,
    private val context: Context,
    private val solicitudGestor: SolicitudAccesoGestor,
    private val actualizarEstado: ((LoginUiState) -> LoginUiState) -> Unit,
    private val alDenegar: (motivo: String, titulo: String) -> Unit,
    private val alNoVerificable: (CausaVerificacion) -> Unit,
    private val alExito: (uid: String, email: String) -> Unit
) {

    private val TAG = "GestorInicioSesion"
    private var trabajo: Job? = null

    fun iniciar(usuarioInput: String, contrasenaInput: String, yaCargando: () -> Boolean) {
        when (ValidadorLogin.validarCampos(usuarioInput, contrasenaInput)) {
            is ResultadoValidacionLogin.Error -> {
                actualizarEstado {
                    it.copy(incidente = LoginErrorHandler.crearIncidente(LoginIncidenteTipo.CAMPOS_VACIOS))
                }
                return
            }
            is ResultadoValidacionLogin.Valido -> Unit
        }
        if (yaCargando()) return

        actualizarEstado {
            it.copy(
                cargando = true,
                incidente = null,
                detalleCarga = "Consultando el estado de tu cuenta..."
            )
        }
        trabajo = scope.launch {
            try {
                val emailToAuth = usuarioInput.trim().lowercase()
                try {
                    repository.autenticar(emailToAuth, contrasenaInput)
                } catch (e: FirebaseAuthInvalidUserException) {
                    when (LoginErrorHandler.mapearError(e)) {
                        LoginIncidenteTipo.ACCESO_BLOQUEADO -> actualizarEstado {
                            it.copy(
                                cargando = false,
                                incidente = LoginErrorHandler.crearIncidente(
                                    LoginIncidenteTipo.ACCESO_BLOQUEADO,
                                    errorOriginal = e
                                )
                            )
                        }
                        LoginIncidenteTipo.USUARIO_NO_REGISTRADO -> actualizarEstado {
                            it.copy(
                                cargando = false,
                                incidente = LoginErrorHandler.crearIncidente(
                                    LoginIncidenteTipo.USUARIO_NO_REGISTRADO,
                                    errorOriginal = e
                                )
                            )
                        }
                        else -> diagnosticarCredenciales()
                    }
                    return@launch
                } catch (e: FirebaseAuthInvalidCredentialsException) {
                    diagnosticarCredenciales()
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    actualizarEstado {
                        it.copy(
                            cargando = false,
                            incidente = LoginErrorHandler.crearIncidente(
                                LoginErrorHandler.mapearError(e),
                                errorOriginal = e
                            )
                        )
                    }
                    return@launch
                }

                val uid = repository.obtenerUsuarioActualUid()
                if (uid == null) {
                    actualizarEstado {
                        it.copy(
                            cargando = false,
                            incidente = LoginErrorHandler.crearIncidente(LoginIncidenteTipo.ERROR_DESCONOCIDO)
                        )
                    }
                    return@launch
                }

                // Verificación de Lista Negra desacoplada
                val banEmailDoc = repository.consultarListaNegra(emailToAuth)
                if (banEmailDoc != null) {
                    repository.cerrarSesion()
                    actualizarEstado {
                        it.copy(
                            cargando = false,
                            incidente = LoginErrorHandler.crearIncidente(
                                LoginIncidenteTipo.USUARIO_BANEADO,
                                banEmailDoc.getString("motivo")
                            )
                        )
                    }
                    return@launch
                }

                // 1. Buscar en usuarios_farmacia (Colaboradores y Dueños activos).
                // La puerta de entrada pregunta siempre al servidor: una copia
                // vieja del teléfono no decide quién entra. Sin conexión no se
                // deja pasar: se avisa con la causa real y se reintenta.
                val perfilDoc = try {
                    repository.consultarUsuarioFarmacia(uid)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Duda: la sesión se conserva, se ve la causa real y se reintenta.
                    Log.w(TAG, "[LOGIN_OP] No se pudo leer el perfil: ${e.message}")
                    val causaPerfil = repository.clasificarCausaVerificacion(e)
                    actualizarEstado {
                        it.copy(
                            cargando = false,
                            incidente = LoginErrorHandler.crearIncidente(
                                LoginErrorHandler.mapearError(e),
                                errorOriginal = e,
                                customMensaje = "No pudimos verificar tu acceso en este momento.\n\n" +
                                    "Causa informada: ${causaPerfil.codigo}\n\n${causaPerfil.detalle}"
                            )
                        )
                    }
                    return@launch
                }
                if (perfilDoc.exists()) {
                    when (intentarEntrar(uid, perfilDoc, emailToAuth)) {
                        PuertaResultado.ENTRO,
                        PuertaResultado.ACCESO_DENEGADO,
                        PuertaResultado.NO_VERIFICABLE -> return@launch
                        PuertaResultado.PERFIL_EN_PROCESO -> Unit
                    }
                }

                // 2. Si no existiera en usuarios_farmacia, consultar solicitudes por uid (verdad del servidor).
                val solDoc = try {
                    repository.consultarSolicitud(uid)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Duda: la sesión se conserva, se ve la causa real y se reintenta.
                    Log.w(TAG, "[LOGIN_OP] No se pudo consultar la solicitud: ${e.message}")
                    val causaSol = repository.clasificarCausaVerificacion(e)
                    actualizarEstado {
                        it.copy(
                            cargando = false,
                            incidente = LoginErrorHandler.crearIncidente(
                                LoginErrorHandler.mapearError(e),
                                errorOriginal = e,
                                customMensaje = "No pudimos verificar el estado de tu solicitud.\n\n" +
                                    "Causa informada: ${causaSol.codigo}\n\n${causaSol.detalle}"
                            )
                        )
                    }
                    return@launch
                }
                if (solDoc != null && solDoc.exists()) {
                    solicitudGestor.observarSolicitudEnTiempoReal(uid)
                    return@launch
                }

                // Cuenta huérfana confirmada por el servidor: la cuenta existe
                // pero su expediente no terminó de guardarse (corte entre la
                // cuenta y el expediente). La sesión NO se cierra: se ofrece
                // completar el registro con la misma cuenta, sin crear otra.
                Log.w(TAG, "[LOGIN_OP] Cuenta huérfana confirmada por el servidor (uid=$uid): se ofrece completar el registro")
                actualizarEstado {
                    it.copy(
                        cargando = false,
                        incidente = LoginErrorHandler.crearIncidente(LoginIncidenteTipo.REGISTRO_INCOMPLETO)
                    )
                }
                return@launch

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Una duda nunca destruye la sesión: se informa la causa real y se reintenta.
                Log.e(TAG, "[LOGIN_OP] Error en inicio de sesión: ${e.message}", e)
                val causa = repository.clasificarCausaVerificacion(e)
                actualizarEstado {
                    it.copy(
                        cargando = false,
                        incidente = LoginErrorHandler.crearIncidente(
                            tipo = LoginErrorHandler.mapearError(e),
                            errorOriginal = e,
                            customMensaje = "No pudimos completar el ingreso.\n\n" +
                                "Causa informada: ${causa.codigo}\n\n${causa.detalle}"
                        )
                    )
                }
                return@launch
            }
        }
    }

    fun cancelar() {
        trabajo?.cancel()
        trabajo = null
    }

    private suspend fun intentarEntrar(
        uid: String,
        userDoc: DocumentSnapshot,
        emailSesion: String
    ): PuertaResultado {
        return repository.intentarEntrarFarmacia(
            uid = uid,
            userDoc = userDoc,
            emailSesion = emailSesion,
            context = context,
            onAccesoDenegado = { motivo, titulo ->
                // Respuesta definitiva del servidor: único camino que cierra sesión.
                alDenegar(motivo, titulo)
                actualizarEstado { it.copy(cargando = false) }
            },
            onNoVerificable = { causa ->
                // No se pudo verificar: la sesión sigue en pie, se ve la causa real.
                Log.w(TAG, "[LOGIN] Verificación incompleta: ${causa.codigo}")
                alNoVerificable(causa)
            },
            onExito = { exitoUid, exitoEmail ->
                alExito(exitoUid, exitoEmail)
            }
        )
    }

    private fun diagnosticarCredenciales() {
        actualizarEstado {
            it.copy(
                cargando = false,
                incidente = LoginErrorHandler.crearIncidente(
                    LoginIncidenteTipo.CREDENCIALES_INCORRECTAS,
                    customMensaje = "El correo o la contraseña son incorrectos. Verifica e intenta nuevamente."
                )
            )
        }
    }
}
