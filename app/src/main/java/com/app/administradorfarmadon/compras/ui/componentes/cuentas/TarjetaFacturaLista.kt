package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual
import com.app.administradorfarmadon.compras.logica.InfoVencimientoHumano
import com.app.administradorfarmadon.compras.logica.calcularVencimientoHumano
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualFactura
import com.app.administradorfarmadon.compras.logica.facturaConEstadoSinRespaldo
import com.app.administradorfarmadon.compras.logica.facturaSaldada
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TextoAutoAjustadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronRight
import java.util.Locale

/**
 * Modelo inmutable y precalculado para cada tarjeta de factura en el directorio (R34).
 * Traslada el costo de regex, cálculos de estado, vencimiento y parseo de fechas fuera
 * del bucle de dibujo de Compose.
 */
data class ItemFacturaUi(
    val id: String,
    val numeroFactura: String,
    val estadoMostrado: String,
    val colorMostrado: Color,
    val montoPrincipal: String,
    val colorMonto: Color,
    val lineaSecundaria: String,
    val textoVence: String,
    val textoNotaCredito: String?,
    val tieneMicroBarra: Boolean,
    val fraccionMicroBarra: Float,
    val sinRespaldo: Boolean,
    val fechaEmisionTexto: String = "",
    val proveedorElegante: String = "",
    val inicialesProveedor: String = "PR",
    val metaProveedor: String = "",
    val fechaVencimientoTexto: String = "—",
    val conteoVencimiento: String = "",
    val esVencida: Boolean = false,
    val esAnulada: Boolean = false,
    val esPagada: Boolean = false,
    val montoOriginalTachado: String? = null,
    val saldoSublinea: String = ""
)

/**
 * Mapea una [FacturaCompra] a su representación visual estática [ItemFacturaUi].
 * Se ejecuta una sola vez fuera de la composición de cada fila (R34).
 */
fun mapearItemFacturaUi(
    factura: FacturaCompra,
    simboloMoneda: String
): ItemFacturaUi {
    val estadoVisual = clasificarEstadoVisualFactura(factura)
    val colorEstado = colorEstadoFacturaVisual(estadoVisual)
    val saldo = factura.saldoPendienteReal
    val totalEfectivo = factura.totalEfectivo
    val abonado = factura.totalAbonadoReal
    val vencimiento = calcularVencimientoHumano(factura)
    val saldada = facturaSaldada(factura)
    val sinRespaldo = facturaConEstadoSinRespaldo(factura)
    val esAnulada = estadoVisual == EstadoFacturaVisual.ANULADA
    val sinMonto = estadoVisual == EstadoFacturaVisual.SIN_MONTO
    val sinTotalFijo = estadoVisual == EstadoFacturaVisual.SIN_TOTAL_FIJO

    val sinTotalFijoCubierta = sinTotalFijo && saldo <= 0.01 && abonado > 0.01

    val estadoMostrado = when {
        sinRespaldo -> "Revisar"
        saldada && (estadoVisual == EstadoFacturaVisual.PENDIENTE ||
            estadoVisual == EstadoFacturaVisual.VENCIDA ||
            estadoVisual == EstadoFacturaVisual.CONTADO_VENCIDO) -> "Pagada"
        sinTotalFijo && sinTotalFijoCubierta -> "Pagada · entrega parcial"
        sinTotalFijo -> "Por pagar · entrega parcial"
        estadoVisual == EstadoFacturaVisual.PENDIENTE -> "Por pagar"
        else -> estadoVisual.rotulo
    }
    val colorMostrado = when {
        sinRespaldo -> EstiloApple.ambar
        saldada && (estadoVisual == EstadoFacturaVisual.PENDIENTE ||
            estadoVisual == EstadoFacturaVisual.VENCIDA ||
            estadoVisual == EstadoFacturaVisual.CONTADO_VENCIDO) -> EstiloApple.verde
        sinTotalFijo && sinTotalFijoCubierta -> EstiloApple.verde
        else -> colorEstado
    }

    val montoPrincipal = when {
        esAnulada -> "Anulada"
        sinMonto -> "Sin monto"
        sinTotalFijoCubierta -> formatoMonto(simboloMoneda, 0.0)
        sinTotalFijo -> formatoMonto(simboloMoneda, saldo.takeIf { it > 0.01 } ?: factura.totalEfectivo)
        sinRespaldo -> formatoMonto(simboloMoneda, saldo)
        saldada -> formatoMonto(simboloMoneda, factura.totalEfectivo)
        else -> formatoMonto(simboloMoneda, saldo)
    }
    val colorMonto = when {
        esAnulada || sinMonto -> FDColors.TextTertiary
        sinTotalFijoCubierta -> EstiloApple.verde
        else -> FDColors.TextPrimary
    }

    val fechaTexto = factura.fechaEmision.ifBlank { factura.fechaRegistro }
    val proveedorLimpio = formatearNombreProveedorElegante(factura.proveedorNombre)
    val lineaSecundaria = if (fechaTexto.isNotBlank()) "$proveedorLimpio · $fechaTexto" else proveedorLimpio

    val mostrarVence = !esAnulada && !sinMonto && !saldada
    val textoVence = when {
        !mostrarVence -> ""
        sinRespaldo -> vencimiento.textoTarjeta
        else -> etiquetaVencimientoFactura(factura, estadoVisual, vencimiento)
    }

    val textoNotaCredito = if (textoVence.isBlank() && factura.totalAjustes > 0.01) {
        "NC ${formatoMonto(simboloMoneda, factura.totalAjustes)}"
    } else null

    val tieneMicroBarra = !saldada && !esAnulada && !sinTotalFijo && totalEfectivo > 0.01 && abonado > 0.01
    val fraccionMicroBarra = if (tieneMicroBarra) (abonado / totalEfectivo).toFloat().coerceIn(0f, 1f) else 0f

    val iniciales = proveedorLimpio
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "PR" }

    val metaProveedor = when {
        factura.rucProveedor.isNotBlank() -> "RUC ${factura.rucProveedor}"
        factura.pedidoNumeroOrden.isNotBlank() -> factura.pedidoNumeroOrden
        else -> ""
    }

    val fechaVencimientoTexto = when {
        esAnulada -> "—"
        factura.esContado -> "Contado"
        factura.fechaVencimientoPago.isNotBlank() -> factura.fechaVencimientoPago
        else -> "—"
    }

    val conteoVencimiento = when {
        esAnulada -> "Sin vencimiento"
        saldada -> "Liquidada"
        sinTotalFijo -> "Entrega parcial · Recibido ${formatoMonto(simboloMoneda, totalEfectivo)}"
        else -> vencimiento.textoTarjeta.ifBlank { "—" }
    }

    val saldoSublinea = when {
        esAnulada -> ""
        sinTotalFijoCubierta -> "Abonado ${formatoMonto(simboloMoneda, abonado)}"
        saldada -> "Pagada"
        factura.totalAjustes > 0.01 -> "Orig. ${formatoMonto(simboloMoneda, factura.montoTotal)}"
        abonado > 0.01 -> "Abonado ${formatoMonto(simboloMoneda, abonado)}"
        totalEfectivo > 0.01 -> "Total ${formatoMonto(simboloMoneda, totalEfectivo)}"
        else -> ""
    }

    return ItemFacturaUi(
        id = factura.id,
        numeroFactura = factura.numeroFactura.ifBlank { "SIN N°" },
        estadoMostrado = estadoMostrado,
        colorMostrado = colorMostrado,
        montoPrincipal = montoPrincipal,
        colorMonto = colorMonto,
        lineaSecundaria = lineaSecundaria,
        textoVence = textoVence,
        textoNotaCredito = textoNotaCredito,
        tieneMicroBarra = tieneMicroBarra,
        fraccionMicroBarra = fraccionMicroBarra,
        sinRespaldo = sinRespaldo,
        fechaEmisionTexto = if (fechaTexto.isNotBlank()) "Emitida $fechaTexto" else "",
        proveedorElegante = proveedorLimpio,
        inicialesProveedor = iniciales,
        metaProveedor = metaProveedor,
        fechaVencimientoTexto = fechaVencimientoTexto,
        conteoVencimiento = conteoVencimiento,
        esVencida = vencimiento.esVencido && !saldada && !esAnulada,
        esAnulada = esAnulada,
        esPagada = saldada && !esAnulada,
        montoOriginalTachado = if (esAnulada && factura.montoTotal > 0.01) formatoMonto(simboloMoneda, factura.montoTotal) else null,
        saldoSublinea = saldoSublinea
    )
}

/**
 * Fila de factura estilo Libro Contable Apple (`12-cerebro-diseno` §R31 & §R34).
 */
@Composable
fun TarjetaFacturaLista(
    item: ItemFacturaUi,
    estaSeleccionada: Boolean,
    onSeleccionar: () -> Unit,
    modifier: Modifier = Modifier,
    esTablaCompleta: Boolean = true
) {
    val fondoFila = if (estaSeleccionada) {
        EstiloApple.acento.copy(alpha = 0.06f)
    } else {
        EstiloApple.fondoTarjeta
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(fondoFila)
            .toqueApple(enabled = true, onClick = onSeleccionar)
            .padding(start = 0.dp, end = 24.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(42.dp)
                    .background(if (estaSeleccionada) EstiloApple.acento else Color.Transparent)
            )

            Box(modifier = Modifier.width(5.dp))

            if (esTablaCompleta) {
                // 1. Proveedor y Comprobante (44%)
                Column(
                    modifier = Modifier.weight(0.44f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextoAutoAjustadoApple(
                        texto = item.proveedorElegante,
                        tamanoMax = 15.sp,
                        tamanoMin = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val metaComprobante = buildString {
                        append(item.numeroFactura)
                        if (item.fechaEmisionTexto.isNotBlank()) {
                            append(" · ")
                            append(item.fechaEmisionTexto)
                        }
                    }
                    Text(
                        text = metaComprobante,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (item.esAnulada) FDColors.TextTertiary else FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 2. Estado y Vencimiento (30%)
                Column(
                    modifier = Modifier.weight(0.30f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(item.colorMostrado)
                        )
                        Text(
                            text = item.estadoMostrado,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (item.esAnulada) FDColors.TextTertiary else FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val textoVence = when {
                        item.conteoVencimiento.isBlank() -> item.fechaVencimientoTexto
                        item.fechaVencimientoTexto.isBlank() ||
                            item.fechaVencimientoTexto == "—" ||
                            item.conteoVencimiento.contains(item.fechaVencimientoTexto) -> item.conteoVencimiento
                        else -> "${item.fechaVencimientoTexto} · ${item.conteoVencimiento}"
                    }
                    Text(
                        text = textoVence,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = if (item.esVencida) FontWeight.Medium else FontWeight.Normal,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (item.esVencida) EstiloApple.rojo else FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 3. Saldo (22%)
                Column(
                    modifier = Modifier.weight(0.22f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = item.montoPrincipal,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = item.colorMonto,
                        maxLines = 1
                    )
                    if (item.montoOriginalTachado != null) {
                        Text(
                            text = item.montoOriginalTachado,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                textDecoration = TextDecoration.LineThrough,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextTertiary,
                            maxLines = 1
                        )
                    } else if (item.saldoSublinea.isNotBlank()) {
                        Text(
                            text = item.saldoSublinea,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = if (item.esPagada) FontWeight.Medium else FontWeight.Normal,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (item.esPagada) EstiloApple.verde else FDColors.TextTertiary,
                            maxLines = 1
                        )
                    }
                    if (item.tieneMicroBarra) {
                        BarraProgresoSutil(item.fraccionMicroBarra, item.colorMostrado)
                    }
                }

                // 4. Chevron
                Box(
                    modifier = Modifier.width(24.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        imageVector = FeatherIcons.ChevronRight,
                        contentDescription = null,
                        tint = if (estaSeleccionada) EstiloApple.acento else FDColors.TextTertiary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            } else {
                // Diseño compacto cuando el ancho es reducido (< 640dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(item.colorMostrado)
                            )
                            Text(
                                text = item.numeroFactura,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = item.montoPrincipal,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = item.colorMonto,
                            maxLines = 1
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.lineaSecundaria,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = item.conteoVencimiento,
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = if (item.esVencida) EstiloApple.rojo else FDColors.TextTertiary,
                            maxLines = 1
                        )
                    }
                }
            }
    }
}

@Composable
private fun BarraProgresoSutil(fraccion: Float, color: Color) {
    val pista = EstiloApple.fondoPista
    Canvas(
        modifier = Modifier
            .width(58.dp)
            .height(3.dp)
            .clip(CircleShape)
    ) {
        val radio = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = pista, topLeft = Offset.Zero, size = size, cornerRadius = radio)
        drawRoundRect(
            color = color,
            topLeft = Offset.Zero,
            size = Size(size.width * fraccion, size.height),
            cornerRadius = radio
        )
    }
}

/**
 * Sobrecarga de compatibilidad que mapea de inmediato y renderiza con el motor optimizado.
 */
@Composable
fun TarjetaFacturaLista(
    factura: FacturaCompra,
    estaSeleccionada: Boolean,
    simboloMoneda: String,
    onSeleccionar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val itemUi = remember(factura, simboloMoneda) {
        mapearItemFacturaUi(factura, simboloMoneda)
    }
    TarjetaFacturaLista(
        item = itemUi,
        estaSeleccionada = estaSeleccionada,
        onSeleccionar = onSeleccionar,
        modifier = modifier
    )
}

/**
 * Convierte nombres en MAYÚSCULAS cerradas ("DROGUERIA PRUEBA PRD") a formato
 * legible ("Drogueria Prueba PRD"), conservando siglas cortas (PRD, SAC, SRL, SA).
 */
private fun formatearNombreProveedorElegante(nombre: String): String {
    val limpio = nombre.trim()
    if (limpio.isEmpty()) return "Proveedor sin nombre"
    val siglas = setOf("SAC", "SRL", "SA", "EIRL", "PRD", "S.A.C.", "S.R.L.")
    return limpio
        .split(Regex("\\s+"))
        .joinToString(" ") { palabra ->
            val mayus = palabra.uppercase(Locale.ROOT)
            if (mayus in siglas || palabra.length <= 3 && palabra == mayus) {
                mayus
            } else {
                palabra.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
        }
}

/**
 * Texto corto de vencimiento, siempre neutral: el estado ya lo dice la cápsula.
 * Nunca anuncia vencimiento de una factura pagada, cubierta o anulada.
 */
private fun etiquetaVencimientoFactura(
    factura: FacturaCompra,
    estado: EstadoFacturaVisual,
    vencimiento: InfoVencimientoHumano
): String {
    if (estado == EstadoFacturaVisual.ANULADA ||
        estado == EstadoFacturaVisual.PAGADA ||
        estado == EstadoFacturaVisual.CUBIERTA_POR_NC ||
        estado == EstadoFacturaVisual.CUBIERTA_POR_CREDITO ||
        estado == EstadoFacturaVisual.SIN_MONTO
    ) {
        return ""
    }
    if (estado == EstadoFacturaVisual.VENCIDA || estado == EstadoFacturaVisual.CONTADO_VENCIDO) {
        return vencimiento.textoTarjeta
    }
    if (factura.fechaVencimientoPago.isNotBlank()) {
        return "Vence ${factura.fechaVencimientoPago}"
    }
    return "Sin vencimiento"
}

/** Formato de dinero único de la fila: símbolo del negocio y dos decimales. */
private fun formatoMonto(simbolo: String, monto: Double): String =
    "$simbolo " + String.format(Locale.US, "%,.2f", monto)
