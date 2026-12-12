package com.app.administradorfarmadon.autenticacion.login.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.content.Context
import android.os.Build
import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.soporte.modelo.MensajeSoporte
import com.app.administradorfarmadon.soporte.modelo.SoporteAsignacion
import com.app.administradorfarmadon.soporte.modelo.SoporteEstado
import com.app.administradorfarmadon.soporte.modelo.SoporteTipoMensaje
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

/**
 * Estado vivo del chat pre-login de recuperación de contraseña con Soporte BRIXO.
 */
data class EstadoTicketRecuperacion(
    val ticketId: String = "",
    val existe: Boolean = false,
    val estado: String = SoporteEstado.OPEN,
    val agenteNombre: String = "",
    val usuarioEmail: String = "",
    val usuarioNombre: String = "",
    val cerrada: Boolean = false
)

/**
 * Repositorio exclusivo para el chat directo con BrixoPanel cuando un trabajador
 * olvidó su contraseña antes de iniciar sesión (R25).
 *
 * Usa la misma colección oficial `soporte_tickets` bajo el buzón aislado
 * `farmaciapp/app/farmacias/recuperacion_acceso`, con ID secreto UUID por tablet
 * para reanudar su conversación en tiempo real sin exponer otros tickets ni datos.
 */
class RecuperacionSoporteRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        const val FARMACIA_RECUPERACION_ID = "recuperacion_acceso"
        private const val TAG = "RecuperacionSoporteRepo"
        private const val PREFS_NAME = "farmadon_recuperacion_soporte"
        private const val KEY_TICKET_ID = "ticket_id_activo"
        private const val KEY_ULTIMO_EMAIL = "ultimo_email_recuperacion"
        private const val KEY_ULTIMO_NOMBRE = "ultimo_nombre_recuperacion"
    }

    /** Devuelve o crea el identificador secreto UUID de esta tablet para retomar su chat. */
    fun obtenerOCrearTicketId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existente = prefs.getString(KEY_TICKET_ID, null).orEmpty().trim()
        if (existente.length >= 24) return existente
        val nuevo = "rec_${UUID.randomUUID()}"
        prefs.edit().putString(KEY_TICKET_ID, nuevo).apply()
        return nuevo
    }

    /** Genera un nuevo ticket secreto si la persona quiere abrir otra consulta tras cerrar la anterior. */
    fun reiniciarTicketId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nuevo = "rec_${UUID.randomUUID()}"
        prefs.edit().putString(KEY_TICKET_ID, nuevo).apply()
        return nuevo
    }

    fun guardarContextoLocal(context: Context, email: String, nombre: String) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ULTIMO_EMAIL, email.trim())
            .putString(KEY_ULTIMO_NOMBRE, nombre.trim())
            .apply()
    }

    fun leerUltimoContextoLocal(context: Context): Pair<String, String> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_ULTIMO_EMAIL, "").orEmpty() to
            prefs.getString(KEY_ULTIMO_NOMBRE, "").orEmpty()
    }

    /** Observa el encabezado de la conversación de recuperación (estado y agente asignado). */
    fun observarTicket(ticketId: String): Flow<EstadoTicketRecuperacion> = callbackFlow {
        if (ticketId.length < 24) {
            trySend(EstadoTicketRecuperacion(ticketId = ticketId))
            awaitClose {}
            return@callbackFlow
        }
        val reg = FarmadonPaths.soporteTickets(db, FARMACIA_RECUPERACION_ID)
            .document(ticketId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Error escuchando ticket recuperación: ${err.message}")
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) {
                    trySend(EstadoTicketRecuperacion(ticketId = ticketId, existe = false))
                    return@addSnapshotListener
                }
                val estado = snap.getString("estado").orEmpty().ifBlank { SoporteEstado.OPEN }
                trySend(
                    EstadoTicketRecuperacion(
                        ticketId = ticketId,
                        existe = true,
                        estado = estado,
                        agenteNombre = snap.getString("responsableAgenteNombre").orEmpty(),
                        usuarioEmail = snap.getString("usuarioEmail").orEmpty(),
                        usuarioNombre = snap.getString("usuarioNombre").orEmpty(),
                        cerrada = SoporteEstado.esCerrado(estado)
                    )
                )
            }
        awaitClose { reg.remove() }
    }

    /** Observa los mensajes en vivo de la conversación de recuperación ordenada cronológicamente. */
    fun observarMensajes(ticketId: String): Flow<List<MensajeSoporte>> = callbackFlow {
        if (ticketId.length < 24) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val reg = FarmadonPaths.soporteMensajes(db, FARMACIA_RECUPERACION_ID, ticketId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    cerrarPorErrorEscucha(err)
                    return@addSnapshotListener
                }
                val lista = snap?.documents?.mapNotNull { doc ->
                    val texto = doc.getString("texto").orEmpty()
                    if (texto.isBlank()) return@mapNotNull null
                    MensajeSoporte(
                        id = doc.id,
                        clientMessageId = doc.getString("clientMessageId").orEmpty().ifBlank { doc.id },
                        conversationId = ticketId,
                        emisor = doc.getString("emisor").orEmpty().ifBlank { "FARMACIA" },
                        autorNombre = doc.getString("autorNombre").orEmpty(),
                        usuarioEmail = doc.getString("usuarioEmail").orEmpty(),
                        sucursalId = "",
                        sucursalNombre = "Login / Acceso",
                        clienteId = FARMACIA_RECUPERACION_ID,
                        texto = texto,
                        tipo = doc.getString("tipo").orEmpty().ifBlank { SoporteTipoMensaje.TEXT },
                        fechaMs = doc.getLong("fechaMs") ?: 0L,
                        secuenciaLocal = doc.getLong("secuenciaLocal") ?: 0L,
                        leido = doc.getBoolean("leido") ?: false,
                        estadoLectura = doc.getString("estadoLectura").orEmpty().ifBlank { "ENTREGADO" }
                    )
                }.orEmpty().sortedWith(compareBy<MensajeSoporte>({ it.fechaMs }, { it.secuenciaLocal }, { it.id }))
                trySend(lista)
            }
        awaitClose { reg.remove() }
    }

    /** Crea (si aún no existe) la solicitud de recuperación y envía el mensaje al agente de BrixoPanel. */
    suspend fun enviarMensaje(
        ticketId: String,
        email: String,
        nombreOpcional: String,
        texto: String
    ): Result<Unit> = runCatching {
        val emailLimpio = email.trim().lowercase(Locale.US)
        require(emailLimpio.length >= 3 && emailLimpio.contains("@")) {
            "Escribe tu correo de acceso para que soporte identifique tu cuenta."
        }
        val textoLimpio = texto.trim()
        require(textoLimpio.isNotBlank()) { "Escribe un mensaje para soporte." }
        require(textoLimpio.length <= 1500) { "El mensaje no puede superar 1500 caracteres." }

        val ahoraMs = HoraServidor.ahoraMs()
        val msgId = "msg_${ahoraMs}_${UUID.randomUUID().toString().take(6)}"
        val nombreVisible = nombreOpcional.trim().ifBlank { emailLimpio.substringBefore("@") }.take(120)
        val ticketRef = FarmadonPaths.soporteTickets(db, FARMACIA_RECUPERACION_ID).document(ticketId)
        val msgRef = FarmadonPaths.soporteMensajes(db, FARMACIA_RECUPERACION_ID, ticketId).document(msgId)

        db.runTransaction { tx ->
            val snap = tx.get(ticketRef)
            if (!snap.exists()) {
                val numTicket = String.format(Locale.US, "REC-%06d", (ahoraMs % 1_000_000).toInt())
                tx.set(
                    ticketRef,
                    mapOf(
                        "id" to ticketId,
                        "numeroTicket" to numTicket,
                        "asunto" to "Recuperación de contraseña · $emailLimpio",
                        "categoria" to "RECUPERACION_ACCESO",
                        "prioridad" to "ALTA",
                        "descripcion" to textoLimpio,
                        "estado" to SoporteEstado.OPEN,
                        "farmaciaId" to FARMACIA_RECUPERACION_ID,
                        "sucursalId" to "",
                        "sucursalNombre" to "Login / Sin sesión",
                        "usuarioId" to "",
                        "usuarioNombre" to nombreVisible,
                        "usuarioEmail" to emailLimpio,
                        "responsableAgenteId" to "",
                        "responsableAgenteNombre" to "",
                        "assignmentState" to SoporteAsignacion.UNASSIGNED,
                        "assignedAtMs" to 0L,
                        "primeraRespuestaMs" to 0L,
                        "clientConversationId" to ticketId,
                        "deviceInfo" to "${Build.MANUFACTURER} ${Build.MODEL}".take(100),
                        "osVersion" to "Android ${Build.VERSION.RELEASE}".take(40),
                        "ultimoMensaje" to textoLimpio.take(140),
                        "ultimoEmisor" to "FARMACIA",
                        "mensajesSinLeerFarmacia" to 0,
                        "mensajesSinLeerBrixo" to 1,
                        "cerradoMs" to 0L,
                        "cerradoPor" to "",
                        "resumenCierre" to "",
                        "fechaMs" to ahoraMs,
                        "actualizadoMs" to ahoraMs,
                        "creadoEl" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val estadoActual = snap.getString("estado").orEmpty()
                if (SoporteEstado.esCerrado(estadoActual)) {
                    throw IllegalStateException("Esta consulta fue cerrada. Toca 'Nueva consulta' para escribir de nuevo.")
                }
                tx.update(
                    ticketRef,
                    mapOf(
                        "ultimoMensaje" to textoLimpio.take(140),
                        "ultimoEmisor" to "FARMACIA",
                        "usuarioEmail" to emailLimpio,
                        "usuarioNombre" to nombreVisible,
                        "actualizadoMs" to ahoraMs,
                        "estado" to if (estadoActual == SoporteEstado.WAITING_CUSTOMER) SoporteEstado.OPEN else estadoActual,
                        "mensajesSinLeerBrixo" to FieldValue.increment(1L)
                    )
                )
            }
            tx.set(
                msgRef,
                mapOf(
                    "id" to msgId,
                    "clientMessageId" to msgId,
                    "conversationId" to ticketId,
                    "emisor" to "FARMACIA",
                    "autorNombre" to nombreVisible,
                    "usuarioEmail" to emailLimpio,
                    "sucursalId" to "",
                    "sucursalNombre" to "Login / Sin sesión",
                    "clienteId" to FARMACIA_RECUPERACION_ID,
                    "texto" to textoLimpio,
                    "tipo" to SoporteTipoMensaje.TEXT,
                    "fechaMs" to ahoraMs,
                    "leido" to false,
                    "estadoLectura" to "ENTREGADO",
                    "creadoEl" to FieldValue.serverTimestamp()
                )
            )
        }.await()
    }
}
