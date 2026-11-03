package com.app.administradorfarmadon.compras.logica.coordinadores

import java.util.concurrent.ConcurrentHashMap

/**
 * Candado síncrono para acciones en vuelo sobre una orden de compra (cancelar, ajuste, descartar, recepción, anexar).
 * Estandariza el bloqueo unificado a nivel de documento de orden ("orden:$pedidoId") para evitar
 * que se ejecuten concurrentemente mutaciones conflictivas sobre el mismo pedido (R9, Blindaje de Concurrencia).
 */
class AccionesOrdenLock {
    private val candados = ConcurrentHashMap.newKeySet<String>()

    /**
     * Intenta adquirir el candado atómico para una orden específica usando la clave unificada "orden:$pedidoId".
     *
     * @param pedidoId Identificador único de la orden de compra.
     * @return true si el candado fue adquirido con éxito; false si ya existía una acción en curso.
     */
    fun intentarOrden(pedidoId: String): Boolean = intentar(claveOrden(pedidoId))

    /**
     * Libera el candado unificado para la orden de compra especificada.
     *
     * @param pedidoId Identificador único de la orden de compra.
     */
    fun liberarOrden(pedidoId: String) {
        liberar(claveOrden(pedidoId))
    }

    /**
     * Intenta adquirir un candado con una clave arbitraria.
     */
    fun intentar(clave: String): Boolean = candados.add(clave)

    /**
     * Libera un candado por clave arbitraria.
     */
    fun liberar(clave: String) {
        candados.remove(clave)
    }

    /**
     * Pone a cero todos los candados activos (ej. al cambiar de sucursal o cerrar sesión).
     */
    fun limpiar() {
        candados.clear()
    }

    companion object {
        /**
         * Retorna la clave canónica de bloqueo a nivel de orden.
         */
        fun claveOrden(pedidoId: String): String = "orden:$pedidoId"
    }
}
