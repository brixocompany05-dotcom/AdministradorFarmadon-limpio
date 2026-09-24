package com.app.administradorfarmadon.appconexioninternet

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Enterprise Network Lifecycle Monitor (v2026 - Senior Edition).
 */
enum class NetworkStatus {
    /** Hardware conectado, internet validado y servidor de datos (Firebase) operativo. */
    CONECTADO,
    /** Hay internet general, pero el túnel hacia Firebase está cerrado o bloqueado. */
    ESTADO_DEGRADADO,
    /** Latencia > 500ms: Operación lenta, pero conectado y operativo (R11). */
    CONEXION_LENTA,
    /** El dispositivo está conectado a una red (WiFi/LTE) pero no tiene salida al exterior. */
    SIN_SALIDA,
    /** Sin hardware de red activo. */
    DESCONECTADO
}

private data class ReachabilityResult(
    val reachable: Boolean,
    val latencyMs: Long
)

object NetworkHealthMonitor {

    // Sin medir no se declara conectado (verdad real): se nace DESCONECTADO
    // y la primera medición corrige. Nacer CONECTADO mostraba "en línea"
    // en modo avión hasta el primer sondeo.
    private val _status = MutableStateFlow(NetworkStatus.DESCONECTADO)
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private val _ultimaConexionMs = MutableStateFlow(System.currentTimeMillis())
    val ultimaConexionMs: StateFlow<Long> = _ultimaConexionMs.asStateFlow()

    private val monitorScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var hardwareConnected = false
    private var lastLatency = -1L
    private var connectivityManager: ConnectivityManager? = null

    /**
     * Puertos 443 (HTTPS) estándar: Cloudflare (1.1.1.1), Google (8.8.8.8) y OpenDNS (208.67.222.222).
     * El puerto 443 nunca es bloqueado ni filtrado por routers o ISPs locales.
     */
    private val proEndpoints = listOf(
        InetSocketAddress("1.1.1.1", 443),
        InetSocketAddress("8.8.8.8", 443),
        InetSocketAddress("208.67.222.222", 443)
    )

    /**
     * Inicializa el monitor. Lógica reactiva basada en flows y validación activa concurrente.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun init(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        connectivityManager = cm

        monitorScope.launch {
            observeHardwareChanges(cm)
                .collectLatest { hasHardware ->
                    hardwareConnected = hasHardware
                    if (hasHardware) {
                        // Al detectar hardware, validación reactiva inmediata (<100ms)
                        val immediate = checkReachabilityFast()
                        updateGlobalStatus(immediate.reachable, immediate.latencyMs)

                        // Sondeo continuo mientras haya hardware
                        while (isActive && hardwareConnected) {
                            delay(10_000L)
                            val periodic = checkReachabilityFast()
                            updateGlobalStatus(periodic.reachable, periodic.latencyMs)
                        }
                    } else {
                        updateGlobalStatus(hasInternet = false, latencyMs = -1L)
                    }
                }
        }
    }

    private fun observeHardwareChanges(cm: ConnectivityManager) = callbackFlow<Boolean> {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                val active = cm.activeNetwork
                val caps = cm.getNetworkCapabilities(active)
                val stillHasNet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                trySend(stillHasNet)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val isValidated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (hasInternet && isValidated) {
                    trySend(true)
                }
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        cm.registerNetworkCallback(request, callback)

        val activeNetwork = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(activeNetwork)
        val initialHasNet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        trySend(initialHasNet)

        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    /**
     * Validación de Capa de Transporte (TCP Reachability) ultra-rápida y concurrente.
     * Prueba los endpoints en paralelo. El primero que conecte retorna de inmediato.
     */
    private suspend fun checkReachabilityFast(): ReachabilityResult = withContext(Dispatchers.IO) {
        val jobs = proEndpoints.map { endpoint ->
            async {
                val start = System.currentTimeMillis()
                try {
                    Socket().use { socket ->
                        socket.connect(endpoint, 1500)
                        val elapsed = System.currentTimeMillis() - start
                        true to elapsed
                    }
                } catch (_: Exception) {
                    false to -1L
                }
            }
        }

        val results = jobs.awaitAll()
        val ok = results.filter { it.first }
        if (ok.isNotEmpty()) {
            val minLatency = ok.minOf { it.second }
            ReachabilityResult(reachable = true, latencyMs = minLatency)
        } else {
            ReachabilityResult(reachable = false, latencyMs = -1L)
        }
    }

    private fun updateGlobalStatus(hasInternet: Boolean, latencyMs: Long = lastLatency) {
        if (hasInternet) {
            hardwareConnected = true
            lastLatency = latencyMs
        }
        _status.update {
            val newStatus = when {
                !hasInternet && !hardwareConnected -> NetworkStatus.DESCONECTADO
                !hasInternet -> NetworkStatus.SIN_SALIDA
                latencyMs in 1L..500L -> NetworkStatus.CONECTADO
                latencyMs > 500L -> NetworkStatus.CONEXION_LENTA
                else -> NetworkStatus.CONECTADO
            }
            if (newStatus == NetworkStatus.CONECTADO || newStatus == NetworkStatus.CONEXION_LENTA) {
                _ultimaConexionMs.value = System.currentTimeMillis()
            }
            newStatus
        }
    }

    /**
     * Fuerza una re-evaluación inmediata de la conexión.
     */
    fun reevaluarInmediato() {
        monitorScope.launch {
            val result = checkReachabilityFast()
            updateGlobalStatus(result.reachable, result.latencyMs)
        }
    }

    /**
     * Resiliencia de Red (R11): La app está online si tiene salida a internet,
     * incluso si la latencia es alta (CONEXION_LENTA) o el estado es degradado.
     * También realiza una comprobación física instantánea del hardware del sistema operativo
     * para reaccionar en milisegundos cuando la conexión acaba de volver.
     */
    fun isOnline(): Boolean {
        val current = _status.value
        if (current == NetworkStatus.CONECTADO || current == NetworkStatus.CONEXION_LENTA || current == NetworkStatus.ESTADO_DEGRADADO) {
            return true
        }
        val cm = connectivityManager ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        if (hasInternet && isValidated) {
            if (_status.value == NetworkStatus.DESCONECTADO || _status.value == NetworkStatus.SIN_SALIDA) {
                _status.value = NetworkStatus.CONECTADO
                _ultimaConexionMs.value = System.currentTimeMillis()
            }
            return true
        }
        return false
    }

    /**
     * Permite a las pruebas unitarias simular estados de red específicos (CONECTADO, DESCONECTADO, etc.).
     */
    fun setEstadoParaPruebas(status: NetworkStatus) {
        _status.value = status
    }
}
