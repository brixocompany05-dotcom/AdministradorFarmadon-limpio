package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Último costo real de compra de una presentación, congelado por proveedor.
 *
 * No es una deducción: sale de la factura que la persona capturó en recepción.
 * La clave en el producto es `proveedor|presentacionId` (o el nombre visible
 * cuando la ficha es antigua y no tiene id). Así una caja y un blíster del
 * mismo producto pueden tener precios distintos y cada proveedor conserva el suyo.
 *
 * @param costo Costo real de UNA unidad de esa presentación.
 * @param fechaMs Momento de la última recepción que lo confirmó.
 * @param fechaLegible Fecha humana de esa recepción.
 * @param proveedorNombre Nombre del proveedor que dio ese precio.
 */
data class CostoCompraPresentacion(
    val costo: Double = 0.0,
    val fechaMs: Long = 0L,
    val fechaLegible: String = "",
    val proveedorNombre: String = ""
)
