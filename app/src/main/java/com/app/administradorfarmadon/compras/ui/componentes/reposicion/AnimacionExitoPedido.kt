package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import kotlinx.coroutines.launch

/**
 * Celebración de pedido enviado: el panel derecho se vacía y el check da una
 * vuelta como moneda. Animación pura de UI, sin lógica ni datos.
 *
 * @param proveedorNombre Proveedor al que se envió el pedido.
 * @param unidades Unidades totales del pedido.
 * @param numeroOrden Número visible de la orden, si ya se conoce.
 * @param estado Estado real devuelto por el servidor.
 * @param modifier Modificador externo.
 */
@Composable
fun AnimacionExitoPedido(
    proveedorNombre: String,
    unidades: Int,
    numeroOrden: String? = null,
    estado: String = "",
    modifier: Modifier = Modifier
) {
    val giro = remember { Animatable(0f) }
    val escala = remember { Animatable(0.5f) }
    val entradaTexto = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { giro.animateTo(360f, tween(950, easing = FastOutSlowInEasing)) }
        launch { escala.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
        launch {
            kotlinx.coroutines.delay(350)
            entradaTexto.animateTo(1f, tween(400))
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .graphicsLayer {
                    rotationY = giro.value
                    scaleX = escala.value
                    scaleY = escala.value
                }
                .clip(CircleShape)
                .background(EstiloApple.verde),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(52.dp)
            )
        }

        Spacer(Modifier.height(18.dp))

        Box(
            modifier = Modifier.graphicsLayer { alpha = entradaTexto.value },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Pedido enviado",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp
                    ),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                if (!numeroOrden.isNullOrBlank()) {
                    Text(
                        text = "Orden $numeroOrden",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = EstiloApple.acento,
                        textAlign = TextAlign.Center
                    )
                }
                val provTexto = proveedorNombre.trim().ifBlank { "Proveedor no confirmado" }
                Text(
                    text = if (unidades > 0) "$unidades und · $provTexto" else provTexto,
                    style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                val estadoTexto = estado.trim()
                    .replace('_', ' ')
                    .lowercase()
                    .replaceFirstChar { it.uppercase() }
                    .ifBlank { "Estado no confirmado" }
                InsigniaCapsula(
                    texto = estadoTexto,
                    color = EstiloApple.verde
                )
            }
        }
    }
}
