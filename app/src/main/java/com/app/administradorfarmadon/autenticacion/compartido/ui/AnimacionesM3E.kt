package com.app.administradorfarmadon.autenticacion.compartido.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring

/**
 * Especificaciones de movimiento de **Material 3 Expressive (M3E)** para Login y Registro.
 *
 * Reproduce exactamente la física oficial de resortes de `MotionScheme.expressive()`:
 * - **Spatial** (`fast` / `default` / `slow`): resortes con rebote sutil y respuesta orgánica
 *   para movimientos, escalas, transiciones de paso y cambios de tamaño.
 * - **Effects** (`fast` / `default` / `slow`): resortes críticamente amortiguados (`dampingRatio = 1f`)
 *   sin rebote para transiciones de color, opacidad y elevación visual.
 */
object AnimacionesM3E {

    /** Resorte espacial rápido para micro-interacciones (escalas, insignias, checks). */
    fun <T> fastSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.6f,
        stiffness = 800f
    )

    /** Resorte espacial estándar para transiciones de pantalla y aparición de tarjetas. */
    fun <T> defaultSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.8f,
        stiffness = 380f
    )

    /** Resorte espacial pausado para entradas amplias o pantallas completas. */
    fun <T> slowSpatial(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.8f,
        stiffness = 200f
    )

    /** Resorte de efectos rápido para cambios de color de bordes, fondos y texto. */
    fun <T> fastEffects(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 1f,
        stiffness = 3800f
    )

    /** Resorte de efectos estándar para fades y aparición de capas/overlays. */
    fun <T> defaultEffects(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 1f,
        stiffness = 1600f
    )
}
