package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.ColoresClarosFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.ColoresOscurosFarmadon

/**
 * Colores del menú lateral de Farmadon.
 *
 * Identidad monocromática: negro y perlado sobre gris. La fila seleccionada se
 * invierte sobre una **pastilla de acento** (negro en claro, perlado en
 * oscuro) y encima va el color del propio panel, de modo que el texto se lea
 * siempre: blanco sobre negro en claro, negro sobre perlado en oscuro. Es el
 * mismo inverso que usa iOS en sus menús laterales.
 */
object SidebarTheme {
    var isDark by mutableStateOf(true)
    private val paleta get() = com.app.administradorfarmadon.disenotemaapp.ui.PadreDisenoFarmadon.resolverColores(isDark)

    val Background: Color
        get() = paleta.sidebarFondo

    val TextPrimary: Color
        get() = paleta.textoPrincipal

    val TextSecondary: Color
        get() = paleta.sidebarItemInactivoTexto

    val Border: Color
        get() = paleta.sidebarBorde

    val Accent: Color
        get() = paleta.sidebarItemActivoIcono

    val ActiveBg: Color
        get() = paleta.sidebarItemActivoFondo

    val ActiveText: Color
        get() = paleta.sidebarItemActivoTexto

    val InactiveIcon: Color
        get() = paleta.sidebarItemInactivoIcono

    val Destructive: Color
        get() = paleta.estadoPeligro

    /**
     * Azul de acción de iOS (claro #007AFF / oscuro #0A84FF).
     *
     * Es el mismo azul que usa el resto de la app (botones, enlaces y
     * estados activos), así que lo que queda encendido en el menú lateral
     * combina con lo que la persona ve en la pantalla.
     */
    val acento: Color
        get() = if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)

    /** Relleno tintado de la pastilla activa: azul suave, no un bloque opaco. */
    val pastillaActiva: Color
        get() = acento.copy(alpha = if (isDark) 0.20f else 0.12f)

    /** Relleno tenue para superficies secundarias (monograma, botón de pie). */
    val RellenoTenue: Color
        get() = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
}
