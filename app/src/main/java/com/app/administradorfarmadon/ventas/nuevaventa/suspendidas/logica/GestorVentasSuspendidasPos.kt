package com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.logica

import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DisponibilidadStockPos
import com.app.administradorfarmadon.ventas.nuevaventa.cliente.logica.GestorClientesPos
import java.util.Locale

/**
 * Módulo especializado en la gestión de ventas pausadas/suspendidas,
 * resolución de conflictos de reanudación (vaciar y reemplazar vs fusionar)
 * y protección de canastas en curso en el Punto de Venta (POS).
 */
object GestorVentasSuspendidasPos {

    /**
     * Fusiona los productos del carrito actual con los ítems de una venta recuperada.
     */
    fun fusionarItemsVenta(
        carritoActual: List<ItemVenta>,
        itemsRecuperados: List<ItemVenta>
    ): List<ItemVenta> {
        val fusionado = carritoActual.toMutableList()
        for (nuevoItem in itemsRecuperados) {
            val indexExistente = fusionado.indexOfFirst {
                it.productoId == nuevoItem.productoId && it.presentacionId == nuevoItem.presentacionId
            }
            if (indexExistente >= 0) {
                val actual = fusionado[indexExistente]
                val nuevaCantidad = actual.cantidad + nuevoItem.cantidad
                val nuevoSubtotal = kotlin.math.round(actual.precioUnitario * nuevaCantidad * 100.0) / 100.0
                fusionado[indexExistente] = actual.copy(
                    cantidad = nuevaCantidad,
                    subtotal = nuevoSubtotal,
                    recetaVerificada = actual.recetaVerificada && nuevoItem.recetaVerificada
                )
            } else {
                fusionado.add(nuevoItem)
            }
        }
        return fusionado
    }

    /**
     * Resuelve qué cliente prevalece al fusionar ventas:
     * Un cliente con DNI o RUC real siempre prevalece sobre Consumidor Final o NINGUNO.
     */
    fun resolverClienteFusion(
        clienteActual: ClienteDeVenta,
        clienteRecuperado: ClienteDeVenta
    ): ClienteDeVenta {
        return if (!GestorClientesPos.esClienteGenerico(clienteActual)) {
            clienteActual
        } else if (GestorClientesPos.esClienteReal(clienteRecuperado)) {
            clienteRecuperado
        } else {
            clienteActual
        }
    }

    /**
     * Resuelve el descuento combinado respetando el subtotal y el tope permitido por la sede.
     */
    fun resolverDescuentoFusion(
        descuentoActual: Double,
        descuentoRecuperado: Double,
        subtotalCombinado: Double,
        posConfig: PosConfig
    ): Pair<Double, String?> {
        val sumaDeseada = kotlin.math.round((descuentoActual + descuentoRecuperado) * 100.0) / 100.0
        var descuentoFinal = sumaDeseada
        var avisoTope: String? = null

        val simTope = try {
            com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
        } catch (_: Exception) { "S/" }
        if (sumaDeseada > 0.0 && subtotalCombinado > 0.0) {
            val pct = (sumaDeseada / subtotalCombinado) * 100.0
            if (sumaDeseada >= subtotalCombinado || posConfig.excedeLimitesDescuento(pct, sumaDeseada)) {
                descuentoFinal = DisponibilidadStockPos.topeDescuentoPermitido(subtotalCombinado, posConfig)
                avisoTope = "El descuento sumado superaba el tope y se ajustó a $simTope ${
                    String.format(Locale.US, "%.2f", descuentoFinal)
                }."
            }
        } else if (sumaDeseada >= subtotalCombinado && subtotalCombinado > 0.0) {
            descuentoFinal = DisponibilidadStockPos.topeDescuentoPermitido(subtotalCombinado, posConfig)
            avisoTope = "El descuento sumado superaba el tope y se ajustó a $simTope ${
                String.format(Locale.US, "%.2f", descuentoFinal)
            }."
        }
        return descuentoFinal to avisoTope
    }
}
