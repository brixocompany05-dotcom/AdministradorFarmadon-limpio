package com.app.administradorfarmadon.disenotemaapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.*

/**
 * Tema Maestro de Farmadon con Soporte para Escala Adaptativa y Tokens Universales.
 * Centraliza la estética empresarial y la densidad visual dinámica.
 */
@Composable
fun FarmadonAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val yaEscalado = PadreDisenoFarmadon.LocalTemaPadreAplicado.current
    val density = LocalDensity.current
    
    // Provee la densidad escalada canónica del Padre manteniendo fontScale intacto.
    // Si ya fue aplicada en la raíz, preserva la densidad actual sin volver a multiplicar.
    val scaledDensity = if (yaEscalado) density else PadreDisenoFarmadon.crearDensidadEscalada(density)

    // Transición tipo foco con cuerda: se ejecuta únicamente en fase de dibujo
    // (Canvas) sin recomponer el árbol de la app ni retrasar status bar / navigation bar.
    var inicializado by remember { mutableStateOf(false) }
    var ultimoTema by remember { mutableStateOf(darkTheme) }
    val veloFocoAlpha = remember { Animatable(0f) }
    var apagandoFoco by remember { mutableStateOf(darkTheme) }

    LaunchedEffect(darkTheme) {
        if (!inicializado) {
            inicializado = true
            ultimoTema = darkTheme
            return@LaunchedEffect
        }
        if (darkTheme != ultimoTema) {
            ultimoTema = darkTheme
            apagandoFoco = darkTheme
            veloFocoAlpha.snapTo(if (darkTheme) 0.56f else 0.42f)
            veloFocoAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 420,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                )
            )
        }
    }

    val coloresFarmadon = PadreDisenoFarmadon.resolverColores(darkTheme)
    val espaciadoFarmadon = EspaciadoFarmadon()
    val tipografiaFarmadon = TipografiaFarmadon()
    val formasFarmadon = FormasFarmadon()

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = coloresFarmadon.botonPrimarioFondo, // Ahora el primario es Negro/Blanco (Neutro)
            surface = coloresFarmadon.superficieDefecto,
            background = coloresFarmadon.fondoBase,
            onSurface = coloresFarmadon.textoPrincipal,
            onBackground = coloresFarmadon.textoPrincipal,
            surfaceVariant = coloresFarmadon.inputFondo, // Fondo del cajón de texto
            onSurfaceVariant = coloresFarmadon.inputPlaceholder,
            outline = coloresFarmadon.inputBorde,
            error = coloresFarmadon.estadoPeligro
        )
    } else {
        lightColorScheme(
            primary = coloresFarmadon.botonPrimarioFondo, // Ahora el primario es Negro Carbón (Neutro)
            surface = coloresFarmadon.superficieDefecto,
            background = coloresFarmadon.fondoBase,
            onSurface = coloresFarmadon.textoPrincipal,
            onBackground = coloresFarmadon.textoPrincipal,
            surfaceVariant = coloresFarmadon.inputFondo, // Fondo blanco sobre panel gris
            onSurfaceVariant = coloresFarmadon.inputPlaceholder,
            outline = coloresFarmadon.inputBorde,
            error = coloresFarmadon.estadoPeligro
        )
    }

    val baseTypography = MaterialTheme.typography
    val appTypography = Typography(
        displayLarge = baseTypography.displayLarge.copy(fontFamily = InterPremium),
        displayMedium = baseTypography.displayMedium.copy(fontFamily = InterPremium),
        displaySmall = baseTypography.displaySmall.copy(fontFamily = InterPremium),
        headlineLarge = baseTypography.headlineLarge.copy(fontFamily = InterPremium),
        headlineMedium = baseTypography.headlineMedium.copy(fontFamily = InterPremium),
        headlineSmall = baseTypography.headlineSmall.copy(fontFamily = InterPremium),
        titleLarge = baseTypography.titleLarge.copy(fontFamily = InterPremium),
        titleMedium = baseTypography.titleMedium.copy(fontFamily = InterPremium),
        titleSmall = baseTypography.titleSmall.copy(fontFamily = InterPremium),
        bodyLarge = baseTypography.bodyLarge.copy(fontFamily = InterPremium),
        bodyMedium = baseTypography.bodyMedium.copy(fontFamily = InterPremium),
        bodySmall = baseTypography.bodySmall.copy(fontFamily = InterPremium),
        labelLarge = baseTypography.labelLarge.copy(fontFamily = InterPremium),
        labelMedium = baseTypography.labelMedium.copy(fontFamily = InterPremium),
        labelSmall = baseTypography.labelSmall.copy(fontFamily = InterPremium)
    )

    @Suppress("DEPRECATION")
    CompositionLocalProvider(
        PadreDisenoFarmadon.LocalTemaPadreAplicado provides true,
        LocalDensity provides scaledDensity,
        LocalColoresFarmadon provides coloresFarmadon,
        LocalEspaciadoFarmadon provides espaciadoFarmadon,
        LocalTipografiaFarmadon provides tipografiaFarmadon,
        LocalFormasFarmadon provides formasFarmadon,
        androidx.compose.ui.platform.LocalTextInputService provides null
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = appTypography,
            shapes = MaterialTheme.shapes,
            content = {
                Box(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        color = coloresFarmadon.fondoBase,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        content()
                    }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val alphaActual = veloFocoAlpha.value
                        if (alphaActual <= 0.001f) return@Canvas
                        val colorCentro = if (apagandoFoco) {
                            Color(0xFF0A0A0D).copy(alpha = alphaActual * 0.65f)
                        } else {
                            Color(0xFFFFF5DC).copy(alpha = alphaActual)
                        }
                        val colorBorde = if (apagandoFoco) {
                            Color.Black.copy(alpha = alphaActual)
                        } else {
                            Color(0xFFFFFBF0).copy(alpha = alphaActual * 0.72f)
                        }
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(colorCentro, colorBorde),
                                radius = size.maxDimension * 0.85f
                            )
                        )
                    }
                }
            }
        )
    }
}
