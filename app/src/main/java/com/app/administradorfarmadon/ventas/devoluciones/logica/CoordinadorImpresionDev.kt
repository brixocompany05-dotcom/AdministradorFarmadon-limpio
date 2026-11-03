package com.app.administradorfarmadon.ventas.devoluciones.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Dueño de la constancia en papel de devoluciones y cambios (ver [VerdadPapel]).
 * La nota y la venta YA quedaron guardadas: fallar el papel jamás las pierde
 * ni las duplica. El aviso queda visible hasta que la persona lo cierra.
 */
internal class CoordinadorImpresionDev(
    private val scope: CoroutineScope,
    private val leer: () -> DevolucionesUiState,
    private val actualizar: ((DevolucionesUiState) -> DevolucionesUiState) -> Unit,
    private val ventasRepository: VentasRepository
) {
    companion object {
        private const val TAG = "ImpresionDev"
    }

    fun avisarFallo(que: String, err: Throwable?) {
        val msg = if (ImpresionTickets.esSinImpresora(err)) {
            ImpresionTickets.mensajeSinPrefijo(err)
        } else {
            val base = que.ifBlank { "No se pudo imprimir el comprobante." }
            val causa = err?.message.orEmpty()
            val detalle = if (causa.isNotBlank()) " Causa: $causa." else ""
            "$base$detalle Reimprímelo desde Ventas del Día."
        }
        actualizar { st ->
            val actual = st.avisoImpresion
            val acumulado = if (actual.isNullOrBlank()) msg else "$actual\n$msg"
            st.copy(avisoImpresion = acumulado)
        }
    }

    fun dispararDevolucion(
        context: Context?,
        devolucion: DevolucionVenta,
        cliente: ClienteDeVenta,
        simboloMoneda: String
    ) {
        if (context == null) return
        val ctxApp = context.applicationContext
        val ticketConfig = leer().posConfig.ticket
        scope.launch(Dispatchers.IO) {
            val emisorRes = ventasRepository.obtenerEmisor()
            val emisor = emisorRes.getOrNull()
            if (emisor == null) {
                Log.w(TAG, "No se pudo obtener datos del emisor para imprimir constancia de devolución")
                avisarFallo("No se pudo obtener datos del emisor para imprimir constancia de devolución.", emisorRes.exceptionOrNull())
                return@launch
            }
            ImpresionTickets.imprimirNotaCredito(
                context = ctxApp,
                devolucion = devolucion,
                emisor = emisor,
                cliente = cliente,
                copias = ticketConfig.copias,
                simboloMoneda = simboloMoneda,
                pie = ticketConfig.pie
            ).onFailure { err ->
                avisarFallo("No se pudo imprimir la nota de crédito.", err)
            }
        }
    }

    fun dispararCambio(
        context: Context?,
        devolucion: DevolucionVenta,
        ventaNueva: Venta,
        cliente: ClienteDeVenta,
        simboloMoneda: String
    ) {
        if (context == null) return
        val ctxApp = context.applicationContext
        val ticketConfig = leer().posConfig.ticket
        scope.launch(Dispatchers.IO) {
            val emisorRes = ventasRepository.obtenerEmisor()
            val emisor = emisorRes.getOrNull()
            if (emisor == null) {
                Log.w(TAG, "No se pudo obtener datos del emisor para imprimir")
                avisarFallo("No se pudo obtener datos del emisor para imprimir.", emisorRes.exceptionOrNull())
                return@launch
            }
            // 1. Imprime Nota de Crédito
            ImpresionTickets.imprimirNotaCredito(
                context = ctxApp,
                devolucion = devolucion,
                emisor = emisor,
                cliente = cliente,
                copias = ticketConfig.copias,
                simboloMoneda = simboloMoneda,
                pie = ticketConfig.pie
            ).onFailure { err ->
                avisarFallo("No se pudo imprimir la nota de crédito del cambio.", err)
            }
            // 2. Imprime Ticket de Venta Nueva
            val tieneEfectivo = ventaNueva.pagos.any { it.tipoId.equals("EFECTIVO", ignoreCase = true) }
            val pulsoCajon = ticketConfig.abrirCajonConEfectivo && tieneEfectivo
            ImpresionTickets.imprimir(
                context = ctxApp,
                venta = ventaNueva,
                emisor = emisor,
                copias = ticketConfig.copias,
                pie = ticketConfig.pie,
                pulsoCajon = pulsoCajon
            ).onFailure { err ->
                avisarFallo("No se pudo imprimir el ticket de la nueva venta.", err)
            }
        }
    }

    fun dispararTicketVenta(
        context: Context?,
        ventaNueva: Venta
    ) {
        if (context == null) return
        val ctxApp = context.applicationContext
        val ticketConfig = leer().posConfig.ticket
        val tieneEfectivo = ventaNueva.pagos.any { it.tipoId.equals("EFECTIVO", ignoreCase = true) }
        val pulsoCajon = ticketConfig.abrirCajonConEfectivo && tieneEfectivo
        scope.launch(Dispatchers.IO) {
            val emisorRes = ventasRepository.obtenerEmisor()
            val emisor = emisorRes.getOrNull()
            if (emisor == null) {
                Log.w(TAG, "No se pudo obtener datos del emisor para imprimir comprobante de venta nueva")
                avisarFallo("No se pudo obtener datos del emisor para imprimir comprobante de venta nueva.", emisorRes.exceptionOrNull())
                return@launch
            }
            ImpresionTickets.imprimir(
                context = ctxApp,
                venta = ventaNueva,
                emisor = emisor,
                copias = ticketConfig.copias,
                pie = ticketConfig.pie,
                pulsoCajon = pulsoCajon
            ).onFailure { err ->
                avisarFallo("No se pudo imprimir el comprobante de venta.", err)
            }
        }
    }
}