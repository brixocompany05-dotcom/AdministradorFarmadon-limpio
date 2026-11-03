package com.app.administradorfarmadon.autenticacion.login.datos

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.*
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.app.administradorfarmadon.autenticacion.listanegra.datos.ErrorVerificacionListaNegra
import com.app.administradorfarmadon.autenticacion.listanegra.datos.esFallaConexion
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteAccion
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteTipo
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteUi
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginMensajes
import com.app.administradorfarmadon.autenticacion.login.modelo.*

/**
 * Manejador centralizado y Fuente Única de la Verdad (SSOT - R25) para la clasificación de errores e incidentes de login.
 *
 * Cumplimiento de Principios Arquitectónicos:
 * - **Sin fallos mudos (R19) y Verdad (R3):** Traduce fielmente excepciones de red, Firebase Auth y Firestore
 *   en incidentes tipificados con causa real comprensible y siguiente paso visible.
 */
object LoginErrorHandler {

    /**
     * Mapea una excepción cruda de la plataforma o red hacia el tipo de incidente tipificado ([LoginIncidenteTipo]).
     *
     * @param e Excepción capturada durante el flujo de login.
     * @return Tipo de incidente clasificado.
     */
    fun mapearError(e: Exception?): LoginIncidenteTipo {
        return when (e) {
            is FirebaseNetworkException -> LoginIncidenteTipo.SIN_INTERNET
            is ErrorVerificacionListaNegra -> if (esFallaConexion(e)) LoginIncidenteTipo.SIN_INTERNET else LoginIncidenteTipo.ERROR_BASE_DATOS
            is FirebaseFirestoreException -> {
                when (e.code) {
                    FirebaseFirestoreException.Code.UNAVAILABLE,
                    FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> LoginIncidenteTipo.ERROR_BASE_DATOS
                    FirebaseFirestoreException.Code.PERMISSION_DENIED -> LoginIncidenteTipo.ACCESO_BLOQUEADO
                    FirebaseFirestoreException.Code.NOT_FOUND -> LoginIncidenteTipo.USUARIO_NO_REGISTRADO
                    else -> LoginIncidenteTipo.ERROR_BASE_DATOS
                }
            }
            is FirebaseAuthException -> {
                when (e.errorCode) {
                    "ERROR_USER_DISABLED", "USER_DISABLED" -> LoginIncidenteTipo.ACCESO_BLOQUEADO
                    "ERROR_USER_NOT_FOUND", "USER_NOT_FOUND" -> LoginIncidenteTipo.USUARIO_NO_REGISTRADO
                    "ERROR_TOO_MANY_REQUESTS", "TOO_MANY_ATTEMPTS_TRY_LATER" -> LoginIncidenteTipo.DEMASIADOS_INTENTOS
                    "ERROR_INVALID_EMAIL", "INVALID_EMAIL" -> LoginIncidenteTipo.CREDENCIALES_INCORRECTAS
                    "ERROR_OPERATION_NOT_ALLOWED", "OPERATION_NOT_ALLOWED" -> LoginIncidenteTipo.ERROR_FIREBASE_AUTH
                    "ERROR_CREDENTIAL_TOO_OLD_LOGIN_AGAIN", "CREDENTIAL_TOO_OLD_LOGIN_AGAIN" -> LoginIncidenteTipo.ERROR_FIREBASE_AUTH
                    "ERROR_NETWORK_REQUEST_FAILED" -> LoginIncidenteTipo.SIN_INTERNET
                    "ERROR_UNAVAILABLE", "UNAVAILABLE" -> LoginIncidenteTipo.ERROR_FIREBASE_AUTH
                    "ERROR_INTERNAL_ERROR", "INTERNAL" -> LoginIncidenteTipo.ERROR_FIREBASE_AUTH
                    else -> when (e) {
                        is FirebaseAuthInvalidUserException,
                        is FirebaseAuthInvalidCredentialsException -> LoginIncidenteTipo.CREDENCIALES_INCORRECTAS
                        else -> LoginIncidenteTipo.ERROR_DESCONOCIDO
                    }
                }
            }
            else -> {
                val msg = e?.message?.lowercase() ?: ""
                when {
                    msg.contains("network") || msg.contains("connection") -> LoginIncidenteTipo.SIN_INTERNET
                    msg.contains("permission_denied") -> LoginIncidenteTipo.ACCESO_BLOQUEADO
                    msg.contains("timeout") || msg.contains("deadline") -> LoginIncidenteTipo.ERROR_BASE_DATOS
                    msg.contains("unavailable") || msg.contains("service") -> LoginIncidenteTipo.ERROR_FIREBASE_AUTH
                    else -> LoginIncidenteTipo.ERROR_DESCONOCIDO
                }
            }
        }
    }

    /**
     * Construye el modelo de incidente ([LoginIncidenteUi]) listo para renderizarse en la UI.
     *
     * @param tipo Tipo de incidente clasificado.
     * @param customMensaje Mensaje personalizado opcional que sustituye o complementa el mensaje base.
     * @param errorOriginal Excepción original para extracción de códigos de diagnóstico si aplica.
     * @return Instancia inmutable de [LoginIncidenteUi].
     */
    fun crearIncidente(
        tipo: LoginIncidenteTipo,
        customMensaje: String? = null,
        errorOriginal: Exception? = null
    ): LoginIncidenteUi {
        return when (tipo) {
            LoginIncidenteTipo.CAMPOS_VACIOS -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.CAMPOS_VACIOS_TITULO,
                mensaje = LoginMensajes.CAMPOS_VACIOS_MENSAJE,
                icono = Icons.Default.Info,
                accionPrincipal = LoginIncidenteAccion.Descartar
            )
            LoginIncidenteTipo.CREDENCIALES_INCORRECTAS -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.CREDENCIALES_INCORRECTAS_TITULO,
                mensaje = LoginMensajes.CREDENCIALES_INCORRECTAS_MENSAJE,
                icono = Icons.Default.Lock,
                accionPrincipal = LoginIncidenteAccion.Reintentar,
                accionSecundaria = LoginIncidenteAccion.LimpiarCampos
            )
            LoginIncidenteTipo.USUARIO_NO_REGISTRADO -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.USUARIO_NO_REGISTRADO_TITULO,
                mensaje = LoginMensajes.USUARIO_NO_REGISTRADO_MENSAJE,
                icono = Icons.Default.PersonSearch,
                accionPrincipal = LoginIncidenteAccion.IrARegistro
            )
            LoginIncidenteTipo.REGISTRO_INCOMPLETO -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.REGISTRO_INCOMPLETO_TITULO,
                mensaje = customMensaje ?: LoginMensajes.REGISTRO_INCOMPLETO_MENSAJE,
                icono = Icons.Default.HourglassEmpty,
                accionPrincipal = LoginIncidenteAccion.CompletarRegistro,
                accionSecundaria = LoginIncidenteAccion.ContactarSoporte
            )
            LoginIncidenteTipo.SOLICITUD_PENDIENTE -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.SOLICITUD_PENDIENTE_TITULO,
                mensaje = customMensaje ?: LoginMensajes.SOLICITUD_PENDIENTE_FALLBACK,
                icono = Icons.Default.HourglassEmpty,
                accionPrincipal = LoginIncidenteAccion.ContactarSoporte
            )
            LoginIncidenteTipo.SOLICITUD_EN_REVISION -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.SOLICITUD_EN_REVISION_TITULO,
                mensaje = customMensaje ?: LoginMensajes.SOLICITUD_EN_REVISION_FALLBACK,
                icono = Icons.AutoMirrored.Filled.FactCheck,
                accionPrincipal = LoginIncidenteAccion.ContactarSoporte
            )
            LoginIncidenteTipo.SOLICITUD_RECHAZADA -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.SOLICITUD_RECHAZADA_TITULO,
                mensaje = customMensaje ?: LoginMensajes.SOLICITUD_RECHAZADA_FALLBACK,
                icono = Icons.AutoMirrored.Filled.AssignmentReturn,
                accionPrincipal = LoginIncidenteAccion.CorregirSolicitud,
                accionSecundaria = LoginIncidenteAccion.ContactarSoporte
            )
            LoginIncidenteTipo.USUARIO_BANEADO -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.USUARIO_BANEADO_TITULO,
                mensaje = customMensaje ?: LoginMensajes.USUARIO_BANEADO_FALLBACK,
                icono = Icons.Default.GppBad,
                accionPrincipal = LoginIncidenteAccion.ContactarSoporte,
                accionSecundaria = null
            )
            LoginIncidenteTipo.ACCESO_BLOQUEADO -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.ACCESO_BLOQUEADO_TITULO,
                mensaje = LoginMensajes.ACCESO_BLOQUEADO_MENSAJE,
                icono = Icons.Default.Block,
                accionPrincipal = LoginIncidenteAccion.ContactarSoporte
            )
            LoginIncidenteTipo.ERROR_BASE_DATOS -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.ERROR_BASE_DATOS_TITULO,
                mensaje = customMensaje ?: LoginMensajes.ERROR_BASE_DATOS_MENSAJE,
                icono = Icons.Default.Storage,
                accionPrincipal = LoginIncidenteAccion.Reintentar
            )
            LoginIncidenteTipo.SIN_INTERNET -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.SIN_INTERNET_TITULO,
                mensaje = LoginMensajes.SIN_INTERNET_MENSAJE,
                icono = Icons.Default.WifiOff,
                accionPrincipal = LoginIncidenteAccion.Reintentar
            )
            LoginIncidenteTipo.SERVICIO_NO_DISPONIBLE -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.SERVICIO_NO_DISPONIBLE_TITULO,
                mensaje = LoginMensajes.SERVICIO_NO_DISPONIBLE_MENSAJE,
                icono = Icons.Default.CloudOff,
                accionPrincipal = LoginIncidenteAccion.Reintentar
            )
            LoginIncidenteTipo.DEMASIADOS_INTENTOS -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.DEMASIADOS_INTENTOS_TITULO,
                mensaje = LoginMensajes.DEMASIADOS_INTENTOS_MENSAJE,
                icono = Icons.Default.Timer,
                accionPrincipal = LoginIncidenteAccion.Reintentar
            )
            LoginIncidenteTipo.ERROR_DESCONOCIDO -> {
                val codigo = errorOriginal?.let { err ->
                    when (err) {
                        is FirebaseAuthException -> "FirebaseAuth #${err.errorCode}"
                        else -> "${err::class.simpleName}: ${err.message?.take(100)}"
                    }
                } ?: "Código no disponible"

                LoginIncidenteUi(
                    tipo = tipo,
                    titulo = LoginMensajes.ERROR_DESCONOCIDO_TITULO,
                    mensaje = "Ocurrió un problema inesperado.\n\n" +
                            "Código: $codigo\n\n" +
                            "Si el problema persiste, contacta a soporte con este código.",
                    icono = Icons.Default.Error,
                    accionPrincipal = LoginIncidenteAccion.Reintentar,
                    accionSecundaria = LoginIncidenteAccion.ContactarSoporte
                )
            }
            else -> LoginIncidenteUi(
                tipo = tipo,
                titulo = LoginMensajes.ERROR_DESCONOCIDO_TITULO,
                mensaje = LoginMensajes.ERROR_DESCONOCIDO_MENSAJE,
                icono = Icons.Default.Error,
                accionPrincipal = LoginIncidenteAccion.Reintentar
            )
        }
    }
}
