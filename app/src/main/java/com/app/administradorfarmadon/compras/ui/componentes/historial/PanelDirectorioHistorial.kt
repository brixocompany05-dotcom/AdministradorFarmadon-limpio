package com.app.administradorfarmadon.compras.ui.componentes.historial

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.calcularTotalesDetalleOrden
import com.app.administradorfarmadon.compras.logica.fechaVisiblePedido
import com.app.administradorfarmadon.compras.logica.montoPrincipalHistorial
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compras.ui.componentes.comun.NOMBRES_MESES
import com.app.administradorfarmadon.compras.ui.componentes.comun.PopoverMesComprasPadre
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.Calendar
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.FileText
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.Search
import compose.icons.feathericons.X
import java.util.Locale

private const val FACTOR_INERCIA_HISTORIAL = 0.42f
private const val VELOCIDAD_MAXIMA_INERCIA_HISTORIAL = 3000f

/**
 * Inercia suave y controlada para el historial de órdenes (`12-cerebro-diseno` §R34).
 */
@Composable
fun recordarFlingHistorialControlado(): FlingBehavior {
    val base = ScrollableDefaults.flingBehavior()
    return remember(base) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val velocidad = (initialVelocity * FACTOR_INERCIA_HISTORIAL)
                    .coerceIn(-VELOCIDAD_MAXIMA_INERCIA_HISTORIAL, VELOCIDAD_MAXIMA_INERCIA_HISTORIAL)
                return with(base) { performFling(velocidad) }
            }
        }
    }
}

/**
 * Historial de Compras a ancho completo bajo Apple Expressive UI + Material 3 Expressive:
 * 1. Franja superior horizontal de resumen (`Compras del mes`, `Órdenes recibidas`, `Con ajuste`)
 *    + cápsula de mes (`< 📅 Noviembre 2026 >`) + botón circular de refresco.
 * 2. Tarjeta principal con toolbar (`Todos | Recibidos | Ajuste | Cancelados` + buscador píldora),
 *    tabla espaciosa (Orden, Proveedor, Fecha, Comprobante, Estado, Total) y estado vacío limpio.
 */
@Composable
fun PanelDirectorioHistorial(
    pedidosFiltrados: List<PedidoCompra>,
    pedidosBaseMetricas: List<PedidoCompra> = pedidosFiltrados,
    totalPedidosHistorial: Int,
    cargandoMes: Boolean = false,
    errorMes: String? = null,
    horaConsultaMesMs: Long? = null,
    pedidoSeleccionadoId: String?,
    onSeleccionarPedido: (String) -> Unit,
    filtroEstado: String,
    onCambiarFiltroEstado: (String) -> Unit,
    conteosEstado: Map<String, Int>,
    mesSeleccionado: Int,
    anioSeleccionado: Int,
    onAbrirSelectorMes: () -> Unit = {},
    onCambiarMes: ((anio: Int, mes: Int) -> Unit)? = null,
    onActualizarMes: () -> Unit,
    busquedaActiva: Boolean,
    busquedaQuery: String = "",
    onBusquedaChange: (String) -> Unit = {},
    cargandoBusqueda: Boolean = false,
    errorBusqueda: String? = null,
    onReintentarBusqueda: () -> Unit = {},
    onLimpiarBusqueda: () -> Unit = {},
    simboloMoneda: String,
    cargando: Boolean,
    errorEscucha: String?,
    onReintentar: () -> Unit,
    hayMas: Boolean = false,
    totalMes: Int? = null,
    cargadosMes: Int = 0,
    cargandoMas: Boolean = false,
    errorMas: String? = null,
    onCargarMas: () -> Unit = {},
    s: MedidaAdaptativa,
    estadoLista: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val nombreMes = NOMBRES_MESES[mesSeleccionado]
    val nombreMesAnio = "$nombreMes $anioSeleccionado"
    val busquedaCorta = busquedaActiva && busquedaQuery.trim().length < 2
    val focoBusqueda = LocalFocusManager.current
    var popoverMesAbierto by remember { mutableStateOf(false) }

    val montoTotalMes = remember(pedidosBaseMetricas) {
        pedidosBaseMetricas
            .filter { it.estado != "CANCELADO" }
            .sumOf { pedido ->
                val totales = calcularTotalesDetalleOrden(pedido)
                montoPrincipalHistorial(pedido, totales).monto ?: 0.0
            }
    }
    val cantRecibidos = (conteosEstado["RECIBIDOS"] ?: 0) + (conteosEstado["CON_AJUSTE"] ?: 0)
    val cantAjuste = conteosEstado["CON_AJUSTE"] ?: 0

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── 1. Franja superior horizontal de resumen + selector de mes ──
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = if (FDColors.isDark) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    MetricaResumenHistorial(
                        etiqueta = if (busquedaActiva) "En búsqueda" else "Compras del mes",
                        valor = if (cargando && pedidosBaseMetricas.isEmpty()) "—" else "$simboloMoneda ${String.format(Locale.US, "%,.2f", montoTotalMes)}"
                    )
                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .height(40.dp)
                            .background(EstiloApple.bordeTarjeta)
                    )
                    MetricaResumenHistorial(
                        etiqueta = "Órdenes recibidas",
                        valor = "$cantRecibidos",
                        colorPunto = EstiloApple.verde
                    )
                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .height(40.dp)
                            .background(EstiloApple.bordeTarjeta)
                    )
                    MetricaResumenHistorial(
                        etiqueta = "Con ajuste o diferencia",
                        valor = "$cantAjuste",
                        colorPunto = EstiloApple.ambar
                    )
                }

                // Controles de mes (< 📅 Noviembre 2026 >) + refrescar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box {
                        Surface(
                            color = EstiloApple.fondoPista.copy(alpha = 0.7f),
                            shape = CircleShape,
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = onCambiarMes != null) {
                                            val prevMes = if (mesSeleccionado == 0) 11 else mesSeleccionado - 1
                                            val prevAnio = if (mesSeleccionado == 0) anioSeleccionado - 1 else anioSeleccionado
                                            onCambiarMes?.invoke(prevAnio, prevMes)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.ChevronLeft,
                                        contentDescription = "Mes anterior",
                                        tint = EstiloApple.textoTitulo,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            if (onCambiarMes != null) popoverMesAbierto = true else onAbrirSelectorMes()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.Calendar,
                                        contentDescription = null,
                                        tint = EstiloApple.textoSecundario,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = nombreMesAnio,
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = EstiloApple.textoTitulo
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = onCambiarMes != null) {
                                            val nextMes = if (mesSeleccionado == 11) 0 else mesSeleccionado + 1
                                            val nextAnio = if (mesSeleccionado == 11) anioSeleccionado + 1 else anioSeleccionado
                                            onCambiarMes?.invoke(nextAnio, nextMes)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.ChevronRight,
                                        contentDescription = "Mes siguiente",
                                        tint = EstiloApple.textoTitulo,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (onCambiarMes != null) {
                            PopoverMesComprasPadre(
                                expandido = popoverMesAbierto,
                                onDismissRequest = { popoverMesAbierto = false },
                                anioInicial = anioSeleccionado,
                                mesInicial = mesSeleccionado + 1,
                                permitirMesesPasados = true,
                                permitirMesesFuturos = false,
                                onMesSeleccionado = { anio, mes1Indexed ->
                                    onCambiarMes(anio, mes1Indexed - 1)
                                    popoverMesAbierto = false
                                }
                            )
                        }
                    }

                    Surface(
                        color = EstiloApple.fondoPista.copy(alpha = 0.7f),
                        shape = CircleShape,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .bounceClick()
                            .toqueApple(enabled = !cargandoMes, onClick = onActualizarMes)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.RefreshCw,
                                contentDescription = "Actualizar historial",
                                tint = if (cargandoMes) EstiloApple.textoMuted else EstiloApple.textoSecundario,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // ── 2. Tarjeta principal a ancho completo (Toolbar + Tabla + Pie) ──
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = if (FDColors.isDark) 0.dp else 1.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Toolbar: Segmentado de estado + Buscador píldora
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SegmentosEstadoHistorialApple(
                        filtroEstado = filtroEstado,
                        conteosEstado = conteosEstado,
                        onCambiarFiltroEstado = onCambiarFiltroEstado
                    )

                    Surface(
                        modifier = Modifier
                            .width(310.dp)
                            .height(42.dp),
                        shape = CircleShape,
                        color = EstiloApple.fondoPista.copy(alpha = 0.7f),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Search,
                                contentDescription = null,
                                tint = EstiloApple.textoMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            val estadoTexto = rememberTextoSincronizado(busquedaQuery, onBusquedaChange)
                            val textoVisible = estadoTexto.value.text
                            BasicTextFieldAutoAjustable(
                                value = estadoTexto.value,
                                onValueChange = { estadoTexto.onValueChange(it) },
                                textStyle = EstiloApple.cuerpo.copy(
                                    fontSize = 13.5.sp,
                                    color = EstiloApple.textoTitulo
                                ),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .vioraKeyboard(
                                        idCampo = "dir_buscar_historial",
                                        etiqueta = "Buscar en historial",
                                        valorActual = textoVisible,
                                        modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                                        placeholder = "Buscar N° de orden, RUC o proveedor…",
                                        alCambiarValor = { estadoTexto.onTextoDirecto(it) }
                                    ),
                                decorationBox = { innerTextField ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (textoVisible.isEmpty()) {
                                            Text(
                                                text = "Buscar N° de orden, RUC o proveedor…",
                                                style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp),
                                                color = EstiloApple.textoMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                            if (busquedaQuery.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .toqueApple(enabled = true, onClick = {
                                            focoBusqueda.clearFocus()
                                            onLimpiarBusqueda()
                                        }),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.X,
                                        contentDescription = "Limpiar búsqueda",
                                        tint = EstiloApple.textoMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                // Cuerpo: Tabla espaciosa o Estado vacío
                if (pedidosFiltrados.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        EstadoVacioHistorial(
                            busquedaActiva = busquedaActiva,
                            busquedaCorta = busquedaCorta,
                            busquedaQuery = busquedaQuery,
                            cargandoBusqueda = cargandoBusqueda,
                            errorBusqueda = errorBusqueda,
                            onReintentarBusqueda = onReintentarBusqueda,
                            onLimpiarBusqueda = onLimpiarBusqueda,
                            cargando = cargando,
                            errorEscucha = errorEscucha,
                            onReintentar = onReintentar,
                            errorMes = errorMes,
                            onActualizarMes = onActualizarMes,
                            cargandoMes = cargandoMes,
                            horaConsultaMesMs = horaConsultaMesMs,
                            nombreMes = nombreMes,
                            anioSeleccionado = anioSeleccionado,
                            totalPedidosHistorial = totalPedidosHistorial,
                            filtroEstado = filtroEstado,
                            onCambiarFiltroEstado = onCambiarFiltroEstado
                        )
                    }
                } else {
                    val itemsHistorialUi = remember(pedidosFiltrados, simboloMoneda) {
                        pedidosFiltrados.associate { it.id to mapearItemHistorialUi(it, simboloMoneda) }
                    }

                    // Encabezado de tabla
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ORDEN", style = EstiloApple.tituloColumna, color = EstiloApple.textoMuted, modifier = Modifier.weight(0.15f))
                        Text("PROVEEDOR", style = EstiloApple.tituloColumna, color = EstiloApple.textoMuted, modifier = Modifier.weight(0.30f))
                        Text("FECHA", style = EstiloApple.tituloColumna, color = EstiloApple.textoMuted, modifier = Modifier.weight(0.12f))
                        Text("COMPROBANTE", style = EstiloApple.tituloColumna, color = EstiloApple.textoMuted, modifier = Modifier.weight(0.16f))
                        Text("ESTADO", style = EstiloApple.tituloColumna, color = EstiloApple.textoMuted, modifier = Modifier.weight(0.13f))
                        Text("TOTAL", style = EstiloApple.tituloColumna, color = EstiloApple.textoMuted, textAlign = TextAlign.End, modifier = Modifier.weight(0.11f))
                        Spacer(modifier = Modifier.width(28.dp))
                    }
                    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                    LazyColumn(
                        state = estadoLista,
                        flingBehavior = recordarFlingHistorialControlado(),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        itemsIndexed(pedidosFiltrados, key = { _, p -> p.id }) { index, pedido ->
                            val itemUi = itemsHistorialUi[pedido.id] ?: mapearItemHistorialUi(pedido, simboloMoneda)
                            val facturaTexto = remember(pedido) {
                                pedido.recepcionesFisicas
                                    .filter {
                                        it.numeroFactura.isNotBlank() &&
                                            !it.comprobanteAnulado &&
                                            !com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
                                                .esSinComprobante(it.numeroFactura)
                                    }
                                    .map { it.numeroFactura.trim().uppercase() }
                                    .distinct()
                                    .joinToString(", ")
                            }
                            FilaTablaHistorialApple(
                                pedido = pedido,
                                itemUi = itemUi,
                                facturaTexto = facturaTexto,
                                seleccionado = pedidoSeleccionadoId == pedido.id,
                                onClick = { onSeleccionarPedido(pedido.id) }
                            )
                            if (index < pedidosFiltrados.lastIndex) {
                                HorizontalDivider(
                                    color = EstiloApple.bordeTarjeta,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                // Pie de tabla limpio
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (busquedaActiva) {
                            "Mostrando ${pedidosFiltrados.size} resultados"
                        } else {
                            val totalTexto = totalMes?.let { " de $it" } ?: ""
                            "Mostrando ${pedidosFiltrados.size}$totalTexto órdenes · $nombreMesAnio"
                        },
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoSecundario
                    )

                    if (hayMas && !busquedaActiva) {
                        BotonPastilla(
                            texto = if (cargandoMas) "Cargando…" else "Cargar más",
                            onClick = onCargarMas,
                            habilitado = !cargandoMas
                        )
                    } else if (errorMas != null) {
                        Text(
                            text = errorMas,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.rojo
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricaResumenHistorial(
    etiqueta: String,
    valor: String,
    colorPunto: Color? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = EstiloApple.textoSecundario
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (colorPunto != null) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colorPunto)
                )
            }
            Text(
                text = valor,
                style = EstiloApple.cifra.copy(
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FilaTablaHistorialApple(
    pedido: PedidoCompra,
    itemUi: ItemHistorialUi,
    facturaTexto: String,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    val fecha = remember(pedido) { fechaVisiblePedido(pedido) }
    val fondo = if (seleccionado) EstiloApple.acento.copy(alpha = 0.08f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(fondo)
            .clickable { onClick() }
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = pedido.numeroOrden.ifBlank { "S/N" },
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = EstiloApple.textoTitulo,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.15f)
        )

        Column(
            modifier = Modifier
                .weight(0.30f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = itemUi.proveedorElegante,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (pedido.proveedorRuc.isNotBlank()) {
                Text(
                    text = "RUC ${pedido.proveedorRuc}",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                    color = EstiloApple.textoMuted,
                    maxLines = 1
                )
            }
        }

        Text(
            text = fecha.ifBlank { "—" },
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"),
            color = EstiloApple.textoSecundario,
            maxLines = 1,
            modifier = Modifier.weight(0.12f)
        )

        Box(modifier = Modifier.weight(0.16f)) {
            when {
                pedido.estado == "CANCELADO" -> Text(
                    text = "—",
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                    color = EstiloApple.textoMuted
                )
                facturaTexto.isNotBlank() -> Text(
                    text = facturaTexto,
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"),
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                else -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.FileText,
                        contentDescription = null,
                        tint = EstiloApple.ambar,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Sin factura",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        color = EstiloApple.ambar,
                        maxLines = 1
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(0.13f)) {
            Surface(
                color = itemUi.colorEstado.copy(alpha = 0.14f),
                shape = CircleShape
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(itemUi.colorEstado)
                    )
                    Text(
                        text = itemUi.estadoTexto,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = itemUi.colorEstado,
                        maxLines = 1
                    )
                }
            }
        }

        Text(
            text = itemUi.montoTexto,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = EstiloApple.textoTitulo,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(0.11f)
        )

        Box(
            modifier = Modifier.width(28.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Icon(
                imageVector = FeatherIcons.ChevronRight,
                contentDescription = "Ver detalle",
                tint = EstiloApple.textoMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SegmentosEstadoHistorialApple(
    filtroEstado: String,
    conteosEstado: Map<String, Int>,
    onCambiarFiltroEstado: (String) -> Unit
) {
    val conteoDesconocidos = conteosEstado["DESCONOCIDOS"] ?: 0
    val opciones = buildList {
        add(Triple("TODOS", "Todos", conteosEstado["TODOS"] ?: 0))
        add(Triple("RECIBIDOS", "Recibidos", conteosEstado["RECIBIDOS"] ?: 0))
        add(Triple("CON_AJUSTE", "Ajuste", conteosEstado["CON_AJUSTE"] ?: 0))
        add(Triple("CANCELADOS", "Cancelados", conteosEstado["CANCELADOS"] ?: 0))
        if (conteoDesconocidos > 0 || filtroEstado == "DESCONOCIDOS") {
            add(Triple("DESCONOCIDOS", "Revisar", conteoDesconocidos))
        }
    }

    Surface(
        color = EstiloApple.fondoPista.copy(alpha = 0.7f),
        shape = CircleShape,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            opciones.forEach { (clave, etiqueta, conteo) ->
                val seleccionado = filtroEstado == clave
                Surface(
                    onClick = { onCambiarFiltroEstado(clave) },
                    shape = RoundedCornerShape(13.dp),
                    color = if (seleccionado) EstiloApple.segmentoActivo else Color.Transparent,
                    shadowElevation = if (seleccionado && !FDColors.isDark) 1.dp else 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = etiqueta,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.5.sp,
                                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (seleccionado) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                            maxLines = 1
                        )
                        Text(
                            text = "$conteo",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (seleccionado) EstiloApple.acento else EstiloApple.textoMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EstadoVacioHistorial(
    busquedaActiva: Boolean,
    busquedaCorta: Boolean,
    busquedaQuery: String,
    cargandoBusqueda: Boolean,
    errorBusqueda: String?,
    onReintentarBusqueda: () -> Unit,
    onLimpiarBusqueda: () -> Unit,
    cargando: Boolean,
    errorEscucha: String?,
    onReintentar: () -> Unit,
    errorMes: String?,
    onActualizarMes: () -> Unit,
    cargandoMes: Boolean,
    horaConsultaMesMs: Long?,
    nombreMes: String,
    anioSeleccionado: Int,
    totalPedidosHistorial: Int,
    filtroEstado: String,
    onCambiarFiltroEstado: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            busquedaActiva && busquedaCorta -> MensajeVacio(
                icono = FeatherIcons.Search,
                titulo = "Sigue escribiendo",
                detalle = "Escribe al menos 2 caracteres para buscar por N° de orden, proveedor, RUC o comprobante."
            )
            busquedaActiva && cargandoBusqueda -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Buscando en el historial…",
                    style = EstiloApple.auxiliar.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    color = EstiloApple.textoSecundario
                )
                BotonPastilla(texto = "Cancelar búsqueda", onClick = onLimpiarBusqueda)
            }
            busquedaActiva && errorBusqueda != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(FeatherIcons.AlertTriangle, null, tint = EstiloApple.rojo, modifier = Modifier.size(32.dp))
                Text(
                    text = "No se pudo realizar la búsqueda",
                    style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.textoTitulo
                )
                Text(
                    text = errorBusqueda,
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                    color = EstiloApple.textoSecundario,
                    textAlign = TextAlign.Center
                )
                BotonPastilla(texto = "Reintentar", onClick = onReintentarBusqueda, principal = true)
            }
            busquedaActiva -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MensajeVacio(
                    icono = FeatherIcons.Search,
                    titulo = "Sin coincidencias",
                    detalle = "No hay órdenes para \"${busquedaQuery.trim()}\"."
                )
                BotonPastilla(texto = "Limpiar búsqueda", onClick = onLimpiarBusqueda)
            }
            cargando && totalPedidosHistorial == 0 -> Text(
                text = "Cargando historial…",
                style = EstiloApple.auxiliar.copy(fontSize = 14.sp),
                color = EstiloApple.textoSecundario
            )
            errorEscucha != null && totalPedidosHistorial == 0 -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(FeatherIcons.AlertTriangle, null, tint = EstiloApple.rojo, modifier = Modifier.size(32.dp))
                Text(
                    text = "No se pudo cargar el historial",
                    style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.textoTitulo
                )
                BotonPastilla(texto = "Reintentar", onClick = onReintentar, principal = true)
            }
            errorMes != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(FeatherIcons.AlertTriangle, null, tint = EstiloApple.rojo, modifier = Modifier.size(32.dp))
                Text(
                    text = "No se pudo consultar $nombreMes $anioSeleccionado",
                    style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.textoTitulo
                )
                BotonPastilla(texto = "Reintentar", onClick = onActualizarMes, principal = true)
            }
            cargandoMes -> Text(
                text = "Consultando $nombreMes $anioSeleccionado…",
                style = EstiloApple.auxiliar.copy(fontSize = 14.sp),
                color = EstiloApple.textoSecundario
            )
            horaConsultaMesMs == null -> MensajeVacio(
                icono = FeatherIcons.Calendar,
                titulo = "$nombreMes $anioSeleccionado aún sin consultar",
                detalle = "Toca el botón de actualizar arriba para consultar el mes."
            )
            totalPedidosHistorial == 0 -> MensajeVacio(
                icono = FeatherIcons.Calendar,
                titulo = "Aún no hay pedidos concluidos",
                detalle = "Las órdenes en camino aparecerán aquí cuando se reciban o cierren."
            )
            else -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MensajeVacio(
                    icono = FeatherIcons.Calendar,
                    titulo = if (filtroEstado != "TODOS") {
                        "Sin órdenes en este estado en $nombreMes $anioSeleccionado"
                    } else {
                        "Sin órdenes en $nombreMes $anioSeleccionado"
                    },
                    detalle = "Cambia de mes arriba o revisa otro estado."
                )
                if (filtroEstado != "TODOS") {
                    BotonPastilla(
                        texto = "Ver todas",
                        onClick = { onCambiarFiltroEstado("TODOS") }
                    )
                }
            }
        }
    }
}

@Composable
private fun MensajeVacio(
    icono: ImageVector,
    titulo: String,
    detalle: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = EstiloApple.fondoPista.copy(alpha = 0.7f),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = EstiloApple.textoMuted,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Text(
            text = titulo,
            style = EstiloApple.cuerpo.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = EstiloApple.textoTitulo,
            textAlign = TextAlign.Center
        )
        Text(
            text = detalle,
            style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp),
            color = EstiloApple.textoSecundario,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 380.dp)
        )
    }
}
