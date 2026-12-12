package com.app.administradorfarmadon.soporte.logica

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Observador único del estado real de red para la cola ordenada de Soporte.
 *
 * Usa `ConnectivityManager.NetworkCallback` sobre `applicationContext` sin polling,
 * para saber con exactitud cuándo el dispositivo pierde y recupera acceso real a internet.
 */
object ObservadorRedSoporte {
    private val _hayInternet = MutableStateFlow(true)
    val hayInternet: StateFlow<Boolean> = _hayInternet.asStateFlow()

    @Volatile
    private var registrado = false

    fun iniciar(context: Context) {
        if (registrado) return
        synchronized(this) {
            if (registrado) return
            val appCtx = context.applicationContext
            val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            _hayInternet.value = evaluarEstadoActual(cm)
            try {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        _hayInternet.value = evaluarEstadoActual(cm)
                    }

                    override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                        _hayInternet.value = evaluarEstadoActual(cm)
                    }

                    override fun onLost(network: Network) {
                        _hayInternet.value = evaluarEstadoActual(cm)
                    }

                    override fun onUnavailable() {
                        _hayInternet.value = false
                    }
                })
                registrado = true
            } catch (_: Exception) {
                _hayInternet.value = evaluarEstadoActual(cm)
            }
        }
    }

    private fun evaluarEstadoActual(cm: ConnectivityManager): Boolean {
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        val tieneInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validada = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return tieneInternet && (validada || caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }
}
