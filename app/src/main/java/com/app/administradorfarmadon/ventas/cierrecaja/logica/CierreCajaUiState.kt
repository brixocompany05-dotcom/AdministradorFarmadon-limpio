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
    val montoSugeridoMovimiento: Double? = null,
    val movimientoEditando: MovimientoCaja? = null,
    val movimientoEliminandoId: String? = null,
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
    val imprimiendoReporte: Boolean = false,
    val detalleTurnoHistorial: DetalleTurnoCerrado = DetalleTurnoCerrado()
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
}

data class ResumenVentaTurno(
    val id: String = "",
    val numeroCompleto: String = "",
    val total: Double = 0.0,
    val totalItems: Int = 0,
    val fechaHoraMs: Long = 0L,
    val estado: String = "COMPLETADA"
)

data class ResumenDevolucionTurno(
    val id: String = "",
    val numeroVenta: String = "",
    val montoReembolso: Double = 0.0,
    val metodoReembolso: String = "EFECTIVO",
    val motivo: String = "",
    val tipoDevolucion: String = "DEVOLUCION",
    val fechaMs: Long = 0L
)

data class DetalleTurnoCerrado(
    val sesionId: String = "",
    val cargando: Boolean = false,
    val ventas: List<ResumenVentaTurno> = emptyList(),
    val movimientosManuales: List<MovimientoCaja> = emptyList(),
    val devoluciones: List<ResumenDevolucionTurno> = emptyList()
)
