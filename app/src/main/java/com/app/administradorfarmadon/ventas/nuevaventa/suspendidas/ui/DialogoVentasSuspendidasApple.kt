package com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.ui

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.util.TiempoHumanoUtils
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.VentaSuspendida
import java.util.Locale

/**
 * Modal Master-Detail iPadOS de Alta Fidelidad Apple para Ventas en Pausa (Ventas Suspendidas).
 *
 * Principios de Diseño Apple Aplicados:
 * - Cero aplastamiento: Alturas mínimas táctiles de 44dp para botones de acción y holguras suaves.
 * - Transición fluida AnimatedContent entre ventas seleccionadas en el detalle.
 * - Animación sutil de color en selección de tarjetas de la lista izquierda.
 * - Tipografía Apple con jerarquía estricta, números tabulares y contraste honesto.
 * - Buscador en tiempo real integrado y semáforo de tiempo transcurrido.
 */
@Composable
fun DialogoVentasSuspendidasApple(
    ventas: List<VentaSuspendida>,
    simboloMoneda: String,
    descartandoVentaId: String?,
    reanudandoVentaId: String?,
    suspendiendoVenta: Boolean,
    onCerrar: () -> Unit,
    onEliminar: (String) -> Unit,
    onReanudar: (VentaSuspendida) -> Unit
) {
    val operacionEnCurso = reanudandoVentaId != null || descartandoVentaId != null || suspendiendoVenta

    var queryBusqueda by remember { mutableStateOf("") }
    var ventaSeleccionadaId by remember(ventas) {
        mutableStateOf(ventas.firstOrNull()?.id ?: "")
    }

    // Filtrado en vivo de ventas
    val ventasFiltradas = remember(ventas, queryBusqueda) {
        if (queryBusqueda.isBlank()) {
            ventas
        } else {
            val q = queryBusqueda.trim().lowercase(Locale.ROOT)
            ventas.filter { v ->
                v.nota.lowercase(Locale.ROOT).contains(q) ||
                    v.cliente.nombre.lowercase(Locale.ROOT).contains(q) ||
                    v.cliente.numeroDocumento.lowercase(Locale.ROOT).contains(q) ||
                    v.creadoPorNombre.lowercase(Locale.ROOT).contains(q) ||
                    v.items.any { it.nombreProducto.lowercase(Locale.ROOT).contains(q) }
            }
        }
    }

    val ventaActual = remember(ventasFiltradas, ventaSeleccionadaId) {
        ventasFiltradas.firstOrNull { it.id == ventaSeleccionadaId }
            ?: ventasFiltradas.firstOrNull()
            ?: ventas.firstOrNull()
    }

    Dialog(
        onDismissRequest = { if (!operacionEnCurso) onCerrar() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta.copy(alpha = 0.8f)),
            shadowElevation = 28.dp,
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Cabecera Apple con icono ámbar, título, píldora de conteo y botón cerrar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.ambar.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = null,
                            tint = EstiloApple.ambar,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Ventas en Pausa",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp
                                ),
                                color = EstiloApple.textoTitulo
                            )

                            Surface(
                                color = EstiloApple.fondoPista,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${ventas.size} ${if (ventas.size == 1) "venta" else "ventas"}",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EstiloApple.textoSecundario,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.5.dp)
                                )
                            }
                        }

                        Text(
                            text = "Previsualiza los productos y totales de cada cliente antes de reanudar la venta en el mostrador.",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            ),
                            color = EstiloApple.textoSecundario,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    // Botón circular Apple para cerrar
                    IconButton(
                        onClick = onCerrar,
                        enabled = !operacionEnCurso,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f)
                )

                // Si no hay ventas en pausa
                if (ventas.isEmpty()) {
                    Surface(
                        color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PauseCircleOutline,
                                    contentDescription = null,
                                    tint = EstiloApple.textoMuted,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = "Sin ventas en pausa",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                text = "Cuando pauses una venta para atender a otro cliente, aparecerá aquí lista para retomarla.",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                ),
                                color = EstiloApple.textoSecundario,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    // Contenedor responsivo Master-Detail iPadOS
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val esTabletAmplia = maxWidth >= 640.dp

                        if (esTabletAmplia) {
                            // VISTA MASTER-DETAIL: 2 Paneles
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 450.dp, max = 520.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                // Panel Izquierdo: Lista de Pausas y Buscador (Master)
                                Column(
                                    modifier = Modifier
                                        .width(330.dp)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Buscador instantáneo Apple
                                    Surface(
                                        color = EstiloApple.fondoPista,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().height(42.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = null,
                                                tint = EstiloApple.textoMuted,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            val estadoQuery = rememberTextoSincronizado(queryBusqueda) { queryBusqueda = it }
                                            BasicTextFieldAutoAjustable(
                                                value = estadoQuery.value,
                                                onValueChange = { estadoQuery.onValueChange(it) },
                                                singleLine = true,
                                                textStyle = EstiloApple.cuerpo.copy(
                                                    fontSize = 13.sp,
                                                    color = EstiloApple.textoTitulo
                                                ),
                                                cursorBrush = SolidColor(EstiloApple.acento),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .vioraKeyboard(
                                                        idCampo = "pos_suspendidas_buscar",
                                                        etiqueta = "Buscar venta en pausa",
                                                        valorActual = estadoQuery.value.text,
                                                        modo = ModoTecladoViora.ALFANUMERICO,
                                                        placeholder = "Buscar cliente, nota o producto...",
                                                        alCambiarValor = { estadoQuery.onTextoDirecto(it) }
                                                    ),
                                                decorationBox = { innerTextField ->
                                                    if (queryBusqueda.isEmpty()) {
                                                        Text(
                                                            "Buscar cliente, nota o producto...",
                                                            style = EstiloApple.cuerpo.copy(
                                                                fontSize = 12.5.sp,
                                                                color = EstiloApple.textoMuted
                                                            )
                                                        )
                                                    }
                                                    innerTextField()
                                                }
                                            )
                                            if (queryBusqueda.isNotEmpty()) {
                                                IconButton(
                                                    onClick = { queryBusqueda = "" },
                                                    modifier = Modifier.size(22.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Limpiar",
                                                        tint = EstiloApple.textoMuted,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Lista de Pausas
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (ventasFiltradas.isEmpty()) {
                                            item {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 32.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        "Sin coincidencias para \"$queryBusqueda\"",
                                                        style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp),
                                                        color = EstiloApple.textoMuted
                                                    )
                                                }
                                            }
                                        } else {
                                            itemsIndexed(
                                                items = ventasFiltradas,
                                                key = { _, item -> item.id }
                                            ) { index, susp ->
                                                val esSeleccionada = ventaActual?.id == susp.id
                                                TarjetaPausaMaster(
                                                    venta = susp,
                                                    index = index,
                                                    esSeleccionada = esSeleccionada,
                                                    simboloMoneda = simboloMoneda,
                                                    onClick = { ventaSeleccionadaId = susp.id }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Separador vertical Apple
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(EstiloApple.bordeTarjeta.copy(alpha = 0.8f))
                                )

                                // Panel Derecho: Previsualización Detallada con Animación Fluida
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    AnimatedContent(
                                        targetState = ventaActual,
                                        transitionSpec = {
                                            (fadeIn(animationSpec = tween(200)) + scaleIn(initialScale = 0.985f, animationSpec = tween(200)))
                                                .togetherWith(fadeOut(animationSpec = tween(140)))
                                        },
                                        label = "transicionDetallePausa"
                                    ) { targetVenta ->
                                        if (targetVenta != null) {
                                            PanelDetallePrevisualizacion(
                                                venta = targetVenta,
                                                simboloMoneda = simboloMoneda,
                                                descartandoVentaId = descartandoVentaId,
                                                reanudandoVentaId = reanudandoVentaId,
                                                operacionEnCurso = operacionEnCurso,
                                                onEliminar = onEliminar,
                                                onReanudar = onReanudar
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "Selecciona una venta para ver sus detalles",
                                                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                                                    color = EstiloApple.textoMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // VISTA COLUMNA ÚNICA (Dispositivos estrechos o rotación vertical)
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 500.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(
                                    items = ventasFiltradas,
                                    key = { _, item -> item.id }
                                ) { index, susp ->
                                    val esSeleccionada = ventaActual?.id == susp.id
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateContentSize()
                                    ) {
                                        TarjetaPausaMaster(
                                            venta = susp,
                                            index = index,
                                            esSeleccionada = esSeleccionada,
                                            simboloMoneda = simboloMoneda,
                                            onClick = {
                                                ventaSeleccionadaId = if (esSeleccionada) "" else susp.id
                                            }
                                        )

                                        if (esSeleccionada) {
                                            Spacer(Modifier.height(10.dp))
                                            Surface(
                                                color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(16.dp),
                                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                PanelDetallePrevisualizacion(
                                                    venta = susp,
                                                    simboloMoneda = simboloMoneda,
                                                    descartandoVentaId = descartandoVentaId,
                                                    reanudandoVentaId = reanudandoVentaId,
                                                    operacionEnCurso = operacionEnCurso,
                                                    onEliminar = onEliminar,
                                                    onReanudar = onReanudar
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * Tarjeta compacta para la lista izquierda (Master) con animaciones suaves de selección.
 */
@Composable
private fun TarjetaPausaMaster(
    venta: VentaSuspendida,
    index: Int,
    esSeleccionada: Boolean,
    simboloMoneda: String,
    onClick: () -> Unit
) {
    val titulo = remember(venta) {
        if (venta.nota.isNotBlank()) {
            venta.nota
        } else if (!ClienteDeVenta.esNombreGenerico(venta.cliente.nombre)) {
            venta.cliente.nombre
        } else {
            "Pausa ${index + 1}"
        }
    }

    val previewProductos = remember(venta.items) {
        val textoItems = venta.items.take(2).joinToString(", ") { item ->
            "${item.nombreProducto} (${item.cantidad})"
        }
        if (venta.items.size > 2) "$textoItems (+${venta.items.size - 2} más)" else textoItems
    }

    val minutosTranscurridos = remember(venta.fechaMs) {
        val diffMs = (System.currentTimeMillis() - venta.fechaMs).coerceAtLeast(0)
        (diffMs / 60000L).toInt()
    }

    val colorSemaforo = if (minutosTranscurridos < 6) EstiloApple.verde else EstiloApple.ambar

    val colorBordeAnimado by animateColorAsState(
        targetValue = if (esSeleccionada) EstiloApple.acento else EstiloApple.bordeTarjeta.copy(alpha = 0.8f),
        animationSpec = tween(200),
        label = "colorBordeTarjetaPausa"
    )

    val colorFondoAnimado by animateColorAsState(
        targetValue = if (esSeleccionada) EstiloApple.fondoTarjeta else EstiloApple.fondoPista.copy(alpha = 0.5f),
        animationSpec = tween(200),
        label = "colorFondoTarjetaPausa"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = colorFondoAnimado,
        border = BorderStroke(
            width = if (esSeleccionada) 1.5.dp else 0.5.dp,
            color = colorBordeAnimado
        ),
        shadowElevation = if (esSeleccionada) 4.dp else 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Fila superior: Título y Total
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (esSeleccionada) EstiloApple.acento else EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", venta.total)}",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = EstiloApple.textoTitulo
                )
            }

            // Metadatos con semáforo
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colorSemaforo)
                )

                Text(
                    text = "${TiempoHumanoUtils.formatearCorto(venta.fechaMs)} · ${venta.creadoPorNombre} · ${venta.items.size} prod.",
                    style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp),
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Snippet de productos
            if (previewProductos.isNotBlank()) {
                Text(
                    text = previewProductos,
                    style = EstiloApple.cuerpo.copy(fontSize = 11.sp),
                    color = EstiloApple.textoMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Ficha de Previsualización en Vivo de la venta pausada seleccionada (Detail) con botones desahogados.
 */
@Composable
private fun PanelDetallePrevisualizacion(
    venta: VentaSuspendida,
    simboloMoneda: String,
    descartandoVentaId: String?,
    reanudandoVentaId: String?,
    operacionEnCurso: Boolean,
    onEliminar: (String) -> Unit,
    onReanudar: (VentaSuspendida) -> Unit
) {
    val estaBorrandoEste = descartandoVentaId == venta.id
    val estaReanudandoEste = reanudandoVentaId == venta.id

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabecera del detalle: Cliente y Total destacado
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val nombreCliente = if (!ClienteDeVenta.esNombreGenerico(venta.cliente.nombre)) {
                    venta.cliente.nombre
                } else {
                    "Cliente General"
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = nombreCliente,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = EstiloApple.textoTitulo
                    )

                    if (venta.cliente.numeroDocumento.isNotBlank()) {
                        Text(
                            text = "(${venta.cliente.tipoDocumento}: ${venta.cliente.numeroDocumento})",
                            style = EstiloApple.cuerpo.copy(fontSize = 12.sp),
                            color = EstiloApple.textoSecundario
                        )
                    }
                }

                Text(
                    text = "Pausada ${TiempoHumanoUtils.formatearCorto(venta.fechaMs)} · Cajero: ${venta.creadoPorNombre}",
                    style = EstiloApple.cuerpo.copy(fontSize = 12.sp),
                    color = EstiloApple.textoSecundario,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Text(
                text = "$simboloMoneda ${String.format(Locale.US, "%.2f", venta.total)}",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black
                ),
                color = EstiloApple.acento
            )
        }

        // Callout si tiene nota escrita
        if (venta.nota.isNotBlank()) {
            Surface(
                color = EstiloApple.ambar.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = null,
                        tint = EstiloApple.ambar,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Nota: ${venta.nota}",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.textoTitulo
                    )
                }
            }
        }

        // Tabla de Productos Desglosados con holgura
        Text(
            text = "PRODUCTOS EN ESTA VENTA (${venta.items.size})",
            style = EstiloApple.cuerpo.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            ),
            color = EstiloApple.textoMuted
        )

        Surface(
            color = EstiloApple.fondoPista.copy(alpha = 0.45f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 215.dp)
            ) {
                itemsIndexed(venta.items) { idx, item ->
                    FilaItemPrevisualizacion(item = item, simboloMoneda = simboloMoneda)
                    if (idx < venta.items.size - 1) {
                        HorizontalDivider(
                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                            thickness = 0.5.dp
                        )
                    }
                }
            }
        }

        // Resumen financiero
        Surface(
            color = EstiloApple.fondoPista.copy(alpha = 0.6f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Subtotal:", style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp), color = EstiloApple.textoSecundario)
                    Text("$simboloMoneda ${String.format(Locale.US, "%.2f", venta.subtotal)}", style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp), color = EstiloApple.textoTitulo)
                }

                if (venta.descuento > 0.0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Descuento:", style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp), color = EstiloApple.verde)
                        Text("- $simboloMoneda ${String.format(Locale.US, "%.2f", venta.descuento)}", style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp), color = EstiloApple.verde)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Total a cobrar al reanudar:",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                        color = EstiloApple.textoTitulo
                    )
                    Text(
                        "$simboloMoneda ${String.format(Locale.US, "%.2f", venta.total)}",
                        style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.Black),
                        color = EstiloApple.acento
                    )
                }
            }
        }

        // Botones de acción inferior desahogados (Cero aplastamiento, estándar táctil Apple 44dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { onEliminar(venta.id) },
                enabled = !operacionEnCurso,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (operacionEnCurso) Color.Transparent else EstiloApple.rojo.copy(alpha = 0.35f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (estaBorrandoEste) EstiloApple.rojo.copy(alpha = 0.08f) else Color.Transparent,
                    contentColor = EstiloApple.rojo
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier.height(44.dp)
            ) {
                if (estaBorrandoEste) {
                    CargaApple(
                        size = 15.dp,
                        strokeWidth = 2.dp,
                        color = EstiloApple.rojo
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Borrando...",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (operacionEnCurso) EstiloApple.textoMuted else EstiloApple.rojo
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Eliminar pausa",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = { onReanudar(venta) },
                enabled = !operacionEnCurso,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EstiloApple.acento,
                    contentColor = Color.White,
                    disabledContainerColor = if (estaReanudandoEste) EstiloApple.acento else EstiloApple.fondoPista,
                    disabledContentColor = if (estaReanudandoEste) Color.White else EstiloApple.textoMuted
                ),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
                modifier = Modifier.height(44.dp)
            ) {
                if (estaReanudandoEste) {
                    CargaApple(
                        size = 15.dp,
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Reanudando...",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                        tint = Color.White
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "Reanudar en el mostrador",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Fila de un producto individual dentro de la previsualización del ticket con tipografía limpia y sin recortes.
 */
@Composable
private fun FilaItemPrevisualizacion(
    item: ItemVenta,
    simboloMoneda: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.nombreProducto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                if (item.presentacionNombre.isNotBlank()) {
                    Text(
                        text = item.presentacionNombre,
                        style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp),
                        color = EstiloApple.textoSecundario
                    )
                }

                if (item.requiereReceta) {
                    Surface(
                        color = EstiloApple.rojo.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "Receta",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.rojo,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        // Cantidad x Precio unitario
        Text(
            text = "${item.cantidad} x $simboloMoneda ${String.format(Locale.US, "%.2f", item.precioUnitario)}",
            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp),
            color = EstiloApple.textoSecundario
        )

        Spacer(Modifier.width(16.dp))

        // Subtotal de la línea
        Text(
            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", item.subtotal)}",
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            ),
            color = EstiloApple.textoTitulo
        )
    }
}

/**
 * Modal Alert Apple de confirmación destructiva al eliminar una venta en pausa con botones de 44dp.
 */
@Composable
fun DialogoConfirmarEliminarSuspendidaApple(
    ventaSuspendida: VentaSuspendida?,
    simboloMoneda: String,
    estaEliminando: Boolean,
    onCancelar: () -> Unit,
    onConfirmarEliminar: () -> Unit
) {
    Dialog(
        onDismissRequest = { if (!estaEliminando) onCancelar() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta.copy(alpha = 0.8f)),
            shadowElevation = 24.dp,
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Avatar rojo de advertencia Apple
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.rojo.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "¿Eliminar venta en pausa?",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp
                        ),
                        color = EstiloApple.textoTitulo,
                        textAlign = TextAlign.Center
                    )

                    val detalle = if (ventaSuspendida != null) {
                        val nombre = if (ventaSuspendida.nota.isNotBlank()) "\"${ventaSuspendida.nota}\"" else "Venta pausada"
                        "$nombre por $simboloMoneda ${String.format(Locale.US, "%.2f", ventaSuspendida.total)}. Sus productos volverán al estante."
                    } else {
                        "Esta venta en pausa se eliminará y sus productos volverán al estante."
                    }

                    Text(
                        text = detalle,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp
                        ),
                        color = EstiloApple.textoSecundario,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(4.dp))

                // Botones Apple desahogados (44dp de altura, estándar ergonómico)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancelar,
                        enabled = !estaEliminando,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = EstiloApple.textoTitulo
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(
                            "Conservar",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }

                    Button(
                        onClick = onConfirmarEliminar,
                        enabled = !estaEliminando,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EstiloApple.rojo,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        if (estaEliminando) {
                            CargaApple(
                                size = 16.dp,
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Text(
                                "Eliminar",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
