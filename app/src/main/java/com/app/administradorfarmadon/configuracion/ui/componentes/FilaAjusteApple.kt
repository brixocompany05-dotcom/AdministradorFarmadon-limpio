package com.app.administradorfarmadon.configuracion.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple

/**
 * Sangría de los separadores de fila: la línea de pelo arranca después del
 * cuadro de icono, como en Ajustes de iOS. Vive en un solo lugar para que
 * todas las filas del módulo compartan la misma medida.
 */
private val sangriaIconoFila = 58.dp

/**
 * Fila de acceso con el aspecto de Ajustes de iOS.
 *
 * Compuesta por el cuadro de icono a la izquierda, el nombre del acceso con
 * su explicación debajo y el indicador de la derecha (chevron si abre una
 * pantalla, candado si está cerrada). Al tocarla se pinta de gris claro
 * como en iOS: sin ondas, sin rebotes y con respuesta inmediata.
 *
 * @param icono Glifo del acceso.
 * @param colorIcono Color del cuadro de icono.
 * @param titulo Nombre del acceso.
 * @param descripcion Explicación corta de qué hay adentro.
 * @param bloqueada true si esta sesión no puede abrir el acceso.
 * @param onClick Aviso al tocar la fila.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun FilaAjusteApple(
    icono: ImageVector,
    colorIcono: Color,
    titulo: String,
    descripcion: String,
    bloqueada: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val presionado by interaction.collectIsPressedAsState()
    // iOS: al presionar, la fila se pinta de gris claro (no hay ondas ni rebotes).
    val fondo by animateColorAsState(
        targetValue = if (presionado) EstiloApple.fondoPista else Color.Transparent,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "fondoFilaAjuste"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .background(fondo)
            .clickable(
                interactionSource = interaction,
                indication = null
            ) { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconoAjusteApple(
            icono = icono,
            color = colorIcono,
            atenuado = bloqueada
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (bloqueada) FDColors.TextSecondary else FDColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (descripcion.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = descripcion,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Icon(
            imageVector = if (bloqueada) Icons.Default.Lock else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = if (bloqueada) EstiloApple.grisIcono else EstiloApple.grisGrupo,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Separador de pelo entre filas de un mismo grupo: arranca después del cuadro
 * de icono para que el texto de cada fila quede alineado en columna.
 */
@Composable
fun SeparadorFilaApple() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = sangriaIconoFila)
            .height(0.5.dp)
            .background(EstiloApple.separador)
    )
}
