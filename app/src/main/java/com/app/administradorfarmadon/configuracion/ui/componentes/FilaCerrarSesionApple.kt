package com.app.administradorfarmadon.configuracion.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple

/**
 * Fila de "Cerrar sesión" con el aspecto de iOS: es una acción que se separa
 * del resto de ajustes y se pinta de rojo, como las filas destructivas de
 * Ajustes en iOS, para que nadie la confunda con un apartado más.
 *
 * @param onClick Aviso al cerrar la sesión.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun FilaCerrarSesionApple(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val presionado by interaction.collectIsPressedAsState()
    val fondo by animateColorAsState(
        targetValue = if (presionado) EstiloApple.fondoPista else Color.Transparent,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "fondoFilaCerrarSesion"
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
            icono = Icons.AutoMirrored.Filled.Logout,
            color = EstiloApple.rojo
        )

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = "Cerrar sesión",
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = EstiloApple.rojo
        )
    }
}
