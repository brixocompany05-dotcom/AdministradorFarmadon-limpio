package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.usuarios.datos.UsuarioFarmacia
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula

/**
 * Fila de un colaborador dentro del directorio, con el aspecto de Ajustes de
 * iOS.
 *
 * Avatar con iniciales, nombre y, debajo, rol y sede. Un puntito verde o
 * rojo dice si el acceso está activo; la cuenta del dueño aparece con
 * candado porque es intocable.
 *
 * @param usuario Ficha real del colaborador.
 * @param estaSeleccionado true si es el colaborador abierto en el panel derecho.
 * @param onClick Aviso al tocar la fila.
 * @param modifier Modificador del contenedor.
 * @param esUsuarioActual true si es la cuenta con la que se entró.
 */
@Composable
fun UsuarioItemCard(
    usuario: UsuarioFarmacia,
    estaSeleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    esUsuarioActual: Boolean = false,
    mostrarSede: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val presionado by interaction.collectIsPressedAsState()
    val fondo by animateColorAsState(
        targetValue = when {
            estaSeleccionado -> EstiloApple.acento.copy(alpha = 0.12f)
            presionado -> EstiloApple.fondoPista
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "fondoFilaUsuario"
    )

    val esActivo = usuario.acceso && usuario.estado == "ACTIVO"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .background(fondo)
            .clickable(
                interactionSource = interaction,
                indication = null
            ) { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = usuario.nombre,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (esUsuarioActual) {
                    InsigniaCapsula(
                        texto = "Tú",
                        color = EstiloApple.acento
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InsigniaCapsula(
                    texto = usuario.rolNombre,
                    color = EstiloApple.grafito
                )
                if (mostrarSede || usuario.sucursalId == "todas") {
                    Text(
                        text = usuario.sucursalNombre,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .size(8.dp)
                .background(
                    if (esActivo) EstiloApple.verde else EstiloApple.rojo,
                    CircleShape
                )
        )
    }
}
