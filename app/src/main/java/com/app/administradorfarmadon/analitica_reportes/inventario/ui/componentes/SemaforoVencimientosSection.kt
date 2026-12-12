package com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventBusy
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
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.EstadoVacioSaaS
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TituloPanelAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Listado limpio y directo de lotes vencidos o próximos a vencer (≤90 días),
 * ordenado por urgencia con su fecha, stock disponible y valor invertido.
 */
@Composable
fun SemaforoVencimientosSection(
    inventario: InventarioAnalytics,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val todosLotes = (inventario.detalleVencidosYa +
        inventario.detalleVencimientos30d +
        inventario.detalleVencimientos90d).sortedBy { it.diasHastaVencer }
    val sim = monedaSimbolo

    if (todosLotes.isEmpty()) {
        EstadoVacioSaaS(
            titulo = "Sin lotes próximos a vencer",
            subtitulo = "No hay mercadería vencida ni con vencimiento en los próximos 90 días."
        )
        return
    }

    val valorTotal = todosLotes.sumOf { it.valorLoteTotal }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TituloPanelAnalytics(
                    modifier = Modifier.weight(1f),
                    texto = "Lotes próximos a vencer",
                    icono = Icons.Default.EventBusy,
                    colorIcono = EstiloApple.textoSecundario
                )
                Text(
                    text = "${todosLotes.size} ${if (todosLotes.size == 1) "lote" else "lotes"} · $sim %.2f".format(Locale.US, valorTotal),
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        color = EstiloApple.textoSecundario
                    )
                )
            }

            HorizontalDivider(thickness = 0.8.dp, color = EstiloApple.separador.copy(alpha = 0.5f))

            todosLotes.forEachIndexed { idx, item ->
                if (idx > 0) {
                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.35f))
                }
                val esYaVencido = item.diasHastaVencer < 0
                val esUrgente30 = !esYaVencido && item.diasHastaVencer <= 30
                val colorPunto = when {
                    esYaVencido -> EstiloApple.rojo
                    esUrgente30 -> EstiloApple.ambar
                    else -> EstiloApple.textoMuted
                }
                val etiquetaPlazo = when {
                    esYaVencido -> "Vencido"
                    item.diasHastaVencer == 0 -> "Vence hoy"
                    item.diasHastaVencer == 1 -> "En 1 día"
                    else -> "En ${item.diasHastaVencer} días"
                }
                val unidad = if (item.stockLote == 1.0) {
                    item.empaque.ifBlank { "unid." }.lowercase()
                } else {
                    item.unidadMedidaPlural.ifBlank { "unid." }.lowercase()
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.productoNombre,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.textoTitulo
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = "Lote ${item.loteCodigo}",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 11.5.sp,
                                    color = EstiloApple.textoMuted
                                ),
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "Vence ${item.vencimientoStr} · Stock: %.0f $unidad".format(Locale.US, item.stockLote),
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum",
                                color = EstiloApple.textoSecundario
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "$sim %.2f".format(Locale.US, item.valorLoteTotal),
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                color = EstiloApple.textoTitulo
                            )
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = EstiloApple.fondoPista,
                            border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colorPunto)
                                )
                                Text(
                                    text = etiquetaPlazo,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (esYaVencido) EstiloApple.rojo else EstiloApple.textoSecundario
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
