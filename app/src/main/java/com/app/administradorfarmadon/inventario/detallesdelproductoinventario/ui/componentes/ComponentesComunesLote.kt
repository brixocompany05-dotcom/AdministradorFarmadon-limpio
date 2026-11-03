package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

@Composable
internal fun InlineHeader(
    titulo: String,
    icono: ImageVector,
    colorIcono: Color,
    onVolver: () -> Unit,
    onClose: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(FDColors.Background)
                        .border(0.5.dp, FDColors.Border, CircleShape)
                        .clickable(onClick = onVolver),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        null,
                        tint = FDColors.TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Icon(icono, null, tint = colorIcono, modifier = Modifier.size(18.dp))
                Text(
                    titulo,
                    style = FDType.Heading3.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(FDColors.Background)
                    .border(0.5.dp, FDColors.Border, CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Close, null, tint = FDColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.6f), thickness = 0.5.dp)
    }
}

@Composable
internal fun InlineError(mensaje: String) {
    Surface(
        color = FDColors.Error.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.ErrorOutline, null, tint = FDColors.Error, modifier = Modifier.size(16.dp))
            Text(
                mensaje,
                style = FDType.Caption.copy(color = FDColors.Error, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            )
        }
    }
}

@Composable
internal fun PremiumPill(
    texto: String,
    color: Color,
    filled: Boolean = true,
    icono: ImageVector? = null
) {
    Surface(
        color = if (filled) color.copy(alpha = 0.12f) else Color.Transparent,
        shape = RoundedCornerShape(100.dp),
        border = BorderStroke(0.5.dp, color.copy(alpha = if (filled) 0.32f else 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icono != null) Icon(icono, null, tint = color, modifier = Modifier.size(12.dp))
            Text(
                texto,
                style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, color = color)
            )
        }
    }
}

@Composable
internal fun PremiumDivider() {
    HorizontalDivider(
        color = FDColors.Border.copy(alpha = 0.55f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(vertical = 1.dp)
    )
}

@Composable
internal fun PremiumDossierRow(
    label: String,
    value: String,
    isMonospace: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextTertiary))
        Text(
            value,
            style = FDType.Body.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = FDColors.TextPrimary,
                fontFamily = if (isMonospace) FontFamily.Monospace else InterPremium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}

@Composable
internal fun AccionLoteButtonPremium(
    texto: String,
    icono: ImageVector,
    tinteIcono: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isProcesando: Boolean = false
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !isProcesando,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, FDColors.BorderStrong.copy(alpha = if (enabled && !isProcesando) 0.9f else 0.4f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = FDColors.Surface,
            contentColor = FDColors.TextPrimary,
            disabledContainerColor = FDColors.Surface.copy(alpha = 0.6f),
            disabledContentColor = FDColors.TextTertiary
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        modifier = modifier.height(44.dp)
    ) {
        if (isProcesando) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = tinteIcono)
            Spacer(Modifier.width(7.dp))
        } else {
            Icon(icono, null, tint = tinteIcono.copy(alpha = if (enabled) 1f else 0.5f), modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            texto,
            style = FDType.Label.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                color = if (enabled && !isProcesando) FDColors.TextPrimary else FDColors.TextTertiary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun TabInline(
    texto: String,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            texto.uppercase(),
            style = FDType.Label.copy(
                fontSize = 11.5.sp,
                fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium,
                color = if (seleccionado) FDColors.Primary else FDColors.TextSecondary
            )
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (seleccionado) FDColors.Primary else Color.Transparent)
        )
    }
}
