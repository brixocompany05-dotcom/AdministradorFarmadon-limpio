package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra

/**
 * Vocabulario canónico único de estados visuales de Facturas de Compra (R1, R3, R5.1).
 * Clasificación pura JVM desacoplada del framework de interfaz gráfica.
 */
enum class EstadoFacturaVisual(val rotulo: String) {
    PAGADA("Pagada"),
    ABONO_PARCIAL("Abono parcial"),
    AJUSTE_PARCIAL("Ajuste parcial"),
    CUBIERTA_POR_NC("Cubierta por NC"),
    CUBIERTA_POR_CREDITO("Cubierta por crédito"),
    PENDIENTE("Pendiente"),
    VENCIDA("Vencida"),
    CONTADO_VENCIDO("Contado vencido"),
    SIN_TOTAL_FIJO("Sin total fijo"),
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
        factura.esSinTotalFijo -> EstadoFacturaVisual.SIN_TOTAL_FIJO
        factura.totalPapel <= 0.01 && factura.totalAbonadoReal <= 0.01 -> EstadoFacturaVisual.SIN_MONTO
        factura.esCubiertaPorNotaCredito -> EstadoFacturaVisual.CUBIERTA_POR_NC
        factura.esCubiertaPorCredito -> EstadoFacturaVisual.CUBIERTA_POR_CREDITO
        factura.esTotalmentePagada -> EstadoFacturaVisual.PAGADA
        // Un pago parcial es un pago parcial, aunque la condición sea contado:
        // el saldo restante no se marca "vencido" mientras la entrega siga en curso.
        factura.totalAjustes > 0.01 && factura.totalAbonadoReal <= 0.01 -> EstadoFacturaVisual.AJUSTE_PARCIAL
        factura.totalAbonadoReal > 0.01 || factura.totalAjustes > 0.01 -> EstadoFacturaVisual.ABONO_PARCIAL
        factura.esContado -> EstadoFacturaVisual.CONTADO_VENCIDO
        calcularVencimientoHumano(factura).esVencido -> EstadoFacturaVisual.VENCIDA
        else -> EstadoFacturaVisual.PENDIENTE
    }
}
