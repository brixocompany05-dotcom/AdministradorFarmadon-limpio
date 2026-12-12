package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MAXIMO_FILAS_ANALITICA
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.PieListaAcotada
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TarjetaPanelAnalytics
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TituloPanelAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import java.util.Locale

internal fun formatearNombreMetodoPago(raw: String): String {
    val trimmed = raw.trim()
    return when (trimmed.uppercase(Locale.US)) {
        "EFECTIVO" -> "Efectivo"
        "YAPE" -> "Yape"
        "PLIN" -> "Plin"
        "TARJETA", "TARJETA_POS" -> "Tarjeta POS"
        "TARJETA_VISA", "VISA" -> "Tarjeta Visa"
        "TARJETA_MASTERCARD", "MASTERCARD" -> "Tarjeta Mastercard"
        "TRANSFERENCIA", "TRANSFERENCIA_BANCARIA" -> "Transferencia"
        "CHEQUE" -> "Cheque"
        "SIN_ESPECIFICAR" -> "Sin especificar"
        else -> trimmed.replace("_", " ").lowercase(Locale.US).replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }
}

/**
 * Panel de desglose y participación porcentual por medio de pago (Enterprise SaaS 2026).
 *
 * @param ventasPorMetodo Mapa de montos netos cobrados por método.
 * @param ticketsPorMetodo Conteo de operaciones por método.
 * @param totalNeto Monto total neto cobrado.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelMediosDePago(
    ventasPorMetodo: Map<String, Double>,
    ticketsPorMetodo: Map<String, Int> = emptyMap(),
    totalNeto: Double,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo

    val ordenados = remember(ventasPorMetodo) {
        ventasPorMetodo.entries.filter { it.value > 0.0 }.sortedByDescending { it.value }
    }

    TarjetaPanelAnalytics(modifier = modifier) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TituloPanelAnalytics(
                    modifier = Modifier.weight(1f),
                    texto = "Métodos de cobro",
                    icono = Icons.Default.Payments,
                    colorIcono = EstiloApple.acento
                )
                Text(
                    text = if (ordenados.size == 1) "1 canal" else "${ordenados.size} canales",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }
            LineaFina()

            if (ordenados.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Sin datos de métodos de pago",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextTertiary
                    )
                }
            } else {

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ordenados.take(MAXIMO_FILAS_ANALITICA).forEachIndexed { idx, (metodo, monto) ->
                        val nombreHumano = formatearNombreMetodoPago(metodo)
                        val ops = ticketsPorMetodo[metodo] ?: 0
                        val pct = if (totalNeto > 0.0) ((monto / totalNeto) * 100.0).coerceIn(0.0, 100.0) else 0.0
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Surface(
                                        color = if (idx == 0) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (idx == 0) EstiloApple.acento else FDColors.TextSecondary
                                            ),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = nombreHumano,
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = FDColors.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (ops > 0) "${sim} %.2f (%d ops · %.0f%%)".format(Locale.US, monto, ops, pct)
                                    else "${sim} %.2f (%.0f%%)".format(Locale.US, monto, pct),
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FDColors.TextSecondary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (pct / 100.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (idx == 0) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.6f),
                                trackColor = EstiloApple.fondoPista,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                        }
                    }

                    if (ordenados.size > MAXIMO_FILAS_ANALITICA) {
                        PieListaAcotada("y ${ordenados.size - MAXIMO_FILAS_ANALITICA} canales más")
                    }
                }
            }
    }
}
