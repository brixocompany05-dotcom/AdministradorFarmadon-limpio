package com.app.administradorfarmadon.analitica_reportes.comunes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

@Composable
fun MetricKpiSaaS(
    titulo: String,
    valor: String,
    tag: String,
    esPositivo: Boolean = true,
    icono: ImageVector = Icons.Default.TrendingUp,
    s: MedidaAdaptativa? = null,
    modifier: Modifier = Modifier,
    colorValor: Color = FDColors.TextPrimary
) {
    Surface(
        color = if (FDColors.isDark) FDColors.Surface else Color.White,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Icon(
                        imageVector = icono,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = titulo,
                        style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = if (esPositivo) FDColors.SuccessSubtle else FDColors.ErrorSubtle,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = tag,
                        style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                        color = if (esPositivo) FDColors.Success else FDColors.Error,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = valor,
                style = FDType.Heading2.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterPremium
                ),
                color = colorValor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MetricMiniSaaS(
    label: String,
    valor: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(valor, style = FDType.Heading2.copy(fontSize = 14.sp, fontWeight = FontWeight.Black), color = color)
            Text(label, style = FDType.Caption.copy(fontSize = 9.5.sp), color = FDColors.TextSecondary)
        }
    }
}

@Composable
fun EstadoVacioSaaS(
    titulo: String,
    subtitulo: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (FDColors.isDark) FDColors.Surface else Color.White,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.Inbox, contentDescription = null, tint = FDColors.TextTertiary, modifier = Modifier.size(32.dp))
            Text(titulo, style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp), color = FDColors.TextPrimary)
            Text(subtitulo, style = FDType.Caption.copy(fontSize = 11.5.sp), color = FDColors.TextSecondary, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun DesgloseLineaFinanciera(
    concepto: String,
    monto: String,
    colorMonto: Color,
    esDestacada: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = concepto,
            style = if (esDestacada) FDType.Body.copy(fontWeight = FontWeight.Bold) else FDType.BodySmall,
            color = if (esDestacada) FDColors.TextPrimary else FDColors.TextSecondary
        )
        Text(
            text = monto,
            style = if (esDestacada) FDType.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Black) else FDType.Body.copy(fontWeight = FontWeight.SemiBold),
            color = colorMonto
        )
    }
}

@Composable
fun BadgeEstadoVenta(estado: String) {
    val (bg, fg, label) = when (estado) {
        Venta.ESTADO_COMPLETADA -> Triple(FDColors.SuccessSubtle, FDColors.Success, "Cobrada")
        Venta.ESTADO_DEVOLUCION_PARCIAL -> Triple(FDColors.WarningSubtle, FDColors.Warning, "Dev. Parcial")
        Venta.ESTADO_DEVOLUCION_TOTAL -> Triple(FDColors.ErrorSubtle, FDColors.Error, "Devuelta")
        Venta.ESTADO_ANULADA -> Triple(FDColors.ErrorSubtle, FDColors.Error, "Anulada")
        else -> Triple(FDColors.SurfaceElevated, FDColors.TextSecondary, estado)
    }
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Text(
            text = label,
            style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
