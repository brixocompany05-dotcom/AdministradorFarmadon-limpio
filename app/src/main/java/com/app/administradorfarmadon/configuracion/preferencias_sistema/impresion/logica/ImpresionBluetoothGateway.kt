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

    private fun resolverMacActiva(context: Context): String {
        ImpresionPrefs.init(context)
        ImpresionPrefs.sincronizarEstadoConSistema()
        return ImpresionPrefs.estadoFlow.value.mac.ifBlank { ImpresionPrefs.impresoraMac }.trim().uppercase()
    }

    /**
     * Intenta la boleta por la única conexión Bluetooth del Padre.
     * Si no hay impresora conectada, devuelve [Destino.Sistema] para aviso visible.
     */
    suspend fun imprimirTicket(
        context: Context,
        venta: Venta,
        emisor: EmisorComprobante,
        copias: Int = 1,
        pie: String = "",
        pulsoCajon: Boolean = false
    ): Destino {
        val mac = resolverMacActiva(context)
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
        return enviarConTurnos(mac, trabajo, "Ticket ${venta.numeroCompleto}")
    }

    /**
     * Intenta la impresión térmica de Nota de Crédito por la única conexión Bluetooth del Padre.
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
        val mac = resolverMacActiva(context)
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
        return enviarConTurnos(mac, trabajo, "NotaCredito ${devolucion.numeroCompleto}")
    }

    suspend fun imprimirEtiqueta(
        context: Context,
        titulo: String,
        codigo: String,
        precioVenta: Double,
        lineaExtra: String = ""
    ): Destino {
        val mac = resolverMacActiva(context)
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
        return enviarConTurnos(mac, trabajo, "Etiqueta $codigo")
    }

    suspend fun imprimirReporteCierre(
        context: Context,
        sesion: CajaSesion,
        emisor: EmisorComprobante
    ): Destino {
        val mac = resolverMacActiva(context)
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
        return enviarConTurnos(mac, trabajo, "Reporte Cierre ${sesion.id}", tipoOperacion = "cierre")
    }

    /**
     * Envía el trabajo únicamente por la conexión Padre ([BluetoothImpresoraManager]).
     */
    private suspend fun enviarConTurnos(
        mac: String,
        trabajo: ByteArray,
        etiquetaLog: String,
        tipoOperacion: String = "venta"
    ): Destino {
        val nombre = ImpresionPrefs.estadoFlow.value.nombre.ifBlank {
            ImpresionPrefs.impresoraNombre.ifBlank { "tu impresora" }
        }
        var ultimo = ""
        repeat(3) { intento ->
            when (val r = BluetoothImpresoraManager.imprimir(mac, trabajo)) {
                is BluetoothImpresoraManager.ResultadoImpresion.Ok -> {
                    Log.i(TAG, "$etiquetaLog OK en $mac")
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
            else "Se perdió la conexión con $nombre. Revisa que esté encendida y con papel. $sufijoGuardado."
        )
    }
}
