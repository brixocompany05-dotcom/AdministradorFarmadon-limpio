package com.app.administradorfarmadon.facturacion.configuracion.datos

/**
 * Modelo inmutable del Emisor Fiscal de la Farmacia.
 * Representa al contribuyente fiscal único (un solo RUC por farmacia).
 */
data class EmisorFiscal(
    val ruc: String = "",
    val razonSocial: String = "",
    val direccionFiscal: String = "",
    val personaId: String = "",
    val personaToken: String = "",
    val modo: String = MODO_DESARROLLO,
    val verificadoOk: Boolean = false,
    val ultimoError: String = "",
    val actualizadoPor: String = "",
    val actualizadoEl: Any? = null
) {
    companion object {
        const val MODO_DESARROLLO = "DESARROLLO"
        const val MODO_PRODUCCION = "PRODUCCION"
    }

    /**
     * Regla 3: Estado derivado, nunca declarado ni manipulable manualmente.
     * Completa = RUC de 11 dígitos numéricos + datos comerciales + credenciales APISUNAT + ping real verificado.
     */
    val estaCompleta: Boolean
        get() = ruc.trim().length == 11 &&
                ruc.trim().all { it.isDigit() } &&
                razonSocial.isNotBlank() &&
                direccionFiscal.isNotBlank() &&
                personaId.isNotBlank() &&
                personaToken.isNotBlank() &&
                verificadoOk

    /**
     * Lista de campos faltantes para retroalimentación honesta en UI.
     */
    fun camposFaltantes(): List<String> {
        val faltantes = mutableListOf<String>()
        if (ruc.trim().length != 11 || !ruc.trim().all { it.isDigit() }) faltantes.add("RUC (11 dígitos)")
        if (razonSocial.isBlank()) faltantes.add("Razón Social")
        if (direccionFiscal.isBlank()) faltantes.add("Dirección Fiscal")
        if (personaId.isBlank()) faltantes.add("Persona ID (APISUNAT)")
        if (personaToken.isBlank()) faltantes.add("Token (APISUNAT)")
        if (!verificadoOk) faltantes.add("Verificación de conexión con APISUNAT")
        return faltantes
    }
}

/**
 * Un campo que cambió en el emisor (auditoría). El token jamás se guarda
 * completo aquí: solo máscara (**** + últimos 4).
 */
data class DetalleCambioEmisor(
    val campo: String = "",
    val antes: String = "",
    val despues: String = ""
)

/**
 * Acta append-only de un guardado del emisor: qué cambió, quién, cuándo.
 * Vive en facturacion_config/emisor/historial/{autoId}.
 */
data class ActaCambioEmisor(
    val id: String = "",
    val fechaMs: Long = 0L,
    val fechaLegible: String = "",
    val usuarioEmail: String = "",
    val usuarioNombre: String = "",
    val sedeId: String = "principal",
    val resultado: String = "", // VERIFICADO | FALLO_VERIFICACION
    val verificadoOk: Boolean = false,
    val ultimoError: String = "",
    val cambios: List<DetalleCambioEmisor> = emptyList()
)
