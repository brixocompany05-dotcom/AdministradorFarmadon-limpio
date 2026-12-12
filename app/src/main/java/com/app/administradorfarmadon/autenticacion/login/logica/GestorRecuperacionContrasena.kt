package com.app.administradorfarmadon.autenticacion.login.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.LoginRepository
import com.app.administradorfarmadon.autenticacion.login.datos.RecuperacionSoporteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Gestor del flujo de recuperación de contraseña por chat directo con Soporte BRIXO (R25 / R8).
 *
 * Reemplaza el envío automático de correos de Firebase Auth: abre un buzón directo
 * con BrixoPanel para que el trabajador pida su clave y el agente se la entregue.
 */
class GestorRecuperacionContrasena(
    @Suppress("UNUSED_PARAMETER") private val repository: LoginRepository,
    private val scope: CoroutineScope,
    private val actualizarEstado: ((LoginUiState) -> LoginUiState) -> Unit,
    private val soporteRepo: RecuperacionSoporteRepository = RecuperacionSoporteRepository()
) {
    private val TAG = "GestorRecuperacionClave"
    private var ticketJob: Job? = null
    private var mensajesJob: Job? = null
    private var envioJob: Job? = null

    /** Abre el chat en vivo precargando el correo que la persona escribió en Login (R33). */
    fun abrirChat(context: Context, emailEnLogin: String) {
        val ticketId = soporteRepo.obtenerOCrearTicketId(context)
        val (ultimoEmail, ultimoNombre) = soporteRepo.leerUltimoContextoLocal(context)
        val emailInicial = emailEnLogin.trim().ifBlank { ultimoEmail }
        actualizarEstado { st ->
            st.copy(
                chatRecuperacion = EstadoChatRecuperacion(
                    ticketId = ticketId,
                    email = emailInicial,
                    nombre = ultimoNombre,
                    borrador = "Hola, olvidé mi contraseña para entrar a Viora."
                )
            )
        }
        iniciarEscuchas(ticketId)
    }

    fun cerrarChat() {
        cancelar()
        actualizarEstado { it.copy(chatRecuperacion = null) }
    }

    fun actualizarEmail(valor: String) {
        actualizarEstado { st ->
            st.copy(chatRecuperacion = st.chatRecuperacion?.copy(email = valor, error = null))
        }
    }

    fun actualizarNombre(valor: String) {
        actualizarEstado { st ->
            st.copy(chatRecuperacion = st.chatRecuperacion?.copy(nombre = valor, error = null))
        }
    }

    fun actualizarBorrador(valor: String) {
        actualizarEstado { st ->
            st.copy(chatRecuperacion = st.chatRecuperacion?.copy(borrador = valor, error = null))
        }
    }

    fun enviarMensaje(context: Context) {
        if (envioJob?.isActive == true) return
        val actual = obtenerSnapshot ?: return
        val email = actual.email.trim()
        val nombre = actual.nombre.trim()
        val texto = actual.borrador.trim()
        val ticketId = actual.ticketId

        soporteRepo.guardarContextoLocal(context, email, nombre)
        actualizarEstado { st ->
            st.copy(chatRecuperacion = st.chatRecuperacion?.copy(enviando = true, error = null))
        }

        envioJob = scope.launch {
            val res = soporteRepo.enviarMensaje(
                ticketId = ticketId,
                email = email,
                nombreOpcional = nombre,
                texto = texto
            )
            res.onSuccess {
                actualizarEstado { st ->
                    st.copy(
                        chatRecuperacion = st.chatRecuperacion?.copy(
                            enviando = false,
                            borrador = "",
                            error = null
                        )
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Error enviando mensaje recuperación: ${err.message}", err)
                actualizarEstado { st ->
                    st.copy(
                        chatRecuperacion = st.chatRecuperacion?.copy(
                            enviando = false,
                            error = err.message ?: "No se pudo enviar tu mensaje. Reintenta."
                        )
                    )
                }
            }
        }
    }

    fun iniciarNuevaConsulta(context: Context) {
        val actual = obtenerSnapshot
        val nuevoId = soporteRepo.reiniciarTicketId(context)
        actualizarEstado { st ->
            st.copy(
                chatRecuperacion = EstadoChatRecuperacion(
                    ticketId = nuevoId,
                    email = actual?.email.orEmpty(),
                    nombre = actual?.nombre.orEmpty(),
                    borrador = "Hola, olvidé mi contraseña para entrar a Viora."
                )
            )
        }
        iniciarEscuchas(nuevoId)
    }

    /** Mantiene compatibilidad de llamada directa si alguien la invoca con contexto aparte. */
    fun recuperar(context: Context, emailInput: String) = abrirChat(context, emailInput)

    /** Apaga las escuchas activas al cerrar el chat o la pantalla (R8). */
    fun cancelar() {
        ticketJob?.cancel()
        mensajesJob?.cancel()
        envioJob?.cancel()
        ticketJob = null
        mensajesJob = null
        envioJob = null
    }

    private var obtenerSnapshot: EstadoChatRecuperacion? = null

    private fun iniciarEscuchas(ticketId: String) {
        ticketJob?.cancel()
        mensajesJob?.cancel()
        ticketJob = scope.launch {
            soporteRepo.observarTicket(ticketId)
                .catch { e -> Log.w(TAG, "Error en escucha ticket: ${e.message}") }
                .collect { est ->
                    actualizarEstado { st ->
                        val next = st.chatRecuperacion?.copy(
                            estadoTicket = est,
                            email = st.chatRecuperacion.email.ifBlank { est.usuarioEmail },
                            nombre = st.chatRecuperacion.nombre.ifBlank { est.usuarioNombre }
                        )
                        obtenerSnapshot = next
                        st.copy(chatRecuperacion = next)
                    }
                }
        }
        mensajesJob = scope.launch {
            soporteRepo.observarMensajes(ticketId)
                .catch { e ->
                    actualizarEstado { st ->
                        val next = st.chatRecuperacion?.copy(
                            error = "Sin conexión para actualizar el chat (${e.message ?: "reintenta"})."
                        )
                        obtenerSnapshot = next
                        st.copy(chatRecuperacion = next)
                    }
                }
                .collect { msgs ->
                    actualizarEstado { st ->
                        val actualChat = st.chatRecuperacion
                        val borradorAjustado = if (
                            actualChat != null &&
                            msgs.isNotEmpty() &&
                            actualChat.borrador == "Hola, olvidé mi contraseña para entrar a Viora."
                        ) "" else actualChat?.borrador.orEmpty()
                        val next = actualChat?.copy(
                            mensajes = msgs,
                            borrador = borradorAjustado
                        )
                        obtenerSnapshot = next
                        st.copy(chatRecuperacion = next)
                    }
                }
        }
    }

    fun sincronizarSnapshot(estado: EstadoChatRecuperacion?) {
        obtenerSnapshot = estado
    }
}
