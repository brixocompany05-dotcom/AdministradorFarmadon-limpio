package com.app.administradorfarmadon.ventas.nuevaventa.sincronizacion.logica

import com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DisponibilidadStockPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.Locale

/**
 * Resultado de sincronizar los moldes frescos de inventario con el carrito activo.
 */
data class ResultadoSincronizacion(
    val estado: NuevaVentaUiState,
    val huboCambios: Boolean,
    val aviso: String?
)

/**
 * Sincronizador de inventario vivo para el POS (R8 / Verdad Vigente).
 * Mantiene los precios, existencias y lotes FEFO sincronizados en tiempo real sin congelar la pantalla.
 */
object SincronizadorInventarioPos {

    /**
     * Aplica la lista de productos frescos de Firestore sobre el estado actual del POS.
     */
    fun aplicarProductosFrescos(
        state: NuevaVentaUiState,
        productosFrescos: List<MoldeProductos>,
        productosEnCarrito: MutableMap<String, MoldeProductos>
    ): ResultadoSincronizacion {
        if (productosFrescos.isEmpty()) {
            return ResultadoSincronizacion(state, false, null)
        }

        val mapaFrescos = productosFrescos.associateBy { it.indice }
        mapaFrescos.forEach { (id, molde) -> productosEnCarrito[id] = molde }

        val nuevosResultados = state.resultadosBusqueda.map { prod -> mapaFrescos[prod.indice] ?: prod }
        var huboCambioEnCarrito = false
        var avisoProducto: String? = null
        val nuevoCarrito = mutableListOf<ItemVenta>()

        state.carrito.forEach { item ->
            val prodFresco = mapaFrescos[item.productoId]
            val clave = "${item.productoId}_${item.presentacionId}"
            val previoBloqueado = state.mapaDisponibilidad[clave] is DisponibilidadItemCarrito.ProductoAgotado
            if (prodFresco == null) {
                // Ausencia en el vivo por chunks parciales no confirma borrado:
                // la confirmación vive en VigilanteFrescuraPos con lectura completa.
                nuevoCarrito.add(item)
            } else if (!prodFresco.activo) {
                nuevoCarrito.add(item.copy(nombreProducto = prodFresco.nombre))
                if (avisoProducto == null && !previoBloqueado) {
                    avisoProducto = "'${prodFresco.nombre}' fue desactivado en inventario."
                }
            } else {
                val presFresca = prodFresco.presentaciones.firstOrNull { it.presentacionId == item.presentacionId }
                val maxDisponible = if (presFresca == null) 0 else DisponibilidadStockPos.calcularStockMaximoPresentacion(
                    producto = prodFresco,
                    presentacionId = item.presentacionId
                )
                val cantidadAjustada = if (maxDisponible > 0) item.cantidad.coerceAtMost(maxDisponible) else item.cantidad
                val nuevoPrecio = presFresca?.precioventa ?: item.precioUnitario
                val nuevoNombrePres = presFresca?.nombre ?: item.presentacionNombre
                val nuevoEmpaque = presFresca?.empaque ?: item.empaque
                val nuevoSubtotal = kotlin.math.round(nuevoPrecio * cantidadAjustada * 100.0) / 100.0

                if (nuevoPrecio != item.precioUnitario ||
                    cantidadAjustada != item.cantidad ||
                    nuevoNombrePres != item.presentacionNombre ||
                    nuevoEmpaque != item.empaque ||
                    nuevoSubtotal != item.subtotal ||
                    prodFresco.nombre != item.nombreProducto
                ) {
                    huboCambioEnCarrito = true
                    if (nuevoPrecio != item.precioUnitario && avisoProducto == null) {
                        val simPrecio = try {
                            com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
                        } catch (_: Exception) { "S/" }
                        avisoProducto = "El precio de '${prodFresco.nombre} (${nuevoNombrePres})' se actualizó a $simPrecio ${String.format(Locale.US, "%.2f", nuevoPrecio)}."
                    } else if (cantidadAjustada != item.cantidad && avisoProducto == null) {
                        avisoProducto = "Stock ajustado a $cantidadAjustada unidades para '${prodFresco.nombre} (${nuevoNombrePres})'."
                    }
                }

                val loteSugerido: String
                val loteVencimientoSugerido: String
                if (presFresca != null) {
                    val fefoSim = UnidadVentaHelper.calcularDescuentoFEFO(prodFresco, presFresca)
                    val primerLote = fefoSim.getOrNull()?.firstOrNull()
                    loteSugerido = primerLote?.loteNumero ?: item.loteSugerido
                    val loteObj = prodFresco.lotes.values.firstOrNull { it.loteId == primerLote?.loteId || it.numero == primerLote?.loteNumero }
                    loteVencimientoSugerido = loteObj?.vencimiento ?: item.loteVencimientoSugerido
                } else {
                    loteSugerido = item.loteSugerido
                    loteVencimientoSugerido = item.loteVencimientoSugerido
                }

                nuevoCarrito.add(
                    item.copy(
                        nombreProducto = prodFresco.nombre,
                        empaque = nuevoEmpaque,
                        presentacionNombre = nuevoNombrePres,
                        precioUnitario = nuevoPrecio,
                        cantidad = cantidadAjustada,
                        subtotal = nuevoSubtotal,
                        requiereReceta = prodFresco.requiereReceta,
                        loteSugerido = loteSugerido,
                        loteVencimientoSugerido = loteVencimientoSugerido,
                        ubicacionAnaquel = prodFresco.ubicacion.ifBlank { item.ubicacionAnaquel }
                    )
                )
            }
        }

        val nuevoMapaDisponibilidad = DisponibilidadStockPos.calcularMapaDisponibilidad(
            carrito = nuevoCarrito,
            mapaProductos = productosEnCarrito,
            productosBuscador = nuevosResultados
        )

        if (avisoProducto == null) {
            val primerAgotado = nuevoCarrito.firstOrNull {
                val d = nuevoMapaDisponibilidad["${it.productoId}_${it.presentacionId}"]
                d is DisponibilidadItemCarrito.PresentacionAgotada || d is DisponibilidadItemCarrito.ProductoAgotado
            }
            if (primerAgotado != null) {
                val d = nuevoMapaDisponibilidad["${primerAgotado.productoId}_${primerAgotado.presentacionId}"]
                avisoProducto = if (d is DisponibilidadItemCarrito.PresentacionAgotada) {
                    "La presentación '${primerAgotado.presentacionNombre}' de '${primerAgotado.nombreProducto}' se agotó."
                } else {
                    "El producto '${primerAgotado.nombreProducto}' no tiene stock disponible."
                }
            }
        }

        val nuevoSubtotal = kotlin.math.round(nuevoCarrito.sumOf { it.precioUnitario * it.cantidad } * 100.0) / 100.0
        val nuevoTotal = kotlin.math.round((nuevoSubtotal - state.descuento).coerceAtLeast(0.0) * 100.0) / 100.0
        val lineasAjustadas = if (huboCambioEnCarrito && state.lineasPago.size == 1) {
            listOf(state.lineasPago.first().copy(monto = nuevoTotal))
        } else {
            state.lineasPago
        }

        val sinCambiosEnResultados = nuevosResultados == state.resultadosBusqueda
        val sinCambiosEnCarrito = nuevoCarrito == state.carrito
        if (sinCambiosEnResultados && sinCambiosEnCarrito && !huboCambioEnCarrito && nuevoMapaDisponibilidad == state.mapaDisponibilidad && avisoProducto == null) {
            return ResultadoSincronizacion(state, false, null)
        }

        val mapaPresFrescas = productosFrescos.filter { it.presentaciones.isNotEmpty() }.associate { it.indice to it.presentaciones }
        val nuevoMapaPres = state.presentacionesPorProducto + mapaPresFrescas

        val nuevoEstado = state.copy(
            resultadosBusqueda = nuevosResultados,
            carrito = nuevoCarrito,
            mapaDisponibilidad = nuevoMapaDisponibilidad,
            presentacionesPorProducto = nuevoMapaPres,
            lineasPago = lineasAjustadas,
            error = state.error
        )

        return ResultadoSincronizacion(nuevoEstado, true, avisoProducto)
    }
}
