package com.app.administradorfarmadon.configuracion.plan.logica

import com.app.administradorfarmadon.configuracion.plan.datos.BrixoCanalesPagoInfo
import com.app.administradorfarmadon.configuracion.plan.datos.HistorialPagoItem
import com.app.administradorfarmadon.configuracion.plan.datos.PlanCatalogoItem
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionInfo
import com.app.administradorfarmadon.configuracion.plan.datos.SolicitudPagoInfo

data class PlanFacturacionUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val planInfo: PlanFacturacionInfo = PlanFacturacionInfo(),
    val historialPagos: List<HistorialPagoItem> = emptyList(),
    val canalesPago: BrixoCanalesPagoInfo = BrixoCanalesPagoInfo(),
    val catalogoPlanes: List<PlanCatalogoItem> = emptyList(),
    val ultimaSolicitudPago: SolicitudPagoInfo? = null,
    // Errores aislados por sección (no tumban toda la pantalla, pero se muestran con verdad).
    val catalogoError: String? = null,
    val canalesError: String? = null,
    val solicitudPagoError: String? = null,
    val mostrarModalPlanes: Boolean = false,
    val pagoSeleccionado: HistorialPagoItem? = null,
    // true cuando alguien del negocio ya atendió la guía de renovación de ESTE ciclo:
    // deja de mostrarse para todos y no vuelve hasta el próximo ciclo.
    val guiaAtendida: Boolean = false,
    // null = la verificación del acuse va bien. Con texto = no se pudo verificar (R19):
    // se muestra tal cual, sin disfrazarlo de "no atendida".
    val guiaError: String? = null
)
