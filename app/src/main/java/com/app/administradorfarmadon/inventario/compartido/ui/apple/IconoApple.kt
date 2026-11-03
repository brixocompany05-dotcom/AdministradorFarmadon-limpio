package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * Icono de acceso con el aspecto de iOS: cuadro redondeado relleno de color
 * con el glifo en blanco, como los iconos de Ajustes en iOS e iPadOS.
 *
 * Cuando el acceso está bloqueado el cuadro queda en gris de pista y el
 * glifo en gris de icono: se ve de un vistazo que esa puerta está cerrada,
 * sin gritar ni manchar la pantalla de rojo.
 *
 * @param icono Glifo del acceso.
 * @param color Color del cuadro cuando el acceso está abierto.
 * @param modifier Modificador del contenedor.
 * @param atenuado true si el acceso está bloqueado (gris en lugar de color).
 */
@Composable
fun IconoAjusteApple(
    icono: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    atenuado: Boolean = false
) {
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (atenuado) EstiloApple.fondoPista else color),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = if (atenuado) EstiloApple.grisIcono else Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}
