package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Texto de una sola línea que reduce su tamaño hasta entrar en el ancho real.
 *
 * Evita los saltos de línea en identificadores largos (número de factura,
 * documento, código, nombre de proveedor) sin recortar el contenido. El
 * algoritmo mide con la tipografía real del tema y busca por bisección el
 * tamaño más grande que cabe; si ni el mínimo alcanza, usa elipsis como último
 * recurso honesto (R3, R31).
 *
 * @param texto Contenido a dibujar.
 * @param modifier Modificador del contenedor.
 * @param color Color del texto; por defecto, el color de contenido del tema.
 * @param tamanoMax Tamaño ideal cuando el texto cabe completo.
 * @param tamanoMin Piso de legibilidad; por defecto 8sp.
 * @param anchoMaximo Ancho conocido en columnas fijas; null usa el ancho disponible.
 * @param fontWeight Peso tipográfico; null conserva el del tema.
 * @param alineacion Alineación horizontal del texto.
 */
@Composable
fun TextoAutoAjustadoApple(
    texto: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    tamanoMax: TextUnit,
    tamanoMin: TextUnit = 8.sp,
    anchoMaximo: Dp? = null,
    fontWeight: FontWeight? = null,
    alineacion: TextAlign = TextAlign.Start
) {
    val estiloTema = LocalTextStyle.current
    val colorFinal = if (color == Color.Unspecified) LocalContentColor.current else color
    if (anchoMaximo != null) {
        val tamano = recordarTamanoQueCabe(
            texto = texto,
            anchoMaximo = anchoMaximo,
            estiloBase = estiloTema,
            tamanoMax = tamanoMax,
            tamanoMin = tamanoMin,
            fontWeight = fontWeight
        )
        Text(
            text = texto,
            modifier = modifier,
            color = colorFinal,
            style = estiloTema,
            fontSize = tamano,
            fontWeight = fontWeight,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = alineacion
        )
    } else {
        BoxWithConstraints(modifier = modifier) {
            val tamano = recordarTamanoQueCabe(
                texto = texto,
                anchoMaximo = maxWidth,
                estiloBase = estiloTema,
                tamanoMax = tamanoMax,
                tamanoMin = tamanoMin,
                fontWeight = fontWeight
            )
            Text(
                text = texto,
                color = colorFinal,
                style = estiloTema,
                fontSize = tamano,
                fontWeight = fontWeight,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = alineacion
            )
        }
    }
}

/**
 * Calcula por bisección el tamaño de letra más grande que mantiene el texto en
 * una sola línea dentro del ancho disponible.
 *
 * Se realizan ocho mediciones, suficiente para una precisión menor a 0.1sp
 * sin medir decenas de veces en cada recomposición.
 *
 * @param texto Contenido a medir.
 * @param anchoMaximo Ancho disponible en dp.
 * @param estiloBase Tipografía real del tema.
 * @param tamanoMax Tamaño ideal.
 * @param tamanoMin Piso de legibilidad.
 * @param fontWeight Peso tipográfico; null conserva el del tema.
 * @return Tamaño de letra que cabe en una sola línea.
 */
@Composable
private fun recordarTamanoQueCabe(
    texto: String,
    anchoMaximo: Dp,
    estiloBase: TextStyle,
    tamanoMax: TextUnit,
    tamanoMin: TextUnit,
    fontWeight: FontWeight?
): TextUnit {
    val medidor = rememberTextMeasurer()
    val densidad = LocalDensity.current
    val estilo = estiloBase.copy(fontWeight = fontWeight ?: estiloBase.fontWeight)
    return remember(texto, anchoMaximo, estilo, tamanoMax, tamanoMin, densidad) {
        val anchoPx = with(densidad) { anchoMaximo.toPx() }
        if (anchoPx <= 0f || texto.isBlank() || tamanoMax.value <= tamanoMin.value) {
            return@remember tamanoMax
        }
        // Vía rápida: el ~95% de etiquetas cortas ya caben en tamanoMax sin bisección.
        val medidaMax = medidor.measure(
            text = AnnotatedString(texto),
            style = estilo.copy(fontSize = tamanoMax),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
        if (medidaMax.size.width <= anchoPx) {
            return@remember tamanoMax
        }
        var piso = tamanoMin.value
        var techo = tamanoMax.value
        var mejor = tamanoMin.value
        repeat(8) {
            val medio = (piso + techo) / 2f
            val medida = medidor.measure(
                text = AnnotatedString(texto),
                style = estilo.copy(fontSize = medio.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
            if (medida.size.width <= anchoPx) {
                mejor = medio
                piso = medio
            } else {
                techo = medio
            }
        }
        mejor.sp
    }
}
