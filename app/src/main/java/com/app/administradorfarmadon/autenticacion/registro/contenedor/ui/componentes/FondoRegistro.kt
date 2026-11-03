package com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Fondo del registro con el aspecto de iOS.
 *
 * Gris agrupado neutro (negro puro en modo oscuro, estilo AMOLED) con un halo
 * azul apenas perceptible arriba. El halo es un detalle, no un tinte: si el
 * fondo se vuelve claramente azul, el campo gris deja de leerse y la pantalla
 * parece otra app.
 */
fun Modifier.fondoRegistro(): Modifier = drawBehind {
    drawRect(color = EstiloApple.fondoAgrupado)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                EstiloApple.acento.copy(alpha = 0.05f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.5f, 0f),
            radius = size.maxDimension * 0.9f
        )
    )
}
