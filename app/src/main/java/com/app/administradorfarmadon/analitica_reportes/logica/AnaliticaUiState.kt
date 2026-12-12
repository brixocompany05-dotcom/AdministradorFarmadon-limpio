package com.app.administradorfarmadon.analitica_reportes.logica

import com.app.administradorfarmadon.analitica_reportes.modelo.*
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Estado general de UI para la pantalla de Analítica y Reportes (SaaS Enterprise).
 * Define con honestidad si está cargando, si hubo error o si los datos se calcularon con éxito (R3/R8).
 * Sigue el modelo Padre-Hijos (R25 / SSOT) donde toda proyección de detalle (venta, factura de compra)
 * se deriva reactivamente a partir de IDs seleccionados sin duplicar copias locales ni generar huérfanos.
 */
sealed interface AnaliticaUiState {
    data object Loading : AnaliticaUiState
    data class Error(val mensaje: String) : AnaliticaUiState

    /**
     * Estado inmutable canónico de analítica calculada con éxito.
     * Centraliza todas las métricas de negocio, finanzas, inventario y auditoría (F1-F9).
     */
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
        val fiado: FiadoAnalytics = FiadoAnalytics(),
        val alertasVerdad: List<AlertaVerdadNegocio> = emptyList(),
        val conciliacionFiscal: ConciliacionFiscal = ConciliacionFiscal(),
        val conciliacionCaja: ConciliacionCaja = ConciliacionCaja(),
        val sucursales: SucursalesAnalytics = SucursalesAnalytics(),
        val insights: InsightsAnalytics = InsightsAnalytics(),
        val monedaSimbolo: String = "S/",
        val impuestoTasa: Double = 0.18,
        val facturaCompraSeleccionadaId: String? = null,
        val ventaSeleccionadaId: String? = null
    ) : AnaliticaUiState {
        val esParcial: Boolean get() = fuentesFallidas.isNotEmpty()

        /** Factura de compra seleccionada para modal/drill-down derivada reactivamente del catálogo en memoria (SSOT R25). */
        val facturaCompraSeleccionada: FacturaCompra? get() = compras.facturas.find { it.id == facturaCompraSeleccionadaId }

        /** Venta seleccionada para modal/drill-down derivada reactivamente de la lista de ventas del período (SSOT R25). */
        val ventaSeleccionada: Venta? get() = listaVentas.find { it.id == ventaSeleccionadaId }
    }
}

