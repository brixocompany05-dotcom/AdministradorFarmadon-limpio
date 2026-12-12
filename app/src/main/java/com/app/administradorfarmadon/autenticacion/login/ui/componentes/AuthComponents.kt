package com.app.administradorfarmadon.autenticacion.login.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import com.app.administradorfarmadon.autenticacion.compartido.ui.AnimacionesM3E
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.aModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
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
 * @param colorCampo         relleno del campo en reposo (el gris "inset" de iOS por defecto).
 * @param colorFoco          color del cursor y del anillo de foco.
 * @param isActive           permite resaltar el campo desde el estado activo del teclado propio.
 * @param colorCampoActivo   relleno del campo cuando está enfocado o activo.
 * @param colorBordeReposo   borde sutil del campo cuando no tiene foco ni error.
 * @param cursorAntesDeArroba en campos de correo, mantiene el cursor antes del `@` al completar dominios rápidos.
 * @param onClear            acción opcional de limpieza en un toque (`×`) cuando el campo tiene texto.
 * @param onEnterPressed     callback ejecutado al presionar Enter/NumPadEnter desde un teclado físico.
 */
@Composable
fun ExecutiveInput(
    s: MedidaAdaptativa,
    label: String,
    value: String,
    icon: ImageVector? = null,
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
    onFocused: (Boolean) -> Unit = {},
    colorCampo: Color = EstiloApple.fondoCampo,
    colorFoco: Color = EstiloApple.acento,
    isActive: Boolean = false,
    colorCampoActivo: Color = colorCampo,
    colorBordeReposo: Color = Color.Transparent,
    cursorAntesDeArroba: Boolean = true,
    onClear: (() -> Unit)? = null,
    onEnterPressed: (() -> Unit)? = null,
    tecladoVioraId: String? = null,
    modoTecladoViora: ModoTecladoViora? = null,
    alSiguienteTeclado: (() -> Unit)? = null,
    alListoTeclado: (() -> Unit)? = null,
    cerrarTecladoAlListo: Boolean = true,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    val estaActivo = (isFocused || isActive) && !readOnly
    val hasError = !errorText.isNullOrBlank()
    val controllerViora = LocalVioraKeyboardController.current
    val idVioraEfectivo = remember(tecladoVioraId, label, placeholder) {
        tecladoVioraId ?: "exec_${label.hashCode()}_${placeholder.hashCode()}"
    }
    val altoReservaCampo = if (hasError || !helpText.isNullOrBlank()) 90.dp else 74.dp

    val colorTexto by animateColorAsState(
        targetValue = if (readOnly) FDColors.TextTertiary else FDColors.TextPrimary,
        animationSpec = AnimacionesM3E.fastEffects(),
        label = "textoCampo"
    )
    val fondoAnimado by animateColorAsState(
        targetValue = if (estaActivo) colorCampoActivo else colorCampo,
        animationSpec = AnimacionesM3E.fastEffects(),
        label = "fondoCampo"
    )
    val bordeAnimado by animateColorAsState(
        targetValue = when {
            hasError -> EstiloApple.rojo.copy(alpha = 0.75f)
            estaActivo -> colorFoco
            else -> colorBordeReposo
        },
        animationSpec = AnimacionesM3E.fastEffects(),
        label = "bordeCampo"
    )
    val grosorBorde = when {
        hasError || estaActivo -> 1.5.dp
        colorBordeReposo != Color.Transparent -> 1.dp
        else -> 0.dp
    }
    val tintIcono by animateColorAsState(
        targetValue = when {
            hasError -> EstiloApple.rojo
            estaActivo -> colorFoco
            else -> EstiloApple.grisIcono
        },
        animationSpec = AnimacionesM3E.fastEffects(),
        label = "iconoCampo"
    )

    Column(
        modifier = modifier.visibleSobreTeclado(altoReservaCampo),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            color = when {
                hasError -> EstiloApple.rojo
                estaActivo -> FDColors.TextPrimary
                else -> FDColors.TextSecondary
            },
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                fontWeight = if (estaActivo) FontWeight.SemiBold else FontWeight.Medium
            )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(EstiloApple.radioCampo))
                .background(fondoAnimado)
                .then(
                    if (grosorBorde > 0.dp) {
                        Modifier.border(
                            width = grosorBorde,
                            color = bordeAnimado,
                            shape = RoundedCornerShape(EstiloApple.radioCampo)
                        )
                    } else {
                        Modifier
                    }
                )
                .clickable(
                    enabled = !readOnly,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    runCatching { focusRequester.requestFocus() }
                    onFocused(true)
                }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tintIcono,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = FDColors.TextTertiary,
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp)
                        )
                    }
                    var tfValue by remember {
                        mutableStateOf(
                            TextFieldValue(
                                text = value,
                                selection = TextRange(
                                    if (keyboardType == KeyboardType.Email && cursorAntesDeArroba && value.contains("@")) {
                                        value.indexOf("@")
                                    } else {
                                        value.length
                                    }
                                )
                            )
                        )
                    }
                    // Solo sincroniza cuando el texto cambia externamente (píldoras/teclado propio)
                    // o cuando se activa cursorAntesDeArroba, sin pisar el cursor en edición manual.
                    LaunchedEffect(value, cursorAntesDeArroba) {
                        if (value != tfValue.text) {
                            val objetivo = if (keyboardType == KeyboardType.Email && cursorAntesDeArroba && value.contains("@")) {
                                value.indexOf("@")
                            } else {
                                value.length
                            }
                            tfValue = TextFieldValue(value, TextRange(objetivo))
                        } else if (keyboardType == KeyboardType.Email && cursorAntesDeArroba && value.contains("@")) {
                            val objetivo = value.indexOf("@")
                            if (tfValue.selection.start != objetivo) {
                                tfValue = tfValue.copy(selection = TextRange(objetivo))
                            }
                        }
                    }
                    BasicTextFieldAutoAjustable(
                        value = tfValue,
                        onValueChange = { nuevo ->
                            tfValue = nuevo
                            controllerViora?.actualizarCursor(
                                idCampo = idVioraEfectivo,
                                posicion = nuevo.selection.end,
                                nuevoTexto = nuevo.text
                            )
                            onValueChange(nuevo.text)
                        },
                        readOnly = readOnly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .vioraKeyboard(
                                idCampo = idVioraEfectivo,
                                etiqueta = label,
                                valorActual = value,
                                modo = modoTecladoViora ?: keyboardType.aModoTecladoViora(),
                                habilitado = !readOnly,
                                placeholder = placeholder,
                                cerrarAlListo = cerrarTecladoAlListo,
                                cursorInicial = tfValue.selection.end,
                                alCambiarValor = onValueChange,
                                alSiguiente = alSiguienteTeclado,
                                alListo = alListoTeclado
                            )
                            .onFocusChanged {
                                isFocused = it.isFocused
                                onFocused(it.isFocused)
                            }
                            .onPreviewKeyEvent { keyEvent ->
                                if (onEnterPressed != null &&
                                    keyEvent.type == KeyEventType.KeyUp &&
                                    (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                                ) {
                                    onEnterPressed()
                                    true
                                } else {
                                    false
                                }
                            }
                            .semantics { contentDescription = label },
                        textStyle = EstiloApple.cuerpo.copy(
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
                if (onClear != null && value.isNotEmpty() && !readOnly && !isPassword) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable {
                                onClear()
                                runCatching { focusRequester.requestFocus() }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.grisIcono.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Limpiar $label",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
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
