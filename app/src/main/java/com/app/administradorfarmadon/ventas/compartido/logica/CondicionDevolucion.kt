package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta

/**
 * CONDICIÓN FÍSICA DE LO DEVUELTO (decisión del dueño 2026-09-07) — capa lógica.
 *
 * Lo abierto, dañado o vencido JAMÁS vuelve al lote vendible — va a merma
 * con rastro (NC + lote + condición). Solo lo apto (cerrado, sellado,
 * vigente) se puede revender. El dinero se devuelve idéntico en todos lados.
 */
object CondicionDevolucion {
    const val APTA = "APTA"
    const val ABIERTA = "ABIERTA"
    const val DANADA = "DANADA"
    const val VENCIDA = "VENCIDA"

    fun etiquetas(): Map<String, String> = mapOf(
        APTA to "Apto (sellado)",
        ABIERTA to "Abierto/usado",
        DANADA to "Dañado",
        VENCIDA to "Vencido"
    )

    fun esValida(condicion: String): Boolean =
        condicion == APTA || condicion == ABIERTA || condicion == DANADA || condicion == VENCIDA

    fun esAptaParaReventa(condicion: String): Boolean = condicion == APTA
}

/** Unidades físicas que fueron a merma (no aptas para reventa). */
fun DevolucionVenta.cantidadMerma(): Int =
    items.filter { !CondicionDevolucion.esAptaParaReventa(it.condicion) }.sumOf { it.cantidad }
