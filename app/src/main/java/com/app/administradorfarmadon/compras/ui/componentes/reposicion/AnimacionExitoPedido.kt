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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import kotlinx.coroutines.launch

/**
 * Celebración de pedido enviado: el panel derecho se vacía y el check da una
 * vuelta como moneda en verde. Animación pura de UI (sin lógica ni datos).
 */
@Composable
fun AnimacionExitoPedido(
    proveedorNombre: String,
    unidades: Int,
    numeroOrden: String? = null,
    estado: String = "EN CAMINO",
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
                .background(FDColors.Success),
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
                    text = "¡PEDIDO ENVIADO!",
                    style = FDType.Heading2.copy(fontWeight = FontWeight.Black, fontSize = 20.sp),
                    color = FDColors.Success,
                    textAlign = TextAlign.Center
                )
                if (!numeroOrden.isNullOrBlank()) {
                    Text(
                        text = "ORDEN: $numeroOrden",
                        style = FDType.Heading3.copy(fontSize = 15.sp, fontWeight = FontWeight.Black),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                }
                Text(
                    text = if (unidades > 0) "$unidades und · $proveedorNombre" else proveedorNombre,
                    style = FDType.Body.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                Surface(
                    color = FDColors.Success.copy(alpha = 0.12f),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "ESTADO: ${estado.uppercase()}",
                        style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                        color = FDColors.Success,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
