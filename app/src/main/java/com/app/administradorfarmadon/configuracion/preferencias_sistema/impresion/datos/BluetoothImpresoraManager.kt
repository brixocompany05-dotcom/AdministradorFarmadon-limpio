package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Build
import android.util.Log
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CandidatoImpresoraBt
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.DetectorImpresoraBluetooth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.UUID

/**
 * ÚNICA puerta de hardware y Conexión Padre para la impresora térmica de la caja (R4, R5.1, R25).
 *
 * Contrato Padre:
 * - Toda impresión de la aplicación (tickets, notas de crédito, cierres de caja y etiquetas 50x30)
 *   viaja por esta única conexión Padre.
 * - Mientras la aplicación está abierta en primer plano (`enPrimerPlano == true`), mantiene el
 *   enlace Bluetooth (`socketActivo`) vigilado en tiempo real: si la impresora se apaga o pierde
 *   conexión, lo detecta al instante sin esperar a que el usuario mande a imprimir y actualiza
 *   toda la interfaz de inmediato.
 * - Cuando la tablet apaga la pantalla o pasa a segundo plano (`pausarPorSegundoPlano`), cierra
 *   intencionalmente el socket en reposo para que Android no genere falsas alertas de caída.
 */
object BluetoothImpresoraManager {

    private const val TAG = "BtImpresoraPadre"
    private val UUID_SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private const val TIMEOUT_MS = 6_000L
    private const val TIMEOUT_VERIFICACION_RAPIDA_MS = 2_200L
    private const val INTERVALO_RECONEXION_AUTO_MS = 4_000L

    /** Serie de trabajos de ESTA tablet: una tras otra, nunca montadas. */
    private val candadoLocal = Mutex()
    private val scopeMonitor = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var socketActivo: BluetoothSocket? = null

    @Volatile
    private var macSocketActivo: String = ""

    @Volatile
    private var enPrimerPlano: Boolean = true

    @Volatile
    private var cierreIntencional: Boolean = false

    private var vigilaSocketJob: Job? = null
    private var reconexionAutoJob: Job? = null

    data class DispositivoBt(val nombre: String, val mac: String, val vinculado: Boolean)

    sealed interface ResultadoImpresion {
        data object Ok : ResultadoImpresion
        /** La impresora atiende a otra caja ahora mismo: reintentar por turnos. */
        data class Ocupada(val detalle: String) : ResultadoImpresion
        /** Todo lo demás con causa real para mostrar (R3, R19). */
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

    /**
     * Impresoras ya emparejadas a nivel Android (filtrando celulares, audífonos, parlantes,
     * televisores, teclados y lectores de barras para mostrar únicamente impresoras).
     */
    @SuppressLint("MissingPermission")
    fun vinculados(context: Context): List<DispositivoBt> {
        return try {
            candidatosVinculados(context)
                .filter { DetectorImpresoraBluetooth.esCandidatoMostrableEnBusqueda(it) }
                .map { DispositivoBt(it.nombre, it.mac, true) }
        } catch (se: SecurityException) {
            Log.w(TAG, "Sin permiso BT para listar: ${se.message}")
            emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo listar vinculados: ${e.message}")
            emptyList()
        }
    }

    /**
     * Lista los dispositivos vinculados en Android enriquecidos con su clase mayor Bluetooth
     * para que [DetectorImpresoraBluetooth] identifique impresoras térmicas de forma automática.
     */
    @SuppressLint("MissingPermission")
    fun candidatosVinculados(context: Context): List<CandidatoImpresoraBt> {
        return try {
            val adapter = adaptador(context) ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()
            adapter.bondedDevices
                ?.mapNotNull { aCandidatoBt(context, it) }
                ?.sortedBy { it.nombre.lowercase() }
                ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun aCandidatoBt(context: Context, device: BluetoothDevice): CandidatoImpresoraBt? {
        return try {
            val mac = device.address?.trim()?.uppercase().orEmpty()
            if (mac.isBlank()) return null
            val major = try { device.bluetoothClass?.majorDeviceClass ?: -1 } catch (_: Exception) { -1 }
            val vinculado = try { device.bondState == BluetoothDevice.BOND_BONDED } catch (_: Exception) { true }
            CandidatoImpresoraBt(
                nombre = nombreLimpio(device),
                mac = mac,
                majorDeviceClass = major,
                vinculado = vinculado
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Imprime directamente sobre la única impresora activa del Padre ([ImpresionPrefs.impresoraMac]).
     */
    suspend fun imprimirEnPadre(trabajo: ByteArray): ResultadoImpresion {
        val macPadre = ImpresionPrefs.impresoraMac.trim().uppercase()
        return imprimir(macPadre, trabajo)
    }

    /**
     * Envía un trabajo completo por la Conexión Padre a la MAC indicada.
     * Reutiliza el socket activo si ya está conectado, o lo abre y mantiene vigilado;
     * actualiza en tiempo real el estado global en [ImpresionPrefs].
     */
    @SuppressLint("MissingPermission")
    suspend fun imprimir(mac: String, trabajo: ByteArray): ResultadoImpresion =
        candadoLocal.withLock {
            val macLimpia = mac.trim().uppercase()
            if (macLimpia.isBlank()) {
                return ResultadoImpresion.Fallo("Esta caja aún no tiene impresora conectada.")
            }
            if (trabajo.isEmpty()) {
                return ResultadoImpresion.Fallo("No hay nada que imprimir.")
            }
            return withContext(Dispatchers.IO) {
                try {
                    val adapter = adaptadorNuloSiFalla()
                        ?: return@withContext ResultadoImpresion.Fallo(
                            "Esta tablet no tiene Bluetooth disponible."
                        )
                    if (!adapter.isEnabled) {
                        cerrarSocketInterno(intencional = true)
                        val msg = "El Bluetooth está apagado. Enciéndelo para imprimir."
                        ImpresionPrefs.registrarConexionPerdida(macLimpia, msg)
                        return@withContext ResultadoImpresion.Fallo(msg)
                    }

                    try { adapter.cancelDiscovery() } catch (_: Exception) {}

                    // 1. Si ya tenemos el socket Padre abierto con esta impresora, intentamos enviar directo.
                    val existente = socketActivo
                    if (existente != null && existente.isConnected && macSocketActivo == macLimpia) {
                        val enviadoEnVivo = try {
                            withTimeout(TIMEOUT_MS) {
                                existente.outputStream.write(trabajo)
                                existente.outputStream.flush()
                            }
                            true
                        } catch (_: Exception) {
                            cerrarSocketInterno(intencional = true)
                            false
                        }
                        if (enviadoEnVivo) {
                            ImpresionPrefs.registrarConexionExitosa(macLimpia)
                            return@withContext ResultadoImpresion.Ok
                        }
                    } else if (existente != null && macSocketActivo != macLimpia) {
                        cerrarSocketInterno(intencional = true)
                    }

                    // 2. Abrimos la conexión Padre con la impresora para enviar el trabajo.
                    val device: BluetoothDevice = try {
                        adapter.getRemoteDevice(macLimpia)
                    } catch (e: Exception) {
                        Log.w(TAG, "MAC inválida $macLimpia: ${e.message}", e)
                        val msg = "Esa impresora ya no existe. Elige otra en Configuración."
                        ImpresionPrefs.registrarConexionPerdida(macLimpia, msg)
                        return@withContext ResultadoImpresion.Fallo(msg, e)
                    }

                    val nuevoSocket = device.createRfcommSocketToServiceRecord(UUID_SPP)
                    try {
                        withTimeout(TIMEOUT_MS) { nuevoSocket.connect() }
                    } catch (e: Exception) {
                        try { nuevoSocket.close() } catch (_: Exception) {}
                        Log.w(TAG, "Conexión rechazada/timeout con $macLimpia: ${e.message}")
                        val clasificado = clasificarFalloConexion(e)
                        if (clasificado is ResultadoImpresion.Fallo) {
                            ImpresionPrefs.registrarConexionPerdida(macLimpia, clasificado.mensajeHumano)
                            iniciarReconexionAutomaticaEnPrimerPlano(macLimpia)
                        }
                        return@withContext clasificado
                    }

                    try {
                        withTimeout(TIMEOUT_MS) {
                            nuevoSocket.outputStream.write(trabajo)
                            nuevoSocket.outputStream.flush()
                        }
                    } catch (e: Exception) {
                        try { nuevoSocket.close() } catch (_: Exception) {}
                        Log.w(TAG, "Envío interrumpido a $macLimpia: ${e.message}", e)
                        val msg = "Se cortó la conexión con la impresora a mitad del envío. Revisa papel y que siga encendida."
                        ImpresionPrefs.registrarConexionPerdida(macLimpia, msg)
                        iniciarReconexionAutomaticaEnPrimerPlano(macLimpia)
                        return@withContext ResultadoImpresion.Fallo(msg, e)
                    }

                    fijarSocketVivo(nuevoSocket, macLimpia)
                    ImpresionPrefs.registrarConexionExitosa(macLimpia)
                    Log.i(TAG, "Trabajo OK en conexión Padre $macLimpia (${trabajo.size} bytes)")
                    ResultadoImpresion.Ok
                } catch (se: SecurityException) {
                    Log.w(TAG, "Sin permiso BT al imprimir: ${se.message}")
                    val msg = "Falta el permiso de Bluetooth. Actívalo para imprimir."
                    ImpresionPrefs.registrarConexionPerdida(macLimpia, msg)
                    ResultadoImpresion.Fallo(msg, se)
                } catch (e: Exception) {
                    Log.e(TAG, "Fallo BT inesperado: ${e.message}", e)
                    val clasificado = clasificarFalloConexion(e)
                    if (clasificado is ResultadoImpresion.Fallo) {
                        ImpresionPrefs.registrarConexionPerdida(macLimpia, clasificado.mensajeHumano)
                        iniciarReconexionAutomaticaEnPrimerPlano(macLimpia)
                    }
                    clasificado
                }
            }
        }

    /**
     * Verifica si la impresora responde y deja establecida la conexión Padre.
     */
    suspend fun validarListaParaUsar(mac: String): ResultadoImpresion {
        return imprimir(mac, byteArrayOf(0x1B, 0x40))
    }

    /**
     * Reconecta activamente la impresora del Padre (usado al tocar "Reconectar"
     * en el banner global de conexión perdida o en Configuración).
     */
    suspend fun reconectarPadre(mac: String): ResultadoImpresion {
        return validarListaParaUsar(mac)
    }

    /**
     * Pausa limpiamente la conexión activa cuando el usuario cierra la tapa de la tablet
     * o pasa la app a segundo plano (`onStop`), evitando falsas alarmas de desconexión.
     */
    fun pausarPorSegundoPlano() {
        enPrimerPlano = false
        cierreIntencional = true
        vigilaSocketJob?.cancel()
        vigilaSocketJob = null
        reconexionAutoJob?.cancel()
        reconexionAutoJob = null
        cerrarSocketInterno(intencional = true)
    }

    /**
     * Reanuda la vigilancia de la impresora cuando la app está visible en primer plano (`onStart`).
     */
    fun reanudarEnPrimerPlano(mac: String) {
        enPrimerPlano = true
        cierreIntencional = false
        val macLimpia = mac.trim().uppercase()
        if (macLimpia.isNotBlank()) {
            asegurarConexionVivaEnPrimerPlano(macLimpia)
        }
    }

    /**
     * Asegura que, mientras la pantalla está abierta (`enPrimerPlano == true`), exista enlace
     * real con la impresora asignada. Si la impresora está apagada o se desconectó, actualiza
     * el estado de inmediato sin esperar a que el usuario intente imprimir.
     */
    @SuppressLint("MissingPermission")
    fun asegurarConexionVivaEnPrimerPlano(mac: String) {
        val macLimpia = mac.trim().uppercase()
        if (macLimpia.isBlank() || !enPrimerPlano) return
        val existente = socketActivo
        if (existente != null && existente.isConnected && macSocketActivo == macLimpia) {
            ImpresionPrefs.registrarConexionExitosa(macLimpia)
            return
        }
        scopeMonitor.launch {
            candadoLocal.withLock {
                if (!enPrimerPlano || !ImpresionPrefs.impresoraMac.equals(macLimpia, ignoreCase = true)) {
                    return@withLock
                }
                val actual = socketActivo
                if (actual != null && actual.isConnected && macSocketActivo == macLimpia) {
                    ImpresionPrefs.registrarConexionExitosa(macLimpia)
                    return@withLock
                }
                val adapter = adaptadorNuloSiFalla() ?: return@withLock
                if (!adapter.isEnabled) {
                    ImpresionPrefs.sincronizarEstadoConSistema()
                    return@withLock
                }
                var s: BluetoothSocket? = null
                try {
                    if (! adapter.isDiscovering) {
                        try { adapter.cancelDiscovery() } catch (_: Exception) {}
                    }
                    val dev = adapter.getRemoteDevice(macLimpia)
                    s = dev.createRfcommSocketToServiceRecord(UUID_SPP)
                    withTimeout(TIMEOUT_VERIFICACION_RAPIDA_MS) { s.connect() }
                    fijarSocketVivo(s, macLimpia)
                    ImpresionPrefs.registrarConexionExitosa(macLimpia)
                } catch (_: Exception) {
                    try { s?.close() } catch (_: Exception) {}
                    if (enPrimerPlano && ImpresionPrefs.impresoraMac.equals(macLimpia, ignoreCase = true)) {
                        val nombre = ImpresionPrefs.impresoraNombre.ifBlank { "la impresora" }
                        ImpresionPrefs.registrarConexionPerdida(
                            macLimpia,
                            "Se perdió la conexión con $nombre (apagada o sin señal). Enciéndela para imprimir."
                        )
                        iniciarReconexionAutomaticaEnPrimerPlano(macLimpia)
                    }
                }
            }
        }
    }

    /**
     * Cuando se corta el enlace ACL o el socket en vivo mientras la app está abierta:
     * comprueba al instante si la impresora sigue encendida; si se apagó o desconectó,
     * actualiza inmediatamente el estado a `CONEXION_PERDIDA` sin esperar a imprimir.
     */
    @SuppressLint("MissingPermission")
    fun verificarTrasCorteEnVivo(mac: String) {
        val macLimpia = mac.trim().uppercase()
        if (macLimpia.isBlank() || !enPrimerPlano || cierreIntencional) return
        scopeMonitor.launch {
            delay(350L)
            if (!enPrimerPlano || cierreIntencional || !ImpresionPrefs.impresoraMac.equals(macLimpia, ignoreCase = true)) {
                return@launch
            }
            candadoLocal.withLock {
                if (!enPrimerPlano || cierreIntencional) return@withLock
                if (macSocketActivo == macLimpia) {
                    cerrarSocketInterno(intencional = true)
                }
                val adapter = adaptadorNuloSiFalla() ?: return@withLock
                if (!adapter.isEnabled) {
                    ImpresionPrefs.sincronizarEstadoConSistema()
                    return@withLock
                }
                var pruebaSocket: BluetoothSocket? = null
                try {
                    if (!adapter.isDiscovering) {
                        try { adapter.cancelDiscovery() } catch (_: Exception) {}
                    }
                    val dev = adapter.getRemoteDevice(macLimpia)
                    pruebaSocket = dev.createRfcommSocketToServiceRecord(UUID_SPP)
                    withTimeout(TIMEOUT_VERIFICACION_RAPIDA_MS) { pruebaSocket.connect() }
                    fijarSocketVivo(pruebaSocket, macLimpia)
                    ImpresionPrefs.registrarConexionExitosa(macLimpia)
                } catch (_: Exception) {
                    try { pruebaSocket?.close() } catch (_: Exception) {}
                    if (enPrimerPlano && ImpresionPrefs.impresoraMac.equals(macLimpia, ignoreCase = true)) {
                        val nombre = ImpresionPrefs.impresoraNombre.ifBlank { "la impresora" }
                        ImpresionPrefs.registrarConexionPerdida(
                            macLimpia,
                            "Se perdió la conexión con $nombre (apagada o desconectada). Enciéndela para reconectar."
                        )
                        iniciarReconexionAutomaticaEnPrimerPlano(macLimpia)
                    }
                }
            }
        }
    }

    private fun fijarSocketVivo(socket: BluetoothSocket, mac: String) {
        cierreIntencional = false
        socketActivo = socket
        macSocketActivo = mac
        reconexionAutoJob?.cancel()
        reconexionAutoJob = null
        iniciarVigilaSocket(socket, mac)
    }

    /**
     * Escucha en tiempo real el stream del socket activo: en el instante en que la impresora
     * se apaga físicamente o pierde enlace Bluetooth, `read()` lanza `IOException` y dispara
     * la actualización inmediata del estado en pantalla.
     */
    private fun iniciarVigilaSocket(socket: BluetoothSocket, mac: String) {
        vigilaSocketJob?.cancel()
        vigilaSocketJob = scopeMonitor.launch {
            val buf = ByteArray(16)
            try {
                val input = socket.inputStream
                while (isActive && enPrimerPlano && socketActivo === socket && socket.isConnected) {
                    val leidos = input.read(buf)
                    if (leidos < 0) break
                }
            } catch (_: Exception) {
                // El enlace RFCOMM se cerró
            }
            if (enPrimerPlano && !cierreIntencional && socketActivo === socket) {
                verificarTrasCorteEnVivo(mac)
            }
        }
    }

    /**
     * Mientras la impresora está en `CONEXION_PERDIDA` y la app está en primer plano,
     * intenta reconectar cada pocos segundos para que, apenas el usuario encienda la impresora,
     * el estado pase a `CONECTADA` automáticamente sin esperar.
     */
    private fun iniciarReconexionAutomaticaEnPrimerPlano(mac: String) {
        if (reconexionAutoJob?.isActive == true) return
        reconexionAutoJob = scopeMonitor.launch {
            while (isActive && enPrimerPlano && ImpresionPrefs.impresoraMac.equals(mac, ignoreCase = true)) {
                delay(INTERVALO_RECONEXION_AUTO_MS)
                if (!enPrimerPlano || !ImpresionPrefs.impresoraMac.equals(mac, ignoreCase = true)) break
                val conectado = socketActivo?.isConnected == true && macSocketActivo.equals(mac, ignoreCase = true)
                if (conectado) break
                val adapter = adaptadorNuloSiFalla()
                if (adapter == null || !adapter.isEnabled || adapter.isDiscovering) continue
                candadoLocal.withLock {
                    if (!enPrimerPlano) return@withLock
                    var s: BluetoothSocket? = null
                    try {
                        val dev = adapter.getRemoteDevice(mac)
                        s = dev.createRfcommSocketToServiceRecord(UUID_SPP)
                        withTimeout(TIMEOUT_VERIFICACION_RAPIDA_MS) { s.connect() }
                        fijarSocketVivo(s, mac)
                        ImpresionPrefs.registrarConexionExitosa(mac)
                    } catch (_: Exception) {
                        try { s?.close() } catch (_: Exception) {}
                    }
                }
            }
        }
    }

    /**
     * Cierra el socket interno de forma intencional (al liberar impresora o cambiarla).
     */
    fun cerrarConexionActiva(mac: String = "") {
        if (mac.isBlank() || macSocketActivo.equals(mac.trim(), ignoreCase = true)) {
            reconexionAutoJob?.cancel()
            reconexionAutoJob = null
            cerrarSocketInterno(intencional = true)
        }
    }

    private fun cerrarSocketInterno(intencional: Boolean = true) {
        if (intencional) {
            cierreIntencional = true
        }
        vigilaSocketJob?.cancel()
        vigilaSocketJob = null
        val viejo = socketActivo
        socketActivo = null
        macSocketActivo = ""
        try { viejo?.close() } catch (_: Exception) {}
    }

    private fun adaptadorNuloSiFalla(): BluetoothAdapter? =
        try {
            @Suppress("DEPRECATION")
            BluetoothAdapter.getDefaultAdapter()
        } catch (_: Exception) { null }

    private fun clasificarFalloConexion(e: Throwable): ResultadoImpresion {
        val msg = (e.message ?: "").lowercase()
        val nombre = ImpresionPrefs.impresoraNombre.ifBlank { "la impresora" }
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
                "Se perdió la conexión con $nombre. Revisa que esté encendida, con papel y a menos de 3 metros.",
                e
            )
        }
        if (e is IOException && (msg.contains("timeout") || msg.contains("timed out"))) {
            return ResultadoImpresion.Fallo(
                "Se perdió la conexión con $nombre (apagada o fuera de alcance). Enciéndela y reintenta.",
                e
            )
        }
        if (msg.contains("no such device") || msg.contains("not found") || msg.contains("unable to connect")) {
            return ResultadoImpresion.Fallo(
                "Se perdió la conexión con $nombre. Acércala a menos de 3 metros y revisa que esté encendida.",
                e
            )
        }
        return ResultadoImpresion.Fallo(
            "Se perdió la conexión con $nombre: ${e.message ?: "sin respuesta Bluetooth"}. Revisa que esté encendida.",
            e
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

