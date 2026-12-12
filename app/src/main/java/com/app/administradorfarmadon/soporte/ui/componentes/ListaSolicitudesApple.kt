package com.app.administradorfarmadon.soporte.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.soporte.modelo.SoporteTicket
import compose.icons.FeatherIcons
import compose.icons.feathericons.MessageCircle
import compose.icons.feathericons.MessageSquare
import compose.icons.feathericons.Plus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Filtros de la bandeja de solicitudes.
 *
 * Son los tres estados que de verdad existen: todo, lo que sigue abierto y lo
 * que ya se cerró. Es un filtro de la vista, no del negocio: los datos siguen
 * viniendo del ViewModel tal cual.
 */
private enum class FiltroSolicitudes(val clave: String, val etiqueta: String) {
    TODAS("todas", "Todas"),
    ABIERTAS("abiertas", "Abiertas"),
    CERRADAS("cerradas", "Cerradas")
}

/**
 * Panel izquierdo del módulo Soporte: la bandeja con las solicitudes de la
 * farmacia, con el aspecto de iOS.
 *
 * Es una tarjeta blanca sobre el fondo gris agrupado. Arriba va la barra de
 * búsqueda y el filtro segmentado (para que no compitan con la lista); abajo,
 * las solicitudes en filas separadas por líneas de pelo, con la fila elegida
 * resaltada en azul de iOS.
 *
 * @param tickets Solicitudes reales que llegan del servidor.
 * @param seleccionado Solicitud abierta en el chat (si la hay).
 * @param cargando true mientras llegan los datos.
 * @param errorCarga Mensaje de error honesto si la bandeja no se pudo cargar.
 * @param onSeleccionar Aviso al abrir una solicitud.
 * @param onNuevaConsulta Aviso al pedir una solicitud nueva.
 * @param onReintentarCarga Aviso al reintentar la carga.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun ListaSolicitudesApple(
    tickets: List<SoporteTicket>,
    seleccionado: SoporteTicket?,
    cargando: Boolean,
    errorCarga: String?,
    onSeleccionar: (SoporteTicket) -> Unit,
    onNuevaConsulta: () -> Unit,
    onReintentarCarga: () -> Unit,
    embebida: Boolean = false,
    modifier: Modifier = Modifier
) {
    var busqueda by remember { mutableStateOf("") }
    var filtro by remember { mutableStateOf(FiltroSolicitudes.TODAS) }

    val abiertas = tickets.count { it.puedeEscribir }
    val cerradas = tickets.size - abiertas

    // Filtro derivado: una sola fuente (la lista real) y sin estados Parallel.
    val visibles = remember(tickets, busqueda, filtro) {
        tickets.filter { ticket ->
            val cumpleFiltro = when (filtro) {
                FiltroSolicitudes.TODAS -> true
                FiltroSolicitudes.ABIERTAS -> ticket.puedeEscribir
                FiltroSolicitudes.CERRADAS -> !ticket.puedeEscribir
            }
            if (!cumpleFiltro) return@filter false
            if (busqueda.isBlank()) return@filter true
            val texto = busqueda.trim().lowercase(Locale.getDefault())
            ticket.asunto.lowercase(Locale.getDefault()).contains(texto) ||
                ticket.numeroTicket.lowercase(Locale.getDefault()).contains(texto) ||
                ticket.categoria.lowercase(Locale.getDefault()).contains(texto)
        }
    }

    val contenedor: @Composable (@Composable () -> Unit) -> Unit = { contenido ->
        if (embebida) {
            Box(modifier = modifier.fillMaxWidth().wrapContentHeight()) { contenido() }
        } else {
            // Sin caja exterior: la bandeja vive directo sobre el lienzo blanco humo
            // y termina exactamente donde terminan sus conversaciones.
            Box(modifier = modifier.fillMaxWidth().wrapContentHeight()) { contenido() }
        }
    }

    contenedor {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // ── Contenido directo de la bandeja (abrazando la altura real de sus ítems) ──
            when {
                cargando && tickets.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                            color = EstiloApple.acento,
                            strokeWidth = 2.2.dp,
                            size = 26.dp
                        )
                    }
                }

                tickets.isEmpty() && errorCarga != null -> {
                    VacioBandeja(
                        titulo = "No pudimos cargar tus chats",
                        detalle = "Revisa tu conexión. Nada se perdió: tus chats siguen guardados.",
                        textoAccion = "Reintentar",
                        onAccion = onReintentarCarga,
                        modifier = Modifier.padding(vertical = 28.dp)
                    )
                }

                tickets.isEmpty() -> {
                    VacioBandeja(
                        titulo = "Todavía no tienes chats",
                        detalle = "Abre una conversación y te atendemos aquí mismo.",
                        textoAccion = "Iniciar conversación",
                        onAccion = onNuevaConsulta,
                        modifier = Modifier.padding(vertical = 28.dp)
                    )
                }

                else -> {
                    LazyColumn(
                        flingBehavior = com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(tickets, key = { it.id }) { ticket ->
                            FilaSolicitud(
                                ticket = ticket,
                                esSeleccionada = ticket.id == seleccionado?.id,
                                onClick = { onSeleccionar(ticket) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fila de una solicitud dentro de la bandeja: quién eres, de qué se trata y
 * en qué estado está, todo en tres líneas y con espacio para respirar.
 *
 * @param ticket Solicitud real.
 * @param esSeleccionada true si es la que está abierta en el chat.
 * @param onClick Aviso al tocarla.
 */
@Composable
private fun FilaSolicitud(
    ticket: SoporteTicket,
    esSeleccionada: Boolean,
    onClick: () -> Unit
) {
    val fondo by animateColorAsState(
        targetValue = if (esSeleccionada) EstiloApple.acento.copy(alpha = 0.06f) else EstiloApple.fondoLienzoInterior,
        animationSpec = tween(durationMillis = 160),
        label = "fondoFilaSolicitud"
    )
    val borde by animateColorAsState(
        targetValue = if (esSeleccionada) EstiloApple.acento.copy(alpha = 0.35f) else EstiloApple.bordeTarjeta,
        animationSpec = tween(durationMillis = 160),
        label = "bordeFilaSolicitud"
    )

    Surface(
        color = fondo,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (esSeleccionada) 1.dp else 0.5.dp, borde),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AvatarSolicitud(
                ticket = ticket,
                esSeleccionada = esSeleccionada
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Línea 1: Título completo del chat (nunca aplastado por la fecha/hora)
                Text(
                    text = ticket.asunto.ifBlank { "Solicitud" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = if (esSeleccionada) FontWeight.SemiBold else FontWeight.Medium,
                        color = FDColors.TextPrimary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                // Línea 2: Último mensaje
                Text(
                    text = ultimoResumen(ticket),
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                // Línea 3: Fecha y hora separadas con aire + contador sin leer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = fechaHumana(ticket),
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1
                    )
                    if (ticket.mensajesSinLeerFarmacia > 0) {
                        ContadorSinLeer(cantidad = ticket.mensajesSinLeerFarmacia)
                    }
                }
            }
        }
    }
}

/**
 * Avatar moderno 2026: squircle con gradiente sutil, inicial limpia del agente o
 * asunto y punto de estado integrado en la esquina inferior derecha.
 */
@Composable
private fun AvatarSolicitud(
    ticket: SoporteTicket,
    esSeleccionada: Boolean
) {
    val nombreReferencia = ticket.responsableAgenteNombre.ifBlank {
        ticket.asunto.ifBlank { "S" }
    }.trim()
    val inicial = nombreReferencia.firstOrNull()?.uppercaseChar()?.toString() ?: "S"
    val fondoAvatar = if (esSeleccionada) {
        EstiloApple.acento.copy(alpha = 0.12f)
    } else {
        EstiloApple.fondoPista
    }
    val colorInicial = if (esSeleccionada) EstiloApple.acento else FDColors.TextPrimary

    Box(modifier = Modifier.size(38.dp)) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(fondoAvatar),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = inicial,
                color = colorInicial,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(10.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoTarjeta)
                .padding(2.dp)
                .clip(CircleShape)
                .background(colorEstadoSoporte(ticket))
        )
    }
}

/**
 * Contador de mensajes sin leer: la cifra real, nada de "9+".
 *
 * @param cantidad Número de mensajes que la persona todavía no ha visto.
 */
@Composable
private fun ContadorSinLeer(cantidad: Int) {
    Surface(
        color = EstiloApple.acento,
        shape = RoundedCornerShape(50),
        modifier = Modifier.heightIn(min = 18.dp)
    ) {
        Text(
            text = cantidad.toString(),
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            ),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

/**
 * Estado vacío de la bandeja (sin solicitudes, error o búsqueda sin
 * resultados): siempre con una salida, nunca un muro.
 *
 * @param titulo Qué falta, en una frase.
 * @param detalle Explicación honesta.
 * @param textoAccion Qué puede hacer la persona.
 * @param onAccion Aviso al tocar la acción.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun VacioBandeja(
    titulo: String,
    detalle: String,
    textoAccion: String,
    onAccion: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(EstiloApple.fondoPista, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.MessageSquare,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            BotonPastilla(
                texto = textoAccion,
                onClick = onAccion,
                principal = true,
                modifier = Modifier.height(44.dp)
            )
        }
    }
}

/**
 * Lo último que se dijo en la solicitud: el resumen del servidor si existe y,
 * si no, el último mensaje real. Nunca un texto inventado.
 *
 * @param ticket Solicitud real.
 */
private fun ultimoResumen(ticket: SoporteTicket): String {
    val texto = ticket.ultimoMensaje.ifBlank {
        ticket.obtenerTodosLosMensajes().lastOrNull()?.texto ?: ticket.descripcion
    }
    return texto.ifBlank { "(sin mensajes)" }.take(110)
}

private val fmtFechaSolicitud = ThreadLocal.withInitial { SimpleDateFormat("dd/MM", Locale.getDefault()) }
private val fmtHoraSolicitud = ThreadLocal.withInitial { SimpleDateFormat("HH:mm", Locale.getDefault()) }

/**
 * Fecha corta y humana con fecha y hora claramente separadas: hoy · hora, ayer · hora o día/mes · hora.
 *
 * @param ticket Solicitud real.
 */
private fun fechaHumana(ticket: SoporteTicket): String {
    val referencia = maxOf(ticket.actualizadoMs, ticket.fechaMs)
    if (referencia <= 0L) return ""
    val cal = java.util.Calendar.getInstance()
    val anioHoy = cal.get(java.util.Calendar.YEAR)
    val diaHoy = cal.get(java.util.Calendar.DAY_OF_YEAR)
    cal.timeInMillis = referencia
    val anio = cal.get(java.util.Calendar.YEAR)
    val dia = cal.get(java.util.Calendar.DAY_OF_YEAR)
    val fecha = Date(referencia)
    val hora = fmtHoraSolicitud.get()?.format(fecha).orEmpty()
    return when {
        anio == anioHoy && dia == diaHoy -> "Hoy · $hora"
        anio == anioHoy && dia == diaHoy - 1 -> "Ayer · $hora"
        else -> "${fmtFechaSolicitud.get()?.format(fecha).orEmpty()} · $hora"
    }
}
