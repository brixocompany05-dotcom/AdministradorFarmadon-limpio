package com.app.administradorfarmadon.compras.ui.componentes.historial

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.ReposicionDetallePedidoRealizado
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Calendar

/** Ancho mínimo del espacio de trabajo para convivir lista y detalle en dos columnas. */
private val ANCHO_MINIMO_DOS_COLUMNAS = 760.dp

/** Ancho mínimo de la pantalla para poner título y buscador en la misma fila. */
private val ANCHO_MINIMO_BARRA_UNA_FILA = 840.dp

/**
 * Pestaña HISTORIAL DE PEDIDOS (solo lectura):
 * Coordina la consulta de órdenes de compra emitidas a proveedores:
 * productos, entregas, devoluciones, facturas y bitácora de auditoría.
 * El alcance de la navegación es UN mes: al abrir, el mes en curso; cada
 * elección se pide al servidor y responde como está HOY (sin foto vieja).
 * No ofrece mutaciones: recibir, cerrar, descartar y cancelar viven
 * en En camino. Aquí solo se revisa.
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
    onReintentarBusqueda: () -> Unit = {}
) {
    val zonaLima = ZonaComercial.horaria()
    val calAhora = Calendar.getInstance(zonaLima).apply { timeInMillis = HoraServidor.ahoraMs() }
    val anioEnCurso = calAhora.get(Calendar.YEAR)
    val mesEnCurso = calAhora.get(Calendar.MONTH)

    var pedidoSeleccionadoId by rememberSaveable(generacionContexto) { mutableStateOf(pedidoIdInicial) }
    // Respaldo de la orden abierta cuando deja de estar en la lista visible
    // (por ejemplo, al limpiar una búsqueda global). La orden histórica es
    // inmutable: se conserva para no cerrar el detalle sin explicación.
    var pedidoRespaldo by remember(generacionContexto) { mutableStateOf<PedidoCompra?>(null) }
    var busquedaQuery by rememberSaveable(generacionContexto) { mutableStateOf(busquedaHistorialQuery) }

    LaunchedEffect(busquedaHistorialQuery) {
        if (busquedaQuery != busquedaHistorialQuery) {
            busquedaQuery = busquedaHistorialQuery
        }
    }
    // Al volver a la pestaña con una búsqueda escrita, se reabre su escucha:
    // pausarHistorial la canceló al salir y no debe quedar una foto vieja.
    LaunchedEffect(Unit) {
        if (busquedaHistorialQuery.isNotBlank()) onBuscar(busquedaHistorialQuery)
    }
    var filtroEstado by rememberSaveable(generacionContexto) { mutableStateOf("TODOS") }
    // Mes en curso preseleccionado: al abrir la pestaña ya se pide al servidor.
    var mesSeleccionado by rememberSaveable(generacionContexto) { mutableStateOf(mesEnCurso) }
    var anioSeleccionado by rememberSaveable(generacionContexto) { mutableStateOf(anioEnCurso) }
    // Contador de elecciones: cada confirmación (aunque sea el mismo mes) vuelve a consultar.
    var peticionMes by rememberSaveable(generacionContexto) { mutableStateOf(0) }
    // La lista conserva su posición al abrir y cerrar el detalle (tablet chica).
    val estadoListaHistorial = rememberLazyListState()
    LaunchedEffect(busquedaQuery, filtroEstado, mesSeleccionado, anioSeleccionado) {
        estadoListaHistorial.scrollToItem(0)
    }

    // Base del historial: órdenes resueltas más entregas parciales
    val pedidosHistorial = remember(pedidosHistorialTotal) {
        pedidosHistorialTotal
            .filter { MaquinaEstadosPedido.perteneceAHistorial(it.estado) }
            .sortedByDescending { fechaReferenciaPedido(it, zonaLima) }
    }

    // Botón atrás: teclado primero (lo cierra el handler global), luego la selección,
    // luego la navegación. Mientras el teclado está visible no se roba su Back.
    val densityHistorial = LocalDensity.current
    val tecladoVisibleHistorial = WindowInsets.ime.getBottom(densityHistorial) > 0
    BackHandler(enabled = pedidoSeleccionadoId != null && !tecladoVisibleHistorial) {
        pedidoSeleccionadoId = null
        pedidoRespaldo = null
    }

    // Toda elección (incluida la primera, con el mes en curso) se pide al servidor.
    // Volver a la pestaña con el mismo mes confirmado NO recarga: el coordinador
    // conserva los tramos. Solo Actualizar o cambiar de mes recargan de verdad.
    // El cambio de contexto también la dispara: sucursal nueva, mes nuevo.
    LaunchedEffect(generacionContexto, peticionMes) {
        onSolicitarMesServidor(anioSeleccionado, mesSeleccionado)
    }

    val hayBusqueda = busquedaQuery.isNotBlank()
    val busquedaSuficiente = busquedaQuery.trim().length >= 2

    // Candidatos de la búsqueda SIN el filtro de estado: así los chips muestran
    // cuántas órdenes hay de cada estado para ese texto, no solo el elegido.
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

    // Búsqueda global única vs navegación por mes (R5.1, R18):
    // con texto se filtra por orden, comprobante, RUC y proveedor; vacío aplica
    // la navegación estándar por mes seleccionado y estado.
    val pedidosFiltrados = remember(
        pedidosBusqueda,
        hayBusqueda,
        busquedaSuficiente,
        pedidosHistorial,
        mesSeleccionado,
        anioSeleccionado,
        filtroEstado
    ) {
        if (hayBusqueda) {
            if (!busquedaSuficiente) {
                emptyList()
            } else if (filtroEstado == "TODOS") {
                pedidosBusqueda.sortedByDescending { fechaReferenciaPedido(it, zonaLima) }
            } else {
                pedidosBusqueda
                    .filter { coincideEstadoHistorial(it.estado, filtroEstado) }
                    .sortedByDescending { fechaReferenciaPedido(it, zonaLima) }
            }
        } else {
            pedidosHistorial
                .filter { pedido ->
                    val fechas = fechasParaFiltroPedido(pedido, zonaLima)
                    coincideFechaHistorial(
                        timestamps = fechas,
                        anioSel = anioSeleccionado,
                        mesSel = mesSeleccionado,
                        zona = zonaLima
                    ) && coincideEstadoHistorial(pedido.estado, filtroEstado)
                }
                .sortedByDescending { fechaReferenciaPedido(it, zonaLima) }
        }
    }

    // Pedidos del mes sin filtro de estado (para conteos de chips cuando no hay búsqueda)
    val pedidosMesSinEstado = remember(pedidosHistorial, mesSeleccionado, anioSeleccionado) {
        pedidosHistorial.filter { pedido ->
            coincideFechaHistorial(
                timestamps = fechasParaFiltroPedido(pedido, zonaLima),
                anioSel = anioSeleccionado,
                mesSel = mesSeleccionado,
                zona = zonaLima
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
    // Si la orden ya no está en la lista (búsqueda limpiada, filtro cambiado),
    // el respaldo conserva el detalle y el aviso de "fuera del filtro" explica.
    val pedidoSeleccionado = pedidoDeLista
        ?: pedidoRespaldo?.takeIf { it.id == pedidoSeleccionadoId }
    // El detalle se conserva aunque salga del filtro: se avisa en vez de cerrar sin explicación.
    val pedidoFueraDeFiltro = remember(pedidoSeleccionado, pedidosFiltrados) {
        pedidoSeleccionado != null && pedidosFiltrados.none { it.id == pedidoSeleccionado.id }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = s.padScreenH, vertical = s.padScreenV)
    ) {
        // Cabecera eliminada: el buscador vive ahora en el panel izquierdo y el
        // título ya no se muestra para dejar más espacio al trabajo.

        Spacer(modifier = Modifier.height(s.gapSmall))

        // ── 2. WORKSPACE: dos columnas si hay ancho real; una columna si no ──
        // Sin caja que envuelva todo: la lista y el detalle son hermanos sobre
        // el fondo agrupado. Una tarjeta dentro de otra tarjeta apretaba el
        // contenido y se leía como un panel de Android.
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val dosColumnas = maxWidth >= ANCHO_MINIMO_DOS_COLUMNAS
            val mostrarLista = dosColumnas || pedidoSeleccionado == null
            val mostrarDetalle = dosColumnas || pedidoSeleccionado != null

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(if (dosColumnas) s.gapLarge else 0.dp)
            ) {
                    if (mostrarLista) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            PanelDirectorioHistorial(
                                pedidosFiltrados = pedidosFiltrados,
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
                                 modifier = Modifier
                                     .background(EstiloApple.fondoTarjeta, RoundedCornerShape(14.dp))
                                     .border(0.5.dp, if (FDColors.isDark) FDColors.BorderStrong else FDColors.Border, RoundedCornerShape(14.dp))
                                     .padding(10.dp),
                            )
                        }
                    }

                    if (dosColumnas) {
                        VerticalDivider(
                            thickness = 1.dp,
                            color = FDColors.Border.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 4.dp)
                        )
                    }

                    if (mostrarDetalle) {
                        Box(
                            modifier = Modifier
                                .weight(if (dosColumnas) 1.4f else 1f)
                                .fillMaxHeight()
                        ) {
                            if (pedidoSeleccionado != null) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (pedidoFueraDeFiltro) {
                                        Surface(
                                            color = EstiloApple.ambar.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 8.dp)
                                        ) {
                                            Text(
                                                text = "La orden quedó fuera del filtro actual. Se mantiene el detalle para no perder el contexto.",
                                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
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
                                        // Historial 100% lectura por construcción: el detalle no
                                        // recibe NINGÚN callback de mutación (recibir, cancelar,
                                        // ajustar, descartar ni anexar). Solo se consulta.
                                        ReposicionDetallePedidoRealizado(
                                            pedido = pedidoSeleccionado,
                                            simboloMoneda = simboloMoneda,
                                            soloLectura = true,
                                            onVolver = {
                                                pedidoSeleccionadoId = null
                                                pedidoRespaldo = null
                                            }
                                        )
                                    }
                                }
                            } else {
                                DetalleSinSeleccion(s = s)
                            }
                        }
                    }
            }
        }
    }
}

/** Estado de reposo del panel derecho: no hay orden abierta. */
@Composable
private fun DetalleSinSeleccion(s: MedidaAdaptativa) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(s.padCardLarge),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(EstiloApple.fondoPista, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = "Elige una orden",
                style = EstiloApple.cuerpo.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Toca una orden de la lista para ver sus productos, entregas, devoluciones y facturas.",
                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 380.dp)
            )
            Text(
                text = "Para recibir mercadería, ve a Pedidos.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = FDColors.TextTertiary,
                textAlign = TextAlign.Center
            )
        }
    }
}
