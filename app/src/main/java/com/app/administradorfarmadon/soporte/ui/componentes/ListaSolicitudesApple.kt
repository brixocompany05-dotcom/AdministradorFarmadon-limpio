package com.app.administradorfarmadon.soporte.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.SupportAgent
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.soporte.modelo.SoporteTicket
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

    Surface(
        modifier = modifier.fillMaxSize(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
                .padding(top = 14.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ── Encabezado del panel ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Solicitudes",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                BotonPastilla(
                    texto = "Nueva",
                    onClick = onNuevaConsulta,
                    icono = Icons.Default.Add,
                    principal = true,
                    modifier = Modifier.height(40.dp)
                )
            }

            // ── Búsqueda y filtro: arriba, a lo ancho, sin competir ──
            BuscadorApple(
                texto = busqueda,
                onTextoCambiado = { busqueda = it },
                marcador = "Buscar por asunto o código",
                modifier = Modifier.fillMaxWidth()
            )

            SegmentoAppleControl(
                segmentos = listOf(
                    SegmentoApple(
                        clave = FiltroSolicitudes.TODAS.clave,
                        etiqueta = FiltroSolicitudes.TODAS.etiqueta,
                        conteo = tickets.size
                    ),
                    SegmentoApple(
                        clave = FiltroSolicitudes.ABIERTAS.clave,
                        etiqueta = FiltroSolicitudes.ABIERTAS.etiqueta,
                        conteo = abiertas
                    ),
                    SegmentoApple(
                        clave = FiltroSolicitudes.CERRADAS.clave,
                        etiqueta = FiltroSolicitudes.CERRADAS.etiqueta,
                        conteo = cerradas
                    )
                ),
                seleccionado = filtro.clave,
                onSeleccion = { clave ->
                    filtro = FiltroSolicitudes.entries.firstOrNull { it.clave == clave }
                        ?: FiltroSolicitudes.TODAS
                },
                compacta = true
            )

            LineaFina()

            // ── Contenido de la bandeja ──
            when {
                cargando && tickets.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = EstiloApple.acento,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                tickets.isEmpty() && errorCarga != null -> {
                    VacioBandeja(
                        titulo = "No pudimos cargar tus solicitudes",
                        detalle = "Revisa tu conexión. Nada se perdió: tus casos siguen guardados.",
                        textoAccion = "Reintentar",
                        onAccion = onReintentarCarga,
                        modifier = Modifier.weight(1f)
                    )
                }

                tickets.isEmpty() -> {
                    VacioBandeja(
                        titulo = "Todavía no tienes solicitudes",
                        detalle = "Crea una y te atendemos aquí mismo, sin salir de la app.",
                        textoAccion = "Nueva solicitud",
                        onAccion = onNuevaConsulta,
                        modifier = Modifier.weight(1f)
                    )
                }

                visibles.isEmpty() -> {
                    VacioBandeja(
                        titulo = "Sin coincidencias",
                        detalle = "No hay solicitudes que cumplan el filtro o la búsqueda.",
                        textoAccion = "Limpiar filtros",
                        onAccion = {
                            busqueda = ""
                            filtro = FiltroSolicitudes.TODAS
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        items(visibles, key = { it.id }) { ticket ->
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
        targetValue = if (esSeleccionada) EstiloApple.acento.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "fondoFilaSolicitud"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(fondo)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AvatarSolicitud(categoria = ticket.categoria, esSeleccionada = esSeleccionada)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Asunto + what's new
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = ticket.asunto.ifBlank { "Solicitud" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (ticket.mensajesSinLeerFarmacia > 0) {
                        ContadorSinLeer(cantidad = ticket.mensajesSinLeerFarmacia)
                    }
                }

                // Último mensaje + hora
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = ultimoResumen(ticket),
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = fechaHumana(ticket),
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1
                    )
                }

                // Estado + código del caso
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = ticket.textoAtencion,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colorEstadoSoporte(ticket)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (ticket.numeroTicket.isNotBlank()) {
                        Text(
                            text = "· ${ticket.numeroTicket}",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    LineaFina(modifier = Modifier.padding(start = 50.dp))
}

/**
 * Avatar sobrio de la solicitud: un círculo con el icono de soporte. No se
 * inventa un retrato ni una presencia.
 *
 * @param categoria Categoría de la solicitud (se reserva para el matiz visual).
 * @param esSeleccionada true si la fila está abierta en el chat.
 */
@Composable
private fun AvatarSolicitud(
    categoria: String,
    esSeleccionada: Boolean
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(
                if (esSeleccionada) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.SupportAgent,
            contentDescription = null,
            tint = if (esSeleccionada) EstiloApple.acento else FDColors.TextSecondary,
            modifier = Modifier.size(18.dp)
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
                    .background(EstiloApple.fondoPista, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SupportAgent,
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

/**
 * Fecha corta y humana: hoy con hora, ayer con hora o día/mes con hora.
 *
 * @param ticket Solicitud real.
 */
private fun fechaHumana(ticket: SoporteTicket): String {
    val referencia = maxOf(ticket.actualizadoMs, ticket.fechaMs)
    if (referencia <= 0L) return ""
    val formato = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
    val cal = java.util.Calendar.getInstance()
    val anioHoy = cal.get(java.util.Calendar.YEAR)
    val diaHoy = cal.get(java.util.Calendar.DAY_OF_YEAR)
    cal.timeInMillis = referencia
    val anio = cal.get(java.util.Calendar.YEAR)
    val dia = cal.get(java.util.Calendar.DAY_OF_YEAR)
    val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(referencia))
    return when {
        anio == anioHoy && dia == diaHoy -> "Hoy $hora"
        anio == anioHoy && dia == diaHoy - 1 -> "Ayer $hora"
        else -> formato.format(Date(referencia))
    }
}
