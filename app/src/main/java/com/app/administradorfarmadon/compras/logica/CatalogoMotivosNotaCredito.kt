package com.app.administradorfarmadon.compras.logica

/**
 * CATÁLOGO DE MOTIVOS DE NOTA DE CRÉDITO (capa lógica).
 * Los únicos motivos que la farmacia maneja con sus proveedores: el diálogo
 * los ofrece como selector y jamás deja escribir texto libre (así la bitácora
 * y los reportes hablan siempre el mismo idioma).
 */
object CatalogoMotivosNotaCredito {

    /** Motivo que acredita el saldo completo de la factura, no una parte. */
    const val DEVOLUCION_TOTAL = "Devolución total al proveedor"

    val MOTIVOS = listOf(
        "Mercadería incompleta (faltó cantidad)",
        "Producto dañado o vencido",
        "Producto equivocado (no es lo pedido)",
        DEVOLUCION_TOTAL,
        "Descuento comercial acordado",
        "Diferencia de precio facturado",
        "Flete o cargo no acordado"
    )

    /** Motivo válido: existe en el catálogo (nada de texto libre). */
    fun esValido(motivo: String?): Boolean =
        !motivo.isNullOrBlank() && MOTIVOS.any { it.equals(motivo.trim(), ignoreCase = true) }

    /**
     * Motivos que representan unidades físicas y exigen elegir producto,
     * lote y cantidad. Sin esa trazabilidad la nota no se puede auditar.
     */
    private val MOTIVOS_POR_PRODUCTO = setOf(
        "Mercadería incompleta (faltó cantidad)",
        "Producto dañado o vencido",
        "Producto equivocado (no es lo pedido)"
    )

    /**
     * Motivos que solo ajustan dinero: descuento, diferencia de precio o flete.
     * No llevan cantidad porque no representan mercadería devuelta.
     */
    private val MOTIVOS_SOLO_MONTO = setOf(
        "Descuento comercial acordado",
        "Diferencia de precio facturado",
        "Flete o cargo no acordado"
    )

    /** ¿El motivo exige producto, lote y cantidad? */
    fun exigeProducto(motivo: String?): Boolean =
        !motivo.isNullOrBlank() && MOTIVOS_POR_PRODUCTO.any { it.equals(motivo.trim(), ignoreCase = true) }

    /** ¿El motivo es solo dinero, sin unidades físicas? */
    fun soloMonto(motivo: String?): Boolean =
        !motivo.isNullOrBlank() && MOTIVOS_SOLO_MONTO.any { it.equals(motivo.trim(), ignoreCase = true) }

    /** ¿El motivo acredita toda la factura? */
    fun exigeFacturaCompleta(motivo: String?): Boolean =
        !motivo.isNullOrBlank() && DEVOLUCION_TOTAL.equals(motivo.trim(), ignoreCase = true)

    /**
     * Motivos válidos para el modo activo del diálogo.
     *
     * @param porProducto Verdadero para el modo por producto/cantidad.
     * @return Lista filtrada en el orden del catálogo.
     */
    fun motivosParaModo(porProducto: Boolean): List<String> =
        MOTIVOS.filter { if (porProducto) exigeProducto(it) else !exigeProducto(it) }

    /**
     * Opción visual de un motivo: texto fiscal + título corto + explicación
     * humana. El diálogo la dibuja como tarjeta, sin desplegables incómodos.
     *
     * @param motivo Texto canónico que viaja al servidor.
     * @param titulo Etiqueta corta para la tarjeta.
     * @param detalle Explicación de una línea.
     */
    data class OpcionMotivo(
        val motivo: String,
        val titulo: String,
        val detalle: String
    )

    /**
     * Opciones visibles para el modo activo, con nombres de mostrador.
     *
     * @param porProducto Verdadero para el modo por producto/cantidad.
     * @return Tarjetas en el orden del catálogo.
     */
    fun opcionesParaModo(porProducto: Boolean): List<OpcionMotivo> =
        motivosParaModo(porProducto).map { motivo ->
            when {
                motivo.equals("Mercadería incompleta (faltó cantidad)", ignoreCase = true) ->
                    OpcionMotivo(motivo, "Faltó cantidad", "Mercadería incompleta")
                motivo.equals("Producto dañado o vencido", ignoreCase = true) ->
                    OpcionMotivo(motivo, "Dañado o vencido", "Producto en mal estado")
                motivo.equals("Producto equivocado (no es lo pedido)", ignoreCase = true) ->
                    OpcionMotivo(motivo, "Producto equivocado", "No es lo que se pidió")
                exigeFacturaCompleta(motivo) ->
                    OpcionMotivo(motivo, "Devolución total", "Se devuelve todo el comprobante")
                motivo.equals("Descuento comercial acordado", ignoreCase = true) ->
                    OpcionMotivo(motivo, "Descuento comercial", "Acuerdo con el proveedor")
                motivo.equals("Diferencia de precio facturado", ignoreCase = true) ->
                    OpcionMotivo(motivo, "Diferencia de precio", "Cobro distinto al pactado")
                motivo.equals("Flete o cargo no acordado", ignoreCase = true) ->
                    OpcionMotivo(motivo, "Flete o cargo", "Cargo no acordado")
                else -> OpcionMotivo(motivo, motivo, "")
            }
        }

    /**
     * Motivos donde la mercadería SÍ sale físicamente del almacén (dañada, equivocada o
     * devuelta completa). La nota de crédito ajusta el dinero; la salida del inventario
     * se registra aparte desde el lote. Sirve para avisarlo en el diálogo (R3, R13).
     */
    private val MOTIVOS_CON_SALIDA_FISICA = setOf(
        "Producto dañado o vencido",
        "Producto equivocado (no es lo pedido)",
        DEVOLUCION_TOTAL
    )

    /** Indica si el motivo elegido implica sacar mercadería del almacén. */
    fun exigeSalidaFisica(motivo: String?): Boolean =
        !motivo.isNullOrBlank() && MOTIVOS_CON_SALIDA_FISICA.any { it.equals(motivo.trim(), ignoreCase = true) }

    /**
     * Texto humano del motivo para mostrar en pantalla.
     *
     * Los documentos viejos guardan el texto del catálogo; esta tabla los
     * traduce a una frase que se entiende sin contexto contable, sin migrar
     * ningún dato.
     *
     * @param motivo Motivo guardado en la nota de crédito.
     * @return Frase clara para la persona.
     */
    fun etiquetaHumana(motivo: String): String {
        val limpio = motivo.trim()
        return when {
            limpio.equals("Mercadería incompleta (faltó cantidad)", ignoreCase = true) ->
                "Llegó incompleto: faltaron unidades"
            limpio.equals("Producto dañado o vencido", ignoreCase = true) ->
                "Llegó dañado o vencido"
            limpio.equals("Producto equivocado (no es lo pedido)", ignoreCase = true) ->
                "Llegó un producto equivocado"
            limpio.equals("Devolución total al proveedor", ignoreCase = true) ->
                "Se devolvió todo al proveedor"
            limpio.equals("Descuento comercial acordado", ignoreCase = true) ->
                "Descuento acordado con el proveedor"
            limpio.equals("Diferencia de precio facturado", ignoreCase = true) ->
                "El precio facturado no coincide"
            limpio.equals("Flete o cargo no acordado", ignoreCase = true) ->
                "Cobraron un flete no acordado"
            limpio.isBlank() -> "Ajuste por nota de crédito"
            else -> limpio
        }
    }
}
