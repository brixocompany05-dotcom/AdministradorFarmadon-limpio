package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.ShoppingBag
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick

import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * 🏝️ SELECTOR DE TIPO DE FICHA ESTILO IPADOS SEGMENTED CONTROL.
 *
 * Ubicado en el centro del Top Bar para alternar entre 'Producto General' y 'Ficha Médica':
 * - Acabado limpio Apple en tono gris pista con pastilla blanca activa de micro-elevación.
 * - Cero fondo negro invasivo en modo claro.
 * - Transición morfológica suave al alternar entre modos.
 * - Retroalimentación táctil física (bounceClick).
 *
 * @param esMedicamento true si está activa la ficha de medicamento, false para consumo general.
 * @param onCambiarModo Emite el nuevo estado seleccionado.
 * @param modifier Modificador de diseño del contenedor.
 */
@Composable
fun IslaDinamicaTipoProductoApple(
    esMedicamento: Boolean,
    onCambiarModo: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val esOscuro = FDColors.isDark
    // Fondo nativo Apple: gris pista suave en claro, carbón suave en oscuro (cero negro invasivo)
    val fondoIsla = if (esOscuro) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)
    val bordeIsla = if (esOscuro) Color(0x35FFFFFF) else Color(0x18000000)

    Surface(
        modifier = modifier
            .animateContentSize(tween(260, easing = FastOutSlowInEasing))
            .clip(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = fondoIsla,
        border = BorderStroke(0.5.dp, bordeIsla),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Segmento 1: Consumo General
            SegmentoIslaDinamicaItem(
                titulo = if (!esMedicamento) "Producto General" else "General",
                icono = Icons.Outlined.ShoppingBag,
                activo = !esMedicamento,
                onClick = { onCambiarModo(false) }
            )

            // Segmento 2: Ficha Médica
            SegmentoIslaDinamicaItem(
                titulo = if (esMedicamento) "Ficha Médica" else "Médico",
                icono = Icons.Outlined.Medication,
                activo = esMedicamento,
                onClick = { onCambiarModo(true) }
            )
        }
    }
}

/**
 * Segmento táctil interactivo estilo Apple con pastilla flotante blanca/carbón.
 */
@Composable
private fun SegmentoIslaDinamicaItem(
    titulo: String,
    icono: ImageVector,
    activo: Boolean,
    onClick: () -> Unit
) {
    val esOscuro = FDColors.isDark
    val fondoSegmento by animateColorAsState(
        targetValue = when {
            activo && esOscuro -> Color(0xFF636366)
            activo -> Color.White
            else -> Color.Transparent
        },
        animationSpec = tween(200),
        label = "segmentBg"
    )
    val colorContenido by animateColorAsState(
        targetValue = when {
            activo && esOscuro -> Color.White
            activo -> Color(0xFF111827)
            esOscuro -> Color(0xFFA1A1AA)
            else -> Color(0xFF6B7280)
        },
        animationSpec = tween(200),
        label = "segmentContent"
    )
    val colorIcono by animateColorAsState(
        targetValue = if (activo) EstiloApple.acento else colorContenido,
        animationSpec = tween(200),
        label = "segmentIcon"
    )

    Surface(
        shape = RoundedCornerShape(17.dp),
        color = fondoSegmento,
        shadowElevation = if (activo && !esOscuro) 1.5.dp else 0.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(17.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .bounceClick()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = colorIcono,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = titulo,
                style = FDType.Body.copy(
                    fontSize = 12.sp,
                    fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                    color = colorContenido
                )
            )
        }
    }
}
