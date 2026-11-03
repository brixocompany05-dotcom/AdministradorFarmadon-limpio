package com.app.administradorfarmadon.configuracion.plan.logica

/**
 * TEXTOS PUROS DE LA GUÍA DE RENOVACIÓN (R5, R18, R22).
 *
 * Único lugar que decide QUÉ se le dice a la persona cuando su ciclo está por vencer o ya
 * venció. No toca Firebase ni Compose: recibe los datos ya calculados por la pantalla y
 * devuelve el texto. Así el mensaje se prueba sin emulador, no queda regado en la interfaz
 * y se mantiene en un lenguaje tranquilo que informa, no presiona.
 */
object GuiaRenovacionTextos {

    /** Lo que la persona lee: un título sereno y un detalle con la fecha y los días reales. */
    data class Contenido(val titulo: String, val detalle: String)

    /**
     * @param estadoSuscripcion estado ya resuelto del ciclo ("por_vencer", "vencida", ...).
     * @param fechaFin fecha legible de vencimiento, tal como la muestra el cronograma.
     * @param diasRestantes días reales que faltan para el corte (0 = vence hoy).
     */
    fun contenido(estadoSuscripcion: String, fechaFin: String, diasRestantes: Int): Contenido {
        val vencida = estadoSuscripcion.equals("vencida", ignoreCase = true)
        val fecha = fechaFin.ifBlank { "" }

        if (vencida) {
            return Contenido(
                titulo = "Tu ciclo ya venció",
                detalle = if (fecha.isNotBlank()) {
                    "Venció el $fecha. Renová con BRIXO para continuar operando sin interrupciones."
                } else {
                    "Renová con BRIXO para continuar operando sin interrupciones."
                }
            )
        }

        val diasTexto = when {
            diasRestantes <= 0 -> "vence hoy"
            diasRestantes == 1 -> "queda 1 día"
            else -> "quedan $diasRestantes días"
        }
        val detalle = buildString {
            if (fecha.isNotBlank()) append("Vence el $fecha · ")
            append(diasTexto).append('.')
            append(" Coordiná tu renovación con BRIXO para no cortar el servicio.")
        }
        return Contenido(titulo = "Tu ciclo está por vencer", detalle = detalle)
    }
}
