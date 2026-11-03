package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra

/**
 * Vocabulario canónico único de estados visuales de Facturas de Compra (R1, R3, R5.1).
 * Clasificación pura JVM desacoplada del framework de interfaz gráfica.
 */
enum class EstadoFacturaVisual(val rotulo: String) {
    PAGADA("Pagada"),
    ABONO_PARCIAL("Abono parcial"),
    CUBIERTA_POR_NC("Cubierta por NC"),
    CUBIERTA_POR_CREDITO("Cubierta por crédito"),
    PENDIENTE("Pendiente"),
    VENCIDA("Vencida"),
    CONTADO_VENCIDO("Contado vencido"),
    ANULADA("Anulada"),
    SIN_MONTO("Sin monto")
}

/**
 * Clasifica de forma pura en JVM el estado visual de una factura de compra (R1, R3, R25).
 *
 * Una factura de crédito con saldo y fecha de pago pasada se marca [VENCIDA]:
 * la lista y el detalle deben decir "Vencida", no solo "Pendiente". El estado
 * de contado vencido conserva su propio rótulo porque su causa es distinta.
 *
 * @param factura Documento comercial a evaluar.
 * @return [EstadoFacturaVisual] canónico correspondiente.
 */
fun clasificarEstadoVisualFactura(factura: FacturaCompra): EstadoFacturaVisual {
    return when {
        factura.esAnulada -> EstadoFacturaVisual.ANULADA
        factura.totalPapel <= 0.01 && factura.totalAbonadoReal <= 0.01 -> EstadoFacturaVisual.SIN_MONTO
        factura.esCubiertaPorNotaCredito -> EstadoFacturaVisual.CUBIERTA_POR_NC
        factura.esCubiertaPorCredito -> EstadoFacturaVisual.CUBIERTA_POR_CREDITO
        factura.esTotalmentePagada -> EstadoFacturaVisual.PAGADA
        factura.esContado -> EstadoFacturaVisual.CONTADO_VENCIDO
        calcularVencimientoHumano(factura).esVencido -> EstadoFacturaVisual.VENCIDA
        factura.totalAbonadoReal > 0.01 || factura.totalAjustes > 0.01 -> EstadoFacturaVisual.ABONO_PARCIAL
        else -> EstadoFacturaVisual.PENDIENTE
    }
}
