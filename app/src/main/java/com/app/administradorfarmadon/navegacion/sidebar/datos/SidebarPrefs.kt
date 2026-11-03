package com.app.administradorfarmadon.navegacion.sidebar.datos

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Gestor canónico de preferencias locales del Menú Lateral (Sidebar) (R5, R25).
 *
 * Responsabilidad exclusiva: Fuente única de verdad (SSOT) para la persistencia del estado
 * contraído/expandido del menú lateral. Garantiza que la preferencia sobreviva al cierre
 * y reapertura de la aplicación en la terminal, notificando a la interfaz en tiempo real
 * mediante [StateFlow] para sincronizar el sidebar y el panel de configuración sin estados paralelos.
 */
object SidebarPrefs {
    private const val PREF_NAME = "pref_sidebar"
    private const val KEY_COLLAPSED = "sidebar_colapsado"

    private var prefs: SharedPreferences? = null
    private val _isCollapsedFlow = MutableStateFlow(false)

    /** Flujo reactivo del estado de colapso para suscripción en Compose. */
    val isCollapsedFlow: StateFlow<Boolean> = _isCollapsedFlow.asStateFlow()

    /**
     * Inicializa el almacenamiento de preferencias con el contexto de la aplicación.
     */
    fun init(context: Context) {
        if (prefs == null) {
            val p = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            prefs = p
            _isCollapsedFlow.value = p.getBoolean(KEY_COLLAPSED, false)
        }
    }

    /**
     * Estado actual del menú lateral: true si está contraído (modo compacto/iconos),
     * false si está completamente desplegado.
     */
    var isCollapsed: Boolean
        get() = _isCollapsedFlow.value
        set(value) {
            _isCollapsedFlow.value = value
            prefs?.edit()?.putBoolean(KEY_COLLAPSED, value)?.apply()
        }

    /**
     * Alterna atómicamente el estado del menú lateral entre contraído y expandido.
     */
    fun toggle() {
        isCollapsed = !isCollapsed
    }
}
