package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager.DispositivoBt
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresoraOwnershipRepository.DuenaInfo

/**
 * Estado de la ÚNICA puerta de impresora (una por tablet: tickets Y etiquetas).
 * Lo pinta la UI; se alimenta en vivo del Padre [com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs.estadoFlow].
 */
data class MiImpresoraUiState(
    val nombreMio: String = "",
    val macMia: String = "",
    val anchoMm: Int = 80,
    val estadoConexion: EstadoConexionImpresora = EstadoConexionImpresora.SIN_IMPRESORA,
    val detalleEstado: String = "",
    val buscando: Boolean = false,
    val procesandoMac: String? = null,
    val probando: Boolean = false,
    val mensaje: String? = null,
    val esError: Boolean = false,
    val confirmarLiberar: Boolean = false,
    val vinculados: List<DispositivoBt> = emptyList(),
    val encontrados: List<DispositivoBt> = emptyList(),
    val duenas: Map<String, DuenaInfo?> = emptyMap(),
    val esAdmin: Boolean = false,
    /**
     * Qué le falta a la persona para conectar (permiso, Bluetooth, ubicación,
     * Ajustes). La UI lo pinta como botón de siguiente paso: nunca se deja
     * a la persona con un texto y sin puerta (R3 + prevención-errores).
     */
    val pendiente: AccionBuscar? = null
) {
    val configurada: Boolean get() = macMia.isNotBlank()

    /** Equipos visibles (emparejados + hallados, sin repetidos). */
    val equipos: List<DispositivoBt> get() = (vinculados + encontrados).distinctBy { it.mac }.take(12)

    /** Quién la tiene, o null si está libre (o es mía). */
    fun duenaDe(mac: String): String? =
        duenas[mac]?.takeIf { it.tabletId.isNotBlank() }?.descripcionCaja()
}

/** Lo único que la UI debe hacer tras pedir una búsqueda. */
sealed interface AccionBuscar {
    data object SinBluetooth : AccionBuscar
    data object EncenderBluetooth : AccionBuscar
    data class PedirPermisos(val permisos: Array<String>) : AccionBuscar
    /** El permiso quedó denegado: llevar a Ajustes de la app (no re-pedir a ciegas). */
    data object AbrirAjustesApp : AccionBuscar
    /** El servicio de Ubicación está apagado: llevar a Ajustes de ubicación. */
    data object EncenderUbicacion : AccionBuscar
    /** La impresora no aparece: mostrar cómo emparejarla en Ajustes Bluetooth. */
    data object AbrirAjustesBluetooth : AccionBuscar
    data object Lista : AccionBuscar
}
