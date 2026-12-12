package com.app.administradorfarmadon.configuracion.metodospago.ui.componentes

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TipoPagoFijo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple

/**
 * Fila interactiva de un canal de pago, con el aspecto de Ajustes de iOS.
 *
 * @param tipo Canal de pago del catálogo fijo.
 * @param totalInstancias Cuántas cuentas tiene registradas.
 * @param activasInstancias Cuántas están activas.
 * @param seleccionado true si es el canal abierto.
 * @param onClick Aviso al tocar la fila.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun FilaTipoRiel(
    tipo: TipoPagoFijo,
    totalInstancias: Int,
    activasInstancias: Int,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val presionado by interaction.collectIsPressedAsState()
    val fondo by animateColorAsState(
        targetValue = when {
            seleccionado -> EstiloApple.acento.copy(alpha = 0.12f)
            presionado -> EstiloApple.fondoPista
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "fondoCanalPago"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(fondo)
            .heightIn(min = 52.dp)
            .clickable(
                interactionSource = interaction,
                indication = null
            ) { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconoAjusteApple(
            icono = tipo.icono,
            color = tipo.colorMarca
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tipo.nombre,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.5.sp,
                    fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (seleccionado) EstiloApple.acento else FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val textoEstado = if (tipo.unica) {
                if (activasInstancias > 0) "Activo en caja" else "Inactivo"
            } else if (totalInstancias > 0) {
                if (activasInstancias > 0) "Configurado" else "Guardado (inactivo)"
            } else {
                "Sin configurar"
            }

            Text(
                text = textoEstado,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                color = if (activasInstancias > 0) EstiloApple.verde else FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (activasInstancias > 0 || totalInstancias > 0) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        if (activasInstancias > 0) EstiloApple.verde else EstiloApple.grisIcono,
                        CircleShape
                    )
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = if (seleccionado) EstiloApple.acento else EstiloApple.grisIcono.copy(alpha = 0.65f),
            modifier = Modifier.size(18.dp)
        )
    }
}
