package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Regla única de la salida de una muestra (R25).
 *
 * Una muestra no se vende: se entrega gratis y con registro. En Perú, la
 * muestra médica va rotulada "Muestra Médica Prohibida Su Venta" y no debe
 * entregarse al público como si fuera una venta; su salida natural es a un
 * profesional de salud, al uso interno del establecimiento o de vuelta al
 * proveedor. Esta clase gobierna ese destino y el valor de referencia.
 *
 * Vive en un solo lugar porque la usan la pantalla, el comando y el servidor:
 * así la caja no puede aceptar un destino que la pantalla no ofrece.
 */
object ReglasSalidaMuestra {

    /** La muestra se entrega a un médico o químico farmacéutico. */
    const val PROFESIONAL = "PROFESIONAL"

    /** La muestra se queda en el establecimiento para capacitación o exhibición. */
    const val USO_INTERNO = "USO_INTERNO"

    /** La muestra regresa al laboratorio o proveedor que la dejó. */
    const val DEVOLUCION_PROVEEDOR = "DEVOLUCION_PROVEEDOR"

    /** La muestra retenida se descarta: no es una venta ni una merma con costo. */
    const val DESCARTE = "DESCARTE"

    /**
     * Destino disponible para la entrega de una muestra.
     *
     * @param tipo Código estable que viaja a Firebase.
     * @param titulo Texto corto que ve la persona.
     * @param detalle Explicación de una línea.
     */
    data class Destino(
        val tipo: String,
        val titulo: String,
        val detalle: String
    )

    /** Destinos oficiales, en el orden en que se muestran. */
    val destinos: List<Destino> = listOf(
        Destino(PROFESIONAL, "Profesional de salud", "Médico o químico farmacéutico"),
        Destino(USO_INTERNO, "Uso interno", "Capacitación o exhibición"),
        Destino(DEVOLUCION_PROVEEDOR, "Devolución", "Regresa al laboratorio")
    )

    /**
     * Valida una entrega antes de tocar el stock.
     *
     * @param destino Código elegido en pantalla.
     * @param destinatario Nombre del profesional (solo obligatorio para [PROFESIONAL]).
     * @param cantidad Unidades que salen, en envases maestros.
     * @param disponible Existencia real del lote.
     * @return Result.success si la entrega es válida; failure con el motivo en palabras simples.
     */
    fun validar(
        destino: String,
        destinatario: String,
        cantidad: Double,
        disponible: Double
    ): Result<Unit> {
        val tipo = destino.trim().uppercase()
        if (tipo != DESCARTE && destinos.none { it.tipo == tipo }) {
            return Result.failure(IllegalArgumentException("Elige a dónde va la muestra."))
        }
        if (!cantidad.isFinite() || cantidad <= 0.0) {
            return Result.failure(IllegalArgumentException("La cantidad de la muestra debe ser mayor a 0."))
        }
        if (cantidad > disponible + 0.001) {
            return Result.failure(
                IllegalArgumentException("Este lote solo tiene $disponible disponibles para entregar.")
            )
        }
        if (tipo == PROFESIONAL && destinatario.trim().length < 3) {
            return Result.failure(
                IllegalArgumentException("Escribe el nombre del profesional que recibe la muestra.")
            )
        }
        return Result.success(Unit)
    }

    /**
     * Nombre visible de un destino para la auditoría.
     *
     * @param tipo Código guardado en el movimiento.
     * @return Título en palabras de persona, o el código si no se reconoce.
     */
    fun etiquetaDestino(tipo: String): String {
        val limpio = tipo.trim().uppercase()
        if (limpio == DESCARTE) return "Descarte"
        return destinos.firstOrNull { it.tipo == limpio }?.titulo ?: limpio
    }

    /**
     * Valor de referencia de la muestra entregada.
     *
     * Se calcula con el costo de compra del producto solo para control y
     * reportes: no se cobra, no toca el margen ni el costo promedio real.
     *
     * @param cantidad Envases maestros entregados.
     * @param precioCompra Costo de compra de la ficha del producto.
     * @return Monto referencial a 2 decimales.
     */
    fun valorReferencial(cantidad: Double, precioCompra: Double): Double =
        CostoRealLote.redondearMoneda(cantidad * precioCompra.coerceAtLeast(0.0))
}
