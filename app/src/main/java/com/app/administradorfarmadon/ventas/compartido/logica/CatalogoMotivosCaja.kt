package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja

/**
 * CATÁLOGO DE MOTIVOS DE CAJA (doctrina 2026-09-07) — capa lógica.
 *
 * El cajero elige de una lista, no inventa texto: así cada ingreso, egreso,
 * ajuste y devolución queda clasificado y trazable. "Otro…" existe para la
 * realidad, pero siempre con observación obligatoria que explique el caso.
 */
object CatalogoMotivosCaja {

    val MOTIVOS_INGRESO = listOf(
        "Sencillo y billetes para dar vuelto",
        "Cobro pendiente recibido",
        "Aporte de caja del encargado",
        "Devolución de un gasto",
        "Otro ingreso"
    )

    val MOTIVOS_EGRESO = listOf(
        "Pago a proveedor",
        "Servicios (luz, agua, internet)",
        "Movilidad y delivery",
        "Sueldos y adelantos",
        "Limpieza y suministros",
        "Devolución en efectivo al cliente",
        "Otro egreso"
    )

    val MOTIVOS_AJUSTE = listOf(
        "Faltante no documentado",
        "Sobrante no documentado",
        "Gasto olvidado",
        "Ingreso olvidado",
        "Error de conteo anterior",
        "Otro ajuste"
    )

    val MOTIVOS_DEVOLUCION = listOf(
        "Producto dañado o vencido",
        "Error en la compra",
        "Cliente desistió",
        "Precio mal cobrado",
        "Otra devolución"
    )

    val MOTIVOS_ANULACION = listOf(
        "Error en el cobro",
        "Cliente desistió",
        "Producto equivocado",
        "Duplicado por error",
        "Otra anulación"
    )

    fun motivosPara(tipoMovimiento: String): List<String> = when (tipoMovimiento) {
        MovimientoCaja.TIPO_INGRESO -> MOTIVOS_INGRESO
        MovimientoCaja.TIPO_RETIRO -> MOTIVOS_EGRESO
        MovimientoCaja.TIPO_AJUSTE_CIERRE -> MOTIVOS_AJUSTE
        else -> emptyList()
    }

    fun esMotivoValido(tipoMovimiento: String, motivo: String): Boolean =
        motivo.trim().isNotBlank() && motivosPara(tipoMovimiento).any { it == motivo.trim() }

    fun esMotivoDevolucionValido(motivo: String): Boolean =
        motivo.trim().isNotBlank() && MOTIVOS_DEVOLUCION.any { it == motivo.trim() }

    fun esMotivoAnulacionValido(motivo: String): Boolean =
        motivo.trim().isNotBlank() && MOTIVOS_ANULACION.any { it == motivo.trim() }
}
