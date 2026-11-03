package com.app.administradorfarmadon.clientes.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.clientes.logica.ClientesUiState
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel izquierdo del Directorio de Clientes: la lista de clientes de la
 * farmacia, con el aspecto de iOS.
 *
 * Es una tarjeta blanca sobre el fondo gris agrupado. Arriba van el buscador y
 * el filtro por tipo de documento (para que no compitan con la lista); abajo,
 * los clientes en filas separadas por líneas de pelo, con la fila elegida
 * resaltada en azul de iOS.
 *
 * @param uiState Estado único del directorio.
 * @param onSeleccionarCliente Aviso al abrir un cliente.
 * @param onBuscar Aviso con el texto de búsqueda.
 * @param onFiltroTipo Aviso con el tipo de documento elegido.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PanelListaClientes(
    uiState: ClientesUiState,
    onSeleccionarCliente: (ClienteFarmacia) -> Unit,
    onBuscar: (String) -> Unit,
    onFiltroTipo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = if (uiState.totalClientesServidor > 0) {
        uiState.totalClientesServidor
    } else {
        uiState.clientes.size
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
                    text = "Clientes",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (uiState.filtroTexto.isBlank() && uiState.filtroTipoDocumento == "TODOS") {
                        "$total en total"
                    } else {
                        "${uiState.clientesFiltrados.size} de $total"
                    },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1
                )
            }

            // ── Búsqueda y filtro: arriba, a lo ancho, sin competir ──
            BuscadorApple(
                texto = uiState.filtroTexto,
                onTextoCambiado = onBuscar,
                marcador = "Buscar por nombre, documento o teléfono",
                modifier = Modifier.fillMaxWidth()
            )

            SegmentoAppleControl(
                segmentos = listOf(
                    SegmentoApple(
                        clave = "TODOS",
                        etiqueta = "Todos",
                        conteo = uiState.clientes.size
                    ),
                    SegmentoApple(
                        clave = "DNI",
                        etiqueta = "DNI",
                        conteo = uiState.conteoPorTipo["DNI"] ?: 0
                    ),
                    SegmentoApple(
                        clave = "RUC",
                        etiqueta = "RUC",
                        conteo = uiState.conteoPorTipo["RUC"] ?: 0
                    )
                ),
                seleccionado = uiState.filtroTipoDocumento,
                onSeleccion = onFiltroTipo,
                compacta = true
            )

            LineaFina()

            // ── Contenido de la lista ──
            when {
                uiState.cargando && uiState.clientes.isEmpty() -> {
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

                uiState.clientes.isEmpty() -> {
                    VacioDirectorio(
                        titulo = "Todavía no hay clientes",
                        detalle = "Se registran solos al identificarlos durante una venta en el punto de venta.",
                        textoAccion = null,
                        onAccion = {},
                        modifier = Modifier.weight(1f)
                    )
                }

                uiState.clientesFiltrados.isEmpty() -> {
                    VacioDirectorio(
                        titulo = "Sin coincidencias",
                        detalle = "Ningún cliente cumple con la búsqueda o el filtro.",
                        textoAccion = "Limpiar filtros",
                        onAccion = {
                            onBuscar("")
                            onFiltroTipo("TODOS")
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(uiState.clientesFiltrados, key = { it.id }) { cliente ->
                            FilaCliente(
                                cliente = cliente,
                                esSeleccionado = uiState.clienteSeleccionado?.id == cliente.id,
                                onClick = { onSeleccionarCliente(cliente) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fila de un cliente: su inicial, su nombre, su documento y su teléfono.
 *
 * @param cliente Cliente real del directorio.
 * @param esSeleccionado true si es el que está abierto en la ficha.
 * @param onClick Aviso al tocarla.
 */
@Composable
private fun FilaCliente(
    cliente: ClienteFarmacia,
    esSeleccionado: Boolean,
    onClick: () -> Unit
) {
    val fondo by animateColorAsState(
        targetValue = if (esSeleccionado) EstiloApple.acento.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "fondoFilaCliente"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(fondo)
            .toqueApple(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AvatarCliente(
                cliente = cliente,
                esSeleccionado = esSeleccionado
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = cliente.nombre.ifBlank { "Cliente sin nombre" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(cliente.tipoDocumento)
                        if (cliente.numeroDocumento.isNotBlank()) {
                            append(" ")
                            append(cliente.numeroDocumento)
                        }
                        if (cliente.telefono.isNotBlank()) {
                            append(" · ")
                            append(cliente.telefono)
                        }
                    },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (cliente.fechaMs > 0L) {
                Text(
                    text = fechaRegistro(cliente.fechaMs),
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
            }
        }
    }

    LineaFina(modifier = Modifier.padding(start = 48.dp))
}

/**
 * Avatar del cliente: sus iniciales sobre un círculo con degradado suave.
 * El color distingue a simple vista el tipo de documento.
 *
 * @param cliente Cliente real.
 * @param esSeleccionado true si su ficha está abierta.
 */
@Composable
private fun AvatarCliente(
    cliente: ClienteFarmacia,
    esSeleccionado: Boolean
) {
    val iniciales = remember(cliente.nombre) { inicialesCliente(cliente.nombre) }
    val colorBase = if (cliente.esRuc) EstiloApple.verde else EstiloApple.acento

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        colorBase.copy(alpha = if (esSeleccionado) 0.26f else 0.18f),
                        colorBase.copy(alpha = if (esSeleccionado) 0.12f else 0.07f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = iniciales,
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = colorBase
            ),
            maxLines = 1
        )
    }
}

/**
 * Estado vacío del directorio (sin clientes o sin coincidencias): siempre con
 * una salida.
 *
 * @param titulo Qué falta, en una frase.
 * @param detalle Explicación honesta.
 * @param textoAccion Qué puede hacer la persona (null si no hay acción).
 * @param onAccion Aviso al tocar la acción.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun VacioDirectorio(
    titulo: String,
    detalle: String,
    textoAccion: String?,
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
                    .size(48.dp)
                    .background(EstiloApple.fondoPista, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PeopleOutline,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(22.dp)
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
            if (textoAccion != null) {
                BotonPastilla(
                    texto = textoAccion,
                    onClick = onAccion,
                    principal = true,
                    modifier = Modifier.height(44.dp)
                )
            }
        }
    }
}

/**
 * Fecha de registro en formato corto: hoy, ayer o día/mes/año.
 *
 * @param fechaMs Fecha real de registro.
 */
private fun fechaRegistro(fechaMs: Long): String {
    val cal = java.util.Calendar.getInstance()
    val anioHoy = cal.get(java.util.Calendar.YEAR)
    val diaHoy = cal.get(java.util.Calendar.DAY_OF_YEAR)
    cal.timeInMillis = fechaMs
    val anio = cal.get(java.util.Calendar.YEAR)
    val dia = cal.get(java.util.Calendar.DAY_OF_YEAR)
    val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(fechaMs))
    return when {
        anio == anioHoy && dia == diaHoy -> "Hoy $hora"
        anio == anioHoy && dia == diaHoy - 1 -> "Ayer $hora"
        else -> SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(fechaMs))
    }
}
