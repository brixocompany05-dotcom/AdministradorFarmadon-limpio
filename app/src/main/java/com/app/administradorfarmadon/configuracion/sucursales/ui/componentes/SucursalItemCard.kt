package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Storefront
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
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula

/**
 * Fila de una sede dentro del directorio, con el aspecto de Ajustes de iOS.
 *
 * No es una tarjeta suelta: es una fila de la lista agrupada, con el cuadro de
 * icono a la izquierda, el nombre y los datos de la sede en columna y el
 * chevron a la derecha. Un puntito verde o ámbar sobre el icono dice si la
 * sede está operando o en mantenimiento.
 *
 * @param sucursal Datos reales de la sede.
 * @param estaSeleccionada true si es la sede abierta en el panel derecho.
 * @param onClick Aviso al tocar la fila.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SucursalItemCard(
    sucursal: Sucursal,
    estaSeleccionada: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val presionado by interaction.collectIsPressedAsState()
    val fondo by animateColorAsState(
        targetValue = when {
            estaSeleccionada -> EstiloApple.acento.copy(alpha = 0.12f)
            presionado -> EstiloApple.fondoPista
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "fondoFilaSede"
    )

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
        Box(contentAlignment = Alignment.BottomEnd) {
            IconoAjusteApple(
                icono = Icons.Default.Storefront,
                color = if (estaSeleccionada) EstiloApple.acento else EstiloApple.grafito
            )
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .background(
                        if (sucursal.activa) EstiloApple.verde else EstiloApple.ambar,
                        CircleShape
                    )
                    .border(1.5.dp, EstiloApple.fondoTarjeta, CircleShape)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = sucursal.nombre,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (sucursal.esPrincipal) {
                    InsigniaCapsula(
                        texto = "Principal",
                        color = EstiloApple.grafito
                    )
                }
            }

            Text(
                text = sucursal.direccion.ifBlank { "Sin dirección" },
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (sucursal.serieBoleta.isNotBlank()) {
                Text(
                    text = "Serie ${sucursal.serieBoleta} · ${sucursal.serieFactura} · ${sucursal.serieNotaCreditoBoleta} · ${sucursal.serieNotaCreditoFactura}",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = if (estaSeleccionada) EstiloApple.acento else EstiloApple.grisGrupo,
            modifier = Modifier.size(18.dp)
        )
    }
}
