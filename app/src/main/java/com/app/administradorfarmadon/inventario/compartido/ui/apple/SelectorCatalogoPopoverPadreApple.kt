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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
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

/**
 * 🧩 COMPONENTE PADRE CANÓNICO DE SELECTORES DESPLEGABLES APPLE (SSOT - R25).
 *
 * Popover nativo flotante anclado al campo (estilo iPadOS / macOS).
 *
 * Características:
 * - Se ancla directamente debajo del campo que lo abre.
 * - Soporta búsqueda externa conectada al teclado de pantalla de Farmadon.
 * - Cursor vertical parpadeante en el buscador para confirmación visual instantánea.
 * - No secuestra el foco de la ventana (`focusable = false`), permitiendo teclear
 *   en el teclado en pantalla sin cerrar el menú.
 * - Acción de alta rápida (+ Usar nuevo elemento...) en la cabecera cuando no hay coincidencia exacta.
 * - Lista de opciones con scroll vertical dedicado.
 *
 * @param valor Valor actualmente seleccionado.
 * @param placeholder Texto cuando no hay nada seleccionado.
 * @param titulo Nombre descriptivo del catálogo.
 * @param items Lista de opciones disponibles.
 * @param onSeleccionar Emite el elemento seleccionado.
 * @param modifier Modificador del contenedor.
 * @param label Etiqueta superior del campo (ej. "Categoría Oficial *").
 * @param subLabel Subetiqueta opcional a la derecha de la etiqueta.
 * @param error Mensaje de error a mostrar.
 * @param permiteCrear true si permite escribir un valor nuevo no presente en la lista.
 * @param textoCrear Texto del botón de creación (ej. "+ Crear nueva categoría").
 * @param onCrear Emite el nuevo texto escrito para crearlo o usarlo.
 * @param anchoMenu Ancho del popover desplegable.
 * @param activo true si el campo tiene el foco de edición.
 * @param busquedaExterna Texto de búsqueda controlado externamente (ej. por el teclado de pantalla).
 * @param onBusquedaExternaChange Callback al cambiar la búsqueda externamente.
 * @param onClickCampo Acción adicional al pulsar el campo.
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
    onAbrirChange: ((Boolean) -> Unit)? = null
) {
    var abiertoLocal by remember { mutableStateOf(false) }
    val abierto = abiertoExterno ?: abiertoLocal
    fun cambiarAbierto(nuevo: Boolean) {
        if (onAbrirChange != null) {
            onAbrirChange(nuevo)
        } else {
            abiertoLocal = nuevo
        }
    }

    var busquedaLocal by remember(abierto) { mutableStateOf("") }
    val busquedaEfectiva = busquedaExterna ?: busquedaLocal

    var buscadorMarcado by remember(abierto) { mutableStateOf(true) }
    val focusRequester = remember { FocusRequester() }

    // Cuando el campo se activa en la pantalla, se despliega automáticamente si no está gobernado externamente.
    LaunchedEffect(activo) {
        if (abiertoExterno == null) {
            abiertoLocal = activo
        }
        if (activo) buscadorMarcado = true
    }

    // Animación de parpadeo del cursor estilo Apple (500ms visible / 500ms oculto)
    val transition = rememberInfiniteTransition(label = "popoverCursorBlink")
    val alphaCursor by transition.animateFloat(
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
                        fontSize = 12.sp,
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
            val fondoCampo = when {
                esOscuro && (abierto || activo) -> Color(0xFF2C2C2E)
                esOscuro -> Color(0xFF1C1C1E)
                abierto || activo -> Color.White
                else -> Color(0xFFF2F2F7) // Apple System Gray 6
            }
            val bordeCampo = when {
                error != null -> FDColors.Error
                esOscuro && (abierto || activo) -> Color(0xFF0A84FF)
                esOscuro -> Color(0x25FFFFFF)
                abierto || activo -> Color(0xFF007AFF) // Apple Blue focus
                else -> Color(0x12000000)
            }

            // Campo visual de entrada táctil (Studio Field)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = fondoCampo,
                border = BorderStroke(
                    width = if (abierto || activo) 1.5.dp else 0.5.dp,
                    color = bordeCampo
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        onClickCampo?.invoke()
                        cambiarAbierto(!abierto)
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = valor.ifBlank { placeholder },
                        style = FDType.Body.copy(
                            fontSize = 14.sp,
                            fontWeight = if (valor.isBlank()) FontWeight.Normal else FontWeight.Medium,
                            color = if (valor.isBlank()) FDColors.TextTertiary else FDColors.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Popover flotante anclado (DropdownMenu iPadOS nativo)
            // Se desactiva dismissOnClickOutside para que los toques en cualquier otro campo
            // traspasen de inmediato (single-touch focus), activando el nuevo campo y cerrando
            // este selector en un solo toque (Cero doble toque / R22).
            DropdownMenu(
                expanded = abierto,
                onDismissRequest = {
                    cambiarAbierto(false)
                },
                properties = PopupProperties(
                    focusable = false,
                    dismissOnClickOutside = false
                ),
                shape = RoundedCornerShape(14.dp),
                containerColor = if (esOscuro) Color(0xFF2C2C2E) else Color.White,
                tonalElevation = 0.dp,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .width(anchoMenu)
                    .heightIn(max = 340.dp)
                    .border(0.5.dp, if (esOscuro) Color(0x33FFFFFF) else Color(0x18000000), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    // Buscador si hay más de 4 elementos o se permite creación
                    if (items.size > 4 || permiteCrear) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (esOscuro) Color(0xFF3A3A3C) else Color(0xFFF3F4F6),
                            border = BorderStroke(
                                width = if (buscadorMarcado) 1.5.dp else 1.dp,
                                color = if (buscadorMarcado) (if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF))
                                else (if (esOscuro) Color(0x35FFFFFF) else Color(0x20000000))
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clickable {
                                    buscadorMarcado = true
                                    try { focusRequester.requestFocus() } catch (_: Exception) {}
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(16.dp)
                                                    .clip(RoundedCornerShape(1.dp))
                                                    .background(if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF))
                                                    .alpha(alphaCursor)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = "Buscar $titulo…",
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
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(16.dp)
                                                    .clip(RoundedCornerShape(1.dp))
                                                    .background(if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF))
                                                    .alpha(alphaCursor)
                                            )
                                        }
                                    }
                                }
                                if (busquedaEfectiva.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Limpiar búsqueda",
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

                    // Opción de crear / usar nuevo (si aplica)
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
