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
    /** Filtro por tipo de documento: "TODOS", "DNI" o "RUC". */
    val filtroTipoDocumento: String = "TODOS",
    val clienteSeleccionado: ClienteFarmacia? = null,
    val historialVentas: List<Venta> = emptyList(),
    val cargandoHistorial: Boolean = false,
    val error: String? = null,
    val mensajeExito: String? = null
) {
    /**
     * Lista que ve la persona: primero el filtro por tipo de documento y
     * después la búsqueda por texto. Derivada del estado, sin copias.
     */
    val clientesFiltrados: List<ClienteFarmacia>
        get() {
            val porTipo = if (filtroTipoDocumento == "TODOS") {
                clientes
            } else {
                clientes.filter { it.tipoDocumento == filtroTipoDocumento }
            }
            if (filtroTexto.isBlank()) return porTipo
            val q = filtroTexto.trim().uppercase()
            return porTipo.filter {
                it.nombre.uppercase().contains(q) ||
                    it.numeroDocumento.contains(q) ||
                    it.telefono.contains(q) ||
                    it.direccion.uppercase().contains(q)
            }
        }

    /** Cuántos clientes hay de cada tipo de documento (para los contadores). */
    val conteoPorTipo: Map<String, Int>
        get() = clientes.groupingBy { it.tipoDocumento }.eachCount()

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
