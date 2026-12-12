package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Padre único del mapa de presentación (R25).
 *
 * Toda presentación guardada en una ficha nace aquí, con las mismas 9 llaves:
 * crear, precios y edición hablan la misma forma. Si mañana cambia una llave,
 * cambia una sola vez y alcanza a todos los hijos.
 * Puro JVM, sin Android ni red: se prueba con tests unitarios.
 */
object PresentacionContrato {

    /** Llaves canónicas del mapa de presentación, en orden. */
    val LLAVES: List<String> = listOf(
        "presentacionId",
        "nombre",
        "empaque",
        "cantidad",
        "unidadMedida",
        "codigoBarras",
        "precioventa",
        "presentacionPadreId",
        "esSoloConteo"
    )

    /**
     * Arma el mapa canónico de una presentación.
     *
     * Los valores llegan ya limpios desde cada puerta (recorte, redondeo y
     * códigos únicos se deciden donde nace el dato); aquí solo se garantiza
     * la forma: mismas llaves, mismo orden, siempre.
     *
     * @param presentacionId Identidad única de la presentación.
     * @param nombre Nombre visible (ej: "Caja x 100").
     * @param empaque Envase de la presentación.
     * @param cantidad Contenido en unidades de estante.
     * @param unidadMedida Unidad del contenido.
     * @param codigoBarras Código único de la presentación.
     * @param precioventa Precio de venta.
     * @param presentacionPadreId Envase que la contiene; vacío para la raíz.
     * @param esSoloConteo Verdadero si solo sirve para contar el estante.
     * @return Mapa canónico listo para guardar.
     */
    @Suppress("LongParameterList")
    fun mapaPresentacion(
        presentacionId: String,
        nombre: String,
        empaque: String,
        cantidad: Double,
        unidadMedida: String,
        codigoBarras: String,
        precioventa: Double,
        presentacionPadreId: String = "",
        esSoloConteo: Boolean = false
    ): Map<String, Any> = mapOf(
        "presentacionId" to presentacionId,
        "nombre" to nombre,
        "empaque" to empaque,
        "cantidad" to cantidad,
        "unidadMedida" to unidadMedida,
        "codigoBarras" to codigoBarras,
        "precioventa" to precioventa,
        "presentacionPadreId" to presentacionPadreId,
        "esSoloConteo" to esSoloConteo
    )
}
