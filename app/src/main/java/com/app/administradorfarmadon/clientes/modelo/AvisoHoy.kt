package com.app.administradorfarmadon.clientes.modelo

/** Motivo del aviso diario de fidelización a un cliente en CRM. */
enum class TipoAvisoHoy {
    /** Tiene deuda de fiado ya vencida y todavía sin pagar. */
    FIADO_VENCIDO
}

/**
 * Una persona a la que vale la pena avisarle hoy para fidelización por WhatsApp,
 * derivada exclusivamente de hechos reales de la farmacia. Hoy el único motivo
 * automático es el fiado vencido: nada se infiere de hábitos de compra.
 */
data class AvisoHoy(
    val id: String = "",
    val tipo: TipoAvisoHoy = TipoAvisoHoy.FIADO_VENCIDO,
    val nombre: String = "",
    val documento: String = "",
    val telefono: String = "",
    val detalle: String = "",
    val dias: Int = 0,
    val mensajeWhatsApp: String = ""
)
