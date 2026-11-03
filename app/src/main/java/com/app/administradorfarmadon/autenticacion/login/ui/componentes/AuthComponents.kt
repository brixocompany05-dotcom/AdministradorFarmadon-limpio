package com.app.administradorfarmadon.autenticacion.login.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Campo de texto del login con etiqueta, icono, ayuda y error, con el aspecto
 * de iOS.
 *
 * Un solo campo para todos los datos del formulario: la pantalla lo configura,
 * no lo duplica. El campo es una caja gris "inset" sin contorno (como en iOS),
 * la etiqueta va en caja normal y el error se escribe en rojo debajo, nunca
 * encerrando el campo.
 *
 * @param s                  medidas adaptativas del tema.
 * @param label              nombre del dato (se muestra y se usa como descripción).
 * @param value              texto actual del campo.
 * @param icon               icono que identifica el dato.
 * @param placeholder        ejemplo o instrucción mientras está vacío.
 * @param helpText           ayuda opcional bajo el campo.
 * @param errorText          error real del dato (si lo hay).
 * @param isPassword         oculta el contenido con puntos hasta que se muestre.
 * @param keyboardType       tipo de teclado apropiado para el dato.
 * @param onValueChange      entrega cada cambio de texto.
 * @param readOnly           el campo se lee pero no se edita.
 * @param modifier           ajustes de posición y tamaño.
 * @param trailing           contenido adicional al final del campo.
 * @param focusRequester     controla el foco del campo.
 * @param imeAction          acción del teclado (siguiente, listo...).
 * @param isProgrammaticScroll avisa cuando el foco mueve la pantalla.
 * @param onImeAction        se ejecuta al pulsar la acción del teclado.
 * @param colorCampo         relleno del campo (el gris "inset" de iOS por defecto).
 * @param colorFoco          color del cursor y del anillo de foco.
 */
@Composable
fun ExecutiveInput(
    s: MedidaAdaptativa,
    label: String,
    value: String,
    icon: ImageVector,
    placeholder: String,
    helpText: String? = null,
    errorText: String? = null,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    onValueChange: (String) -> Unit,
    readOnly: Boolean = false,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
    imeAction: ImeAction = ImeAction.Next,
    isProgrammaticScroll: MutableState<Boolean>? = null,
    onImeAction: () -> Unit = {},
    colorCampo: Color = EstiloApple.fondoCampo,
    colorFoco: Color = EstiloApple.acento,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    val hasError = !errorText.isNullOrBlank()

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(isFocused) {
        if (isFocused) {
            snapshotFlow { ime.getBottom(density) }
                .distinctUntilChanged()
                .collectLatest { bottomInset ->
                    if (bottomInset > 0) {
                        isProgrammaticScroll?.value = true
                        val offset = with(density) { 24.dp.toPx() }
                        bringIntoViewRequester.bringIntoView(
                            Rect(0f, 0f, fieldSize.width.toFloat(), fieldSize.height.toFloat() + offset)
                        )
                        isProgrammaticScroll?.value = false
                    }
                }
        }
    }

    val colorTexto by animateColorAsState(
        targetValue = if (readOnly) FDColors.TextTertiary else FDColors.TextPrimary,
        animationSpec = tween(150),
        label = "textoCampo"
    )

    Column(
        modifier = modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .onGloballyPositioned { fieldSize = it.size },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            color = if (hasError) EstiloApple.rojo else FDColors.TextSecondary,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal
            )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(EstiloApple.radioCampo))
                .background(colorCampo)
                .then(
                    if (hasError) {
                        Modifier.border(
                            width = 1.dp,
                            color = EstiloApple.rojo.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(EstiloApple.radioCampo)
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (hasError) EstiloApple.rojo else EstiloApple.grisIcono,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = FDColors.TextTertiary,
                            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp)
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        readOnly = readOnly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { isFocused = it.isFocused }
                            .semantics { contentDescription = label },
                        textStyle = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            color = colorTexto,
                            fontWeight = FontWeight.Medium
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isPassword) KeyboardType.Text else keyboardType,
                            capitalization = if (isPassword) {
                                KeyboardCapitalization.None
                            } else if (keyboardType == KeyboardType.Text) {
                                KeyboardCapitalization.Words
                            } else {
                                KeyboardCapitalization.None
                            },
                            imeAction = imeAction,
                            autoCorrectEnabled = false
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { onImeAction() },
                            onDone = { onImeAction() },
                            onGo = { onImeAction() },
                            onSend = { onImeAction() }
                        ),
                        visualTransformation = if (isPassword && !passwordVisible) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                        cursorBrush = SolidColor(colorFoco)
                    )
                }
                if (isPassword) {
                    // Sin tamaño a la fuerza: el botón conserva su objetivo
                    // táctil mínimo de 48dp (accesibilidad).
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                trailing?.invoke()
            }
        }

        if (errorText != null) {
            Text(
                text = errorText,
                color = EstiloApple.rojo,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        } else if (!helpText.isNullOrBlank()) {
            Text(
                text = helpText,
                color = FDColors.TextTertiary,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
            )
        }
    }
}
