package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.UUID

/**
 * ÚNICA puerta de hardware para la impresora térmica de la caja (R4/R6).
 *
 * Contrato:
 * - Una impresora por tablet, un trabajo entero por conexión (abrir → mandar
 *   todo + corte → cerrar, ~3-5 seg). Sin conexiones permanentes.
 * - Si la impresora está ocupada por otra caja, el segundo recibe rechazo del
 *   propio Bluetooth y este manager lo traduce a [ResultadoImpresion.Ocupada].
 * - Nunca deja sockets colgados ni bucles: un intento, un timeout, un cierre.
 */
object BluetoothImpresoraManager {

    private const val TAG = "BtImpresora"
    private val UUID_SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private const val TIMEOUT_MS = 6_000L

    /** Serie de trabajos de ESTA tablet: una tras otra, nunca montadas. */
    private val candadoLocal = Mutex()

    data class DispositivoBt(val nombre: String, val mac: String, val vinculado: Boolean)

    sealed interface ResultadoImpresion {
        data object Ok : ResultadoImpresion
        /** La impresora atiende a otra caja ahora mismo: reintentar por turnos. */
        data class Ocupada(val detalle: String) : ResultadoImpresion
        /** Todo lo demás con causa real para mostrar (R9). */
        data class Fallo(val mensajeHumano: String, val causa: Throwable? = null) : ResultadoImpresion
    }

    fun hayBluetooth(context: Context): Boolean = adaptador(context) != null

    fun bluetoothEncendido(context: Context): Boolean =
        try { adaptador(context)?.isEnabled == true } catch (_: Exception) { false }

    fun adaptador(context: Context): BluetoothAdapter? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val mgr = context.applicationContext.getSystemService(BluetoothManager::class.java)
                @Suppress("DEPRECATION")
                mgr?.adapter ?: BluetoothAdapter.getDefaultAdapter()
            } else {
                @Suppress("DEPRECATION")
                BluetoothAdapter.getDefaultAdapter()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Sin adaptador BT: ${e.message}")
            null
        }
    }

    /** Equipos ya emparejados a nivel Android (sin descubrir, sin espera). */
    @SuppressLint("MissingPermission")
    fun vinculados(context: Context): List<DispositivoBt> {
        return try {
            val adapter = adaptador(context) ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()
            adapter.bondedDevices
                ?.map { DispositivoBt(nombreLimpio(it), it.address?.uppercase() ?: "", true) }
                ?.filter { it.mac.isNotBlank() }
                ?.sortedBy { it.nombre.lowercase() }
                ?: emptyList()
        } catch (se: SecurityException) {
            Log.w(TAG, "Sin permiso BT para listar: ${se.message}")
            emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo listar vinculados: ${e.message}")
            emptyList()
        }
    }

    /**
     * Envía UN trabajo entero a la MAC indicada. El trabajo debe venir ya
     * cerrado con corte (los builders lo garantizan).
     */
    suspend fun imprimir(mac: String, trabajo: ByteArray): ResultadoImpresion =
        candadoLocal.withLock {
            val macLimpia = mac.trim().uppercase()
            if (macLimpia.isBlank()) {
                return ResultadoImpresion.Fallo("Esta caja aún no tiene impresora. Busca una en Configuración.")
            }
            if (trabajo.isEmpty()) {
                return ResultadoImpresion.Fallo("No hay nada que imprimir.")
            }
            return withContext(Dispatchers.IO) {
                var socket: android.bluetooth.BluetoothSocket? = null
                try {
                    val adapter = adaptadorNuloSiFalla()
                        ?: return@withContext ResultadoImpresion.Fallo(
                            "Esta tablet no tiene Bluetooth disponible."
                        )
                    if (!adapter.isEnabled) {
                        return@withContext ResultadoImpresion.Fallo(
                            "El Bluetooth está apagado. Enciéndelo para imprimir."
                        )
                    }
                    val device: BluetoothDevice = try {
                        adapter.getRemoteDevice(macLimpia)
                    } catch (e: Exception) {
                        Log.w(TAG, "MAC inválida $macLimpia: ${e.message}", e)
                        return@withContext ResultadoImpresion.Fallo(
                            "Esa impresora ya no existe. Elige otra en Configuración.", e
                        )
                    }
                    // No descubrir mientras se conecta: corta la conexión.
                    try { adapter.cancelDiscovery() } catch (_: Exception) {}

                    socket = device.createRfcommSocketToServiceRecord(UUID_SPP)
                    try {
                        withTimeout(TIMEOUT_MS) { socket.connect() }
                    } catch (e: Exception) {
                        Log.w(TAG, "Conexión rechazada/timeout con $macLimpia: ${e.message}")
                        return@withContext clasificarFalloConexion(e)
                    }
                    try {
                        withTimeout(TIMEOUT_MS) {
                            socket.outputStream.write(trabajo)
                            socket.outputStream.flush()
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Envío interrumpido a $macLimpia: ${e.message}", e)
                        return@withContext ResultadoImpresion.Fallo(
                            "Se cortó a mitad del ticket. Revisa papel y vuelve a imprimir entero.",
                            e
                        )
                    }
                    Log.i(TAG, "Trabajo OK en $macLimpia (${trabajo.size} bytes)")
                    ResultadoImpresion.Ok
                } catch (se: SecurityException) {
                    Log.w(TAG, "Sin permiso BT al imprimir: ${se.message}")
                    ResultadoImpresion.Fallo(
                        "Falta el permiso de Bluetooth. Actívalo para imprimir.", se
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Fallo BT inesperado: ${e.message}", e)
                    clasificarFalloConexion(e)
                } finally {
                    try { socket?.close() } catch (_: Exception) {}
                }
            }
        }

    /**
     * Validación al momento de "Usar en esta caja": conectar = lista.
     * No deja guardada una impresora que no responde. Sin botones de prueba.
     */
    suspend fun validarListaParaUsar(mac: String): ResultadoImpresion {
        // INIT basta: si conecta y acepta bytes, atiende ESC/POS estándar.
        return imprimir(mac, byteArrayOf(0x1B, 0x40))
    }

    private fun adaptadorNuloSiFalla(): BluetoothAdapter? =
        try {
            @Suppress("DEPRECATION")
            BluetoothAdapter.getDefaultAdapter()
        } catch (_: Exception) { null }

    private fun clasificarFalloConexion(e: Throwable): ResultadoImpresion {
        val msg = (e.message ?: "").lowercase()
        // Ocupada REAL: el firmware rechaza porque atiende a otra caja.
        // OJO: "socket might closed / service discovery failed / read failed"
        // NO es ocupada: es apagada, lejos o sin emparejar. Decir "ocupada"
        // ahí deja a la persona esperando en vano (R3).
        if (msg.contains("busy") || msg.contains("rejected") || msg.contains("refused") ||
            msg.contains("in use")
        ) {
            return ResultadoImpresion.Ocupada(
                "Está imprimiendo otra caja ahora mismo. Espera unos segundos y reintenta."
            )
        }
        if (msg.contains("socket might closed") || msg.contains("service discovery failed") ||
            msg.contains("read failed") || msg.contains("connection reset")
        ) {
            return ResultadoImpresion.Fallo(
                "No responde. Revisa que esté encendida con papel, a menos de 3 metros " +
                    "y emparejada en Ajustes Bluetooth de la tablet. Luego reintenta.", e
            )
        }
        if (e is IOException && (msg.contains("timeout") || msg.contains("timed out"))) {
            return ResultadoImpresion.Fallo(
                "La impresora está apagada o lejos. Revisa luz y papel y reintenta.", e
            )
        }
        if (msg.contains("no such device") || msg.contains("not found") || msg.contains("unable to connect")) {
            return ResultadoImpresion.Fallo(
                "No responde. Acércala a menos de 3 metros, revisa que esté encendida " +
                    "y emparejada en Ajustes Bluetooth de la tablet. Luego reintenta.", e
            )
        }
        return ResultadoImpresion.Fallo(
            "No se pudo imprimir: ${e.message ?: "falla de conexión"}. Revisa papel y reintenta.", e
        )
    }

    @SuppressLint("MissingPermission")
    private fun nombreLimpio(device: BluetoothDevice): String {
        return try {
            val n = device.name?.trim().orEmpty()
            if (n.isNotBlank()) n else "Impresora ${device.address?.takeLast(5).orEmpty()}"
        } catch (_: Exception) {
            "Impresora Bluetooth"
        }
    }
}
