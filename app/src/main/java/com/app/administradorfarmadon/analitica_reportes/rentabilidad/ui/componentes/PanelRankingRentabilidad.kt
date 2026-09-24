package com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.modelo.MargenProductoItem
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

@Composable
fun PanelRankingRentabilidad(
    titulo: String,
    subtitulo: String,
    tagConteo: String,
    colorAcento: Color,
    items: List<MargenProductoItem>,
    criterioEsDinero: Boolean,
    colorMargenBajo: Boolean = false,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titulo,
                    style = FDType.Heading2.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = tagConteo,
                    style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                    color = colorAcento
                )
            }
            Text(
                text = subtitulo,
                style = FDType.Caption.copy(fontSize = 9.5.sp),
                color = FDColors.TextSecondary
            )
            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

            if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text("Sin datos para este ranking", style = FDType.Caption, color = FDColors.TextTertiary)
                }
            } else {
                items.forEach { p ->
                    Surface(
                        color = FDColors.InputBackground.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.nombre,
                                    style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${p.unidadesEfectivas} uds · Ventas: ${sim} %.2f · Costo: ${sim} %.2f".format(Locale.US, p.ventasNetas, p.costoNeto),
                                    style = FDType.Caption.copy(fontSize = 9.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                if (criterioEsDinero) {
                                    Text(
                                        text = "+${sim} %.2f".format(Locale.US, p.utilidad),
                                        style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.Success
                                    )
                                    Text(
                                        text = "%.1f%% margen".format(Locale.US, p.margenPorcentaje),
                                        style = FDType.Caption.copy(fontSize = 8.5.sp),
                                        color = FDColors.TextTertiary
                                    )
                                } else {
                                    Text(
                                        text = "%.1f%%".format(Locale.US, p.margenPorcentaje),
                                        style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = if (colorMargenBajo) FDColors.Warning else FDColors.Success
                                    )
                                    Text(
                                        text = "+${sim} %.2f".format(Locale.US, p.utilidad),
                                        style = FDType.Caption.copy(fontSize = 8.5.sp),
                                        color = FDColors.TextTertiary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
