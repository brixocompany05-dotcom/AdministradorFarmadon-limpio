package com.app.administradorfarmadon.ventas.devoluciones.cambio.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.ItemCambioNuevo
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucionParam
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.NetoCambio
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS

/**
 * CONSTRUCTOR DEL ACTO DE CAMBIO — capa lógica pura.
 * Arma los parámetros de la NC y de la boleta nueva desde el estado de pantalla.
 */
object ConstructorCambio {

    fun paramsDevolucion(
        venta: Venta,
        seleccionados: Map<String, Int>,
        condiciones: Map<String, String>
    ): List<ItemDevolucionParam> {
        return venta.items.mapNotNull { item ->
            val clave = "${item.productoId}_${item.presentacionId}"
            val cant = seleccionados[clave] ?: 0
            if (cant > 0) {
                ItemDevolucionParam(
                    productoId = item.productoId,
                    presentacionId = item.presentacionId,
                    cantidad = cant,
                    condicion = condiciones[clave].orEmpty()
                )
            } else null
        }
    }

    fun itemsVentaNuevos(items: List<ItemCambioNuevo>): List<ItemVenta> {
        return items.map { n ->
            ItemVenta(
                productoId = n.productoId,
                nombreProducto = n.nombreProducto,
                presentacionId = n.presentacionId,
                presentacionNombre = n.presentacionNombre,
                cantidad = n.cantidad,
                precioUnitario = n.precioUnitario,
                subtotal = n.subtotal,
                requiereReceta = n.requiereReceta,
                recetaVerificada = n.recetaVerificada,
                unidadesPorPresentacion = n.unidadesPorPresentacion.takeIf { it > 0.0 } ?: 1.0
            )
        }
    }

    fun pagosNuevos(metodo: InstanciaPago?, total: Double): List<PagoVenta> {
        if (metodo == null) return emptyList()
        val nombre = TIPOS_PAGO_FIJOS.firstOrNull { it.id == metodo.tipoId }?.nombre ?: metodo.tipoId
        return listOf(
            PagoVenta(
                tipoId = metodo.tipoId,
                instanciaId = metodo.id,
                nombreMetodo = nombre,
                monto = kotlin.math.round(total * 100.0) / 100.0,
                numeroOperacion = ""
            )
        )
    }

    /**
     * Única verdad del neto visible del cambio.
     */
    fun calcularNeto(
        montoDevuelto: Double,
        metodoDevuelto: String,
        montoNuevo: Double,
        metodoNuevo: String
    ): NetoCambio {
        fun red2(x: Double) = kotlin.math.round(x * 100.0) / 100.0
        val dev = red2(montoDevuelto)
        val nue = red2(montoNuevo)
        val mismoMetodo = metodoDevuelto.trim().isNotBlank() &&
            metodoDevuelto.trim().equals(metodoNuevo.trim(), ignoreCase = true)
        return NetoCambio(
            montoDevuelto = dev,
            metodoDevuelto = metodoDevuelto.trim(),
            montoNuevo = nue,
            metodoNuevo = metodoNuevo.trim(),
            esNetoUnico = mismoMetodo,
            netoMismoMetodo = if (mismoMetodo) red2(nue - dev) else 0.0
        )
    }
}
