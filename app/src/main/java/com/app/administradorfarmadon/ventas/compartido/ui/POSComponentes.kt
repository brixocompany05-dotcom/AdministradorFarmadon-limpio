package com.app.administradorfarmadon.ventas.compartido.ui

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.aModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import java.util.Locale
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.logica.descripcionTurnoVencido

/**
 * Estado vacío estándar del POS: mismo aviso en todas las pestañas.
 */

@Composable
fun POSEmptyState(
    icono: ImageVector,
    titulo: String,
    subtitulo: String,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                color = FDColors.InputBackground.copy(alpha = 0.5f),
                shape = CircleShape,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icono, null, modifier = Modifier.size(32.dp), tint = FDColors.TextTertiary.copy(alpha = 0.5f))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = titulo, style = FDType.Heading3.copy(fontWeight = FontWeight.Black, fontSize = 15.sp), color = FDColors.TextPrimary)
                Text(text = subtitulo, style = FDType.Body.copy(fontSize = 12.sp), color = FDColors.TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 320.dp))
            }
        }
    }
}

@Composable
fun POSBadge(texto: String, tipo: TipoEstadoFarmadon) {
    val (fondo, color) = when (tipo) {
        TipoEstadoFarmadon.EXITO -> FDColors.SuccessSubtle to FDColors.Success
        TipoEstadoFarmadon.ALERTA -> FDColors.WarningSubtle to FDColors.Warning
        TipoEstadoFarmadon.PELIGRO -> FDColors.ErrorSubtle to FDColors.Error
        TipoEstadoFarmadon.NEUTRO -> FDColors.InputBackground to FDColors.TextTertiary
    }
    Surface(
        color = fondo,
        shape = FDShapes.XSmall,
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.3f))
    ) {
        Text(
            text = texto,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp),
            color = color
        )
    }
}

@Composable
fun POSSideSheet(
    visible: Boolean,
    onClose: () -> Unit,
    titulo: String,
    subtitulo: String = "",
    cerrable: Boolean = true,
    ancho: Dp = 500.dp,
    acciones: @Composable (RowScope.() -> Unit)? = null,
    contenido: @Composable ColumnScope.() -> Unit
) {
    if (visible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FDColors.Scrim.copy(alpha = 0.4f))
                .despejarTecladoViora()
                .clickable(onClick = { if (cerrable) onClose() }),
            contentAlignment = Alignment.CenterEnd
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(ancho)
                    // Consume los toques sobre el panel sin ripple: solo el fondo
                    // atenuado (Box padre) y Cerrar cierran la hoja. Con
                    // enabled=false el toque atravesaba el panel y lo cerraba.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
                color = FDColors.Surface,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, FDColors.Border)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header SideSheet
                    Row(
                        modifier = Modifier.padding(24.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = titulo, style = FDType.Heading2.copy(fontWeight = FontWeight.Black), color = FDColors.TextPrimary)
                            if (subtitulo.isNotEmpty()) {
                                Text(text = subtitulo, style = FDType.Caption, color = FDColors.TextTertiary)
                            }
                        }
                        IconButton(onClick = { if (cerrable) onClose() }) {
                            Icon(Icons.Default.Close, null)
                        }
                    }
                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
                    
                    Column(modifier = Modifier.weight(1f).padding(24.dp).verticalScroll(rememberScrollState())) {
                        contenido()
                    }

                    if (acciones != null) {
                        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            acciones()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun POSSurfacePanel(
    titulo: String = "",
    modifier: Modifier = Modifier,
    accionDerecha: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val s = recordarMedidaAdaptativa()
    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Medium,
        border = BorderStroke(s.borderWidth, FDColors.Border),
        modifier = modifier.fillMaxHeight()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (titulo.isNotBlank() || accionDerecha != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (titulo.isNotBlank()) {
                        Text(
                            text = titulo,
                            style = FDType.Heading3.copy(fontWeight = FontWeight.Black, fontSize = 14.5.sp),
                            color = FDColors.TextPrimary
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (accionDerecha != null) {
                        accionDerecha()
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
fun POSDenominationCounter(
    denominacion: String,
    cantidad: Int,
    onCantidadChange: (Int) -> Unit,
    simbolo: String = "S/",
    esMoneda: Boolean = false,
    enabled: Boolean = true
) {
    val valorDenom = denominacion.trim().toDoubleOrNull()
    val totalRow = if (valorDenom != null) valorDenom * cantidad else null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Label de Denominación
        Surface(
            color = if (esMoneda) FDColors.InputBackground else FDColors.Primary.copy(alpha = 0.08f),
            shape = FDShapes.Small,
            border = if (!esMoneda) BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.2f)) else null,
            modifier = Modifier.size(width = 76.dp, height = 36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = denominacion,
                    style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Black),
                    color = if (esMoneda) FDColors.TextPrimary else FDColors.Primary
                )
            }
        }

        Text(text = "×", style = FDType.Body.copy(fontSize = 14.sp), color = FDColors.TextTertiary)

        // Botones e Indicador de Cantidad
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                onClick = { if (enabled && cantidad > 0) onCantidadChange(cantidad - 1) },
                enabled = enabled,
                color = FDColors.InputBackground,
                shape = CircleShape,
                modifier = Modifier.size(34.dp),
                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Remove, null, modifier = Modifier.size(16.dp))
                }
            }

            Text(
                text = "$cantidad",
                style = FDType.Numeric.copy(fontSize = 18.sp, fontWeight = FontWeight.Black),
                color = if (enabled) FDColors.TextPrimary else FDColors.TextTertiary,
                modifier = Modifier.widthIn(min = 36.dp),
                textAlign = TextAlign.Center
            )

            Surface(
                onClick = { if (enabled) onCantidadChange(cantidad + 1) },
                enabled = enabled,
                color = FDColors.Primary.copy(alpha = 0.12f),
                shape = CircleShape,
                modifier = Modifier.size(34.dp),
                border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.3f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = if (enabled) FDColors.Primary else FDColors.TextTertiary)
                }
            }
        }

        // Subtotal acumulado por Denominación (denominación inválida: se marca, jamás 0 engañoso).
        Text(
            text = if (totalRow != null) "$simbolo " + String.format(Locale.US, "%.2f", totalRow) else "¡Revisar!",
            style = FDType.Numeric.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
            color = if (totalRow == null) FDColors.Error else if (cantidad > 0) FDColors.TextPrimary else FDColors.TextDisabled,
            modifier = Modifier.width(90.dp),
            textAlign = TextAlign.End
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FDSearchField(
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Buscar...",
    leadingIcon: ImageVector = Icons.Default.Search,
    focusRequester: FocusRequester? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Search),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    onEnterPressed: (() -> Unit)? = null,
    trailingContent: @Composable (RowScope.() -> Unit)? = null
) {
    val s = recordarMedidaAdaptativa()
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        color = if (enabled) FDColors.InputBackground else FDColors.InputBackground.copy(alpha = 0.5f),
        shape = FDShapes.Small,
        modifier = modifier.height(s.inputMinH)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(leadingIcon, null, tint = if (enabled) FDColors.Primary else FDColors.TextTertiary, modifier = Modifier.size(s.iconSmall))
            
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (busqueda.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = FDType.Body.copy(color = FDColors.TextTertiary, fontSize = s.textBody.value.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                var tfModifier = Modifier
                    .fillMaxWidth()
                    .vioraKeyboard(
                        idCampo = remember(placeholder) { "fd_search_${placeholder.hashCode()}" },
                        etiqueta = placeholder.removeSuffix("...").removeSuffix("…").ifBlank { "Buscar" },
                        valorActual = busqueda,
                        modo = ModoTecladoViora.ALFANUMERICO,
                        habilitado = enabled,
                        placeholder = placeholder,
                        alCambiarValor = onBusquedaChange,
                        alListo = onEnterPressed
                    )
                if (focusRequester != null) {
                    tfModifier = tfModifier.focusRequester(focusRequester)
                }
                if (onEnterPressed != null) {
                    tfModifier = tfModifier.onKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown && (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)) {
                            onEnterPressed()
                            true
                        } else {
                            false
                        }
                    }
                }

                BasicTextFieldAutoAjustable(
                    value = busqueda,
                    onValueChange = onBusquedaChange,
                    enabled = enabled,
                    interactionSource = interactionSource,
                    textStyle = FDType.Body.copy(color = if (enabled) FDColors.TextPrimary else FDColors.TextTertiary, fontSize = s.textBody.value.sp),
                    cursorBrush = SolidColor(FDColors.Primary),
                    singleLine = true,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = tfModifier
                )
            }

            if (busqueda.isNotEmpty()) {
                IconButton(onClick = { onBusquedaChange("") }, modifier = Modifier.size(s.iconLarge)) {
                    Icon(Icons.Default.Close, null, modifier = Modifier.size(s.iconSmall), tint = FDColors.TextTertiary)
                }
            }
            
            if (trailingContent != null) {
                VerticalDivider(modifier = Modifier.height(s.gapLarge).padding(horizontal = s.gapTiny))
                trailingContent()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FDTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    leadingIcon: ImageVector? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    alSiguiente: (() -> Unit)? = null,
    alListo: (() -> Unit)? = null,
    cerrarAlListo: Boolean = true,
    mostrarLimpiar: Boolean = false
) {
    val s = recordarMedidaAdaptativa()
    val interactionSource = remember { MutableInteractionSource() }
    val estadoTexto = rememberTextoSincronizado(value, onValueChange)
    val textoVisible = estadoTexto.value.text

    val altoReservaVisibilidad = if (singleLine) {
        s.inputMinH + if (label != null) 28.dp else 12.dp
    } else {
        118.dp
    }

    Column(
        modifier = modifier.visibleSobreTeclado(altoReservaVisibilidad),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (label != null) {
            Text(text = label.uppercase(), style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp), color = FDColors.TextTertiary)
        }
        
        Surface(
            color = FDColors.InputBackground,
            shape = FDShapes.Small,
            modifier = Modifier.fillMaxWidth().then(if (singleLine) Modifier.height(s.inputMinH) else Modifier.heightIn(min = s.inputMinH, max = 96.dp))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().then(if (singleLine) Modifier.height(s.inputMinH) else Modifier.heightIn(min = s.inputMinH, max = 96.dp)).padding(horizontal = 12.dp, vertical = if (singleLine) 0.dp else 10.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                leadingIcon?.let { Icon(it, null, tint = FDColors.Primary, modifier = Modifier.size(s.iconSmall).then(if (!singleLine) Modifier.padding(top = 2.dp) else Modifier)) }
                prefix?.invoke()

                Box(modifier = Modifier.weight(1f), contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                    if (textoVisible.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = FDType.Body.copy(color = FDColors.TextTertiary, fontSize = s.textBody.value.sp)
                        )
                    }
                    BasicTextFieldAutoAjustable(
                        value = estadoTexto.value,
                        onValueChange = { estadoTexto.onValueChange(it) },
                        enabled = enabled,
                        interactionSource = interactionSource,
                        textStyle = FDType.Body.copy(color = if (enabled) FDColors.TextPrimary else FDColors.TextTertiary, fontSize = s.textBody.value.sp),
                        cursorBrush = SolidColor(FDColors.Primary),
                        singleLine = singleLine,
                        minLines = minLines,
                        keyboardOptions = keyboardOptions,
                        keyboardActions = KeyboardActions(
                            onNext = { alSiguiente?.invoke() },
                            onDone = { alListo?.invoke() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                                else Modifier
                            )
                            .vioraKeyboard(
                                idCampo = remember(label, placeholder) { "fd_text_${(label ?: placeholder).hashCode()}" },
                                etiqueta = label ?: placeholder.ifBlank { "Campo" },
                                valorActual = textoVisible,
                                modo = keyboardOptions.keyboardType.aModoTecladoViora(),
                                habilitado = enabled,
                                placeholder = placeholder,
                                longitudMaxima = if (singleLine) 120 else 300,
                                alListo = alListo,
                                alSiguiente = alSiguiente,
                                cerrarAlListo = cerrarAlListo && alSiguiente == null,
                                alCambiarValor = { estadoTexto.onTextoDirecto(it) }
                            )
                    )
                }

                if (mostrarLimpiar && enabled && textoVisible.isNotEmpty() && suffix == null) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(FDColors.TextTertiary.copy(alpha = 0.14f))
                            .clickable { estadoTexto.onTextoDirecto("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpiar ${label ?: ""}",
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                suffix?.invoke()
            }
        }
    }
}

/**
 * Selector de motivo de catálogo (doctrina 2026-09-07): se elige de la lista,
 * no se inventa texto. Una sola pieza para caja y devoluciones.
 */
@Composable
fun FDMotivoDropdown(
    label: String,
    motivos: List<String>,
    seleccionado: String,
    onSeleccionar: (String) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    var expandido by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp),
            color = FDColors.TextTertiary
        )
        Box {
            Surface(
                onClick = { if (enabled) expandido = true },
                enabled = enabled,
                color = if (enabled) FDColors.InputBackground else FDColors.InputBackground.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = seleccionado.ifBlank { "Seleccionar motivo…" },
                        style = FDType.Body.copy(fontSize = 13.sp),
                        color = if (seleccionado.isBlank()) FDColors.TextTertiary
                        else if (enabled) FDColors.TextPrimary else FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expandido,
                onDismissRequest = { expandido = false },
                containerColor = FDColors.Surface
            ) {
                motivos.forEach { motivo ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                motivo,
                                style = FDType.Body.copy(fontSize = 13.sp),
                                color = FDColors.TextPrimary
                            )
                        },
                        trailingIcon = if (motivo == seleccionado) {
                            { Icon(Icons.Default.Check, null, tint = FDColors.Success, modifier = Modifier.size(18.dp)) }
                        } else null,
                        onClick = {
                            expandido = false
                            onSeleccionar(motivo)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Hoja de estado de caja estilo iPadOS.
 *
 * Una sola sheet centrada que explica qué pasó y qué sigue, sin adornos:
 * título, una línea de contexto con la regla de pelo, glifo en pista gris,
 * métricas con separadores de pelo y una acción en cápsula de acento.
 */
@Composable
fun PanelCajaCerrada(
    descripcion: String,
    textoBoton: String = "Ir a abrir turno",
    onAbrirCaja: () -> Unit = {},
    modifier: Modifier = Modifier,
    titulo: String = "Caja cerrada",
    icono: ImageVector = Icons.Outlined.LockClock,
    estadoCaja: EstadoCaja? = null,
    badgeTexto: String? = null,
    simboloMoneda: String = "S/",
    onAccionSecundaria: (() -> Unit)? = null,
    textoAccionSecundaria: String? = null
) {
    val esVencido = titulo.contains("vencid", ignoreCase = true) || estadoCaja?.esTurnoVencido == true
    val esCerrado = titulo.contains("cerrad", ignoreCase = true)
    val esConsultando = titulo.contains("consult", ignoreCase = true) || titulo.contains("sincroniz", ignoreCase = true)

    // Normalización de copys agresivos heredados (R22 / Apple HIG)
    val tituloLimpio = when {
        esVencido && (titulo.equals("TURNO VENCIDO", ignoreCase = true) || titulo.equals("Turno vencido", ignoreCase = true)) ->
            "Turno previo por conciliar"
        esCerrado && (titulo.equals("TURNO CERRADO", ignoreCase = true) || titulo.equals("Turno cerrado", ignoreCase = true) || titulo.equals("Caja cerrada", ignoreCase = true)) ->
            "Caja sin turno activo"
        esConsultando && titulo.equals("CONSULTANDO TURNO", ignoreCase = true) ->
            "Sincronizando turno de caja"
        else -> titulo
    }

    val textoBotonLimpio = when {
        esVencido && (textoBoton.equals("IR AL CIERRE", ignoreCase = true) || textoBoton.equals("Ir al cierre", ignoreCase = true)) ->
            "Resolver cierre de turno"
        esCerrado && (textoBoton.equals("ABRIR TURNO", ignoreCase = true) || textoBoton.equals("Abrir turno", ignoreCase = true) || textoBoton.equals("Ir a abrir turno", ignoreCase = true)) ->
            "Abrir turno de caja"
        esConsultando && textoBoton.equals("REINTENTAR", ignoreCase = true) ->
            "Reintentar conexión"
        else -> textoBoton
    }

    val badgeLabel = badgeTexto ?: when {
        esVencido -> "Control de caja"
        esCerrado -> "Punto de venta"
        esConsultando -> "Estado de caja"
        else -> "Gestión de turno"
    }

    // Color semántico Apple: ámbar para conciliar, azul para abrir sesión.
    val colorAcento = when {
        esVencido -> EstiloApple.ambar
        esConsultando -> EstiloApple.indigo
        else -> EstiloApple.acento
    }

    val iconoFinal = when {
        esVencido && (icono == Icons.Default.Lock || icono == Icons.Outlined.LockClock) -> Icons.Outlined.LockClock
        esCerrado && icono == Icons.Default.Lock -> Icons.Outlined.AccountBalanceWallet
        esConsultando && icono == Icons.Default.Lock -> Icons.Outlined.Schedule
        else -> icono
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(EstiloApple.radioPanel),
            shadowElevation = if (FDColors.isDark) 0.dp else 12.dp,
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Contexto: una sola línea discreta, sin pastilla ni pulso
                Text(
                    text = badgeLabel,
                    fontFamily = InterPremium,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    softWrap = false
                )

                // 2. Glifo en pista gris iOS
                Surface(
                    color = EstiloApple.fondoPista,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconoFinal,
                            contentDescription = null,
                            tint = colorAcento,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // 3. Título y causa en una línea: el resto vive en el widget
                Text(
                    text = tituloLimpio,
                    fontFamily = InterPremium,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    color = EstiloApple.textoTitulo,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = descripcion,
                    fontFamily = InterPremium,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = EstiloApple.textoSecundario,
                    textAlign = TextAlign.Center,
                    maxLines = 3
                )

                // 4. Widget del turno: recorrido visual + datos en losetas
                if (estadoCaja != null && (estadoCaja.aperturaMs > 0L || estadoCaja.abiertoPorNombre.isNotBlank() || estadoCaja.cantidadVentas > 0)) {
                    val responsable = estadoCaja.abiertoPorNombre.ifBlank { estadoCaja.cajaIdentificador }
                    val fechaCorta = estadoCaja.fechaAperturaLegible().ifBlank { "—" }
                    Surface(
                        color = EstiloApple.fondoSubbloque,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                NodoTurnoApple(etiqueta = "Apertura", hecho = estadoCaja.aperturaMs > 0L)
                                LineaTurnoApple(modifier = Modifier.weight(1f))
                                NodoTurnoApple(etiqueta = "Ventas", hecho = estadoCaja.cantidadVentas > 0)
                                LineaTurnoApple(modifier = Modifier.weight(1f))
                                NodoTurnoApple(etiqueta = "Cierre", hecho = false, pendiente = true)
                            }
                            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LosetaTurnoApple(
                                    etiqueta = "Apertura",
                                    valor = fechaCorta,
                                    modifier = Modifier.weight(1f)
                                )
                                LosetaTurnoApple(
                                    etiqueta = "Responsable",
                                    valor = responsable.ifBlank { "—" },
                                    modifier = Modifier.weight(1f)
                                )
                                LosetaTurnoApple(
                                    etiqueta = "Ventas",
                                    valor = "${estadoCaja.cantidadVentas}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 5. Acción principal en cápsula iOS
                Surface(
                    onClick = onAbrirCaja,
                    interactionSource = remember { MutableInteractionSource() },
                    shape = RoundedCornerShape(24.dp),
                    color = colorAcento,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = textoBotonLimpio,
                            fontFamily = InterPremium,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp,
                            color = Color.White
                        )
                    }
                }

                // 6. Acción secundaria sutil (si existe)
                if (onAccionSecundaria != null && !textoAccionSecundaria.isNullOrBlank()) {
                    Text(
                        text = textoAccionSecundaria,
                        fontFamily = InterPremium,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.acento,
                        modifier = Modifier
                            .clickable(onClick = onAccionSecundaria)
                            .padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * Nodo del recorrido visual del turno: verde hecho, ámbar pendiente.
 *
 * @param etiqueta paso del recorrido.
 * @param hecho el paso ya ocurrió.
 * @param pendiente es el paso que falta (solo Cierre).
 */
@Composable
private fun NodoTurnoApple(etiqueta: String, hecho: Boolean, pendiente: Boolean = false) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .background(
                    when {
                        hecho -> EstiloApple.verde
                        pendiente -> EstiloApple.ambar
                        else -> EstiloApple.grisIcono.copy(alpha = 0.4f)
                    },
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (hecho) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(9.dp)
                )
            }
        }
        Text(
            text = etiqueta,
            fontFamily = InterPremium,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = EstiloApple.textoSecundario,
            maxLines = 1
        )
    }
}

/** Línea de pelo entre nodos del recorrido. */
@Composable
private fun LineaTurnoApple(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(horizontal = 6.dp)
            .height(2.dp)
            .background(EstiloApple.separador.copy(alpha = 0.6f), RoundedCornerShape(1.dp))
    )
}

/**
 * Loseta de dato vivo del turno.
 *
 * @param etiqueta dato (Apertura, Responsable, Ventas).
 * @param valor valor real del estado.
 */
@Composable
private fun LosetaTurnoApple(etiqueta: String, valor: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = etiqueta.uppercase(),
            fontFamily = InterPremium,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            color = EstiloApple.textoSecundario,
            maxLines = 1
        )
        Text(
            text = valor,
            fontFamily = InterPremium,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = EstiloApple.textoTitulo,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
