package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import kotlinx.coroutines.delay

/**
 * Selector Apple para la condición comercial de un medicamento (Comercial vs Genérico).
 *
 * Muestra el estado actual y despliega un menú con las opciones "COMERCIAL" y "GENERICO".
 * Inicia en "Selecciona" si aún no se ha elegido para evitar pre-selecciones falsas (R18/R22).
 *
 * @param condicionComercial Valor seleccionado.
 * @param error Mensaje de error si aplica.
 * @param onSeleccionar Callback al elegir una opción.
 * @param modifier Modificador visual.
 * @param mostrarDescripcion true para vista expandida con texto explicativo; false para vista compacta.
 * @param abiertoExterno Estado de apertura gobernado por la pantalla Padre (SSOT - R25).
 * @param onAbrirChange Callback al cambiar o solicitar apertura/cierre.
 * @param scrollState Desplazamiento de la ficha para posicionar el panel debajo del campo.
 */
@Composable
fun SelectorCondicionComercialApple(
    condicionComercial: String,
    error: String?,
    onSeleccionar: (String) -> Unit,
    modifier: Modifier = Modifier,
    mostrarDescripcion: Boolean = true,
    abiertoExterno: Boolean? = null,
    onAbrirChange: ((Boolean) -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState()
) {
    var abiertoLocal by remember { mutableStateOf(false) }
    val abierto = abiertoExterno ?: abiertoLocal
    fun cambiarAbierto(nuevo: Boolean) {
        if (onAbrirChange != null) onAbrirChange(nuevo)
        else abiertoLocal = nuevo
    }

    val seleccionActual = CatalogoFarmaceutico.normalizarCondicionComercial(condicionComercial)

    if (!mostrarDescripcion) {
        val densidad = LocalDensity.current
        var posicionYVentana by remember { mutableFloatStateOf(0f) }
        val opciones = listOf(
            "Comercial — Producto de marca o laboratorio propietario",
            "Genérico — Denominación Común Internacional (DCI)"
        )
        val seleccionadaVisible = when (seleccionActual) {
            "COMERCIAL" -> opciones[0]
            "GENERICO" -> opciones[1]
            else -> null
        }

        LaunchedEffect(abierto) {
            if (!abierto) return@LaunchedEffect
            delay(32)
            val destino = with(densidad) { POSICION_VERTICAL_SELECTOR.toPx() }
            val desplazamiento = (posicionYVentana - destino).coerceAtLeast(0f)
            if (desplazamiento > 1f) scrollState.animateScrollBy(desplazamiento)
        }

        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val anchoMenu = maxWidth.coerceAtLeast(320.dp)
            val desplazamientoYPx = with(densidad) { 6.dp.roundToPx() }
            val margenPx = with(densidad) { 8.dp.roundToPx() }
            val posicionPopup = remember(desplazamientoYPx, margenPx) {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: IntRect,
                        windowSize: IntSize,
                        layoutDirection: LayoutDirection,
                        popupContentSize: IntSize
                    ): IntOffset {
                        val maxX = (windowSize.width - popupContentSize.width - margenPx)
                            .coerceAtLeast(margenPx)
                        return IntOffset(
                            x = anchorBounds.left.coerceIn(margenPx, maxX),
                            y = anchorBounds.bottom + desplazamientoYPx
                        )
                    }
                }
            }

            Surface(
                onClick = { cambiarAbierto(!abierto) },
                shape = RoundedCornerShape(10.dp),
                color = EstiloApple.fondoPista,
                border = BorderStroke(
                    width = 0.5.dp,
                    color = if (error != null) FDColors.Error else FDColors.Border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .onGloballyPositioned { posicionYVentana = it.positionInWindow().y }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when (seleccionActual) {
                            "COMERCIAL" -> "Producto de Marca (Comercial)"
                            "GENERICO" -> "Genérico (Denominación Común DCI)"
                            else -> "Seleccionar régimen comercial..."
                        },
                        style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = if (seleccionActual.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (seleccionActual.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (abierto) {
                Popup(
                    popupPositionProvider = posicionPopup,
                    onDismissRequest = { cambiarAbierto(false) },
                    properties = PopupProperties(
                        focusable = false,
                        dismissOnBackPress = true,
                        dismissOnClickOutside = true
                    )
                ) {
                    PanelOpcionesSelectorApple(
                        opciones = opciones,
                        seleccionada = seleccionadaVisible,
                        onSeleccionar = { opcion ->
                            onSeleccionar(if (opcion.startsWith("Comercial")) "COMERCIAL" else "GENERICO")
                            cambiarAbierto(false)
                        },
                        modifier = Modifier.width(anchoMenu)
                    )
                }
            }
        }
        return
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Condición comercial",
                style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            Text(
                text = when (seleccionActual) {
                    "COMERCIAL" -> "Producto de marca registrada o laboratorio propietario."
                    "GENERICO" -> "Producto por denominación común internacional (DCI)."
                    else -> "Elige si es de marca (Comercial) o Denominación Común (Genérico)."
                },
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
            )
            if (error != null) {
                Text(
                    text = error,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp, color = FDColors.Error),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        Box {
            Surface(
                onClick = { cambiarAbierto(!abierto) },
                shape = RoundedCornerShape(10.dp),
                color = EstiloApple.fondoPista,
                border = BorderStroke(
                    width = 0.5.dp,
                    color = if (error != null) FDColors.Error else FDColors.Border
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when (seleccionActual) {
                            "COMERCIAL" -> "Comercial"
                            "GENERICO" -> "Genérico"
                            else -> "Selecciona"
                        },
                        style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        color = if (seleccionActual.isNotBlank()) FDColors.TextPrimary else FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = abierto,
                onDismissRequest = { cambiarAbierto(false) },
                shape = RoundedCornerShape(14.dp),
                containerColor = EstiloApple.fondoTarjeta,
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .width(280.dp)
                    .border(0.5.dp, FDColors.Border, RoundedCornerShape(14.dp))
            ) {
                listOf(
                    "COMERCIAL" to ("Comercial" to "Producto de marca o laboratorio propietario"),
                    "GENERICO" to ("Genérico" to "Denominación Común Internacional (DCI)")
                ).forEach { (clave, info) ->
                    val (etiqueta, desc) = info
                    val seleccionada = clave == seleccionActual
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = etiqueta,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (seleccionada) EstiloApple.acento else FDColors.TextPrimary
                                )
                                Text(
                                    text = desc,
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                                )
                            }
                        },
                        trailingIcon = {
                            if (seleccionada) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        onClick = {
                            onSeleccionar(clave)
                            cambiarAbierto(false)
                        }
                    )
                }
            }
        }
    }
}
