package com.app.administradorfarmadon.analitica_reportes.resumen.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

/** Tarjeta ejecutiva sobria para los indicadores superiores del resumen general. */
@Composable
fun TarjetaResumenEjecutiva(
    titulo: String,
    monto: String,
    subtitulo: String,
    tag: String,
    icono: ImageVector,
    destacado: Boolean = false,
    esNegativo: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (esNegativo) FDColors.Error.copy(alpha = 0.6f)
            else if (destacado) FDColors.Primary.copy(alpha = 0.4f)
            else FDColors.Border
        ),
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
                        tint = if (esNegativo) FDColors.Error else if (destacado) FDColors.Primary else FDColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = titulo,
                        style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = if (esNegativo) FDColors.ErrorSubtle else if (destacado) FDColors.Primary.copy(alpha = 0.12f) else FDColors.SurfaceElevated,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = tag,
                        style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                        color = if (esNegativo) FDColors.Error else if (destacado) FDColors.Primary else FDColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = monto,
                style = FDType.Heading2.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterPremium,
                    letterSpacing = (-0.3).sp
                ),
                color = if (esNegativo) FDColors.Error else FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitulo,
                style = FDType.Caption.copy(fontSize = 11.sp),
                color = if (esNegativo) FDColors.Error else FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
