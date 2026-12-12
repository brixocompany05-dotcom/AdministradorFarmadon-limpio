package com.app.administradorfarmadon.autenticacion.login.logica

import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteUi
import com.app.administradorfarmadon.autenticacion.login.modelo.VerificacionInicial
import com.app.administradorfarmadon.autenticacion.login.modelo.EstadoVigilanciaAcceso

/**
 * Estados visuales de la consola de acceso.
 */
enum class LoginScreenState {
    /** Formulario de ingreso regular (correo y contraseña). */
    LOGIN,
    /** Bloqueo de pantalla cuando el acceso está denegado por administración o suspensión. */
    ACCESO_RESTRINGIDO
}

/** Tono visual de un estado de solicitud: la pantalla solo traduce, no interpreta. */
enum class TonoEstadoSolicitud { NEUTRO, ALERTA, ERROR, EXITO }

/**
 * Estado REAL de la solicitud del usuario, leído en vivo del servidor.
 *
 * Única verdad de lo que cada estado significa (rótulo, mensaje y tono): la
 * pantalla lo dibuja y jamás inventa un significado que la central no escribió.
 */
data class SolicitudEstadoUi(
    val estado: String = "pendiente",
    val mensajeBrixo: String = "",
    val uid: String = "",
    val correccionSolicitada: Boolean = false,
    val fechaCorreccion: String = ""
) {
    /** Rótulo del estado, tal como es. */
    val etiqueta: String
        get() = when {
            estado == "aprobada" -> "APROBADA"
            estado == "en_revision" -> "EN REVISIÓN"
            correccionSolicitada && fechaCorreccion.isBlank() -> "CORRECCIÓN SOLICITADA"
            correccionSolicitada && fechaCorreccion.isNotBlank() -> "CORRECCIÓN ENVIADA"
            estado == "rechazada" -> "RECHAZADA"
            estado == "observada" -> "OBSERVADA"
            estado == "pendiente" -> "PENDIENTE"
            else -> "ESTADO DESCONOCIDO"
        }

    /**
     * Mensaje de la pantalla: el que escribió BRIXO si existe; si no, el
     * significado real del estado. Un estado que no se conoce se dice tal cual;
     * jamás se pinta como "todo bien".
     */
    val mensaje: String
        get() = when {
            mensajeBrixo.isNotBlank() -> mensajeBrixo
            estado == "aprobada" -> "¡Tu cuenta fue aprobada! Estamos abriendo tu espacio."
            estado == "en_revision" -> "La central BRIXO está revisando tu solicitud. Te avisaremos cuando haya novedades."
            correccionSolicitada && fechaCorreccion.isBlank() -> "La central pidió corregir algunos datos de tu solicitud. Toca Corregir para verlos."
            correccionSolicitada && fechaCorreccion.isNotBlank() -> "Ya enviamos tu corrección a la central de BRIXO. Está en cola de revisión; te avisaremos cuando haya una respuesta."
            estado == "rechazada" -> "Tu solicitud no fue aprobada. Contacta a soporte para conocer los detalles."
            estado == "observada" -> "La central dejó una observación en tu solicitud. Contacta a soporte para conocerla."
            estado == "pendiente" -> "Tu solicitud fue recibida y está en cola de revisión."
            else -> "No reconocemos el estado de tu solicitud. Contacta a soporte para revisarla."
        }

    /** Tono del estado: la pantalla solo lo traduce a un color. */
    val tono: TonoEstadoSolicitud
        get() = when {
            estado == "rechazada" -> TonoEstadoSolicitud.ERROR
            estado == "aprobada" -> TonoEstadoSolicitud.EXITO
            estado == "en_revision" || estado == "observada" -> TonoEstadoSolicitud.ALERTA
            correccionSolicitada && fechaCorreccion.isBlank() -> TonoEstadoSolicitud.ALERTA
            else -> TonoEstadoSolicitud.NEUTRO
        }
}

/**
 * Estado inmutable Padre (Single Source of Truth - SSOT) del módulo de autenticación y login (R25).
 *
 * Cumple con el estándar estricto de Modelo Padre-Hijos (R25) y Unidirectional Data Flow (UDF):
 * - Representa la única fuente de verdad para la pantalla de acceso y todos sus componentes hijos
 *   ([com.app.administradorfarmadon.autenticacion.login.ui.LoginScreen],
 *   [com.app.administradorfarmadon.autenticacion.login.ui.componentes.LoginContent],
 *   [com.app.administradorfarmadon.autenticacion.login.ui.componentes.LoginOverlays],
 *   [com.app.administradorfarmadon.autenticacion.login.ui.componentes.LoginIncidenteBubble], etc.).
 * - Prohibido mantener estados locales duplicados o banderas paralelas en los componentes hijos;
 *   cualquier cambio de texto, error, overlay o indicador de carga se centraliza aquí.
 * - Toda mutación se produce en cascada mediante transformaciones inmutables en [LoginViewModel].
 *
 * @property estadoPantalla Estado visual actual: formulario de login estándar o bloqueo por acceso restringido.
 * @property sesionInicialResuelta Indica si la verificación de la sesión existente al arrancar concluyó.
 * @property cargando Bandera global que indica si una operación asíncrona de autenticación o verificación está en curso.
 * @property detalleCarga Explicación textual transparente de la operación en curso mostrada en el overlay de carga.
 * @property usuario Correo electrónico o identificador ingresado en el formulario.
 * @property contrasena Contraseña ingresada en el formulario.
 * @property mensajeRestringido Motivo oficial de denegación de acceso cuando la cuenta o farmacia está bloqueada.
 * @property tituloRestringido Encabezado del bloqueo de acceso.
 * @property mensajeDialogo Par (título, mensaje) para diálogos modales informativos (ej. recuperación de contraseña).
 * @property loginExitoso Indica si la autenticación y verificación de acceso culminaron con éxito.
 * @property usuarioAutenticadoEmail Correo del usuario autenticado confirmado por Firebase Auth.
 * @property loginExitosoReciente Bandera efímera para coordinar transiciones de navegación inmediata.
 * @property resolucionSesionFallida Indica si la verificación inicial falló de manera no recuperable.
 * @property errorResolucionSesion Mensaje de error asociado a la falla de resolución de sesión.
 * @property estadoRed Estado de conectividad de red en tiempo real observado desde [NetworkHealthMonitor].
 * @property incidente Incidente o error tipificado actualmente desplegado en la burbuja de aviso.
 * @property estadoSolicitud Estado de la solicitud de alta en revisión por BRIXO cuando el usuario aún no tiene farmacia activa.
 * @property vigilanciaAcceso Estado de la escucha activa en vivo sobre los permisos y vigencia de la farmacia.
 * @property verificacionInicial Resultado de la validación inicial de sesión al abrir la aplicación.
 */
data class EstadoChatRecuperacion(
    val ticketId: String = "",
    val email: String = "",
    val nombre: String = "",
    val borrador: String = "",
    val enviando: Boolean = false,
    val error: String? = null,
    val mensajes: List<com.app.administradorfarmadon.soporte.modelo.MensajeSoporte> = emptyList(),
    val estadoTicket: com.app.administradorfarmadon.autenticacion.login.datos.EstadoTicketRecuperacion =
        com.app.administradorfarmadon.autenticacion.login.datos.EstadoTicketRecuperacion()
)

data class LoginUiState(
    val estadoPantalla: LoginScreenState = LoginScreenState.LOGIN,
    val sesionInicialResuelta: Boolean = false,
    val cargando: Boolean = false,
    /** Qué se está haciendo de verdad mientras carga; lo escribe quien inicia la operación. */
    val detalleCarga: String = "",
    val usuario: String = "",
    val contrasena: String = "",
    val mensajeRestringido: String? = null,
    val tituloRestringido: String = "Acceso Restringido",
    val mensajeDialogo: Pair<String, String>? = null,
    val chatRecuperacion: EstadoChatRecuperacion? = null,
    val loginExitoso: Boolean = false,
    val usuarioAutenticadoEmail: String? = null,
    val loginExitosoReciente: Boolean = false,
    val resolucionSesionFallida: Boolean = false,
    val errorResolucionSesion: String? = null,
    val estadoRed: NetworkStatus = NetworkHealthMonitor.status.value,
    val incidente: LoginIncidenteUi? = null,
    val estadoSolicitud: SolicitudEstadoUi? = null,
    val vigilanciaAcceso: EstadoVigilanciaAcceso = EstadoVigilanciaAcceso.Vigilando,
    val verificacionInicial: VerificacionInicial = VerificacionInicial.Pendiente
)
