package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Qué permisos pide el Bluetooth según el Android (lógica pura, testeable).
 * En Android 12+ son SCAN/CONNECT; antes, ubicación para descubrir.
 *
 * Para DESCUBRIR impresoras Android exige además el servicio de Ubicación
 * encendido en casi todas las tablets (aunque el permiso ya esté dado).
 * Sin eso el barrido vuelve vacío y la persona cree que "no funciona".
 * Solo usa permisos ya declarados en el manifiesto (R2: nada nuevo).
 */
object PermisosBt {

    fun requeridos(): Array<String> =
        if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun faltantes(context: Context): List<String> =
        requeridos().filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }

    /**
     * ¿El servicio de Ubicación (GPS) está encendido?
     * En Android 12+ (API 31+) el permiso `BLUETOOTH_SCAN` declara `neverForLocation`
     * en el Manifest, por lo que no se requiere Ubicación encendida para buscar impresoras.
     */
    fun servicioUbicacionEncendido(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return true
        }
        return try {
            val lm = context.applicationContext
                .getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
                ?: return true // Sin servicio localizable: no bloquear.
            lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
        } catch (_: Exception) {
            true // Ante la duda, no bloquear: el barrido dirá la verdad.
        }
    }

    /** Texto humano de qué se va a pedir y por qué (R3: nada a medias). */
    fun textoPedido(): String =
        if (Build.VERSION.SDK_INT >= 31) {
            "Te pediremos el permiso de Bluetooth para buscar tu impresora."
        } else {
            "Te pediremos el permiso de Ubicación: Android lo exige para descubrir impresoras Bluetooth."
        }
}
