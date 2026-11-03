package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.ventas.compartido.logica.cantidadMerma
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta

/**
 * Detalle veraz de lo que no volvió al lote: viaja en el mensaje
 * de éxito de la Franja de Estado, no en un diálogo aparte.
 */
internal fun detalleMermaDev(dev: DevolucionVenta): String = buildString {
    val merma = dev.cantidadMerma()
    if (merma > 0) append(" $merma unidad(es) a merma: no volvieron al lote.")
    if (dev.productosSinRestitucion.isNotEmpty()) {
        append(" Sin restitución: ${dev.productosSinRestitucion.take(2).joinToString(", ")}.")
    }
}