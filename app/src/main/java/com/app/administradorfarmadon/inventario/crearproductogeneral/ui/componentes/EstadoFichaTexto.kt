package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState

/** Tono visual de la línea de estado de la ficha. */
enum class TonoEstadoFicha {
    /** Todavía faltan datos obligatorios. */
    PENDIENTE,

    /** Hay algo que revisar antes de guardar (duplicado, envase, error). */
    ERROR,

    /** La ficha está completa y lista para guardar. */
    LISTO
}

/**
 * Texto único de la línea de estado de la ficha.
 *
 * @param texto Lo que se muestra (una sola línea).
 * @param tono Cómo se pinta (pendiente, error o listo).
 */
data class TextoEstadoFicha(
    val texto: String,
    val tono: TonoEstadoFicha
)

/**
 * Decide la línea de estado que ve la persona encima del botón Guardar.
 *
 * No es un adorno: es la explicación que hace seguro un botón siempre activo.
 * Nombra el PRIMER campo que falta en el orden visual de la ficha y resume el
 * resto en "y N más"; cuando no falta nada, lo dice; cuando hay algo que
 * revisar (código duplicado, envase incoherente, error de campo), lo nombra.
 *
 * Es pura: se prueba sin Compose ni Firebase.
 *
 * @param state Estado único de la ficha.
 * @return Texto y tono de la línea.
 */
fun textoEstadoFicha(state: CrearProductoUiState): TextoEstadoFicha {
    val pendientes = state.camposPendientes
    if (pendientes.isNotEmpty()) {
        val primero = pendientes.first()
        val resto = pendientes.size - 1
        return TextoEstadoFicha(
            texto = if (resto > 0) "Falta: $primero y $resto más" else "Falta: $primero",
            tono = TonoEstadoFicha.PENDIENTE
        )
    }
    if (state.productoExistenteDuplicado != null) {
        return TextoEstadoFicha("Revisa el código de barras", TonoEstadoFicha.ERROR)
    }
    if (!state.envaseYUnidadCombinan) {
        return TextoEstadoFicha("Revisa la presentación", TonoEstadoFicha.ERROR)
    }
    if (state.avisoCategoriaParecida != null) {
        return TextoEstadoFicha("Revisa la categoría", TonoEstadoFicha.ERROR)
    }
    if (state.errores.isNotEmpty()) {
        return TextoEstadoFicha("Revisa los campos marcados", TonoEstadoFicha.ERROR)
    }
    return TextoEstadoFicha("Todo listo para guardar", TonoEstadoFicha.LISTO)
}

/**
 * Línea de estado de la ficha, en una sola línea y sin saltos de altura.
 *
 * Se anuncia con [LiveRegionMode.Polite] para que un lector de pantalla avise
 * cuando cambia lo que falta, sin interrumpir lo que la persona escribe.
 *
 * @param state Estado único de la ficha.
 * @param modifier Modificador del texto.
 */
@Composable
fun LineaEstadoFichaApple(
    state: CrearProductoUiState,
    modifier: Modifier = Modifier
) {
    val linea = textoEstadoFicha(state)
    val color = when (linea.tono) {
        TonoEstadoFicha.PENDIENTE -> FDColors.TextSecondary
        TonoEstadoFicha.ERROR -> EstiloApple.rojo
        TonoEstadoFicha.LISTO -> EstiloApple.verde
    }
    Text(
        text = linea.texto,
        style = FDType.Caption.copy(
            fontSize = 11.5.sp,
            fontWeight = if (linea.tono == TonoEstadoFicha.LISTO) FontWeight.SemiBold else FontWeight.Normal
        ),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}
