package com.app.administradorfarmadon.ventas.cierrecaja.logica

import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja

/**
 * Estado UI completo del Cierre y Control de Caja (R3/R8).
 * Extraído bajo la regla R6 de responsabilidad clara y separación de capas.
 */
data class CierreCajaUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val mensajeExito: String? = null,
    val procesandoAccion: Boolean = false,
    val estadoCaja: EstadoCaja = EstadoCaja(),
    val posConfig: PosConfig = PosConfig(),
    val movimientos: List<MovimientoCaja> = emptyList(),
    val conteoDenominaciones: Map<String, Int> = emptyMap(),
    // Ventas en pausa del cajero: no se cierra con canastas colgadas sin resolver.
    val ventasEnPausa: Int = 0,
    // Diálogos
    val mostrarDialogoApertura: Boolean = false,
    val mostrarDialogoMovimiento: Boolean = false,
    val tipoMovimientoManual: String = MovimientoCaja.TIPO_INGRESO,
    val mostrarDialogoAjusteCierre: Boolean = false,
    val direccionAjusteCierre: String = MovimientoCaja.AJUSTE_SUMA,
    val ajustePendienteDireccion: String = "",
    val ajustePendienteMonto: Double = 0.0,
    val ajustePendienteMotivo: String = "",
    val ajustePendienteObservacion: String = "",
    val mostrarDialogoConfirmarCierre: Boolean = false,
    val observacionesTexto: String = "",
    val sesionCerradaResultado: CajaSesion? = null,
    val historialSesiones: List<CajaSesion> = emptyList(),
    val pestanaHistorialActiva: Boolean = false,
    val imprimiendoReporte: Boolean = false
) {
    /** Total contado físicamente sumando cada billete y moneda ingresada. */
    val totalContado: Double
        get() = conteoDenominaciones.entries.sumOf { (denom, cant) ->
            (MontoFormateador.normalizarMonto(denom) ?: 0.0) * cant
        }

    /** Diferencia respecto al efectivo que DEBE haber en el cajón (contado - esperado). */
    val diferenciaEfectivo: Double
        get() = kotlin.math.round((totalContado - estadoCaja.efectivoEsperado) * 100.0) / 100.0

    val estaAbierta: Boolean
        get() = estadoCaja.estado == CajaSesion.ESTADO_ABIERTA

    /** Modalidad Entrega Ciega: oculta el saldo teórico y la diferencia durante el arqueo. */
    val esCierreCiego: Boolean
        get() = if (!posConfig.estaVigente) true else posConfig.caja.entregaCiegaTurno

    /** La config no se pudo leer: se mantiene ciego por seguridad y se avisa en UI. */
    val configPosNoLeida: Boolean
        get() = !posConfig.estaVigente
}
