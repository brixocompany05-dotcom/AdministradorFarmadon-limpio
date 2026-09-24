package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Fachada de boletas: SOLO Bluetooth de la caja (decisión del dueño).
 * Nada de PDF: si no hay impresora o falla, es aviso visible y la venta
 * queda guardada igual. Reimprimir siempre desde Ventas del día.
 * Imprimir jamás crea ni duplica ventas: solo gasta papel.
 */
object ImpresionTickets {

    private const val TAG = "ImpresionTickets"

    /** Marca para distinguir "caja sin impresora" de un fallo real de Bluetooth (R3/R9). */
    const val PREFIJO_SIN_IMPRESORA = "SIN_IMPRESORA:"

    fun esSinImpresora(e: Throwable?): Boolean =
        e?.message?.startsWith(PREFIJO_SIN_IMPRESORA) == true

    fun mensajeSinPrefijo(e: Throwable?): String =
        (e?.message ?: "No se pudo imprimir.").removePrefix(PREFIJO_SIN_IMPRESORA).trim()

    suspend fun imprimir(
        context: Context,
        venta: Venta,
        emisor: EmisorComprobante,
        copias: Int = 1,
        pie: String = "",
        pulsoCajon: Boolean = false
    ): Result<Unit> {
        return try {
            when (val destino = ImpresionBluetoothGateway.imprimirTicket(context, venta, emisor, copias, pie, pulsoCajon)) {
                is ImpresionBluetoothGateway.Destino.Bluetooth ->
                    if (destino.ok) Result.success(Unit)
                    else Result.failure(Exception(destino.mensaje))
                // Sin impresora configurada: NO se abre PDF. Aviso visible,
                // la venta ya quedó guardada y se reimprime en Ventas del día.
                is ImpresionBluetoothGateway.Destino.Sistema ->
                    Result.failure(
                        Exception(
                            PREFIJO_SIN_IMPRESORA +
                                "Esta caja aún no tiene impresora. " +
                                "La venta ${venta.numeroCompleto} quedó guardada. " +
                                "Conecta una en Configuración y reimprime desde Ventas del día."
                        )
                    )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Ticket falló: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun imprimirNotaCredito(
        context: Context,
        devolucion: DevolucionVenta,
        emisor: EmisorComprobante,
        cliente: ClienteDeVenta = ClienteDeVenta(),
        copias: Int = 1,
        simboloMoneda: String = "S/",
        pie: String = ""
    ): Result<Unit> {
        return try {
            when (val destino = ImpresionBluetoothGateway.imprimirNotaCredito(context, devolucion, emisor, cliente, copias = copias, simboloMoneda = simboloMoneda, pie = pie)) {
                is ImpresionBluetoothGateway.Destino.Bluetooth ->
                    if (destino.ok) Result.success(Unit)
                    else Result.failure(Exception(destino.mensaje))
                is ImpresionBluetoothGateway.Destino.Sistema ->
                    Result.failure(
                        Exception(
                            PREFIJO_SIN_IMPRESORA +
                                "Esta caja aún no tiene impresora. " +
                                "La nota de crédito ${devolucion.numeroCompleto} quedó guardada. " +
                                "Conecta una en Configuración y reimprime desde Ventas del día."
                        )
                    )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Nota de crédito falló: ${e.message}", e)
            Result.failure(e)
        }
    }
}
