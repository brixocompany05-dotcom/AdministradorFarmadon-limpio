package com.app.administradorfarmadon.navegacion.sidebar

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa

@Composable
fun SidebarFooter(
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") usuarioNombre: String = "",
    @Suppress("UNUSED_PARAMETER") rolNombre: String = ""
) {
    val s = recordarMedidaAdaptativa()
    val rot by animateFloatAsState(
        targetValue = if (isDarkMode) 0f else 180f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "rot"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .height(s.separatorH)
                .fillMaxWidth()
                .background(SidebarTheme.Border.copy(alpha = 0.45f))
        )

        // Ficha reducida: cambiar tema color
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = s.padCard * 0.85f, vertical = s.padCard * 0.7f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier
                    .size(s.btnSmallH)
                    .clip(CircleShape)
                    .background(SidebarTheme.Border.copy(alpha = 0.18f))
                    .border(s.borderWidth * 0.8f, SidebarTheme.Border.copy(alpha = 0.3f), CircleShape)
            ) {
                Icon(
                    imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = "Cambiar tema",
                    tint = SidebarTheme.TextSecondary,
                    modifier = Modifier.size(s.iconSmall).rotate(rot)
                )
            }
        }
    }
}
