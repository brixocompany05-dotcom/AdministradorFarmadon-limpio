package com.app.administradorfarmadon.configuracion.plan.logica

/**
 * REGLA PURA DE LA GUÍA DE RENOVACIÓN (R5, R18).
 *
 * Decide DOS cosas, sin tocar Firebase ni la pantalla:
 *   1. si la guía debe mostrarse en este momento;
 *   2. con qué identidad única se guarda el "ya la atendí" para ESTE ciclo.
 *
 * La identidad lleva la fecha de fin del ciclo: al renovar, esa fecha cambia, la identidad
 * cambia y la guía vuelve a aparecer como una notificación nueva. Así una misma persona no la
 * ve cada vez que entra, y el negocio la atiende una sola vez por mes.
 */
object GuiaRenovacionEstado {

    /** Identidad única y estable de la guía para el ciclo actual. */
    fun idAcuse(fechaFin: String, fechaFinMs: Long): String {
        val clave = if (fechaFinMs > 0L) {
            // Marca de tiempo real del corte: inmutable mientras el ciclo no cambie.
            fechaFinMs.toString()
        } else {
            fechaFin.trim()
        }
        return if (clave.isBlank()) "" else "GUIA_RENOVACION_$clave"
    }

    /**
     * @param estadoSuscripcion estado ya resuelto del ciclo.
     * @param hayPagoEnRevision true si el negocio ya reportó un comprobante y BRIXO lo revisa.
     * @param yaAtendidaEnCiclo true si alguien ya retiró la guía para este ciclo.
     */
    fun debeMostrarse(
        estadoSuscripcion: String,
        hayPagoEnRevision: Boolean,
        yaAtendidaEnCiclo: Boolean
    ): Boolean {
        // Solo durante la ventana de renovación (por vencer o ya vencida).
        val enVentana = estadoSuscripcion.equals("por_vencer", ignoreCase = true) ||
            estadoSuscripcion.equals("vencida", ignoreCase = true)
        if (!enVentana) return false
        // Si ya hay un pago en revisión, no se pide dos veces lo mismo.
        if (hayPagoEnRevision) return false
        // Una vez atendida en este ciclo, no vuelve (ni al entrar, ni al reintentar).
        if (yaAtendidaEnCiclo) return false
        return true
    }
}
