package com.app.administradorfarmadon.ventas.compartido.logica

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Estado canónico y persistente de navegación interna del POS (R25 SSOT).
 *
 * Mantiene en memoria de sesión la última pestaña activa del Punto de Venta
 * (Nueva Venta, Ventas del Día, Cierre de Caja, Devoluciones).
 *
 * Cuando el usuario navega a otro módulo (ej: Inventario, Configuración) y regresa
 * al POS desde el Sidebar o atajos generales, el sistema restaura exactamente
 * la pestaña donde estaba trabajando en lugar de forzarlo siempre a Nueva Venta.
 */
object PosNavState {
    const val PESTANA_NUEVA_VENTA = "NUEVA VENTA"
    const val PESTANA_VENTAS_DIA = "VENTAS DEL DÍA"
    const val PESTANA_CIERRE_CAJA = "CIERRE DE CAJA"
    const val PESTANA_DEVOLUCIONES = "DEVOLUCIONES"

    /**
     * Pestaña activa actual de la sesión del POS.
     * Inicia por defecto en [PESTANA_NUEVA_VENTA] al arrancar la app.
     */
    var pestanaActiva: String = PESTANA_NUEVA_VENTA

    /**
     * Estado reactivo compartido: indica si el teclado táctil está activo en pantalla.
     * Permite a la Dynamic Island ocultarse automáticamente para maximizar el área de trabajo (R18/R22).
     */
    var tecladoTactilVisible: Boolean by mutableStateOf(false)

    /**
     * Resuelve la pestaña que debe mostrarse según la intención recibida.
     * Si la intención [pestanaSolicitada] es nula o vacía, preserva [pestanaActiva].
     */
    fun resolverPestana(pestanaSolicitada: String?): String {
        return if (!pestanaSolicitada.isNullOrBlank()) {
            pestanaActiva = pestanaSolicitada
            pestanaSolicitada
        } else {
            pestanaActiva
        }
    }
}
