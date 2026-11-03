package com.app.administradorfarmadon.compras.ui.componentes.historial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.ui.componentes.comun.NOMBRES_MESES
import com.app.administradorfarmadon.compras.ui.componentes.comun.PopoverMesComprasPadre
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PillSeleccion
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Columna izquierda del Historial de Pedidos: mes consultado con su hora de
 * respuesta del servidor, filtros por estado con conteo y lista de órdenes.
 *
 * Composición: el mes es el eje de la consulta (un toque en la tarjeta abre el
 * selector), los estados viven en chips de un toque y la búsqueda global
 * reemplaza la navegación por mes sin esconder el contexto.
 */
@Composable
fun PanelDirectorioHistorial(
    pedidosFiltrados: List<PedidoCompra>,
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
    val zonaMes = ZonaComercial.horaria()
    val nombreMes = NOMBRES_MESES[mesSeleccionado]
    val formatoHora = remember(zonaMes) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = zonaMes }
    }
    val busquedaCorta = busquedaActiva && busquedaQuery.trim().length < 2

    Column(modifier = modifier.fillMaxHeight()) {
        // Buscador en el panel izquierdo + selector de mes como icono al lado.
        val focoBusqueda = androidx.compose.ui.platform.LocalFocusManager.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f).widthIn(min = 120.dp)) {

                com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple(
                    texto = busquedaQuery,
                    onTextoCambiado = onBusquedaChange,
                    marcador = "Orden, RUC, proveedor o comprobante",
                    onEnviar = { focoBusqueda.clearFocus() },
                    modifier = Modifier.fillMaxWidth()
                )
                if (cargandoBusqueda && busquedaQuery.isNotBlank()) {
                    LinearProgressIndicator(
                        color = com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.acento,
                        trackColor = com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.acento.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 3.dp)
                            .height(2.dp)
                    )
                }
            }
            // Selector de mes: icono táctil con popover anclado (iPadOS).
            var popoverMesAbierto by remember { mutableStateOf(false) }

            Box {
                androidx.compose.material3.Surface(
                    color = com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.fondoTarjeta,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, com.app.administradorfarmadon.disenotemaapp.ui.FDColors.Border),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .toqueApple(enabled = true, onClick = {
                            if (onCambiarMes != null) {
                                popoverMesAbierto = true
                            } else {
                                onAbrirSelectorMes()
                            }
                        })
                ) {
                    Box(contentAlignment = androidx.compose.ui.Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.CalendarToday,
                            contentDescription = "Elegir mes",
                            tint = com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.acento,
                            modifier = Modifier.size(18.dp)
                        )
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
            // Actualizar mes: icono pequeño.
            androidx.compose.material3.Surface(
                color = com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.fondoTarjeta,
                shape = androidx.compose.foundation.shape.CircleShape,
                border = androidx.compose.foundation.BorderStroke(0.5.dp, com.app.administradorfarmadon.disenotemaapp.ui.FDColors.Border),
                modifier = Modifier
                    .size(36.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .toqueApple(enabled = !cargandoMes, onClick = onActualizarMes)
            ) {
                Box(contentAlignment = androidx.compose.ui.Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    if (cargandoMes) {
                        CircularProgressIndicator(
                            color = com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.acento,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.Refresh,
                            contentDescription = "Actualizar mes",
                            tint = com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.acento,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        if (busquedaActiva) {
            Spacer(Modifier.height(4.dp))
            BarraBusquedaActiva(
                busquedaQuery = busquedaQuery,
                cargando = cargandoBusqueda,
                onLimpiar = onLimpiarBusqueda
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Schedule,
                    contentDescription = null,
                    tint = com.app.administradorfarmadon.disenotemaapp.ui.FDColors.TextTertiary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = when {
                        cargandoMes -> "Consultando en el servidor…"
                        horaConsultaMesMs != null -> buildString {
                            append("Consultado ")
                            append(formatoHora.format(Date(horaConsultaMesMs)))
                            append(" h")
                            val cant = totalMes ?: pedidosFiltrados.size
                            append(" · ")
                            append(cant)
                            append(if (cant == 1) " pedido" else " pedidos")
                        }
                        else -> "Aún sin consultar en el servidor"
                    },
                    style = com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    color = if (cargandoMes) com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple.acento else com.app.administradorfarmadon.disenotemaapp.ui.FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(s.gapSmall))

        FilaFiltrosEstado(
            filtroEstado = filtroEstado,
            conteosEstado = conteosEstado,
            onCambiarFiltroEstado = onCambiarFiltroEstado
        )

        Spacer(Modifier.height(s.gapMedium))

        EncabezadoLista(
            busquedaActiva = busquedaActiva,
            nombreMes = nombreMes,
            cantidad = pedidosFiltrados.size
        )

        if (busquedaActiva && cargandoBusqueda) {
            LinearProgressIndicator(
                color = EstiloApple.acento,
                trackColor = EstiloApple.acento.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(2.dp)
            )
        }

        if (busquedaActiva && pedidosFiltrados.size >= 50) {
            Text(
                text = "Mostrando los 50 más recientes. Afina la búsqueda o consulta el mes.",
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                color = FDColors.TextTertiary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (busquedaActiva && errorBusqueda != null && pedidosFiltrados.isNotEmpty()) {
            AvisoErrorBusqueda(
                error = errorBusqueda,
                onReintentar = onReintentarBusqueda,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (!busquedaActiva && cargadosMes > 0) {
            Text(
                text = if (totalMes != null && cargadosMes <= totalMes) {
                    "Mostrando 1-$cargadosMes de $totalMes"
                } else {
                    "Mostrando 1-$cargadosMes"
                },
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            )
        }

        if (!busquedaActiva && pedidosFiltrados.isNotEmpty() && cargandoMes) {
            Text(
                text = "Actualizando $nombreMes $anioSeleccionado…",
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                color = EstiloApple.acento,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (!busquedaActiva && pedidosFiltrados.isNotEmpty() && errorMes != null) {
            Text(
                text = "No se pudo actualizar $nombreMes $anioSeleccionado: $errorMes",
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                color = EstiloApple.rojo,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        Box(modifier = Modifier.padding(top = 8.dp)) {
            SeparadorFino()
        }

        if (pedidosFiltrados.isEmpty()) {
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
                onCambiarFiltroEstado = onCambiarFiltroEstado,
                coincidenciasBusqueda = conteosEstado["TODOS"] ?: 0
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = estadoLista,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(pedidosFiltrados, key = { it.id }) { pedido ->
                        TarjetaOrdenHistorial(
                            pedido = pedido,
                            simboloMoneda = simboloMoneda,
                            seleccionado = pedidoSeleccionadoId == pedido.id,
                            onClick = { onSeleccionarPedido(pedido.id) }
                        )
                    }
                }

                // VER MÁS: solo si el servidor confirmó que hay más. Suma al final,
                // no reemplaza. Un clic, una consulta: deshabilitado mientras carga.
                val faltantes = if (totalMes != null) (totalMes - cargadosMes).coerceAtLeast(0) else null
                if (!busquedaActiva && errorMas != null) {
                    Text(
                        text = "No se pudieron cargar más pedidos: $errorMas",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = EstiloApple.rojo,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    BotonPastilla(
                        texto = "Reintentar",
                        onClick = onCargarMas,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 4.dp)
                    )
                } else if (!busquedaActiva && hayMas) {
                    BotonPastilla(
                        texto = if (faltantes != null && faltantes > 0) "Ver más ($faltantes)" else "Ver más",
                        onClick = onCargarMas,
                        habilitado = !cargandoMas && !cargandoMes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 4.dp)
                    )
                    if (cargandoMas) {
                        Text(
                            text = "Cargando más pedidos…",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = EstiloApple.acento,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Resumen de la búsqueda activa: qué se está buscando y un toque para volver
 * a la navegación por mes sin perder el texto escrito.
 */
@Composable
private fun BarraBusquedaActiva(
    busquedaQuery: String,
    cargando: Boolean,
    onLimpiar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EstiloApple.acento.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = EstiloApple.acento,
            modifier = Modifier.size(17.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (cargando) "Buscando en el historial" else "Búsqueda en el historial",
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                color = EstiloApple.acento
            )
            Text(
                text = "«${busquedaQuery.trim()}»",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BotonPastilla(
            texto = "Ver por mes",
            onClick = onLimpiar,
            destacado = true,
            modifier = Modifier.height(34.dp)
        )
    }
}

/**
 * Filtros de estado en chips: un toque cambia el filtro y el conteo viaja
 * dentro del mismo chip, así no hay que abrir un menú para saber cuántos hay.
 */
@Composable
private fun FilaFiltrosEstado(
    filtroEstado: String,
    conteosEstado: Map<String, Int>,
    onCambiarFiltroEstado: (String) -> Unit
) {
    val conteoDesconocidos = conteosEstado["DESCONOCIDOS"] ?: 0
    val opciones = buildList {
        add(Triple("TODOS", "Todos", conteosEstado["TODOS"] ?: 0))
        add(Triple("RECIBIDOS", "Recibidos", conteosEstado["RECIBIDOS"] ?: 0))
        add(Triple("CON_AJUSTE", "Con ajuste", conteosEstado["CON_AJUSTE"] ?: 0))
        add(Triple("CANCELADOS", "Cancelados", conteosEstado["CANCELADOS"] ?: 0))
        if (conteoDesconocidos > 0 || filtroEstado == "DESCONOCIDOS") {
            add(Triple("DESCONOCIDOS", "Revisar", conteoDesconocidos))
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        opciones.forEach { (clave, etiqueta, conteo) ->
            PillSeleccion(
                etiqueta = etiqueta,
                conteo = conteo,
                seleccionado = filtroEstado == clave,
                onClick = { onCambiarFiltroEstado(clave) }
            )
        }
    }
}

/** Encabezado de la lista: qué se está viendo y cuántas órdenes hay. */
@Composable
private fun EncabezadoLista(
    busquedaActiva: Boolean,
    nombreMes: String,
    cantidad: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (busquedaActiva) "Resultados de búsqueda" else "Órdenes de $nombreMes",
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
            color = FDColors.TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (cantidad == 1) "1 orden" else "$cantidad órdenes",
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
            color = FDColors.TextSecondary
        )
    }
}

/** Aviso compacto cuando una búsqueda falla pero ya hay resultados en pantalla. */
@Composable
private fun AvisoErrorBusqueda(
    error: String,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(EstiloApple.rojo.copy(alpha = 0.08f))
            .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.WarningAmber,
            contentDescription = null,
            tint = EstiloApple.rojo,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = "La búsqueda no terminó: $error",
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = FDColors.TextPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        BotonPastilla(
            texto = "Reintentar",
            onClick = onReintentar,
            colorTexto = EstiloApple.rojo,
            modifier = Modifier.height(32.dp)
        )
    }
}

/**
 * Estados vacíos honestos: distinguir "sigue escribiendo", "no hay coincidencias",
 * "el servidor no respondió" y "este mes no tiene órdenes" evita mensajes genéricos.
 */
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
    onCambiarFiltroEstado: (String) -> Unit,
    coincidenciasBusqueda: Int = 0
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            busquedaActiva && busquedaCorta -> {
                MensajeVacio(
                    icono = Icons.Default.Search,
                    titulo = "Sigue escribiendo",
                    detalle = "Escribe al menos 2 caracteres para buscar por N° de orden, proveedor, RUC o comprobante."
                )
            }
            busquedaActiva && cargandoBusqueda -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = EstiloApple.acento,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp
                    )
                    Text(
                        text = "Buscando en el historial…",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    BotonPastilla(
                        texto = "Cancelar búsqueda",
                        onClick = onLimpiarBusqueda
                    )
                }
            }
            busquedaActiva && errorBusqueda != null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No se pudo realizar la búsqueda",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Error de conexión: $errorBusqueda",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    BotonPastilla(
                        texto = "Reintentar",
                        onClick = onReintentarBusqueda
                    )
                }
            }
            busquedaActiva -> {
                val hayCoincidenciasEnOtroEstado = filtroEstado != "TODOS" && coincidenciasBusqueda > 0
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = if (hayCoincidenciasEnOtroEstado) {
                            "Hay $coincidenciasBusqueda coincidencias, pero ninguna en el estado elegido"
                        } else {
                            "Sin coincidencias para «${busquedaQuery.trim()}»"
                        },
                        style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (hayCoincidenciasEnOtroEstado) {
                            "Cambia el filtro de estado para verlas o toca «Todos»."
                        } else {
                            "Prueba con el N° de orden completo, el RUC o el proveedor. Para un comprobante antiguo, elige su mes y busca ahí."
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    if (hayCoincidenciasEnOtroEstado) {
                        BotonPastilla(
                            texto = "Ver todos los estados",
                            onClick = { onCambiarFiltroEstado("TODOS") }
                        )
                    }
                    BotonPastilla(
                        texto = "Limpiar búsqueda",
                        onClick = onLimpiarBusqueda
                    )
                }
            }
            cargando && errorEscucha == null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = EstiloApple.acento,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp
                    )
                    Text(
                        text = "Cargando historial…",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
            errorEscucha != null && totalPedidosHistorial == 0 -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No se pudo cargar el historial",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Motivo real: $errorEscucha",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    BotonPastilla(
                        texto = "Reintentar",
                        onClick = onReintentar
                    )
                }
            }
            errorMes != null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No se pudo consultar $nombreMes $anioSeleccionado",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "El servidor no respondió: $errorMes",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    BotonPastilla(
                        texto = "Reintentar",
                        onClick = onActualizarMes
                    )
                }
            }
            cargandoMes -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = EstiloApple.acento,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp
                    )
                    Text(
                        text = "Consultando $nombreMes $anioSeleccionado en el servidor…",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
            horaConsultaMesMs == null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "$nombreMes $anioSeleccionado todavía no se consultó en el servidor.",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Toca el mes para pedirlo.",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextTertiary,
                        textAlign = TextAlign.Center
                    )
                }
            }
            totalPedidosHistorial == 0 && errorEscucha == null -> {
                MensajeVacio(
                    icono = Icons.Default.DateRange,
                    titulo = "Aún no hay pedidos concluidos",
                    detalle = "Las órdenes en camino aparecen aquí cuando terminen."
                )
            }
            else -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = if (filtroEstado != "TODOS") {
                            "Ninguna orden coincide con el estado seleccionado en $nombreMes $anioSeleccionado."
                        } else {
                            "No hay órdenes en $nombreMes $anioSeleccionado."
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (filtroEstado != "TODOS") {
                        Spacer(Modifier.height(4.dp))
                        BotonPastilla(
                            texto = "Mostrar todos los estados",
                            onClick = { onCambiarFiltroEstado("TODOS") }
                        )
                    }
                }
            }
        }
    }
}

/** Bloque breve y consistente para los vacíos que no son un error. */
@Composable
private fun MensajeVacio(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    titulo: String,
    detalle: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp)
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = FDColors.TextTertiary,
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = titulo,
            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = detalle,
            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}
