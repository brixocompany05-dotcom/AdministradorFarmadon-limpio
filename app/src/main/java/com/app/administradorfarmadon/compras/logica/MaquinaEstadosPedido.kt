package com.app.administradorfarmadon.compras.logica

/**
 * Estados formales y canónicos de una orden de compra hacia un proveedor.
 */
enum class EstadoPedidoCompra(val id: String, val etiqueta: String) {
    BORRADOR("BORRADOR", "Borrador"),
    ENVIADO("ENVIADO", "En camino"),
    ENTREGA_PARCIAL("ENTREGA_PARCIAL", "Entrega Parcial"),
    RECIBIDO("RECIBIDO", "Recibido Conforme"),
    COMPLETADA_AJUSTE("COMPLETADA_AJUSTE", "Cerrado con Ajuste"),
    CANCELADO("CANCELADO", "Cancelado"),
    DESCONOCIDO("DESCONOCIDO", "ESTADO NO RECONOCIDO — REVISAR");

    companion object {
        fun desdeString(valor: String): EstadoPedidoCompra {
            val limpio = valor.trim()
            return entries.firstOrNull { it.id.equals(limpio, ignoreCase = true) } ?: DESCONOCIDO
        }
    }
}

/**
 * MÁQUINA DE ESTADOS FORMAL · CICLO DE VIDA DE PEDIDOS DE COMPRA
 *
 * Flujo canónico:
 * BORRADOR
 *    ↓
 * ENVIADO ──────────────┬──────────────┐
 *    ↓                  │              │
 * ENTREGA_PARCIAL ──────┤              │
 *    ↓                  ↓              ↓
 * RECIBIDO      COMPLETADA_AJUSTE   CANCELADO
 * (COMPLETADA_AJUSTE también se alcanza directo desde ENVIADO cuando el
 * descarte por producto entierra todo lo pendiente antes de la primera entrega)
 *    ↓                  ↓              ↓
 * └─────────────────────┴──────────────┘
 *                       ↓
 *                   HISTORIAL (Estados Terminales Inmutables)
 *
 * Reglas:
 * 1. Los estados terminales (RECIBIDO, COMPLETADA_AJUSTE, CANCELADO) son inmutables.
 * 2. Ninguna orden terminal puede volver a recibir, cancelar ni transicionar.
 * 3. Las acciones de UI se derivan exclusivamente del estado real vigente.
 * 4. Estado DESCONOCIDO es de solo lectura y revisión; no admite recibir, sumar ni cancelar.
 */
object MaquinaEstadosPedido {

    fun desdeString(valor: String?): EstadoPedidoCompra =
        if (valor == null) EstadoPedidoCompra.DESCONOCIDO else EstadoPedidoCompra.desdeString(valor)

    /**
     * Valida si una transición de estado de [actual] hacia [nuevo] es legal.
     */
    fun puedeTransicionar(actual: String, nuevo: String): Boolean {
        val origen = EstadoPedidoCompra.desdeString(actual)
        val destino = EstadoPedidoCompra.desdeString(nuevo)

        if (origen == EstadoPedidoCompra.DESCONOCIDO || destino == EstadoPedidoCompra.DESCONOCIDO) {
            return false
        }

        if (origen == destino) {
            // Entrega parcial puede recibir otra entrega parcial consecutiva
            return origen == EstadoPedidoCompra.ENTREGA_PARCIAL
        }

        return when (origen) {
            EstadoPedidoCompra.BORRADOR -> destino in listOf(
                EstadoPedidoCompra.ENVIADO,
                EstadoPedidoCompra.CANCELADO
            )
            EstadoPedidoCompra.ENVIADO -> destino in listOf(
                EstadoPedidoCompra.ENTREGA_PARCIAL,
                EstadoPedidoCompra.RECIBIDO,
                EstadoPedidoCompra.COMPLETADA_AJUSTE,
                EstadoPedidoCompra.CANCELADO
            )
            EstadoPedidoCompra.ENTREGA_PARCIAL -> destino in listOf(
                // Volver a ENVIADO es legal: si se devuelve TODO lo recibido, el pedido
                // queda otra vez en camino esperando la mercadería completa.
                EstadoPedidoCompra.ENVIADO,
                EstadoPedidoCompra.ENTREGA_PARCIAL,
                EstadoPedidoCompra.RECIBIDO,
                EstadoPedidoCompra.COMPLETADA_AJUSTE
            )
            // Estados terminales: inmutables. Toda transición posterior está prohibida.
            EstadoPedidoCompra.RECIBIDO -> false
            EstadoPedidoCompra.COMPLETADA_AJUSTE -> false
            EstadoPedidoCompra.CANCELADO -> false
            EstadoPedidoCompra.DESCONOCIDO -> false
        }
    }

    /**
     * Determina si la orden puede recibir mercadería física.
     * Solo órdenes en camino (ENVIADO o ENTREGA_PARCIAL) pueden recibir.
     * Estado desconocido no permite recibir mercadería.
     */
    fun puedeRecibir(estado: String): Boolean {
        val st = EstadoPedidoCompra.desdeString(estado)
        return st == EstadoPedidoCompra.ENVIADO || st == EstadoPedidoCompra.ENTREGA_PARCIAL
    }

    /**
     * Valida de forma canónica el estado de la orden antes de asentar recepción en inventario.
     * Lanza IllegalStateException con mensaje honesto si la orden no existe, no es legible o no admite recepción.
     */
    class OrdenCerradaPorOtroUsuarioException(mensaje: String) : IllegalStateException(mensaje)

    fun validarEstadoParaRecepcion(rawEstado: String?): EstadoPedidoCompra {
        val limpio = rawEstado?.trim()
        if (limpio.isNullOrBlank()) {
            throw IllegalStateException("La orden no tiene estado legible; no se asienta nada.")
        }
        val estado = desdeString(limpio)
        if (estado == EstadoPedidoCompra.DESCONOCIDO || !puedeRecibir(estado.id)) {
            val msj = when (estado) {
                EstadoPedidoCompra.CANCELADO -> "La orden fue CANCELADA por otro usuario mientras preparabas la recepción. No se asentó nada."
                EstadoPedidoCompra.RECIBIDO -> "Esta orden ya fue RECIBIDA por completo por otro usuario en otra terminal. No se puede duplicar el ingreso."
                EstadoPedidoCompra.COMPLETADA_AJUSTE -> "Esta orden ya fue CERRADA con ajuste por otro usuario en otra terminal."
                else -> "Esta orden no permite recibir mercadería en su estado actual ($limpio)."
            }
            if (estado == EstadoPedidoCompra.RECIBIDO || estado == EstadoPedidoCompra.COMPLETADA_AJUSTE || estado == EstadoPedidoCompra.CANCELADO) {
                throw OrdenCerradaPorOtroUsuarioException(msj)
            }
            throw IllegalStateException(msj)
        }
        return estado
    }

    /**
     * Determina si la orden puede ser cancelada.
     * Solo órdenes enviadas que no han recibido ningún paquete físico pueden cancelarse.
     * Estado desconocido no puede cancelarse.
     */
    fun puedeCancelar(estado: String, recepcionesCount: Int = 0): Boolean {
        val st = EstadoPedidoCompra.desdeString(estado)
        return st == EstadoPedidoCompra.ENVIADO && recepcionesCount == 0
    }

    /**
     * Determina si la orden puede cerrarse con ajuste por quiebre de stock en proveedor.
     * Solo aplica si ya hubo al menos una entrega parcial y quedan faltantes que nunca llegarán.
     */
    fun puedeCerrarConAjuste(estado: String, recepcionesCount: Int = 1): Boolean {
        val st = EstadoPedidoCompra.desdeString(estado)
        return st == EstadoPedidoCompra.ENTREGA_PARCIAL && recepcionesCount > 0
    }

    /**
     * Filtro oficial para la pestaña "Pedido a Proveedor / En camino".
     * Solo órdenes activas que esperan entregas. Estados desconocidos no se disfrazan de en camino.
     */
    fun perteneceAEnCamino(estado: String): Boolean {
        val st = EstadoPedidoCompra.desdeString(estado)
        return st == EstadoPedidoCompra.ENVIADO || st == EstadoPedidoCompra.ENTREGA_PARCIAL
    }

    /**
     * Filtro oficial para la pestaña "Historial de Pedidos".
     * El Historial es el archivo de órdenes concluidas (recibidas completas,
     * cerradas con ajuste o canceladas) más las dañadas para auditoría.
     * Las abiertas viven en En camino.
     */
    fun perteneceAHistorial(estado: String): Boolean {
        val st = EstadoPedidoCompra.desdeString(estado)
        return st in listOf(
            EstadoPedidoCompra.RECIBIDO,
            EstadoPedidoCompra.COMPLETADA_AJUSTE,
            EstadoPedidoCompra.CANCELADO,
            EstadoPedidoCompra.DESCONOCIDO
        )
    }
}
