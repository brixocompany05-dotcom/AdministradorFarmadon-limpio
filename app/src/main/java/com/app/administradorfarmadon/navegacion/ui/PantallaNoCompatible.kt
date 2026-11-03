package com.app.administradorfarmadon.navegacion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tablet
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.navegacion.sidebar.ui.SidebarTheme

/**
 * Pantalla que advierte cuando la aplicación se intenta abrir en una pantalla no soportada.
 */
@Composable
fun PantallaNoCompatible(
    isDarkMode: Boolean = SidebarTheme.isDark
) {
    val backdropColor = FDColors.Background
    val surfaceColor = FDColors.Surface
    val borderColor = FDColors.Border

    val titleColor = FDColors.TextPrimary
    val messageColor = FDColors.TextSecondary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropColor),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.90f)
                .padding(24.dp),
            shape = RoundedCornerShape(28.dp),
            color = surfaceColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = if (isDarkMode) 24.dp else 16.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.padding(32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(FDColors.BorderStrong, FDColors.Border)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tablet,
                        contentDescription = null,
                        tint = FDColors.TextPrimary,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Text(
                    text = "Pantalla no compatible",
                    color = titleColor,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Esta aplicación está diseñada exclusivamente para tablets y dispositivos de pantalla grande.",
                    color = messageColor,
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
