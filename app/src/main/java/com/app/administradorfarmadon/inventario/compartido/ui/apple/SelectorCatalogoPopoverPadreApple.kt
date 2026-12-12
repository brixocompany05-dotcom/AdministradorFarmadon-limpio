package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import kotlinx.coroutines.delay

/**
 * ðŸ§© COMPONENTE PADRE CANÃ“NICO DE SELECTORES DESPLEGABLES APPLE (SSOT - R25).
 *
 * Popover nativo flotante anclado al campo (estilo iPadOS / macOS).
 *
 * CaracterÃ­sticas:
 * - Se ancla directamente debajo del campo que lo abre.
 * - Soporta bÃºsqueda externa conectada al teclado de pantalla de Farmadon.
 * - Cursor vertical parpadeante en el buscador para confirmaciÃ³n visual instantÃ¡nea.
 * - No secuestra el foco de la ventana (`focusable = false`), permitiendo teclear
 *   en el teclado en pantalla sin cerrar el menÃº.
 * - AcciÃ³n de alta rÃ¡pida (+ Usar nuevo elemento...) en la cabecera cuando no hay coincidencia exacta.
 * - Lista de opciones con scroll vertical dedicado.
 *
 * @param valor Valor actualmente seleccionado.
 * @param placeholder Texto cuando no hay nada seleccionado.
 * @param titulo Nombre descriptivo del catÃ¡logo.
 * @param items Lista de opciones disponibles.
 * @param onSeleccionar Emite el elemento seleccionado.
 * @param modifier Modificador del contenedor.
 * @param label Etiqueta superior del campo (ej. "CategorÃ­a Oficial *").
 * @param subLabel Subetiqueta opcional a la derecha de la etiqueta.
 * @param error Mensaje de error a mostrar.
 * @param permiteCrear true si permite escribir un valor nuevo no presente en la lista.
 * @param textoCrear Texto del botÃ³n de creaciÃ³n (ej. "+ Crear nueva categorÃ­a").
 * @param onCrear Emite el nuevo texto escrito para crearlo o usarlo.
 * @param anchoMenu Ancho del popover desplegable.
 * @param activo true si el campo tiene el foco de ediciÃ³n.
 * @param busquedaExterna Texto de bÃºsqueda controlado externamente (ej. por el teclado de pantalla).
 * @param onBusquedaExternaChange Callback al cambiar la bÃºsqueda externamente.
 * @param onClickCampo AcciÃ³n adicional al pulsar el campo.
 * @param abiertoExterno Estado de apertura gobernado por la pantalla Padre (SSOT - R25).
 * @param onAbrirChange Callback al alternar o solicitar apertura/cierre.
 */
@Composable
fun SelectorCatalogoPopoverPadreApple(
    valor: String,
    placeholder: String,
    titulo: String,
    items: List<String>,
    onSeleccionar: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    subLabel: String? = null,
    error: String? = null,
    permiteCrear: Boolean = false,
    textoCrear: String = "+ Crear nuevo",
    onCrear: ((String) -> Unit)? = null,
    anchoMenu: Dp = 320.dp,
    activo: Boolean = false,
    busquedaExterna: String? = null,
    onBusquedaExternaChange: ((String) -> Unit)? = null,
    onClickCampo: (() -> Unit)? = null,
    abiertoExterno: Boolean? = null,
    onAbrirChange: ((Boolean) -> Unit)? = null,
    mostrarPopoverFlotante: Boolean = true,
    onLimpiar: (() -> Unit)? = null
) {
    var abiertoLocal by remember { mutableStateOf(false) }
    val abierto = abiertoExterno ?: abiertoLocal
    fun cambiarAbierto(nuevo: Boolean) {
        if (!mostrarPopoverFlotante) return
        if (onAbrirChange != null) {
            onAbrirChange(nuevo)
        } else {
            abiertoLocal = nuevo
        }
    }

    var busquedaLocal by remember(abierto) { mutableStateOf("") }
    var menuContextualAbierto by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val busquedaEfectiva = busquedaExterna ?: busquedaLocal

    var buscadorMarcado by remember(abierto) { mutableStateOf(true) }
    val focusRequester = remember { FocusRequester() }

    // Cuando el campo se activa en la pantalla, se despliega automÃ¡ticamente si no estÃ¡ gobernado externamente.
    LaunchedEffect(activo, mostrarPopoverFlotante) {
        if (mostrarPopoverFlotante) {
            if (abiertoExterno == null) {
                abiertoLocal = activo
            }
            if (activo) buscadorMarcado = true
        }
    }

    val itemsFiltrados = remember(items, busquedaEfectiva) {
        if (busquedaEfectiva.isBlank()) items
        else items.filter { it.contains(busquedaEfectiva.trim(), ignoreCase = true) }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (label != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = FDType.Label.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextPrimary,
                        letterSpacing = 0.sp
                    )
                )
                if (subLabel != null) {
                    Text(
                        text = subLabel,
                        style = FDType.Caption.copy(
                            fontSize = 11.sp,
                            color = FDColors.TextTertiary
                        )
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            val esOscuro = FDColors.isDark
            val estaActivo = abierto || activo
            val fondoCampo = when {
                esOscuro && estaActivo -> Color(0xFF23262F)
                esOscuro && error != null -> Color(0xFF251A1C)
                esOscuro -> Color(0xFF1F2128)
                estaActivo -> Color.White
                error != null -> Color(0xFFFFF5F5)
                else -> Color(0xFFF2F2F7) // Apple System Gray 6
            }
            val bordeCampo: BorderStroke? = when {
                estaActivo -> BorderStroke(1.dp, if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF))
                error != null -> BorderStroke(0.75.dp, FDColors.Error.copy(alpha = 0.45f))
                else -> null
            }

            // Campo visual de entrada táctil (Apple Soft Pill)
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = fondoCampo,
                border = bordeCampo,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .pointerInput(onClickCampo, valor, onLimpiar) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val esClickDerecho = event.type == PointerEventType.Press && event.buttons.isSecondaryPressed
                                if (esClickDerecho) {
                                    event.changes.forEach { it.consume() }
                                    onClickCampo?.invoke()
                                    val clip = clipboardManager.getText()?.text?.trim()
                                    val puedePegarAhora = !clip.isNullOrBlank()
                                    val puedeCopiarAhora = valor.isNotBlank()
                                    val puedeLimpiarAhora = onLimpiar != null || valor.isNotBlank()
                                    if (puedePegarAhora || puedeCopiarAhora || puedeLimpiarAhora) {
                                        menuContextualAbierto = true
                                    }
                                }
                            }
                        }
                    }
                    .clickable {
                        onClickCampo?.invoke()
                        if (mostrarPopoverFlotante) {
                            cambiarAbierto(!abierto)
                        }
                    }
            ) {
                val seleccionApple = remember(esOscuro) {
                    TextSelectionColors(
                        handleColor = if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF),
                        backgroundColor = if (esOscuro) Color(0xFF0A84FF).copy(alpha = 0.35f) else Color(0xFF007AFF).copy(alpha = 0.25f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CompositionLocalProvider(LocalTextSelectionColors provides seleccionApple) {
                        SelectionContainer(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = valor.ifBlank { placeholder },
                                style = FDType.Body.copy(
                                    fontSize = 15.sp,
                                    fontWeight = if (valor.isBlank()) FontWeight.Normal else FontWeight.Medium,
                                    color = if (valor.isBlank()) FDColors.TextTertiary else FDColors.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (valor.isNotBlank()) {
                            val clipboardManager = LocalClipboardManager.current
                            var copiado by remember { mutableStateOf(false) }

                            LaunchedEffect(copiado) {
                                if (copiado) {
                                    delay(1500)
                                    copiado = false
                                }
                            }

                            // 1. BotÃ³n Copiar a 1 clic con ratÃ³n / tÃ¡ctil
                            Surface(
                                shape = CircleShape,
                                color = if (copiado) EstiloApple.verde.copy(alpha = 0.2f)
                                else if (esOscuro) Color(0x35FFFFFF) else Color(0x18000000),
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        clipboardManager.setText(AnnotatedString(valor))
                                        copiado = true
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (copiado) Icons.Default.Check else Icons.Outlined.ContentCopy,
                                        contentDescription = "Copiar valor",
                                        tint = if (copiado) EstiloApple.verde else if (esOscuro) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }

                            // 2. BotÃ³n Borrar de una tajada a 1 clic
                            Surface(
                                shape = CircleShape,
                                color = if (esOscuro) Color(0x35FFFFFF) else Color(0x18000000),
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (onLimpiar != null) onLimpiar()
                                        else onSeleccionar("")
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Borrar selecciÃ³n",
                                        tint = if (esOscuro) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // MenÃº contextual Apple al hacer clic derecho con el ratÃ³n
            DropdownMenu(
                expanded = menuContextualAbierto,
                onDismissRequest = { menuContextualAbierto = false },
                shape = RoundedCornerShape(14.dp),
                containerColor = if (esOscuro) Color(0xFF2C2C2E) else Color.White,
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .widthIn(min = 190.dp)
                    .border(
                        0.5.dp,
                        if (esOscuro) Color(0x35FFFFFF) else Color(0x18000000),
                        RoundedCornerShape(14.dp)
                    )
            ) {
                val clipText = clipboardManager.getText()?.text?.trim()
                val puedePegar = !clipText.isNullOrBlank()

                if (puedePegar && clipText != null) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = "Pegar",
                                    style = FDType.Body.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FDColors.TextPrimary
                                    )
                                )
                                Text(
                                    text = clipText.take(24) + if (clipText.length > 24) "…" else "",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.sp,
                                        color = EstiloApple.acento
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        leadingIcon = {
                            Text(
                                text = "📋",
                                fontSize = 14.sp
                            )
                        },
                        onClick = {
                            menuContextualAbierto = false
                            onBusquedaExternaChange?.invoke(clipText)
                        }
                    )
                }

                if (valor.isNotBlank()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Copiar",
                                style = FDType.Body.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FDColors.TextPrimary
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copiar",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        onClick = {
                            menuContextualAbierto = false
                            clipboardManager.setText(AnnotatedString(valor))
                        }
                    )
                }

                if (onLimpiar != null || valor.isNotBlank()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Borrar todo",
                                style = FDType.Body.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FDColors.Error
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Borrar todo",
                                tint = FDColors.Error,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        onClick = {
                            menuContextualAbierto = false
                            if (onLimpiar != null) onLimpiar()
                            else onSeleccionar("")
                        }
                    )
                }
            }

            // Popover flotante anclado (DropdownMenu nativo)
            // Solo se renderiza si mostrarPopoverFlotante es true (en modo Studio Dock el panel derecho muestra las opciones).
            if (mostrarPopoverFlotante) {
                DropdownMenu(
                    expanded = abierto,
                    onDismissRequest = {
                        cambiarAbierto(false)
                    },
                    properties = PopupProperties(
                        focusable = true,
                        dismissOnClickOutside = true
                    ),
                    shape = RoundedCornerShape(14.dp),
                    containerColor = if (esOscuro) Color(0xFF2C2C2E) else Color.White,
                    tonalElevation = 0.dp,
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .width(anchoMenu.coerceAtLeast(280.dp))
                        .heightIn(max = 360.dp)
                        .border(0.5.dp, if (esOscuro) Color(0x33FFFFFF) else Color(0x18000000), RoundedCornerShape(14.dp))
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    // Buscador si hay más de 4 elementos o se permite creación
                    if (items.size > 4 || permiteCrear) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (esOscuro) Color(0xFF3A3A3C) else Color(0xFFF3F4F6),
                            border = BorderStroke(
                                width = if (buscadorMarcado) 1.dp else 0.5.dp,
                                color = if (buscadorMarcado) (if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF))
                                else (if (esOscuro) Color(0x35FFFFFF) else Color(0x20000000))
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clickable {
                                    buscadorMarcado = true
                                    try { focusRequester.requestFocus() } catch (_: Exception) {}
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = if (buscadorMarcado) (if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF)) else (if (esOscuro) Color(0xFF8E8E93) else Color(0xFF8E8E93)),
                                    modifier = Modifier.size(15.dp)
                                )
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (busquedaEfectiva.isEmpty()) {
                                        if (buscadorMarcado) {
                                            CursorPopoverApple(
                                                color = if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = "Buscar ${titulo}…",
                                            style = FDType.Body.copy(
                                                fontSize = 13.5.sp,
                                                color = FDColors.TextTertiary
                                            )
                                        )
                                    } else {
                                        Text(
                                            text = busquedaEfectiva,
                                            style = FDType.Body.copy(
                                                fontSize = 13.5.sp,
                                                color = FDColors.TextPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (buscadorMarcado) {
                                            Spacer(modifier = Modifier.width(2.dp))
                                            CursorPopoverApple(
                                                color = if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF)
                                            )
                                        }
                                    }
                                }
                                if (busquedaEfectiva.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Limpiar bÃºsqueda",
                                        tint = FDColors.TextTertiary,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable {
                                                if (onBusquedaExternaChange != null) {
                                                    onBusquedaExternaChange("")
                                                } else {
                                                    busquedaLocal = ""
                                                }
                                            }
                                    )
                                }
                            }
                        }
                    }

                    // OpciÃ³n de crear / usar nuevo (si aplica)
                    if (permiteCrear && busquedaEfectiva.isNotBlank() && items.none { it.equals(busquedaEfectiva.trim(), ignoreCase = true) }) {
                        val colorAcentoNeutro = if (esOscuro) Color.White else Color(0xFF111827)
                        val accionTitulo = textoCrear.replace("+ ", "").trim()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "$accionTitulo «${busquedaEfectiva.trim()}»",
                                    style = FDType.Body.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorAcentoNeutro
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = colorAcentoNeutro,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            onClick = {
                                val nuevo = busquedaEfectiva.trim()
                                onCrear?.invoke(nuevo) ?: onSeleccionar(nuevo)
                                cambiarAbierto(false)
                            }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = if (esOscuro) Color(0x33FFFFFF) else Color(0xFFE5E7EB),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    // Lista con scroll vertical dedicado
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (itemsFiltrados.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (busquedaEfectiva.isBlank()) "Sin elementos en $titulo" else "No se encontraron coincidencias",
                                    style = FDType.BodySmall.copy(
                                        fontSize = 12.5.sp,
                                        color = FDColors.TextTertiary
                                    )
                                )
                            }
                        } else {
                            val colorSeleccionado = if (esOscuro) Color.White else Color(0xFF111827)
                            itemsFiltrados.forEach { opcion ->
                                val seleccionada = opcion.equals(valor.trim(), ignoreCase = true)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = opcion,
                                            style = FDType.Body.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = if (seleccionada) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (seleccionada) colorSeleccionado else FDColors.TextPrimary
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    trailingIcon = {
                                        if (seleccionada) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = colorSeleccionado,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSeleccionar(opcion)
                                        cambiarAbierto(false)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

        if (error != null) {
            Text(
                text = error,
                style = FDType.Caption.copy(
                    fontSize = 11.sp,
                    color = FDColors.Error
                ),
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@Composable
private fun CursorPopoverApple(color: Color) {
    val transition = rememberInfiniteTransition(label = "popoverCursorBlink")
    val alphaCursor = transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1000
                1f at 0
                1f at 500
                0f at 501
                0f at 999
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "popoverCursorAlpha"
    )
    Box(
        modifier = Modifier
            .width(2.dp)
            .height(16.dp)
            .graphicsLayer { alpha = alphaCursor.value }
            .clip(RoundedCornerShape(1.dp))
            .background(color)
    )
}
