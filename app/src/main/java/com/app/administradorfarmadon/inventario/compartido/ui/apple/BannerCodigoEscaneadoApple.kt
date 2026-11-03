package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Pill verde flotante que confirma un escaneo con la pistola física.
 *
 * Un solo componente para toda la app (R25): la animación, el color y el
 * texto no se copian entre pantallas. Cada pantalla conserva su propio
 * estado (lo muestra, lo apaga sola a los segundos) y aquí solo se dibuja.
 *
 * @param codigo Código escaneado a mostrar; null mientras no haya escaneo.
 * @param modifier Posición y márgenes que decide la pantalla que lo usa.
 */
@Composable
fun BannerCodigoEscaneadoApple(
    codigo: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = codigo != null,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it },
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(1.dp, EstiloApple.verde.copy(alpha = 0.6f)),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = EstiloApple.verde,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Código de barras asignado: ${codigo.orEmpty()}",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    )
                )
            }
        }
    }
}
