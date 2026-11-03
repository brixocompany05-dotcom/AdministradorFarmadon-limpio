package com.app.administradorfarmadon.autenticacion.login.logica

import android.util.Log
import com.app.administradorfarmadon.autenticacion.listanegra.datos.esFallaConexion
import com.app.administradorfarmadon.autenticacion.login.datos.LoginRepository
import com.app.administradorfarmadon.compartido.codigoSoporte
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Gestor del flujo de recuperación de contraseña por correo electrónico (R25).
 *
 * Cumplimiento de Principios Arquitectónicos:
 * - **R25 (Modelo Padre-Hijos / SSOT):** Reporta los mensajes modales y el estado de carga exclusivamente
 *   a través de [LoginUiState.mensajeDialogo] y [LoginUiState.cargando], sin estados locales desconectados.
 * - **Sin fallos mudos (R19):** Todo error de red o de servicio se mapea a un mensaje transparente en español
 *   con código de soporte, sin exponer tecnicismos crudos al usuario.
 */
class GestorRecuperacionContrasena(
    private val repository: LoginRepository,
    private val scope: CoroutineScope,
    private val actualizarEstado: ((LoginUiState) -> LoginUiState) -> Unit
) {

    private val TAG = "GestorRecuperacionContrasena"
    private var trabajo: Job? = null

    /**
     * Envía el enlace de recuperación al correo. Un solo envío en curso: dos
     * toques no mandan dos correos. Si la persona cancela, el envío se corta y
     * no queda ningún aviso fantasma.
     */
    fun recuperar(emailInput: String) {
        if (trabajo?.isActive == true) return
        val (esValido, resultadoVal) = ValidadorLogin.validarEmailRecuperacion(emailInput)
        if (!esValido) {
            actualizarEstado {
                it.copy(
                    mensajeDialogo = "Recuperar Contraseña" to resultadoVal
                )
            }
            return
        }
        val email = resultadoVal
        actualizarEstado {
            it.copy(cargando = true, detalleCarga = "Enviando el correo de recuperación...")
        }
        trabajo = scope.launch {
            try {
                repository.enviarCorreoRecuperacion(email)
                actualizarEstado {
                    it.copy(
                        cargando = false,
                        detalleCarga = "",
                        mensajeDialogo = "Correo Enviado" to "Hemos enviado un enlace a $email para que puedas restablecer tu contraseña."
                    )
                }
            } catch (e: CancellationException) {
                // La persona canceló: no se avisa nada, no se inventa nada.
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "[LOGIN] No se pudo enviar el correo de recuperación: ${e.message}", e)
                val sinConexion = esFallaConexion(e)
                actualizarEstado {
                    it.copy(
                        cargando = false,
                        detalleCarga = "",
                        mensajeDialogo = "No pudimos enviar el correo" to (
                            if (sinConexion) "Revisa tu internet e intenta de nuevo."
                            else "No pudimos enviar el correo de recuperación. Verifica el correo e intenta de nuevo."
                        ) + "\n\nCódigo para soporte: ${e.codigoSoporte()}"
                    )
                }
            }
        }
    }

    /** Corta el envío en curso: la persona decidió no continuar. */
    fun cancelar() {
        trabajo?.cancel()
        trabajo = null
    }
}
