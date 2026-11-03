package com.app.administradorfarmadon.ventas.devoluciones.busqueda.logica

import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lógica de búsqueda y filtrado de ventas elegibles para devolución (R1, R8, R24).
 * Búsqueda estricta por número de comprobante/boleta (ej: B001, B001-000005).
 * No busca por cliente ni producto para garantizar exactitud operativa y evitar confusiones en mostrador.
 * Filtra ventas totalmente devueltas o anuladas.
 */
class BuscadorVentaDevolucion(
    private val ventasRepository: VentasRepository = VentasRepository()
) {

    suspend fun buscarVentas(query: String): Result<List<Venta>> = withContext(Dispatchers.IO) {
        val qLimpio = query.trim()
        if (qLimpio.isBlank()) {
            return@withContext Result.success(emptyList())
        }

        val resNumero = ventasRepository.buscarVentaPorNumero(qLimpio)
        if (resNumero.isFailure) {
            return@withContext Result.failure(resNumero.exceptionOrNull() ?: Exception("Error consultando ventas por número de comprobante"))
        }

        val resFinal = (resNumero.getOrNull().orEmpty())
            .sortedByDescending { it.fechaHoraMs }
            .filter { it.estado != Venta.ESTADO_DEVOLUCION_TOTAL && it.estado != Venta.ESTADO_ANULADA }

        Result.success(resFinal)
    }

    fun filtrarVentasDevolvibles(ventas: List<Venta>): List<Venta> {
        return ventas.filter {
            it.estado != Venta.ESTADO_DEVOLUCION_TOTAL && it.estado != Venta.ESTADO_ANULADA
        }
    }
}
