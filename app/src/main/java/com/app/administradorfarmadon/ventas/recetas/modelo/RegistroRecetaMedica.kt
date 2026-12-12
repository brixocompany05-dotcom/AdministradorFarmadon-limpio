package com.app.administradorfarmadon.ventas.recetas.modelo

/**
 * Representa un asiento oficial en el Libro de Control de Recetas Médicas (R25).
 *
 * Registrado obligatoriamente cuando se dispensa un medicamento bajo receta,
 * psicotrópico o estupefaciente sujeto a regulación sanitaria (DIGEMID).
 */
data class RegistroRecetaMedica(
    val id: String = "",
    val ventaId: String = "",
    val numeroVenta: String = "",
    val tipoComprobante: String = "",
    val fechaMs: Long = 0L,
    val diaClave: String = "",
    val productoId: String = "",
    val productoNombre: String = "",
    val presentacionNombre: String = "",
    val cantidad: Int = 1,
    val lotesTexto: String = "",
    val numeroReceta: String = "",
    val fechaReceta: String = "",
    val medicoNombre: String = "",
    val medicoColegiatura: String = "",
    val esRetenida: Boolean = false,
    val pacienteNombre: String = "",
    val pacienteDocumento: String = "",
    val observaciones: String = "",
    val cajeroId: String = "",
    val cajeroNombre: String = "",
    val cajaSesionId: String = ""
)

/** Filtros de custodia física en archivo */
enum class FiltroCustodiaReceta {
    TODAS,
    RETENIDAS,
    A_LA_VISTA
}
