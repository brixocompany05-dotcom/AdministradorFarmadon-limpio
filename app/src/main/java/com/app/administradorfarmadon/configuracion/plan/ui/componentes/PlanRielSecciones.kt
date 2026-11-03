package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.Icon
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
 */
data class ElementoSeccionPlan(val titulo: String, val icono: ImageVector)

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
            ElementoSeccionPlan("Mi plan", Icons.Default.Diamond),
            ElementoSeccionPlan("Facturación", Icons.AutoMirrored.Filled.ReceiptLong),
            ElementoSeccionPlan("Cómo pagar", Icons.Default.AccountBalance)
        )
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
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
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconoAjusteApple(
                    icono = seccion.icono,
                    color = if (activa) EstiloApple.acento else EstiloApple.grafito,
                    atenuado = !activa
                )

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = seccion.titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (activa) EstiloApple.acento else FDColors.TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}
