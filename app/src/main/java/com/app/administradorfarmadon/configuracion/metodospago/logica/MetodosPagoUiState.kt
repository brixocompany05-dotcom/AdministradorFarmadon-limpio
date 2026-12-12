package com.app.administradorfarmadon.configuracion.metodospago.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.metodospago.datos.SucursalCatalogo
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TipoPagoFijo

/**
 * Estado canónico Padre inmutable para la configuración de Métodos de Pago (SSOT / R25 / UDF).
 *
 * Consolida todas las ramas del estado de la pantalla en un único data class inmutable:
 * selección de sede, catálogo de instancias de pago vivas, formulario reactivo de datos,
 * estado de carga, procesamiento atómico y banners de feedback.
 *
 * @property instancias Lista de cuentas/canales de cobro registrados en la sucursal activa.
 * @property seleccionTipoId Identificador del tipo de pago actualmente seleccionado en el riel.
 * @property cargando Indica si la carga inicial de métodos está en progreso.
 * @property procesandoId Identificador de la operación en curso (evita doble toque / concurrencia).
 * @property mensajeError Mensaje explicativo de fallo en una operación de escritura.
 * @property mensajeExito Mensaje de confirmación de operación exitosa.
 * @property errorCarga Error honesto recibido desde el servidor durante la lectura en vivo.
 * @property sucursales Lista de sedes operativas disponibles para el selector.
 * @property sucursalConfiguradaId Identificador de la sucursal sujeta a configuración.
 * @property puedeConfigurarMultisede Indica si el usuario y el plan permiten cambiar de sede.
 * @property formularioDatos Mapa reactivo de campos editados en el formulario de la cuenta activa.
 */
data class MetodosPagoUiState(
    val instancias: List<InstanciaPago> = emptyList(),
    val seleccionTipoId: String? = null,
    val cargando: Boolean = true,
    val procesandoId: String? = null,
    val mensajeError: String? = null,
    val mensajeExito: String? = null,
    val errorCarga: String? = null,
    val sucursales: List<SucursalCatalogo> = emptyList(),
    val sucursalConfiguradaId: String? = null,
    val puedeConfigurarMultisede: Boolean = false,
    val formularioDatos: Map<String, String> = emptyMap()
) {
    /** Tipo de pago actualmente seleccionado del catálogo fijo. */
    val tipoSeleccionado: TipoPagoFijo?
        get() = TIPOS_PAGO_FIJOS.firstOrNull { it.id == seleccionTipoId }

    /** Instancias de cobro asociadas exclusivamente al tipo de pago seleccionado. */
    val instanciasTipo: List<InstanciaPago>
        get() = instancias.filter { it.tipoId == seleccionTipoId }

    /** Cantidad total de canales de pago activos en la sucursal configurada. */
    val totalActivas: Int
        get() = instancias.count { it.activa }

    /** Nombre legible de la sede configurada para feedback de usuario. */
    val nombreSucursal: String
        get() = sucursales.firstOrNull { it.id == sucursalConfiguradaId }?.nombre
            ?: SessionManager.sucursalNombre.ifBlank { "Sede Principal" }

    /** Cuenta actual para el tipo seleccionado (máximo 1 según regla de negocio). */
    val cuentaActual: InstanciaPago?
        get() = instanciasTipo.firstOrNull()

    /** Sedes visibles en el selector según permisos multi-sede y existencia de más de 1 sede activa (R1). */
    val sucursalesVisibles: List<SucursalCatalogo>
        get() = if (puedeConfigurarMultisede && sucursales.count { it.activa } > 1) {
            sucursales
        } else {
            sucursales.filter { it.id == sucursalConfiguradaId }
        }

    /** Indica si hay cambios pendientes de guardar en el formulario actual. */
    val hayCambiosFormulario: Boolean
        get() {
            val iniciales = cuentaActual?.datos ?: emptyMap()
            return formularioDatos != iniciales
        }
}
