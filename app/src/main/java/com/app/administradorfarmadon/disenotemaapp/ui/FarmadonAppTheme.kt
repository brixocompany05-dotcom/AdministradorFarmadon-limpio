package com.app.administradorfarmadon.disenotemaapp.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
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
                Surface(
                    color = coloresFarmadon.fondoBase
                ) {
                    content()
                }
            }
        )
    }
}
