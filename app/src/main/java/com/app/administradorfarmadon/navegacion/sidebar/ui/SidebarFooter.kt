package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.Moon
import compose.icons.feathericons.Sun
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa

/**
 * Pie del menú lateral: separador, botón de plegar y alternador de tema.
 *
 * Los dos controles son **glifos pelados** (sin aro, sin doble borde), como
 * las barras de herramientas de iOS: solo el icono, con un círculo suave que
 * aparece al presionar para dar realimentación sin romper la calma visual.
 *
 * @param isDarkMode Tema oscuro activo.
 * @param onToggleTheme Avisa que se tocó el cambio de tema.
 * @param isCollapsed Si el menú está contraído (solo iconos).
 * @param onToggleCollapse Avisa que se tocó el botón de colapsar / expandir.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun SidebarFooter(
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    isCollapsed: Boolean = false,
    onToggleCollapse: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()

    val giroTema by animateFloatAsState(
        targetValue = if (isDarkMode) 0f else 180f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "tema_rotacion"
    )

    val giroChevron by animateFloatAsState(
        targetValue = if (isCollapsed) 180f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "chevron_rotacion"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .height(s.separatorH)
                .fillMaxWidth()
                .background(SidebarTheme.Border.copy(alpha = 0.45f))
        )

        AnimatedContent(
            targetState = isCollapsed,
            transitionSpec = {
                fadeIn(
                    animationSpec = tween(
                        durationMillis = 220,
                        easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                    )
                ).togetherWith(
                    fadeOut(animationSpec = tween(durationMillis = 120))
                ) using SizeTransform(clip = false)
            },
            label = "footer_colapso"
        ) { colapsado ->
            if (colapsado) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BotonPastillaFooterApple(
                        icono = FeatherIcons.ChevronLeft,
                        contenido = "Expandir menú",
                        giro = giroChevron,
                        onClick = onToggleCollapse,
                        modifier = Modifier.width(48.dp)
                    )

                    BotonPastillaFooterApple(
                        icono = if (isDarkMode) FeatherIcons.Sun else FeatherIcons.Moon,
                        contenido = "Cambiar tema",
                        giro = giroTema,
                        onClick = onToggleTheme,
                        modifier = Modifier.width(48.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BotonPastillaFooterApple(
                        icono = FeatherIcons.ChevronLeft,
                        contenido = "Colapsar menú",
                        giro = giroChevron,
                        onClick = onToggleCollapse,
                        modifier = Modifier.weight(1f)
                    )

                    BotonPastillaFooterApple(
                        icono = if (isDarkMode) FeatherIcons.Sun else FeatherIcons.Moon,
                        contenido = "Cambiar tema",
                        giro = giroTema,
                        onClick = onToggleTheme,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BotonPastillaFooterApple(
    icono: ImageVector,
    contenido: String,
    giro: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, SidebarTheme.Border.copy(alpha = 0.55f)),
        shadowElevation = 0.dp,
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .bounceClick()
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icono,
                contentDescription = contenido,
                tint = SidebarTheme.TextPrimary.copy(alpha = 0.75f),
                modifier = Modifier
                    .size(18.dp)
                    .rotate(giro)
            )
        }
    }
}
