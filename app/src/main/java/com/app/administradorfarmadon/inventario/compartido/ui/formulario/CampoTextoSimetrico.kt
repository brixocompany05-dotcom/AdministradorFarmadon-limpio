package com.app.administradorfarmadon.inventario.compartido.ui.formulario

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.aModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado

/**
 * Pincel degradado para campos completados por IA en formularios de inventario.
 */
fun pincelResaltadoIaShared(): Brush =
    Brush.horizontalGradient(listOf(FDColors.IaDesde, FDColors.IaHasta))

/**
 * Campo de texto "inset" de iOS, compartido por Crear y Editar Producto.
 *
 * Solo dibuja el control: la etiqueta vive en la fila que lo envuelve
 * ([com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaCampoApple]),
 * igual que en iOS. El campo tiene fondo gris sin contorno, anillo de color
 * al enfocarse y, sobre todo, queda siempre por encima del teclado: la persona
 * nunca escribe a ciegas ni tiene que cerrarlo a mano.
 *
 * @param value Texto actual.
 * @param onValueChange Aviso con el texto nuevo.
 * @param placeholder Texto de ayuda cuando está vacío.
 * @param modifier Modificador del contenedor.
 * @param leadingIcon Icono a la izquierda (opcional).
 * @param trailingIcon Icono a la derecha (opcional).
 * @param onTrailingIconClick Aviso al tocar el icono de la derecha.
 * @param trailingContent Contenido a la derecha (opcional, tiene prioridad sobre el icono).
 * @param keyboardType Tipo de teclado.
 * @param imeAction Acción del teclado.
 * @param onImeAction Aviso al terminar de escribir.
 * @param enabled false si el campo es de solo lectura.
 * @param isError true si el campo está en error.
 * @param errorMessage Explicación del error.
 * @param resaltadoIa true si el campo lo rellenó la ayuda (se marca en morado).
 * @param maxLength Tope de caracteres del campo (null = sin tope). Evita que un
 *                  texto se guarde recortado sin que la persona lo note: al
 *                  llegar al tope se muestra el contador.
 */
@Composable
fun CampoTextoSimetrico(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    onTrailingIconClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    enabled: Boolean = true,
    isError: Boolean = false,
    errorMessage: String = "",
    resaltadoIa: Boolean = false,
    maxLength: Int? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val glowIa = resaltadoIa && !isError && enabled

    val dynamicFontSize = when {
        value.length > 35 -> 13.sp
        value.length > 22 -> 14.sp
        else -> 15.sp
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .visibleSobreTeclado(46.dp)
                .clip(RoundedCornerShape(EstiloApple.radioCampo))
                .background(
                    when {
                        !enabled -> FDColors.InputBackground.copy(alpha = 0.6f)
                        glowIa -> FDColors.IaDesde.copy(alpha = 0.08f)
                        isError -> FDColors.Error.copy(alpha = 0.06f)
                        else -> EstiloApple.fondoCampo
                    }
                )
                .then(
                    // Campo "inset" de iOS: sin contorno en reposo; el foco y
                    // el error sí se marcan con un anillo de color.
                    if (glowIa) Modifier.border(
                        width = 2.dp,
                        brush = pincelResaltadoIaShared(),
                        shape = RoundedCornerShape(EstiloApple.radioCampo)
                    ) else if (isFocused || isError) Modifier.border(
                        width = 1.5.dp,
                        color = if (isError) FDColors.Error else EstiloApple.acento,
                        shape = RoundedCornerShape(EstiloApple.radioCampo)
                    ) else Modifier
                )
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = when {
                            !enabled -> FDColors.TextDisabled
                            glowIa -> FDColors.IaDesde
                            isFocused || value.isNotBlank() -> EstiloApple.acento
                            else -> FDColors.TextTertiary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }

                val estadoTexto = rememberTextoSincronizado(value) { nuevo ->
                    if (enabled) {
                        val limitado = if (maxLength != null && nuevo.length > maxLength) {
                            nuevo.take(maxLength)
                        } else {
                            nuevo
                        }
                        onValueChange(limitado)
                    }
                }
                BasicTextFieldAutoAjustable(
                    value = estadoTexto.value,
                    onValueChange = { nuevo ->
                        if (enabled) {
                            val limitado = if (maxLength != null && nuevo.text.length > maxLength) {
                                nuevo.copy(text = nuevo.text.take(maxLength))
                            } else {
                                nuevo
                            }
                            estadoTexto.onValueChange(limitado)
                        }
                    },
                    enabled = enabled,
                    readOnly = !enabled,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .focusRequester(focusRequester)
                        .vioraKeyboard(
                            idCampo = "simetrico_${placeholder.hashCode()}",
                            etiqueta = placeholder.ifBlank { "Campo" },
                            valorActual = estadoTexto.value.text,
                            modo = keyboardType.aModoTecladoViora(),
                            habilitado = enabled,
                            placeholder = placeholder,
                            longitudMaxima = maxLength ?: 120,
                            alCambiarValor = { nuevo ->
                                if (enabled) {
                                    val limitado = if (maxLength != null && nuevo.length > maxLength) {
                                        nuevo.take(maxLength)
                                    } else {
                                        nuevo
                                    }
                                    estadoTexto.onTextoDirecto(limitado)
                                }
                            },
                            alListo = { onImeAction?.invoke() ?: focusManager.clearFocus() }
                        ),
                    singleLine = true,
                    interactionSource = interactionSource,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        autoCorrectEnabled = false,
                        imeAction = imeAction
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = { onImeAction?.invoke() ?: focusManager.clearFocus() },
                        onDone = { onImeAction?.invoke() ?: focusManager.clearFocus() },
                        onNext = { onImeAction?.invoke() ?: focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    textStyle = FDType.Body.copy(
                        color = if (!enabled) FDColors.TextDisabled else FDColors.TextPrimary,
                        fontSize = dynamicFontSize,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = FDType.Body.copy(
                                        color = FDColors.TextTertiary,
                                        fontSize = dynamicFontSize
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                if (!enabled) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Bloqueado",
                        tint = FDColors.TextDisabled,
                        modifier = Modifier.size(16.dp)
                    )
                } else if (trailingContent != null) {
                    trailingContent()
                } else if (trailingIcon != null) {
                    IconButton(
                        onClick = { onTrailingIconClick?.invoke() },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = trailingIcon,
                            contentDescription = "Acción",
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        if (isError && errorMessage.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorMessage,
                style = FDType.Caption.copy(color = FDColors.Error, fontSize = 11.sp)
            )
        }

        // Contador visible al llegar al tope: el carácter deja de entrar por una
        // razón a la vista, no por un recorte invisible al guardar.
        if (maxLength != null && (isFocused || value.length >= maxLength)) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${value.length}/$maxLength",
                style = FDType.Caption.copy(
                    fontSize = 11.sp,
                    color = if (value.length >= maxLength) FDColors.Warning else FDColors.TextTertiary
                ),
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
