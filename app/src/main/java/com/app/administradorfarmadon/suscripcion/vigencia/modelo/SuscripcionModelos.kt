package com.app.administradorfarmadon.suscripcion.vigencia.modelo

/**
 * Representa el contrato de suscripción de la farmacia en tiempo real (R8, R5).
 */
data class SuscripcionContrato(
    val planPermiteMultiSede: Boolean = false,
    val fechaFinObj: Any? = null,
    val etiquetaEstado: String = "",
    val features: Set<String> = emptySet(),
    val tieneDocumento: Boolean = false
)

/**
 * Representa el estado comercial administrativo de la farmacia (pausa / suspensión) (R8, R5).
 */
data class EstadoComercialFarmacia(
    val estado: String = "activo",
    val motivoBloqueo: String = "",
    val modalidadPausa: String = "",
    val pausadoDesdeObj: Any? = null,
    val pausadoHastaObj: Any? = null
)
