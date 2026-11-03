package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa

/**
 * Una opción del menú lateral, al estilo de iOS.
 *
 * - La opción activa se marca con una **pastilla que abraza el texto**, no con
 *   una barra ni con un bloque que ocupe todo el ancho: se pinta justo del
 *   tamaño del contenido, como en Ajustes de iOS.
 * - El color de la marca es el **azul de iOS** (el mismo de los botones de la
 *   app), así que lo que queda encendido combina con la pantalla de al lado.
 * - Al contraer el panel, el icono **viaja hasta el centro** en vez de saltar
 *   de sitio, y la etiqueta se encoje y se desvanece.
 * - Al presionar, el contenido baja su opacidad (no hay ondeo de Android).
 *
 * @param label Nombre visible de la opción.
 * @param icon Icono ya resuelto.
 * @param selected Si es la ruta actual (pinta la pastilla azul).
 * @param isCollapsed Si el menú está contraído (solo iconos).
 * @param onClick Avisa que se tocó la opción.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun SidebarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    isCollapsed: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()

    val tamanoIcono = s.iconMedium
    val inset = SidebarMetrics.insetPastilla
    val paddingPastilla = s.sm * 1.25f

    val interaccion = remember { MutableInteractionSource() }
    val presionado by interaccion.collectIsPressedAsState()

    val colorIcono = if (selected) SidebarTheme.acento else SidebarTheme.InactiveIcon
    val colorTexto = if (selected) SidebarTheme.acento else SidebarTheme.TextSecondary
    val relleno = if (selected) SidebarTheme.pastillaActiva else Color.Transparent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (isCollapsed) 0.dp else inset, vertical = 1.dp)
            .height(s.inputMinH)
            .clickable(
                interactionSource = interaccion,
                indication = null
            ) { onClick() },
        contentAlignment = if (isCollapsed) Alignment.Center else Alignment.CenterStart
    ) {
        if (isCollapsed) {
            // Modo Iconos Compacto Apple (Pastilla simétrica de 40×40dp centrada matemáticamente en el rail)
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(relleno)
                    .graphicsLayer { alpha = if (presionado) 0.55f else 1f },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colorIcono,
                    modifier = Modifier.size(tamanoIcono)
                )
            }
        } else {
            // Modo Expandido con Texto
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(relleno)
                    .padding(horizontal = paddingPastilla, vertical = s.xs * 1.25f)
                    .graphicsLayer { alpha = if (presionado) 0.55f else 1f },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colorIcono,
                    modifier = Modifier.size(tamanoIcono)
                )

                Text(
                    text = label,
                    style = TextStyle(
                        fontFamily = InterPremium,
                        color = colorTexto,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 13.5.sp,
                        letterSpacing = (-0.2).sp
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = s.sm * 1.4f)
                )
            }
        }
    }
}
