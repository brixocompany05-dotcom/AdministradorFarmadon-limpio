package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager.DispositivoBt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.launch

/**
 * Descubrimiento Bluetooth como flujo con vida propia (datos, R6).
 *
 * Emite cada equipo hallado y termina solo: al acabar el barrido o a los
 * 15s (tope anti-bucle). Al cancelarse la colección suelta el receptor y
 * apaga el barrido. Termina SIEMPRE con [Evento.Terminado]: nadie queda
 * girando.
 */
object DescubrimientoBt {

    private const val TAG = "DescubrimientoBt"
    const val TOPE_MS = 15_000L

    sealed interface Evento {
        data class Hallado(val equipo: DispositivoBt) : Evento
        data class Desconectado(val mac: String) : Evento
        data object Terminado : Evento
    }

    fun observar(context: Context, topeMs: Long = TOPE_MS): Flow<Evento> = callbackFlow {
        val app = context.applicationContext
        val adapter = BluetoothImpresoraManager.adaptador(app)
        if (adapter == null || !adapter.isEnabled) {
            // Cierre con verdad (R3): la UI espera Terminado para soltar el
            // spinner. Cerrar sin emitir la dejaba "Buscando…" para siempre.
            trySend(Evento.Terminado)
            close()
            return@callbackFlow
        }
        val vistos = mutableSetOf<String>()
        val receptor = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                try {
                    when (intent.action) {
                        BluetoothDevice.ACTION_FOUND -> {
                            val dev: BluetoothDevice? =
                                if (Build.VERSION.SDK_INT >= 33) {
                                    intent.getParcelableExtra(
                                        BluetoothDevice.EXTRA_DEVICE,
                                        BluetoothDevice::class.java
                                    )
                                } else {
                                    @Suppress("DEPRECATION")
                                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                                }
                            if (dev != null) {
                                val nombreReal = try { dev.name?.trim().orEmpty() } catch (_: Exception) { "" }
                                val mac = try { dev.address?.trim()?.uppercase().orEmpty() } catch (_: Exception) { "" }
                                val candidato = BluetoothImpresoraManager.aCandidatoBt(app, dev)
                                if (mac.isNotBlank() &&
                                    nombreReal.isNotBlank() &&
                                    candidato != null &&
                                    com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.DetectorImpresoraBluetooth.esCandidatoMostrableEnBusqueda(candidato) &&
                                    vistos.add(mac)
                                ) {
                                    trySend(
                                        Evento.Hallado(
                                            DispositivoBt(
                                                nombreReal,
                                                mac,
                                                candidato.vinculado
                                            )
                                        )
                                    )
                                }
                            }
                        }
                        BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                            val dev: BluetoothDevice? =
                                if (Build.VERSION.SDK_INT >= 33) {
                                    intent.getParcelableExtra(
                                        BluetoothDevice.EXTRA_DEVICE,
                                        BluetoothDevice::class.java
                                    )
                                } else {
                                    @Suppress("DEPRECATION")
                                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                                }
                            val mac = try { dev?.address?.trim()?.uppercase().orEmpty() } catch (_: Exception) { "" }
                            if (mac.isNotBlank()) {
                                vistos.remove(mac)
                                trySend(Evento.Desconectado(mac))
                            }
                        }
                        BluetoothAdapter.ACTION_STATE_CHANGED -> {
                            val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                            if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
                                trySend(Evento.Terminado)
                                close()
                            }
                        }
                        BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                            trySend(Evento.Terminado)
                            close()
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Hallazgo descartado: ${e.message}")
                }
            }
        }
        val filtro = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        try {
            ContextCompat.registerReceiver(app, receptor, filtro, ContextCompat.RECEIVER_EXPORTED)
        } catch (_: Exception) {
            try {
                app.registerReceiver(receptor, filtro)
            } catch (e: Exception) {
                Log.w(TAG, "Sin receptor BT: ${e.message}")
                // Cierre con verdad: avisar el fin para no dejar spinner infinito.
                trySend(Evento.Terminado)
                close()
                return@callbackFlow
            }
        }
        val encendido = try {
            try { adapter.cancelDiscovery() } catch (_: Exception) {}
            adapter.startDiscovery()
        } catch (e: SecurityException) {
            Log.w(TAG, "Sin permiso para descubrir: ${e.message}")
            false
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo descubrir: ${e.message}")
            false
        }
        if (!encendido) {
            trySend(Evento.Terminado)
            close()
            return@callbackFlow
        }
        val tope = launch {
            delay(topeMs)
            trySend(Evento.Terminado)
            close()
        }
        awaitClose {
            tope.cancel()
            try { app.unregisterReceiver(receptor) } catch (_: Exception) {}
            try { adapter.cancelDiscovery() } catch (_: Exception) {}
        }
    }
}
