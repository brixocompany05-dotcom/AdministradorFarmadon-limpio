package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.Award
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.CreditCard
import compose.icons.feathericons.FileText
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple

/**
 * Una sección del Centro Financiero.
 *
 * @param titulo Nombre de la sección.
 * @param icono Glifo de la sección.
 * @param color Color del icono estilo Apple Settings.
 */
data class ElementoSeccionPlan(
    val titulo: String,
    val icono: ImageVector,
    val color: Color
)

/**
 * Riel lateral de secciones con el aspecto de Ajustes de iOS.
 *
 * Es una lista agrupada: cada sección es una fila con su cuadro de icono y su
 * nombre. La elegida se pinta de azul de iOS; las demás, en gris. Sin bordes
 * gruesos ni barras de indicador.
 *
 * @param seccionSeleccionada Índice de la sección visible.
 * @param onSeleccionarSeccion Aviso al elegir otra sección.
 * @param onPosicionSeleccionada Aviso con la posición vertical de la elegida.
 * @param rootY Origen vertical de la pantalla, para calcular la posición.
 * @param modifier Modificador del contenedor.
 * @param s Medidas adaptativas del tema.
 */
@Composable
fun PlanRielSecciones(
    seccionSeleccionada: Int,
    onSeleccionarSeccion: (Int) -> Unit,
    onPosicionSeleccionada: (Float) -> Unit,
    rootY: Float,
    modifier: Modifier = Modifier,
    s: MedidaAdaptativa = recordarMedidaAdaptativa()
) {
    val secciones = remember {
        listOf(
            ElementoSeccionPlan("Mi plan", FeatherIcons.Award, Color(0xFFAF52DE)),
            ElementoSeccionPlan("Facturación", FeatherIcons.FileText, Color(0xFF007AFF)),
            ElementoSeccionPlan("Cómo pagar", FeatherIcons.CreditCard, Color(0xFF34C759))
        )
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Secciones",
                style = EstiloApple.tituloGrupo,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
            secciones.forEachIndexed { index, seccion ->
                val activa = seccionSeleccionada == index
                val interaction = remember { MutableInteractionSource() }
                val presionado by interaction.collectIsPressedAsState()
                val fondo by animateColorAsState(
                    targetValue = when {
                        activa -> EstiloApple.acento.copy(alpha = 0.14f)
                        presionado -> EstiloApple.fondoPista
                        else -> Color.Transparent
                    },
                    animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                    label = "fondoSeccionPlan"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(fondo)
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) { onSeleccionarSeccion(index) }
                        .onGloballyPositioned {
                            if (activa) {
                                val centerY = it.positionInRoot().y - rootY + (it.size.height / 2f)
                                onPosicionSeleccionada(centerY)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconoAjusteApple(
                        icono = seccion.icono,
                        color = seccion.color,
                        atenuado = !activa
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = seccion.titulo,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.5.sp,
                            fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (activa) EstiloApple.acento else FDColors.TextPrimary,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )

                    Icon(
                        imageVector = FeatherIcons.ChevronRight,
                        contentDescription = null,
                        tint = if (activa) EstiloApple.acento else EstiloApple.grisIcono.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
