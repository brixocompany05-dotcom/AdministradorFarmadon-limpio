package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.ventas.compartido.logica.VerdadPapel
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.delay

/**
 * ÚNICA puerta lógica de impresión (R4/R6): todo ticket y etiqueta pasa por aquí.
 *
 * Orden: venta ya guardada → dueño vigente → Bluetooth → fallback sistema.
 * Imprimir jamás crea ni duplica ventas: solo gasta papel.
 */
object ImpresionBluetoothGateway {

    private const val TAG = "ImpresionGateway"

    sealed interface Destino {
        /** Hay impresora mía: se intentó Bluetooth con este resultado humano. */
        data class Bluetooth(val ok: Boolean, val mensaje: String) : Destino
        /** No hay impresora configurada: aviso visible, nada de PDF (decisión del dueño). */
        data object Sistema : Destino
    }

    /**
     * Intenta la boleta por Bluetooth. Si no hay impresora configurada,
     * devuelve [Destino.Sistema] para aviso visible (nada de PDF).
     */
    suspend fun imprimirTicket(
        context: Context,
        venta: Venta,
        emisor: EmisorComprobante,
        copias: Int = 1,
        pie: String = "",
        pulsoCajon: Boolean = false
    ): Destino {
        ImpresionPrefs.init(context)
        val mac = ImpresionPrefs.impresoraMac
        if (mac.isBlank()) return Destino.Sistema

        // Dueña vigente: si otra caja la tomó, no se manda ni un byte.
        PuertaImpresora.verificar(context, mac)?.let { motivo ->
            return Destino.Bluetooth(false, motivo)
        }

        val trabajo = try {
            TicketEscPosBuilder.construir(
                venta = venta,
                emisor = emisor,
                anchoMm = ImpresionPrefs.anchoPapelMm,
                copias = copias,
                pie = pie,
                pulsoCajon = pulsoCajon
            )
        } catch (e: Exception) {
            Log.w(TAG, "Ticket no armable: ${e.message}")
            return Destino.Bluetooth(false, "No se pudo armar el ticket: ${e.message}")
        }
        return enviarConTurnos(context, mac, trabajo, "Ticket ${venta.numeroCompleto}")
    }

    /**
     * Intenta la impresión térmica de Nota de Crédito por Bluetooth.
     * Mismo patrón: dueño de impresora, turnos, mensajes humanos.
     */
    suspend fun imprimirNotaCredito(
        context: Context,
        devolucion: DevolucionVenta,
        emisor: EmisorComprobante,
        cliente: ClienteDeVenta = ClienteDeVenta(),
        copias: Int = 1,
        simboloMoneda: String = "S/",
        pie: String = ""
    ): Destino {
        ImpresionPrefs.init(context)
        val mac = ImpresionPrefs.impresoraMac
        if (mac.isBlank()) return Destino.Sistema

        PuertaImpresora.verificar(context, mac)?.let { motivo ->
            return Destino.Bluetooth(false, motivo)
        }

        val trabajo = try {
            NotaCreditoEscPosBuilder.construir(
                devolucion = devolucion,
                emisor = emisor,
                cliente = cliente,
                anchoMm = ImpresionPrefs.anchoPapelMm,
                copias = copias,
                simboloMoneda = simboloMoneda,
                pie = pie
            )
        } catch (e: Exception) {
            Log.w(TAG, "Nota de crédito no armable: ${e.message}")
            return Destino.Bluetooth(false, "No se pudo armar la nota de crédito: ${e.message}")
        }
        return enviarConTurnos(context, mac, trabajo, "NotaCredito ${devolucion.numeroCompleto}")
    }

    suspend fun imprimirEtiqueta(
        context: Context,
        titulo: String,
        codigo: String,
        precioVenta: Double,
        lineaExtra: String = ""
    ): Destino {
        ImpresionPrefs.init(context)
        val mac = ImpresionPrefs.impresoraMac
        if (mac.isBlank()) return Destino.Sistema

        PuertaImpresora.verificar(context, mac)?.let { motivo ->
            return Destino.Bluetooth(false, motivo)
        }

        val trabajo = try {
            EtiquetaEscPosBuilder.construir(
                EtiquetaEscPosBuilder.Etiqueta(titulo, codigo, precioVenta, lineaExtra),
                SessionManager.monedaSimbolo.ifBlank { "S/" }
            )
        } catch (e: Exception) {
            return Destino.Bluetooth(false, "No se pudo armar la etiqueta: ${e.message}")
        }
        return enviarConTurnos(context, mac, trabajo, "Etiqueta $codigo")
    }

    suspend fun imprimirReporteCierre(
        context: Context,
        sesion: CajaSesion,
        emisor: EmisorComprobante
    ): Destino {
        ImpresionPrefs.init(context)
        val mac = ImpresionPrefs.impresoraMac
        if (mac.isBlank()) return Destino.Sistema

        PuertaImpresora.verificar(context, mac)?.let { motivo ->
            return Destino.Bluetooth(false, motivo)
        }

        val trabajo = try {
            CierreEscPosBuilder.construir(
                sesion = sesion,
                emisor = emisor,
                anchoMm = ImpresionPrefs.anchoPapelMm,
                simboloMoneda = SessionManager.monedaSimbolo.ifBlank { "S/" }
            )
        } catch (e: Exception) {
            Log.w(TAG, "Reporte cierre no armable: ${e.message}")
            return Destino.Bluetooth(false, "No se pudo armar el reporte: ${e.message}")
        }
        return enviarConTurnos(context, mac, trabajo, "Reporte Cierre ${sesion.id}", tipoOperacion = "cierre")
    }

    /**
     * Turnos: si está ocupada por otra caja, espera y reintenta 2 veces.
     * Luego se rinde con salida clara (sin bucles).
     */
    private suspend fun enviarConTurnos(
        context: Context,
        mac: String,
        trabajo: ByteArray,
        etiquetaLog: String,
        tipoOperacion: String = "venta"
    ): Destino {
        val nombre = ImpresionPrefs.impresoraNombre.ifBlank { "tu impresora" }
        var ultimo = ""
        repeat(3) { intento ->
            when (val r = BluetoothImpresoraManager.imprimir(mac, trabajo)) {
                is BluetoothImpresoraManager.ResultadoImpresion.Ok -> {
                    Log.i(TAG, "$etiquetaLog OK en $mac")
                    // Verdad del papel (VerdadPapel): el Bluetooth solo aceptó
                    // los bytes. Se declara ENVIADO con confirmación pendiente
                    // en mano, jamás "impreso".
                    return Destino.Bluetooth(true, VerdadPapel.textoEnviado(nombre))
                }
                is BluetoothImpresoraManager.ResultadoImpresion.Ocupada -> {
                    ultimo = r.detalle
                    if (intento < 2) delay(2_000L * (intento + 1))
                }
                is BluetoothImpresoraManager.ResultadoImpresion.Fallo -> {
                    return Destino.Bluetooth(false, r.mensajeHumano)
                }
            }
        }
        val sufijoGuardado = if (tipoOperacion == "cierre") "El cierre quedó guardado" else "La venta quedó guardada"
        return Destino.Bluetooth(
            false,
            if (ultimo.isNotBlank()) "$ultimo $sufijoGuardado, reintenta en unos segundos."
            else "No responde. Revisa luz y papel. $sufijoGuardado."
        )
    }
}
