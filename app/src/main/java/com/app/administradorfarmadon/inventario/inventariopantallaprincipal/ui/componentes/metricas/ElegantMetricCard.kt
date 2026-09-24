package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.metricas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa

/**
 * Tarjeta ejecutiva de KPI para el módulo de inventario.
 * Estándar Enterprise SaaS Tablet Horizontal (Skill 06).
 */
@Composable
fun ElegantMetricCard(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    icon: ImageVector,
    isLoading: Boolean,
    onClick: (() -> Unit)?,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    val click = if (onClick != null) Modifier.clickable { onClick() } else Modifier
    Surface(
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.6.dp, FDColors.Border),
        shadowElevation = if (FDColors.isDark) 0.dp else 2.dp,
        modifier = modifier.then(click).height(64.dp)
    ) {
        Box(Modifier.fillMaxWidth()) {
            Box(
                Modifier.fillMaxWidth().height(1.5.dp)
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.35f), Color.Transparent)))
                    .align(Alignment.TopCenter)
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.08f))
                        .border(0.5.dp, accent.copy(alpha = 0.15f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        label.uppercase(),
                        style = FDType.Label.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1
                    )
                    if (isLoading) {
                        Box(Modifier.width(50.dp).height(16.dp).clip(RoundedCornerShape(4.dp)).background(FDColors.Border.copy(alpha = 0.20f)))
                    } else {
                        Text(
                            value,
                            style = FDType.Heading3.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        sub,
                        style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Normal),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
