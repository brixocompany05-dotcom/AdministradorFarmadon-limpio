package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper

/**
 * Consolidación de ítems de factura de compra por producto + lote + vencimiento.
 * Dos entregas del mismo producto con el mismo lote y vencimiento se consolidan sumando
 * cantidades y costos; si el lote o vencimiento es distinto, permanecen como filas separadas.
 */
object FacturaItemConsolidador {

    fun consolidarItemsFactura(
        itemsPrevios: List<Map<String, Any>>,
        itemsNuevos: List<Map<String, Any>>
    ): List<Map<String, Any>> {
        val resultado = itemsPrevios.map { it.toMutableMap() }.toMutableList()

        fun claveItemFactura(m: Map<String, Any>): String {
            val pId = (m["productoId"] as? String).orEmpty().trim()
            val lote = ((m["loteNumero"] as? String) ?: (m["lote"] as? String))
                .orEmpty().trim().uppercase()
            val vtoRaw = ((m["vencimiento"] as? String) ?: (m["fechaVencimiento"] as? String))
                .orEmpty().trim()
            val vtoNorm = if (vtoRaw.isBlank()) "" else (FechaVencimientoHelper.normalizar(vtoRaw)
                ?: throw IllegalArgumentException("La fecha de vencimiento \"$vtoRaw\" del lote $lote no es válida.\nUsa el formato mes/año, por ejemplo 05/2028."))
            // La presentación forma parte de la identidad: una caja y un blíster
            // del mismo lote no son la misma línea ni se pueden sumar a ciegas.
            val empaqueRaw = ((m["empaque"] as? String) ?: (m["presentacion"] as? String)).orEmpty()
            val empaque = CalculoFinancieroFactura.nombrePresentacionVisible(empaqueRaw)
                .trim().uppercase()
            return "$pId|$lote|$vtoNorm|$empaque"
        }

        for (nuevo in itemsNuevos) {
            val claveNueva = claveItemFactura(nuevo)
            val idxExistente = resultado.indexOfFirst { claveItemFactura(it) == claveNueva }
            if (idxExistente >= 0) {
                val existente = resultado[idxExistente]
                val cantTotPrev = (existente["cantidadTotal"] as? Number)?.toDouble() ?: 0.0
                val cantTotNueva = (nuevo["cantidadTotal"] as? Number)?.toDouble() ?: 0.0
                val cantTotFinal = cantTotPrev + cantTotNueva

                val cantCompPrev = (existente["cantidadComprada"] as? Number)?.toDouble() ?: 0.0
                val cantCompNueva = (nuevo["cantidadComprada"] as? Number)?.toDouble() ?: 0.0
                val cantCompFinal = cantCompPrev + cantCompNueva

                val bonifPrev = (existente["bonificacionGratis"] as? Number)?.toDouble() ?: 0.0
                val bonifNueva = (nuevo["bonificacionGratis"] as? Number)?.toDouble() ?: 0.0
                val bonifFinal = bonifPrev + bonifNueva

                val costoTotPrev = (existente["costoTotal"] as? Number)?.toDouble() ?: 0.0
                val costoTotNuevo = (nuevo["costoTotal"] as? Number)?.toDouble() ?: 0.0
                val costoTotFinal = CalculoFinancieroFactura.redondear2(costoTotPrev + costoTotNuevo)

                val costoUnitFinal = if (cantTotFinal > 0) Math.round((costoTotFinal / cantTotFinal) * 10000.0) / 10000.0 else ((existente["costoUnitario"] as? Number)?.toDouble() ?: 0.0)

                existente["cantidadTotal"] = cantTotFinal
                existente["cantidadComprada"] = cantCompFinal
                existente["bonificacionGratis"] = bonifFinal
                existente["costoTotal"] = costoTotFinal
                existente["costoUnitario"] = costoUnitFinal
            } else {
                resultado.add(nuevo.toMutableMap())
            }
        }
        return resultado
    }
}
