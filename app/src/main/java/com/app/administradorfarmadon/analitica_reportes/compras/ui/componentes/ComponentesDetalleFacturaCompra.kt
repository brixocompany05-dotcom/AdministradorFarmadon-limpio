package com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * KPI compacto para las métricas contables principales de la factura de compra.
 */
@Composable
fun KpiFacturaMini(
    titulo: String,
    valor: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = FDColors.InputBackground.copy(alpha = 0.5f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.6.dp, FDColors.Border.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = titulo,
                style = FDType.Label.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextTertiary,
                maxLines = 1
            )
            Text(
                text = valor,
                style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Black),
                color = color,
                maxLines = 1
            )
        }
    }
}

/**
 * Pestaña con estilo subrayado e indicador numérico para navegar entre ítems y pagos.
 */
@Composable
fun TabUnderlineItem(
    texto: String,
    conteo: Int,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = texto,
                style = FDType.Heading2.copy(
                    fontSize = 12.sp,
                    fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (seleccionado) FDColors.Primary else FDColors.TextSecondary
            )
            Surface(
                color = if (seleccionado) FDColors.Primary.copy(alpha = 0.12f) else FDColors.SurfaceElevated,
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = "[ $conteo ]",
                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = if (seleccionado) FDColors.Primary else FDColors.TextTertiary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .height(2.5.dp)
                .fillMaxWidth(if (seleccionado) 0.9f else 0f)
                .background(if (seleccionado) FDColors.Primary else Color.Transparent, CircleShape)
        )
    }
}
