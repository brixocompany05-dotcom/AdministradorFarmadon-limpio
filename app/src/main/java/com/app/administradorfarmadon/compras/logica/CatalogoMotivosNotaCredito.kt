package com.app.administradorfarmadon.compras.logica

/**
 * CATÁLOGO DE MOTIVOS DE NOTA DE CRÉDITO (capa lógica).
 * Los únicos motivos que la farmacia maneja con sus proveedores: el diálogo
 * los ofrece como selector y jamás deja escribir texto libre (así la bitácora
 * y los reportes hablan siempre el mismo idioma).
 */
object CatalogoMotivosNotaCredito {

    val MOTIVOS = listOf(
        "Mercadería incompleta (faltó cantidad)",
        "Producto dañado o vencido",
        "Producto equivocado (no es lo pedido)",
        "Devolución total al proveedor",
        "Descuento comercial acordado",
        "Diferencia de precio facturado",
        "Flete o cargo no acordado"
    )

    /** Motivo válido: existe en el catálogo (nada de texto libre). */
    fun esValido(motivo: String?): Boolean =
        !motivo.isNullOrBlank() && MOTIVOS.any { it.equals(motivo.trim(), ignoreCase = true) }

    /**
     * Motivos donde la mercadería SÍ sale físicamente del almacén (dañada, equivocada o
     * devuelta completa). La nota de crédito ajusta el dinero; la salida del inventario
     * se registra aparte desde el lote. Sirve para avisarlo en el diálogo (R3, R13).
     */
    private val MOTIVOS_CON_SALIDA_FISICA = setOf(
        "Producto dañado o vencido",
        "Producto equivocado (no es lo pedido)",
        "Devolución total al proveedor"
    )

    /** Indica si el motivo elegido implica sacar mercadería del almacén. */
    fun exigeSalidaFisica(motivo: String?): Boolean =
        !motivo.isNullOrBlank() && MOTIVOS_CON_SALIDA_FISICA.any { it.equals(motivo.trim(), ignoreCase = true) }
}
