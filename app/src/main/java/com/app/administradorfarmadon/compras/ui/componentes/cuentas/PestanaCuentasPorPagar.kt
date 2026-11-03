package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.logica.FiltroEstadoFactura
import com.app.administradorfarmadon.compras.logica.calcularResumenFinanciero
import com.app.administradorfarmadon.compras.logica.filtrarFacturasPorBusqueda
import com.app.administradorfarmadon.compras.logica.filtrarFacturasPorEstado
import com.app.administradorfarmadon.compras.logica.listarPendientesConciliacion
import com.app.administradorfarmadon.compras.logica.parsearFechaFlexible
import com.app.administradorfarmadon.compras.logica.perteneceAlMes
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.DocumentoConError
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Calendar

/** Ancho mínimo para convivir directorio y detalle de factura en dos columnas. */
private val ANCHO_MINIMO_DOS_COLUMNAS_FACTURAS = 740.dp

/**
 * Pestaña Facturas / Cuentas por Pagar.
 *
 * Dos columnas cuando el espacio real alcanza; una columna cómoda en tablet
 * chica, con botón de volver en el detalle. El período y los filtros viven en
 * la columna izquierda; el detalle conserva el contexto de la factura abierta.
 */
@Composable
fun PestanaCuentasPorPagar(
    facturas: List<FacturaCompra>,
    facturaSeleccionada: FacturaCompra?,
    filtroEstado: String,
    procesandoPago: Boolean,
    procesandoNotaCredito: Boolean = false,
    generacionContexto: Int = 0,
    onSeleccionarFactura: (String) -> Unit,
    onCambiarFiltroEstado: (String) -> Unit,
    onAbrirDialogoAbono: (FacturaCompra) -> Unit = {},
    onAbrirDialogoNotaCredito: (FacturaCompra) -> Unit = {},
    onAbrirDialogoProrroga: (FacturaCompra) -> Unit = {},
    onAbrirDialogoAnular: (FacturaCompra) -> Unit = {},
    listaState: LazyListState = rememberLazyListState(),
    documentosConError: List<DocumentoConError> = emptyList(),
    cargando: Boolean = false,
    errorEscucha: String? = null,
    onReintentar: () -> Unit = {},
    pedidos: List<PedidoCompra> = emptyList(),
    puedeVerPendientes: Boolean = false,
    revisionEnCursoFacturaId: String? = null,
    onMarcarRevisada: (String) -> Unit = {},
    /** Búsqueda puntual por N° exacto fuera de la ventana reciente (de a poco). */
    facturasBusquedaExacta: List<FacturaCompra> = emptyList(),
    buscandoFacturaExacta: Boolean = false,
    errorBusquedaFacturaExacta: String? = null,
    onBuscarFacturaExacta: (String) -> Unit = {},
    onLimpiarBusquedaFacturaExacta: () -> Unit = {},
    simboloMoneda: String = ""
) {
    val s = recordarMedidaAdaptativa()
    val zona = ZonaComercial.horaria()
    val hoy = remember { Calendar.getInstance(zona).apply { timeInMillis = HoraServidor.ahoraMs() } }
    val anioActual = hoy.get(Calendar.YEAR)
    val mesActual = hoy.get(Calendar.MONTH)

    // Como en Historial, se abre en el mes en curso y solo se navega por mes.
    var anioSeleccionado by remember(generacionContexto) { mutableIntStateOf(anioActual) }
    var mesSeleccionado by remember(generacionContexto) { mutableIntStateOf(mesActual) }
    var busquedaComprobante by remember(generacionContexto) { mutableStateOf("") }
    var conciliacionAbierta by remember(generacionContexto) { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isTecladoVisible = WindowInsets.ime.getBottom(density) > 0

    val facturasDelPeriodo = remember(facturas, anioSeleccionado, mesSeleccionado) {
        facturas.filter { perteneceAlMes(it, anioSeleccionado, mesSeleccionado) }
    }

    val resumenFinanciero = remember(facturasDelPeriodo) {
        calcularResumenFinanciero(facturasDelPeriodo)
    }

    val facturasFiltradas = remember(facturasDelPeriodo, filtroEstado) {
        filtrarFacturasPorEstado(facturasDelPeriodo, filtroEstado)
    }

    val facturasMostradas = remember(facturasFiltradas, busquedaComprobante) {
        filtrarFacturasPorBusqueda(facturasFiltradas, busquedaComprobante)
    }

    // Lo que la persona ve: lo del mes + lo que el servidor devolvió por número exacto.
    val facturasVisibles = remember(facturasMostradas, facturasBusquedaExacta) {
        if (facturasBusquedaExacta.isEmpty()) facturasMostradas
        else (facturasMostradas + facturasBusquedaExacta).distinctBy { it.id }
    }

    // Si escribió un número exacto que no está en el mes cargado, se pide al servidor
    // (con tope). Si borra la búsqueda, el resultado puntual desaparece.
    LaunchedEffect(busquedaComprobante, facturasMostradas) {
        if (busquedaComprobante.isBlank()) {
            onLimpiarBusquedaFacturaExacta()
        } else if (facturasMostradas.isEmpty()) {
            onBuscarFacturaExacta(busquedaComprobante)
        }
    }

    // Pendientes de conciliar: join en memoria con pedidos ya cargados.
    // Cubre solo lo cargado; una factura vieja sin pedido en memoria no lista.
    val pendientesConciliacion = remember(facturas, pedidos, puedeVerPendientes) {
        if (puedeVerPendientes) listarPendientesConciliacion(facturas, pedidos) else emptyList()
    }

    // Al cambiar de mes, estado o búsqueda, la lista vuelve arriba.
    LaunchedEffect(anioSeleccionado, mesSeleccionado, filtroEstado, busquedaComprobante) {
        listaState.scrollToItem(0)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = s.padScreenH, vertical = s.padScreenV)
    ) {
        val dosColumnas = maxWidth >= ANCHO_MINIMO_DOS_COLUMNAS_FACTURAS
        val detalleAbierto = facturaSeleccionada != null

        BackHandler(
            enabled = isTecladoVisible || busquedaComprobante.isNotBlank() || (!dosColumnas && detalleAbierto)
        ) {
            when {
                isTecladoVisible -> {
                    keyboardController?.hide()
                    focusManager.clearFocus(force = true)
                }
                busquedaComprobante.isNotBlank() -> busquedaComprobante = ""
                else -> onSeleccionarFactura("")
            }
        }

        val directorio: @Composable (Modifier) -> Unit = { modifier ->
            Column(
                modifier = modifier
                    .fillMaxHeight()
                    .background(EstiloApple.fondoTarjeta, RoundedCornerShape(14.dp))
                    .border(0.5.dp, if (FDColors.isDark) FDColors.BorderStrong else FDColors.Border, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (puedeVerPendientes && pendientesConciliacion.isNotEmpty()) {
                    BannerConciliacion(
                        pendientes = pendientesConciliacion,
                        abierta = conciliacionAbierta,
                        onToggle = { conciliacionAbierta = !conciliacionAbierta },
                        simboloMoneda = simboloMoneda,
                        revisionEnCursoFacturaId = revisionEnCursoFacturaId,
                        onVerFactura = { id ->
                            // Llevar el mes de la factura a la vista; si su fecha no
                            // se puede leer, el detalle se mantiene con el aviso de
                            // "fuera del filtro" en vez de cerrarse.
                            val fecha = facturas.find { it.id == id }
                                ?.let { parsearFechaFlexible(it.fechaRegistro) }
                            if (fecha != null) {
                                val cal = Calendar.getInstance(zona).apply { time = fecha }
                                anioSeleccionado = cal.get(Calendar.YEAR)
                                mesSeleccionado = cal.get(Calendar.MONTH)
                            }
                            onCambiarFiltroEstado(FiltroEstadoFactura.TODAS)
                            busquedaComprobante = ""
                            onSeleccionarFactura(id)
                        },
                        onMarcarRevisada = onMarcarRevisada
                    )
                }
                if (buscandoFacturaExacta) {
                    Text(
                        text = "Buscando en el historial…",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = EstiloApple.textoMuted
                    )
                } else if (errorBusquedaFacturaExacta != null) {
                    Text(
                        text = "No se pudo buscar: $errorBusquedaFacturaExacta",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = EstiloApple.rojo
                    )
                }
                PanelDirectorioFacturas(
                    facturasMostradas = facturasVisibles,
                    facturaSeleccionadaId = facturaSeleccionada?.id,
                    resumenFinanciero = resumenFinanciero,
                    anioSeleccionado = anioSeleccionado,
                    mesSeleccionado = mesSeleccionado,
                    onCambiarMes = { anio, mes ->
                        anioSeleccionado = anio
                        mesSeleccionado = mes
                    },
                    filtroEstado = filtroEstado,
                    onFiltroEstadoChange = onCambiarFiltroEstado,
                    busqueda = busquedaComprobante,
                    onBusquedaChange = { busquedaComprobante = it },
                    onSeleccionarFactura = onSeleccionarFactura,
                    simboloMoneda = simboloMoneda,
                    totalFacturasPeriodo = facturasDelPeriodo.size,
                    totalFacturasHistorico = facturas.size,
                    documentosConError = documentosConError,
                    listaState = listaState,
                    cargando = cargando,
                    errorEscucha = errorEscucha,
                    onReintentar = onReintentar,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val detalle: @Composable (Modifier, Boolean) -> Unit = { modifier, mostrarVolver ->
            val idSeleccionado = facturaSeleccionada?.id
            val fueraDeFiltro = !idSeleccionado.isNullOrBlank() &&
                facturasMostradas.none { it.id == idSeleccionado }
            Column(modifier = modifier.fillMaxHeight()) {
                if (fueraDeFiltro) {
                    Surface(
                        color = EstiloApple.ambar.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Text(
                            text = "Esta factura quedó fuera del filtro actual. Se mantiene el detalle para no perder el contexto.",
                            style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
                PanelDetalleFactura(
                    factura = facturaSeleccionada,
                    simboloMoneda = simboloMoneda,
                    procesandoPago = procesandoPago,
                    procesandoNotaCredito = procesandoNotaCredito,
                    onAbrirDialogoAbono = onAbrirDialogoAbono,
                    onAbrirDialogoProrroga = onAbrirDialogoProrroga,
                    onAbrirDialogoNotaCredito = onAbrirDialogoNotaCredito,
                    onAbrirDialogoAnular = onAbrirDialogoAnular,
                    mostrarVolver = mostrarVolver,
                    onVolver = { onSeleccionarFactura("") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (dosColumnas) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(s.gapMedium)
            ) {
                directorio(Modifier.weight(0.78f))
                detalle(Modifier.weight(1f), false)
            }
        } else if (!detalleAbierto) {
            directorio(Modifier.fillMaxSize())
        } else {
            detalle(Modifier.fillMaxSize(), true)
        }
    }
}

/**
 * Banner de conciliación: cerrado ocupa una línea; abierto muestra los
 * pendientes con scroll propio para no empujar el directorio fuera de pantalla.
 */
@Composable
private fun BannerConciliacion(
    pendientes: List<com.app.administradorfarmadon.compras.logica.PendienteConciliacion>,
    abierta: Boolean,
    onToggle: () -> Unit,
    simboloMoneda: String,
    revisionEnCursoFacturaId: String?,
    onVerFactura: (String) -> Unit,
    onMarcarRevisada: (String) -> Unit
) {
    Surface(
        color = EstiloApple.ambar.copy(alpha = 0.10f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 240.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${pendientes.size} pendiente(s) de conciliar",
                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (abierta) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (abierta) "Cerrar pendientes" else "Ver pendientes",
                    tint = EstiloApple.ambar
                )
            }
            if (abierta) {
                BloquePendientesConciliacion(
                    pendientes = pendientes,
                    simboloMoneda = simboloMoneda,
                    revisionEnCursoFacturaId = revisionEnCursoFacturaId,
                    onVerFactura = onVerFactura,
                    onMarcarRevisada = onMarcarRevisada,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
