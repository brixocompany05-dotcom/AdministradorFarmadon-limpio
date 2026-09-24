package com.app.administradorfarmadon.ventas.ventasdia.listado.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Lógica pura de filtrado y cálculo de métricas para la lista de Ventas del Día.
 */
object FiltradorVentasDia {

    /**
     * Aplica los filtros de texto (comprobante, cliente,
     * documento, cajero o producto), estado y medio de pago.
     * ÚNICA verdad del filtrado: el UiState delega aquí (cero duplicados).
     */
    fun filtrarVentas(
        ventas: List<Venta>,
        filtroTexto: String,
        filtroEstado: String,
        filtroMetodo: String
    ): List<Venta> {
        val query = filtroTexto.trim().uppercase()

        return ventas.filter { venta ->
            // Filtro por texto
            val coincideTexto = if (query.isBlank()) {
                true
            } else {
                venta.numeroCompleto.uppercase().contains(query) ||
                    venta.cliente.nombre.uppercase().contains(query) ||
                    venta.cliente.numeroDocumento.contains(filtroTexto.trim()) ||
                    venta.cajeroNombre.uppercase().contains(query) ||
                    venta.items.any { it.nombreProducto.uppercase().contains(query) }
            }

            // Filtro por estado
            val coincideEstado = when (filtroEstado) {
                "TODOS" -> true
                "COMPLETADA" -> venta.estado == Venta.ESTADO_COMPLETADA
                "DEVOLUCION_PARCIAL" -> venta.estado == Venta.ESTADO_DEVOLUCION_PARCIAL
                "DEVOLUCION_TOTAL" -> venta.estado == Venta.ESTADO_DEVOLUCION_TOTAL
                "DEVOLUCIONES" -> venta.estado == Venta.ESTADO_DEVOLUCION_PARCIAL || venta.estado == Venta.ESTADO_DEVOLUCION_TOTAL
                "ANULADA" -> venta.estado == Venta.ESTADO_ANULADA
                else -> true
            }

            // Filtro por método de pago (misma clave agrupada que los chips: blanco = SIN_ESPECIFICAR).
            val coincideMetodo = if (filtroMetodo == "TODOS") {
                true
            } else {
                venta.pagos.any {
                    it.tipoId.trim().ifBlank { "SIN_ESPECIFICAR" }.equals(filtroMetodo, ignoreCase = true)
                }
            }

            coincideTexto && coincideEstado && coincideMetodo
        }
    }

    /**
     * Métodos con movimiento hoy para los chips (brutos + reembolsos).
     * Los blancos se agrupan como SIN_ESPECIFICAR, igual que el cuadre de caja.
     */
    fun metodosDisponibles(
        ventas: List<Venta>,
        devoluciones: List<DevolucionVenta>
    ): List<String> {
        val set = mutableSetOf<String>()
        ventas.filter { it.estado != Venta.ESTADO_ANULADA }.forEach { v ->
            v.pagos.forEach { p ->
                set.add(p.tipoId.trim().ifBlank { "SIN_ESPECIFICAR" })
            }
        }
        devoluciones.forEach { d ->
            set.add(d.metodoReembolso.trim().ifBlank { "SIN_ESPECIFICAR" })
        }
        return set.sorted()
    }
}
