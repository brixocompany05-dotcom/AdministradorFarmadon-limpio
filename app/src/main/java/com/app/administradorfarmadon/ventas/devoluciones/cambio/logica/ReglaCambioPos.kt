package com.app.administradorfarmadon.ventas.devoluciones.cambio.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.calcularStockMaximoPresentacion
import com.app.administradorfarmadon.inventario.compartido.modelo.stockFisicoTotalUnidades
import com.app.administradorfarmadon.inventario.compartido.modelo.validarDisponibilidadVenta

/**
 * Regla única y testeable para cambio de productos en POS (R3, R4, R6).
 * Evalúa si un producto + presentación se puede entregar en el cambio,
 * devolviendo disponibilidad, stock vendible real y el motivo exacto de bloqueo.
 */
object ReglaCambioPos {

    data class Evaluacion(
        val sePuedeAgregar: Boolean,
        val stockVendible: Int,
        val motivoInsignia: String?, // "DESACTIVADO" | "SIN PRECIO" | "SIN STOCK" | "SIN COSTO" | "VENCIDO"
        val mensajeHumano: String?
    )

    fun evaluar(
        producto: MoldeProductos,
        presentacion: PresentacionProducto,
        simboloMoneda: String = "S/"
    ): Evaluacion {
        val stockMaximo = producto.calcularStockMaximoPresentacion(presentacion.presentacionId)
        val estaActivo = producto.activo
        val tienePrecioValido = presentacion.precioventa > 0.0

        if (!estaActivo) {
            return Evaluacion(
                sePuedeAgregar = false,
                stockVendible = stockMaximo,
                motivoInsignia = "DESACTIVADO",
                mensajeHumano = "El producto '${producto.nombre}' fue desactivado en inventario y no se puede vender."
            )
        }

        if (!tienePrecioValido) {
            return Evaluacion(
                sePuedeAgregar = false,
                stockVendible = stockMaximo,
                motivoInsignia = "SIN PRECIO",
                mensajeHumano = "La presentación '${presentacion.nombre}' no tiene precio de venta en $simboloMoneda. Avisa al administrador."
            )
        }

        val validacion = producto.validarDisponibilidadVenta(presentacion)
        val motivoFallo = validacion.second

        if (!validacion.first || stockMaximo <= 0) {
            val stockFisicoTotal = producto.stockFisicoTotalUnidades
            val (insignia, mensaje) = when {
                motivoFallo != null && motivoFallo.contains("costo", ignoreCase = true) ->
                    "SIN COSTO" to motivoFallo
                motivoFallo != null && motivoFallo.contains("vencido", ignoreCase = true) ->
                    "VENCIDO" to motivoFallo
                stockMaximo <= 0 && stockFisicoTotal <= 0.0 ->
                    "SIN STOCK" to "El producto '${producto.nombre}' no cuenta con existencias en farmacia."
                else ->
                    "SIN STOCK" to (motivoFallo ?: "El producto '${producto.nombre}' no cuenta con stock disponible en lotes vigentes.")
            }
            return Evaluacion(
                sePuedeAgregar = false,
                stockVendible = stockMaximo,
                motivoInsignia = insignia,
                mensajeHumano = mensaje
            )
        }

        return Evaluacion(
            sePuedeAgregar = true,
            stockVendible = stockMaximo,
            motivoInsignia = null,
            mensajeHumano = null
        )
    }
}
