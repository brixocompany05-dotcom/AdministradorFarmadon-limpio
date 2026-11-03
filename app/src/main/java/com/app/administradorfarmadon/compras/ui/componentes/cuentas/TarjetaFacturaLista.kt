package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual
import com.app.administradorfarmadon.compras.logica.calcularVencimientoHumano
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualFactura
import com.app.administradorfarmadon.compras.logica.facturaConEstadoSinRespaldo
import com.app.administradorfarmadon.compras.logica.facturaSaldada
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Tarjeta de una factura en el directorio de Cuentas por Pagar.
 *
 * Jerarquía: el número de factura identifica el documento; el saldo pendiente
 * (no el total) es la cifra principal de una cuenta por pagar. El vencimiento
 * se muestra con su estado real ("Venció hace 4 días", "Vence hoy"), y una
 * barra fina resume cuánto se abonó del total efectivo.
 */
@Composable
fun TarjetaFacturaLista(
    factura: FacturaCompra,
    estaSeleccionada: Boolean,
    simboloMoneda: String,
    onSeleccionar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estadoVisual = clasificarEstadoVisualFactura(factura)
    val colorEstado = colorEstadoFacturaVisual(estadoVisual)
    val saldo = factura.saldoPendienteReal
    val vencimiento = calcularVencimientoHumano(factura)
    val saldada = facturaSaldada(factura)
    val sinRespaldo = facturaConEstadoSinRespaldo(factura)
    val esAnulada = estadoVisual == EstadoFacturaVisual.ANULADA
    val sinMonto = estadoVisual == EstadoFacturaVisual.SIN_MONTO
    val esCubierta = estadoVisual == EstadoFacturaVisual.CUBIERTA_POR_NC ||
        estadoVisual == EstadoFacturaVisual.CUBIERTA_POR_CREDITO
    val esVencida = estadoVisual == EstadoFacturaVisual.VENCIDA ||
        estadoVisual == EstadoFacturaVisual.CONTADO_VENCIDO

    val estadoMostrado = when {
        sinRespaldo -> "Revisar"
        saldada && (estadoVisual == EstadoFacturaVisual.PENDIENTE ||
            estadoVisual == EstadoFacturaVisual.VENCIDA ||
            estadoVisual == EstadoFacturaVisual.CONTADO_VENCIDO) -> "Pagada"
        else -> estadoVisual.rotulo
    }
    val colorMostrado = when {
        sinRespaldo -> FDColors.Warning
        saldada && (estadoVisual == EstadoFacturaVisual.PENDIENTE ||
            estadoVisual == EstadoFacturaVisual.VENCIDA ||
            estadoVisual == EstadoFacturaVisual.CONTADO_VENCIDO) -> FDColors.Success
        else -> colorEstado
    }

    val montoPrincipal = when {
        esAnulada -> "Anulada"
        sinMonto -> "Sin monto"
        sinRespaldo -> formatoMonto(simboloMoneda, saldo)
        saldada -> formatoMonto(simboloMoneda, factura.totalEfectivo)
        else -> formatoMonto(simboloMoneda, saldo)
    }
    val conceptoMonto = when {
        esAnulada || sinMonto -> "Sin deuda"
        saldada -> if (esCubierta) "Total cubierto" else "Total cancelado"
        else -> "Saldo pendiente"
    }
    val colorMonto = when {
        esAnulada -> FDColors.Error
        sinMonto -> FDColors.TextTertiary
        sinRespaldo -> FDColors.Warning
        saldada -> FDColors.TextPrimary
        esVencida -> FDColors.Error
        else -> FDColors.TextPrimary
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (estaSeleccionada) EstiloApple.acento.copy(alpha = 0.09f) else Color.Transparent
                )
                .clickable(onClick = onSeleccionar)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Indicador vertical sutil estilo Apple Split View
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (estaSeleccionada) EstiloApple.acento else Color.Transparent)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Fila 1: Número de factura + Badge de estado + Monto
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = factura.numeroFactura.ifBlank { "SIN N°" },
                            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = if (esAnulada) FDColors.Error else FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = colorMostrado.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = estadoMostrado,
                                style = EstiloApple.auxiliar.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = colorMostrado,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = montoPrincipal,
                            style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = colorMonto,
                            maxLines = 1
                        )
                        Text(
                            text = conceptoMonto,
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1
                        )
                    }
                }

                // Fila 2: Proveedor
                Text(
                    text = factura.proveedorNombre.uppercase().ifBlank { "PROVEEDOR SIN NOMBRE" },
                    style = EstiloApple.cuerpo.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = if (esAnulada) FDColors.Error.copy(alpha = 0.65f) else FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Fila 3: Metadatos (Fecha, orden o vencimiento)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val infoFecha = buildString {
                        val fecha = factura.fechaEmision.ifBlank { factura.fechaRegistro }
                        if (fecha.isNotBlank()) append(fecha)
                        if (factura.pedidoNumeroOrden.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append("Ord. ${factura.pedidoNumeroOrden}")
                        }
                    }
                    Text(
                        text = infoFecha.ifBlank { "Sin fecha" },
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    val mostrarVence = !esAnulada && !sinMonto && !saldada
                    val (textoVence, colorVence) = when {
                        !mostrarVence -> "" to FDColors.TextTertiary
                        sinRespaldo -> vencimiento.textoTarjeta to
                            if (vencimiento.esVencido) FDColors.Error else FDColors.Warning
                        else -> etiquetaVencimientoFactura(factura, estadoVisual, vencimiento)
                    }

                    if (textoVence.isNotBlank()) {
                        Text(
                            text = textoVence,
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = colorVence,
                            maxLines = 1
                        )
                    } else if (factura.totalAjustes > 0.01) {
                        Text(
                            text = "NC ${formatoMonto(simboloMoneda, factura.totalAjustes)}",
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.Warning,
                            maxLines = 1
                        )
                    }
                }

                if (sinRespaldo) {
                    Text(
                        text = "El estado dice pagada, pero el saldo no está respaldado.",
                        style = EstiloApple.auxiliar.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.Warning,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        HorizontalDivider(
            color = Color(0x1F000000),
            thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

/**
 * Texto corto de vencimiento y su color. Nunca dice "vence" de una factura
 * pagada, cubierta o anulada; para ellas el estado ya lo explica la tarjeta.
 */
private fun etiquetaVencimientoFactura(
    factura: FacturaCompra,
    estado: EstadoFacturaVisual,
    vencimiento: com.app.administradorfarmadon.compras.logica.InfoVencimientoHumano
): Pair<String, Color> {
    if (estado == EstadoFacturaVisual.ANULADA ||
        estado == EstadoFacturaVisual.PAGADA ||
        estado == EstadoFacturaVisual.CUBIERTA_POR_NC ||
        estado == EstadoFacturaVisual.CUBIERTA_POR_CREDITO ||
        estado == EstadoFacturaVisual.SIN_MONTO
    ) {
        return "" to FDColors.TextTertiary
    }
    if (estado == EstadoFacturaVisual.VENCIDA || estado == EstadoFacturaVisual.CONTADO_VENCIDO) {
        return vencimiento.textoTarjeta to FDColors.Error
    }
    if (vencimiento.esAlertaPronta) {
        return vencimiento.textoTarjeta to FDColors.Warning
    }
    if (factura.fechaVencimientoPago.isNotBlank()) {
        return "Vence: ${factura.fechaVencimientoPago}" to FDColors.TextTertiary
    }
    return "Sin fecha de pago" to FDColors.TextTertiary
}

/** Formato de dinero único de la tarjeta: símbolo del negocio y dos decimales. */
private fun formatoMonto(simbolo: String, monto: Double): String =
    "$simbolo " + String.format(Locale.US, "%,.2f", monto)
