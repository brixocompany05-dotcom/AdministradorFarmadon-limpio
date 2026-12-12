package com.app.administradorfarmadon.disenotemaapp.ui.tokens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/**
 * Formas Estándar de Farmadon (curvas suaves premium: aire y modernidad).
 */
@Immutable
data class FormasFarmadon(
    val extraPequena: RoundedCornerShape = RoundedCornerShape(8.dp),
    val pequena: RoundedCornerShape = RoundedCornerShape(10.dp),
    val mediana: RoundedCornerShape = RoundedCornerShape(14.dp),
    val grande: RoundedCornerShape = RoundedCornerShape(20.dp),
    val extraGrande: RoundedCornerShape = RoundedCornerShape(28.dp),
    val completa: RoundedCornerShape = RoundedCornerShape(50)
)

val LocalFormasFarmadon = staticCompositionLocalOf { FormasFarmadon() }
