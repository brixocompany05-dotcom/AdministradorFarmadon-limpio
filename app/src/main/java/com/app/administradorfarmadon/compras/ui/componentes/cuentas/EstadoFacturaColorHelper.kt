package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.ui.graphics.Color
import com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualFactura
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra

/**
 * Ayudante visual de colores para estados de facturas de compra en Compose UI (R5, R23).
 *
 * Desacopla la lógica pura JVM de [EstadoFacturaVisual] de las dependencias gráficas de Android Compose.
 */

/**
 * Devuelve el color corporativo asociado al estado visual de la factura.
 *
 * @param estado Estado visual clasificado ([EstadoFacturaVisual]).
 * @return [Color] correspondiente de la paleta institucional [FDColors].
 */
fun colorEstadoFacturaVisual(estado: EstadoFacturaVisual): Color {
    return when (estado) {
        EstadoFacturaVisual.ANULADA -> FDColors.Error
        EstadoFacturaVisual.CUBIERTA_POR_NC -> FDColors.Success
        EstadoFacturaVisual.CUBIERTA_POR_CREDITO -> FDColors.Success
        EstadoFacturaVisual.PAGADA -> FDColors.Success
        EstadoFacturaVisual.CONTADO_VENCIDO -> FDColors.Error
        EstadoFacturaVisual.VENCIDA -> FDColors.Error
        EstadoFacturaVisual.ABONO_PARCIAL -> FDColors.Warning
        EstadoFacturaVisual.AJUSTE_PARCIAL -> FDColors.Warning
        EstadoFacturaVisual.SIN_TOTAL_FIJO -> FDColors.Warning
        EstadoFacturaVisual.PENDIENTE -> FDColors.Warning
        EstadoFacturaVisual.SIN_MONTO -> FDColors.TextTertiary
    }
}

/**
 * Función canónica pública que devuelve el par (rótulo, color) para cualquier pantalla UI Compose.
 *
 * @param factura Documento comercial a clasificar.
 * @return Par con el rótulo legible y el [Color] Compose institucional.
 */
fun rotuloYColorEstadoFactura(factura: FacturaCompra): Pair<String, Color> {
    val estado = clasificarEstadoVisualFactura(factura)
    return Pair(estado.rotulo, colorEstadoFacturaVisual(estado))
}
