package com.app.administradorfarmadon.inventario.kardexglobal.modelo

/**
 * Categoría de filtro para el Kardex global de una sucursal.
 */
enum class CategoriaKardex(val etiqueta: String) {
    TODOS("Todos"),
    ENTRADAS("Entradas"),
    SALIDAS("Salidas"),
    TRASLADOS("Traslados"),
    AJUSTES("Ajustes")
}

/**
 * Rango temporal de consulta del Kardex global (R34: acota lecturas en Firestore).
 */
enum class RangoFechaKardex(val etiqueta: String, val diasAtras: Int?) {
    HOY("Hoy", 0),
    SIETE_DIAS("7 días", 7),
    TREINTA_DIAS("30 días", 30),
    TODO("Todo", null)
}

/**
 * Asiento normalizado del Kardex global de una sede (solo lectura).
 */
data class MovimientoKardexGlobal(
    val id: String = "",
    val productoId: String = "",
    val productoNombre: String = "",
    val codigoProducto: String = "",
    val tipo: String = "",
    val categoria: CategoriaKardex = CategoriaKardex.AJUSTES,
    val etiquetaTipo: String = "",
    val cantidad: Double = 0.0,
    val esEgreso: Boolean = false,
    val empaque: String = "",
    val stockAnterior: Double? = null,
    val stockResultante: Double? = null,
    val loteNumero: String = "",
    val vencimiento: String = "",
    val referencia: String = "",
    val motivo: String = "",
    val usuarioNombre: String = "",
    val fechaMs: Long = 0L,
    val fechaTexto: String = ""
)
