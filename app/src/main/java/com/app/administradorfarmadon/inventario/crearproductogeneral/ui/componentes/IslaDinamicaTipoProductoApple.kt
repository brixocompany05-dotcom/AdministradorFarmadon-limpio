package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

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

/**
 * 🏝️ SELECTOR DE TIPO DE FICHA ESTILO ISLA DINÁMICA (APPLE DYNAMIC ISLAND).
 *
 * Ubicado en el centro del Top Bar para liberar el 100% del espacio vertical del formulario:
 * - Cápsula obsidiana de alta fidelidad con micro-borde blanco translúcido.
 * - Transición morfológica suave al alternar entre 'Producto General' y 'Ficha Médica'.
 * - Diseño limpio, sin ruidos, sin badges decorativos ni puntos distractores.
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
    // Cápsula negra obsidiana Dynamic Island
    val fondoIsla = if (FDColors.isDark) Color(0xFF000000) else Color(0xFF0F0F12)
    val bordeIsla = Color(0x35FFFFFF)

    Surface(
        modifier = modifier
            .animateContentSize(tween(260, easing = FastOutSlowInEasing))
            .clip(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = fondoIsla,
        border = BorderStroke(0.8.dp, bordeIsla),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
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
 * Segmento táctil interactivo dentro de la cápsula de la Isla Dinámica.
 */
@Composable
private fun SegmentoIslaDinamicaItem(
    titulo: String,
    icono: ImageVector,
    activo: Boolean,
    onClick: () -> Unit
) {
    val fondoSegmento by animateColorAsState(
        targetValue = if (activo) Color.White else Color.Transparent,
        animationSpec = tween(220),
        label = "segmentBg"
    )
    val colorContenido by animateColorAsState(
        targetValue = if (activo) Color(0xFF0F0F12) else Color(0x99FFFFFF),
        animationSpec = tween(220),
        label = "segmentContent"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = fondoSegmento,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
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
                tint = colorContenido,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = titulo,
                style = FDType.Body.copy(
                    fontSize = 12.sp,
                    fontWeight = if (activo) FontWeight.Bold else FontWeight.Medium,
                    color = colorContenido
                )
            )
        }
    }
}
