package com.app.administradorfarmadon.configuracion.plan.logica

import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * REGLA PURA DEL HISTORIAL DE PAGOS (R5, R9, R18).
 *
 * Define UN solo hecho por escritura, con UN solo nombre por dato y el ticket como hilo que
 * une todos los hechos del mismo pago. Así dos actores distintos (la farmacia que reporta,
 * BRIXO que aprueba o rechaza) escriben hechos separados que NO se pisan ni se duplican, y el
 * cliente ve su camino completo: reportado, aprobado o rechazado.
 *
 * No toca Firebase ni Compose: arma el mapa de campos que se va a guardar y deriva el día del
 * mes que cubre el pago. 100% JVM, testeable.
 */
object HistorialPagoRegistro {

    /** Quién escribe el hecho. Frontera clara: cada hecho tiene un solo dueño. */
    object Actor {
        const val FARMACIA = "FARMACIA"
        const val BRIXO = "BRIXO"
    }

    /** Estado del pago dentro del historial. */
    object EstadoPago {
        const val REPORTADO = "REPORTADO"
        const val APROBADO = "APROBADO"
        const val RECHAZADO = "RECHAZADO"
        const val SUBSANADA = "SUBSANADA"
    }

    /**
     * Día del mes que cubre el pago, en formato estable YYYY-MM. Es la clave con la que se
     * identifica "el mes" de ese pago sin depender de la zona del dispositivo.
     */
    fun mesCubierto(fechaMs: Long): String {
        if (fechaMs <= 0L) return ""
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = ZonaComercial.horaria() }
        return sdf.format(Date(fechaMs))
    }

    /**
     * Arma el mapa de campos del hecho a guardar en la auditoría de la suscripción.
     *
     * Un solo nombre por dato: ticket, mesCubierto, monto, estado, actor, banco y
     * numeroOperacion. Nada de buscar el mismo valor por cuatro nombres distintos.
     *
     * @param ticket identidad única del intento de pago; es el id del documento en la auditoría.
     * @param mesCubierto día del mes que cubre el pago (YYYY-MM).
     * @param monto monto reportado del pago.
     * @param estado uno de [EstadoPago].
     * @param actor uno de [Actor].
     * @param detalle texto legible del hecho para la persona.
     * @param banco banco o canal del pago (vacío si no aplica).
     * @param numeroOperacion número de operación bancaria (vacío si no aplica).
     * @param motivo motivo cuando BRIXO rechaza u observa; vacío en los demás casos.
     */
    fun armarHecho(
        ticket: String,
        mesCubierto: String,
        monto: Double,
        estado: String,
        actor: String,
        detalle: String,
        banco: String = "",
        numeroOperacion: String = "",
        motivo: String = ""
    ): Map<String, Any?> = mapOf(
        "ticket" to ticket,
        "mesCubierto" to mesCubierto,
        "monto" to monto,
        "estado" to estado,
        "actor" to actor,
        "detalle" to detalle,
        "banco" to banco,
        "numeroOperacion" to numeroOperacion,
        "motivo" to motivo,
        "fecha" to com.google.firebase.firestore.FieldValue.serverTimestamp()
    )
}
