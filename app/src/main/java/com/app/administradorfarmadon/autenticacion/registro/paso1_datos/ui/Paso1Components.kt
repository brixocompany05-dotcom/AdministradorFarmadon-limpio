package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Campo de selección con el aspecto de Ajustes de iOS.
 *
 * Es una fila de lista agrupada: el nombre a la izquierda, el valor a la
 * derecha y el chevron que dice "esto se abre". Sin recuadro: el contenedor
 * blanco de la tarjeta y la línea de pelo ya separan las filas.
 */
@Composable
fun RegistroSelectorField(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    error: String? = null,
    isWarning: Boolean = false,
    warningMessage: String? = null,
    s: MedidaAdaptativa,
    placeholder: String? = "Toca para seleccionar...",
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Default.LocationOn
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp
                ),
                color = if (enabled) FDColors.TextSecondary else FDColors.TextTertiary
            )
            if (!enabled && isWarning.not()) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Bloqueado",
                    tint = FDColors.TextTertiary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(EstiloApple.radioCampo))
                .background(EstiloApple.fondoCampo)
                .clickable(enabled = enabled) { onClick() }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled && value.isNotBlank()) EstiloApple.acento else EstiloApple.grisIcono,
                modifier = Modifier.size(18.dp)
            )

            Text(
                text = value.ifBlank { placeholder ?: "" },
                style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = if (enabled && value.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (enabled) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = EstiloApple.grisGrupo,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (error != null) {
            Text(
                text = error,
                color = EstiloApple.rojo,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
            )
        } else if (warningMessage != null) {
            Text(
                text = warningMessage,
                color = EstiloApple.ambar,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
            )
        }
    }
}

/**
 * Campo de texto del registro con el aspecto de iOS.
 *
 * La etiqueta va arriba, en caja normal y en gris (nunca en mayúsculas), y el
 * campo es una caja gris "inset" sin contorno: en iOS los campos se
 * reconocen por su fondo, no por un borde. El error se escribe en rojo debajo.
 */
@Composable
fun RegistroTextField(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onFocus: (() -> Unit)? = null,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    showPasswordToggle: Boolean = false,
    focusRequester: FocusRequester? = null,
    onImeAction: (() -> Unit)? = null,
    s: MedidaAdaptativa,
    placeholder: String? = null,
    // Texto fijo NO editable al inicio del campo (ej.: prefijo telefónico "+51").
    prefixText: String? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    readOnly: Boolean = false,
    isWarning: Boolean = false,
    warningMessage: String? = null,
    isProgrammaticScroll: MutableState<Boolean>? = null
) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }

    var isFocused by remember { mutableStateOf(false) }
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

    var passwordVisible by remember { mutableStateOf(false) }
    val isPassword = keyboardType == KeyboardType.Password

    val actualVisualTransformation = if (isPassword && !passwordVisible) {
        PasswordVisualTransformation()
    } else {
        visualTransformation
    }

    val finalTrailingIcon = if (isPassword && showPasswordToggle) {
        {
            Icon(
                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = if (passwordVisible) "Ocultar" else "Mostrar",
                tint = EstiloApple.grisIcono,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { passwordVisible = !passwordVisible }
            )
        }
    } else {
        trailingIcon
    }

    Column(
        modifier = modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .onGloballyPositioned { fieldSize = it.size },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                // Con el foco puesto, la etiqueta se tiñe de azul: se ve de un
                // vistazo en qué campo se está escribiendo.
                color = when {
                    isFocused -> EstiloApple.acento
                    readOnly && !isWarning -> FDColors.TextTertiary
                    else -> FDColors.TextSecondary
                }
            )
            if (readOnly && !isWarning) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Bloqueado",
                    tint = FDColors.TextTertiary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(EstiloApple.radioCampo))
                .background(EstiloApple.fondoCampo)
                .then(
                    if (error != null) {
                        Modifier.border(
                            width = 1.dp,
                            color = EstiloApple.rojo.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(EstiloApple.radioCampo)
                        )
                    } else if (isFocused) {
                        Modifier.border(
                            width = 1.5.dp,
                            color = EstiloApple.acento,
                            shape = RoundedCornerShape(EstiloApple.radioCampo)
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (prefixText != null) {
                Text(
                    text = prefixText,
                    color = FDColors.TextSecondary,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp)
                )
                Spacer(Modifier.width(6.dp))
            }

            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty() && !placeholder.isNullOrBlank()) {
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
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                        .onFocusChanged { focusState ->
                            isFocused = focusState.isFocused
                            if (focusState.isFocused) {
                                onFocus?.invoke()
                            }
                        },
                    textStyle = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        color = if (readOnly && !isWarning) FDColors.TextTertiary else FDColors.TextPrimary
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
                    keyboardActions = KeyboardActions(onAny = { onImeAction?.invoke() }),
                    visualTransformation = actualVisualTransformation,
                    cursorBrush = SolidColor(EstiloApple.acento)
                )
            }

            finalTrailingIcon?.invoke()
        }

        if (error != null) {
            Text(
                text = error,
                color = EstiloApple.rojo,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
            )
        } else if (warningMessage != null) {
            Text(
                text = warningMessage,
                color = EstiloApple.ambar,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
            )
        }
    }
}

/**
 * Lista de requisitos de la contraseña, con el aspecto de iOS: cada regla se
 * marca con un check verde o con un punto gris.
 */
@Composable
fun ChecklistContrasena(pass: String, s: MedidaAdaptativa) {
    val reglas = listOf(
        "Mínimo 8 caracteres" to (pass.length >= 8),
        "Al menos 1 mayúscula" to pass.any { it.isUpperCase() },
        "Al menos 1 número" to pass.any { it.isDigit() }
    )

    Column(
        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        reglas.forEach { (label, met) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (met) EstiloApple.verde.copy(alpha = 0.16f) else EstiloApple.fondoPista
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (met) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                Text(
                    text = label,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = if (met) EstiloApple.verde else FDColors.TextTertiary
                )
            }
        }
    }
}
