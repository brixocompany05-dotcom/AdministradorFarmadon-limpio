package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto

/**
 * Dueña única del valor contable del inventario por lotes.
 *
 * Multiplica las unidades físicas de CADA lote por su propio costo unitario.
 * No usa el último precio de compra para todo el stock: eso inflaba el valor
 * cuando convivían un lote inicial sin costo y una compra facturada a otro
 * costo, y hacía que la lista y la ficha del producto mostraran cifras distintas.
 */
object ValorInventarioHelper {

    /**
     * Suma el valor de los lotes activos, redondeado como dinero.
     *
     * @param lotes Lotes con cantidad física y costo unitario ya resueltos.
     * @return Valor contable total a dos decimales.
     */
    fun valorDeLotes(lotes: Collection<LoteProducto>): Double =
        CostoRealLote.redondearMoneda(
            lotes.sumOf { lote ->
                (lote.cantidad + lote.cantidadBloqueada) * CostoRealLote.costoUnitario(lote)
            }
        )

    /**
     * Valor contable de la mercadería que la caja puede vender.
     *
     * Usa la MISMA base que [com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible]:
     * excluye muestras, donaciones y lotes vencidos. Así el capital invertido
     * y su retorno hablan de las mismas unidades y no aparece una pérdida
     * inventada por sumar el costo de una muestra que nunca se vende.
     *
     * @param lotes Lotes con cantidad física y costo unitario ya resueltos.
     * @return Valor contable vendible a dos decimales.
     */
    fun valorDeLotesVendibles(lotes: Collection<LoteProducto>): Double =
        CostoRealLote.redondearMoneda(
            lotes.filter { lote ->
                !lote.noValorizado &&
                    !lote.retiroLoteActivo &&
                    FechaVencimientoHelper.clasificarLote(lote.vencimiento) !=
                    EstadoVencimientoLote.VENCIDO
            }.sumOf { lote ->
                lote.cantidad.coerceAtLeast(0.0) * CostoRealLote.costoUnitario(lote)
            }
        )

    /**
     * Variante para mapas de lotes indexados por número de lote.
     *
     * @param lotes Mapa número → lote.
     * @return Valor contable vendible a dos decimales.
     */
    fun valorDeLotesVendibles(lotes: Map<String, LoteProducto>): Double =
        valorDeLotesVendibles(lotes.values)

    /**
     * Variante para mapas de lotes indexados por número de lote.
     *
     * @param lotes Mapa número → lote.
     * @return Valor contable total a dos decimales.
     */
    fun valorDeLotes(lotes: Map<String, LoteProducto>): Double =
        valorDeLotes(lotes.values)
}
