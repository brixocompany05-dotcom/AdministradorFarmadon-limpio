package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CampoParedAntiPrisa
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaParedAntiPrisa
import kotlinx.coroutines.delay

/**
 * Segundos que la persona tiene para revisar lo que puso la ayuda.
 */
private const val SEGUNDOS_REVISION = 3

/**
 * Espera anti-prisa ya resuelta para el botón que la muestra.
 *
 * @param activa true mientras el botón está frenado por la espera.
 * @param segundosRestantes Segundos que faltan para poder guardar.
 * @param texto Texto único que el botón debe mostrar (vacío si no hay espera).
 */
data class EsperaParedAntiPrisa(
    val activa: Boolean,
    val segundosRestantes: Int,
    val texto: String
)

/**
 * Dueño único del conteo y del texto de la pared anti-prisa (R25).
 *
 * La pantalla lo llama UNA vez y comparte el resultado con la cabecera
 * (tablet horizontal) y la barra inferior (vertical): una sola cuenta de
 * 3 segundos y un solo texto. Si cada botón contara por su cuenta, uno
 * podría cambiar sin el otro y la persona vería mensajes distintos según
 * la orientación.
 *
 * La regla de cuándo aplica la espera vive en [ReglaParedAntiPrisa] (pura y
 * testeable); aquí solo se cuenta el tiempo y se arma el texto.
 *
 * @param estado Estado actual de la ficha.
 * @return La espera activa (si la hay) con su texto y su cuenta regresiva.
 */
@Composable
fun recordarParedAntiPrisa(estado: CrearProductoUiState): EsperaParedAntiPrisa {
    val regla = ReglaParedAntiPrisa.evaluar(estado)

    var segundosRestantes by remember(regla.activa) {
        mutableIntStateOf(if (regla.activa) SEGUNDOS_REVISION else 0)
    }
    LaunchedEffect(regla.activa) {
        if (!regla.activa) return@LaunchedEffect
        segundosRestantes = SEGUNDOS_REVISION
        while (segundosRestantes > 0) {
            delay(1000)
            segundosRestantes--
        }
    }

    val activa = regla.activa && segundosRestantes > 0
    return EsperaParedAntiPrisa(
        activa = activa,
        segundosRestantes = segundosRestantes,
        texto = if (activa) textoParedAntiPrisa(regla.campo, segundosRestantes) else ""
    )
}

/**
 * Texto único de la pared anti-prisa.
 *
 * Vive en un solo lugar para que la cabecera y la barra inferior digan
 * exactamente lo mismo: qué revisar y cuánto falta.
 *
 * @param campo Dato que la persona debe revisar.
 * @param segundosRestantes Segundos que faltan para poder guardar.
 * @return Texto listo para el botón.
 */
internal fun textoParedAntiPrisa(campo: CampoParedAntiPrisa, segundosRestantes: Int): String =
    when (campo) {
        CampoParedAntiPrisa.CONDICION_VENTA -> "Revisa la condición de venta ($segundosRestantes)"
        CampoParedAntiPrisa.PRINCIPIO_ACTIVO -> "Revisa el principio activo ($segundosRestantes)"
    }
