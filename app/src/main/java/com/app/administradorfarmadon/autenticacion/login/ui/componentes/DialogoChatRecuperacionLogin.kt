package com.app.administradorfarmadon.autenticacion.login.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.aModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.autenticacion.login.logica.EstadoChatRecuperacion
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.soporte.modelo.MensajeSoporte
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CONSULTAS_RAPIDAS_RECUPERACION = listOf(
    "Olvidé mi contraseña para entrar",
    "No me acepta mi clave actual",
    "¿Me confirmas mi clave de acceso?"
)

private val REGEX_CLAVE_SOPORTE = Regex(
    """(?:tu\s+contrase[nñ]a\s+(?:registrada\s+)?(?:de\s+acceso\s+)?es|clave\s+registrada\s*(?:de\s+acceso)?\s*(?:es|:))\s*:\s*(\S+)""",
    setOf(RegexOption.IGNORE_CASE)
)

/**
 * Extrae una contraseña entregada por Soporte BRIXO dentro de un mensaje para ofrecer
 * copia directa y autocompletado en el Login en un toque (R33).
 */
internal fun extraerClaveDeMensajeSoporte(texto: String): String? {
    val encontrada = REGEX_CLAVE_SOPORTE.find(texto)?.groupValues?.getOrNull(1)?.trim() ?: return null
    return encontrada.takeIf { it.length >= 4 }
}

/**
 * Chat directo con Soporte BRIXO desde el Login para recuperar una contraseña olvidada (R31/R33).
 *
 * Presenta una composición limpia en dos momentos: identificación ordenada con motivos rápidos
 * al inicio y conversación amplia con copia/uso en 1 toque cuando el agente entrega la clave.
 */
@Composable
fun DialogoChatRecuperacionLogin(
    chat: EstadoChatRecuperacion,
    onCambiarEmail: (String) -> Unit,
    onCambiarNombre: (String) -> Unit,
    onCambiarBorrador: (String) -> Unit,
    onEnviar: () -> Unit,
    onNuevaConsulta: () -> Unit,
    onUsarClaveEnLogin: (String, String) -> Unit = { _, _ -> },
    onCerrar: () -> Unit
) {
    val listState = rememberLazyListState()
    val conversacionIniciada = chat.mensajes.isNotEmpty() || chat.estadoTicket.existe
    LaunchedEffect(chat.mensajes.size) {
        if (chat.mensajes.isNotEmpty()) {
            listState.animateScrollToItem(chat.mensajes.lastIndex)
        }
    }

    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
            Surface(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth(0.94f)
                    .heightIn(min = 260.dp, max = 660.dp),
                shape = RoundedCornerShape(26.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 22.dp
            ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CabeceraChatRecuperacion(
                    agenteNombre = chat.estadoTicket.agenteNombre,
                    ticketExiste = chat.estadoTicket.existe,
                    cerrada = chat.estadoTicket.cerrada,
                    onCerrar = onCerrar
                )

                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.bordeTarjeta)

                AnimatedVisibility(
                    visible = !conversacionIniciada,
                    enter = expandVertically(tween(180)) + fadeIn(),
                    exit = shrinkVertically(tween(160)) + fadeOut()
                ) {
                    BloqueIdentificacionInicial(
                        email = chat.email,
                        nombre = chat.nombre,
                        habilitado = !chat.estadoTicket.cerrada && !chat.enviando,
                        onCambiarEmail = onCambiarEmail,
                        onCambiarNombre = onCambiarNombre
                    )
                }

                AnimatedVisibility(
                    visible = conversacionIniciada,
                    enter = expandVertically(tween(180)) + fadeIn(),
                    exit = shrinkVertically(tween(160)) + fadeOut()
                ) {
                    BarraCuentaActiva(
                        email = chat.email,
                        nombre = chat.nombre,
                        cerrada = chat.estadoTicket.cerrada
                    )
                }

                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.bordeTarjeta)

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(EstiloApple.fondoAgrupado.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (chat.mensajes.isEmpty()) {
                        item {
                            TarjetaBienvenidaRecuperacion(
                                borradorActual = chat.borrador,
                                onElegirConsultaRapida = onCambiarBorrador
                            )
                        }
                    } else {
                        items(chat.mensajes, key = { it.id }) { msg ->
                            BurbujaMensajeRecuperacion(
                                msg = msg,
                                emailSolicitante = chat.email,
                                onUsarClaveEnLogin = onUsarClaveEnLogin
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = chat.error != null) {
                    chat.error?.let { err ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EstiloApple.rojo.copy(alpha = 0.10f))
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = err,
                                color = EstiloApple.rojo,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.bordeTarjeta)

                BarraInferiorRecuperacion(
                    cerrada = chat.estadoTicket.cerrada,
                    borrador = chat.borrador,
                    email = chat.email,
                    enviando = chat.enviando,
                    onCambiarBorrador = onCambiarBorrador,
                    onEnviar = onEnviar,
                    onNuevaConsulta = onNuevaConsulta
                )
            }
        }
        }
    }
}

@Composable
private fun CabeceraChatRecuperacion(
    agenteNombre: String,
    ticketExiste: Boolean,
    cerrada: Boolean,
    onCerrar: () -> Unit
) {
    val pulso = rememberInfiniteTransition(label = "pulsoAgente")
    val alphaPulso by pulso.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
        label = "alphaPulso"
    )
    val tieneAgente = agenteNombre.isNotBlank() && !cerrada
    val estadoTexto = when {
        cerrada -> "Consulta cerrada"
        tieneAgente -> "Atiende $agenteNombre · En vivo"
        ticketExiste -> "Esperando respuesta de BRIXO…"
        else -> "Te ayudamos a entrar sin trámites"
    }
    val colorPunto = when {
        cerrada -> EstiloApple.textoMuted
        tieneAgente -> EstiloApple.verde
        ticketExiste -> EstiloApple.acento
        else -> EstiloApple.verde
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(EstiloApple.acento.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SupportAgent,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Soporte BRIXO · Recuperar clave",
                style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(if (tieneAgente || ticketExiste) alphaPulso else 1f)
                        .clip(CircleShape)
                        .background(colorPunto)
                )
                Text(
                    text = estadoTexto,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                    color = if (tieneAgente) EstiloApple.verde else EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .toqueApple { onCerrar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cerrar",
                tint = EstiloApple.textoSecundario,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun BloqueIdentificacionInicial(
    email: String,
    nombre: String,
    habilitado: Boolean,
    onCambiarEmail: (String) -> Unit,
    onCambiarNombre: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoAgrupado.copy(alpha = 0.35f))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampoAppleRecuperacion(
                etiqueta = "Tu correo de acceso",
                valor = email,
                marcador = "ejemplo@botica.com",
                icono = Icons.Rounded.Email,
                habilitado = habilitado,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                onChange = onCambiarEmail,
                modifier = Modifier.weight(1.35f)
            )
            CampoAppleRecuperacion(
                etiqueta = "Nombre (opcional)",
                valor = nombre,
                marcador = "Tu nombre o botica",
                icono = Icons.Rounded.Person,
                habilitado = habilitado,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next,
                onChange = onCambiarNombre,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BarraCuentaActiva(
    email: String,
    nombre: String,
    cerrada: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoAgrupado.copy(alpha = 0.42f))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Email,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = listOf(email.ifBlank { "Cuenta" }, nombre.takeIf { it.isNotBlank() })
                    .filterNotNull()
                    .joinToString(" · "),
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = (if (cerrada) EstiloApple.textoMuted else EstiloApple.verde).copy(alpha = 0.12f),
            shape = CircleShape
        ) {
            Text(
                text = if (cerrada) "Cerrada" else "En vivo",
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = if (cerrada) EstiloApple.textoSecundario else EstiloApple.verde,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun TarjetaBienvenidaRecuperacion(
    borradorActual: String,
    onElegirConsultaRapida: (String) -> Unit
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "¿Cómo te ayudamos?",
                    style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.textoTitulo
                )
                Text(
                    text = "Confirma tu correo arriba y envía el mensaje. El agente BRIXO verificará tu acceso y te entregará tu clave aquí mismo.",
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = EstiloApple.textoSecundario
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Consultas rápidas en 1 toque",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                    color = EstiloApple.textoSecundario
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CONSULTAS_RAPIDAS_RECUPERACION.forEach { sugerencia ->
                        val seleccionada = borradorActual.trim().equals(sugerencia, ignoreCase = true)
                        Surface(
                            color = if (seleccionada) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista,
                            shape = CircleShape,
                            border = BorderStroke(
                                width = 0.75.dp,
                                color = if (seleccionada) EstiloApple.acento.copy(alpha = 0.45f) else EstiloApple.bordeTarjeta
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onElegirConsultaRapida(sugerencia) }
                        ) {
                            Text(
                                text = sugerencia,
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = if (seleccionada) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (seleccionada) EstiloApple.acento else EstiloApple.textoTitulo,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BurbujaMensajeRecuperacion(
    msg: MensajeSoporte,
    emailSolicitante: String,
    onUsarClaveEnLogin: (String, String) -> Unit
) {
    val esMio = msg.emisor.equals("FARMACIA", ignoreCase = true)
    val hora = rememberHoraMensaje(msg.fechaMs)
    val claveDetectada = remember(msg.id, msg.texto, esMio) {
        if (!esMio) extraerClaveDeMensajeSoporte(msg.texto) else null
    }
    val clipboard = LocalClipboardManager.current
    var copiada by remember(msg.id, claveDetectada) { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (esMio) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (esMio) EstiloApple.acento else EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (esMio) 18.dp else 6.dp,
                bottomEnd = if (esMio) 6.dp else 18.dp
            ),
            border = if (esMio) null else BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = if (esMio) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!esMio) {
                    Text(
                        text = msg.autorNombre.ifBlank { "Soporte BRIXO" },
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        color = EstiloApple.acento
                    )
                }
                SelectionContainer {
                    Text(
                        text = msg.texto,
                        style = EstiloApple.cuerpo.copy(fontSize = 14.sp, lineHeight = 20.sp),
                        color = if (esMio) Color.White else EstiloApple.textoTitulo
                    )
                }

                if (claveDetectada != null) {
                    Surface(
                        color = EstiloApple.acento.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.75.dp, EstiloApple.acento.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Tu contraseña de acceso",
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                                    color = EstiloApple.textoSecundario
                                )
                            }
                            Text(
                                text = claveDetectada,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = EstiloApple.textoTitulo
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BotonPastilla(
                                    texto = if (copiada) "Copiada" else "Copiar",
                                    icono = if (copiada) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    onClick = {
                                        clipboard.setText(AnnotatedString(claveDetectada))
                                        copiada = true
                                    },
                                    colorTexto = if (copiada) EstiloApple.verde else null,
                                    modifier = Modifier.weight(1f)
                                )
                                BotonPastilla(
                                    texto = "Usar para entrar",
                                    icono = Icons.Rounded.Login,
                                    principal = true,
                                    onClick = { onUsarClaveEnLogin(emailSolicitante, claveDetectada) },
                                    modifier = Modifier.weight(1.35f)
                                )
                            }
                        }
                    }
                }

                if (hora.isNotBlank()) {
                    Text(
                        text = hora,
                        style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                        color = if (esMio) Color.White.copy(alpha = 0.78f) else EstiloApple.textoMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun BarraInferiorRecuperacion(
    cerrada: Boolean,
    borrador: String,
    email: String,
    enviando: Boolean,
    onCambiarBorrador: (String) -> Unit,
    onEnviar: () -> Unit,
    onNuevaConsulta: () -> Unit
) {
    if (cerrada) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Esta consulta ya fue cerrada.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
                color = EstiloApple.textoSecundario
            )
            BotonPastilla(
                texto = "Nueva consulta",
                onClick = onNuevaConsulta,
                principal = true
            )
        }
    } else {
        val listoParaEnviar = !enviando && borrador.isNotBlank() && email.isNotBlank()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = EstiloApple.fondoPista,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                ) {
                    if (borrador.isEmpty()) {
                        Text(
                            text = "Escribe tu mensaje para Soporte…",
                            style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                            color = EstiloApple.textoMuted
                        )
                    }
                    val controllerChatRec = LocalVioraKeyboardController.current
                    val estadoBorrador = rememberTextoSincronizado(borrador, onCambiarBorrador)
                    BasicTextFieldAutoAjustable(
                        value = estadoBorrador.value,
                        onValueChange = { nuevo ->
                            estadoBorrador.onValueChange(nuevo)
                            controllerChatRec?.actualizarCursor(
                                idCampo = "login_chat_soporte_input",
                                posicion = nuevo.selection.end,
                                nuevoTexto = nuevo.text
                            )
                        },
                        enabled = !enviando,
                        textStyle = EstiloApple.cuerpo.copy(fontSize = 14.sp, color = EstiloApple.textoTitulo),
                        cursorBrush = SolidColor(EstiloApple.acento),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = { if (listoParaEnviar) onEnviar() }
                        ),
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .vioraKeyboard(
                                idCampo = "login_chat_soporte_input",
                                etiqueta = "Mensaje para Soporte",
                                valorActual = estadoBorrador.value.text,
                                modo = ModoTecladoViora.ALFANUMERICO,
                                habilitado = !enviando,
                                placeholder = "Escribe tu mensaje para Soporte…",
                                longitudMaxima = 600,
                                cerrarAlListo = true,
                                cursorInicial = estadoBorrador.value.selection.end,
                                alCambiarValor = { estadoBorrador.onTextoDirecto(it) },
                                alListo = { if (listoParaEnviar) onEnviar() }
                            )
                            .visibleSobreTeclado(56.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (listoParaEnviar) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.32f)
                    )
                    .toqueApple(enabled = !enviando && borrador.isNotBlank()) { onEnviar() },
                contentAlignment = Alignment.Center
            ) {
                if (enviando) {
                    CargaApple(size = 17.dp, strokeWidth = 2.dp, color = Color.White)
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Enviar mensaje",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CampoAppleRecuperacion(
    etiqueta: String,
    valor: String,
    marcador: String,
    icono: ImageVector,
    habilitado: Boolean,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var enfocado by remember { mutableStateOf(false) }
    val bordeColor by animateColorAsState(
        targetValue = if (enfocado) EstiloApple.acento.copy(alpha = 0.6f) else EstiloApple.bordeTarjeta,
        animationSpec = tween(150),
        label = "bordeCampo"
    )
    Column(
        modifier = modifier.visibleSobreTeclado(72.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
            color = EstiloApple.textoSecundario
        )
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(0.75.dp, bordeColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = if (enfocado) EstiloApple.acento else EstiloApple.textoMuted,
                    modifier = Modifier.size(16.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (valor.isEmpty()) {
                        Text(
                            text = marcador,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = EstiloApple.textoMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val controllerCampoRec = LocalVioraKeyboardController.current
                    val estadoCampoRec = rememberTextoSincronizado(valor, onChange)
                    val idCampoRec = remember(etiqueta) { "login_chat_rec_${etiqueta.hashCode()}" }
                    BasicTextFieldAutoAjustable(
                        value = estadoCampoRec.value,
                        onValueChange = { nuevo ->
                            estadoCampoRec.onValueChange(nuevo)
                            controllerCampoRec?.actualizarCursor(
                                idCampo = idCampoRec,
                                posicion = nuevo.selection.end,
                                nuevoTexto = nuevo.text
                            )
                        },
                        enabled = habilitado,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = keyboardType,
                            imeAction = imeAction
                        ),
                        textStyle = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp, color = FDColors.TextPrimary),
                        cursorBrush = SolidColor(EstiloApple.acento),
                        modifier = Modifier
                            .fillMaxWidth()
                            .vioraKeyboard(
                                idCampo = idCampoRec,
                                etiqueta = etiqueta,
                                valorActual = estadoCampoRec.value.text,
                                modo = keyboardType.aModoTecladoViora(),
                                habilitado = habilitado,
                                placeholder = marcador,
                                cursorInicial = estadoCampoRec.value.selection.end,
                                alCambiarValor = { estadoCampoRec.onTextoDirecto(it) }
                            )
                            .onFocusChanged { enfocado = it.isFocused }
                    )
                }
                if (valor.isNotEmpty() && habilitado) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .clickable { onChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Limpiar",
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun rememberHoraMensaje(fechaMs: Long): String {
    if (fechaMs <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(fechaMs))
}
