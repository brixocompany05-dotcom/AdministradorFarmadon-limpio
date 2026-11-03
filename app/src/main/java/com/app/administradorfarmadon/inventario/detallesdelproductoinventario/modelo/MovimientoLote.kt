package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo

/**
 * Tipo de impacto operativo o sanitario sobre el lote específico.
 */
enum class TipoImpactoLote {
    ENTRADA,              // Compras, canje entrada, sobrantes, inventario inicial, donaciones
    SALIDA,               // Ventas en mostrador, mermas, pérdidas, roturas, devoluciones a proveedor
    CUARENTENA_BLOQUEO,   // Retenido/bloqueado preventivo o sanitario
    CUARENTENA_LIBERACION,// Regresa a disponible para venta
    ANULACION,            // Reversión de compras, anulación de ingresos o cancelaciones
    INFORMATIVO           // Corrección de vencimiento, cambios de prioridad
}

/**
 * Contrato Padre Canónico de Movimiento en Historial de Lote (Regla R25 - SSOT).
 * Modela con exactitud cualquier evento que haya afectado las existencias,
 * estado o metadatos de un lote específico, garantizando cero huérfanos
 * y coherencia total entre módulos.
 */
data class MovimientoLote(
    val id: String,
    val productoId: String,
    val loteNumero: String,
    val loteId: String = "",
    val tipo: String,
    val tipoLegible: String,
    val impacto: TipoImpactoLote,
    val cantidadVariacion: Double, // Con signo: positivo suma existencias del lote, negativo resta
    val cantidadAbsoluta: Double,
    val stockResultante: Double? = null,
    val motivo: String = "",
    val referenciaDocumento: String = "",
    val responsableNombre: String = "",
    val fecha: String = "",
    val fechaMs: Long = 0L,
    val fechaRelativa: String = "",
    val costoUnitario: Double = 0.0,
    val costoTotal: Double = 0.0
)
