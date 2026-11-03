package com.app.administradorfarmadon.disenotemaapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import kotlin.math.pow

/**
 * Adaptador de compatibilidad para la escala visual de Farmadon.
 *
 * Delega en la clase Padre canónica [PadreDisenoFarmadon] garantizando
 * de forma inmutable el 95% de zoom en todo el sistema (R25).
 */
object EscalaAdaptativa {
    @Composable
    fun calcularFactorEscala(): Float = PadreDisenoFarmadon.factorZoom
}
