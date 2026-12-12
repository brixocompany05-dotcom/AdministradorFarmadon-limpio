package com.app.administradorfarmadon.compras.ui.componentes.historial

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.logica.calcularTotalesDetalleOrden
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualDetalle
import com.app.administradorfarmadon.compras.logica.fechasParaFiltroPedido
import com.app.administradorfarmadon.compras.logica.fechaVisiblePedido
import com.app.administradorfarmadon.compras.logica.montoPrincipalHistorial
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TextoAutoAjustadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Modelo inmutable ligero precalculado para cada fila del Historial (R34).
 * Evita cualquier cálculo de fechas, totales o strings durante el scroll del LazyColumn.
 */
data class ItemHistorialUi(
    val id: String,
    val proveedorElegante: String,
    val estadoTexto: String,
    val colorEstado: Color,
    val montoTexto: String,
    val esMontoNumerico: Boolean,
    val lineaSecundaria: String,
    val sinTimestamps: Boolean,
    val etiquetaDerechaTexto: String,
    val etiquetaDerechaColor: Color,
    val tieneAjusteParcial: Boolean,
    val fraccionAjusteParcial: Float
)

/**
 * Precalcula el estado UI de un pedido para renderizado instantáneo en scroll (R34).
 */
fun mapearItemHistorialUi(pedido: PedidoCompra, simboloMoneda: String): ItemHistorialUi {
    val totales = calcularTotalesDetalleOrden(pedido)
    val visual = clasificarEstadoVisualDetalle(pedido, totales)
    val colorEstado = when (pedido.estado) {
        "RECIBIDO" -> if (visual.tieneDeuda) EstiloApple.ambar else EstiloApple.verde
        "COMPLETADA_AJUSTE" -> if (visual.tieneDeuda) EstiloApple.ambar else EstiloApple.verde
        "CANCELADO" -> EstiloApple.rojo
        else -> EstiloApple.ambar
    }

    val montoVisible = montoPrincipalHistorial(pedido, totales)
    val sinTimestamps = pedido.fechaEmisionMs <= 0L &&
        pedido.fechaEmision.isBlank() &&
        pedido.fechaRecepcion.isBlank() &&
        pedido.recepciones.none { it.fechaMs > 0L || it.fechaLegible.isNotBlank() }
    val fecha = fechaVisiblePedido(pedido)

    val unidadesPedidas = pedido.items.sumOf { it.cantidad }
    val unidadesDevueltas = pedido.recepciones.sumOf { it.unidadesDevueltas }
    val hayDevolucion = pedido.recepciones.any { it.esAnulacion || it.esDevolucion }
    val estadoTexto = visual.etiquetaBadge.trim().lowercase()
        .replaceFirstChar { it.uppercase() }
        .ifBlank { "Sin estado" }

    val proveedorElegante = formatearNombreProveedorHistorial(pedido.proveedorNombre)

    val lineaSecundaria = buildString {
        append(pedido.numeroOrden.ifBlank { "S/N" })
        if (fecha.isNotBlank()) {
            append(" · ")
            append(fecha)
        }
        append(" · ")
        if (pedido.estado == "CANCELADO") {
            append("${pedido.items.size} prod.")
        } else {
            append("$unidadesPedidas und.")
        }
    }

    val tieneAjusteParcial = pedido.estado == "COMPLETADA_AJUSTE" &&
        unidadesPedidas > 0 &&
        pedido.totalUnidadesRecibidas in 1 until unidadesPedidas
    val fraccionAjusteParcial = if (tieneAjusteParcial) {
        (pedido.totalUnidadesRecibidas.toFloat() / unidadesPedidas).coerceIn(0f, 1f)
    } else 0f

    val monto = montoVisible.monto
    val montoTexto = if (monto != null) {
        "$simboloMoneda ${String.format(Locale.US, "%,.2f", monto)}"
    } else {
        montoVisible.concepto
    }

    val etiquetaDerecha = when {
        hayDevolucion && unidadesDevueltas > 0 -> "Dev. $unidadesDevueltas und." to EstiloApple.ambar
        hayDevolucion -> "NC / Anulada" to EstiloApple.ambar
        tieneAjusteParcial -> "${pedido.totalUnidadesRecibidas}/$unidadesPedidas rec." to EstiloApple.ambar
        montoVisible.monto != null -> montoVisible.concepto to FDColors.TextTertiary
        else -> "" to FDColors.TextTertiary
    }

    return ItemHistorialUi(
        id = pedido.id,
        proveedorElegante = proveedorElegante,
        estadoTexto = estadoTexto,
        colorEstado = colorEstado,
        montoTexto = montoTexto,
        esMontoNumerico = monto != null,
        lineaSecundaria = lineaSecundaria,
        sinTimestamps = sinTimestamps,
        etiquetaDerechaTexto = etiquetaDerecha.first,
        etiquetaDerechaColor = etiquetaDerecha.second,
        tieneAjusteParcial = tieneAjusteParcial,
        fraccionAjusteParcial = fraccionAjusteParcial
    )
}

/**
 * Fila de orden de compra en el directorio del Historial bajo el estándar 2026
 * «Interfaz Táctil, Visual y Silenciosa» (`12-cerebro-diseno` §R31 & §R34).
 *
 * Versión optimizada: recibe un [ItemHistorialUi] precalculado para coste cero de CPU en scroll.
 */
@Composable
fun TarjetaOrdenHistorial(
    item: ItemHistorialUi,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (seleccionado) EstiloApple.acento.copy(alpha = 0.06f) else EstiloApple.fondoTarjeta
            )
            .semantics {
                selected = seleccionado
                stateDescription = if (seleccionado) "Orden seleccionada" else "Orden no seleccionada"
            }
            .toqueApple(enabled = true, onClick = onClick)
            .padding(start = 0.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Indicador vertical de selección activa (Split View iPadOS)
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(40.dp)
                .background(if (seleccionado) EstiloApple.acento else Color.Transparent)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Fila 1: Proveedor | Monto tabular
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextoAutoAjustadoApple(
                    texto = item.proveedorElegante,
                    tamanoMax = 13.5.sp,
                    tamanoMin = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FDColors.TextPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                )

                Text(
                    text = item.montoTexto,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = if (item.esMontoNumerico) 14.sp else 11.5.sp,
                        fontWeight = if (item.esMontoNumerico) FontWeight.SemiBold else FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (item.esMontoNumerico) FDColors.TextPrimary else FDColors.TextTertiary,
                    maxLines = 1
                )
            }

            // Fila 2: ORD-xxxx · Fecha · Unidades | Píldora sobria con punto de estado
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.lineaSecundaria,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.5.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (item.sinTimestamps) EstiloApple.ambar else FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Surface(
                    color = item.colorEstado.copy(alpha = 0.12f),
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(item.colorEstado)
                        )
                        Text(
                            text = item.estadoTexto,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = item.colorEstado,
                            maxLines = 1
                        )
                    }
                }
            }

            // Fila 3 (discreta, alineada a la derecha): devolución o comprobante
            if (item.etiquetaDerechaTexto.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = item.etiquetaDerechaTexto,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = item.etiquetaDerechaColor,
                        maxLines = 1
                    )
                }
            }

            // Micro-barra proporcional cuando la orden se cerró con recepción parcial
            if (item.tieneAjusteParcial) {
                val fraccion = item.fraccionAjusteParcial
                val colorPista = EstiloApple.fondoPista
                val colorBarra = EstiloApple.ambar
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                ) {
                    val radio = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = colorPista,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = radio
                    )
                    drawRoundRect(
                        color = colorBarra,
                        topLeft = Offset.Zero,
                        size = Size(size.width * fraccion, size.height),
                        cornerRadius = radio
                    )
                }
            }
        }
    }
}

/**
 * Sobrecarga compatible para invocación directa con [PedidoCompra].
 */
@Composable
fun TarjetaOrdenHistorial(
    pedido: PedidoCompra,
    simboloMoneda: String,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = remember(pedido, simboloMoneda) { mapearItemHistorialUi(pedido, simboloMoneda) }
    TarjetaOrdenHistorial(
        item = item,
        seleccionado = seleccionado,
        onClick = onClick,
        modifier = modifier
    )
}

/**
 * Convierte nombres en MAYÚSCULAS cerradas ("DROGUERIA PRUEBA PRD") a formato
 * legible ("Drogueria Prueba PRD"), conservando siglas cortas.
 */
private fun formatearNombreProveedorHistorial(nombre: String): String {
    val limpio = nombre.trim()
    if (limpio.isEmpty()) return "Proveedor sin nombre"
    val siglas = setOf("SAC", "SRL", "SA", "EIRL", "PRD", "S.A.C.", "S.R.L.")
    return limpio
        .split(Regex("\\s+"))
        .joinToString(" ") { palabra ->
            val mayus = palabra.uppercase(Locale.ROOT)
            if (mayus in siglas || (palabra.length <= 3 && palabra == mayus)) {
                mayus
            } else {
                palabra.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
        }
}
