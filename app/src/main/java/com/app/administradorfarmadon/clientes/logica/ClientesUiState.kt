package com.app.administradorfarmadon.clientes.logica

import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Estado UI del Directorio de Clientes (R8 Verdad Vigente).
 */
data class ClientesUiState(
    val clientes: List<ClienteFarmacia> = emptyList(),
    val totalClientesServidor: Int = 0,
    val cargando: Boolean = true,
    val filtroTexto: String = "",
    val clienteSeleccionado: ClienteFarmacia? = null,
    val historialVentas: List<Venta> = emptyList(),
    val cargandoHistorial: Boolean = false,
    val error: String? = null,
    val mensajeExito: String? = null
) {
    val clientesFiltrados: List<ClienteFarmacia>
        get() {
            if (filtroTexto.isBlank()) return clientes
            val q = filtroTexto.trim().uppercase()
            return clientes.filter {
                it.nombre.uppercase().contains(q) ||
                    it.numeroDocumento.contains(q) ||
                    it.telefono.contains(q) ||
                    it.direccion.uppercase().contains(q)
            }
        }

    val totalComprasCliente: Double
        get() = kotlin.math.round(
            historialVentas.filter { it.estado != Venta.ESTADO_DEVOLUCION_TOTAL && it.estado != Venta.ESTADO_ANULADA }
                .sumOf { v ->
                    if (v.estado == Venta.ESTADO_DEVOLUCION_PARCIAL) (v.total - v.totalDevuelto).coerceAtLeast(0.0)
                    else v.total
                } * 100.0
        ) / 100.0

    val totalOperacionesCliente: Int
        get() = historialVentas.count { it.estado != Venta.ESTADO_ANULADA }

    val ticketPromedioCliente: Double
        get() = if (totalOperacionesCliente > 0 && totalComprasCliente > 0.0) {
            kotlin.math.round((totalComprasCliente / totalOperacionesCliente) * 100.0) / 100.0
        } else 0.0
}
