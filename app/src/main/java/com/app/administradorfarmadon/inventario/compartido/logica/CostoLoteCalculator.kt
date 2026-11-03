@file:Suppress("DEPRECATION")

package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto

data class CostoLoteResultado(
    val costoUnitarioFinal: Double,
    val costoTotalFinal: Double
)

/**
 * Única fuente de verdad del costo real de un lote, usada IGUAL en pantalla y en el guardado.
 * Regla: costoUnitario si existe; si no, costoCompra / (disponible + cuarentena).
 * El monto siempre se redondea a 2 decimales con la misma función: lo que ves es lo que se guarda.
 */
object CostoRealLote {
    /**
     * Redondea dinero a 2 decimales delegando en la dueña única ([MonedaHelper]).
     *
     * Se conserva esta firma para no romper a sus lectores: el cálculo vive en
     * un solo lugar y aquí no se duplica (R25).
     *
     * @param valor Monto sin redondear.
     * @return Monto a 2 decimales, mitad hacia arriba.
     */
    fun redondearMoneda(valor: Double): Double = MonedaHelper.redondearMoneda(valor)

    fun costoUnitario(lote: Map<*, *>): Double {
        val cantidad = (lote["cantidad"] as? Number)?.toDouble() ?: 0.0
        val bloqueada = (lote["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
        val total = cantidad + bloqueada
        val costoUnitario = (lote["costoCompraUnitario"] as? Number)?.toDouble()
            ?: (lote["costoUnitario"] as? Number)?.toDouble()
            ?: (lote["costoUnitarioReal"] as? Number)?.toDouble()
            ?: (lote["costo"] as? Number)?.toDouble()
            ?: 0.0
        val costoCompra = (lote["costoUltimoIngreso"] as? Number)?.toDouble()
            ?: (lote["costoCompra"] as? Number)?.toDouble()
            ?: (lote["costoTotal"] as? Number)?.toDouble()
            ?: 0.0
        return when {
            costoUnitario > 0.0 -> redondearMoneda(costoUnitario)
            costoCompra > 0.0 && total > 0.0 -> redondearMoneda(costoCompra / total)
            else -> 0.0
        }
    }

    fun costoUnitario(lote: LoteProducto): Double {
        val total = lote.cantidad + lote.cantidadBloqueada
        return when {
            lote.costoCompraUnitario > 0.0 -> redondearMoneda(lote.costoCompraUnitario)
            lote.costoUltimoIngreso > 0.0 && total > 0.0 -> redondearMoneda(lote.costoUltimoIngreso / total)
            else -> 0.0
        }
    }

    fun monto(cantidad: Double, costoUnitario: Double): Double = redondearMoneda(cantidad * costoUnitario)

    /**
     * Calcula el costo unitario de referencia del producto basándose ÚNICAMENTE en lotes de mercancía comprada.
     * Si no hay mercancía comprada activa (por ejemplo solo muestras o lotes sin costo), devuelve 0.0 ("Sin costo de compra").
     */
    fun calcularCostoReferenciaProducto(lotes: Collection<LoteProducto>?): Double {
        if (lotes.isNullOrEmpty()) return 0.0
        val lotesComprados = lotes.filter { lote ->
            val totalLote = lote.cantidad + lote.cantidadBloqueada
            totalLote > 0.001 && !lote.noValorizado && costoUnitario(lote) > 0.0
        }
        if (lotesComprados.isEmpty()) return 0.0
        val totalCantidad = lotesComprados.sumOf { it.cantidad + it.cantidadBloqueada }
        val totalCosto = lotesComprados.sumOf { (it.cantidad + it.cantidadBloqueada) * costoUnitario(it) }
        return if (totalCantidad > 0.0) redondearMoneda(totalCosto / totalCantidad) else 0.0
    }

    /**
     * Calcula el costo unitario de referencia directamente del mapa raw de lotes de Firestore.
     */
    fun calcularCostoReferenciaProductoDeLotesRaw(lotesRaw: Map<*, *>?): Double {
        if (lotesRaw.isNullOrEmpty()) return 0.0
        var totalCantidad = 0.0
        var totalCosto = 0.0
        for ((_, v) in lotesRaw) {
            val lote = v as? Map<*, *> ?: continue
            val cantidad = (lote["cantidad"] as? Number)?.toDouble() ?: 0.0
            val bloqueada = (lote["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
            val total = cantidad + bloqueada
            if (total <= 0.001) continue
            val esNoValorizado = lote["noValorizado"] == true
            val costoUnit = costoUnitario(lote)
            if (!esNoValorizado && costoUnit > 0.0) {
                totalCantidad += total
                totalCosto += total * costoUnit
            }
        }
        return if (totalCantidad > 0.0) redondearMoneda(totalCosto / totalCantidad) else 0.0
    }

    /**
     * Costo base de referencia desde los datos ya extraídos de la ficha.
     *
     * Puro y sin Firestore (R5): quien llama extrae el mapa de lotes y el
     * precio de compra del documento; aquí solo vive la regla. Si hay mapa de
     * lotes, calcula exclusivamente de la mercancía comprada; si no hay lotes,
     * recurre al precio de compra.
     *
     * @param lotesRaw Mapa de lotes tal como está guardado, o null.
     * @param precioCompra Precio de compra de la ficha (respaldo sin lotes).
     * @return Costo de referencia, o 0.0 sin datos.
     */
    fun calcularCostoReferenciaProductoDeFicha(lotesRaw: Map<*, *>?, precioCompra: Double): Double {
        if (!lotesRaw.isNullOrEmpty()) {
            return calcularCostoReferenciaProductoDeLotesRaw(lotesRaw)
        }
        return precioCompra
    }
}

object CostoLoteCalculator {
    fun calcular(
        cantidadDisponibleAnterior: Double,
        cantidadBloqueadaAnterior: Double,
        costoUnitarioAnterior: Double,
        cantidadTotalNueva: Double,
        cantidadCompradaNueva: Double,
        costoTotalNuevo: Double,
        costoUnitarioNuevo: Double
    ): CostoLoteResultado {
        val totalCantidadAnterior = cantidadDisponibleAnterior + cantidadBloqueadaAnterior
        val costoTotalAnterior = totalCantidadAnterior * costoUnitarioAnterior
        val totalCantidadFinal = totalCantidadAnterior + cantidadTotalNueva
        val totalCostoFinal = costoTotalAnterior + costoTotalNuevo
        val costoUnitarioFinal = if (totalCantidadFinal > 0) totalCostoFinal / totalCantidadFinal else costoUnitarioNuevo
        return CostoLoteResultado(
            costoUnitarioFinal = CostoRealLote.redondearMoneda(costoUnitarioFinal),
            costoTotalFinal = CostoRealLote.redondearMoneda(totalCostoFinal)
        )
    }
}
