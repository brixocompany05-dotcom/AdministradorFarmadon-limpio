package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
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

        if (isCollapsed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = s.xs, vertical = s.md * 1.25f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BotonIconoApple(
                    icono = FeatherIcons.ChevronLeft,
                    contenido = "Expandir menú",
                    giro = giroChevron,
                    onClick = onToggleCollapse
                )

                Box(modifier = Modifier.height(s.md))

                BotonIconoApple(
                    icono = if (isDarkMode) FeatherIcons.Sun else FeatherIcons.Moon,
                    contenido = "Cambiar tema",
                    giro = giroTema,
                    onClick = onToggleTheme
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = s.sm, vertical = s.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
            ) {
                BotonIconoApple(
                    icono = FeatherIcons.ChevronLeft,
                    contenido = "Colapsar menú",
                    giro = giroChevron,
                    onClick = onToggleCollapse
                )

                BotonIconoApple(
                    icono = if (isDarkMode) FeatherIcons.Sun else FeatherIcons.Moon,
                    contenido = "Cambiar tema",
                    giro = giroTema,
                    onClick = onToggleTheme
                )
            }
        }
    }
}

/**
 * Botón de glifo pelado, al estilo de las barras de herramientas de iOS.
 *
 * No tiene aro ni borde permanente: solo un círculo muy suave mientras se
 * mantiene presionado, para que la persona sepa dónde tocó sin que el panel
 * se ensucie.
 *
 * @param icono Icono a mostrar.
 * @param contenido Descripción para TalkBack.
 * @param giro Rotación aplicada al icono (grados).
 * @param onClick Acción al tocarlo.
 * @param tamano Lado del área táctil.
 */
@Composable
private fun BotonIconoApple(
    icono: ImageVector,
    contenido: String,
    giro: Float = 0f,
    onClick: () -> Unit,
    tamano: Dp = 40.dp
) {
    val interaccion = remember { MutableInteractionSource() }
    val presionado by interaccion.collectIsPressedAsState()

    val relleno by animateFloatAsState(
        targetValue = if (presionado) 1f else 0f,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "boton_presion"
    )

    Box(
        modifier = Modifier
            .size(tamano)
            .clip(CircleShape)
            .background(SidebarTheme.RellenoTenue.copy(alpha = SidebarTheme.RellenoTenue.alpha * relleno))
            .focusProperties { canFocus = false }
            .clickable(
                interactionSource = interaccion,
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icono,
            contentDescription = contenido,
            tint = SidebarTheme.TextSecondary,
            modifier = Modifier
                .size(17.dp)
                .rotate(giro)
        )
    }
}
