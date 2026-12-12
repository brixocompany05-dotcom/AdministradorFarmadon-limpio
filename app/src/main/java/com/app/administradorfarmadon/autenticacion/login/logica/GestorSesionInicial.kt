package com.app.administradorfarmadon.autenticacion.login.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.LoginRepository
import com.app.administradorfarmadon.autenticacion.login.modelo.CausaVerificacion
import com.app.administradorfarmadon.autenticacion.login.modelo.ResultadoVerificacionPostLogin
import com.app.administradorfarmadon.autenticacion.login.modelo.VerificacionInicial
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Gestor de verificación de sesión preexistente al abrir la aplicación (R21, R25).
 *
 * Cumplimiento de Principios Arquitectónicos:
 * - **R21 (Ingreso Verificado):** No da por válida una sesión localmente cacheada sin comprobar en el servidor
 *   que el usuario exista, conserve `acceso == true` y pertenezca a una farmacia activa.
 * - **R25 (Modelo Padre-Hijos / SSOT):** Emite el resultado como una proyección unificada en [LoginUiState.verificacionInicial],
 *   evitando que la pantalla mantenga banderas independientes de validación de arranque.
 * - **R21 (Solicitud en trámite):** Si la ficha todavía no existe o está en proceso,
 *   pregunta al servidor por la solicitud del `uid` antes de negar el acceso; mientras
 *   haya solicitud, la sesión se conserva y la pantalla muestra su estado en vivo.
 */
class GestorSesionInicial(
    private val repository: LoginRepository,
    private val scope: CoroutineScope,
    private val context: Context,
    private val solicitudGestor: SolicitudAccesoGestor,
    private val actualizarEstado: ((LoginUiState) -> LoginUiState) -> Unit,
    private val negarAcceso: (motivo: String, titulo: String) -> Unit
) {

    private val TAG = "GestorSesionInicial"

    private companion object {
        /**
         * Tope total de una verificación de arranque: pasado este tiempo se
         * informa la causa y se reintenta al volver la red, en vez de colgar
         * minutos en reintentos de lectura encadenados tras un parpadeo de
         * red al despertar la tablet.
         */
        const val TIMEOUT_VERIFICACION_TOTAL_MS = 12_000L
    }

    private var verificacionJob: Job? = null

    fun verificar() {
        verificacionJob?.cancel()
        verificacionJob = scope.launch {
            try {
                withTimeout(TIMEOUT_VERIFICACION_TOTAL_MS) { verificarUnaVez() }
            } catch (e: TimeoutCancellationException) {
                Log.w(
                    TAG,
                    "[SESION] Verificación inicial venció el tope total (${TIMEOUT_VERIFICACION_TOTAL_MS}ms); se informa y se reintenta cuando la red responda"
                )
                actualizarEstado {
                    it.copy(
                        verificacionInicial = VerificacionInicial.NoVerificable(
                            CausaVerificacion(
                                codigo = "TIMEOUT_VERIFICACION",
                                detalle = "La verificación de sesión tardó más de lo habitual en responder.",
                                reintentable = true
                            )
                        )
                    )
                }
            }
        }
    }

    private suspend fun verificarUnaVez() {
            actualizarEstado { it.copy(verificacionInicial = VerificacionInicial.Pendiente) }
            val uid = repository.obtenerUsuarioActualUid()
            if (uid.isNullOrBlank()) {
                actualizarEstado { it.copy(verificacionInicial = VerificacionInicial.Denegada(
                    motivo = "No encontramos una sesión abierta. Ingresa de nuevo con tu correo y contraseña.",
                    titulo = "Sesión no encontrada"
                )) }
                return
            }

            val userDoc = try {
                // La puerta de entrada pregunta siempre al servidor: una copia
                // vieja del teléfono no decide quién entra. Sin conexión no se
                // deja pasar: se avisa y se reintenta.
                repository.consultarUsuarioFarmacia(uid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "[SESION] No se pudo leer el perfil: ${e.message}")
                actualizarEstado {
                    it.copy(
                        verificacionInicial = VerificacionInicial.NoVerificable(
                            repository.clasificarCausaVerificacion(e)
                        )
                    )
                }
                return
            }

            if (!userDoc.exists()) {
                // Sin ficha todavía puede ser un postulante con solicitud en
                // trámite. Se pregunta al servidor antes de negar: solo se cierra
                // la sesión cuando no hay ni ficha ni solicitud (R21).
                if (resolverSolicitudSinFicha(uid)) return

                negarAcceso(
                    "Tu usuario ya no existe en el sistema. Contacta a soporte de BRIXO.",
                    "No pudimos verificar tu acceso"
                )
                actualizarEstado {
                    it.copy(verificacionInicial = VerificacionInicial.Denegada(
                        motivo = "Tu usuario ya no existe en el sistema. Contacta a soporte de BRIXO.",
                        titulo = "No pudimos verificar tu acceso"
                    ))
                }
                return
            }

            val emailSesion = repository.obtenerUsuarioActualEmail() ?: ""
            val resultado = try {
                verificarAcceso(uid, userDoc, emailSesion)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "[SESION] Verificación fallida: ${e.message}")
                actualizarEstado {
                    it.copy(
                        verificacionInicial = VerificacionInicial.NoVerificable(
                            repository.clasificarCausaVerificacion(e)
                        )
                    )
                }
                return
            }

            when (resultado) {
                is ResultadoVerificacionPostLogin.Ok -> {
                    repository.guardarSesionVerificada(context, uid, resultado)
                    actualizarEstado { it.copy(verificacionInicial = VerificacionInicial.Ok) }
                }
                is ResultadoVerificacionPostLogin.PerfilEnProceso -> {
                    // La ficha existe pero aún no tiene la farmacia asignada.
                    // Si hay una solicitud Brixo, se muestra su estado real en
                    // vez de reintentar a ciegas hasta expulsar a la persona.
                    if (!resolverSolicitudSinFicha(uid)) {
                        actualizarEstado {
                            it.copy(verificacionInicial = VerificacionInicial.PerfilEnProceso)
                        }
                    }
                }
                is ResultadoVerificacionPostLogin.AccesoDenegado -> {
                    negarAcceso(resultado.motivo, resultado.titulo)
                    actualizarEstado {
                        it.copy(
                            verificacionInicial = VerificacionInicial.Denegada(
                                motivo = resultado.motivo,
                                titulo = resultado.titulo
                            )
                        )
                    }
                }
                is ResultadoVerificacionPostLogin.AccesoNoVerificable ->
                    actualizarEstado {
                        it.copy(verificacionInicial = VerificacionInicial.NoVerificable(resultado.causa))
                    }
            }
    }

    /**
     * Resuelve el caso en que la ficha del usuario todavía no está lista
     * (no existe o está en proceso de sincronización).
     *
     * Pregunta al servidor si existe una solicitud Brixo para ese `uid`. Si
     * existe, conserva la sesión y entrega el estado real a la pantalla de
     * acceso; si el servidor confirma que no hay solicitud, devuelve `false`
     * para que el llamador aplique la decisión que corresponda.
     *
     * Una duda de red tampoco destruye la sesión: se informa la causa real como
     * [VerificacionInicial.NoVerificable] y se devuelve `true`.
     *
     * @param uid Identificador de Firebase del usuario con sesión abierta.
     * @return `true` si la sesión ya quedó resuelta (solicitud mostrada o duda
     *   informada); `false` si el servidor confirmó que no hay solicitud.
     */
    private suspend fun resolverSolicitudSinFicha(uid: String): Boolean {
        val solicitud = try {
            repository.consultarSolicitud(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "[SESION] No se pudo consultar la solicitud: ${e.message}")
            actualizarEstado {
                it.copy(
                    verificacionInicial = VerificacionInicial.NoVerificable(
                        repository.clasificarCausaVerificacion(e)
                    )
                )
            }
            return true
        }

        if (solicitud == null || !solicitud.exists()) return false

        // La lectura ya se hizo contra el servidor: se entrega a la escucha en
        // vivo para no repetirla y se conserva la sesión mientras haya trámite.
        solicitudGestor.observarSolicitudEnTiempoReal(uid, solicitud)
        actualizarEstado { it.copy(verificacionInicial = VerificacionInicial.SolicitudEnProceso) }
        return true
    }

    private suspend fun verificarAcceso(
        uid: String,
        userDoc: DocumentSnapshot,
        emailSesion: String
    ): ResultadoVerificacionPostLogin {
        return repository.verificarAccesoPostLogin(uid, userDoc, emailSesion)
    }
}
