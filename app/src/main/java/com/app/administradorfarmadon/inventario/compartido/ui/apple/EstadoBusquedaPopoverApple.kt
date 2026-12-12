package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Muestra la búsqueda que la persona está escribiendo.
 *
 * Tiene dos modos, decididos por quién escribe:
 * - [onBuscarChange] null: la búsqueda la escribe otra parte (panel derecho de
 *   la ficha con teclado propio). Aquí solo se muestra tal cual, con el cursor
 *   animado; nada es editable.
 * - [onBuscarChange] no null: la búsqueda la escribe la persona aquí mismo.
 *   Se dibuja un campo de texto REAL que toma el foco al abrir el popover:
 *   el teclado físico escribe directo en él (sin depender del enrutador de la
 *   pantalla) y el teclado táctil también.
 *
 * @param busqueda Texto que se está escribiendo.
 * @param onLimpiar Aviso para vaciar la búsqueda.
 * @param onBuscarChange Aviso con el texto nuevo cuando esta pantalla puede
 *        escribirlo; null cuando la búsqueda la maneja otro teclado.
 */
@Composable
internal fun EstadoBusquedaPopoverApple(
    busqueda: String,
    onLimpiar: () -> Unit,
    onBuscarChange: ((String) -> Unit)? = null,
    placeholder: String = "Buscar o escribir…",
    idCampo: String = "popover_busqueda"
) {
    var buscadorMarcado by remember { mutableStateOf(onBuscarChange != null) }
    val focusRequester = remember { FocusRequester() }
    val tecladoViora = LocalVioraKeyboardController.current
    val mostrarTecladoViora by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val usaTecladoIpadReal = mostrarTecladoViora && tecladoViora != null
    val cambiarRef by rememberUpdatedState(onBuscarChange)

    // Con el teclado táctil iPadOS activado, el popover es no enfocable para no
    // interceptar toques sobre las teclas inferiores: abrimos la sesión aquí mismo.
    // Con teclado físico o sistema, solicitamos el foco directo dentro del popup enfocable.
    LaunchedEffect(idCampo, onBuscarChange != null, usaTecladoIpadReal) {
        if (onBuscarChange == null) return@LaunchedEffect
        if (usaTecladoIpadReal) {
            tecladoViora.abrirCampo(
                idCampo = idCampo,
                etiqueta = placeholder,
                valorActual = busqueda,
                modo = ModoTecladoViora.ALFANUMERICO,
                placeholder = placeholder,
                alCambiarValor = { nuevo -> cambiarRef?.invoke(nuevo) },
                cursorInicial = busqueda.length
            )
        } else {
            try { focusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    // Si este buscador abrió el teclado táctil iPadOS dentro de un popover,
    // cerrarlo al desmontar evita que el teclado quede huérfano en otra pantalla.
    DisposableEffect(idCampo, tecladoViora) {
        onDispose {
            if (tecladoViora?.sesionActiva?.idCampo == idCampo) {
                tecladoViora.cerrar()
            }
        }
    }

    val abrirBuscador: () -> Unit = {
        buscadorMarcado = true
        if (usaTecladoIpadReal && onBuscarChange != null) {
            tecladoViora.abrirCampo(
                idCampo = idCampo,
                etiqueta = placeholder,
                valorActual = busqueda,
                modo = ModoTecladoViora.ALFANUMERICO,
                placeholder = placeholder,
                alCambiarValor = { nuevo -> cambiarRef?.invoke(nuevo) },
                cursorInicial = busqueda.length
            )
        } else {
            try { focusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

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
            .clickable { abrirBuscador() }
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
                if (onBuscarChange != null && !usaTecladoIpadReal) {
                    // Con teclado físico: BasicTextField recibe el foco y las teclas directamente.
                    BasicTextFieldAutoAjustable(
                        value = busqueda,
                        onValueChange = onBuscarChange,
                        singleLine = true,
                        textStyle = EstiloApple.cuerpo.copy(
                            fontSize = 13.5.sp,
                            color = FDColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        cursorBrush = SolidColor(EstiloApple.acento),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        decorationBox = { innerTextField ->
                            if (busqueda.isBlank()) {
                                Text(
                                    text = placeholder,
                                    style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                                    color = FDColors.TextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    )
                } else {
                    val mostrarCursor = if (onBuscarChange != null) {
                        usaTecladoIpadReal
                    } else {
                        buscadorMarcado
                    }
                    val scrollTexto = rememberScrollState()
                    LaunchedEffect(busqueda) {
                        scrollTexto.scrollTo(scrollTexto.maxValue)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .visibleSobreTeclado(44.dp)
                            .then(
                                if (onBuscarChange != null) {
                                    Modifier.vioraKeyboard(
                                        idCampo = idCampo,
                                        etiqueta = placeholder,
                                        valorActual = busqueda,
                                        modo = ModoTecladoViora.ALFANUMERICO,
                                        placeholder = placeholder,
                                        alCambiarValor = onBuscarChange
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .horizontalScroll(scrollTexto),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (busqueda.isEmpty()) {
                            if (mostrarCursor) {
                                CursorBuscadorApple()
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            Text(
                                text = placeholder,
                                style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                                color = FDColors.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = busqueda,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.5.sp,
                                    color = FDColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1
                            )
                            if (mostrarCursor) {
                                Spacer(modifier = Modifier.width(1.5.dp))
                                CursorBuscadorApple()
                            }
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

@Composable
private fun CursorBuscadorApple() {
    val transition = rememberInfiniteTransition(label = "popoverCursorBlinkPrincipio")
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
        label = "popoverCursorAlphaPrincipio"
    )
    Box(
        modifier = Modifier
            .width(1.75.dp)
            .height(16.dp)
            .graphicsLayer { alpha = alphaCursor.value }
            .clip(RoundedCornerShape(1.dp))
            .background(EstiloApple.acento)
    )
}
