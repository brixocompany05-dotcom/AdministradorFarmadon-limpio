package com.app.administradorfarmadon.ventas.ventasdia.detalle.logica

import android.content.Context
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.configuracion.pos.modelo.PosTicketConfig
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reimprime la boleta de una venta del día (lógica, R6).
 * SOLO Bluetooth de la caja (decisión del dueño: nada de PDF).
 * Fallar el papel jamás toca la venta: solo gasta papel.
 */
class GestorDetalleVentaDia(
    private val ventasRepository: VentasRepository = VentasRepository(),
    private val posConfigRepository: PosConfigRepository = PosConfigRepository()
) {

    suspend fun imprimirTicket(context: Context, venta: Venta): Result<String?> {
        val emisorRes = withContext(Dispatchers.IO) { ventasRepository.obtenerEmisor() }
        val emisor = emisorRes.getOrNull()
            ?: return Result.failure(Exception("No se pudieron obtener los datos de la farmacia para imprimir: ${emisorRes.exceptionOrNull()?.message}"))

        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { "principal" }
        var ticketConfig = PosTicketConfig()
        var avisoConfig: String? = null
        try {
            val cfg = withContext(Dispatchers.IO) { posConfigRepository.obtener(sucursalId) }
            if (cfg.estaVigente) {
                ticketConfig = cfg.ticket
            } else {
                avisoConfig = "Se imprimió 1 copia por defecto (sin reglas de sede vigentes)."
            }
        } catch (e: Exception) {
            avisoConfig = "Se imprimió 1 copia por defecto (${e.message})."
        }

        val resImpresion = withContext(Dispatchers.IO) {
            ImpresionTickets.imprimir(
                context = context,
                venta = venta,
                emisor = emisor,
                copias = ticketConfig.copias,
                pie = ticketConfig.pie,
                pulsoCajon = false
            )
        }

        return resImpresion.map { avisoConfig }
    }

    suspend fun imprimirConstanciaDevolucion(
        context: Context,
        venta: Venta,
        devolucionEspecifica: com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta? = null
    ): Result<String?> {
        val devolucion = devolucionEspecifica ?: withContext(Dispatchers.IO) {
            ventasRepository.obtenerDevolucionPorVenta(venta.id)
        }.getOrNull()
            ?: return Result.failure(Exception("No se encontró el registro de devolución para esta venta."))

        val emisorRes = withContext(Dispatchers.IO) { ventasRepository.obtenerEmisor() }
        val emisor = emisorRes.getOrNull()
            ?: return Result.failure(Exception("No se pudieron obtener los datos de la farmacia para imprimir: ${emisorRes.exceptionOrNull()?.message}"))

        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { "principal" }
        var ticketConfig = PosTicketConfig()
        var avisoConfig: String? = null
        try {
            val cfg = withContext(Dispatchers.IO) { posConfigRepository.obtener(sucursalId) }
            if (cfg.estaVigente) {
                ticketConfig = cfg.ticket
            } else {
                avisoConfig = "Se imprimió 1 copia por defecto (sin reglas de sede vigentes)."
            }
        } catch (e: Exception) {
            avisoConfig = "Se imprimió 1 copia por defecto (${e.message})."
        }

        val resImpresion = withContext(Dispatchers.IO) {
            ImpresionTickets.imprimirNotaCredito(
                context = context,
                devolucion = devolucion,
                emisor = emisor,
                cliente = venta.cliente,
                copias = ticketConfig.copias,
                simboloMoneda = venta.simbolo,
                pie = ticketConfig.pie
            )
        }

        return resImpresion.map { avisoConfig }
    }
}
