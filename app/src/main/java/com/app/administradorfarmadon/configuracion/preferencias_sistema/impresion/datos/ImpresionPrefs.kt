package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos

import android.content.Context
import android.content.SharedPreferences
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Gestión de preferencias de Impresión y Periféricos de salida.
 * Submódulo: Impresión
 *
 * Modelo ÚNICO (una sola puerta): una impresora por tablet que hace
 * tickets/boletas Y etiquetas 50x30. Sin doble configuración.
 * 100% local por aparato (R1/R7): jamás sube a Firestore.
 */
object ImpresionPrefs {
    private const val PREF_NAME = "pref_sistema_impresion"
    private var prefs: SharedPreferences? = null

    var impresionAutomatica: Boolean by BooleanPreference("impresion_automatica", false)

    /** Nombre visible de MI impresora ("" = sin configurar). */
    var impresoraNombre: String by StringPreference("mi_impresora_nombre", "")
    /** MAC de MI impresora ("" = sin configurar). Identidad real del aparato. */
    var impresoraMac: String by StringPreference("mi_impresora_mac", "")
    /** Ancho del papel: 80 u 58 (mm). */
    var anchoPapelMm: Int by IntPreference("mi_impresora_ancho_mm", 80)

    /** Hay impresora lista para vender. */
    val tieneImpresora: Boolean get() = impresoraMac.isNotBlank()

    fun guardarMiImpresora(nombre: String, mac: String, anchoMm: Int = 80) {
        impresoraNombre = nombre.trim()
        impresoraMac = mac.trim().uppercase()
        anchoPapelMm = if (anchoMm == 58) 58 else 80
    }

    fun liberarMiImpresora() {
        impresoraNombre = ""
        impresoraMac = ""
    }

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        }
    }

    private class BooleanPreference(val key: String, val defaultValue: Boolean) : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean {
            return prefs?.getBoolean(key, defaultValue) ?: defaultValue
        }
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            prefs?.edit()?.putBoolean(key, value)?.apply()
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

    private class IntPreference(val key: String, val defaultValue: Int) : ReadWriteProperty<Any?, Int> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Int {
            return prefs?.getInt(key, defaultValue) ?: defaultValue
        }
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            prefs?.edit()?.putInt(key, value)?.apply()
        }
    }
}
