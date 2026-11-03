package com.app.administradorfarmadon.ventas.nuevaventa.logica

import android.content.Context
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs

/**
 * Foto local de la impresora de ESTA caja (R3: la persona la ve antes de decidir).
 * Solo lee lo local: no bloquea la venta ni toca Firestore.
 */
internal data class FotoImpresoraPos(
    val tieneImpresora: Boolean = false,
    val nombre: String = "",
    val bluetoothApagado: Boolean = false
)

/** Lee la foto; null si ni siquiera se pudo leer lo local (se conserva lo anterior). */
internal fun leerFotoImpresora(context: Context): FotoImpresoraPos? {
    return try {
        ImpresionPrefs.init(context)
        val estado = ImpresionPrefs.estadoFlow.value
        val btApagado = estado.estadoConexion == com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.EstadoConexionImpresora.BLUETOOTH_APAGADO ||
            (BluetoothImpresoraManager.hayBluetooth(context) && !BluetoothImpresoraManager.bluetoothEncendido(context))
        FotoImpresoraPos(
            tieneImpresora = estado.tieneImpresoraAsignada,
            nombre = estado.nombre.trim(),
            bluetoothApagado = btApagado
        )
    } catch (_: Exception) { null }
}