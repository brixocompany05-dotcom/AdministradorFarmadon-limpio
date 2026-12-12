package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronRight
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.logica.haceCuantoTexto
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.describirChipPresenciaHumana
import com.app.administradorfarmadon.compras.modelo.identificadorPresenciaActual
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Fila-cápsula compacta de una orden de compra en tránsito o entrega parcial
 * bajo el estándar 2026 «Interfaz Táctil, Visual y Silenciosa» (`12-cerebro-diseno` §R31).
 *
 * - **Altura fija y predecible:** nunca lista nombres de medicamentos individuales dentro
 *   del resumen (eso pertenece a «Ver detalle»), garantizando que una orden de 1 producto
 *   y una de 50 productos midan exactamente lo mismo.
 * - **Silenciosa y sin amarillo disperso:** usa tipografía tabular (`tnum`), tonos pizarra
 *   neutros del tema y una micro-barra de progreso en `EstiloApple.acento`, reservando el
 *   color principal únicamente para la acción de recepción.
 */
@Composable
fun TarjetaPedidoEnviado(
    pedido: PedidoCompra,
    simboloMoneda: String,
    onRecibirMercaderia: () -> Unit,
    onAbrirDetalle: (() -> Unit)? = null
) {
    val esParcial = pedido.estado == "ENTREGA_PARCIAL"
    val unidadesRecibidas = pedido.totalUnidadesRecibidas
    val totalUnidades = pedido.totalUnidades.coerceAtLeast(1)
    val cantProductos = pedido.items.size.coerceAtLeast(1)

    val miIdentificador = remember { identificadorPresenciaActual() }
    val ahoraMs = HoraServidor.ahoraMs()
    val hayPresenciaAjena = pedido.presenciaAjenaActiva(miIdentificador, ahoraMs)

    val textoNumeroOrden = remember(pedido.numeroOrden) {
        val limpia = pedido.numeroOrden.trim()
        when {
            limpia.isBlank() -> "ORD-SIN-NÚMERO"
            limpia.startsWith("ORD-", ignoreCase = true) -> limpia
            else -> "ORD-$limpia"
        }
    }

    val antiguedadTexto = if (pedido.fechaEmisionMs > 0) {
        haceCuantoTexto(pedido.fechaEmisionMs, ahoraMs)
    } else {
        ""
    }
    val textoFecha = buildString {
        append(pedido.fechaEmision.ifBlank { "Hoy" })
        if (antiguedadTexto.isNotBlank()) {
            append(" · ")
            append(antiguedadTexto)
        }
    }

    val resumenUnidades = if (esParcial) {
        "$unidadesRecibidas/$totalUnidades und · $cantProductos ${if (cantProductos == 1) "prod" else "prods"}"
    } else {
        "${pedido.totalUnidades} und · $cantProductos ${if (cantProductos == 1) "prod" else "prods"}"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ── Fila 1: Proveedor + cápsula sobria de estado | Monto tabular ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = pedido.proveedorNombre,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    // Etiqueta neutra con punto indicador discreto (cero bloques amarillos)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.acento)
                            )
                            Text(
                                text = if (esParcial) "Parcial" else "Por recibir",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }

                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%,.2f", pedido.totalInversion.coerceAtLeast(0.0))}",
                    style = EstiloApple.cifra.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextPrimary
                )
            }

            if (hayPresenciaAjena) {
                Text(
                    text = describirChipPresenciaHumana(
                        pedido.recepcionEditandoPor,
                        miIdentificador
                    ),
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextSecondary
                )
            }

            // ── Fila 2: Orden + micro-barra de avance fijo | Detalle y Recibir ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$textoNumeroOrden · $textoFecha",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BarraAvanceUnidadesApple(
                            recibidas = unidadesRecibidas,
                            total = totalUnidades,
                            modifier = Modifier
                                .width(56.dp)
                                .height(4.dp)
                        )
                        Text(
                            text = resumenUnidades,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onAbrirDetalle != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .toqueApple(enabled = true, onClick = onAbrirDetalle)
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Detalle",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = FDColors.TextSecondary
                            )
                            Icon(
                                imageVector = FeatherIcons.ChevronRight,
                                contentDescription = null,
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    BotonPastilla(
                        texto = if (esParcial) "Recibir faltantes" else "Recibir",
                        onClick = onRecibirMercaderia,
                        principal = true,
                        habilitado = !hayPresenciaAjena
                    )
                }
            }
        }
    }
}

/**
 * Micro-barra gráfica de avance de unidades recibidas frente al total pedido (`12-cerebro-diseno` §R31).
 */
@Composable
private fun BarraAvanceUnidadesApple(
    recibidas: Int,
    total: Int,
    modifier: Modifier = Modifier
) {
    val fraccion = (recibidas.toFloat() / total.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val colorPista = EstiloApple.separador.copy(alpha = 0.55f)
    val colorRelleno = EstiloApple.acento

    Canvas(
        modifier = modifier.clip(RoundedCornerShape(999.dp))
    ) {
        val radio = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = colorPista,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = radio
        )
        if (fraccion > 0f) {
            drawRoundRect(
                color = colorRelleno,
                topLeft = Offset.Zero,
                size = Size(width = size.width * fraccion, height = size.height),
                cornerRadius = radio
            )
        }
    }
}
