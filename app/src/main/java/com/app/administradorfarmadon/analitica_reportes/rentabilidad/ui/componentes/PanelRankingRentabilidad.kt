package com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TarjetaPanelAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.MargenProductoItem
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MAXIMO_FILAS_ANALITICA
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.PieListaAcotada
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import java.util.Locale

/**
 * Ranking de rentabilidad por producto, con el aspecto de iOS.
 *
 * Filas limpias separadas por líneas de pelo (sin cajas grises apiladas) y la
 * cifra de utilidad o margen como protagonista de cada línea.
 *
 * @param titulo Nombre del ranking.
 * @param subtitulo Explicación bajo el título.
 * @param tagConteo Texto del contador (por ejemplo, "10 productos").
 * @param colorAcento Color con el que se resalta la cifra del ranking.
 * @param items Productos ordenados por el criterio del ranking.
 * @param criterioEsDinero true si la cifra protagonista es dinero.
 * @param colorMargenBajo true si los márgenes bajos deben pintarse en ámbar.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelRankingRentabilidad(
    titulo: String,
    subtitulo: String,
    tagConteo: String,
    colorAcento: Color,
    items: List<MargenProductoItem>,
    criterioEsDinero: Boolean,
    colorMargenBajo: Boolean = false,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo

    TarjetaPanelAnalytics(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FDColors.TextPrimary
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = tagConteo,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorAcento
                ),
                maxLines = 1
            )
        }

        Text(
            text = subtitulo,
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        LineaFina()

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Sin datos para este ranking",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextTertiary
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                items.take(MAXIMO_FILAS_ANALITICA).forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p.nombre,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FDColors.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${p.unidadesEfectivas} uds · Ventas: ${sim} %.2f · Costo: ${sim} %.2f".format(Locale.US, p.ventasNetas, p.costoNeto),
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            if (criterioEsDinero) {
                                Text(
                                    text = "+${sim} %.2f".format(Locale.US, p.utilidad),
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EstiloApple.verde
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = "%.1f%% margen".format(Locale.US, p.margenPorcentaje),
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                                    color = FDColors.TextTertiary,
                                    maxLines = 1
                                )
                            } else {
                                Text(
                                    text = "%.1f%%".format(Locale.US, p.margenPorcentaje),
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (colorMargenBajo) EstiloApple.ambar else EstiloApple.verde
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = "+${sim} %.2f".format(Locale.US, p.utilidad),
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                                    color = FDColors.TextTertiary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    LineaFina()
                }

                if (items.size > MAXIMO_FILAS_ANALITICA) {
                    PieListaAcotada("y ${items.size - MAXIMO_FILAS_ANALITICA} productos más")
                }
            }
        }
    }
}
