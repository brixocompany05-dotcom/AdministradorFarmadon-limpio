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
}
