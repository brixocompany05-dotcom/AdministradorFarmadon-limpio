package com.app.administradorfarmadon.autenticacion.login.ui.componentes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.app.administradorfarmadon.autenticacion.compartido.ui.AnimacionesM3E
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import kotlinx.coroutines.delay

/**
 * Identidad de marca de Viora con movimiento vivo.
 *
 * Las letras entran **una a una**, subiendo y apareciendo con un muelle corto y
 * staggered: es el gesto que hace que la pantalla se sienta viva sin nickelar
 * un solo color raro. Solo negro, blanco y el azul de iOS.
 */
@Composable
fun LoginIdentidad(
    modifier: Modifier = Modifier,
    esOscuro: Boolean = true
) {
    val colorTitulo = if (esOscuro) Color.White else FDColors.TextPrimary
    val colorSecundario = if (esOscuro) Color.White.copy(alpha = 0.55f) else FDColors.TextSecondary

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val specEntrada = AnimacionesM3E.defaultSpatial<Float>()
            "VIORA".forEachIndexed { indice, letra ->
                val entrada = remember { Animatable(0f) }
                LaunchedEffect(indice) {
                    delay(70L * indice)
                    entrada.animateTo(
                        targetValue = 1f,
                        animationSpec = specEntrada
                    )
                }
                Text(
                    text = letra.toString(),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = 6.sp
                    ),
                    color = colorTitulo,
                    modifier = Modifier.graphicsLayer {
                        alpha = entrada.value
                        translationY = (1f - entrada.value) * 28.dp.toPx()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = "BY BRIXO",
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 7.sp
            ),
            color = colorSecundario
        )

        Spacer(modifier = Modifier.height(4.dp))

    }
}
