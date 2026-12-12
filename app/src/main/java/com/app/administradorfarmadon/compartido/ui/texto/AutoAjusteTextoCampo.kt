package com.app.administradorfarmadon.compartido.ui.texto

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import kotlin.math.floor

const val TAMANO_MINIMO_CAMPO_SP = 9.5f
const val PASO_REDUCCION_CAMPO_SP = 0.5f
const val MARGEN_CURSOR_PX = 8f

/**
 * Calcula de forma determinista el mayor tamaño de fuente entre [minSp] y [baseSp]
 * (en pasos de [pasoSp]) para que el texto escrito quepa completo dentro de
 * [anchoDisponiblePx] sin recortarse ni quedar ilegible.
 *
 * Algoritmo único reutilizable en toda la aplicación y verificable en JVM sin Compose.
 */
fun calcularTamanoTextoAjustadoSp(
    baseSp: Float,
    minSp: Float = TAMANO_MINIMO_CAMPO_SP,
    anchoDisponiblePx: Float,
    pasoSp: Float = PASO_REDUCCION_CAMPO_SP,
    margenPx: Float = MARGEN_CURSOR_PX,
    medirAnchoPx: (Float) -> Float
): Float {
    if (baseSp <= 0f || anchoDisponiblePx <= margenPx) return baseSp

    val limiteMin = minSp.coerceIn(6f, baseSp)
    val pasoSeguro = pasoSp.coerceAtLeast(0.25f)
    val anchoUtil = anchoDisponiblePx - margenPx

    if (medirAnchoPx(baseSp) <= anchoUtil) return baseSp
    if (medirAnchoPx(limiteMin) > anchoUtil) return limiteMin

    val totalPasos = floor(((baseSp - limiteMin) / pasoSeguro).toDouble()).toInt().coerceAtLeast(0)
    var bajo = 0
    var alto = totalPasos
    var mejorIndice = 0

    while (bajo <= alto) {
        val medio = (bajo + alto) ushr 1
        val candidatoSp = (limiteMin + medio * pasoSeguro).coerceAtMost(baseSp)
        if (medirAnchoPx(candidatoSp) <= anchoUtil) {
            mejorIndice = medio
            bajo = medio + 1
        } else {
            alto = medio - 1
        }
    }

    return (limiteMin + mejorIndice * pasoSeguro).coerceAtMost(baseSp)
}

/**
 * Calcula y memoriza el [TextStyle] reducido solo lo necesario para que [texto]
 * quepa en [anchoDisponiblePx] sin recortes, recuperando el tamaño original al borrar.
 */
@Composable
fun rememberEstiloCampoAutoAjustable(
    texto: String,
    estiloBase: TextStyle,
    anchoDisponiblePx: Int,
    tamanoMinimoSp: Float = TAMANO_MINIMO_CAMPO_SP,
    visualTransformation: VisualTransformation = VisualTransformation.None
): TextStyle {
    val measurer = rememberTextMeasurer()
    val fontSizeSp = remember(texto, estiloBase, anchoDisponiblePx, tamanoMinimoSp, visualTransformation) {
        val baseSp = if (estiloBase.fontSize.isSpecified) estiloBase.fontSize.value else 14f
        if (texto.isEmpty() || anchoDisponiblePx <= 0) {
            baseSp
        } else {
            val textoVisual = if (visualTransformation == VisualTransformation.None) {
                texto
            } else {
                visualTransformation.filter(AnnotatedString(texto)).text.text
            }
            if (textoVisual.isEmpty()) {
                baseSp
            } else {
                calcularTamanoTextoAjustadoSp(
                    baseSp = baseSp,
                    minSp = tamanoMinimoSp,
                    anchoDisponiblePx = anchoDisponiblePx.toFloat(),
                    medirAnchoPx = { candidatoSp ->
                        measurer.measure(
                            text = textoVisual,
                            style = estiloBase.copy(fontSize = candidatoSp.sp),
                            maxLines = 1,
                            softWrap = false
                        ).size.width.toFloat()
                    }
                )
            }
        }
    }
    return remember(estiloBase, fontSizeSp) {
        estiloBase.copy(fontSize = fontSizeSp.sp)
    }
}

/**
 * Componente ÚNICO universal de entrada de texto en toda la aplicación (`String`).
 *
 * En campos de una línea (`singleLine = true` o `maxLines == 1`), mide automáticamente
 * el ancho real disponible para escribir y reduce el `fontSize` con
 * [calcularTamanoTextoAjustadoSp] si el texto excede el espacio.
 */
@Composable
fun BasicTextFieldAutoAjustable(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = TextStyle.Default,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    interactionSource: MutableInteractionSource? = null,
    cursorBrush: Brush = SolidColor(Color.Black),
    tamanoMinimoSp: Float = TAMANO_MINIMO_CAMPO_SP,
    decorationBox: @Composable (innerTextField: @Composable () -> Unit) -> Unit =
        @Composable { innerTextField -> innerTextField() }
) {
    var anchoInternoPx by remember { mutableIntStateOf(0) }
    val estiloFinal = if (singleLine || maxLines == 1) {
        rememberEstiloCampoAutoAjustable(
            texto = value,
            estiloBase = textStyle,
            anchoDisponiblePx = anchoInternoPx,
            tamanoMinimoSp = tamanoMinimoSp,
            visualTransformation = visualTransformation
        )
    } else {
        textStyle
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = estiloFinal,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        visualTransformation = visualTransformation,
        onTextLayout = onTextLayout,
        interactionSource = interactionSource,
        cursorBrush = cursorBrush,
        decorationBox = { innerTextField ->
            decorationBox {
                MedidorAnchoInternoCampo(
                    anchoActualPx = anchoInternoPx,
                    onAnchoMedido = { anchoInternoPx = it },
                    contenido = innerTextField
                )
            }
        }
    )
}

/**
 * Componente ÚNICO universal de entrada de texto en toda la aplicación (`TextFieldValue`).
 *
 * Mantiene cursor/selección intactos (compatible con teclados y escáner) mientras ajusta
 * automáticamente el tamaño de fuente en campos estrechos de una línea.
 */
@Composable
fun BasicTextFieldAutoAjustable(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = TextStyle.Default,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    interactionSource: MutableInteractionSource? = null,
    cursorBrush: Brush = SolidColor(Color.Black),
    tamanoMinimoSp: Float = TAMANO_MINIMO_CAMPO_SP,
    decorationBox: @Composable (innerTextField: @Composable () -> Unit) -> Unit =
        @Composable { innerTextField -> innerTextField() }
) {
    var anchoInternoPx by remember { mutableIntStateOf(0) }
    val estiloFinal = if (singleLine || maxLines == 1) {
        rememberEstiloCampoAutoAjustable(
            texto = value.text,
            estiloBase = textStyle,
            anchoDisponiblePx = anchoInternoPx,
            tamanoMinimoSp = tamanoMinimoSp,
            visualTransformation = visualTransformation
        )
    } else {
        textStyle
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = estiloFinal,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        visualTransformation = visualTransformation,
        onTextLayout = onTextLayout,
        interactionSource = interactionSource,
        cursorBrush = cursorBrush,
        decorationBox = { innerTextField ->
            decorationBox {
                MedidorAnchoInternoCampo(
                    anchoActualPx = anchoInternoPx,
                    onAnchoMedido = { anchoInternoPx = it },
                    contenido = innerTextField
                )
            }
        }
    )
}

/**
 * Texto de una línea con autoajuste automático cuando su contenedor es estrecho
 * (ej. selectores táctiles de fecha o valores compactos).
 */
@Composable
fun TextoAutoAjustable(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    tamanoMinimoSp: Float = TAMANO_MINIMO_CAMPO_SP
) {
    var anchoPx by remember { mutableIntStateOf(0) }
    val estiloConColor = if (color != Color.Unspecified) style.copy(color = color) else style
    val estiloAjustado = rememberEstiloCampoAutoAjustable(
        texto = text,
        estiloBase = estiloConColor,
        anchoDisponiblePx = anchoPx,
        tamanoMinimoSp = tamanoMinimoSp
    )
    Layout(
        modifier = modifier,
        content = {
            Text(
                text = text,
                style = estiloAjustado,
                maxLines = 1,
                softWrap = false
            )
        }
    ) { measurables, constraints ->
        if (constraints.hasBoundedWidth && constraints.maxWidth > 0 && constraints.maxWidth != anchoPx) {
            anchoPx = constraints.maxWidth
        }
        val placeable = measurables.first().measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }
}

@Composable
private fun MedidorAnchoInternoCampo(
    anchoActualPx: Int,
    onAnchoMedido: (Int) -> Unit,
    contenido: @Composable () -> Unit
) {
    Layout(content = contenido) { measurables, constraints ->
        if (constraints.hasBoundedWidth && constraints.maxWidth > 0 && constraints.maxWidth != anchoActualPx) {
            onAnchoMedido(constraints.maxWidth)
        }
        val placeable = measurables.first().measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }
}

/**
 * Caja con borde limpio que reemplaza al antiguo `OutlinedTextField` heredado usando
 * [BasicTextFieldAutoAjustable] y despeje automático arriba del teclado Viora (`String`).
 */
@Composable
fun OutlinedCajaTextoAutoAjustable(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    campoModifier: Modifier = Modifier,
    etiqueta: String? = null,
    placeholder: String = "",
    iconoInicio: (@Composable () -> Unit)? = null,
    iconoFin: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    placeholderStyle: TextStyle = textStyle,
    placeholderColor: Color = Color(0xFF8E8E93),
    etiquetaColor: Color = Color(0xFF6E6E73),
    cursorColor: Color = Color(0xFF007AFF),
    containerColor: Color = Color.Transparent,
    focusedBorderColor: Color = Color(0xFF007AFF),
    unfocusedBorderColor: Color = Color(0xFFD1D5DB),
    shape: Shape = RoundedCornerShape(12.dp),
    minHeight: Dp = 48.dp,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val estadoSincronizado = com.app.administradorfarmadon.compartido.ui.teclado
        .rememberTextoSincronizado(value, onValueChange)
    OutlinedCajaTextoAutoAjustable(
        value = estadoSincronizado.value,
        onValueChange = { estadoSincronizado.onValueChange(it) },
        modifier = modifier,
        campoModifier = campoModifier,
        etiqueta = etiqueta,
        placeholder = placeholder,
        iconoInicio = iconoInicio,
        iconoFin = iconoFin,
        enabled = enabled,
        singleLine = singleLine,
        textStyle = textStyle,
        placeholderStyle = placeholderStyle,
        placeholderColor = placeholderColor,
        etiquetaColor = etiquetaColor,
        cursorColor = cursorColor,
        containerColor = containerColor,
        focusedBorderColor = focusedBorderColor,
        unfocusedBorderColor = unfocusedBorderColor,
        shape = shape,
        minHeight = minHeight,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions
    )
}

/**
 * Caja con borde limpio que reemplaza al antiguo `OutlinedTextField` heredado usando
 * [BasicTextFieldAutoAjustable] y despeje automático arriba del teclado Viora (`TextFieldValue`).
 */
@Composable
fun OutlinedCajaTextoAutoAjustable(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    campoModifier: Modifier = Modifier,
    etiqueta: String? = null,
    placeholder: String = "",
    iconoInicio: (@Composable () -> Unit)? = null,
    iconoFin: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    placeholderStyle: TextStyle = textStyle,
    placeholderColor: Color = Color(0xFF8E8E93),
    etiquetaColor: Color = Color(0xFF6E6E73),
    cursorColor: Color = Color(0xFF007AFF),
    containerColor: Color = Color.Transparent,
    focusedBorderColor: Color = Color(0xFF007AFF),
    unfocusedBorderColor: Color = Color(0xFFD1D5DB),
    shape: Shape = RoundedCornerShape(12.dp),
    minHeight: Dp = 48.dp,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    var tieneFoco by remember { mutableStateOf(false) }
    val altoTotal = if (etiqueta != null) minHeight + 22.dp else minHeight
    val anchoBorde = if (tieneFoco) 1.5.dp else 1.dp
    val colorBorde = if (tieneFoco) focusedBorderColor else unfocusedBorderColor

    Column(
        modifier = modifier.visibleSobreTeclado(altoTotal),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (!etiqueta.isNullOrBlank()) {
            Text(
                text = etiqueta,
                style = placeholderStyle.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (tieneFoco) focusedBorderColor else etiquetaColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .clip(shape)
                .background(containerColor, shape)
                .border(BorderStroke(anchoBorde, colorBorde), shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (iconoInicio != null) {
                iconoInicio()
            }
            BasicTextFieldAutoAjustable(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = singleLine,
                textStyle = textStyle,
                cursorBrush = SolidColor(cursorColor),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { tieneFoco = it.isFocused || it.hasFocus }
                    .then(campoModifier),
                decorationBox = { campo ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.text.isEmpty() && placeholder.isNotBlank()) {
                            Text(
                                text = placeholder,
                                style = placeholderStyle,
                                color = placeholderColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        campo()
                    }
                }
            )
            if (iconoFin != null) {
                iconoFin()
            }
        }
    }
}
