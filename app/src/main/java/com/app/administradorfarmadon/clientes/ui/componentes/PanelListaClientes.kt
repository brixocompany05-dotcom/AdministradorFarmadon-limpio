package com.app.administradorfarmadon.clientes.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.clientes.logica.ClientesUiState
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.texto.TextoAutoAjustable
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.Plus
import compose.icons.feathericons.Search
import compose.icons.feathericons.Users
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel izquierdo del módulo CRM y Fidelización: directorio limpio de clientes
 * con buscador conectado a teclado Viora, selector segmentado y filas cómodas
 * para lectura táctil en tablet horizontal.
 */
@Composable
fun PanelListaClientes(
    uiState: ClientesUiState,
    onSeleccionarCliente: (ClienteFarmacia) -> Unit,
    onBuscar: (String) -> Unit,
    onFiltroTipo: (String) -> Unit,
    onNuevoCliente: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val total = if (uiState.totalClientesServidor > 0) {
        uiState.totalClientesServidor
    } else {
        uiState.clientes.size
    }
    val mostrarPuntosLista = uiState.fidelizacionConfig.activo || uiState.clientes.any { it.puntos > 0L }

    Surface(
        modifier = modifier,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Cabecera del directorio: buscador Viora + filtro segmentado ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Directorio",
                        color = EstiloApple.textoTitulo,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (uiState.filtroTexto.isBlank() && uiState.filtroTipoDocumento == "TODOS") {
                            "$total registrados"
                        } else {
                            "${uiState.clientesFiltrados.size} de $total"
                        },
                        color = EstiloApple.textoSecundario,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                BuscadorApple(
                    texto = uiState.filtroTexto,
                    onTextoCambiado = onBuscar,
                    marcador = "Buscar nombre, DNI/RUC o teléfono…",
                    forma = RoundedCornerShape(12.dp),
                    altoMin = 42.dp,
                    suppressSystemIme = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Control segmentado moderno: Todos | DNI | RUC
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(EstiloApple.fondoCampo)
                        .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(11.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    SegmentoFiltroCliente(
                        etiqueta = "Todos",
                        conteo = uiState.clientes.size,
                        activo = uiState.filtroTipoDocumento == "TODOS",
                        onClick = { onFiltroTipo("TODOS") },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentoFiltroCliente(
                        etiqueta = "DNI",
                        conteo = uiState.conteoPorTipo["DNI"] ?: 0,
                        activo = uiState.filtroTipoDocumento == "DNI",
                        onClick = { onFiltroTipo("DNI") },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentoFiltroCliente(
                        etiqueta = "RUC",
                        conteo = uiState.conteoPorTipo["RUC"] ?: 0,
                        activo = uiState.filtroTipoDocumento == "RUC",
                        onClick = { onFiltroTipo("RUC") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)

            // ── Cuerpo de lista o estado honesto ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    uiState.cargando && uiState.clientes.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CargaApple(size = 24.dp, strokeWidth = 2.5.dp, color = EstiloApple.acento)
                        }
                    }

                    uiState.clientes.isEmpty() -> {
                        VacioDirectorio(
                            esBusqueda = false,
                            titulo = "Todavía no hay clientes",
                            detalle = "Registra un cliente con el botón superior o se guardarán solos al cobrar con DNI/RUC en caja.",
                            textoAccion = if (onNuevoCliente != null) "Registrar primer cliente" else null,
                            onAccion = { onNuevoCliente?.invoke() },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    uiState.clientesFiltrados.isEmpty() -> {
                        VacioDirectorio(
                            esBusqueda = true,
                            titulo = "Sin coincidencias",
                            detalle = "Ningún cliente coincide con \"${uiState.filtroTexto}\" o el filtro actual.",
                            textoAccion = "Limpiar filtros",
                            onAccion = {
                                onBuscar("")
                                onFiltroTipo("TODOS")
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    else -> {
                        LazyColumn(
                            flingBehavior = recuerdoFlingAppleSuave(),
                            contentPadding = PaddingValues(vertical = 6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.clientesFiltrados, key = { it.id }) { cliente ->
                                FilaClienteCompacta(
                                    cliente = cliente,
                                    mostrarPuntos = mostrarPuntosLista,
                                    esSeleccionado = uiState.clienteSeleccionado?.id == cliente.id,
                                    onClick = { onSeleccionarCliente(cliente) }
                                )
                            }
                        }
                    }
                }
            }

            // ── Pie informativo discreto: se repliega al abrir teclado Viora ──
            val tecladoVioraVisible = LocalVioraKeyboardController.current?.visible == true
            AnimatedVisibility(
                visible = !tecladoVioraVisible,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EstiloApple.fondoCabeceraPanel)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Users,
                            contentDescription = null,
                            tint = EstiloApple.textoMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Registra aquí o identifica DNI/RUC al cobrar en caja.",
                            color = EstiloApple.textoSecundario,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentoFiltroCliente(
    etiqueta: String,
    conteo: Int,
    activo: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fondo by animateColorAsState(
        targetValue = if (activo) EstiloApple.segmentoActivo else Color.Transparent,
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "fondo_filtro_cliente"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fondo)
            .then(
                if (activo) Modifier.border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(8.dp))
                else Modifier
            )
            .toqueApple(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextoAutoAjustable(
            text = "$etiqueta · $conteo",
            color = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            tamanoMinimoSp = 9.5f
        )
    }
}

@Composable
private fun FilaClienteCompacta(
    cliente: ClienteFarmacia,
    mostrarPuntos: Boolean,
    esSeleccionado: Boolean,
    onClick: () -> Unit
) {
    val fondo by animateColorAsState(
        targetValue = if (esSeleccionado) EstiloApple.acento.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = tween(durationMillis = 150),
        label = "fondoFilaCliente"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(fondo)
                .toqueApple(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AvatarCliente(
                cliente = cliente,
                esSeleccionado = esSeleccionado
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = cliente.nombre.ifBlank { "Cliente sin nombre" },
                    color = EstiloApple.textoTitulo,
                    fontSize = 14.sp,
                    fontWeight = if (esSeleccionado) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val subtitulo = buildString {
                    append(cliente.tipoDocumento)
                    if (cliente.numeroDocumento.isNotBlank()) {
                        append(" ")
                        append(cliente.numeroDocumento)
                    }
                    if (cliente.telefono.isNotBlank()) {
                        append("  •  ")
                        append(cliente.telefono)
                    }
                }
                Text(
                    text = subtitulo,
                    color = EstiloApple.textoSecundario,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (mostrarPuntos) {
                    Text(
                        text = "${cliente.puntos} pts",
                        color = if (cliente.puntos > 0L) EstiloApple.verde else EstiloApple.textoMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                } else if (cliente.fechaMs > 0L) {
                    Text(
                        text = fechaRegistro(cliente.fechaMs),
                        color = EstiloApple.textoMuted,
                        fontSize = 11.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
                Icon(
                    imageVector = FeatherIcons.ChevronRight,
                    contentDescription = null,
                    tint = if (esSeleccionado) EstiloApple.acento else EstiloApple.textoMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        HorizontalDivider(
            color = EstiloApple.bordeSubbloque,
            thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun AvatarCliente(
    cliente: ClienteFarmacia,
    esSeleccionado: Boolean
) {
    val iniciales = remember(cliente.nombre) { inicialesCliente(cliente.nombre) }
    val colorBase = if (cliente.esRuc) EstiloApple.verde else EstiloApple.acento

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        colorBase.copy(alpha = if (esSeleccionado) 0.24f else 0.16f),
                        colorBase.copy(alpha = if (esSeleccionado) 0.12f else 0.06f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = iniciales,
            color = colorBase,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun VacioDirectorio(
    esBusqueda: Boolean,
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
            modifier = Modifier.padding(horizontal = 24.dp),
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
                    imageVector = if (esBusqueda) FeatherIcons.Search else FeatherIcons.Users,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
                textAlign = TextAlign.Center
            )
            if (textoAccion != null) {
                BotonPastilla(
                    texto = textoAccion,
                    onClick = onAccion,
                    principal = true,
                    modifier = Modifier.height(40.dp)
                )
            }
        }
    }
}

private val fmtHoraCliente = ThreadLocal.withInitial { SimpleDateFormat("HH:mm", Locale.getDefault()) }
private val fmtFechaCliente = ThreadLocal.withInitial { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

private fun fechaRegistro(fechaMs: Long): String {
    val cal = java.util.Calendar.getInstance()
    val anioHoy = cal.get(java.util.Calendar.YEAR)
    val diaHoy = cal.get(java.util.Calendar.DAY_OF_YEAR)
    cal.timeInMillis = fechaMs
    val anio = cal.get(java.util.Calendar.YEAR)
    val dia = cal.get(java.util.Calendar.DAY_OF_YEAR)
    val fecha = Date(fechaMs)
    val hora = fmtHoraCliente.get()?.format(fecha).orEmpty()
    return when {
        anio == anioHoy && dia == diaHoy -> "Hoy $hora"
        anio == anioHoy && dia == diaHoy - 1 -> "Ayer"
        else -> fmtFechaCliente.get()?.format(fecha).orEmpty()
    }
}
