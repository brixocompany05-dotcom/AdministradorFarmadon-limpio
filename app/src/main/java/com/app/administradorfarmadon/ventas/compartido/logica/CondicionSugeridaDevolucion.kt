package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta

/**
 * ¿La venta consumió algún lote que hoy ya está vencido?
 *
 * Un producto vencido no puede volver al stock vendible: marcarlo como
 * "Apto" crearía stock que nunca se podrá vender y, peor, haría que la
 * rentabilidad devolviera un costo que en realidad es una merma. Por eso
 * la devolución se fuerza a Merma.
 *
 * @return Verdadero si al menos uno de los lotes consumidos está vencido.
 */
fun ItemVenta.tieneLoteVencido(): Boolean =
    lotesConsumidos.any { lote ->
        FechaVencimientoHelper.clasificarLote(lote.vencimiento) == EstadoVencimientoLote.VENCIDO
    }

/**
 * Condición que la app debe proponer al devolver esta línea.
 *
 * Si el lote está vencido, la única salida correcta es Merma. Si no, se
 * propone Apto y la persona puede cambiarla a Merma si el producto está
 * dañado o abierto.
 *
 * @return Condición inicial segura para la devolución.
 */
fun ItemVenta.condicionSugeridaDevolucion(): String =
    if (tieneLoteVencido()) CondicionDevolucion.DANADA else CondicionDevolucion.APTA
