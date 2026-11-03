package com.app.administradorfarmadon.autenticacion.login.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.LoginErrorHandler
import com.app.administradorfarmadon.autenticacion.login.datos.LoginRepository
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.autenticacion.login.modelo.CausaVerificacion
import com.app.administradorfarmadon.autenticacion.login.modelo.EstadoVigilanciaAcceso
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteTipo

/**
 * Gestor de vigilancia en vivo del acceso y único ejecutor de revocación de sesión (R21, R25).
 *
 * Cumplimiento de Principios Arquitectónicos:
 * - **R21 (Permanencia Verificada):** Si el servidor emite una revocación definitiva de acceso, ejecuta la
 *   salida inmediata de la sesión limpiando el almacenamiento canónico ([SessionManager.limpiarSesion])
 *   y cerrando Firebase Auth.
 * - **R25 (Modelo Padre-Hijos / SSOT):** Traduce los eventos de vigilancia ([EstadoVigilanciaAcceso]) hacia
 *   el estado Padre ([LoginUiState]), garantizando que la UI transicione de inmediato hacia el bloqueo
 *   ([LoginScreenState.ACCESO_RESTRINGIDO]) sin estados intermedios inconsistentes.
 * - **Tolerancia a fallos no definitivos:** Las dudas de red no destruyen la sesión; reportan la causa real
 *   y permiten el reintento transparente.
 */
class GestorVigilanciaSesion(
    private val repository: LoginRepository,
    private val context: Context,
    private val actualizarEstado: ((LoginUiState) -> LoginUiState) -> Unit
) {

    private val TAG = "GestorVigilanciaSesion"
    private var vigilanciaActiva = false

    fun mostrarAccesoSuspendido(
        motivo: String = "Tu acceso fue suspendido por la administración de la farmacia.",
        titulo: String = "Acceso Restringido"
    ) {
        actualizarEstado {
            it.copy(
                cargando = false,
                loginExitoso = false,
                loginExitosoReciente = false,
                estadoPantalla = LoginScreenState.ACCESO_RESTRINGIDO,
                tituloRestringido = titulo,
                mensajeRestringido = motivo
            )
        }
    }

    /**
     * ÚNICO lugar que cierra una sesión por una respuesta DEFINITIVA del servidor.
     * Ninguna duda (red, permiso, tiempo agotado) llega hasta aquí: eso se
     * informa con su causa real y se reintenta, sin destruir la sesión.
     */
    fun negarAcceso(motivo: String, titulo: String) {
        SessionManager.limpiarSesion(context)
        repository.cerrarSesion()
        mostrarAccesoSuspendido(motivo, titulo)
    }

    /** Informa una verificación que no se pudo completar, con la causa real. */
    fun reportarNoVerificable(causa: CausaVerificacion) {
        actualizarEstado {
            it.copy(
                cargando = false,
                incidente = LoginErrorHandler.crearIncidente(
                    LoginIncidenteTipo.ERROR_BASE_DATOS,
                    customMensaje = "No pudimos verificar tu acceso en este momento.\n\n" +
                        "Causa informada: ${causa.codigo}\n\n${causa.detalle}"
                )
            )
        }
    }

    fun iniciar(uid: String) {
        if (vigilanciaActiva) return
        vigilanciaActiva = true
        observar(uid)
    }

    fun reintentar() {
        val uid = repository.obtenerUsuarioActualUid()
        if (uid.isNullOrBlank()) {
            detener()
            return
        }
        actualizarEstado { it.copy(vigilanciaAcceso = EstadoVigilanciaAcceso.Vigilando) }
        observar(uid)
    }

    fun detener() {
        vigilanciaActiva = false
        repository.detenerVigilanciaAcceso()
        actualizarEstado { it.copy(vigilanciaAcceso = EstadoVigilanciaAcceso.Vigilando) }
    }

    private fun observar(uid: String) {
        repository.observarAccesoSesion(uid) { evento ->
            when (evento) {
                is EstadoVigilanciaAcceso.Vigilando ->
                    actualizarEstado { it.copy(vigilanciaAcceso = evento) }

                is EstadoVigilanciaAcceso.FallaVerificacion ->
                    actualizarEstado { it.copy(vigilanciaAcceso = evento) }

                is EstadoVigilanciaAcceso.AccesoRevocado -> {
                    Log.w(TAG, "[VIGILANCIA] Acceso revocado en vivo: ${evento.motivo}")
                    negarAcceso(evento.motivo, "Acceso Restringido")
                }

                is EstadoVigilanciaAcceso.RegistroIlegible -> {
                    Log.w(TAG, "[VIGILANCIA] Registro ilegible en vivo: ${evento.motivo}")
                    negarAcceso(evento.motivo, "No pudimos verificar tu acceso")
                }
            }
        }
    }
}
