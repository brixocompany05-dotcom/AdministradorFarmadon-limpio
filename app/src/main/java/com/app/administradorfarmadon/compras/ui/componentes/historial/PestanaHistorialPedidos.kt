package com.app.administradorfarmadon.compras.ui.componentes.historial

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import compose.icons.FeatherIcons
import compose.icons.feathericons.FileText
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.logica.coincideBusquedaHistorialPorComprobanteYProveedor
import com.app.administradorfarmadon.compras.logica.coincideEstadoHistorial
import com.app.administradorfarmadon.compras.logica.coincideFechaHistorial
import com.app.administradorfarmadon.compras.logica.conteosEstadoHistorial
import com.app.administradorfarmadon.compras.logica.fechaReferenciaPedido
import com.app.administradorfarmadon.compras.logica.fechasParaFiltroPedido
import com.app.administradorfarmadon.compras.logica.rangoMesMs
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Calendar

/** Ancho mínimo del espacio de trabajo para convivir lista y detalle en dos columnas. */
private val ANCHO_MINIMO_DOS_COLUMNAS = 740.dp

/**
 * Pestaña HISTORIAL DE PEDIDOS (solo lectura) bajo el estándar 2026
 * «Interfaz Táctil, Visual y Silenciosa» (`12-cerebro-diseno` §R31 & §R32).
 *
 * Estructura Master-Detail en dos paneles hermanos de una sola capa:
 * - Columna izquierda (`0.84f`): [PanelDirectorioHistorial] con selector de mes en cápsula,
 *   buscador inset, micro-gráfico de balance mensual, control segmentado iOS y filas compactas.
 * - Columna derecha (`1f`): [ReposicionDetallePedidoRealizado] en modo `soloLectura = true`.
 */
@Composable
fun PestanaHistorialPedidos(
    pedidosHistorialTotal: List<PedidoCompra>,
    simboloMoneda: String,
    s: MedidaAdaptativa,
    generacionContexto: Int = 0,
    pedidoIdInicial: String? = null,
    cargando: Boolean = false,
    errorEscucha: String? = null,
    onReintentar: () -> Unit = {},
    cargandoMesPedidos: Boolean = false,
    errorPedidosMes: String? = null,
    horaConsultaMesMs: Long? = null,
    onSolicitarMesServidor: (anio: Int, mes0: Int) -> Unit = { _, _ -> },
    onActualizarMesServidor: (anio: Int, mes0: Int) -> Unit = { _, _ -> },
    historialMesHayMas: Boolean = false,
    totalHistorialMes: Int? = null,
    cargandoMasHistorial: Boolean = false,
    errorMasHistorial: String? = null,
    onCargarMasHistorial: () -> Unit = {},
    busquedaHistorialQuery: String = "",
    busquedaHistorialResultados: List<PedidoCompra> = emptyList(),
    busquedaHistorialCargando: Boolean = false,
    busquedaHistorialError: String? = null,
    onBuscar: (String) -> Unit = {},
    onReintentarBusqueda: () -> Unit = {},
    anexandoFactura: Boolean = false,
    errorAnexarFactura: String? = null,
    onAnexarFactura: (
        pedidoId: String,
        numeroFactura: String,
        monto: Double,
        condicion: String,
        vencimiento: String,
        emision: String,
        metodoPago: String,
        numeroComprobante: String,
        causaDiferencia: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> }
) {
    val zonaLima = ZonaComercial.horaria()
    val calAhora = Calendar.getInstance(zonaLima).apply { timeInMillis = HoraServidor.ahoraMs() }
    val anioEnCurso = calAhora.get(Calendar.YEAR)
    val mesEnCurso = calAhora.get(Calendar.MONTH)

    var pedidoSeleccionadoId by rememberSaveable(generacionContexto) { mutableStateOf(pedidoIdInicial) }
    var pedidoRespaldo by remember(generacionContexto) { mutableStateOf<PedidoCompra?>(null) }
    var busquedaQuery by rememberSaveable(generacionContexto) { mutableStateOf(busquedaHistorialQuery) }

    LaunchedEffect(busquedaHistorialQuery) {
        if (busquedaQuery != busquedaHistorialQuery) {
            busquedaQuery = busquedaHistorialQuery
        }
    }
    LaunchedEffect(Unit) {
        if (busquedaHistorialQuery.isNotBlank()) onBuscar(busquedaHistorialQuery)
    }

    var filtroEstado by rememberSaveable(generacionContexto) { mutableStateOf("TODOS") }
    var mesSeleccionado by rememberSaveable(generacionContexto) { mutableStateOf(mesEnCurso) }
    var anioSeleccionado by rememberSaveable(generacionContexto) { mutableStateOf(anioEnCurso) }
    var peticionMes by rememberSaveable(generacionContexto) { mutableStateOf(0) }
    val estadoListaHistorial = rememberLazyListState()

    LaunchedEffect(busquedaQuery, filtroEstado, mesSeleccionado, anioSeleccionado) {
        estadoListaHistorial.scrollToItem(0)
    }

    val pedidosHistorial = remember(pedidosHistorialTotal) {
        val marcas = pedidosHistorialTotal.associate { it.id to fechaReferenciaPedido(it, zonaLima) }
        pedidosHistorialTotal
            .filter { MaquinaEstadosPedido.perteneceAHistorial(it.estado) }
            .sortedByDescending { marcas[it.id] ?: 0L }
    }

    val marcasOrdenHistorial = remember(pedidosHistorial) {
        pedidosHistorial.associate { it.id to fechaReferenciaPedido(it, zonaLima) }
    }

    val timestampsPorPedido = remember(pedidosHistorial) {
        pedidosHistorial.associate { it.id to fechasParaFiltroPedido(it, zonaLima) }
    }

    val rangoMesActual = remember(anioSeleccionado, mesSeleccionado) {
        rangoMesMs(anioSeleccionado, mesSeleccionado, zonaLima)
    }

    val densityHistorial = LocalDensity.current
    val tecladoVisibleHistorial = WindowInsets.ime.getBottom(densityHistorial) > 0
    BackHandler(enabled = pedidoSeleccionadoId != null && !tecladoVisibleHistorial) {
        pedidoSeleccionadoId = null
        pedidoRespaldo = null
    }

    LaunchedEffect(generacionContexto, peticionMes) {
        onSolicitarMesServidor(anioSeleccionado, mesSeleccionado)
    }

    val hayBusqueda = busquedaQuery.isNotBlank()
    val busquedaSuficiente = busquedaQuery.trim().length >= 2

    val pedidosBusqueda = remember(
        pedidosHistorial,
        busquedaHistorialResultados,
        busquedaQuery
    ) {
        if (!hayBusqueda || !busquedaSuficiente) {
            emptyList()
        } else {
            (busquedaHistorialResultados + pedidosHistorial)
                .filter { MaquinaEstadosPedido.perteneceAHistorial(it.estado) }
                .filter { coincideBusquedaHistorialPorComprobanteYProveedor(it, busquedaQuery) }
                .distinctBy { it.id }
        }
    }

    val pedidosFiltrados = remember(
        pedidosBusqueda,
        hayBusqueda,
        busquedaSuficiente,
        pedidosHistorial,
        marcasOrdenHistorial,
        timestampsPorPedido,
        rangoMesActual,
        filtroEstado
    ) {
        if (hayBusqueda) {
            if (!busquedaSuficiente) {
                emptyList()
            } else if (filtroEstado == "TODOS") {
                pedidosBusqueda.sortedByDescending { marcasOrdenHistorial[it.id] ?: fechaReferenciaPedido(it, zonaLima) }
            } else {
                pedidosBusqueda
                    .filter { coincideEstadoHistorial(it.estado, filtroEstado) }
                    .sortedByDescending { marcasOrdenHistorial[it.id] ?: fechaReferenciaPedido(it, zonaLima) }
            }
        } else {
            val (inicioMesMs, finMesMs) = rangoMesActual
            pedidosHistorial
                .filter { pedido ->
                    val fechas = timestampsPorPedido[pedido.id] ?: fechasParaFiltroPedido(pedido, zonaLima)
                    coincideFechaHistorial(
                        timestamps = fechas,
                        inicioMesMs = inicioMesMs,
                        finMesMs = finMesMs
                    ) && coincideEstadoHistorial(pedido.estado, filtroEstado)
                }
                .sortedByDescending { marcasOrdenHistorial[it.id] ?: 0L }
        }
    }

    val pedidosMesSinEstado = remember(pedidosHistorial, timestampsPorPedido, rangoMesActual) {
        val (inicioMesMs, finMesMs) = rangoMesActual
        pedidosHistorial.filter { pedido ->
            val fechas = timestampsPorPedido[pedido.id] ?: fechasParaFiltroPedido(pedido, zonaLima)
            coincideFechaHistorial(
                timestamps = fechas,
                inicioMesMs = inicioMesMs,
                finMesMs = finMesMs
            )
        }
    }

    val cargadosDelMes = remember(pedidosMesSinEstado) { pedidosMesSinEstado.size }

    val conteosEstado = remember(pedidosMesSinEstado, pedidosBusqueda, hayBusqueda) {
        if (hayBusqueda) {
            conteosEstadoHistorial(pedidosBusqueda)
        } else {
            conteosEstadoHistorial(pedidosMesSinEstado)
        }
    }

    val listaParaSeleccion = if (hayBusqueda) {
        (busquedaHistorialResultados + pedidosHistorial).distinctBy { it.id }
    } else {
        pedidosHistorial
    }
    val pedidoDeLista = remember(listaParaSeleccion, pedidoSeleccionadoId) {
        pedidoSeleccionadoId?.let { id -> listaParaSeleccion.firstOrNull { it.id == id } }
    }
    val pedidoSeleccionado = pedidoDeLista
        ?: pedidoRespaldo?.takeIf { it.id == pedidoSeleccionadoId }
    val pedidoFueraDeFiltro = remember(pedidoSeleccionado, pedidosFiltrados) {
        pedidoSeleccionado != null && pedidosFiltrados.none { it.id == pedidoSeleccionado.id }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val esPantallaAmplia = maxWidth >= ANCHO_MINIMO_DOS_COLUMNAS
        val detalleAbierto = pedidoSeleccionado != null

        // ── 1. Tabla a ancho completo (Franja KPI + Tabla espaciosa) ──
        PanelDirectorioHistorial(
            pedidosFiltrados = pedidosFiltrados,
            pedidosBaseMetricas = if (hayBusqueda) pedidosBusqueda else pedidosMesSinEstado,
            totalPedidosHistorial = pedidosHistorial.size,
            cargandoMes = cargandoMesPedidos,
            errorMes = errorPedidosMes,
            horaConsultaMesMs = horaConsultaMesMs,
            pedidoSeleccionadoId = pedidoSeleccionadoId,
            onSeleccionarPedido = { id ->
                val cerrar = pedidoSeleccionadoId == id
                pedidoSeleccionadoId = if (cerrar) null else id
                pedidoRespaldo = if (cerrar) {
                    null
                } else {
                    listaParaSeleccion.firstOrNull { it.id == id }
                }
            },
            filtroEstado = filtroEstado,
            onCambiarFiltroEstado = { filtroEstado = it },
            conteosEstado = conteosEstado,
            mesSeleccionado = mesSeleccionado,
            anioSeleccionado = anioSeleccionado,
            onCambiarMes = { anio, mes ->
                anioSeleccionado = anio
                mesSeleccionado = mes
                peticionMes += 1
            },
            onActualizarMes = { onActualizarMesServidor(anioSeleccionado, mesSeleccionado) },
            busquedaActiva = hayBusqueda,
            busquedaQuery = busquedaQuery,
            onBusquedaChange = { nuevo ->
                busquedaQuery = nuevo
                onBuscar(nuevo)
            },
            cargandoBusqueda = busquedaHistorialCargando,
            errorBusqueda = busquedaHistorialError,
            onReintentarBusqueda = onReintentarBusqueda,
            onLimpiarBusqueda = {
                busquedaQuery = ""
                onBuscar("")
            },
            simboloMoneda = simboloMoneda,
            cargando = cargando,
            errorEscucha = errorEscucha,
            onReintentar = onReintentar,
            hayMas = historialMesHayMas,
            totalMes = totalHistorialMes,
            cargadosMes = cargadosDelMes,
            cargandoMas = cargandoMasHistorial,
            errorMas = errorMasHistorial,
            onCargarMas = onCargarMasHistorial,
            s = s,
            estadoLista = estadoListaHistorial,
            modifier = Modifier.fillMaxSize()
        )

        // ── 2. Scrim translúcido del Drawer ──
        AnimatedVisibility(
            visible = detalleAbierto,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.24f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        pedidoSeleccionadoId = null
                        pedidoRespaldo = null
                    }
            )
        }

        // ── 3. Drawer lateral deslizable Apple (540dp) ──
        AnimatedVisibility(
            visible = detalleAbierto,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier
                .align(if (esPantallaAmplia) Alignment.CenterEnd else Alignment.Center)
                .padding(if (esPantallaAmplia) 12.dp else 8.dp)
        ) {
            if (pedidoSeleccionado != null) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .then(if (esPantallaAmplia) Modifier.width(540.dp) else Modifier.fillMaxWidth())
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        if (pedidoFueraDeFiltro) {
                            Surface(
                                color = EstiloApple.ambar.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                            ) {
                                Text(
                                    text = "La orden quedó fuera del filtro actual. Se mantiene el detalle para no perder el contexto.",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = FDColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            DetalleOrdenHistorialApple(
                                pedido = pedidoSeleccionado,
                                simboloMoneda = simboloMoneda,
                                anexandoFactura = anexandoFactura,
                                errorAnexarFactura = errorAnexarFactura,
                                onAnexarFactura = { num, monto, cond, venc, emi, metodo, comp, causa ->
                                    onAnexarFactura(
                                        pedidoSeleccionado.id,
                                        num,
                                        monto,
                                        cond,
                                        venc,
                                        emi,
                                        metodo,
                                        comp,
                                        causa
                                    )
                                },
                                onCerrar = {
                                    pedidoSeleccionadoId = null
                                    pedidoRespaldo = null
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
