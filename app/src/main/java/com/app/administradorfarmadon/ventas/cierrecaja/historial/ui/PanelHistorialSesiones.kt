package com.app.administradorfarmadon.ventas.cierrecaja.historial.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import java.util.Locale
import kotlin.math.abs

/**
 * Panel de consulta de arqueos y sesiones de caja pasadas.
 */
@Composable
fun PanelHistorialSesiones(
    historial: List<CajaSesion>,
    simboloMoneda: String
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(
                "Historial de Cierres de Caja",
                style = FDType.Heading2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
            Text(
                "Últimas ${historial.size} sesiones de caja liquidadas",
                style = FDType.Caption.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
        }

        if (historial.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                POSEmptyState(
                    icono = Icons.Default.History,
                    titulo = "Sin cierres anteriores",
                    subtitulo = "Las sesiones de turno cerradas aparecerán aquí como historial auditable."
                )
            }
        } else {
            Surface(
                color = FDColors.InputBackground.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("FECHA / HORA", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1.2f))
                    Text("CAJERO", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1.2f))
                    Text("ESPERADO", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text("CONTADO", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text("DIFERENCIA", style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(historial, key = { it.id }) { sesion ->
                    val colorDif = if (abs(sesion.diferenciaEfectivo) < 0.01) FDColors.Success else FDColors.Error

                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Small,
                        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(sesion.cierreLegible, style = FDType.Caption.copy(fontSize = 12.sp), color = FDColors.TextSecondary, modifier = Modifier.weight(1.2f))
                            Text(sesion.cerradoPorNombre.ifBlank { "Personal" }, style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold), color = FDColors.TextPrimary, modifier = Modifier.weight(1.2f))
                            Text(formatearMoneda(sesion.efectivoEsperado), style = FDType.Numeric.copy(fontSize = 13.sp), color = FDColors.TextSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                            Text(formatearMoneda(sesion.efectivoContado), style = FDType.Numeric.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = FDColors.TextPrimary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                            Text(formatearMoneda(sesion.diferenciaEfectivo), style = FDType.Numeric.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Black, color = colorDif), modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        }
                    }
                }
            }
        }
    }
}
