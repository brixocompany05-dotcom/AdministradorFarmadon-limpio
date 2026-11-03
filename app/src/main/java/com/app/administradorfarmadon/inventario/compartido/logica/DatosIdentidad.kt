package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Atributos completos que definen la identidad de un producto en el inventario.
 *
 * Utilizado por [IdentidadProductoHelper] y [SospechaIdentidad] para calcular
 * la clave de identidad, determinar gemelos, clasificar sospechas y
 * garantizar la unicidad de fichas sin duplicidad ni falsos bloqueos.
 */
data class DatosIdentidad(
    val nombre: String = "",
    val empaque: String = "",
    val contenido: String = "",
    val unidad: String = "",
    val medida: String = "",
    val laboratorio: String = "",
    val dosis: String = "",
    val dosisUnidad: String = "",
    val formaFarmaceutica: String = "",
    val tipoProducto: String = "",
    val condicionComercial: String = ""
)
