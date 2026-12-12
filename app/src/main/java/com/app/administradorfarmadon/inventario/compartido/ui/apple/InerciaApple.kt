package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Factor de inercia de las listas de trabajo Farmadon.
 *
 * Conserva el arrastre natural del dedo y evita que un tirón fuerte recorra
 * varias pantallas antes de detenerse.
 */
private const val FACTOR_INERCIA_APPLE = 0.55f

/**
 * Tope de velocidad de la inercia en píxeles por segundo.
 *
 * Un gesto muy rápido no se convierte en un viaje largo: la lista sigue cerca
 * del dedo y la persona mantiene el control de lo que ve.
 */
private const val VELOCIDAD_MAXIMA_INERCIA_APPLE = 4200f

/**
 * Inercia corta y controlada para listas de trabajo (Kardex, lotes, historial).
 *
 * No cambia el arrastre 1:1: solo limita la velocidad con la que la lista
 * sigue sola después de soltar. Así bajar y subir no se siente como si la
 * pantalla se escapara ni obliga a esperar a que frene.
 *
 * Es una sola pieza compartida: si mañana se ajusta la sensación, se ajusta
 * aquí para todas las listas y no se copia el número en cada pantalla (R5.1).
 */
@Composable
fun recuerdoFlingAppleSuave(): FlingBehavior {
    val base = ScrollableDefaults.flingBehavior()
    return remember(base) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val velocidad = (initialVelocity * FACTOR_INERCIA_APPLE)
                    .coerceIn(-VELOCIDAD_MAXIMA_INERCIA_APPLE, VELOCIDAD_MAXIMA_INERCIA_APPLE)
                return with(base) { performFling(velocidad) }
            }
        }
    }
}
