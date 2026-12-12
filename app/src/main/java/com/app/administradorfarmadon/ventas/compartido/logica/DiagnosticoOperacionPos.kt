package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeoutException

/**
 * Categorías de fallas operativas y técnicas durante operaciones en el POS.
 */
enum class TipoFallaOperacionPos {
    SIN_CONEXION_RED,
    PERMISOS_O_SESION,
    CONFLICTO_STOCK_O_CONCURRENCIA,
    TURNO_CAJA_INVALIDO,
    LIMITE_SERVIDOR_SATURADO,
    VALIDACION_NEGOCIO,
    ERROR_INTERNO_FIREBASE
}

/**
 * Diagnóstico claro, verídico y humano de una falla en el servidor o en la red (R9 / AGENTS.md).
 */
data class DiagnosticoFallaOperacion(
    val tipo: TipoFallaOperacionPos,
    val titulo: String,
    val mensajeUsuario: String,
    val detalleTecnico: String,
    val sugerenciaAccion: String
) {
    /** Formato unificado para presentar en alertas flotantes o banners de UI. */
    fun mensajeCompleto(): String {
        return if (sugerenciaAccion.isBlank()) {
            "$titulo: $mensajeUsuario"
        } else {
            "$titulo: $mensajeUsuario $sugerenciaAccion"
        }.trim()
    }
}

/**
 * Analizador y traductor unificado de excepciones para todas las operaciones del POS
 * (ventas, devoluciones, cambios, anulación y caja).
 * Distingue inequívocamente entre problemas reales de conexión física/red,
 * errores de permisos/sesión en Firebase, conflictos de concurrencia de stock
 * o reglas de negocio de caja y comprobantes (R3, R9, R11).
 */
object DiagnosticoOperacionPos {

    fun analizar(error: Throwable?): DiagnosticoFallaOperacion {
        if (error == null) {
            return DiagnosticoFallaOperacion(
                tipo = TipoFallaOperacionPos.VALIDACION_NEGOCIO,
                titulo = "Atención requerida",
                mensajeUsuario = "La operación no pudo ser procesada.",
                detalleTecnico = "",
                sugerenciaAccion = "Verifica los datos e intenta nuevamente."
            )
        }

        val causaRaiz = extraerCausaRaiz(error)
        val mensajeOriginal = causaRaiz.message.orEmpty().trim()

        // 1. Conectividad física o tiempo de red agotado
        if (esFallaDeConexion(causaRaiz)) {
            if (NetworkHealthMonitor.isOnline()) {
                return DiagnosticoFallaOperacion(
                    tipo = TipoFallaOperacionPos.SIN_CONEXION_RED,
                    titulo = NetworkHealthMonitor.TITULO_LENTA,
                    mensajeUsuario = NetworkHealthMonitor.MENSAJE_LENTA,
                    detalleTecnico = if (mensajeOriginal.isNotBlank()) "Red: $mensajeOriginal" else "Falla de comunicación HTTP/gRPC",
                    sugerenciaAccion = ""
                )
            }
            return DiagnosticoFallaOperacion(
                tipo = TipoFallaOperacionPos.SIN_CONEXION_RED,
                titulo = NetworkHealthMonitor.TITULO_SIN_CONEXION,
                mensajeUsuario = NetworkHealthMonitor.COLA_VENTAS,
                detalleTecnico = if (mensajeOriginal.isNotBlank()) "Red: $mensajeOriginal" else "Falla de comunicación HTTP/gRPC",
                sugerenciaAccion = ""
            )
        }

        // 2. Detección de Permisos / Autenticación en Firebase Firestore
        if (esFallaDePermisos(causaRaiz)) {
            return DiagnosticoFallaOperacion(
                tipo = TipoFallaOperacionPos.PERMISOS_O_SESION,
                titulo = "Sesión o permisos no válidos",
                mensajeUsuario = "Tu sesión de usuario ha expirado o no cuenta con autorización para operar en esta sucursal.",
                detalleTecnico = "Firestore Auth/Rule Denied: ${causaRaiz.javaClass.simpleName} - $mensajeOriginal",
                sugerenciaAccion = "Cierra sesión e inicia nuevamente con tu usuario autorizado."
            )
        }

        // 3. Detección de Saturación o Cuota de Servidor Firebase
        if (causaRaiz is FirebaseFirestoreException && causaRaiz.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED) {
            return DiagnosticoFallaOperacion(
                tipo = TipoFallaOperacionPos.LIMITE_SERVIDOR_SATURADO,
                titulo = "Servidor temporalmente ocupado",
                mensajeUsuario = "La base de datos está procesando una alta carga de peticiones en este instante.",
                detalleTecnico = "RESOURCE_EXHAUSTED: $mensajeOriginal",
                sugerenciaAccion = "Espera unos segundos y presiona el botón nuevamente."
            )
        }

        // 4. Detección de Conflicto de Concurrencia o Stock cambiado por otra terminal
        if (esConflictoDeStockOTransaccion(causaRaiz, mensajeOriginal)) {
            return DiagnosticoFallaOperacion(
                tipo = TipoFallaOperacionPos.CONFLICTO_STOCK_O_CONCURRENCIA,
                titulo = "Stock modificado por otra caja",
                mensajeUsuario = if (mensajeOriginal.contains("stock", ignoreCase = true) || mensajeOriginal.contains("lote", ignoreCase = true)) {
                    mensajeOriginal
                } else {
                    "El inventario de uno de los productos cambió mientras preparabas la operación."
                },
                detalleTecnico = "Transaction Conflict: $mensajeOriginal",
                sugerenciaAccion = "Se actualizó la disponibilidad en pantalla. Revisa las cantidades."
            )
        }

        // 5. Detección de Turno de Caja Cerrado o Vencido (solo frases específicas del turno, no saldo de caja)
        val msgLower = mensajeOriginal.lowercase()
        if (msgLower.contains("turno de caja") ||
            msgLower.contains("turno vencido") ||
            msgLower.contains("bloqueo operativo") ||
            msgLower.contains("ya está cerrada")
        ) {
            return DiagnosticoFallaOperacion(
                tipo = TipoFallaOperacionPos.TURNO_CAJA_INVALIDO,
                titulo = "Turno de caja no disponible",
                mensajeUsuario = mensajeOriginal,
                detalleTecnico = "Turno Validation: $mensajeOriginal",
                sugerenciaAccion = "Abre o reanuda tu turno en la sección Caja para poder continuar."
            )
        }

        // 6. Otras fallas de Firebase Firestore
        if (causaRaiz is FirebaseFirestoreException) {
            return DiagnosticoFallaOperacion(
                tipo = TipoFallaOperacionPos.ERROR_INTERNO_FIREBASE,
                titulo = "Falla del servidor Firestore (${causaRaiz.code.name})",
                mensajeUsuario = if (mensajeOriginal.isNotBlank()) mensajeOriginal else "El servidor devolvió el código ${causaRaiz.code.name}.",
                detalleTecnico = "Firestore Code ${causaRaiz.code}: $mensajeOriginal",
                sugerenciaAccion = "Si el problema persiste, contacta a soporte técnico indicando el código."
            )
        }

        // 7. Error de negocio / Validación directa (saldos, reglas, motivos, etc.)
        return DiagnosticoFallaOperacion(
            tipo = TipoFallaOperacionPos.VALIDACION_NEGOCIO,
            titulo = "Atención requerida",
            mensajeUsuario = if (mensajeOriginal.isNotBlank()) mensajeOriginal else "Ocurrió un problema al procesar la operación.",
            detalleTecnico = "${causaRaiz.javaClass.simpleName}: $mensajeOriginal",
            sugerenciaAccion = "Revisa los datos e intenta nuevamente."
        )
    }

    /**
     * R28: solo dos causas admiten un reintento consciente con la misma
     * identidad (la huella idempotente hace que reintentar nunca duplique).
     * Sesión/permiso se resuelven re-ingresando; un conflicto o un error de
     * negocio se resuelven revisando datos, no re-presionando el botón.
     */
    fun esReintentable(tipo: TipoFallaOperacionPos): Boolean =
        tipo == TipoFallaOperacionPos.SIN_CONEXION_RED ||
            tipo == TipoFallaOperacionPos.LIMITE_SERVIDOR_SATURADO

    private fun esFallaDeConexion(t: Throwable): Boolean {
        if (t is UnknownHostException || t is SocketTimeoutException || t is TimeoutException || t is FirebaseNetworkException) return true
        if (t is FirebaseFirestoreException) {
            return t.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                t.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
        }
        val msg = t.message.orEmpty()
        return msg.contains("Unable to resolve host", ignoreCase = true) ||
            msg.contains("failed to connect", ignoreCase = true) ||
            msg.contains("network error", ignoreCase = true) ||
            msg.contains("timeout", ignoreCase = true)
    }

    private fun esFallaDePermisos(t: Throwable): Boolean {
        if (t is FirebaseAuthException) return true
        if (t is FirebaseFirestoreException) {
            return t.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                t.code == FirebaseFirestoreException.Code.UNAUTHENTICATED
        }
        val msg = t.message.orEmpty()
        return msg.contains("PERMISSION_DENIED", ignoreCase = true) ||
            msg.contains("insufficient permissions", ignoreCase = true) ||
            msg.contains("unauthenticated", ignoreCase = true)
    }

    private fun esConflictoDeStockOTransaccion(t: Throwable, mensaje: String): Boolean {
        if (t is FirebaseFirestoreException) {
            if (t.code == FirebaseFirestoreException.Code.ABORTED) return true
            if (t.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                return mensaje.contains("stock", ignoreCase = true) ||
                    mensaje.contains("existencia", ignoreCase = true) ||
                    mensaje.contains("lote", ignoreCase = true) ||
                    mensaje.contains("concurrencia", ignoreCase = true) ||
                    mensaje.contains("modificado simultáneamente", ignoreCase = true)
            }
        }
        return mensaje.contains("stock insuficiente", ignoreCase = true) ||
            mensaje.contains("existencias insuficientes", ignoreCase = true) ||
            mensaje.contains("lote no disponible", ignoreCase = true) ||
            mensaje.contains("concurrencia", ignoreCase = true) ||
            mensaje.contains("modificado simultáneamente", ignoreCase = true)
    }

    private fun extraerCausaRaiz(t: Throwable): Throwable {
        var actual = t
        while (actual.cause != null && actual.cause !== actual) {
            actual = actual.cause!!
        }
        return actual
    }
}
