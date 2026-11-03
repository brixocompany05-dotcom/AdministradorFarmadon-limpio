package com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.datos

import android.content.Context
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.logica.EstadoHardwareTeclado
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fuente única de verdad (Padre canónico R25) del estado del teclado en pantalla.
 *
 * Puesto que Farmadon utiliza teclados propios y no el teclado nativo de Android,
 * [bloquearTecladoFlow] se mantiene permanentemente en `true` para inhabilitar el
 * teclado virtual de Android en toda la aplicación.
 */
object TecladoPrefs {
    private val _estadoHardwareFlow = MutableStateFlow(EstadoHardwareTeclado())
    val estadoHardwareFlow: StateFlow<EstadoHardwareTeclado> = _estadoHardwareFlow.asStateFlow()

    private val _bloquearTecladoFlow = MutableStateFlow(true)
    /**
     * Decisión unificada que indica si el teclado de Android debe mantenerse oculto (`true`).
     */
    val bloquearTecladoFlow: StateFlow<Boolean> = _bloquearTecladoFlow.asStateFlow()

    @Suppress("UNUSED_PARAMETER")
    fun init(context: Context) {
        // Inicialización ligera
    }

    fun reevaluarDispositivos() {
        _bloquearTecladoFlow.value = true
    }
}
