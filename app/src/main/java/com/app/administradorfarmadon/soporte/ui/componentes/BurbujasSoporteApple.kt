package com.app.administradorfarmadon.soporte.ui.componentes

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.withFrameNanos
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.ArrowUp
import compose.icons.feathericons.Camera
import compose.icons.feathericons.Check
import compose.icons.feathericons.Clock
import compose.icons.feathericons.Copy
import compose.icons.feathericons.CornerUpLeft
import compose.icons.feathericons.MessageCircle
import compose.icons.feathericons.Monitor
import compose.icons.feathericons.Smile
import compose.icons.feathericons.WifiOff
import compose.icons.feathericons.X
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.soporte.logica.SonidosSoporte
import com.app.administradorfarmadon.soporte.modelo.CitaRespuestaSoporte
import com.app.administradorfarmadon.soporte.modelo.SoporteImagenCodec
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Desplaza una lista de chat hasta el final real tras mediciones pendientes de altura o imágenes.
 */
internal suspend fun LazyListState.desplazarAlFondoReal(ultimoIndiceFallback: Int) {
    var intentos = 0
    do {
        val ultimo = (layoutInfo.totalItemsCount - 1)
            .coerceAtLeast(ultimoIndiceFallback)
            .coerceAtLeast(0)
        scrollToItem(index = ultimo, scrollOffset = 100_000)
        withFrameNanos { }
        intentos++
    } while (canScrollForward && intentos < 6)
}

/**
 * Azules de la burbuja propia: degradado vertical suave, como el azul de iOS.
 * Da profundidad al mensaje sin parecer un aviso.
 */
private val degradadoAzul: List<Color>
    get() = if (FDColors.isDark) {
        listOf(Color(0xFF0A84FF), Color(0xFF0059C8))
    } else {
        listOf(Color(0xFF4C9AFF), Color(0xFF0A84FF))
    }

/**
 * Gris de la burbuja de soporte: apenas un tono por encima del blanco en
 * claro, y un gris elevado en oscuro, para que nunca se pierda.
 */
private val grisBurbuja: Color
    get() = if (FDColors.isDark) Color(0xFF262629) else Color.White

/**
 * Aparición expresiva M3E + Apple: solo anima cuando el elemento realmente es nuevo (`animar == true`).
 * Al reciclar ítems durante un scroll rápido, se mantiene quieto (`1f`) sin parpadeos ni brincos.
 */
@Composable
fun AparicionSuave(
    animar: Boolean = true,
    contenido: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(!animar) }
    LaunchedEffect(animar) {
        if (animar && !visible) visible = true
    }

    val alfa by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "aparicionAlfa"
    )
    val desplazamiento by animateDpAsState(
        targetValue = if (visible) 0.dp else 10.dp,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "aparicionDesplazamiento"
    )

    Box(
        modifier = if (!animar && visible) {
            Modifier
        } else {
            Modifier.graphicsLayer {
                this.alpha = alfa
                translationY = desplazamiento.toPx()
            }
        }
    ) {
        contenido()
    }
}

/** Convierte el estado crudo de lectura/envío en una etiqueta humana única para todo Soporte. */
fun textoEstadoEnvioSoporte(estadoLectura: String): String = when (estadoLectura.uppercase()) {
    "EN_COLA", "SIN_RED" -> "En cola"
    "ENVIANDO" -> "Enviando…"
    "LEIDO", "VISTO" -> "Visto"
    "ERROR" -> ""
    "ENTREGADO", "ENVIADO" -> "Enviado"
    else -> "Enviado"
}

/**
 * Envuelve cualquier burbuja con gesto de deslizar para responder, menú rápido de copia/cita
 * y resaltado al saltar desde una cita previa.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContenedorBurbujaInteractivaApple(
    esPropia: Boolean,
    puedeResponder: Boolean,
    textoCopiable: String,
    resaltada: Boolean,
    onResponder: () -> Unit,
    onCopiar: (String) -> Unit,
    contenido: @Composable (Modifier) -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val maxDeslizarPx = remember(density) { with(density) { 54.dp.toPx() } }
    val umbralDisparoPx = remember(density) { with(density) { 36.dp.toPx() } }
    val desplazamientoPx = remember { Animatable(0f) }
    var disparoEnGesto by remember { mutableStateOf(false) }
    var menuAbierto by remember { mutableStateOf(false) }

    val progreso = (kotlin.math.abs(desplazamientoPx.value) / umbralDisparoPx).coerceIn(0f, 1f)
    val fondoResalte by animateColorAsState(
        targetValue = if (resaltada) EstiloApple.acento.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = tween(220),
        label = "resalteCitaApple"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(fondoResalte)
    ) {
        if (progreso > 0.04f) {
            Box(
                modifier = Modifier
                    .align(if (esPropia) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 8.dp)
                    .size(30.dp)
                    .alpha(progreso)
                    .graphicsLayer { scaleX = 0.72f + 0.28f * progreso; scaleY = 0.72f + 0.28f * progreso }
                    .clip(CircleShape)
                    .background(EstiloApple.acento.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.CornerUpLeft,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        val interaccionMod = Modifier
            .offset { IntOffset(desplazamientoPx.value.roundToInt(), 0) }
            .pointerInput(puedeResponder) {
                if (!puedeResponder) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { disparoEnGesto = false },
                    onDragEnd = {
                        if (disparoEnGesto) onResponder()
                        scope.launch {
                            desplazamientoPx.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium))
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            desplazamientoPx.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium))
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        val nuevo = if (esPropia) {
                            (desplazamientoPx.value + dragAmount).coerceIn(-maxDeslizarPx, 0f)
                        } else {
                            (desplazamientoPx.value + dragAmount).coerceIn(0f, maxDeslizarPx)
                        }
                        if (kotlin.math.abs(nuevo) > 2f) change.consume()
                        if (!disparoEnGesto && kotlin.math.abs(nuevo) >= umbralDisparoPx) {
                            disparoEnGesto = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        scope.launch { desplazamientoPx.snapTo(nuevo) }
                    }
                )
            }
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuAbierto = true
                }
            )

        Box(modifier = Modifier.fillMaxWidth()) {
            contenido(interaccionMod)
            DropdownMenu(
                expanded = menuAbierto,
                onDismissRequest = { menuAbierto = false },
                modifier = Modifier.background(EstiloApple.fondoTarjeta)
            ) {
                if (puedeResponder) {
                    DropdownMenuItem(
                        text = { Text("Responder", fontSize = 13.sp, color = FDColors.TextPrimary) },
                        leadingIcon = {
                            Icon(FeatherIcons.CornerUpLeft, contentDescription = null, tint = EstiloApple.acento, modifier = Modifier.size(16.dp))
                        },
                        onClick = {
                            menuAbierto = false
                            onResponder()
                        }
                    )
                }
                if (textoCopiable.isNotBlank()) {
                    DropdownMenuItem(
                        text = { Text("Copiar mensaje", fontSize = 13.sp, color = FDColors.TextPrimary) },
                        leadingIcon = {
                            Icon(FeatherIcons.Copy, contentDescription = null, tint = FDColors.TextSecondary, modifier = Modifier.size(16.dp))
                        },
                        onClick = {
                            menuAbierto = false
                            onCopiar(textoCopiable)
                        }
                    )
                }
            }
        }
    }
}

/** Cita compacta dentro de la burbuja: clicable para saltar al mensaje original. */
@Composable
fun BloqueCitaEnBurbujaApple(
    autor: String,
    texto: String,
    sobreAzul: Boolean,
    onClick: () -> Unit
) {
    val fondo = if (sobreAzul) Color.White.copy(alpha = 0.16f) else EstiloApple.fondoPista
    val barra = if (sobreAzul) Color(0xFFDBEAFE) else EstiloApple.acento
    val autorColor = if (sobreAzul) Color(0xFFE0F2FE) else EstiloApple.acento
    val textoColor = if (sobreAzul) Color.White.copy(alpha = 0.88f) else FDColors.TextSecondary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(fondo)
            .clickable { onClick() }
            .height(IntrinsicSize.Min)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(barra)
        )
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = autor.ifBlank { "Mensaje" },
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = autorColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = texto,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = textoColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Banda compacta sobre la barra de escritura mostrando el mensaje citado. */
@Composable
fun BarraRespondiendoAComposerApple(
    cita: CitaRespuestaSoporte,
    onCancelar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoLienzoInterior)
            .padding(start = 20.dp, end = 20.dp, top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(EstiloApple.fondoTarjeta)
            .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(12.dp))
            .height(IntrinsicSize.Min)
            .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .fillMaxHeight()
                .background(EstiloApple.acento)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = "Respondiendo a ${cita.autorNombre}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = EstiloApple.acento,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = cita.texto,
                fontSize = 12.sp,
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { onCancelar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.X,
                contentDescription = "Cancelar cita",
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Burbuja del mensaje de la farmacia: azul de iOS con degradado, sombra suave
 * y la esquina de abajo más cerrada, como en Mensajes.
 *
 * @param mensaje Texto escrito por la persona.
 * @param hora Hora del envío.
 * @param estadoLectura Estado real del envío (Enviando / Enviado / Leído).
 * @param tieneError true si el mensaje no llegó al servidor.
 * @param onReintentar Aviso al reintentar el envío.
 */
@Composable
fun BurbujaMensajePropio(
    mensaje: String,
    hora: String,
    estadoLectura: String,
    tieneError: Boolean,
    onReintentar: () -> Unit,
    archivoUrl: String = "",
    citaAutor: String = "",
    citaTexto: String = "",
    onClickCita: () -> Unit = {},
    modifierBurbuja: Modifier = Modifier
) {
    val forma = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 20.dp,
        bottomEnd = 7.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        val fondoPropio = if (FDColors.isDark) Color(0xFF1E324A) else Color(0xFFEBF3FE)
        val textoPropio = if (FDColors.isDark) Color(0xFFF4F4F5) else Color(0xFF111827)
        val metaPropio = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6B7280)

        Box(
            modifier = modifierBurbuja
                .widthIn(max = 560.dp)
                .clip(forma)
                .background(fondoPropio)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (citaTexto.isNotBlank()) {
                    BloqueCitaEnBurbujaApple(
                        autor = citaAutor,
                        texto = citaTexto,
                        sobreAzul = false,
                        onClick = onClickCita
                    )
                }
                if (archivoUrl.isNotBlank()) {
                    ImagenAdjuntaSoporte(
                        archivoUrl = archivoUrl,
                        descripcion = if (mensaje.isNotBlank()) mensaje else "Imagen adjunta"
                    )
                }
                if (mensaje.isNotBlank()) {
                    Text(
                        text = mensaje,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp,
                            color = textoPropio
                        )
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.End),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hora.isNotBlank()) {
                        Text(
                            text = hora,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 11.sp,
                                color = metaPropio
                            )
                        )
                    }
                    if (estadoLectura.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        val upper = estadoLectura.uppercase()
                        when {
                            upper.contains("COLA") || upper.contains("ENVIANDO") -> {
                                Icon(
                                    imageVector = FeatherIcons.Clock,
                                    contentDescription = null,
                                    tint = metaPropio,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            upper.contains("VISTO") || upper.contains("LEIDO") || upper.contains("LEÍDO") -> {
                                Icon(
                                    imageVector = FeatherIcons.Check,
                                    contentDescription = "Visto",
                                    tint = textoPropio.copy(alpha = 0.78f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            upper.contains("ENVIADO") || upper.contains("ENTREGADO") -> {
                                Icon(
                                    imageVector = FeatherIcons.Check,
                                    contentDescription = "Enviado",
                                    tint = metaPropio,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                        }
                        Text(
                            text = estadoLectura,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 11.sp,
                                fontWeight = if (upper.contains("VISTO") || upper.contains("LEID")) FontWeight.SemiBold else FontWeight.Medium,
                                color = metaPropio
                            )
                        )
                    }
                }
            }
        }

        // El mensaje que no llegó se puede reintentar sin perder lo escrito.
        if (tieneError) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(EstiloApple.rojo.copy(alpha = 0.10f))
                    .toqueApple { onReintentar() }
                    .padding(horizontal = 13.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "No se pudo enviar · Reintentar",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.rojo
                    )
                )
            }
        }
    }
}

/**
 * Burbuja de la respuesta de soporte: gris suave con sombra, el avatar de la
 * central al lado y el nombre de quien responde encima.
 *
 * @param autor Quién respondió (nombre real del agente o la central).
 * @param respuesta Texto de la respuesta.
 * @param hora Hora de la respuesta.
 */
@Composable
fun BurbujaRespuestaSoporte(
    autor: String,
    respuesta: String,
    hora: String,
    archivoUrl: String = "",
    citaAutor: String = "",
    citaTexto: String = "",
    onClickCita: () -> Unit = {},
    accionRuta: String = "",
    accionEtiqueta: String = "",
    onEjecutarAtajo: (String) -> Unit = {},
    mostrarAutor: Boolean = true,
    modifierBurbuja: Modifier = Modifier
) {
    val forma = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 7.dp,
        bottomEnd = 20.dp
    )

    Row(
        modifier = modifierBurbuja.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .clip(forma)
                .background(grisBurbuja)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (mostrarAutor) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = autor,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.textoTitulo
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hora.isNotBlank()) {
                            Text(
                                text = hora,
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 11.sp,
                                    color = FDColors.TextTertiary
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
                if (citaTexto.isNotBlank()) {
                    BloqueCitaEnBurbujaApple(
                        autor = citaAutor,
                        texto = citaTexto,
                        sobreAzul = false,
                        onClick = onClickCita
                    )
                }
                if (archivoUrl.isNotBlank()) {
                    ImagenAdjuntaSoporte(
                        archivoUrl = archivoUrl,
                        descripcion = "Imagen adjunta"
                    )
                }
                Text(
                    text = respuesta,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 20.sp,
                        color = FDColors.TextPrimary
                    )
                )
                if (!mostrarAutor && hora.isNotBlank()) {
                    Text(
                        text = hora,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 11.sp,
                            color = FDColors.TextTertiary
                        ),
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
                if (accionRuta.isNotBlank() && accionEtiqueta.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(EstiloApple.acento)
                            .toqueApple { onEjecutarAtajo(accionRuta) }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = accionEtiqueta,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = FeatherIcons.ArrowRight,
                            contentDescription = accionEtiqueta,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Evento del sistema (estado del caso, avisos de la central): centrado y
 * sobrio, claramente distinto de una conversación.
 *
 * @param texto Texto del evento.
 * @param hora Hora del evento.
 */
@Composable
fun EventoSistemaChat(texto: String, hora: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LineaFina(modifier = Modifier.weight(1f))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = texto,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (hora.isNotBlank()) {
                Text(
                    text = hora,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                    color = FDColors.TextTertiary
                )
            }
        }
        LineaFina(modifier = Modifier.weight(1f))
    }
}

/**
 * Barra de escritura del chat: campo gris tipo iOS y botón redondo azul.
 *
 * El teclado nunca tapa el campo: la barra sube con el teclado y el campo
 * pide ser visible cuando recibe el foco. El botón de envío se hunde al
 * tocarse y se enciende en azul cuando ya hay algo que mandar.
 *
 * @param textoInput Lo que la persona está escribiendo.
 * @param cargando true mientras el envío está en curso.
 * @param onTextoInputChange Aviso con el texto nuevo.
 * @param onEnviar Aviso al enviar.
 */
@Composable
fun BarraEntradaChat(
    textoInput: String,
    cargando: Boolean,
    onTextoInputChange: (String) -> Unit,
    onEnviar: () -> Unit,
    aplicarImePadding: Boolean = true,
    onTomarCaptura: (() -> Unit)? = null,
    capturando: Boolean = false,
    onAbrirCamara: (() -> Unit)? = null,
    onAbrirGaleria: (() -> Unit)? = null,
    cerrarEmojisSignal: Int = 0
) {
    var tieneFoco by remember { mutableStateOf(false) }
    var mostrarEmojis by remember { mutableStateOf(false) }
    var menuAdjuntoAbierto by remember { mutableStateOf(false) }
    val hayTexto = textoInput.trim().isNotBlank()
    val puedeEnviar = hayTexto && !cargando
    val view = LocalView.current

    LaunchedEffect(cerrarEmojisSignal) {
        if (cerrarEmojisSignal > 0) mostrarEmojis = false
    }

    BackHandler(enabled = mostrarEmojis) {
        mostrarEmojis = false
    }

    val enviarConSonido = {
        if (puedeEnviar) {
            mostrarEmojis = false
            SonidosSoporte.emitirEnvio(view)
            onEnviar()
        }
    }

    val controllerTeclado = LocalVioraKeyboardController.current
    val sesionChat = controllerTeclado?.sesionActiva?.takeIf { it.idCampo == "chat_soporte_input" }

    var seleccion by remember { mutableStateOf(TextRange(textoInput.length)) }
    var ultimoTextoExterno by remember { mutableStateOf(textoInput) }
    if (textoInput != ultimoTextoExterno) {
        val pos = sesionChat?.cursorPos?.coerceIn(0, textoInput.length) ?: textoInput.length
        seleccion = TextRange(pos)
        ultimoTextoExterno = textoInput
    }
    val fieldValue = TextFieldValue(
        text = textoInput,
        selection = TextRange(
            seleccion.start.coerceIn(0, textoInput.length),
            seleccion.end.coerceIn(0, textoInput.length)
        )
    )

    val emojisRapidos = remember {
        listOf("👍", "👋", "✅", "🙏", "😊", "😅", "🎉", "🔥", "📦", "💊", "⚠️", "❌", "🤔", "🤝", "👏", "💯", "✨", "❤️")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoLienzoInterior)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(visible = mostrarEmojis) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    emojisRapidos.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .toqueApple { onTextoInputChange(textoInput + emoji) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 19.sp)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (onAbrirCamara != null || onAbrirGaleria != null) {
                Box {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .toqueApple {
                                mostrarEmojis = false
                                menuAdjuntoAbierto = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Camera,
                            contentDescription = "Foto o galería",
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuAdjuntoAbierto,
                        onDismissRequest = { menuAdjuntoAbierto = false },
                        containerColor = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (onAbrirCamara != null) {
                            DropdownMenuItem(
                                text = { Text("Tomar foto", color = EstiloApple.textoTitulo, fontSize = 13.5.sp) },
                                onClick = {
                                    menuAdjuntoAbierto = false
                                    onAbrirCamara()
                                }
                            )
                        }
                        if (onAbrirGaleria != null) {
                            DropdownMenuItem(
                                text = { Text("Elegir de galería", color = EstiloApple.textoTitulo, fontSize = 13.5.sp) },
                                onClick = {
                                    menuAdjuntoAbierto = false
                                    onAbrirGaleria()
                                }
                            )
                        }
                    }
                }
            }

            if (onTomarCaptura != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EstiloApple.fondoPista,
                    modifier = Modifier
                        .height(34.dp)
                        .toqueApple(enabled = !capturando) {
                            mostrarEmojis = false
                            onTomarCaptura()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Monitor,
                            contentDescription = "Tomar captura",
                            tint = if (capturando) EstiloApple.textoMuted else EstiloApple.acento,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Captura",
                            color = if (capturando) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (mostrarEmojis) EstiloApple.acento.copy(alpha = 0.14f) else Color.Transparent)
                    .toqueApple { mostrarEmojis = !mostrarEmojis },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.Smile,
                    contentDescription = "Emojis",
                    tint = if (mostrarEmojis) EstiloApple.acento else EstiloApple.textoSecundario,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(EstiloApple.fondoTarjeta)
                    .border(
                        width = if (tieneFoco) 1.dp else 0.5.dp,
                        color = if (tieneFoco) EstiloApple.acento.copy(alpha = 0.65f) else EstiloApple.bordeTarjeta,
                        shape = RoundedCornerShape(24.dp)
                    )
                    .padding(start = 16.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (textoInput.isEmpty()) {
                    Text(
                        text = "Escribe un mensaje…",
                        style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1
                    )
                }
                BasicTextFieldAutoAjustable(
                    value = fieldValue,
                    onValueChange = { nuevo ->
                        seleccion = nuevo.selection
                        controllerTeclado?.actualizarCursor(
                            idCampo = "chat_soporte_input",
                            posicion = nuevo.selection.end,
                            nuevoTexto = nuevo.text
                        )
                        if (nuevo.text != textoInput) {
                            ultimoTextoExterno = nuevo.text
                            onTextoInputChange(nuevo.text)
                        }
                    },
                    singleLine = true,
                    textStyle = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        color = FDColors.TextPrimary
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { enviarConSonido() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .vioraKeyboard(
                            idCampo = "chat_soporte_input",
                            etiqueta = "Mensaje de soporte",
                            valorActual = textoInput,
                            modo = ModoTecladoViora.ALFANUMERICO,
                            habilitado = !cargando,
                            placeholder = "Escribe un mensaje…",
                            longitudMaxima = 600,
                            cerrarAlListo = true,
                            cursorInicial = fieldValue.selection.end,
                            alCambiarValor = onTextoInputChange,
                            alListo = { enviarConSonido() }
                        )
                        .visibleSobreTeclado(38.dp)
                        .onFocusChanged {
                            if (it.isFocused) mostrarEmojis = false
                            tieneFoco = it.isFocused
                        }
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .toqueApple(enabled = puedeEnviar) { enviarConSonido() }
                    .clip(CircleShape)
                    .background(
                        when {
                            cargando -> Brush.verticalGradient(
                                listOf(
                                    degradadoAzul.first().copy(alpha = 0.45f),
                                    degradadoAzul.last().copy(alpha = 0.45f)
                                )
                            )
                            hayTexto -> Brush.verticalGradient(degradadoAzul)
                            else -> Brush.verticalGradient(
                                listOf(EstiloApple.fondoPista, EstiloApple.fondoPista)
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = cargando,
                    transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(120)) },
                    label = "btnEnviarAnim"
                ) { enCurso ->
                    if (enCurso) {
                        CargaApple(
                            size = 16.dp,
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = FeatherIcons.ArrowUp,
                            contentDescription = "Enviar mensaje",
                            tint = if (hayTexto) Color.White else FDColors.TextTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            }
        }
    }
}

/**
 * Aviso del chat en forma de banda (pide respuesta / caso cerrado).
 *
 * @param texto Mensaje del aviso.
 * @param color Color del texto (ámbar o gris).
 * @param fondo Color de fondo de la banda.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun BandaAvisoChat(
    texto: String,
    color: Color,
    fondo: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(fondo)
    ) {
        LineaFina()
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = color
            ),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

/**
 * Indicador animado de escritura en vivo estilo iOS + M3E cuando el agente de BRIXO está escribiendo.
 */
@Composable
fun BurbujaEscribiendoSoporte(
    autor: String = "Soporte BRIXO",
    modifier: Modifier = Modifier
) {
    val transicion = rememberInfiniteTransition(label = "escribiendoSoporte")
    val fase by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Restart
        ),
        label = "fasePuntos"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        val inicial = autor.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(EstiloApple.acento.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = inicial,
                color = EstiloApple.acento,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        val forma = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 18.dp)
        Row(
            modifier = Modifier
                .shadow(2.dp, forma, ambientColor = Color.Black.copy(alpha = 0.04f))
                .clip(forma)
                .background(grisBurbuja)
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            repeat(3) { idx ->
                val dist = kotlin.math.abs(fase - (idx + 0.5f)).coerceAtMost(1f)
                val escala = 1f + (1f - dist) * 0.42f
                val alpha = 0.35f + (1f - dist) * 0.55f
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer {
                            scaleX = escala
                            scaleY = escala
                            this.alpha = alpha
                        }
                        .clip(CircleShape)
                        .background(EstiloApple.textoSecundario)
                )
            }
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "${autor.ifBlank { "Soporte" }} escribiendo…",
                fontSize = 11.5.sp,
                color = FDColors.TextSecondary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Banda discreta de red y cola FIFO ordenada para que la persona vea cuándo está sin conexión
 * o cuántos mensajes están saliendo en orden del 1º al último.
 */
@Composable
fun BannerConexionSoporte(
    hayInternet: Boolean,
    cantidadEnCola: Int,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !hayInternet,
        enter = expandVertically(tween(160)) + fadeIn(tween(150)),
        exit = shrinkVertically(tween(150)) + fadeOut(tween(130)),
        modifier = modifier
    ) {
        val fondo = EstiloApple.ambar.copy(alpha = 0.12f)
        val colorTexto = EstiloApple.ambar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(fondo)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = FeatherIcons.WifiOff,
                    contentDescription = null,
                    tint = colorTexto,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (cantidadEnCola > 0) {
                        "Sin conexión · $cantidadEnCola mensaje(s) esperando red"
                    } else {
                        "Sin conexión · Si escribes, saldrá apenas vuelva el internet"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = colorTexto
                )
            }
            LineaFina()
        }
    }
}

/**
 * Visor único para imágenes adjuntas de soporte (Data URI en Firestore o URL externa).
 * Permite ampliar con un toque para inspeccionar detalles de pantalla en tablet.
 */
@Composable
fun ImagenAdjuntaSoporte(
    archivoUrl: String,
    descripcion: String,
    modifier: Modifier = Modifier
) {
    var ampliada by remember { mutableStateOf(false) }
    val esDataUri = remember(archivoUrl) { SoporteImagenCodec.esDataUriImagen(archivoUrl) }
    val estadoLocal by produceState(initialValue = Pair(false, null as ImageBitmap?), key1 = archivoUrl) {
        value = if (esDataUri) {
            val bmp = withContext(Dispatchers.Default) {
                SoporteImagenCodec.decodificarDataUri(archivoUrl)?.asImageBitmap()
            }
            true to bmp
        } else {
            true to null
        }
    }

    // Altura fija desde el frame 0 para que al decodificar la imagen no empuje hacia abajo los mensajes siguientes.
    val previewModifier = modifier
        .widthIn(min = 180.dp, max = 260.dp)
        .height(148.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(Color.Black.copy(alpha = 0.08f))
        .clickable(enabled = !esDataUri || estadoLocal.second != null) { ampliada = true }

    if (esDataUri) {
        val bmp = estadoLocal.second
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = descripcion,
                contentScale = ContentScale.Crop,
                modifier = previewModifier
            )
        } else {
            Box(
                modifier = previewModifier,
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (estadoLocal.first) "Captura no disponible" else "Cargando captura…",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.5.sp
                )
            }
        }
    } else {
        coil.compose.AsyncImage(
            model = archivoUrl,
            contentDescription = descripcion,
            contentScale = ContentScale.Crop,
            modifier = previewModifier
        )
    }

    if (ampliada) {
        Dialog(
            onDismissRequest = { ampliada = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.86f))
                    .clickable { ampliada = false }
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                if (esDataUri) {
                    estadoLocal.second?.let { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = descripcion,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                } else {
                    coil.compose.AsyncImage(
                        model = archivoUrl,
                        contentDescription = descripcion,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable { ampliada = false },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Cerrar vista previa",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
