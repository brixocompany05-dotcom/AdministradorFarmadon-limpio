package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta

/**
 * Fusiona las actualizaciones de devolución sobre el mapa original de items en Firestore (R1/R3/C1).
 * Preserva todos los campos existentes (incluyendo campos desconocidos/futuros y unidadesPorPresentacion)
 * y solo actualiza cantidadDevuelta de las líneas afectadas.
 */
object FusionItemsVenta {

    private fun redondear2(valor: Double): Double = kotlin.math.round(valor * 100.0) / 100.0

    @Suppress("UNCHECKED_CAST")
    fun actualizarCantidadDevuelta(
        rawItems: List<*>?,
        itemsActualizados: List<ItemVenta>
    ): List<Map<String, Any>> {
        val listaRaw = rawItems?.filterIsInstance<Map<String, Any>>() ?: emptyList()
        val mapaRaw = listaRaw.associateBy { item ->
            val pid = item["productoId"]?.toString().orEmpty()
            val presId = item["presentacionId"]?.toString().orEmpty()
            "${pid}_${presId}"
        }

        return itemsActualizados.map { item ->
            val clave = "${item.productoId}_${item.presentacionId}"
            val original = mapaRaw[clave]
            if (original != null) {
                // Copia el mapa original y actualiza únicamente la cantidadDevuelta
                // (entero por diseño: 2 blíster, 1 caja…; sin redondeo de decimales).
                val copia = original.toMutableMap()
                copia["cantidadDevuelta"] = item.cantidadDevuelta
                copia
            } else {
                // Proyección limpia para ítems no encontrados o si rawItems era nulo
                mapOf(
                    "productoId" to item.productoId,
                    "nombreProducto" to item.nombreProducto,
                    "empaque" to item.empaque,
                    "presentacionId" to item.presentacionId,
                    "presentacionNombre" to item.presentacionNombre,
                    "cantidad" to item.cantidad,
                    "precioUnitario" to redondear2(item.precioUnitario),
                    "subtotal" to redondear2(item.subtotal),
                    "requiereReceta" to item.requiereReceta,
                    "recetaVerificada" to item.recetaVerificada,
                    "cantidadDevuelta" to item.cantidadDevuelta,
                    "costoTotalReal" to redondear2(item.costoTotalReal),
                    "unidadesPorPresentacion" to (if (item.unidadesPorPresentacion > 0.0) item.unidadesPorPresentacion else 1.0),
                    "lotesConsumidos" to item.lotesConsumidos.map { lc ->
                        mapOf(
                            "loteId" to lc.loteId,
                            "loteNumero" to lc.loteNumero,
                            "vencimiento" to lc.vencimiento,
                            "cantidadFisica" to lc.cantidadFisica,
                            "costoUnitarioReal" to redondear2(lc.costoUnitarioReal)
                        )
                    }
                )
            }
        }
    }
}
