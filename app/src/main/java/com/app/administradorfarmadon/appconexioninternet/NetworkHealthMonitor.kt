package com.app.administradorfarmadon.appconexioninternet

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Estados reales de conectividad de la terminal (Modelo Padre-Hijos R25).
 *
 * Centraliza en un solo lugar qué significa tener salida real a internet, estar sin
 * conexión o tener conexión lenta, para que ninguna pantalla o validador invente reglas sueltas.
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
    DESCONECTADO;

    /**
     * `true` si existe salida real a internet (incluso si la red está lenta o degradada).
     * Con conexión lenta o degradada se intenta la operación y Firebase decide (R11).
     */
    val tieneSalidaInternet: Boolean
        get() = this == CONECTADO || this == CONEXION_LENTA || this == ESTADO_DEGRADADO

    /** `true` únicamente cuando está confirmado que no hay salida a internet (`DESCONECTADO` o `SIN_SALIDA`). */
    val sinConexionReal: Boolean
        get() = !tieneSalidaInternet

    /** `true` cuando hay conexión operativa pero con alta latencia (> 500 ms). */
    val esConexionLenta: Boolean
        get() = this == CONEXION_LENTA
}

/**
 * Contrato inmutable Padre (SSOT R25) del estado de conexión a internet de la terminal.
 *
 * Todas las pantallas, banners y validadores de Farmadon leen esta única verdad desde
 * [NetworkHealthMonitor.estadoFlow], sin formatear horas ni redactar mensajes por separado.
 */
data class EstadoConexionInternet(
    val status: NetworkStatus = NetworkStatus.DESCONECTADO,
    val ultimaConexionMs: Long = System.currentTimeMillis(),
    val latenciaMs: Long = -1L
) {
    /** `true` si la terminal cuenta con salida real a internet. */
    val tieneSalidaInternet: Boolean
        get() = status.tieneSalidaInternet

    /** `true` si la terminal no tiene internet (`DESCONECTADO` o `SIN_SALIDA`). */
    val sinConexionReal: Boolean
        get() = status.sinConexionReal

    /** `true` si la conexión está operativa pero responde con lentitud. */
    val esConexionLenta: Boolean
        get() = status.esConexionLenta

    /** El banner superior global solo se muestra cuando realmente no hay conexión a internet. */
    val mostrarBannerGlobal: Boolean
        get() = sinConexionReal

    /** Hora legible ("HH:mm") de la última conexión confirmada. */
    val horaUltimaConexion: String
        get() {
            val ms = if (ultimaConexionMs > 0L) ultimaConexionMs else System.currentTimeMillis()
            return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
        }

    /** Texto canónico del banner superior global cuando se pierde la conexión. */
    val textoBannerGlobal: String
        get() = when (status) {
            NetworkStatus.DESCONECTADO ->
                "Sin conexión — datos de $horaUltimaConexion, no son actuales"
            NetworkStatus.SIN_SALIDA ->
                "Con wifi pero sin megas — datos de $horaUltimaConexion"
            else -> ""
        }

    /** Título canónico para la pantalla de espera de conexión al iniciar la aplicación. */
    val tituloPantallaSinConexion: String
        get() = when (status) {
            NetworkStatus.SIN_SALIDA -> "Sin internet en tu tablet"
            else -> "Sin conexión a internet"
        }

    /** Mensaje canónico: una sola línea serena bajo el título (sin párrafos). */
    val mensajePantallaSinConexion: String
        get() = when (status) {
            NetworkStatus.SIN_SALIDA ->
                "Hay wifi, pero internet no responde."
            else ->
                "Revisa el wifi o los datos de la tablet."
        }
}

private data class ReachabilityResult(
    val reachable: Boolean,
    val latencyMs: Long
)

/**
 * Única Clase Padre (SSOT R25) de conexión a internet para toda la aplicación Farmadon.
 *
 * Responsabilidades centralizadas:
 * 1. Monitorear el hardware Wi-Fi/datos y validar salida real por HTTPS (puerto 443).
 * 2. Pausar sondeos cuando la tablet bloquea la pantalla o pasa a segundo plano (`notificarPrimerPlano`),
 *    evitando falsas alertas de "Sin conexión" al volver a encender la pantalla.
 * 3. Emitir el contrato único [EstadoConexionInternet] en [estadoFlow] y proveer los mensajes
 *    oficiales de conectividad para ventas, personal y pantallas globales.
 */
object NetworkHealthMonitor {

    // ── Textos canónicos de conectividad (antes dispersos en MensajesConexion) ──
    const val TITULO_SIN_CONEXION = "Sin conexión"
    const val COLA_VENTAS = "Las nuevas ventas estarán disponibles cuando se restablezca la conexión"
    const val TITULO_LENTA = "Conexión lenta"
    const val MENSAJE_LENTA =
        "La conexión está tardando más de lo habitual. Espera un momento antes de intentar nuevamente."
    const val AVISO_CONEXION_LENTA_COMPLETO = "$TITULO_LENTA. $MENSAJE_LENTA"

    /** Guía para el intento de guardado de personal bloqueado por falta de conexión. */
    fun mensajePersonalSinConexion(): String =
        "$TITULO_SIN_CONEXION. No se hizo ningún cambio: revisa el wifi e inténtalo de nuevo. Nada se perdió."

    /** Guía preventiva en vivo para el formulario de personal mientras no hay conexión. */
    fun mensajePersonalEnVivoSinConexion(): String =
        "$TITULO_SIN_CONEXION. Revisa el wifi para guardar: lo que escribas está a salvo."

    /** Regla canónica: indica si con el [estadoRed] dado se puede intentar una operación en red. */
    fun tieneSalidaInternet(estadoRed: NetworkStatus = _status.value): Boolean =
        estadoRed.tieneSalidaInternet

    // Sin medir no se declara conectado (verdad real): se nace DESCONECTADO
    // y la primera medición corrige.
    private val _status = MutableStateFlow(NetworkStatus.DESCONECTADO)
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private val _estadoFlow = MutableStateFlow(
        EstadoConexionInternet(
            status = NetworkStatus.DESCONECTADO,
            ultimaConexionMs = System.currentTimeMillis(),
            latenciaMs = -1L
        )
    )

    /** Flujo Padre único (R25) observado por el banner global y las pantallas de la app. */
    val estadoFlow: StateFlow<EstadoConexionInternet> = _estadoFlow.asStateFlow()

    /** Instantánea actual del estado Padre de conexión a internet. */
    val estadoActual: EstadoConexionInternet
        get() = _estadoFlow.value

    private val monitorScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var hardwareConnected = false
    private var lastLatency = -1L
    private var connectivityManager: ConnectivityManager? = null

    @Volatile
    private var enPrimerPlano = true

    @Volatile
    private var despertarTimestampMs = 0L

    @Volatile
    private var fallosConsecutivosSondeo = 0

    private const val GRACIA_DESPERTAR_TABLET_MS = 3_000L

    /**
     * Puertos 443 (HTTPS) estándar: Cloudflare (1.1.1.1), Google (8.8.8.8) y OpenDNS (208.67.222.222).
     * El puerto 443 nunca es bloqueado ni filtrado por routers o ISPs locales.
     */
    private val proEndpoints = listOf(
        InetSocketAddress("1.1.1.1", 443),
        InetSocketAddress("8.8.8.8", 443),
        InetSocketAddress("208.67.222.222", 443),
        // El túnel que esta app realmente usa: si Firestore responde, hay salida
        // útil aunque un sondeo genérico sea filtrado por el router/ISP.
        InetSocketAddress("firestore.googleapis.com", 443)
    )

    /**
     * Punto único de mutación del estado Padre: sincroniza [_status] y [_estadoFlow] al unísono.
     */
    private fun emitirEstadoPadre(
        nuevoStatus: NetworkStatus,
        latenciaMs: Long = lastLatency,
        actualizarHoraConexion: Boolean = nuevoStatus.tieneSalidaInternet
    ) {
        val ahora = System.currentTimeMillis()
        val ultimaMs = if (actualizarHoraConexion) ahora else _estadoFlow.value.ultimaConexionMs
        _status.value = nuevoStatus
        _estadoFlow.value = EstadoConexionInternet(
            status = nuevoStatus,
            ultimaConexionMs = ultimaMs,
            latenciaMs = latenciaMs
        )
    }

    /**
     * Inicializa el monitor Padre de red.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun init(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        connectivityManager = cm

        if (tieneRedValidadaPorSistema(cm)) {
            hardwareConnected = true
            emitirEstadoPadre(NetworkStatus.CONECTADO, latenciaMs = 50L, actualizarHoraConexion = true)
        }

        monitorScope.launch {
            observeHardwareChanges(cm)
                .collectLatest { hasHardware ->
                    hardwareConnected = hasHardware
                    if (!enPrimerPlano) {
                        // Mientras la tablet tiene la pantalla cerrada o la app está en segundo plano,
                        // Android suspende sockets y ahorra energía en Wi-Fi: no degradamos el estado
                        // ni hacemos sondeos TCP en segundo plano.
                        if (hasHardware && tieneRedValidadaPorSistema(cm)) {
                            fallosConsecutivosSondeo = 0
                            updateGlobalStatus(hasInternet = true, latencyMs = 50L)
                        }
                        return@collectLatest
                    }

                    if (hasHardware) {
                        val immediate = checkReachabilityFast()
                        updateGlobalStatus(immediate.reachable, immediate.latencyMs)

                        // Sondeo continuo únicamente mientras la pantalla esté activa en primer plano
                        while (isActive && hardwareConnected) {
                            // Sin conexión el sondeo va más seguido: la franja
                            // no debe quedarse mintiendo hasta 10s tras volver la red.
                            delay(if (_status.value.sinConexionReal) 3_000L else 10_000L)
                            if (!enPrimerPlano) continue
                            val periodic = checkReachabilityFast()
                            updateGlobalStatus(periodic.reachable, periodic.latencyMs)
                        }
                    } else {
                        // Si acaba de despertar la tablet, damos margen a que el chip Wi-Fi despierte
                        val msDesdeDespertar = System.currentTimeMillis() - despertarTimestampMs
                        if (msDesdeDespertar in 0..GRACIA_DESPERTAR_TABLET_MS) {
                            delay(GRACIA_DESPERTAR_TABLET_MS - msDesdeDespertar + 200L)
                            if (tieneHardwareRedActivo(cm)) {
                                hardwareConnected = true
                                val check = checkReachabilityFast()
                                updateGlobalStatus(check.reachable, check.latencyMs)
                                return@collectLatest
                            }
                        }
                        updateGlobalStatus(hasInternet = false, latencyMs = -1L)
                    }
                }
        }
    }

    /**
     * Notifica al monitor cuando la aplicación entra o sale de primer plano
     * (por ejemplo, al cerrar/abrir la tapa de la tablet o cambiar de aplicación).
     *
     * Evita que las restricciones de red en segundo plano o el ahorro de energía de Android
     * disparen un falso cartel de "Sin conexión" al volver a mirar la pantalla.
     */
    val estaEnPrimerPlano: Boolean
        get() = enPrimerPlano

    fun notificarPrimerPlano(activo: Boolean) {
        enPrimerPlano = activo
        if (!activo) {
            fallosConsecutivosSondeo = 0
            return
        }
        despertarTimestampMs = System.currentTimeMillis()
        fallosConsecutivosSondeo = 0
        val cm = connectivityManager ?: return
        if (tieneRedValidadaPorSistema(cm)) {
            hardwareConnected = true
            emitirEstadoPadre(NetworkStatus.CONECTADO, latenciaMs = 50L, actualizarHoraConexion = true)
            return
        }
        monitorScope.launch {
            delay(1_200L)
            if (!enPrimerPlano) return@launch
            if (tieneRedValidadaPorSistema(cm)) {
                hardwareConnected = true
                emitirEstadoPadre(NetworkStatus.CONECTADO, latenciaMs = 50L, actualizarHoraConexion = true)
            } else {
                val res = checkReachabilityFast()
                if (res.reachable) {
                    updateGlobalStatus(true, res.latencyMs)
                }
            }
        }
    }

    private fun tieneHardwareRedActivo(cm: ConnectivityManager? = connectivityManager): Boolean {
        val manager = cm ?: return false
        val active = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun tieneRedValidadaPorSistema(cm: ConnectivityManager? = connectivityManager): Boolean {
        val manager = cm ?: return false
        val active = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun observeHardwareChanges(cm: ConnectivityManager) = callbackFlow<Boolean> {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                if (!enPrimerPlano) return
                monitorScope.launch {
                    // Breve margen para cambios de antena Wi-Fi o despertar de reposo
                    delay(1_500L)
                    if (!enPrimerPlano) return@launch
                    val stillHasNet = tieneHardwareRedActivo(cm)
                    trySend(stillHasNet)
                }
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val isValidated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (hasInternet && isValidated) {
                    hardwareConnected = true
                    fallosConsecutivosSondeo = 0
                    if (_status.value.sinConexionReal) {
                        emitirEstadoPadre(NetworkStatus.CONECTADO, actualizarHoraConexion = true)
                    }
                    trySend(true)
                }
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        cm.registerNetworkCallback(request, callback)

        val initialHasNet = tieneHardwareRedActivo(cm)
        trySend(initialHasNet)

        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    /**
     * Validación de Capa de Transporte (TCP Reachability) ultra-rápida y concurrente.
     * Prueba los endpoints en paralelo. El primero que conecte retorna de inmediato.
     */
    private suspend fun checkReachabilityFast(): ReachabilityResult = withContext(Dispatchers.IO) {
        val inicio = System.currentTimeMillis()
        val canal = Channel<Long>(Channel.UNLIMITED)
        // Los sockets corren en el scope supervisor del monitor (no como
        // hijos de este withContext): así el sondeo puede retornar con el
        // primer endpoint que responda sin esperar a los demás.
        val jobs = proEndpoints.map { endpoint ->
            monitorScope.async {
                val ms = try {
                    Socket().use { socket ->
                        socket.connect(endpoint, 1500)
                        System.currentTimeMillis() - inicio
                    }
                } catch (_: Exception) {
                    -1L
                }
                canal.trySend(ms)
                ms
            }
        }

        var latenciaOk = -1L
        try {
            withTimeout(1_600L) {
                var recibidos = 0
                while (recibidos < jobs.size) {
                    val ms = canal.receive()
                    recibidos++
                    if (ms >= 0L) {
                        latenciaOk = ms
                        break
                    }
                }
            }
        } catch (_: TimeoutCancellationException) {
            // Sin respuesta a tiempo: se reporta inalcanzable abajo.
        } finally {
            jobs.forEach { it.cancel() }
        }

        if (latenciaOk >= 0L) {
            ReachabilityResult(reachable = true, latencyMs = latenciaOk)
        } else {
            ReachabilityResult(reachable = false, latencyMs = -1L)
        }
    }

    private fun updateGlobalStatus(hasInternet: Boolean, latencyMs: Long = lastLatency) {
        if (!enPrimerPlano && !hasInternet) {
            return
        }
        if (hasInternet) {
            hardwareConnected = true
            lastLatency = latencyMs
            fallosConsecutivosSondeo = 0
        } else if (tieneRedValidadaPorSistema()) {
            // Si el propio sistema Android confirma que la red activa tiene salida validada a internet,
            // no acusamos falso "sin megas" por un bloqueo puntual de socket tras despertar la tablet.
            hardwareConnected = true
            fallosConsecutivosSondeo = 0
            emitirEstadoPadre(NetworkStatus.CONECTADO, latenciaMs = lastLatency, actualizarHoraConexion = true)
            return
        } else if (hardwareConnected) {
            fallosConsecutivosSondeo++
            if (fallosConsecutivosSondeo < 2 && _status.value == NetworkStatus.CONECTADO) {
                // Evita parpadeos por un único timeout aislado de 1.5 s
                return
            }
        }

        val newStatus = when {
            !hasInternet && !hardwareConnected -> NetworkStatus.DESCONECTADO
            !hasInternet -> NetworkStatus.SIN_SALIDA
            latencyMs in 1L..500L -> NetworkStatus.CONECTADO
            latencyMs > 500L -> NetworkStatus.CONEXION_LENTA
            else -> NetworkStatus.CONECTADO
        }
        emitirEstadoPadre(
            nuevoStatus = newStatus,
            latenciaMs = latencyMs,
            actualizarHoraConexion = newStatus.tieneSalidaInternet
        )
    }

    /**
     * Fuerza una re-evaluación inmediata de la conexión.
     */
    fun reevaluarInmediato() {
        monitorScope.launch {
            if (tieneRedValidadaPorSistema()) {
                updateGlobalStatus(true, 50L)
                return@launch
            }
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
        if (_status.value.tieneSalidaInternet) {
            return true
        }
        if (tieneRedValidadaPorSistema()) {
            if (_status.value.sinConexionReal) {
                emitirEstadoPadre(NetworkStatus.CONECTADO, actualizarHoraConexion = true)
            }
            return true
        }
        return false
    }

    /**
     * Permite a las pruebas unitarias simular estados de red específicos (CONECTADO, DESCONECTADO, etc.).
     */
    fun setEstadoParaPruebas(status: NetworkStatus) {
        emitirEstadoPadre(status, actualizarHoraConexion = status.tieneSalidaInternet)
    }
}
