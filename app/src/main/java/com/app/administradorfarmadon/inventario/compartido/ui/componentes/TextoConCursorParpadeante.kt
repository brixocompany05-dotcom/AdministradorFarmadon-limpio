package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LocalAccionPegar
import kotlinx.coroutines.delay

/**
 * Texto con cursor vertical parpadeante estilo Apple (campos de la ficha).
 *
 * Compartido por Crear Producto y Editar Producto: es la representación
 * única del campo que está recibiendo el teclado físico o el panel táctil.
 *
 * @param texto Valor que se muestra; vacío muestra el marcador de posición.
 * @param placeholder Texto de relleno cuando no hay nada escrito.
 * @param activo true si el campo está tomando el foco del teclado.
 * @param modifier Modificador externo.
 */
@Composable
fun TextoConCursorParpadeante(
    texto: String,
    placeholder: String,
    activo: Boolean,
    modifier: Modifier = Modifier,
    onLimpiarTodo: (() -> Unit)? = null,
    onPegar: ((String) -> Unit)? = null
) {
    val transition = rememberInfiniteTransition(label = "cursorBlink")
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
        label = "cursorAlpha"
    )

    val esOscuro = FDColors.isDark
    val seleccionApple = remember(esOscuro) {
        TextSelectionColors(
            handleColor = if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF),
            backgroundColor = if (esOscuro) Color(0xFF0A84FF).copy(alpha = 0.35f) else Color(0xFF007AFF).copy(alpha = 0.25f)
        )
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (texto.isEmpty()) {
                if (activo) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF))
                            .alpha(alphaCursor)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = placeholder,
                    style = FDType.Body.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = FDColors.TextTertiary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                CompositionLocalProvider(LocalTextSelectionColors provides seleccionApple) {
                    SelectionContainer {
                        Text(
                            text = texto,
                            style = FDType.Body.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = FDColors.TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (activo) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF))
                            .alpha(alphaCursor)
                    )
                }
            }
        }

        val clipboardManager = LocalClipboardManager.current
        val textoPortapapeles = clipboardManager.getText()?.text?.trim()
        val accionPegarEfectiva = onPegar ?: LocalAccionPegar.current

        // Acciones rápidas de mouse / táctil: Pegar (cuando está vacío y activo), Copiar y Borrar
        if (texto.isEmpty() && activo && accionPegarEfectiva != null && !textoPortapapeles.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = EstiloApple.acento.copy(alpha = 0.12f),
                border = BorderStroke(0.5.dp, EstiloApple.acento.copy(alpha = 0.35f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { accionPegarEfectiva(textoPortapapeles) }
                    .padding(start = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "📋",
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Pegar",
                        style = FDType.Caption.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.acento
                        )
                    )
                }
            }
        } else if (texto.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(start = 6.dp)
            ) {
                var copiado by remember { mutableStateOf(false) }

                LaunchedEffect(copiado) {
                    if (copiado) {
                        delay(1500)
                        copiado = false
                    }
                }

                // 1. Botón Copiar a 1 clic
                Surface(
                    shape = CircleShape,
                    color = if (copiado) EstiloApple.verde.copy(alpha = 0.2f)
                    else if (esOscuro) Color(0x35FFFFFF) else Color(0x18000000),
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable {
                            clipboardManager.setText(AnnotatedString(texto))
                            copiado = true
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (copiado) Icons.Default.Check else Icons.Outlined.ContentCopy,
                            contentDescription = "Copiar texto",
                            tint = if (copiado) EstiloApple.verde else if (esOscuro) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                // 2. Botón Pegar a 1 clic (si hay algo en el portapapeles)
                if (accionPegarEfectiva != null && !textoPortapapeles.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = EstiloApple.acento.copy(alpha = 0.12f),
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable { accionPegarEfectiva(textoPortapapeles) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = "📋", fontSize = 10.sp)
                        }
                    }
                }

                // 3. Botón circular Apple de borrado completo a un solo clic (Mouse / Táctil)
                if (onLimpiarTodo != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (esOscuro) Color(0x35FFFFFF) else Color(0x18000000),
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable { onLimpiarTodo() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Borrar de una tajada",
                                tint = if (esOscuro) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
