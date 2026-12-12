package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo

data class MovimientoInventario(
    val id: String = "",
    val productoId: String = "",
    val tipo: String = "",
    val cantidad: Double = 0.0,
    val cantidadTotal: Double = 0.0,
    val stockAnterior: Double = 0.0,
    val stockResultante: Double = 0.0,
    val referencia: String = "",
    val loteNumero: String = "",
    val fecha: String = "",
    val fechaMs: Long = 0L,
    val usuarioNombre: String = "",
    val unidadVisual: String = "",
    val presentacionId: String = "",
    val presentacionNombre: String = "",
    val costoTotal: Double = 0.0,
    val fechaEmisionFactura: String = "",
    val diferenciaConciliacion: Double = 0.0,
    val pagoTipo: String = "",
    val pagoDetalle: String = "",
    val referenciaId: String = "",
    val referenciaNumero: String = "",
    // Vínculo directo de una devolución con la venta que la originó.
    val ventaId: String = "",
    val ventaNumero: String = "",
    /**
     * Condición física REAL de lo devuelto, ya legible (p. ej. "Dañado").
     *
     * Vacío cuando el movimiento no es una devolución o cuando la condición
     * no se registró: la pantalla nunca la inventa.
     */
    val condicion: String = "",
    /** Motivo tal como quedó escrito en el movimiento (auditoría, sin reinterpretar). */
    val motivo: String = "",
    /**
     * true cuando una corrección posterior dejó sin efecto este movimiento
     * (por ejemplo, una merma anulada porque el producto estaba apto).
     */
    val anulada: Boolean = false,
    /** true si una devolución fue corregida después a producto apto. */
    val corregida: Boolean = false,
    /** Destino de una entrega de muestra (PROFESIONAL, USO_INTERNO, DEVOLUCION_PROVEEDOR). */
    val destino: String = "",
    /** Valor de referencia de una muestra entregada: solo control, no se cobra. */
    val valorReferencialTotal: Double = 0.0
)
