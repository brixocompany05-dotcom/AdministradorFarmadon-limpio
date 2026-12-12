package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * Acción canónica para pegar texto en el campo activo de la ficha.
 * Proporcionada en la raíz del formulario (Crear / Editar Producto) para que
 * cualquier campo o menú contextual pueda despachar texto copiado sin acoplar
 * ViewModels o adaptadores intermedios (SSOT R25).
 */
val LocalAccionPegar = compositionLocalOf<((String) -> Unit)?> { null }

/**
 * Acción canónica para borrar de una sola vez el campo activo de la ficha.
 */
val LocalAccionLimpiar = compositionLocalOf<(() -> Unit)?> { null }

/**
 * Contenedor de entrada táctil estilo Apple System Gray con foco en Apple Blue.
 *
 * Es la única caja de campo de la ficha: la usan Crear Producto y Editar
 * Producto para que ambos formularios se vean y se toquen exactamente igual.
 * No guarda estado propio: recibe el valor ya resuelto y avisa el toque para
 * que el teclado del panel o el catálogo hagan su trabajo.
 * Soporta menú contextual Apple en clic derecho del ratón (Pegar, Copiar, Borrar todo).
 *
 * @param label Etiqueta visible arriba del campo; null la oculta.
 * @param subLabel Texto auxiliar a la derecha de la etiqueta.
 * @param activo true si el campo está recibiendo el teclado.
 * @param error Mensaje de error visible debajo del campo.
 * @param onClick Qué pasa al tocar el campo.
 * @param modifier Modificador externo.
 * @param valorActual Texto visible del campo (para permitir Copiar).
 * @param onPegar Callback específico para pegar en este campo (opcional).
 * @param onLimpiarTodo Callback específico para borrar todo (opcional).
 * @param contenido Contenido que se dibuja dentro de la caja.
 */
@Composable
fun CampoEntradaStudio(
    label: String?,
    subLabel: String?,
    activo: Boolean,
    error: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    valorActual: String = "",
    onPegar: ((String) -> Unit)? = null,
    onLimpiarTodo: (() -> Unit)? = null,
    contenido: @Composable () -> Unit
) {
    var menuContextualAbierto by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val accionPegarEfectiva = onPegar ?: LocalAccionPegar.current
    val accionLimpiarEfectiva = onLimpiarTodo ?: LocalAccionLimpiar.current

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
        val esOscuro = FDColors.isDark
        val fondoCampo = when {
            esOscuro && activo -> Color(0xFF23262F)
            esOscuro && error != null -> Color(0xFF251A1C)
            esOscuro -> Color(0xFF1F2128)
            activo -> Color.White
            error != null -> Color(0xFFFFF5F5)
            else -> Color(0xFFF2F2F7) // Apple System Gray 6
        }
        val bordeCampo: BorderStroke? = when {
            activo -> BorderStroke(1.dp, if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF))
            error != null -> BorderStroke(0.75.dp, FDColors.Error.copy(alpha = 0.45f))
            else -> null
        }
        Surface(
            shape = RoundedCornerShape(13.dp),
            color = fondoCampo,
            border = bordeCampo,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(13.dp))
                .pointerInput(onClick, valorActual, accionPegarEfectiva, accionLimpiarEfectiva) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val esClickDerecho = event.type == PointerEventType.Press && event.buttons.isSecondaryPressed
                            if (esClickDerecho) {
                                event.changes.forEach { it.consume() }
                                onClick()
                                val clip = clipboardManager.getText()?.text?.trim()
                                val puedePegarAhora = accionPegarEfectiva != null && !clip.isNullOrBlank()
                                val puedeCopiarAhora = valorActual.isNotBlank()
                                val puedeLimpiarAhora = accionLimpiarEfectiva != null || valorActual.isNotBlank()
                                if (puedePegarAhora || puedeCopiarAhora || puedeLimpiarAhora) {
                                    menuContextualAbierto = true
                                }
                            }
                        }
                    }
                }
                .clickable { onClick() }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                contenido()

                // Menú contextual Apple al hacer clic derecho con el ratón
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
                    val puedePegar = accionPegarEfectiva != null && !clipText.isNullOrBlank()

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
                                accionPegarEfectiva?.invoke(clipText)
                            }
                        )
                    }

                    if (valorActual.isNotBlank()) {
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
                                clipboardManager.setText(AnnotatedString(valorActual))
                            }
                        )
                    }

                    if (accionLimpiarEfectiva != null || valorActual.isNotBlank()) {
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
                                accionLimpiarEfectiva?.invoke()
                            }
                        )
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
