package com.app.administradorfarmadon.facturacion.configuracion.logica

import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.facturacion.configuracion.datos.ActaCambioEmisor
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal

/**
 * Estado UI de la Configuración Fiscal del Emisor (APISUNAT / SUNAT).
 */
data class FacturacionConfigUiState(
    val cargando: Boolean = true,
    val guardando: Boolean = false,
    val consultandoSunatRuc: Boolean = false,
    val sincronizandoCorrelativos: Boolean = false,
    val probandoEmisionSandbox: Boolean = false,
    val confirmarCambioRucPendiente: Boolean = false,
    val resumenCorrelativosSincronizados: String? = null,
    val resultadoPruebaSandbox: String? = null,
    val infoConsultaRuc: String? = null,
    val emisor: EmisorFiscal? = null,
    val formRuc: String = "",
    val formRazonSocial: String = "",
    val formDireccionFiscal: String = "",
    val formPersonaId: String = "",
    val formPersonaToken: String = "",
    val formModo: String = EmisorFiscal.MODO_DESARROLLO,
    val verificadoOk: Boolean = false,
    val ultimoError: String = "",
    val formErrores: Map<String, String> = emptyMap(),
    val mensajeError: String? = null,
    val mensajeExito: String? = null,
    val esAdmin: Boolean = false,
    val esSedePrincipal: Boolean = false,
    val sucursalActivaId: String = "principal",
    val sucursalActivaNombre: String = "Sede principal",
    val puedeEditar: Boolean = false,
    val formularioModificado: Boolean = false,
    val sedes: List<Sucursal> = emptyList(),
    val historial: List<ActaCambioEmisor> = emptyList(),
    val cargandoHistorial: Boolean = false
) {
    /**
     * Regla 3: Estado derivado, nunca declarado.
     */
    val estaCompleta: Boolean
        get() = formRuc.trim().length == 11 &&
                formRuc.trim().all { it.isDigit() } &&
                formRazonSocial.isNotBlank() &&
                formDireccionFiscal.isNotBlank() &&
                formPersonaId.isNotBlank() &&
                formPersonaToken.isNotBlank() &&
                verificadoOk
}
