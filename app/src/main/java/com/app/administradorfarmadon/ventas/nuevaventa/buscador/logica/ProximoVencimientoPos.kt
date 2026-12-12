package com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica

import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.OrdenLotesFefo
import com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Resumen puro JVM del próximo lote vendible (FEFO) cuando se encuentra
 * dentro de la ventana de pronto vencimiento.
 */
data class InfoProximoVencimientoPos(
    val vencimientoVisible: String,
    val diasRestantes: Int
) {
    /** Etiqueta corta y serena para buscador y equivalentes. */
    fun etiquetaCorta(): String = if (diasRestantes == 0) {
        "Vence hoy"
    } else {
        "Vence $vencimientoVisible"
    }
}

/**
 * Fuente única para detectar en el mostrador cuándo el primer lote vendible (FEFO)
 * de un producto está próximo a vencer y conviene priorizar su salida.
 *
 * Reutiliza [VendibilidadLote.esVendible] y [OrdenLotesFefo.ordenar] para coincidir
 * exactamente con el lote que descontará el carrito al vender.
 */
object ProximoVencimientoPos {

    fun resolver(producto: MoldeProductos): InfoProximoVencimientoPos? {
        if (producto.lotes.isEmpty()) return null
        val diasVentana = producto.diasAlertaVencimiento
            .takeIf { it > 0 }
            ?: AlertaVencimiento.DIAS_AVISO_DEFECTO

        val lotesVendibles = OrdenLotesFefo.ordenar(
            producto.lotes.values.filter { lote ->
                VendibilidadLote.esVendible(
                    lote = lote,
                    precioCompraReferencia = producto.precioCompra,
                    diasAlerta = diasVentana
                )
            }
        )
        val primerLote = lotesVendibles.firstOrNull() ?: return null
        val diasRestantes = FechaVencimientoHelper.diasHastaVencer(primerLote.vencimiento)
            ?: return null
        if (diasRestantes !in 0..diasVentana) return null

        val vencimientoVisible = FechaVencimientoHelper.normalizar(primerLote.vencimiento)
            ?: primerLote.vencimiento.trim()
        if (vencimientoVisible.isBlank()) return null

        return InfoProximoVencimientoPos(
            vencimientoVisible = vencimientoVisible,
            diasRestantes = diasRestantes
        )
    }
}
