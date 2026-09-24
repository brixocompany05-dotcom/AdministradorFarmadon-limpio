package com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import kotlinx.coroutines.delay

@Composable
fun GloboAlertaFlotante(
    mensaje: String,
    timestamp: Long = 0L,
    onDismiss: () -> Unit,
    alignment: Alignment = Alignment.BottomEnd,
    offset: IntOffset = IntOffset(x = -8, y = 4),
    modifier: Modifier = Modifier
) {
    LaunchedEffect(mensaje, timestamp) {
        delay(3200)
        onDismiss()
    }

    Popup(
        alignment = alignment,
        offset = offset,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.BorderStrong),
            shadowElevation = 10.dp,
            modifier = modifier
                .padding(horizontal = 8.dp)
                .widthIn(min = 200.dp, max = 340.dp)
                .clickable(onClick = onDismiss)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = FDColors.Primary.copy(alpha = 0.12f),
                    shape = CircleShape,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = FDColors.Primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = mensaje,
                    style = FDType.Caption.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary,
                        lineHeight = 15.sp
                    ),
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Cerrar aviso",
                    tint = FDColors.TextTertiary,
                    modifier = Modifier
                        .size(14.dp)
                        .clickable(onClick = onDismiss)
                )
            }
        }
    }
}
