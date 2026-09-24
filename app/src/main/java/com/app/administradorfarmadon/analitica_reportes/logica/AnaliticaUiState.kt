package com.app.administradorfarmadon.analitica_reportes.logica

import com.app.administradorfarmadon.analitica_reportes.modelo.*
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Estado general de UI para la pantalla de Analítica y Reportes (SaaS Enterprise).
 * Define con honestidad si está cargando, si hubo error o si los datos se calcularon con éxito (R3/R8).
 */
sealed interface AnaliticaUiState {
    data object Loading : AnaliticaUiState
    data class Error(val mensaje: String) : AnaliticaUiState
    data class Exito(
        val metricas: MetricasVentas,
        val estadoCaja: EstadoCaja,
        val rentabilidad: RentabilidadAnalytics,
        val inventario: InventarioAnalytics,
        val compras: ComprasAnalytics,
        val clientes: ClientesAnalytics,
        val listaVentas: List<Venta>,
        val listaDevoluciones: List<DevolucionVenta>,
        val listaMovimientosCaja: List<MovimientoCaja> = emptyList(),
        val metodosConfigurados: List<InstanciaPago> = emptyList(),
        val esVacio: Boolean,
        val estaActualizando: Boolean = false,
        val leidoEnMs: Long = 0L,
        val fuentesOK: Set<FuenteDatos> = FuenteDatos.entries.toSet(),
        val fuentesFallidas: Map<FuenteDatos, String> = emptyMap(),
        val periodoEtiqueta: String = "",
        val sedeEtiqueta: String = "",
        val historialSesionesCaja: List<CajaSesion> = emptyList(),
        val estadoResultado: EstadoResultadoNegocio = EstadoResultadoNegocio(),
        val dineroYCaja: DineroYCajaAnalytics = DineroYCajaAnalytics(),
        val alertasVerdad: List<AlertaVerdadNegocio> = emptyList(),
        val conciliacionFiscal: ConciliacionFiscal = ConciliacionFiscal(),
        val conciliacionCaja: ConciliacionCaja = ConciliacionCaja(),
        val sucursales: SucursalesAnalytics = SucursalesAnalytics(),
        val insights: InsightsAnalytics = InsightsAnalytics()
    ) : AnaliticaUiState {
        val esParcial: Boolean get() = fuentesFallidas.isNotEmpty()
    }
}
