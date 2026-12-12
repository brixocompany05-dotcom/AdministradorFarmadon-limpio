package com.app.administradorfarmadon.inventario.traslados.logica

import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.OrdenLotesFefo
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.traslados.modelo.ItemTraslado
import java.util.Locale

/**
 * Reglas puras JVM para traslados de mercadería entre sucursales (R3, R25).
 *
 * Centraliza filtrado de catálogo transferible, exclusión de lotes retirados,
 * reconstrucción de lotes al corregir un envío y formato tabular de cantidades.
 */
object TrasladosReglas {

    private const val CANTIDAD_MINIMA_STOCK = 0.0001
    private const val LIMITE_INICIAL_CATALOGO = 18
    private const val LIMITE_BUSQUEDA_CATALOGO = 24

    /** Devuelve verdadero si el producto tiene al menos un lote con stock no retirado. */
    fun tieneStockTransferible(producto: PharmProduct): Boolean =
        producto.lotes.any { it.cantidad > CANTIDAD_MINIMA_STOCK && !it.retiroLoteActivo } ||
            (producto.lotes.isEmpty() && (producto.stock > 0 || producto.stockFisico > CANTIDAD_MINIMA_STOCK))

    /**
     * Filtra los productos disponibles en la sede origen según búsqueda por nombre o código.
     */
    fun productosTransferibles(
        productos: List<PharmProduct>,
        busqueda: String
    ): List<PharmProduct> {
        val q = busqueda.trim()
        val conStock = productos.filter(::tieneStockTransferible)
        if (q.isBlank()) return conStock.take(LIMITE_INICIAL_CATALOGO)
        return conStock.filter { prod ->
            prod.name.contains(q, ignoreCase = true) ||
                prod.code.contains(q, ignoreCase = true) ||
                prod.secondaryCodes.any { it.contains(q, ignoreCase = true) }
        }.take(LIMITE_BUSQUEDA_CATALOGO)
    }

    /**
     * Lotes disponibles en orden FEFO excluyendo los lotes con retiro sanitario activo.
     */
    fun lotesTransferibles(producto: PharmProduct): List<LoteDisponibleTraslado> =
        OrdenLotesFefo.ordenar(producto.lotes.filter { it.cantidad > CANTIDAD_MINIMA_STOCK })
            .filter { !it.retiroLoteActivo }
            .map { lote ->
                LoteDisponibleTraslado(
                    numero = lote.numero.ifBlank { "SIN_LOTE" },
                    vencimiento = lote.vencimiento,
                    disponible = lote.cantidad,
                    costoUnitario = CostoRealLote.costoUnitario(lote)
                )
            }

    /**
     * Suma el stock disponible en lotes transferibles para mostrarlo en el catálogo.
     */
    fun stockTransferibleVisible(producto: PharmProduct): Double =
        if (producto.lotes.isNotEmpty()) {
            producto.lotes
                .filter { it.cantidad > CANTIDAD_MINIMA_STOCK && !it.retiroLoteActivo }
                .sumOf { it.cantidad }
        } else {
            producto.stockFisico.coerceAtLeast(producto.stock.toDouble())
        }

    /**
     * Reconstruye la lista de lotes de un producto cuando se anula un envío para
     * corregirlo, sumando las unidades devueltas y excluyendo lotes retirados.
     */
    fun lotesParaCorreccion(
        lotesProducto: List<LoteProducto>,
        itemsProducto: List<ItemTraslado>,
        devueltosPorLote: Map<String, Double>
    ): List<LoteDisponibleTraslado> {
        val base = OrdenLotesFefo.ordenar(lotesProducto)
            .filter { !it.retiroLoteActivo }
            .map { lote ->
                val clave = lote.numero.ifBlank { "SIN_LOTE" }
                val extra = devueltosPorLote[clave.trim().uppercase()] ?: 0.0
                LoteDisponibleTraslado(
                    numero = clave,
                    vencimiento = lote.vencimiento,
                    disponible = lote.cantidad + extra,
                    costoUnitario = CostoRealLote.costoUnitario(lote)
                )
            }
            .toMutableList()

        itemsProducto.forEach { item ->
            val numItem = item.loteNumero.ifBlank { "SIN_LOTE" }
            if (base.none { it.numero.equals(numItem, ignoreCase = true) }) {
                base.add(
                    LoteDisponibleTraslado(
                        numero = numItem,
                        vencimiento = item.fechaVencimiento,
                        disponible = devueltosPorLote[numItem.trim().uppercase()] ?: item.cantidad,
                        costoUnitario = item.costoUnitario
                    )
                )
            }
        }
        return base
    }

    /** Formatea cantidades físicas evitando decimales innecesarios. */
    fun formatearCantidad(valor: Double): String {
        val redondeado = kotlin.math.round(valor * 100.0) / 100.0
        return if (redondeado % 1.0 == 0.0) {
            redondeado.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", redondeado).trimEnd('0').trimEnd('.')
        }
    }
}
