package com.app.administradorfarmadon.ventas.devoluciones.busqueda.logica

import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lógica de búsqueda y filtrado de ventas elegibles para devolución (R1, R8).
 * Soporta búsqueda por número de ticket flexible y DNI (8 dígitos) / RUC (11 dígitos) del cliente.
 * Filtra ventas totalmente devueltas o anuladas.
 */
class BuscadorVentaDevolucion(
    private val ventasRepository: VentasRepository = VentasRepository()
) {

    fun esDocumentoValido(texto: String): Boolean {
        val limpio = texto.trim()
        return limpio.matches(Regex("^\\d{8}\$|^\\d{11}\$"))
    }

    suspend fun buscarVentas(query: String): Result<List<Venta>> = withContext(Dispatchers.IO) {
        val qLimpio = query.trim()
        if (qLimpio.isBlank()) {
            return@withContext Result.success(emptyList())
        }

        val acumulado = linkedMapOf<String, Venta>()
        val resNumero = ventasRepository.buscarVentaPorNumero(qLimpio)
        if (resNumero.isFailure) {
            return@withContext Result.failure(resNumero.exceptionOrNull() ?: Exception("Error consultando ventas por número"))
        }
        resNumero.onSuccess { lista ->
            lista.forEach { acumulado[it.id] = it }
        }

        if (esDocumentoValido(qLimpio)) {
            val resDoc = ventasRepository.buscarVentasPorDocumentoCliente(qLimpio)
            if (resDoc.isFailure) {
                return@withContext Result.failure(resDoc.exceptionOrNull() ?: Exception("Error consultando ventas por documento"))
            }
            resDoc.onSuccess { lista ->
                lista.forEach { acumulado[it.id] = it }
            }
        }

        val resFinal = acumulado.values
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
