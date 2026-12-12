package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
    collapseProgress: Float = if (isCollapsed) 1f else 0f,
    collapseProgressState: androidx.compose.runtime.State<Float>? = null,
    accentColor: Color = SidebarTheme.acento,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inset = SidebarMetrics.insetPastilla
    val interaccion = remember { MutableInteractionSource() }
    val presionado by interaccion.collectIsPressedAsState()

    val animColorSpec = tween<Color>(
        durationMillis = 200,
        easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    )
    val colorIcono by animateColorAsState(
        targetValue = if (selected) SidebarTheme.acento else SidebarTheme.TextPrimary.copy(alpha = 0.62f),
        animationSpec = animColorSpec,
        label = "colorIconoSidebar"
    )
    val colorTexto by animateColorAsState(
        targetValue = if (selected) SidebarTheme.acento else SidebarTheme.TextPrimary.copy(alpha = 0.88f),
        animationSpec = animColorSpec,
        label = "colorTextoSidebar"
    )
    val relleno by animateColorAsState(
        targetValue = if (selected) SidebarTheme.pastillaActiva else Color.Transparent,
        animationSpec = animColorSpec,
        label = "rellenoSidebar"
    )

    val radioItem by animateDpAsState(
        targetValue = if (selected) 14.dp else 24.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "radioSidebarItem"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = inset, vertical = 2.dp)
            .heightIn(min = 44.dp)
            .bounceClick()
            .clickable(
                interactionSource = interaccion,
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.CenterStart
    ) {
        // Un solo Row continuo sin recomposiciones por frame: todo el movimiento
        // de icono y desvanecimiento de texto ocurre en GPU (graphicsLayer).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(radioItem))
                .background(relleno)
                .padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 9.dp)
                .graphicsLayer { alpha = if (presionado) 0.65f else 1f },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colorIcono,
                modifier = Modifier
                    .size(23.dp)
                    .graphicsLayer {
                        val p = (collapseProgressState?.value ?: collapseProgress).coerceIn(0f, 1f)
                        translationX = 1.dp.toPx() * p
                    }
            )

            Text(
                text = label,
                style = TextStyle(
                    fontFamily = InterPremium,
                    color = colorTexto,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    letterSpacing = (-0.2).sp
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(start = 12.dp)
                    .graphicsLayer {
                        val p = (collapseProgressState?.value ?: collapseProgress).coerceIn(0f, 1f)
                        alpha = (1f - p * 1.9f).coerceIn(0f, 1f)
                    }
            )

            if (badgeCount > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                        style = TextStyle(
                            fontFamily = InterPremium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }
            }
        }
    }
}
