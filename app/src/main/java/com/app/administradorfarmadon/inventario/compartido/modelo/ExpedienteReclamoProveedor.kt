package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Expediente Oficial de Reclamo y Devolución a Proveedor.
 * Registra la evidencia legal de mercadería retirada por el chofer y su resolución
 * comercial (Nota de Crédito, Saldo a Favor, Canje Físico o Rechazo en Disputa).
 */
data class ExpedienteReclamoProveedor(
    val id: String = "",
    val clienteId: String = "",
    val productoId: String = "",
    val productoNombre: String = "",
    val empaque: String = "Caja",
    val loteNumero: String = "",
    val cantidadDevuelta: Double = 0.0,
    val costoUnitario: Double = 0.0,
    val montoTotal: Double = 0.0,
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val facturaOrigen: String = "",
    /** Condición de pago de la factura original: CONTADO o CREDITO. */
    val condicionPago: String = "",
    /** Vencimiento de la factura cuando es al crédito. */
    val vencimientoPago: String = "",
    val guiaRetiro: String = "",           // N° de Guía de Devolución / Acta firmada por el chofer
    val notaCredito: String = "",          // N° de Nota de Crédito oficial (cuando el proveedor la emita)
    val motivo: String = "",               // Motivo: "Frascos rotos", "Vencimiento corto", etc.
    val modalidadCompensacion: String = "NOTA_CREDITO_DINERO", // "NOTA_CREDITO_DINERO" | "CANJE_FISICO"
    val estado: String = "EN_REVISION_DROGUERIA", // "EN_REVISION_DROGUERIA" | "APROBADO_NOTA_CREDITO" | "CANJE_COMPLETADO" | "RECHAZADO_DISPUTA"
    val usuarioRegistroEmail: String = "",
    val fechaRegistroStr: String = "",
    val fechaResolucionStr: String = "",
    val observacionesResolucion: String = ""
)

/**
 * Mercadería de reemplazo elegida para cerrar un canje.
 *
 * [cantidad] y [costoUnitario] están en la presentación elegida (1 blíster,
 * S/ 2.00). La capa de datos los convierte al empaque físico del inventario
 * antes de registrar la entrada, para que el stock y el costo queden en la
 * unidad correcta (R13, R25).
 */
data class ReemplazoSeleccionado(
    val producto: MoldeProductos,
    val presentacion: String,
    val cantidad: Double,
    val loteNumero: String,
    val vencimiento: String,
    val costoUnitario: Double
)
