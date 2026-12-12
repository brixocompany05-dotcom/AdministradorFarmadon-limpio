package com.app.administradorfarmadon.analitica_reportes.modelo

import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

// ═════════════════════════════════════════════════════════════════════════════
// CAPA MODELO (MOLDES): CONTRATOS, ENUMS Y ESTADOS DE ANALÍTICA Y REPORTES
// ═════════════════════════════════════════════════════════════════════════════

/**
 * Catálogo canónico de períodos de análisis financiero y operativo (F2 Reloj Servidor).
 */
enum class PeriodoAnalitica(val label: String) {
    HOY("Hoy"),
    AYER("Ayer"),
    ULTIMOS_7_DIAS("Últimos 7 días"),
    ULTIMOS_15_DIAS("Últimos 15 días"),
    ULTIMOS_30_DIAS("Últimos 30 días"),
    ESTE_MES("Este Mes"),
    MES_ANTERIOR("Mes Anterior"),
    MES("Mes Específico"),
    PERSONALIZADO("Rango Personalizado")
}

/**
 * Fuentes de datos de las que se nutre el módulo de analítica (R3/R8/R19).
 * Permite identificar con honestidad qué fuentes sincronizaron y cuáles fallaron de forma aislada.
 */
enum class FuenteDatos(val label: String, val esCritica: Boolean) {
    VENTAS("Ventas y Facturación POS", esCritica = true),
    CAJA("Caja y Movimientos de Gaveta", esCritica = false),
    INVENTARIO("Inventario y Stock", esCritica = false),
    COMPRAS("Compras a Proveedores", esCritica = false),
    FACTURACION("Facturación Electrónica (SUNAT)", esCritica = false),
    FIADO("Fiado y cuentas por cobrar", esCritica = false)
}

/**
 * Conciliación fiscal entre ventas registradas en POS y comprobantes electrónicos emitidos.
 */
data class ConciliacionFiscal(
    val totalVentasNoAnuladas: Int = 0,
    val totalDocumentosFiscales: Int = 0,
    val aceptados: Int = 0,
    val pendientes: Int = 0,
    val rechazados: Int = 0,
    val enviados: Int = 0,
    val anulados: Int = 0,
    val diferenciaEmitidosVsFiscal: Int = 0
)

/**
 * Conciliación financiera de caja entre movimientos de gaveta y ventas según POS.
 */
data class ConciliacionCaja(
    val hayDiferencia: Boolean = false,
    val diferenciaTotal: Double = 0.0,
    val hayMovimientosSinMetodo: Boolean = false,
    val sumCajaMovimientos: Map<String, Double> = emptyMap(),
    val ventasSegunPOS: Map<String, Double> = emptyMap(),
    val ventasSegunPunteroCaja: Map<String, Double> = emptyMap(),
    val diferenciasPorMetodo: Map<String, Double> = emptyMap()
)

/**
 * Estado de carga y frescura de cada fuente de datos (R8/R11).
 * @deprecated Reemplazado por el modelo SSOT en [AnaliticaUiState.Exito.fuentesOK] y [AnaliticaUiState.Exito.fuentesFallidas].
 */
@Deprecated("Usar fuentesOK y fuentesFallidas de AnaliticaUiState.Exito (SSOT R25)")
data class EstadoCargaModulo(
    val fuente: FuenteDatos,
    val cargando: Boolean = false,
    val error: String? = null,
    val ultimaActualizacionMs: Long = 0L
)

/**
 * Información representativa de una sucursal para navegación y consolidación multisede.
 */
data class SucursalInfo(
    val id: String,
    val nombre: String,
    val activa: Boolean = true,
    val esPrincipal: Boolean = false
)

/**
 * Métricas consolidadas de ventas para un período y sede (R13).
 */
data class MetricasVentas(
    val ventasBrutas: Double = 0.0,
    val devoluciones: Double = 0.0,
    val ventasNetas: Double = 0.0,
    val costoBruto: Double = 0.0,
    val costoDevuelto: Double = 0.0,
    val costoNeto: Double = 0.0,
    val utilidadBruta: Double = 0.0,
    val margenBruto: Double = 0.0,
    val igvTotal: Double = 0.0,
    val cantidadTransacciones: Int = 0,
    val ticketPromedio: Double = 0.0,
    val tieneCostosEstimados: Boolean = false,
    val porcentajeSinCostoCongelado: Double = 0.0,
    val cantidadVentasSinCosto: Int = 0,
    val ventasPorMetodo: Map<String, Double> = emptyMap(),
    val ticketsPorMetodo: Map<String, Int> = emptyMap()
) {
    /** Vendido a crédito en el período: es POR COBRAR, nunca dinero cobrado hoy. */
    val fiadoOtorgado: Double get() = ventasPorMetodo[CuentaCorrienteContrato.TIPO_PAGO] ?: 0.0

    /** Lo vendido y cobrado en el acto en el período (ventas netas sin el fiado). */
    val vendidoCobradoEnElActo: Double get() = ventasNetas - fiadoOtorgado
}

/** Un cliente que hoy debe en la sede en vista (saldo vivo, no del período). */
data class DeudorFiado(
    val nombre: String = "",
    val documento: String = "",
    val saldo: Double = 0.0,
    val venceMs: Long = 0L,
    val estaVencida: Boolean = false
)

/**
 * Control de fiado para Analítica y Reportes.
 *
 * Tres bandejas que jamás se mezclan:
 * - [vendidoFiadoPeriodo]: ventas a crédito del período (por cobrar).
 * - [abonosCobradosPeriodo]: cobranza de fiados que entró a caja en el período
 *   (puede venir de ventas de días anteriores; NO es venta nueva).
 * - [saldoPorCobrarActual] / [deudores]: la deuda viva HOY en la sede en vista.
 *
 * [saldoActualLegible] / [abonosLegibles] distinguen "cero real" de "no se
 * pudo leer": si una fuente falló, la pantalla lo declara en vez de mostrar 0.
 */
data class FiadoAnalytics(
    val vendidoFiadoPeriodo: Double = 0.0,
    val ticketsFiadoPeriodo: Int = 0,
    val abonosCobradosPeriodo: Double = 0.0,
    val abonosPorMetodoPeriodo: Map<String, Double> = emptyMap(),
    val cantidadAbonosPeriodo: Int = 0,
    val saldoPorCobrarActual: Double = 0.0,
    val clientesConDeuda: Int = 0,
    val cantidadVencidas: Int = 0,
    val montoVencido: Double = 0.0,
    val deudores: List<DeudorFiado> = emptyList(),
    val saldoActualLegible: Boolean = true,
    val abonosLegibles: Boolean = true
) {
    /** Movimiento neto del período: cuánto creció la deuda por operar (no es el saldo total). */
    val netoPeriodo: Double get() = vendidoFiadoPeriodo - abonosCobradosPeriodo

    val hayDatosFiado: Boolean
        get() = vendidoFiadoPeriodo > 0.001 || abonosCobradosPeriodo > 0.001 ||
            saldoPorCobrarActual > 0.001 || deudores.isNotEmpty()
}

/**
 * Estado general de UI para la pantalla de Analítica y Reportes (SaaS Enterprise).
 * Definido en capa lógica (R6): com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaUiState.
 */
typealias AnaliticaUiState = com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaUiState
