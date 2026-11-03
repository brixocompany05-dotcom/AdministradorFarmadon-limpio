package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Muestra la búsqueda que la persona está escribiendo.
 *
 * En Farmadon hay una sola tecla en toda la app y cada pantalla usa la suya:
 * en Crear Producto es el panel derecho (por eso aquí la búsqueda se muestra
 * tal cual, sin campo editable), y en Editar Producto es el teclado del
 * sistema (por eso esa pantalla sí puede editar la búsqueda aquí). Ningún
 * popover abre un teclado propio encima del formulario.
 *
 * @param busqueda Texto que se está escribiendo.
 * @param onLimpiar Aviso para vaciar la búsqueda.
 * @param onBuscarChange Aviso con el texto nuevo cuando la pantalla puede
 *        escribirlo; null cuando la búsqueda la maneja otro teclado.
 */
@Composable
internal fun EstadoBusquedaPopoverApple(
    busqueda: String,
    onLimpiar: () -> Unit,
    onBuscarChange: ((String) -> Unit)? = null
) {
    var buscadorMarcado by remember { mutableStateOf(true) }
    val focusRequester = remember { FocusRequester() }

    val transition = rememberInfiniteTransition(label = "popoverCursorBlinkPrincipio")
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
        label = "popoverCursorAlphaPrincipio"
    )

    Surface(
        shape = RoundedCornerShape(11.dp),
        color = EstiloApple.fondoPista,
        border = BorderStroke(
            width = if (buscadorMarcado) 1.5.dp else 1.dp,
            color = if (buscadorMarcado) EstiloApple.acento else Color.Transparent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clickable {
                buscadorMarcado = true
                try { focusRequester.requestFocus() } catch (_: Exception) {}
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = if (buscadorMarcado) EstiloApple.acento else EstiloApple.grisIcono,
                modifier = Modifier.size(16.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (busqueda.isBlank()) {
                        if (buscadorMarcado) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(EstiloApple.acento)
                                    .alpha(alphaCursor)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = "Buscar o escribir…",
                            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                            color = FDColors.TextTertiary
                        )
                    } else {
                        Text(
                            text = busqueda,
                            style = EstiloApple.cuerpo.copy(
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
                                    .background(EstiloApple.acento)
                                    .alpha(alphaCursor)
                            )
                        }
                    }
                }
            }
            if (busqueda.isNotBlank()) {
                Surface(
                    onClick = onLimpiar,
                    shape = CircleShape,
                    color = EstiloApple.separador.copy(alpha = 0.62f),
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpiar búsqueda",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}
