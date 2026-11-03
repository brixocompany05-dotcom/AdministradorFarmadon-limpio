package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CandidatoImpresoraBt
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.DetectorImpresoraBluetooth
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.EstadoConexionImpresora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.EstadoImpresoraTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.PermisosBt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Fuente Única de Verdad (Padre canónico R25) de la impresora Bluetooth de la terminal.
 *
 * Responsabilidades:
 * 1. Mantiene la identidad de la única impresora de esta caja (tickets, notas de crédito,
 *    cierres y etiquetas 50x30) y la expone en vivo mediante [estadoFlow].
 * 2. Escucha en tiempo real los eventos del sistema Bluetooth (`ACTION_STATE_CHANGED`,
 *    `ACTION_ACL_CONNECTED`, `ACTION_ACL_DISCONNECTED`, `ACTION_BOND_STATE_CHANGED`):
 *    - Si se conecta o empareja una impresora térmica Bluetooth y la terminal no tenía una
 *      activa (o la anterior fue desvinculada), la detecta y adopta automáticamente.
 *    - Si la impresora se apaga o pierde el enlace, verifica la conexión real en el Padre
 *      ([BluetoothImpresoraManager]) y, si realmente se cayó, emite [EstadoConexionImpresora.CONEXION_PERDIDA]
 *      para que el banner global de la app lo muestre de inmediato sin falsos semáforos.
 */
object ImpresionPrefs {
    private const val TAG = "ImpresionPrefsPadre"
    private const val PREF_NAME = "pref_sistema_impresion"

    private var prefs: SharedPreferences? = null
    private var appContext: Context? = null
    private var receptorRegistrado = false
    private val scopePadre = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var macConFalloReciente: String? = null

    @Volatile
    private var motivoFalloReciente: String = ""

    private val _estadoFlow = MutableStateFlow(EstadoImpresoraTerminal())
    /**
     * Estado vivo (Padre canónico R25) consumido por el banner global de la app y por todas
     * las vistas que consultan el estado de la impresora.
     */
    val estadoFlow: StateFlow<EstadoImpresoraTerminal> = _estadoFlow.asStateFlow()

    var impresionAutomatica: Boolean
        get() = prefs?.getBoolean("impresion_automatica", false) ?: false
        set(value) {
            prefs?.edit()?.putBoolean("impresion_automatica", value)?.apply()
            sincronizarEstadoConSistema()
        }

    /** Nombre visible de la impresora activa de esta terminal. */
    var impresoraNombre: String by StringPreference("mi_impresora_nombre", "")

    /** Dirección MAC de la única impresora activa de esta terminal. */
    var impresoraMac: String by StringPreference("mi_impresora_mac", "")

    /** Ancho del papel térmico configurado: 80 u 58 (mm). */
    var anchoPapelMm: Int
        get() = prefs?.getInt("mi_impresora_ancho_mm", 80) ?: 80
        set(value) {
            val limpio = if (value == 58) 58 else 80
            prefs?.edit()?.putInt("mi_impresora_ancho_mm", limpio)?.apply()
            sincronizarEstadoConSistema()
        }

    /** Indica si la terminal cuenta con una impresora asignada. */
    val tieneImpresora: Boolean
        get() = _estadoFlow.value.tieneImpresoraAsignada || impresoraMac.isNotBlank()

    fun guardarMiImpresora(nombre: String, mac: String, anchoMm: Int = anchoPapelMm) {
        val macLimpia = mac.trim().uppercase()
        val nombreLimpio = nombre.trim()
        val anchoLimpio = if (anchoMm == 58) 58 else 80
        prefs?.edit()
            ?.putString("mi_impresora_nombre", nombreLimpio)
            ?.putString("mi_impresora_mac", macLimpia)
            ?.putInt("mi_impresora_ancho_mm", anchoLimpio)
            ?.apply()
        if (macConFalloReciente.equals(macLimpia, ignoreCase = true)) {
            macConFalloReciente = null
            motivoFalloReciente = ""
        }
        sincronizarEstadoConSistema()
    }

    fun liberarMiImpresora() {
        val macAnterior = impresoraMac
        prefs?.edit()
            ?.putString("mi_impresora_nombre", "")
            ?.putString("mi_impresora_mac", "")
            ?.apply()
        macConFalloReciente = null
        motivoFalloReciente = ""
        BluetoothImpresoraManager.cerrarConexionActiva(macAnterior)
        sincronizarEstadoConSistema()
    }

    /**
     * Notifica al Padre que la comunicación Bluetooth con [mac] fue exitosa.
     * Limpia de inmediato cualquier aviso de conexión perdida en toda la aplicación.
     */
    fun registrarConexionExitosa(mac: String) {
        val macLimpia = mac.trim().uppercase()
        if (macLimpia.isBlank()) return
        if (macConFalloReciente != null) {
            macConFalloReciente = null
            motivoFalloReciente = ""
            sincronizarEstadoConSistema()
        } else if (_estadoFlow.value.estadoConexion != EstadoConexionImpresora.CONECTADA) {
            sincronizarEstadoConSistema()
        }
    }

    /**
     * Notifica al Padre que se perdió la comunicación con la impresora [mac].
     * Emite de inmediato [EstadoConexionImpresora.CONEXION_PERDIDA] para que el aviso
     * global se muestre en un único lugar de la aplicación.
     */
    fun registrarConexionPerdida(mac: String, motivoHumano: String) {
        val macLimpia = mac.trim().uppercase()
        if (macLimpia.isBlank()) return
        if (impresoraMac.isNotBlank() && !impresoraMac.equals(macLimpia, ignoreCase = true)) return
        macConFalloReciente = macLimpia
        motivoFalloReciente = motivoHumano.trim()
        sincronizarEstadoConSistema()
    }

    /**
     * Inicializa el Padre de impresión y registra el vigilante en tiempo real de Bluetooth
     * a nivel de proceso.
     */
    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        if (prefs == null) {
            prefs = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        }
        registrarReceptorBluetooth(app)
        sincronizarEstadoConSistema()
    }

    /**
     * Reintenta conectar con la impresora del Padre desde cualquier lugar (por ejemplo,
     * desde el botón "Reconectar" del banner global).
     */
    fun reconectarImpresoraPadre() {
        val mac = impresoraMac.trim().uppercase()
        if (mac.isBlank()) {
            sincronizarEstadoConSistema()
            return
        }
        scopePadre.launch {
            BluetoothImpresoraManager.reconectarPadre(mac)
        }
    }

    /**
     * Notifica al Padre cuando la ventana de la aplicación entra o sale de primer plano
     * (por ejemplo, al cerrar/bloquear la pantalla de la tablet o cambiar de aplicación).
     *
     * - Al pasar a segundo plano o cerrar la tablet (`false`), pausa limpiamente el socket
     *   en reposo para que Android no corte la conexión a la fuerza ni genere falsas alertas.
     * - Al volver a primer plano (`true`), sincroniza el estado real y mantiene vigilado
     *   el enlace en vivo con la impresora.
     */
    fun notificarAppEnPrimerPlano(enPrimerPlano: Boolean) {
        if (!enPrimerPlano) {
            BluetoothImpresoraManager.pausarPorSegundoPlano()
            return
        }
        sincronizarEstadoConSistema()
        BluetoothImpresoraManager.reanudarEnPrimerPlano(impresoraMac)
    }

    /**
     * Evalúa el estado real del adaptador Bluetooth, los dispositivos vinculados y la
     * impresora asignada, auto-adoptando la impresora conectada cuando corresponde.
     */
    fun sincronizarEstadoConSistema(candidatoRecienConectado: CandidatoImpresoraBt? = null) {
        val ctx = appContext ?: return
        val btDisponible = BluetoothImpresoraManager.hayBluetooth(ctx)
        val permisoOk = PermisosBt.faltantes(ctx).isEmpty()
        val btEncendido = if (btDisponible && permisoOk) {
            BluetoothImpresoraManager.bluetoothEncendido(ctx)
        } else {
            false
        }

        val candidatosVinculados = if (btDisponible && permisoOk && btEncendido) {
            BluetoothImpresoraManager.candidatosVinculados(ctx)
        } else {
            emptyList()
        }

        val decision = DetectorImpresoraBluetooth.evaluarEstadoTerminal(
            macGuardada = impresoraMac,
            nombreGuardado = impresoraNombre,
            anchoPapelMm = anchoPapelMm,
            impresionAutomatica = impresionAutomatica,
            bluetoothDisponible = btDisponible,
            bluetoothEncendido = btEncendido,
            permisoConcedido = permisoOk,
            vinculados = candidatosVinculados,
            candidatoRecienConectado = candidatoRecienConectado,
            macConFalloReciente = macConFalloReciente,
            motivoFalloReciente = motivoFalloReciente
        )

        val auto = decision.impresoraAutoAdoptada
        if (auto != null && !auto.mac.equals(impresoraMac, ignoreCase = true)) {
            prefs?.edit()
                ?.putString("mi_impresora_nombre", auto.nombre.trim())
                ?.putString("mi_impresora_mac", auto.mac.trim().uppercase())
                ?.apply()
            macConFalloReciente = null
            motivoFalloReciente = ""
            scopePadre.launch {
                try {
                    ImpresoraOwnershipRepository.tomar(ctx, auto.mac, auto.nombre)
                } catch (_: Exception) {}
                BluetoothImpresoraManager.asegurarConexionVivaEnPrimerPlano(auto.mac)
            }
        } else if (btDisponible && permisoOk && btEncendido && decision.estado.mac.isNotBlank()) {
            BluetoothImpresoraManager.asegurarConexionVivaEnPrimerPlano(decision.estado.mac)
        }

        _estadoFlow.value = decision.estado
    }

    private fun registrarReceptorBluetooth(app: Context) {
        if (receptorRegistrado) return
        val filtro = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        val receptor = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                manejarEventoBluetoothSistema(context, intent)
            }
        }
        try {
            ContextCompat.registerReceiver(
                app,
                receptor,
                filtro,
                ContextCompat.RECEIVER_EXPORTED
            )
            receptorRegistrado = true
        } catch (_: Exception) {
            try {
                app.registerReceiver(receptor, filtro)
                receptorRegistrado = true
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo registrar receptor global BT: ${e.message}")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun manejarEventoBluetoothSistema(context: Context, intent: Intent) {
        when (intent.action) {
            BluetoothAdapter.ACTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
                    BluetoothImpresoraManager.cerrarConexionActiva(impresoraMac)
                    sincronizarEstadoConSistema()
                } else if (state == BluetoothAdapter.STATE_ON) {
                    sincronizarEstadoConSistema()
                    val mac = impresoraMac
                    if (mac.isNotBlank()) {
                        BluetoothImpresoraManager.asegurarConexionVivaEnPrimerPlano(mac)
                    }
                }
            }

            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val device = extraerDispositivo(intent) ?: return
                val candidato = BluetoothImpresoraManager.aCandidatoBt(context, device)
                if (candidato != null && candidato.mac.equals(impresoraMac, ignoreCase = true)) {
                    // La impresora de esta caja acaba de encenderse/conectarse: limpiamos fallo y mantenemos enlace vivo.
                    macConFalloReciente = null
                    motivoFalloReciente = ""
                    sincronizarEstadoConSistema(candidato)
                    BluetoothImpresoraManager.asegurarConexionVivaEnPrimerPlano(candidato.mac)
                } else if (candidato != null && DetectorImpresoraBluetooth.esImpresoraTermica(candidato)) {
                    sincronizarEstadoConSistema(candidato)
                }
            }

            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                val device = extraerDispositivo(intent) ?: return
                val macEvento = try { device.address?.trim()?.uppercase().orEmpty() } catch (_: Exception) { "" }
                if (macEvento.isNotBlank() && macEvento.equals(impresoraMac, ignoreCase = true)) {
                    // Si la aplicación está en primer plano y la impresora se apagó o desconectó,
                    // el Padre verifica en el acto y actualiza toda la pantalla sin esperar.
                    BluetoothImpresoraManager.verificarTrasCorteEnVivo(macEvento)
                }
            }

            BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                val device = extraerDispositivo(intent)
                val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                val candidato = if (device != null && bondState == BluetoothDevice.BOND_BONDED) {
                    BluetoothImpresoraManager.aCandidatoBt(context, device)
                } else {
                    null
                }
                sincronizarEstadoConSistema(candidato)
            }
        }
    }

    private fun extraerDispositivo(intent: Intent): BluetoothDevice? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }
        } catch (_: Exception) {
            null
        }
    }

    private class StringPreference(val key: String, val defaultValue: String) : ReadWriteProperty<Any?, String> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): String {
            return prefs?.getString(key, defaultValue) ?: defaultValue
        }

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
            prefs?.edit()?.putString(key, value)?.apply()
        }
    }
}

