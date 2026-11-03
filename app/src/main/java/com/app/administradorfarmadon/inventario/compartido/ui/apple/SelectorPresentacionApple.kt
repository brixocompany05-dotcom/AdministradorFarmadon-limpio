package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.core.*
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques

/**
 * Datos canónicos de empaques comerciales con icono y su unidad de medida sugerida por defecto.
 */
data class OpcionEmpaqueApple(
    val nombre: String,
    val icono: String,
    val unidadSugerida: String,
    val iconoUnidad: String
)

/**
 * Empaques más frecuentes en la farmacia (atajos de 1 toque).
 */
val EMPAQUES_DESTACADOS_APPLE = listOf(
    OpcionEmpaqueApple("Caja", "📦", "Tab", "💊"),
    OpcionEmpaqueApple("Frasco", "🧴", "ml", "🧪"),
    OpcionEmpaqueApple("Blíster", "💊", "Tab", "💊"),
    OpcionEmpaqueApple("Tubo", "🧪", "g", "⚖️"),
    OpcionEmpaqueApple("Botella", "🍾", "ml", "🧪"),
    OpcionEmpaqueApple("Ampolla", "💉", "ml", "🧪")
)

/**
 * Otros formatos de empaque comercial estándar.
 */
val OTROS_EMPAQUES_APPLE = listOf(
    OpcionEmpaqueApple("Gotero", "💧", "Got", "💧"),
    OpcionEmpaqueApple("Spray", "💨", "ml", "🧪"),
    OpcionEmpaqueApple("Sobre", "✉️", "Sob", "✉️"),
    OpcionEmpaqueApple("Inhalador", "🫁", "Dosis", "💨"),
    OpcionEmpaqueApple("Pote", "🥣", "g", "⚖️"),
    OpcionEmpaqueApple("Unidad", "📦", "Und", "📦"),
    OpcionEmpaqueApple("Lata", "🥫", "ml", "🧪"),
    OpcionEmpaqueApple("Bolsa", "🛍️", "Und", "📦"),
    OpcionEmpaqueApple("Sachet", "📄", "g", "⚖️"),
    OpcionEmpaqueApple("Tira", "🎟️", "Tab", "💊"),
    OpcionEmpaqueApple("Paquete", "📦", "Und", "📦")
)

/**
 * Unidades de medida estándar con icono y descripción clara.
 */
data class OpcionUnidadApple(
    val unidad: String,
    val icono: String,
    val descripcion: String
)

val UNIDADES_COMUNES_APPLE = listOf(
    OpcionUnidadApple("Tab", "💊", "Tableta"),
    OpcionUnidadApple("Cáp", "💊", "Cápsula"),
    OpcionUnidadApple("Sob", "✉️", "Sobre"),
    OpcionUnidadApple("Und", "📦", "Unidad"),
    OpcionUnidadApple("ml", "🧪", "Mililitro"),
    OpcionUnidadApple("L", "🍾", "Litro"),
    OpcionUnidadApple("g", "⚖️", "Gramo"),
    OpcionUnidadApple("kg", "⚖️", "Kilogramo"),
    OpcionUnidadApple("mg", "⚖️", "Miligramo"),
    OpcionUnidadApple("mcg", "⚖️", "Microgramo"),
    OpcionUnidadApple("Got", "💧", "Gotas"),
    OpcionUnidadApple("Dosis", "💨", "Dosis"),
    OpcionUnidadApple("Par", "🧤", "Par"),
    OpcionUnidadApple("UI", "💉", "Unidad Int.")
)

fun obtenerIconoEmpaque(empaque: String): String = when (empaque.trim().lowercase()) {
    "caja" -> "📦"
    "frasco" -> "🧴"
    "blíster", "blister" -> "💊"
    "tubo" -> "🧪"
    "botella" -> "🍾"
    "ampolla" -> "💉"
    "gotero" -> "💧"
    "spray" -> "💨"
    "sobre" -> "✉️"
    "inhalador" -> "🫁"
    "pote" -> "🥣"
    "unidad" -> "📦"
    "lata" -> "🥫"
    "bolsa" -> "🛍️"
    "sachet" -> "📄"
    "tira" -> "🎟️"
    "paquete" -> "📦"
    else -> "📦"
}

fun obtenerIconoUnidad(unidad: String): String = when (unidad.trim().lowercase()) {
    "tab" -> "💊"
    "cáp", "cap" -> "💊"
    "sob" -> "✉️"
    "und" -> "📦"
    "ml" -> "🧪"
    "l" -> "🍾"
    "g" -> "⚖️"
    "kg" -> "⚖️"
    "mg" -> "⚖️"
    "mcg" -> "⚖️"
    "got" -> "💧"
    "dosis" -> "💨"
    "par" -> "🧤"
    "ui" -> "💉"
    else -> "🏷️"
}

/**
 * Obtiene la unidad comercial natural sugerida para un empaque dado.
 */
fun obtenerUnidadSugeridaParaEmpaque(empaque: String): String {
    val encontrado = (EMPAQUES_DESTACADOS_APPLE + OTROS_EMPAQUES_APPLE)
        .firstOrNull { it.nombre.equals(empaque.trim(), ignoreCase = true) }
    return encontrado?.unidadSugerida ?: "Tab"
}

/**
 * Popover Apple flotante con cuadrícula de píldoras e iconos para Envase comercial.
 *
 * Filtra las opciones según [empaquesDisponibles] (R18: no ofrecer lo que el
 * producto o su forma farmacéutica no permiten).
 */
@Composable
fun SelectorEmpaquePopoverApple(
    abierto: Boolean,
    onCerrar: () -> Unit,
    empaqueSeleccionado: String,
    onSeleccionar: (empaque: String, unidadSugerida: String) -> Unit,
    empaquesDisponibles: List<String> = emptyList(),
    unidadesDisponibles: List<String> = emptyList(),
    modifier: Modifier = Modifier
) {
    PopoverApple(
        abierto = abierto,
        onCerrar = onCerrar,
        ancho = 360.dp,
        desplazamientoY = 44.dp,
        modifier = modifier
    ) {
        val hayFiltro = empaquesDisponibles.isNotEmpty() &&
            empaquesDisponibles.size < CatalogoEmpaques.EMPAQUES_VALIDOS.size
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
                        text = if (hayFiltro) "Compatibles" else "Smart Picker",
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
                    text = if (hayFiltro) "ENVASES COMPATIBLES" else "MÁS USADOS EN FARMACIA",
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
 * Cuadrícula de 3 columnas para empaques con píldoras táctiles con iconos.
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
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = opc.icono,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.width(5.dp))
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
                // Si la última fila tiene menos de 3, rellenar espacios vacíos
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
 * Muestra únicamente las unidades compatibles con el envase y la forma
 * farmacéutica elegida (R18: no ofrecer opciones que el sistema rechazará).
 */
@Composable
fun SelectorUnidadPopoverApple(
    abierto: Boolean,
    onCerrar: () -> Unit,
    unidadSeleccionada: String,
    empaqueActual: String,
    onSeleccionar: (unidad: String) -> Unit,
    unidadesDisponibles: List<String> = emptyList(),
    modifier: Modifier = Modifier
) {
    PopoverApple(
        abierto = abierto,
        onCerrar = onCerrar,
        ancho = 340.dp,
        desplazamientoY = 44.dp,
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
 * Cuadrícula de 4 columnas para unidades de medida con píldoras táctiles con iconos.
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
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = opc.icono,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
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

// ══════════════════════════════════════════════════════════════════════════════
// 🧩 COMPONENTES PADRE (SSOT - MODELO PADRE-HIJOS R25)
// Un solo padre centralizado para Crear, Editar y Presentaciones de Ventas.
// ══════════════════════════════════════════════════════════════════════════════

/**
 * Componente Padre Píldora para selección de Envase / Empaque en renglones compactos.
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
    onAbrirChange: ((Boolean) -> Unit)? = null
) {
    var abiertoLocal by remember { mutableStateOf(false) }
    val abierto = abiertoExterno ?: abiertoLocal
    fun cambiarAbierto(nuevo: Boolean) {
        if (onAbrirChange != null) onAbrirChange(nuevo)
        else abiertoLocal = nuevo
    }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (empaque.isNotBlank()) EstiloApple.fondoPista else EstiloApple.fondoPista.copy(alpha = 0.6f),
            modifier = Modifier
                .clickable(enabled = habilitado) { cambiarAbierto(!abierto) }
                .heightIn(min = 34.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (empaque.isNotBlank()) {
                    Text(
                        text = obtenerIconoEmpaque(empaque),
                        fontSize = 13.5.sp
                    )
                }
                Text(
                    text = empaque.ifBlank { "Envase" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = if (empaque.isNotBlank()) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (empaque.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary
                    )
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = EstiloApple.grisIcono
                )
            }
        }

        if (habilitado) {
            SelectorEmpaquePopoverApple(
                abierto = abierto,
                onCerrar = { cambiarAbierto(false) },
                empaqueSeleccionado = empaque,
                empaquesDisponibles = empaquesDisponibles,
                unidadesDisponibles = unidadesDisponibles,
                onSeleccionar = { emp, uni ->
                    onSeleccionar(emp, uni)
                    cambiarAbierto(false)
                }
            )
        }
    }
}

/**
 * Componente Padre Píldora para selección de Unidad de Medida en renglones compactos.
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
    onAbrirChange: ((Boolean) -> Unit)? = null
) {
    var abiertoLocal by remember { mutableStateOf(false) }
    val abierto = abiertoExterno ?: abiertoLocal
    fun cambiarAbierto(nuevo: Boolean) {
        if (onAbrirChange != null) onAbrirChange(nuevo)
        else abiertoLocal = nuevo
    }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (unidad.isNotBlank()) EstiloApple.fondoPista else EstiloApple.fondoPista.copy(alpha = 0.6f),
            modifier = Modifier
                .clickable(enabled = habilitado) { cambiarAbierto(!abierto) }
                .heightIn(min = 34.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (unidad.isNotBlank()) {
                    Text(
                        text = obtenerIconoUnidad(unidad),
                        fontSize = 13.5.sp
                    )
                }
                Text(
                    text = unidad.ifBlank { "Unidad" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = if (unidad.isNotBlank()) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (unidad.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = EstiloApple.grisIcono
                )
            }
        }

        if (habilitado) {
            SelectorUnidadPopoverApple(
                abierto = abierto,
                onCerrar = { cambiarAbierto(false) },
                unidadSeleccionada = unidad,
                empaqueActual = empaqueActual,
                unidadesDisponibles = unidadesDisponibles,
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
 * [ 📦 Envase ▼ ] de [ Contenido ] [ 💊 Unidad ▼ ]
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
    onUnidadAbrirChange: ((Boolean) -> Unit)? = null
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
            onAbrirChange = onEmpaqueAbrirChange
        )

        Text(
            text = "de",
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp, color = FDColors.TextSecondary)
        )

        // 2. Campo numérico de contenido
        if (cantidadSoloLectura) {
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

            val transition = rememberInfiniteTransition(label = "contenidoCursorBlink")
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
                label = "contenidoCursorAlpha"
            )

            // En Crear Producto la cantidad se escribe con el teclado del panel
            // táctil: muestra el valor en vivo y el cursor parpadeante Apple al estar activo.
            Box(
                modifier = Modifier
                    .widthIn(min = 68.dp)
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(fondo)
                    .border(
                        width = if (cantidadActiva) 1.5.dp else 0.5.dp,
                        color = borde,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { onActivarCantidad() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    val texto = cantidad.ifBlank { if (cantidadActiva) "" else "0" }

                    if (texto.isEmpty() && cantidadActiva) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF))
                                .alpha(alphaCursor)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "0",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = FDColors.TextTertiary
                            )
                        )
                    } else {
                        Text(
                            text = texto,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = if (cantidad.isBlank()) FDColors.TextTertiary else FDColors.TextPrimary
                            )
                        )
                        if (cantidadActiva) {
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
            }
        } else {
            val esEntero = CatalogoEmpaques.esUnidadDeConteoEntero(unidad)
            BasicTextField(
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
                modifier = Modifier
                    .width(68.dp)
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(EstiloApple.fondoPista)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }

        // 3. Selector Padre de Unidad
        SelectorUnidadPildoraApple(
            unidad = unidad,
            empaqueActual = empaque,
            onSeleccionar = onUnidadChange,
            habilitado = habilitado,
            unidadesDisponibles = unidadesDisponibles,
            abiertoExterno = unidadAbiertaExterno,
            onAbrirChange = onUnidadAbrirChange
        )
    }
}

/**
 * Componente Padre Formulario para selección de Envase / Empaque en tarjetas (e.g. Precios y Fraccionamiento).
 */
@Composable
fun SelectorEmpaqueCampoApple(
    etiqueta: String,
    empaqueSeleccionado: String,
    onEmpaqueSeleccionado: (empaque: String, unidadSugerida: String) -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    empaquesDisponibles: List<String> = emptyList(),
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
                .clickable(enabled = habilitado) { abierto = true }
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
                    if (empaqueSeleccionado.isNotBlank()) {
                        Text(
                            text = obtenerIconoEmpaque(empaqueSeleccionado),
                            fontSize = 14.sp
                        )
                    }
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
 * Componente Padre Formulario para selección de Unidad de Medida en tarjetas (e.g. Precios y Fraccionamiento).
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
                .clickable(enabled = habilitado) { abierto = true }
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
                    if (unidadSeleccionada.isNotBlank()) {
                        Text(
                            text = obtenerIconoUnidad(unidadSeleccionada),
                            fontSize = 14.sp
                        )
                    }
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
