package com.app.administradorfarmadon.compras.modelo

import java.util.Locale

/**
 * Jerarquía cerrada de errores de validación y negocio durante el envío o consolidación
 * de pedidos a proveedores (R3, R10, R19).
 *
 * Cada tipo modela una causa real con una descripción clara para la persona y la acción
 * de recuperación recomendada, evitando textos técnicos de Firebase o detección frágil por cadenas.
 */
sealed class ErrorEnvioPedido(
    open val mensajeUsuario: String,
    open val accionSugerida: String = "",
    override val message: String = if (accionSugerida.isNotBlank()) "$mensajeUsuario $accionSugerida" else mensajeUsuario
) : IllegalStateException(message) {

    /** Retorna el mensaje formateado y amigable para mostrar en la interfaz de usuario. */
    fun mensajeCompleto(): String = if (accionSugerida.isNotBlank()) "$mensajeUsuario $accionSugerida" else mensajeUsuario

    /**
     * El proveedor seleccionado está archivado y no admite pedidos nuevos.
     */
    data object ProveedorArchivado : ErrorEnvioPedido(
        mensajeUsuario = "El proveedor está archivado y no admite pedidos nuevos.",
        accionSugerida = "Reactívalo desde la lista de Proveedores para poder pedirle."
    )

    /**
     * El borrador de reposición de este proveedor ya no existe o está vacío (ej. enviado desde otra terminal).
     */
    data object BorradorVacio : ErrorEnvioPedido(
        mensajeUsuario = "El borrador de este proveedor ya no existe o está vacío.",
        accionSugerida = "Revisa la lista de Pedidos por si la orden ya fue emitida desde otra terminal."
    )

    /**
     * Hay productos en el borrador que no figuran en el inventario actual de la sucursal.
     */
    data object ProductosFueraDeInventario : ErrorEnvioPedido(
        mensajeUsuario = "Hay productos en el borrador que no están en el inventario actual de la sucursal.",
        accionSugerida = "Actualiza el borrador antes de enviar."
    )

    /**
     * La orden en camino no admite nuevos agregados por su estado terminal (ej. RECIBIDO o CANCELADO).
     */
    data class OrdenNoAdmiteAgregados(
        val numeroOrden: String,
        val estado: String
    ) : ErrorEnvioPedido(
        mensajeUsuario = "La orden $numeroOrden está en estado '$estado' y ya no admite nuevos agregados.",
        accionSugerida = "Revisa la orden en la lista de Pedidos."
    )

    /**
     * Colisión por alta concurrencia al intentar asignar un correlativo libre para el pedido.
     */
    data object NumeroOrdenNoDisponible : ErrorEnvioPedido(
        mensajeUsuario = "No se pudo asignar un número de orden único en este momento por alta concurrencia.",
        accionSugerida = "Pulsa nuevamente 'Realizar Pedido' para reintentar."
    )

    /**
     * No hay contexto de sesión activo para farmacia o sucursal.
     */
    data object SinSesion : ErrorEnvioPedido(
        mensajeUsuario = "No hay sesión de farmacia o sucursal activa.",
        accionSugerida = "Inicia sesión nuevamente para continuar."
    )

    /**
     * El ticket ya fue procesado con anterioridad pero el borrador contiene nuevos ítems pendientes.
     */
    data class TicketYaProcesado(
        val ticketId: String,
        val numeroOrden: String,
        val itemsPendientes: Int,
        override val message: String = "No se agregó este intento a la orden. El intento anterior ya quedó guardado y este borrador todavía tiene unidades."
    ) : ErrorEnvioPedido(
        mensajeUsuario = "La orden $numeroOrden ya fue registrada en el servidor.",
        accionSugerida = "Tu borrador contiene $itemsPendientes productos pendientes; vuelve a pulsar REALIZAR PEDIDO para enviarlos.",
        message = message
    )

    /**
     * La orden a la cual se pretendía asociar el pedido ya no existe en el servidor.
     */
    data object OrdenNoExiste : ErrorEnvioPedido(
        mensajeUsuario = "La orden por recibir ya no existe en el servidor.",
        accionSugerida = "Revisa la lista de Pedidos."
    )

    /**
     * El documento de la orden no pudo ser mapeado o leído en el servidor.
     */
    data object OrdenNoLegible : ErrorEnvioPedido(
        mensajeUsuario = "No se pudo leer la información de la orden en el servidor.",
        accionSugerida = "Intenta de nuevo."
    )

    /**
     * Se intentó emitir una orden sin un proveedor válido asignado.
     */
    data object ProveedorNoAsignado : ErrorEnvioPedido(
        mensajeUsuario = "La orden debe tener un proveedor asignado.",
        accionSugerida = "Asigna un proveedor antes de emitir el pedido."
    )

    /**
     * El proveedor ya tiene una orden abierta con expediente (recepción registrada
     * o factura con monto). No se permite sumarle productos ni crear otro pedido
     * para no mezclar esa factura; primero se recibe el saldo o se cierra con ajuste.
     *
     * @param numeroOrden Orden que ya tiene el expediente.
     * @param comprobante Número de factura formal, o vacío si la recepción fue sin comprobante.
     * @param montoFactura Monto fijado de la factura (0 si no hay monto formal).
     * @param unidadesPendientes Unidades que aún faltan recibir.
     */
    data class ProveedorConExpedientePendiente(
        val numeroOrden: String,
        val comprobante: String,
        val montoFactura: Double,
        val unidadesPendientes: Int
    ) : ErrorEnvioPedido(
        mensajeUsuario = buildString {
            append("El proveedor ya tiene la orden $numeroOrden")
            if (comprobante.isNotBlank()) append(" con la factura $comprobante")
            if (montoFactura > 0.001) {
                append(" por S/ ").append(String.format(Locale.US, "%.2f", montoFactura))
            }
            append(" pendiente")
            if (unidadesPendientes > 0) {
                append(" (").append(unidadesPendientes)
                    .append(if (unidadesPendientes == 1) " unidad por recibir)" else " unidades por recibir)")
            }
            append(". No se puede pedir de nuevo a este proveedor.")
        },
        accionSugerida = "Recibe lo que falta o cierra la orden con ajuste desde Pedidos; después podrás pedir de nuevo."
    )
}
