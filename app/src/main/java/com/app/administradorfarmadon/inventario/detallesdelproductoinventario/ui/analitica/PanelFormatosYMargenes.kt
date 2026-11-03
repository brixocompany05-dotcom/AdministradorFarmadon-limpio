package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.Package
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupoTarjeta
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResumenAnaliticaProducto
import java.util.Locale

/**
 * Formatos despachados y rentabilidad del periodo, en dos tarjetas de iOS.
 *
 * 1. "Salidas por formato": qué presentación se vende más y qué porcentaje del
 *    total representa cada una.
 * 2. "Rentabilidad del periodo": costo, precio, margen, ganancia e
 *    inmovilizado, en filas de etiqueta y valor como en Ajustes de iOS.
 *
 * @param resumen Veredicto ya calculado por la lógica de rotación.
 * @param simbolo Símbolo de la moneda del negocio.
 * @param modifier Modificador del bloque.
 */
@Composable
fun SeccionFormatosYRentabilidad(
    resumen: ResumenAnaliticaProducto,
    simbolo: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TarjetaFormatosDespacho(resumen = resumen)
        TarjetaRentabilidad(resumen = resumen, simbolo = simbolo)
    }
}

/**
 * Tarjeta con el reparto de salidas por presentación comercial.
 *
 * @param resumen Veredicto ya calculado por la lógica de rotación.
 */
@Composable
private fun TarjetaFormatosDespacho(
    resumen: ResumenAnaliticaProducto,
    modifier: Modifier = Modifier
) {
    val sinDesglose = resumen.desglosePresentaciones.isEmpty()
    var animarFormatos by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animarFormatos = true }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TituloGrupoTarjeta("Salidas por formato")
                Text(
                    text = if (sinDesglose) {
                        "Sin desglose de presentaciones"
                    } else {
                        "Proporción sobre el total despachado"
                    },
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LineaFina()

            if (sinDesglose) {
                EstadoVacioApple(
                    icono = FeatherIcons.Package,
                    titulo = "Todavía no hay despachos por presentación",
                    detalle = "En cuanto el producto salga por un formato concreto, aquí verás el reparto."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    resumen.desglosePresentaciones.take(3).forEachIndexed { index, presentacion ->
                        val progresoAnimado by animateFloatAsState(
                            targetValue = if (animarFormatos) {
                                (presentacion.porcentajeTotal / 100.0).toFloat().coerceIn(0f, 1f)
                            } else {
                                0f
                            },
                            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                            label = "progresoFormato"
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = presentacion.presentacionNombre,
                                        style = EstiloApple.cuerpo.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (index == 0 && presentacion.porcentajeTotal > 50.0) {
                                        InsigniaCapsula(
                                            texto = "MÁS VENDIDO",
                                            color = EstiloApple.acento
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${formatearNumeroAnalitica(presentacion.unidadesVendidas)} unid. " +
                                        "(${String.format(Locale.US, "%.0f", presentacion.porcentajeTotal)}%)",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextSecondary,
                                    maxLines = 1
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progresoAnimado },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = if (index == 0) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.65f),
                                trackColor = EstiloApple.fondoPista
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tarjeta con la rentabilidad real del producto en los últimos 30 días.
 *
 * @param resumen Veredicto ya calculado por la lógica de rotación.
 * @param simbolo Símbolo de la moneda del negocio.
 */
@Composable
private fun TarjetaRentabilidad(
    resumen: ResumenAnaliticaProducto,
    simbolo: String,
    modifier: Modifier = Modifier
) {
    val financially = resumen.metricasFinancieras

    val textoCosto = when {
        financially.precioCompra > 0.0 -> "$simbolo ${String.format(Locale.US, "%.2f", financially.precioCompra)}"
        financially.precioVenta > 0.0 && financially.margenPorcentaje >= 99.9 -> "$simbolo 0.00 (Bonif.)"
        else -> "—"
    }
    val textoMargen = when {
        financially.precioCompra > 0.0 || financially.margenPorcentaje >= 99.9 ->
            "${String.format(Locale.US, "%.1f", financially.margenPorcentaje)}%"
        else -> "—"
    }
    val textoGanancia = if (financially.gananciaGenerada30Dias > 0.0) {
        "$simbolo ${String.format(Locale.US, "%.2f", financially.gananciaGenerada30Dias)}"
    } else {
        "$simbolo 0.00"
    }
    val hayCosto = financially.precioCompra > 0.0 || financially.margenPorcentaje >= 99.9

    val filas = listOf(
        FilaRentabilidad("Costo de compra", textoCosto, FDColors.TextPrimary),
        FilaRentabilidad("Precio de venta", "$simbolo ${String.format(Locale.US, "%.2f", financially.precioVenta)}", EstiloApple.acento),
        FilaRentabilidad("Margen bruto", textoMargen, if (hayCosto) EstiloApple.verde else FDColors.TextSecondary),
        FilaRentabilidad("Ganancia (30 días)", textoGanancia, if (financially.gananciaGenerada30Dias > 0.0) EstiloApple.verde else FDColors.TextSecondary),
        FilaRentabilidad("Inmovilizado en stock", "$simbolo ${String.format(Locale.US, "%.2f", financially.capitalInmovilizadoStock)}", FDColors.TextPrimary)
    )

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TituloGrupoTarjeta("Rentabilidad del periodo")
                Text(
                    text = "Base: salidas de los últimos 30 días",
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
                )
            }

            LineaFina()

            Column(modifier = Modifier.fillMaxWidth()) {
                filas.forEachIndexed { index, fila ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = fila.etiqueta,
                            style = EstiloApple.cuerpoPequeno,
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = fila.valor,
                            style = EstiloApple.cuerpo.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = fila.color,
                            maxLines = 1
                        )
                    }
                    if (index < filas.lastIndex) {
                        LineaFina()
                    }
                }
            }
        }
    }
}

/**
 * Fila de rentabilidad: qué se mide y cuánto vale.
 */
private data class FilaRentabilidad(
    val etiqueta: String,
    val valor: String,
    val color: Color
)
