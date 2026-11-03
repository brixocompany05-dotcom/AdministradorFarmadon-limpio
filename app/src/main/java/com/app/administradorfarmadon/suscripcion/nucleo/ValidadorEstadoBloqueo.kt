package com.app.administradorfarmadon.suscripcion.nucleo

/**
 * Validador puro e independiente (Clean Architecture R5) para los estados visibles de bloqueo:
 * 1. PAUSADO: Exclusivamente pausa comercial programada con fecha desde y hasta válidas en el futuro.
 * 2. SUSPENDIDO: Pausa indefinida (incluyendo pausa sin fecha 'hasta', modalidad no programada o expirada) o suspensión administrativa.
 * 3. VENCIDO: Suscripción con periodo finalizado o contrato ausente.
 * 4. NO_VERIFICADO: contrato presente pero sin fecha de fin legible: no se puede
 *    confirmar la vigencia y jamás se toma como vigente por defecto (R21, F6).
 */
object ValidadorEstadoBloqueo {

    const val ESTADO_PAUSADO = "PAUSADO"
    const val ESTADO_SUSPENDIDO = "SUSPENDIDO"
    const val ESTADO_VENCIDO = "VENCIDO"
    const val ESTADO_NO_VERIFICADO = "NO_VERIFICADO"
    const val ESTADO_ACTIVO = "ACTIVO"

    /**
     * Estado del contrato de suscripción (F1: una sola verdad para el gate de vigencia).
     *
     * - Sin contrato: no hay nada vigente que respalde el acceso → VENCIDO.
     * - Etiqueta "vencida" escrita por la central: la central manda → VENCIDO.
     * - Fecha de fin ilegible o ausente: no se confirma vigencia → NO_VERIFICADO
     *   (nunca ACTIVO por defecto).
     * - Fecha legible: pasada → VENCIDO; vigente → ACTIVO.
     *
     * @param fechaFinObj   fecha de fin tal como viene del contrato (Timestamp, texto u otro).
     * @param etiquetaEstado estado escrito por la central en el contrato.
     * @param tieneDocumento si el contrato existe en la central.
     * @param ahoraMs        hora del servidor (un solo reloj, F2).
     * @return ACTIVO, VENCIDO o NO_VERIFICADO.
     */
    fun estadoDeContrato(
        fechaFinObj: Any?,
        etiquetaEstado: String,
        tieneDocumento: Boolean,
        ahoraMs: Long
    ): String {
        if (!tieneDocumento) return ESTADO_VENCIDO
        if (etiquetaEstado.trim().lowercase() == "vencida") return ESTADO_VENCIDO
        val finMs = CalculadorSuscripcion.parsearFecha(fechaFinObj)?.time ?: 0L
        if (finMs <= 0L) return ESTADO_NO_VERIFICADO
        return if (ahoraMs > finMs) ESTADO_VENCIDO else ESTADO_ACTIVO
    }

    /**
     * Determina si una pausa cumple con los requisitos estrictos de negocio para ser PAUSADO:
     * - Debe tener estado "pausado" o "pausada".
     * - Modalidad debe ser "PROGRAMADA" (case-insensitive, trimmed).
     * - Fecha desde debe estar presente y legible.
     * - Fecha hasta debe estar presente, legible y en el futuro estricto (> ahoraMs).
     */
    fun esPausaProgramadaValida(
        estado: String?,
        modalidadPausa: String?,
        pausadoDesdeTexto: String?,
        pausadoHastaTexto: String?,
        hastaMs: Long,
        ahoraMs: Long
    ): Boolean {
        val st = estado?.trim()?.lowercase().orEmpty()
        val esPausado = st == "pausado" || st == "pausada"
        if (!esPausado) return false

        val mod = modalidadPausa?.trim().orEmpty()
        val esProgramada = mod.equals("PROGRAMADA", ignoreCase = true)
        if (!esProgramada) return false

        val tieneDesde = !pausadoDesdeTexto.isNullOrBlank()
        val tieneHasta = !pausadoHastaTexto.isNullOrBlank()
        if (!tieneDesde || !tieneHasta) return false

        // Si la fecha hasta ya pasó o es igual a ahora, la pausa programada culminó
        return hastaMs > ahoraMs
    }

    /**
     * Resuelve el estado visual efectivo (PAUSADO, SUSPENDIDO, VENCIDO, NO_VERIFICADO).
     * Si un estado viene marcado como PAUSADO pero carece de modalidad programada o fechas completas,
     * o la pausa ya culminó (hastaMs <= ahoraMs o diasRestantesPausa <= 0), se degrada a SUSPENDIDO.
     */
    fun resolverEstadoVisual(
        estadoBloqueo: String?,
        modalidadPausa: String?,
        pausadoDesdeTexto: String?,
        pausadoHastaTexto: String?,
        diasRestantesPausa: Long = 0L,
        hastaMs: Long = 0L,
        ahoraMs: Long = 0L
    ): String {
        val st = estadoBloqueo?.trim()?.uppercase().orEmpty()
        val mod = modalidadPausa?.trim().orEmpty()
        val desde = pausadoDesdeTexto?.trim().orEmpty()
        val hasta = pausadoHastaTexto?.trim().orEmpty()

        if (st == ESTADO_PAUSADO) {
            val formatoValido = mod.equals("PROGRAMADA", ignoreCase = true) && desde.isNotBlank() && hasta.isNotBlank()
            if (!formatoValido) return ESTADO_SUSPENDIDO

            // Si se suministraron marcas de tiempo físicas, una sola verdad (hastaMs > ahoraMs).
            // Regla del dueño: al llegar o superar la fecha fin de una pausa programada,
            // la pausa se elimina automáticamente y corre normal (ACTIVO) sin intervención de Brixo.
            if (hastaMs > 0L && ahoraMs > 0L) {
                return if (hastaMs > ahoraMs) ESTADO_PAUSADO else ESTADO_ACTIVO
            }

            if (diasRestantesPausa > 0L) {
                return ESTADO_PAUSADO
            }

            // Plazo programado culminado -> reactivación automática
            return ESTADO_ACTIVO
        }

        if (st == ESTADO_SUSPENDIDO) {
            return ESTADO_SUSPENDIDO
        }

        if (st == ESTADO_NO_VERIFICADO) {
            return ESTADO_NO_VERIFICADO
        }

        return ESTADO_VENCIDO
    }

    /**
     * Resuelve el texto informativo honesto para suscripción vencida (R3, R11).
     * Nunca inventa una fecha ni deja huecos como "Vencido el ".
     */
    fun resolverMensajeVencimiento(fechaVencimientoTexto: String?): String {
        val fecha = fechaVencimientoTexto?.trim().orEmpty()
        return if (fecha.isNotBlank()) {
            "Tu periodo contratado finalizó el $fecha. Renueva tu mensualidad con BRIXO para continuar operando en Farmadon."
        } else {
            "Tu periodo contratado no se encuentra vigente. Renueva tu mensualidad con BRIXO para continuar operando en Farmadon."
        }
    }
}
