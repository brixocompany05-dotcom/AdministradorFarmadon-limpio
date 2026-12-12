package com.app.administradorfarmadon.inventario.traslados.ui.componentes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorSegmentadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.traslados.logica.TrasladosReglas
import com.app.administradorfarmadon.inventario.traslados.modelo.EstadoTraslado
import com.app.administradorfarmadon.inventario.traslados.modelo.ItemTraslado
import com.app.administradorfarmadon.inventario.traslados.modelo.TrasladoSucursal
import compose.icons.FeatherIcons
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Circle
import compose.icons.feathericons.RotateCcw
import compose.icons.feathericons.Trash2
import compose.icons.feathericons.Truck
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class FiltroHistorialTraslado(val etiqueta: String) {
    TODOS("Todos"),
    EN_TRANSITO("En tránsito"),
    COMPLETADOS("Completados")
}

/**
 * Listado moderno Apple HIG + M3E para las pestañas «Recibir» e «Historial».
 *
 * Usa tarjetas de una sola capa (cero Card-inside-Card), estados mediante punto
 * semántico de `7.dp`, cifras tabulares (`tnum`), checklist táctil en recepción
 * y confirmación de seguridad antes de anular un traslado en curso.
 */
@Composable
internal fun PanelListaTraslados(
    traslados: List<TrasladoSucursal>,
    cargando: Boolean,
    sucursalActualId: String,
    mensajeVacio: String,
    esHistorial: Boolean,
    recibiendoId: String?,
    anulandoId: String?,
    onConfirmarRecepcion: ((String) -> Unit)?,
    onAnularTraslado: ((String, Boolean) -> Unit)?,
    modifier: Modifier = Modifier
) {
    var filtroHistorial by remember { mutableStateOf(FiltroHistorialTraslado.TODOS) }
    val listaVisible = remember(traslados, esHistorial, filtroHistorial) {
        if (!esHistorial) {
            traslados
        } else {
            when (filtroHistorial) {
                FiltroHistorialTraslado.TODOS -> traslados
                FiltroHistorialTraslado.EN_TRANSITO ->
                    traslados.filter { it.estado == EstadoTraslado.EN_TRANSITO }
                FiltroHistorialTraslado.COMPLETADOS ->
                    traslados.filter { it.estado != EstadoTraslado.EN_TRANSITO }
            }
        }
    }

    if (cargando && traslados.isEmpty()) {
        SkeletonListaTraslados(modifier = modifier)
        return
    }

    if (traslados.isEmpty()) {
        EstadoVacioTraslados(mensaje = mensajeVacio, modifier = modifier)
        return
    }

    val fmtFecha = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (esHistorial && traslados.size > 1) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1040.dp)
            ) {
                SelectorSegmentadoApple(
                    opciones = FiltroHistorialTraslado.entries.map { it to it.etiqueta },
                    seleccionado = filtroHistorial,
                    onSeleccionar = { filtroHistorial = it },
                    modifier = Modifier.widthIn(max = 420.dp)
                )
            }
        }

        if (listaVisible.isEmpty()) {
            EstadoVacioTraslados(
                mensaje = "No hay traslados en esta categoría.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 1040.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = listaVisible,
                    key = { it.id },
                    contentType = { "tarjeta_traslado" }
                ) { traslado ->
                    TarjetaTrasladoModerna(
                        traslado = traslado,
                        sucursalActualId = sucursalActualId,
                        formatoFecha = fmtFecha,
                        recibiendoId = recibiendoId,
                        anulandoId = anulandoId,
                        onConfirmarRecepcion = onConfirmarRecepcion,
                        onAnularTraslado = onAnularTraslado
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaTrasladoModerna(
    traslado: TrasladoSucursal,
    sucursalActualId: String,
    formatoFecha: SimpleDateFormat,
    recibiendoId: String?,
    anulandoId: String?,
    onConfirmarRecepcion: ((String) -> Unit)?,
    onAnularTraslado: ((String, Boolean) -> Unit)?
) {
    val enTransito = traslado.estado == EstadoTraslado.EN_TRANSITO
    val totalUnidades = remember(traslado.items) { traslado.items.sumOf { it.cantidad } }
    var verificados by remember(traslado.id) { mutableStateOf(emptySet<Int>()) }
    var confirmandoAnulacion by remember(traslado.id) { mutableStateOf(false) }
    val todosVerificados = traslado.items.isNotEmpty() && verificados.size == traslado.items.size

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Cabecera: ruta + resumen + estado en punto de 7dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${traslado.sucursalOrigenNombre} → ${traslado.sucursalDestinoNombre}",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${traslado.items.size} ${if (traslado.items.size == 1) "producto" else "productos"} · ${TrasladosReglas.formatearCantidad(totalUnidades)} unid.",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoSecundario
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))
                EstadoPuntoTraslado(estado = traslado.estado)
            }

            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

            // 2. Lista de ítems (con checklist si está por recibir)
            if (enTransito && onConfirmarRecepcion != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${verificados.size} de ${traslado.items.size} verificados",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (todosVerificados) EstiloApple.verde else EstiloApple.textoSecundario
                    )
                    Text(
                        text = if (todosVerificados) "Desmarcar todo" else "Marcar todo",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.acento,
                        modifier = Modifier
                            .clip(CircleShape)
                            .toqueApple {
                                verificados = if (todosVerificados) emptySet() else traslado.items.indices.toSet()
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    traslado.items.forEachIndexed { idx, item ->
                        if (idx > 0) {
                            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                        }
                        val marcado = idx in verificados
                        FilaItemRecepcionChecklist(
                            item = item,
                            marcado = marcado,
                            onToggle = {
                                verificados = if (marcado) verificados - idx else verificados + idx
                            }
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    traslado.items.forEachIndexed { idx, item ->
                        if (idx > 0) {
                            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                        }
                        FilaItemTrasladoSoloLectura(item = item)
                    }
                }
            }

            if (traslado.nota.isNotBlank()) {
                Text(
                    text = "Nota: ${traslado.nota}",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.textoSecundario
                )
            }

            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

            // 3. Pie: autor, fecha y zona dedicada de acciones
            val fechaTxt = remember(traslado.creadoEnMs) {
                if (traslado.creadoEnMs > 0) formatoFecha.format(Date(traslado.creadoEnMs)) else ""
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = listOf(traslado.creadoPor, fechaTxt)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoMuted,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (enTransito && onConfirmarRecepcion != null) {
                    val cargandoEste = recibiendoId == traslado.id
                    val ocupado = recibiendoId != null || anulandoId != null
                    BotonPastilla(
                        texto = when {
                            cargandoEste -> "Confirmando…"
                            todosVerificados -> "Confirmar recepción"
                            else -> "Verifica los ítems"
                        },
                        icono = FeatherIcons.CheckCircle,
                        colorFondo = if (todosVerificados || cargandoEste) EstiloApple.verde else null,
                        habilitado = !ocupado && todosVerificados,
                        cargando = cargandoEste,
                        onClick = { onConfirmarRecepcion(traslado.id) },
                        modifier = Modifier.bounceClick()
                    )
                } else if (enTransito && traslado.sucursalOrigenId == sucursalActualId && onAnularTraslado != null) {
                    val anulandoEste = anulandoId == traslado.id
                    val ocupado = recibiendoId != null || anulandoId != null
                    if (confirmandoAnulacion && !anulandoEste) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "¿Devolver stock a esta sede?",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = EstiloApple.textoSecundario
                            )
                            BotonPastilla(
                                texto = "Sí, anular",
                                colorFondo = EstiloApple.rojo,
                                habilitado = !ocupado,
                                onClick = {
                                    confirmandoAnulacion = false
                                    onAnularTraslado(traslado.id, false)
                                }
                            )
                            BotonPastilla(
                                texto = "Cancelar",
                                habilitado = !ocupado,
                                onClick = { confirmandoAnulacion = false }
                            )
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BotonPastilla(
                                texto = if (anulandoEste) "Procesando…" else "Corregir",
                                icono = FeatherIcons.RotateCcw,
                                destacado = true,
                                habilitado = !ocupado,
                                cargando = anulandoEste,
                                onClick = { onAnularTraslado(traslado.id, true) }
                            )
                            BotonPastilla(
                                texto = "Anular",
                                icono = FeatherIcons.Trash2,
                                colorTexto = EstiloApple.rojo,
                                habilitado = !ocupado,
                                onClick = { confirmandoAnulacion = true }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EstadoPuntoTraslado(estado: EstadoTraslado) {
    val (etiqueta, colorPunto) = when (estado) {
        EstadoTraslado.EN_TRANSITO -> "En tránsito" to EstiloApple.ambar
        EstadoTraslado.RECIBIDO -> "Recibido" to EstiloApple.verde
        EstadoTraslado.ANULADO -> "Anulado" to EstiloApple.rojo
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(colorPunto)
        )
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = EstiloApple.textoSecundario
        )
    }
}

@Composable
private fun FilaItemRecepcionChecklist(
    item: ItemTraslado,
    marcado: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toqueApple(onClick = onToggle)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (marcado) FeatherIcons.CheckCircle else FeatherIcons.Circle,
            contentDescription = null,
            tint = if (marcado) EstiloApple.verde else EstiloApple.textoMuted,
            modifier = Modifier.size(18.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.nombreProducto,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.5.sp,
                    fontWeight = if (marcado) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val venceTxt = if (item.fechaVencimiento.isNotBlank()) " · Vence ${item.fechaVencimiento}" else ""
            Text(
                text = "Lote ${item.loteNumero}$venceTxt",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = EstiloApple.textoSecundario
            )
        }
        Text(
            text = "${TrasladosReglas.formatearCantidad(item.cantidad)} ${item.empaque.ifBlank { "und" }}",
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = EstiloApple.textoTitulo
        )
    }
}

@Composable
private fun FilaItemTrasladoSoloLectura(item: ItemTraslado) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.nombreProducto,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val venceTxt = if (item.fechaVencimiento.isNotBlank()) " · Vence ${item.fechaVencimiento}" else ""
            Text(
                text = "Lote ${item.loteNumero}$venceTxt",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = EstiloApple.textoSecundario
            )
        }
        Text(
            text = "${TrasladosReglas.formatearCantidad(item.cantidad)} ${item.empaque.ifBlank { "und" }}",
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = EstiloApple.textoTitulo
        )
    }
}

@Composable
private fun SkeletonListaTraslados(modifier: Modifier = Modifier) {
    val transicion = rememberInfiniteTransition(label = "skeletonTraslados")
    val alphaAnim by transicion.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alphaSkeletonTraslados"
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        repeat(3) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1040.dp)
                    .graphicsLayer { alpha = alphaAnim }
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.42f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(EstiloApple.fondoPista)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(EstiloApple.fondoPista)
                    )
                }
            }
        }
    }
}

@Composable
private fun EstadoVacioTraslados(
    mensaje: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(EstiloApple.fondoTarjeta)
                    .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.Truck,
                    contentDescription = null,
                    tint = EstiloApple.textoMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = mensaje,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp),
                color = EstiloApple.textoSecundario,
                textAlign = TextAlign.Center
            )
        }
    }
}
