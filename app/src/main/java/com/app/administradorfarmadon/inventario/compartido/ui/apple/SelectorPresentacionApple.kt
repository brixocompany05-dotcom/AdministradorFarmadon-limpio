package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques

/**
 * Datos canónicos de empaques comerciales y su unidad de medida sugerida por defecto.
 *
 * La interfaz muestra solo el nombre: los emojis repetidos (por ejemplo una
 * píldora para Blíster y otra para Tab) confundían dos conceptos distintos.
 */
data class OpcionEmpaqueApple(
    val nombre: String,
    val unidadSugerida: String
)

/**
 * Empaques más frecuentes en la farmacia (atajos de 1 toque).
 */
val EMPAQUES_DESTACADOS_APPLE = listOf(
    OpcionEmpaqueApple("Caja", "Tab"),
    OpcionEmpaqueApple("Frasco", "ml"),
    OpcionEmpaqueApple("Blíster", "Tab"),
    OpcionEmpaqueApple("Tubo", "g"),
    OpcionEmpaqueApple("Botella", "ml"),
    OpcionEmpaqueApple("Ampolla", "ml")
)

/**
 * Otros formatos de empaque comercial estándar.
 */
val OTROS_EMPAQUES_APPLE = listOf(
    OpcionEmpaqueApple("Gotero", "Got"),
    OpcionEmpaqueApple("Spray", "ml"),
    OpcionEmpaqueApple("Sobre", "Sob"),
    OpcionEmpaqueApple("Inhalador", "Dosis"),
    OpcionEmpaqueApple("Pote", "g"),
    OpcionEmpaqueApple("Unidad", "Und"),
    OpcionEmpaqueApple("Lata", "ml"),
    OpcionEmpaqueApple("Bolsa", "Und"),
    OpcionEmpaqueApple("Sachet", "g"),
    OpcionEmpaqueApple("Tira", "Tab"),
    OpcionEmpaqueApple("Paquete", "Und")
)

/**
 * Unidades de medida estándar con su descripción clara.
 */
data class OpcionUnidadApple(
    val unidad: String,
    val descripcion: String
)

val UNIDADES_COMUNES_APPLE = listOf(
    OpcionUnidadApple("Tab", "Tableta"),
    OpcionUnidadApple("Cáp", "Cápsula"),
    OpcionUnidadApple("Sob", "Sobre"),
    OpcionUnidadApple("Und", "Unidad"),
    OpcionUnidadApple("ml", "Mililitro"),
    OpcionUnidadApple("L", "Litro"),
    OpcionUnidadApple("g", "Gramo"),
    OpcionUnidadApple("kg", "Kilogramo"),
    OpcionUnidadApple("mg", "Miligramo"),
    OpcionUnidadApple("mcg", "Microgramo"),
    OpcionUnidadApple("Got", "Gotas"),
    OpcionUnidadApple("Dosis", "Dosis"),
    OpcionUnidadApple("Par", "Par"),
    OpcionUnidadApple("UI", "Unidad Int.")
)

/**
 * Obtiene la unidad comercial natural sugerida para un empaque dado.
 */
fun obtenerUnidadSugeridaParaEmpaque(empaque: String): String {
    val encontrado = (EMPAQUES_DESTACADOS_APPLE + OTROS_EMPAQUES_APPLE)
        .firstOrNull { it.nombre.equals(empaque.trim(), ignoreCase = true) }
    return encontrado?.unidadSugerida ?: "Tab"
}

/**
 * Popover Apple flotante con cuadrícula de píldoras limpias para Envase comercial.
 *
 * Filtra las opciones segÃºn [empaquesDisponibles] (R18: no ofrecer lo que el
 * producto o su forma farmacÃ©utica no permiten).
 */
@Composable
fun SelectorEmpaquePopoverApple(
    abierto: Boolean,
    onCerrar: () -> Unit,
    empaqueSeleccionado: String,
    onSeleccionar: (empaque: String, unidadSugerida: String) -> Unit,
    empaquesDisponibles: List<String> = emptyList(),
    unidadesDisponibles: List<String> = emptyList(),
    contextoForma: String = "",
    focusable: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    modifier: Modifier = Modifier
) {
    PopoverApple(
        abierto = abierto,
        onCerrar = onCerrar,
        ancho = 360.dp,
        desplazamientoY = 44.dp,
        dismissOnClickOutside = dismissOnClickOutside,
        focusable = focusable,
        modifier = modifier
    ) {
        val hayFiltro = empaquesDisponibles.isNotEmpty() &&
            empaquesDisponibles.size < CatalogoEmpaques.EMPAQUES_VALIDOS.size
        val contexto = contextoForma.trim()
        val destacadosFiltrados = if (empaquesDisponibles.isEmpty()) {
            EMPAQUES_DESTACADOS_APPLE
        } else {
            EMPAQUES_DESTACADOS_APPLE.filter { opc ->
                empaquesDisponibles.any { it.equals(opc.nombre, ignoreCase = true) }
            }
        }
        val otrosFiltrados = if (empaquesDisponibles.isEmpty()) {
            OTROS_EMPAQUES_APPLE
        } else {
            OTROS_EMPAQUES_APPLE.filter { opc ->
                empaquesDisponibles.any { it.equals(opc.nombre, ignoreCase = true) }
            }
        }

        fun unidadCompatiblePara(opc: OpcionEmpaqueApple): String {
            val compatiblesConEmpaque = CatalogoEmpaques.obtenerUnidadesPorEmpaque(opc.nombre)
            val permitidas = if (unidadesDisponibles.isEmpty()) {
                compatiblesConEmpaque
            } else {
                compatiblesConEmpaque.filter { u ->
                    unidadesDisponibles.any { it.equals(u, ignoreCase = true) }
                }.ifEmpty { compatiblesConEmpaque }
            }
            return if (permitidas.any { it.equals(opc.unidadSugerida, ignoreCase = true) }) {
                opc.unidadSugerida
            } else {
                permitidas.firstOrNull() ?: opc.unidadSugerida
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Cabecera del Popover
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Envase comercial",
                    style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EstiloApple.acento.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = when {
                            contexto.isNotBlank() -> "Para ${contexto.lowercase().replaceFirstChar { it.titlecase() }}"
                            hayFiltro -> "Compatibles"
                            else -> "Smart Picker"
                        },
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.acento
                        ),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.35f))

            if (destacadosFiltrados.isNotEmpty()) {
                Text(
                    text = when {
                        contexto.isNotBlank() -> "ENVASES PARA ${contexto.uppercase()}"
                        hayFiltro -> "ENVASES COMPATIBLES"
                        else -> "MÁS USADOS EN FARMACIA"
                    },
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FDColors.TextSecondary,
                        letterSpacing = 0.4.sp
                    )
                )

                CuadriculaEmpaquesApple(
                    empaques = destacadosFiltrados,
                    seleccionado = empaqueSeleccionado,
                    onSeleccionar = { opc ->
                        onSeleccionar(opc.nombre, unidadCompatiblePara(opc))
                        onCerrar()
                    }
                )
            }

            if (otrosFiltrados.isNotEmpty()) {
                Text(
                    text = "OTROS FORMATOS",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FDColors.TextSecondary,
                        letterSpacing = 0.4.sp
                    ),
                    modifier = Modifier.padding(top = 2.dp)
                )

                CuadriculaEmpaquesApple(
                    empaques = otrosFiltrados,
                    seleccionado = empaqueSeleccionado,
                    onSeleccionar = { opc ->
                        onSeleccionar(opc.nombre, unidadCompatiblePara(opc))
                        onCerrar()
                    }
                )
            }
        }
    }
}

/**
 * Cuadrícula de 3 columnas para empaques con píldoras táctiles limpias, sin
 * emojis repetidos que confundan envase con unidad.
 */
@Composable
private fun CuadriculaEmpaquesApple(
    empaques: List<OpcionEmpaqueApple>,
    seleccionado: String,
    onSeleccionar: (OpcionEmpaqueApple) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        empaques.chunked(3).forEach { fila ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                fila.forEach { opc ->
                    val esSel = opc.nombre.equals(seleccionado.trim(), ignoreCase = true)
                    Surface(
                        onClick = { onSeleccionar(opc) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (esSel) EstiloApple.acento else EstiloApple.fondoPista,
                        border = if (esSel) null else BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = opc.nombre,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = if (esSel) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (esSel) Color.White else FDColors.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                // Si la Ãºltima fila tiene menos de 3, rellenar espacios vacÃ­os
                repeat(3 - fila.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Popover Apple flotante contextual para Unidad de medida.
 *
 * Muestra Ãºnicamente las unidades compatibles con el envase y la forma
 * farmacÃ©utica elegida (R18: no ofrecer opciones que el sistema rechazarÃ¡).
 */
@Composable
fun SelectorUnidadPopoverApple(
    abierto: Boolean,
    onCerrar: () -> Unit,
    unidadSeleccionada: String,
    empaqueActual: String,
    onSeleccionar: (unidad: String) -> Unit,
    unidadesDisponibles: List<String> = emptyList(),
    focusable: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    modifier: Modifier = Modifier
) {
    PopoverApple(
        abierto = abierto,
        onCerrar = onCerrar,
        ancho = 340.dp,
        desplazamientoY = 44.dp,
        dismissOnClickOutside = dismissOnClickOutside,
        focusable = focusable,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Unidad de medida",
                    style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = if (empaqueActual.isNotBlank()) "Para $empaqueActual" else "Compatibles",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.acento
                    )
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.35f))

            val porEmpaque = if (empaqueActual.isBlank()) {
                CatalogoEmpaques.UNIDADES_MEDIDA_VALIDAS
            } else {
                CatalogoEmpaques.obtenerUnidadesPorEmpaque(empaqueActual)
            }
            val permitidas = if (unidadesDisponibles.isEmpty()) {
                porEmpaque
            } else {
                porEmpaque.filter { u ->
                    unidadesDisponibles.any { it.equals(u, ignoreCase = true) }
                }.ifEmpty { unidadesDisponibles }
            }

            if (empaqueActual.isNotBlank()) {
                Text(
                    text = "COMPATIBLES CON ${empaqueActual.uppercase()}",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FDColors.TextSecondary,
                        letterSpacing = 0.4.sp
                    )
                )
            }

            CuadriculaUnidadesApple(
                unidades = UNIDADES_COMUNES_APPLE.filter { opc ->
                    permitidas.any { it.equals(opc.unidad, ignoreCase = true) }
                },
                seleccionada = unidadSeleccionada,
                onSeleccionar = { u ->
                    onSeleccionar(u.unidad)
                    onCerrar()
                }
            )
        }
    }
}

/**
 * Cuadrícula de 4 columnas para unidades de medida con píldoras táctiles limpias.
 */
@Composable
private fun CuadriculaUnidadesApple(
    unidades: List<OpcionUnidadApple>,
    seleccionada: String,
    onSeleccionar: (OpcionUnidadApple) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        unidades.chunked(4).forEach { fila ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                fila.forEach { opc ->
                    val esSel = opc.unidad.equals(seleccionada.trim(), ignoreCase = true)
                    Surface(
                        onClick = { onSeleccionar(opc) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (esSel) EstiloApple.acento else EstiloApple.fondoPista,
                        border = if (esSel) null else BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = opc.unidad,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (esSel) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (esSel) Color.White else FDColors.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(4 - fila.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════════════════════
// 🧩 COMPONENTES PADRE (SSOT - MODELO PADRE-HIJOS R25)
// Un solo padre centralizado para Crear, Editar y Presentaciones de Ventas.
// ════════════════════════════════════════════════════════════════════════════════

/**
 * Componente Padre PÃ­ldora para selecciÃ³n de Envase / Empaque en renglones compactos.
 */
@Composable
fun SelectorEmpaquePildoraApple(
    empaque: String,
    onSeleccionar: (empaque: String, unidadSugerida: String) -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    empaquesDisponibles: List<String> = emptyList(),
    unidadesDisponibles: List<String> = emptyList(),
    abiertoExterno: Boolean? = null,
    onAbrirChange: ((Boolean) -> Unit)? = null,
    activo: Boolean = false,
    onClickExterno: (() -> Unit)? = null
) {
    var abiertoLocal by remember { mutableStateOf(false) }
    var menuContextualAbierto by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val abierto = abiertoExterno ?: abiertoLocal
    fun cambiarAbierto(nuevo: Boolean) {
        if (onAbrirChange != null) onAbrirChange(nuevo)
        else abiertoLocal = nuevo
    }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (empaque.isNotBlank()) EstiloApple.fondoPista else EstiloApple.fondoPista.copy(alpha = 0.7f),
            border = if (activo || abierto) BorderStroke(1.dp, EstiloApple.acento) else null,
            modifier = Modifier
                .pointerInput(empaque, habilitado) {
                    if (!habilitado) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val esClickDerecho = event.type == PointerEventType.Press && event.buttons.isSecondaryPressed
                            if (esClickDerecho) {
                                event.changes.forEach { it.consume() }
                                if (onClickExterno != null) onClickExterno()
                                else cambiarAbierto(!abierto)
                                val clip = clipboardManager.getText()?.text?.trim()
                                val puedePegarAhora = !clip.isNullOrBlank()
                                val puedeCopiarAhora = empaque.isNotBlank()
                                if (puedePegarAhora || puedeCopiarAhora) {
                                    menuContextualAbierto = true
                                }
                            }
                        }
                    }
                }
                .clickable(enabled = habilitado) {
                    if (onClickExterno != null) onClickExterno()
                    else cambiarAbierto(!abierto)
                }
                .heightIn(min = 44.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = empaque.ifBlank { "Envase" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.5.sp,
                            fontWeight = if (empaque.isNotBlank()) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (empaque.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary
                        )
                    )
                }
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = if (abierto || activo) 180f else 0f },
                    tint = if (abierto || activo) EstiloApple.acento else EstiloApple.grisIcono
                )
            }
        }

        DropdownMenu(
            expanded = menuContextualAbierto,
            onDismissRequest = { menuContextualAbierto = false },
            shape = RoundedCornerShape(14.dp),
            containerColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color.White,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .widthIn(min = 190.dp)
                .border(
                    0.5.dp,
                    if (FDColors.isDark) Color(0x35FFFFFF) else Color(0x18000000),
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
                        onSeleccionar(clipText, "")
                    }
                )
            }

            if (empaque.isNotBlank()) {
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
                        clipboardManager.setText(AnnotatedString(empaque))
                    }
                )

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
                            contentDescription = "Borrar envase",
                            tint = FDColors.Error,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = {
                        menuContextualAbierto = false
                        onSeleccionar("", "")
                    }
                )
            }
        }

        if (habilitado && onClickExterno == null) {
            SelectorEmpaquePopoverApple(
                abierto = abierto,
                onCerrar = { cambiarAbierto(false) },
                empaqueSeleccionado = empaque,
                empaquesDisponibles = empaquesDisponibles,
                unidadesDisponibles = unidadesDisponibles,
                focusable = true,
                dismissOnClickOutside = true,
                onSeleccionar = { emp, uni ->
                    onSeleccionar(emp, uni)
                    cambiarAbierto(false)
                }
            )
        }
    }
}

/**
 * Componente Padre PÃ­ldora para selecciÃ³n de Unidad de Medida en renglones compactos.
 */
@Composable
fun SelectorUnidadPildoraApple(
    unidad: String,
    empaqueActual: String,
    onSeleccionar: (unidad: String) -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    unidadesDisponibles: List<String> = emptyList(),
    abiertoExterno: Boolean? = null,
    onAbrirChange: ((Boolean) -> Unit)? = null,
    activo: Boolean = false,
    onClickExterno: (() -> Unit)? = null
) {
    var abiertoLocal by remember { mutableStateOf(false) }
    var menuContextualAbierto by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val abierto = abiertoExterno ?: abiertoLocal
    fun cambiarAbierto(nuevo: Boolean) {
        if (onAbrirChange != null) onAbrirChange(nuevo)
        else abiertoLocal = nuevo
    }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (unidad.isNotBlank()) EstiloApple.fondoPista else EstiloApple.fondoPista.copy(alpha = 0.7f),
            border = if (activo || abierto) BorderStroke(1.dp, EstiloApple.acento) else null,
            modifier = Modifier
                .pointerInput(unidad, habilitado) {
                    if (!habilitado) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val esClickDerecho = event.type == PointerEventType.Press && event.buttons.isSecondaryPressed
                            if (esClickDerecho) {
                                event.changes.forEach { it.consume() }
                                if (onClickExterno != null) onClickExterno()
                                else cambiarAbierto(!abierto)
                                val clip = clipboardManager.getText()?.text?.trim()
                                val puedePegarAhora = !clip.isNullOrBlank()
                                val puedeCopiarAhora = unidad.isNotBlank()
                                if (puedePegarAhora || puedeCopiarAhora) {
                                    menuContextualAbierto = true
                                }
                            }
                        }
                    }
                }
                .clickable(enabled = habilitado) {
                    if (onClickExterno != null) onClickExterno()
                    else cambiarAbierto(!abierto)
                }
                .heightIn(min = 44.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = unidad.ifBlank { "Unidad" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.5.sp,
                            fontWeight = if (unidad.isNotBlank()) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (unidad.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = if (abierto || activo) 180f else 0f },
                    tint = if (abierto || activo) EstiloApple.acento else EstiloApple.grisIcono
                )
            }
        }

        DropdownMenu(
            expanded = menuContextualAbierto,
            onDismissRequest = { menuContextualAbierto = false },
            shape = RoundedCornerShape(14.dp),
            containerColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color.White,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .widthIn(min = 190.dp)
                .border(
                    0.5.dp,
                    if (FDColors.isDark) Color(0x35FFFFFF) else Color(0x18000000),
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
                        onSeleccionar(clipText)
                    }
                )
            }

            if (unidad.isNotBlank()) {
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
                        clipboardManager.setText(AnnotatedString(unidad))
                    }
                )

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
                            contentDescription = "Borrar unidad",
                            tint = FDColors.Error,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = {
                        menuContextualAbierto = false
                        onSeleccionar("")
                    }
                )
            }
        }

        if (habilitado && onClickExterno == null) {
            SelectorUnidadPopoverApple(
                abierto = abierto,
                onCerrar = { cambiarAbierto(false) },
                unidadSeleccionada = unidad,
                empaqueActual = empaqueActual,
                unidadesDisponibles = unidadesDisponibles,
                focusable = true,
                dismissOnClickOutside = true,
                onSeleccionar = { uni ->
                    onSeleccionar(uni)
                    cambiarAbierto(false)
                }
            )
        }
    }
}

/**
 * Componente Padre SSOT para la especificación física en un solo renglón:
 * [ Envase ▼ ] de [ Contenido ] [ Unidad ▼ ]
 *
 * Utilizado de forma idéntica en Crear Producto y Editar Producto (R25).
 */
@Composable
fun FilaPresentacionFisicaApple(
    empaque: String,
    cantidad: String,
    unidad: String,
    onEmpaqueYUnidadChange: (empaque: String, unidadSugerida: String) -> Unit,
    onCantidadChange: (String) -> Unit,
    onUnidadChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    cantidadSoloLectura: Boolean = false,
    cantidadActiva: Boolean = false,
    onActivarCantidad: () -> Unit = {},
    empaquesDisponibles: List<String> = emptyList(),
    unidadesDisponibles: List<String> = emptyList(),
    empaqueAbiertoExterno: Boolean? = null,
    onEmpaqueAbrirChange: ((Boolean) -> Unit)? = null,
    unidadAbiertaExterno: Boolean? = null,
    onUnidadAbrirChange: ((Boolean) -> Unit)? = null,
    onActivarEmpaque: (() -> Unit)? = null,
    onActivarUnidad: (() -> Unit)? = null,
    empaqueActivo: Boolean = false,
    unidadActiva: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        // 1. Selector Padre de Empaque
        SelectorEmpaquePildoraApple(
            empaque = empaque,
            onSeleccionar = onEmpaqueYUnidadChange,
            habilitado = habilitado,
            empaquesDisponibles = empaquesDisponibles,
            unidadesDisponibles = unidadesDisponibles,
            abiertoExterno = empaqueAbiertoExterno,
            onAbrirChange = onEmpaqueAbrirChange,
            activo = empaqueActivo,
            onClickExterno = onActivarEmpaque
        )

        Text(
            text = "de",
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp, color = FDColors.TextSecondary)
        )

        // 2. Campo numÃ©rico de contenido
        if (cantidadSoloLectura) {
            var menuCantidadAbierto by remember { mutableStateOf(false) }
            val clipboardManager = LocalClipboardManager.current
            val esOscuro = FDColors.isDark
            val fondo = when {
                esOscuro && cantidadActiva -> Color(0xFF2C2C2E)
                esOscuro -> Color(0xFF1C1C1E)
                cantidadActiva -> Color.White
                else -> EstiloApple.fondoPista
            }
            val borde = when {
                esOscuro && cantidadActiva -> Color(0xFF0A84FF)
                esOscuro -> Color(0x25FFFFFF)
                cantidadActiva -> Color(0xFF007AFF)
                else -> Color(0x12000000)
            }

            // En Crear Producto la cantidad se escribe con el teclado del panel
            // táctil: muestra el valor en vivo y el cursor parpadeante Apple al estar activo.
            Box(
                modifier = Modifier
                    .widthIn(min = 76.dp)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(fondo)
                    .then(
                        if (cantidadActiva) {
                            Modifier.border(
                                width = 1.dp,
                                color = borde,
                                shape = RoundedCornerShape(12.dp)
                            )
                        } else Modifier
                    )
                    .pointerInput(cantidad) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val esClickDerecho = event.type == PointerEventType.Press && event.buttons.isSecondaryPressed
                                if (esClickDerecho) {
                                    event.changes.forEach { it.consume() }
                                    onActivarCantidad()
                                    val clip = clipboardManager.getText()?.text?.trim()
                                    val puedePegarAhora = !clip.isNullOrBlank()
                                    val puedeCopiarAhora = cantidad.isNotBlank() && cantidad != "0"
                                    if (puedePegarAhora || puedeCopiarAhora) {
                                        menuCantidadAbierto = true
                                    }
                                }
                            }
                        }
                    }
                    .clickable { onActivarCantidad() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    val texto = cantidad.ifBlank { if (cantidadActiva) "" else "0" }

                    if (texto.isEmpty() && cantidadActiva) {
                        CursorPresentacionApple(
                            color = if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "0",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = FDColors.TextTertiary
                            )
                        )
                    } else {
                        SelectionContainer {
                            Text(
                                text = texto,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = if (cantidad.isBlank()) FDColors.TextTertiary else FDColors.TextPrimary
                                )
                            )
                        }
                        if (cantidadActiva) {
                            Spacer(modifier = Modifier.width(2.dp))
                            CursorPresentacionApple(
                                color = if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF)
                            )
                        }
                        if (cantidad.isNotBlank() && cantidad != "0") {
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = CircleShape,
                                color = if (esOscuro) Color(0x35FFFFFF) else Color(0x18000000),
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .clickable { onCantidadChange("") }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Borrar cantidad",
                                        tint = EstiloApple.rojo,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                DropdownMenu(
                    expanded = menuCantidadAbierto,
                    onDismissRequest = { menuCantidadAbierto = false },
                    modifier = Modifier.background(FDColors.SurfaceElevated)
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
                                            fontWeight = FontWeight.Medium,
                                            color = FDColors.TextPrimary
                                        )
                                    )
                                    Text(
                                        text = clipText.take(25) + if (clipText.length > 25) "…" else "",
                                        style = FDType.Caption.copy(
                                            fontSize = 11.sp,
                                            color = FDColors.TextTertiary
                                        )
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
                                menuCantidadAbierto = false
                                onCantidadChange(CatalogoEmpaques.normalizarCantidad(clipText, unidad))
                            }
                        )
                    }

                    if (cantidad.isNotBlank() && cantidad != "0") {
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
                                menuCantidadAbierto = false
                                clipboardManager.setText(AnnotatedString(cantidad))
                            }
                        )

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
                                    contentDescription = "Borrar cantidad",
                                    tint = FDColors.Error,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            onClick = {
                                menuCantidadAbierto = false
                                onCantidadChange("")
                            }
                        )
                    }
                }
            }
        } else {
            val esEntero = CatalogoEmpaques.esUnidadDeConteoEntero(unidad)
            var menuCantidadAbiertoFisico by remember { mutableStateOf(false) }
            val clipboardManagerFisico = LocalClipboardManager.current
            Box(
                modifier = Modifier
                    .pointerInput(cantidad) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val esClickDerecho = event.type == PointerEventType.Press && event.buttons.isSecondaryPressed
                                if (esClickDerecho) {
                                    event.changes.forEach { it.consume() }
                                    val clip = clipboardManagerFisico.getText()?.text?.trim()
                                    val puedePegarAhora = !clip.isNullOrBlank()
                                    val puedeCopiarAhora = cantidad.isNotBlank() && cantidad != "0"
                                    if (puedePegarAhora || puedeCopiarAhora) {
                                        menuCantidadAbiertoFisico = true
                                    }
                                }
                            }
                        }
                    }
            ) {
                BasicTextFieldAutoAjustable(
                    value = cantidad,
                    onValueChange = { nuevo ->
                        onCantidadChange(CatalogoEmpaques.normalizarCantidad(nuevo, unidad))
                    },
                    enabled = habilitado,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (esEntero) KeyboardType.Number else KeyboardType.Decimal,
                        autoCorrectEnabled = false
                    ),
                    textStyle = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = FDColors.TextPrimary
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    decorationBox = { campo ->
                        Box(contentAlignment = Alignment.Center) {
                            if (cantidad.isBlank()) {
                                Text(
                                    text = "0",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        color = FDColors.TextTertiary
                                    )
                                )
                            }
                            campo()
                        }
                    },
                    modifier = Modifier
                        .width(68.dp)
                        .heightIn(min = 34.dp)
                        .visibleSobreTeclado(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(EstiloApple.fondoPista)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .vioraKeyboard(
                            idCampo = "cant_pres_apple_${unidad}",
                            etiqueta = "Cantidad ($unidad)",
                            valorActual = cantidad,
                            modo = if (esEntero) ModoTecladoViora.NUMERICO_ENTERO else ModoTecladoViora.NUMERICO_DECIMAL,
                            habilitado = habilitado,
                            longitudMaxima = 8,
                            alCambiarValor = { nuevo ->
                                onCantidadChange(CatalogoEmpaques.normalizarCantidad(nuevo, unidad))
                            }
                        )
                )

                DropdownMenu(
                    expanded = menuCantidadAbiertoFisico,
                    onDismissRequest = { menuCantidadAbiertoFisico = false },
                    modifier = Modifier.background(FDColors.SurfaceElevated)
                ) {
                    val clipText = clipboardManagerFisico.getText()?.text?.trim()
                    val puedePegar = !clipText.isNullOrBlank()

                    if (puedePegar && clipText != null) {
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = "Pegar",
                                        style = FDType.Body.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = FDColors.TextPrimary
                                        )
                                    )
                                    Text(
                                        text = clipText.take(25) + if (clipText.length > 25) "…" else "",
                                        style = FDType.Caption.copy(
                                            fontSize = 11.sp,
                                            color = FDColors.TextTertiary
                                        )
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
                                menuCantidadAbiertoFisico = false
                                onCantidadChange(CatalogoEmpaques.normalizarCantidad(clipText, unidad))
                            }
                        )
                    }

                    if (cantidad.isNotBlank() && cantidad != "0") {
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
                                menuCantidadAbiertoFisico = false
                                clipboardManagerFisico.setText(AnnotatedString(cantidad))
                            }
                        )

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
                                    contentDescription = "Borrar cantidad",
                                    tint = FDColors.Error,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            onClick = {
                                menuCantidadAbiertoFisico = false
                                onCantidadChange("")
                            }
                        )
                    }
                }
            }
        }

        // 3. Selector Padre de Unidad
        SelectorUnidadPildoraApple(
            unidad = unidad,
            empaqueActual = empaque,
            onSeleccionar = onUnidadChange,
            habilitado = habilitado,
            unidadesDisponibles = unidadesDisponibles,
            abiertoExterno = unidadAbiertaExterno,
            onAbrirChange = onUnidadAbrirChange,
            activo = unidadActiva,
            onClickExterno = onActivarUnidad
        )
    }
}

/**
 * Componente Padre Formulario para selecciÃ³n de Envase / Empaque en tarjetas (e.g. Precios y Fraccionamiento).
 */
@Composable
fun SelectorEmpaqueCampoApple(
    etiqueta: String,
    empaqueSeleccionado: String,
    onEmpaqueSeleccionado: (empaque: String, unidadSugerida: String) -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    empaquesDisponibles: List<String> = emptyList(),
    unidadesDisponibles: List<String> = emptyList(),
    contextoForma: String = ""
) {
    var abierto by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(EstiloApple.radioCampo))
                .background(EstiloApple.fondoCampo)
                .clickable(enabled = habilitado) { abierto = !abierto }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = empaqueSeleccionado.ifBlank { "Seleccionar envase" },
                        style = EstiloApple.cuerpo.copy(
                            color = if (habilitado && empaqueSeleccionado.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                            fontWeight = if (empaqueSeleccionado.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (habilitado) {
                SelectorEmpaquePopoverApple(
                    abierto = abierto,
                    onCerrar = { abierto = false },
                    empaqueSeleccionado = empaqueSeleccionado,
                    empaquesDisponibles = empaquesDisponibles,
                    unidadesDisponibles = unidadesDisponibles,
                    contextoForma = contextoForma,
                    onSeleccionar = { emp, uni ->
                        onEmpaqueSeleccionado(emp, uni)
                        abierto = false
                    }
                )
            }
        }
    }
}

/**
 * Componente Padre Formulario para selecciÃ³n de Unidad de Medida en tarjetas (e.g. Precios y Fraccionamiento).
 */
@Composable
fun SelectorUnidadCampoApple(
    etiqueta: String,
    unidadSeleccionada: String,
    empaqueActual: String,
    onUnidadSeleccionada: (unidad: String) -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    unidadesDisponibles: List<String> = emptyList()
) {
    var abierto by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(EstiloApple.radioCampo))
                .background(EstiloApple.fondoCampo)
                .clickable(enabled = habilitado) { abierto = !abierto }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = unidadSeleccionada.ifBlank { "Seleccionar unidad" },
                        style = EstiloApple.cuerpo.copy(
                            color = if (habilitado && unidadSeleccionada.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                            fontWeight = if (unidadSeleccionada.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (habilitado) {
                SelectorUnidadPopoverApple(
                    abierto = abierto,
                    onCerrar = { abierto = false },
                    unidadSeleccionada = unidadSeleccionada,
                    empaqueActual = empaqueActual,
                    unidadesDisponibles = unidadesDisponibles,
                    onSeleccionar = { uni ->
                        onUnidadSeleccionada(uni)
                        abierto = false
                    }
                )
            }
        }
    }
}

@Composable
private fun CursorPresentacionApple(color: Color) {
    val transition = rememberInfiniteTransition(label = "contenidoCursorBlink")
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
        label = "contenidoCursorAlpha"
    )
    Box(
        modifier = Modifier
            .width(2.dp)
            .height(18.dp)
            .graphicsLayer { alpha = alphaCursor.value }
            .clip(RoundedCornerShape(1.dp))
            .background(color)
    )
}
