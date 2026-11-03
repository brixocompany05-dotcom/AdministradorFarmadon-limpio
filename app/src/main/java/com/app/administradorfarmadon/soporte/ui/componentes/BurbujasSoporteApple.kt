package com.app.administradorfarmadon.soporte.ui.componentes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado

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
    get() = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF1F1F4)

/**
 * Aparición suave de iOS: el contenido entra con un desvanecido corto y un
 * desplazamiento mínimo. Nada de rebotes ni de saltos: el movimiento solo
 * avisa de que algo apareció (160-180 ms).
 *
 * @param contenido Contenido que aparece.
 */
@Composable
fun AparicionSuave(contenido: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val alfa by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "aparicionAlfa"
    )
    val desplazamiento by animateDpAsState(
        targetValue = if (visible) 0.dp else 10.dp,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "aparicionDesplazamiento"
    )

    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alfa
            translationY = desplazamiento.toPx()
        }
    ) {
        contenido()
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
    onReintentar: () -> Unit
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
        Box(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .shadow(
                    elevation = 3.dp,
                    shape = forma,
                    ambientColor = Color.Black.copy(alpha = 0.05f),
                    spotColor = Color.Black.copy(alpha = 0.12f)
                )
                .clip(forma)
                .background(Brush.verticalGradient(degradadoAzul))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = mensaje,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        color = Color.White
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hora.isNotBlank()) {
                        Text(
                            text = hora,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        )
                    }
                    if (estadoLectura.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = estadoLectura,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.88f)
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
    hora: String
) {
    val forma = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = 7.dp,
        bottomEnd = 20.dp
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        // Avatar de la central: identifica de quién es la respuesta.
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(EstiloApple.acento.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.SupportAgent,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(15.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .shadow(
                    elevation = 2.dp,
                    shape = forma,
                    ambientColor = Color.Black.copy(alpha = 0.04f),
                    spotColor = Color.Black.copy(alpha = 0.08f)
                )
                .clip(forma)
                .background(grisBurbuja)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = autor,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.acento
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (hora.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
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
                Text(
                    text = respuesta,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        color = FDColors.TextPrimary
                    )
                )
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
    onEnviar: () -> Unit
) {
    var tieneFoco by remember { mutableStateOf(false) }
    val hayTexto = textoInput.trim().isNotBlank()
    val puedeEnviar = hayTexto && !cargando

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
    ) {
        LineaFina()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoTarjeta)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Campo de escritura: fondo gris, sin contorno, anillo al enfocar.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .visibleSobreTeclado(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(EstiloApple.fondoCampo)
                    .then(
                        if (tieneFoco) {
                            Modifier.border(
                                width = 1.5.dp,
                                color = EstiloApple.acento,
                                shape = RoundedCornerShape(22.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (!hayTexto) {
                    Text(
                        text = "Escribe tu mensaje…",
                        style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = textoInput,
                    onValueChange = onTextoInputChange,
                    singleLine = true,
                    textStyle = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        color = FDColors.TextPrimary
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onEnviar() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { tieneFoco = it.isFocused }
                )
            }

            // Botón de envío: azul de iOS, apagado cuando no hay nada que mandar.
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .toqueApple(enabled = puedeEnviar) { onEnviar() }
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
                if (cargando) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Enviar mensaje",
                        tint = if (hayTexto) Color.White else FDColors.TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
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
