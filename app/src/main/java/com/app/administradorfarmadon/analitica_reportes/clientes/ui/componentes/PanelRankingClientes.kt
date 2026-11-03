package com.app.administradorfarmadon.analitica_reportes.clientes.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TarjetaPanelAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.ClientesAnalytics
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MAXIMO_FILAS_ANALITICA
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.PieListaAcotada
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ranking de los 10 clientes con mayor volumen de compras netas en el período.
 *
 * Presenta su documento, frecuencia de compra, ticket promedio y última
 * visita, con el aspecto de iOS: filas sin cajas, separadas por líneas de
 * pelo, y la posición en una cápsula de color.
 *
 * Sigue el Freno F3 recibiendo el símbolo monetario resuelto [monedaSimbolo]
 * desde el UiState Padre.
 *
 * @param clientes Datos consolidados de atenciones y clientes.
 * @param periodo Etiqueta textual del rango temporal analizado.
 * @param sedeNombre Nombre de la sucursal activa analizada.
 * @param modifier Modificador de diseño para Compose.
 * @param monedaSimbolo Símbolo monetario del contrato del negocio (F3).
 */
@Composable
fun PanelRankingClientes(
    clientes: ClientesAnalytics,
    periodo: String,
    sedeNombre: String,
    modifier: Modifier = Modifier,
    monedaSimbolo: String = "S/"
) {
    val sim = monedaSimbolo

    TarjetaPanelAnalytics(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Clientes con mayor consumo",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FDColors.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Top 10 por consumo neto · $periodo · $sedeNombre",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        LineaFina()

        // Lista con scroll interno independiente (cero apretamiento).
        if (clientes.rankingClientes.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PeopleOutline,
                        contentDescription = null,
                        tint = EstiloApple.grisIcono,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = "Sin clientes identificados en este período",
                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Todas las operaciones de $periodo se emitieron a Consumidor Final sin documento.",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val formatoFecha = remember { SimpleDateFormat("dd/MM HH:mm", Locale.US) }

            val ranking = clientes.rankingClientes

            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                ranking.take(MAXIMO_FILAS_ANALITICA * 2).forEachIndexed { index, c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Posición del ranking: las tres primeras resaltadas.
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index < 3) {
                                        EstiloApple.acento.copy(alpha = 0.14f)
                                    } else {
                                        EstiloApple.fondoPista
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (index < 3) EstiloApple.acento else FDColors.TextSecondary
                                )
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = c.nombre,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FDColors.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val docStr = if (c.documento.isNotBlank()) "Doc: ${c.documento}" else "Sin doc. registrado"
                            val ultimaStr = if (c.ultimaCompraMs > 0) {
                                " · Última: ${formatoFecha.format(Date(c.ultimaCompraMs))}"
                            } else {
                                ""
                            }
                            val promStr = if (c.ticketPromedio > 0.0) {
                                " · Prom: ${sim} %.2f".format(Locale.US, c.ticketPromedio)
                            } else {
                                ""
                            }
                            Text(
                                text = "$docStr · ${c.cantidadCompras} compra(s)$promStr$ultimaStr",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${sim} %.2f".format(Locale.US, c.totalCompradoNeto),
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.acento
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = "Consumo neto",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                                color = FDColors.TextTertiary,
                                maxLines = 1
                            )
                        }
                    }

                    LineaFina()
                }

                if (ranking.size > MAXIMO_FILAS_ANALITICA * 2) {
                    PieListaAcotada("y ${ranking.size - MAXIMO_FILAS_ANALITICA * 2} clientes más")
                }
            }
        }
    }
}
