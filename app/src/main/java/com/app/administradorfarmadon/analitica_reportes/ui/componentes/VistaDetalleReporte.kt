package com.app.administradorfarmadon.analitica_reportes.ui.componentes

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaUiState
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val TAMANO_PAGINA_REPORTE = 8

/**
 * Sección del Reporte Mensual consolidado.
 */
enum class SeccionReporteMensual {
    RESUMEN,
    CAJAS,
    VENTAS,
    COMPRAS,
    FIADOS
}

private enum class FiltroCajas(val etiqueta: String) {
    TODOS("Todos"),
    ABIERTOS("Abiertos"),
    CON_DIFERENCIA("Con diferencia"),
    CUADRADOS("Cuadrados")
}

private enum class FiltroVentas(val etiqueta: String) {
    TODOS("Todos"),
    EMITIDOS("Emitidos"),
    ANULADOS("Anulados")
}

private enum class FiltroCompras(val etiqueta: String) {
    TODAS("Todas"),
    POR_PAGAR("Por pagar"),
    PAGADAS("Pagadas")
}

/**
 * Vista de Reportes con estética Apple / Material 3 Expressive:
 * - Si [seccionActiva] es `null`, muestra la portada limpia de 4 tarjetas (2×2) + Exportar Excel.
 * - Al abrir cualquiera, muestra un tablero ejecutivo con KPIs Bento arriba, filtros rápidos,
 *   barra visual de proporciones/estado y listado paginado de 10 en 10.
 */
@Composable
fun VistaReporteMensualUnico(
    estado: AnaliticaUiState.Exito,
    periodoEtiqueta: String,
    seccionInicial: SeccionReporteMensual? = null,
    onExportarCsv: (SeccionReporteMensual?) -> Unit,
    onVerDetalleVenta: (Venta) -> Unit,
    modifier: Modifier = Modifier
) {
    val moneda = estado.monedaSimbolo
    val res = estado.estadoResultado
    val fmtFecha = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    val sesiones = remember(estado.historialSesionesCaja) {
        estado.historialSesionesCaja.sortedByDescending { it.aperturaMs }
    }
    val ventas = remember(estado.listaVentas) {
        estado.listaVentas.sortedByDescending { it.fechaHoraMs }
    }
    val facturas = estado.compras.facturas

    var seccionActiva by remember(seccionInicial) { mutableStateOf(seccionInicial) }
    var busqueda by remember(seccionActiva) { mutableStateOf("") }
    var filtroCajas by remember(seccionActiva) { mutableStateOf(FiltroCajas.TODOS) }
    var filtroVentas by remember(seccionActiva) { mutableStateOf(FiltroVentas.TODOS) }
    var filtroCompras by remember(seccionActiva) { mutableStateOf(FiltroCompras.TODAS) }
    var pagina by remember(seccionActiva, busqueda, filtroCajas, filtroVentas, filtroCompras) {
        mutableIntStateOf(1)
    }
    var sesionSeleccionada by remember(seccionActiva) { mutableStateOf<CajaSesion?>(null) }
    var facturaSeleccionada by remember(seccionActiva) { mutableStateOf<FacturaCompra?>(null) }

    BackHandler(enabled = sesionSeleccionada != null) {
        sesionSeleccionada = null
    }

    LaunchedEffect(seccionInicial) {
        seccionActiva = seccionInicial
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(EstiloApple.fondoLienzoInterior)
        ) {
        // ── 1. CABECERA LIMPIA ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (seccionActiva != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .toqueApple { seccionActiva = null }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver a Reportes",
                            tint = EstiloApple.textoTitulo,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Reportes",
                            color = EstiloApple.textoTitulo,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Text(
                        text = when (seccionActiva!!) {
                            SeccionReporteMensual.RESUMEN -> "Resumen contable del mes"
                            SeccionReporteMensual.CAJAS -> "Turnos y cierres de caja"
                            SeccionReporteMensual.VENTAS -> "Ventas y comprobantes"
                            SeccionReporteMensual.COMPRAS -> "Compras a proveedores"
                            SeccionReporteMensual.FIADOS -> "Fiados y cuentas por cobrar"
                        },
                        color = EstiloApple.textoTitulo,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Surface(
                        color = EstiloApple.fondoPista,
                        shape = CircleShape
                    ) {
                        Text(
                            text = periodoEtiqueta,
                            color = EstiloApple.textoSecundario,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = "Reporte mensual · $periodoEtiqueta",
                    color = EstiloApple.textoSecundario,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.acento)
                    .toqueApple(onClick = { onExportarCsv(seccionActiva) })
                    .padding(horizontal = 16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "Exportar Excel",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // ── 2. CUERPO: PORTADA 2×2 O PANTALLA DETALLADA DE LUJO ──
        if (seccionActiva == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TarjetaIndiceReporte(
                        titulo = "Resumen contable del mes",
                        cifra = fmtMonedaRep(moneda, res.utilidadNeta),
                        detalle = "Ganancia neta · Margen ${String.format(Locale.US, "%.1f", res.margenNeto)}%",
                        icono = Icons.Rounded.Payments,
                        color = if (res.utilidadNeta >= 0) EstiloApple.verde else EstiloApple.rojo,
                        onClick = { seccionActiva = SeccionReporteMensual.RESUMEN },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    TarjetaIndiceReporte(
                        titulo = "Turnos y cierres de caja",
                        cifra = "${sesiones.size} turnos",
                        detalle = "Dif. acumulada ${fmtMonedaRep(moneda, estado.dineroYCaja.diferenciaCajaTotal)}",
                        icono = Icons.Rounded.AccountBalanceWallet,
                        color = EstiloApple.indigo,
                        onClick = { seccionActiva = SeccionReporteMensual.CAJAS },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TarjetaIndiceReporte(
                        titulo = "Ventas y comprobantes",
                        cifra = fmtMonedaRep(moneda, res.ventasNetas),
                        detalle = "${ventas.size} comprobantes en el mes",
                        icono = Icons.AutoMirrored.Rounded.ReceiptLong,
                        color = EstiloApple.acento,
                        onClick = { seccionActiva = SeccionReporteMensual.VENTAS },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    TarjetaIndiceReporte(
                        titulo = "Compras a proveedores",
                        cifra = fmtMonedaRep(moneda, estado.compras.comprasNetas),
                        detalle = "${facturas.size} facturas registradas",
                        icono = Icons.Rounded.LocalShipping,
                        color = EstiloApple.ambar,
                        onClick = { seccionActiva = SeccionReporteMensual.COMPRAS },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                if (estado.fiado.hayDatosFiado) {
                    val fiado = estado.fiado
                    TarjetaIndiceReporte(
                        titulo = "Fiados y cuentas por cobrar",
                        cifra = if (fiado.saldoActualLegible) {
                            fmtMonedaRep(moneda, fiado.saldoPorCobrarActual)
                        } else {
                            "Sin leer"
                        },
                        detalle = if (fiado.saldoActualLegible) {
                            "${fiado.clientesConDeuda} clientes con deuda" +
                                if (fiado.cantidadVencidas > 0) " · ${fiado.cantidadVencidas} vencida(s)" else ""
                        } else {
                            "No se pudo leer el saldo actual"
                        },
                        icono = Icons.Rounded.AccountBalanceWallet,
                        color = if (fiado.montoVencido > 0.001) EstiloApple.ambar else EstiloApple.indigo,
                        onClick = { seccionActiva = SeccionReporteMensual.FIADOS },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            when (seccionActiva!!) {
                SeccionReporteMensual.RESUMEN -> VistaResumenEjecutivo(
                    estado = estado,
                    moneda = moneda,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 4.dp, bottom = 18.dp)
                )

                SeccionReporteMensual.CAJAS -> Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 4.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val difTotal = estado.dineroYCaja.diferenciaCajaTotal
                    val colorDifTotal = when {
                        abs(difTotal) < 0.01 -> EstiloApple.verde
                        difTotal < 0 -> EstiloApple.rojo
                        else -> EstiloApple.acento
                    }
                    CintaKpiReporte(
                        items = listOf(
                            ItemKpiCinta(
                                titulo = "Turnos del mes",
                                valor = "${sesiones.size}",
                                subtitulo = "${estado.dineroYCaja.cantidadTurnosCerrados} cerrados",
                                colorAcento = EstiloApple.indigo
                            ),
                            ItemKpiCinta(
                                titulo = "Esperado vs Contado",
                                valor = fmtMonedaRep(moneda, estado.dineroYCaja.cajaEsperadaTotal),
                                subtitulo = "Contado ${fmtMonedaRep(moneda, estado.dineroYCaja.cajaContadaTotal)}",
                                colorAcento = EstiloApple.acento
                            ),
                            ItemKpiCinta(
                                titulo = "Balance acumulado",
                                valor = if (abs(difTotal) < 0.01) "Cuadra" else fmtMonedaRep(moneda, difTotal),
                                subtitulo = "${estado.dineroYCaja.cantidadCajasConFaltante} falt. · ${estado.dineroYCaja.cantidadCajasConSobrante} sobr.",
                                colorAcento = colorDifTotal
                            )
                        )
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        val esAncho = maxWidth >= 820.dp
                        val sesionPanel = sesionSeleccionada

                        if (esAncho) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                VistaTurnosCaja(
                                    sesiones = sesiones,
                                    moneda = moneda,
                                    fmtFecha = fmtFecha,
                                    busqueda = busqueda,
                                    onBusquedaChange = { busqueda = it },
                                    filtro = filtroCajas,
                                    onFiltroChange = { filtroCajas = it },
                                    pagina = pagina,
                                    onCambiarPagina = { pagina = it },
                                    sesionSeleccionadaId = sesionPanel?.id,
                                    compactadoPorPanel = sesionPanel != null,
                                    onVerDetalleCaja = { sesionSeleccionada = it },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )

                                AnimatedVisibility(
                                    visible = sesionPanel != null,
                                    enter = expandHorizontally(
                                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                                        expandFrom = Alignment.End
                                    ) + fadeIn(tween(180)),
                                    exit = shrinkHorizontally(
                                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                                        shrinkTowards = Alignment.End
                                    ) + fadeOut(tween(140))
                                ) {
                                    sesionPanel?.let { sesion ->
                                        PanelLateralDetalleTurnoCaja(
                                            sesion = sesion,
                                            ventas = ventas,
                                            devoluciones = estado.listaDevoluciones,
                                            movimientos = estado.listaMovimientosCaja,
                                            monedaSimbolo = moneda,
                                            onVerDetalleVenta = onVerDetalleVenta,
                                            onCerrar = { sesionSeleccionada = null },
                                            modifier = Modifier.width(400.dp)
                                        )
                                    }
                                }
                            }
                        } else if (sesionPanel != null) {
                            PanelLateralDetalleTurnoCaja(
                                sesion = sesionPanel,
                                ventas = ventas,
                                devoluciones = estado.listaDevoluciones,
                                movimientos = estado.listaMovimientosCaja,
                                monedaSimbolo = moneda,
                                onVerDetalleVenta = onVerDetalleVenta,
                                onCerrar = { sesionSeleccionada = null },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            VistaTurnosCaja(
                                sesiones = sesiones,
                                moneda = moneda,
                                fmtFecha = fmtFecha,
                                busqueda = busqueda,
                                onBusquedaChange = { busqueda = it },
                                filtro = filtroCajas,
                                onFiltroChange = { filtroCajas = it },
                                pagina = pagina,
                                onCambiarPagina = { pagina = it },
                                sesionSeleccionadaId = null,
                                compactadoPorPanel = false,
                                onVerDetalleCaja = { sesionSeleccionada = it },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                SeccionReporteMensual.VENTAS -> VistaVentasReporte(
                    ventas = ventas,
                    estado = estado,
                    moneda = moneda,
                    fmtFecha = fmtFecha,
                    busqueda = busqueda,
                    onBusquedaChange = { busqueda = it },
                    filtro = filtroVentas,
                    onFiltroChange = { filtroVentas = it },
                    pagina = pagina,
                    onCambiarPagina = { pagina = it },
                    onVerDetalleVenta = onVerDetalleVenta,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 4.dp, bottom = 18.dp)
                )

                SeccionReporteMensual.COMPRAS -> VistaComprasReporte(
                    estado = estado,
                    moneda = moneda,
                    busqueda = busqueda,
                    onBusquedaChange = { busqueda = it },
                    filtro = filtroCompras,
                    onFiltroChange = { filtroCompras = it },
                    pagina = pagina,
                    onCambiarPagina = { pagina = it },
                    onVerDetalleCompra = { facturaSeleccionada = it },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 4.dp, bottom = 18.dp)
                )

                SeccionReporteMensual.FIADOS -> VistaFiadosReporte(
                    estado = estado,
                    moneda = moneda,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 4.dp, bottom = 18.dp)
                )
            }
        }
        }

        facturaSeleccionada?.let { factura ->
            DialogoDetalleFacturaCompra(
                factura = factura,
                monedaSimbolo = moneda,
                onCerrar = { facturaSeleccionada = null }
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 1. RESUMEN CONTABLE DEL MES (EJECUTIVO + BARRA DE DISTRIBUCIÓN)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun VistaResumenEjecutivo(
    estado: AnaliticaUiState.Exito,
    moneda: String,
    modifier: Modifier = Modifier
) {
    val res = estado.estadoResultado
    val colorGanancia = if (res.utilidadNeta >= 0) EstiloApple.verde else EstiloApple.rojo
    val gastosYFaltantes = (res.gastosOperativos + res.faltanteCaja).coerceAtLeast(0.0)
    val base = res.ventasNetas.coerceAtLeast(0.01)

    val pctCostoTarget = ((res.costoVentasCogs / base).toFloat()).coerceIn(0f, 1f)
    val pctGastosTarget = ((gastosYFaltantes / base).toFloat()).coerceIn(0f, (1f - pctCostoTarget).coerceAtLeast(0f))
    val pctNetoTarget = (1f - pctCostoTarget - pctGastosTarget).coerceAtLeast(0f)

    val pctCosto by animateFloatAsState(
        targetValue = pctCostoTarget,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "costoPct"
    )
    val pctGastos by animateFloatAsState(
        targetValue = pctGastosTarget,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "gastosPct"
    )
    val pctNeto by animateFloatAsState(
        targetValue = pctNetoTarget,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "netoPct"
    )

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Tarjeta Hero con ganancia neta y composición visual de ingresos
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Ganancia neta real",
                            color = EstiloApple.textoSecundario,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = fmtMonedaRep(moneda, res.utilidadNeta),
                            color = colorGanancia,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PastillaEstadoReporte(
                            texto = "Margen bruto ${String.format(Locale.US, "%.1f", res.margenBruto)}%",
                            color = EstiloApple.acento
                        )
                        PastillaEstadoReporte(
                            texto = "Margen neto ${String.format(Locale.US, "%.1f", res.margenNeto)}%",
                            color = colorGanancia
                        )
                    }
                }

                // Barra visual de composición sobre Ventas Netas
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                ) {
                    if (pctCosto > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(pctCosto)
                                .fillMaxHeight()
                                .background(EstiloApple.indigo)
                        )
                    }
                    if (pctGastos > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(pctGastos)
                                .fillMaxHeight()
                                .background(EstiloApple.ambar)
                        )
                    }
                    if (pctNeto > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(pctNeto)
                                .fillMaxHeight()
                                .background(colorGanancia)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LeyendaPunto("Costo mercadería", EstiloApple.indigo)
                    LeyendaPunto("Gastos y faltantes", EstiloApple.ambar)
                    LeyendaPunto("Ganancia neta", colorGanancia)
                    if (res.tieneCostosEstimados) {
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "Incluye costos estimados",
                            color = EstiloApple.textoMuted,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }

        // Dos tarjetas Bento lado a lado
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.weight(1.15f).fillMaxHeight()
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        text = "Estado de resultados",
                        color = EstiloApple.textoTitulo,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                    DivisorReporte()
                    FilaResumenReporte(
                        etiqueta = "Ventas netas (${estado.metricas.cantidadTransacciones} comp.)",
                        valor = fmtMonedaRep(moneda, res.ventasNetas),
                        colorPunto = EstiloApple.acento
                    )
                    DivisorReporte()
                    FilaResumenReporte(
                        etiqueta = "Costo de mercadería vendida",
                        valor = "− ${fmtMonedaRep(moneda, res.costoVentasCogs)}",
                        colorPunto = EstiloApple.indigo
                    )
                    DivisorReporte()
                    FilaResumenReporte(
                        etiqueta = "Utilidad bruta",
                        valor = fmtMonedaRep(moneda, res.utilidadBruta),
                        destacado = true
                    )
                    DivisorReporte()
                    FilaResumenReporte(
                        etiqueta = "Gastos operativos y faltantes",
                        valor = "− ${fmtMonedaRep(moneda, gastosYFaltantes)}",
                        colorPunto = EstiloApple.ambar
                    )
                    DivisorReporte()
                    FilaResumenReporte(
                        etiqueta = "Ganancia neta real",
                        valor = fmtMonedaRep(moneda, res.utilidadNeta),
                        colorValor = colorGanancia,
                        colorPunto = colorGanancia,
                        destacado = true
                    )
                }
            }

            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.weight(0.85f).fillMaxHeight()
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        text = "Pulso operativo del mes",
                        color = EstiloApple.textoTitulo,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                    DivisorReporte()
                    FilaResumenReporte(
                        etiqueta = "Ticket promedio",
                        valor = fmtMonedaRep(moneda, estado.metricas.ticketPromedio)
                    )
                    DivisorReporte()
                    FilaResumenReporte(
                        etiqueta = "Compras a proveedores",
                        valor = fmtMonedaRep(moneda, estado.compras.comprasNetas)
                    )
                    DivisorReporte()
                    FilaResumenReporte(
                        etiqueta = "Flujo neto de caja",
                        valor = fmtMonedaRep(moneda, estado.dineroYCaja.flujoNetoDinero)
                    )
                    DivisorReporte()
                    FilaResumenReporte(
                        etiqueta = "Turnos cerrados",
                        valor = "${estado.dineroYCaja.cantidadTurnosCerrados}"
                    )
                    DivisorReporte()
                    FilaResumenReporte(
                        etiqueta = "Diferencia acumulada de caja",
                        valor = fmtMonedaRep(moneda, estado.dineroYCaja.diferenciaCajaTotal),
                        colorValor = when {
                            abs(estado.dineroYCaja.diferenciaCajaTotal) < 0.01 -> EstiloApple.verde
                            estado.dineroYCaja.diferenciaCajaTotal < 0 -> EstiloApple.rojo
                            else -> EstiloApple.acento
                        }
                    )
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 2. TURNOS Y CIERRES DE CAJA
// ═════════════════════════════════════════════════════════════════════════════

private data class FilaFiadoReporte(
    val fechaMs: Long,
    val titulo: String,
    val detalle: String,
    val monto: Double,
    val esCargo: Boolean
)

@Composable
private fun VistaFiadosReporte(
    estado: AnaliticaUiState.Exito,
    moneda: String,
    modifier: Modifier = Modifier
) {
    val fiado = estado.fiado
    val fmtFecha = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    // Libro del período: cargos (ventas fiadas) + abonos cobrados, del más nuevo al más viejo.
    val libro = remember(estado.listaVentas, estado.listaMovimientosCaja) {
        val cargos = estado.listaVentas
            .filter { venta ->
                venta.estado != Venta.ESTADO_ANULADA &&
                    venta.pagos.any { it.tipoId.equals(CuentaCorrienteContrato.TIPO_PAGO, ignoreCase = true) }
            }
            .map { venta ->
                val montoFiado = venta.pagos
                    .filter { it.tipoId.equals(CuentaCorrienteContrato.TIPO_PAGO, ignoreCase = true) }
                    .sumOf { it.monto }
                FilaFiadoReporte(
                    fechaMs = venta.fechaHoraMs,
                    titulo = "Cargo · ${venta.numeroCompleto.ifBlank { "Venta" }}",
                    detalle = venta.cliente.nombre.ifBlank { "Cliente" },
                    monto = montoFiado,
                    esCargo = true
                )
            }
        val abonos = estado.listaMovimientosCaja
            .filter { mov ->
                mov.tipo == MovimientoCaja.TIPO_INGRESO &&
                    mov.metodoNombre.equals(CuentaCorrienteContrato.NOMBRE_VISIBLE, ignoreCase = true)
            }
            .map { mov ->
                FilaFiadoReporte(
                    fechaMs = mov.fechaMs,
                    titulo = "Abono · ${mov.metodoTipo.ifBlank { "Cobro" }}",
                    detalle = mov.motivo.ifBlank { "Cuenta corriente" },
                    monto = kotlin.math.abs(mov.monto),
                    esCargo = false
                )
            }
        (cargos + abonos).sortedByDescending { it.fechaMs }
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CintaKpiReporte(
            items = listOf(
                ItemKpiCinta(
                    titulo = "FIADO DEL PERÍODO",
                    valor = fmtMonedaRep(moneda, fiado.vendidoFiadoPeriodo),
                    subtitulo = if (fiado.ticketsFiadoPeriodo == 1) "1 venta" else "${fiado.ticketsFiadoPeriodo} ventas",
                    colorAcento = EstiloApple.indigo
                ),
                ItemKpiCinta(
                    titulo = "ABONOS DEL PERÍODO",
                    valor = if (fiado.abonosLegibles) fmtMonedaRep(moneda, fiado.abonosCobradosPeriodo) else "Sin leer",
                    subtitulo = if (fiado.cantidadAbonosPeriodo == 1) "1 abono" else "${fiado.cantidadAbonosPeriodo} abonos",
                    colorAcento = EstiloApple.verde
                ),
                ItemKpiCinta(
                    titulo = "POR COBRAR HOY",
                    valor = if (fiado.saldoActualLegible) fmtMonedaRep(moneda, fiado.saldoPorCobrarActual) else "Sin leer",
                    subtitulo = if (fiado.clientesConDeuda == 1) "1 cliente" else "${fiado.clientesConDeuda} clientes",
                    colorAcento = if (fiado.montoVencido > 0.001) EstiloApple.ambar else EstiloApple.indigo
                ),
                ItemKpiCinta(
                    titulo = "VENCIDO HOY",
                    valor = if (fiado.saldoActualLegible) fmtMonedaRep(moneda, fiado.montoVencido) else "Sin leer",
                    subtitulo = if (fiado.cantidadVencidas == 1) "1 cliente" else "${fiado.cantidadVencidas} clientes",
                    colorAcento = EstiloApple.ambar
                )
            )
        )

        // Resumen económico del período, en sus tres bandejas separadas.
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = "Control del período",
                    color = EstiloApple.textoTitulo,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
                DivisorReporte()
                FilaResumenReporte(
                    etiqueta = "Fiado vendido (por cobrar)",
                    valor = fmtMonedaRep(moneda, fiado.vendidoFiadoPeriodo),
                    colorPunto = EstiloApple.indigo
                )
                DivisorReporte()
                FilaResumenReporte(
                    etiqueta = "Abonos cobrados en el período",
                    valor = if (fiado.abonosLegibles) fmtMonedaRep(moneda, fiado.abonosCobradosPeriodo) else "Sin leer",
                    colorPunto = EstiloApple.verde
                )
                DivisorReporte()
                FilaResumenReporte(
                    etiqueta = "Neto del período (vendido − cobrado)",
                    valor = fmtMonedaRep(moneda, fiado.netoPeriodo),
                    destacado = true
                )
                DivisorReporte()
                FilaResumenReporte(
                    etiqueta = "Por cobrar hoy (toda la deuda viva)",
                    valor = if (fiado.saldoActualLegible) fmtMonedaRep(moneda, fiado.saldoPorCobrarActual) else "Sin leer",
                    destacado = true
                )
            }
        }

        // Quién debe hoy, del saldo mayor al menor.
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = "Quién debe hoy",
                    color = EstiloApple.textoTitulo,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
                DivisorReporte()
                when {
                    !fiado.saldoActualLegible -> Text(
                        text = "No se pudo leer la deuda actual de esta sede.",
                        color = EstiloApple.textoMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                    )
                    fiado.deudores.isEmpty() -> Text(
                        text = "Nadie debe hoy en esta sede. Toda cuenta está en cero.",
                        color = EstiloApple.textoMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                    )
                    else -> fiado.deudores.forEachIndexed { idx, deudor ->
                        if (idx > 0) DivisorReporte()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = deudor.nombre,
                                    color = EstiloApple.textoTitulo,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        deudor.documento.takeIf { it.isNotBlank() },
                                        if (deudor.venceMs > 0L) {
                                            "Vence ${fmtFecha.format(Date(deudor.venceMs))}"
                                        } else {
                                            null
                                        }
                                    ).joinToString(" · ").ifBlank { "Sin documento registrado" },
                                    color = EstiloApple.textoMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            PastillaEstadoReporte(
                                texto = if (deudor.estaVencida) "Vencida" else "Al día",
                                color = if (deudor.estaVencida) EstiloApple.ambar else EstiloApple.verde
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = fmtMonedaRep(moneda, deudor.saldo),
                                color = EstiloApple.textoTitulo,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }
            }
        }

        // Libro del período: cada cargo y cada abono, con su fecha real.
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = "Movimientos del período",
                    color = EstiloApple.textoTitulo,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
                DivisorReporte()
                if (libro.isEmpty()) {
                    Text(
                        text = "Sin cargos ni abonos de fiado en este período.",
                        color = EstiloApple.textoMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                    )
                } else {
                    libro.take(20).forEachIndexed { idx, fila ->
                        if (idx > 0) DivisorReporte()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = fila.titulo,
                                    color = EstiloApple.textoTitulo,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${if (fila.fechaMs > 0L) fmtFecha.format(Date(fila.fechaMs)) else "—"} · ${fila.detalle}",
                                    color = EstiloApple.textoMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "${if (fila.esCargo) "+" else "−"} ${fmtMonedaRep(moneda, fila.monto)}",
                                color = EstiloApple.textoTitulo,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                    if (libro.size > 20) {
                        Text(
                            text = "Mostrando los últimos 20 · el Excel exportado trae el libro completo.",
                            color = EstiloApple.textoMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = "Lo fiado es por cobrar: no suma al efectivo del día de la venta. El abono sí entró a caja en el turno que cobró y no es una venta nueva. El historial completo de cada cliente vive en Cuentas por cobrar.",
            color = EstiloApple.textoMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun VistaTurnosCaja(
    sesiones: List<CajaSesion>,
    moneda: String,
    fmtFecha: SimpleDateFormat,
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    filtro: FiltroCajas,
    onFiltroChange: (FiltroCajas) -> Unit,
    pagina: Int,
    onCambiarPagina: (Int) -> Unit,
    sesionSeleccionadaId: String? = null,
    compactadoPorPanel: Boolean = false,
    onVerDetalleCaja: (CajaSesion) -> Unit,
    modifier: Modifier = Modifier
) {
    val q = busqueda.trim()
    val filtradas = remember(sesiones, q, filtro) {
        sesiones.filter { s ->
            val abierta = s.estado.equals(CajaSesion.ESTADO_ABIERTA, ignoreCase = true)
            val dif = if (abierta) 0.0 else s.diferenciaEfectivo
            val pasaFiltro = when (filtro) {
                FiltroCajas.TODOS -> true
                FiltroCajas.ABIERTOS -> abierta
                FiltroCajas.CON_DIFERENCIA -> !abierta && abs(dif) >= 0.01
                FiltroCajas.CUADRADOS -> !abierta && abs(dif) < 0.01
            }
            val pasaBusqueda = q.isBlank() ||
                s.abiertoPorNombre.contains(q, ignoreCase = true) ||
                s.estado.contains(q, ignoreCase = true)
            pasaFiltro && pasaBusqueda
        }
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
            SeccionPaginadaReporte(
                busqueda = busqueda,
                onBusquedaChange = onBusquedaChange,
                marcador = "Buscar por cajero…",
                filtrosContent = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FiltroCajas.entries.forEach { f ->
                            PastillaFiltroReporte(
                                texto = f.etiqueta,
                                seleccionado = filtro == f,
                                onClick = { onFiltroChange(f) }
                            )
                        }
                    }
                },
                totalElementos = filtradas.size,
                pagina = pagina,
                onCambiarPagina = onCambiarPagina,
                vacioTexto = "No hay turnos de caja que coincidan con el filtro.",
                modifier = Modifier.fillMaxSize()
            ) { desde, hasta ->
                val slice = filtradas.subList(desde, hasta)
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(slice, key = { idx, s -> "caja_${s.id.ifBlank { "${desde}_$idx" }}" }) { idx, s ->
                        if (idx > 0) DivisorReporte()
                        val abierta = s.estado.equals(CajaSesion.ESTADO_ABIERTA, ignoreCase = true)
                        val seleccionado = sesionSeleccionadaId != null && sesionSeleccionadaId == s.id
                        val dif = if (abierta) 0.0 else s.diferenciaEfectivo
                        val (etiquetaEstado, colorEstado) = when {
                            abierta -> "En curso" to EstiloApple.acento
                            abs(dif) < 0.01 -> "Cuadra" to EstiloApple.verde
                            dif < 0 -> "Faltante" to EstiloApple.rojo
                            else -> "Sobrante" to EstiloApple.indigo
                        }
                        val nombre = s.abiertoPorNombre.ifBlank { "Cajero" }
                        val inicial = nombre.firstOrNull()?.uppercaseChar()?.toString() ?: "C"

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (seleccionado) EstiloApple.fondoPista else Color.Transparent
                                )
                                .toqueApple { onVerDetalleCaja(s) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colorEstado.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = inicial,
                                    color = colorEstado,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(modifier = Modifier.weight(1.35f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = nombre,
                                        color = EstiloApple.textoTitulo,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    PastillaEstadoReporte(texto = etiquetaEstado, color = colorEstado)
                                }
                                val ap = if (s.aperturaMs > 0L) fmtFecha.format(Date(s.aperturaMs)) else "—"
                                val ci = if (abierta) "Turno abierto" else if (s.cierreMs > 0L) fmtFecha.format(Date(s.cierreMs)) else "Cerrado"
                                Text(
                                    text = "$ap  →  $ci",
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 12.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }

                            if (!compactadoPorPanel) {
                                Row(
                                    modifier = Modifier.weight(1.25f),
                                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    DatoMiniReporte("Fondo", fmtMonedaRep(moneda, s.fondoInicial))
                                    if (!abierta) {
                                        DatoMiniReporte("Esperado", fmtMonedaRep(moneda, s.efectivoEsperado))
                                        DatoMiniReporte("Contado", fmtMonedaRep(moneda, s.efectivoContado))
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = when {
                                        abierta -> "Abierta"
                                        abs(dif) < 0.01 -> "Cuadra"
                                        else -> fmtMonedaRep(moneda, dif)
                                    },
                                    color = colorEstado,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.widthIn(min = 95.dp)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Ver detalle del turno",
                                    tint = EstiloApple.textoMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
}

// ═════════════════════════════════════════════════════════════════════════════
// 3. VENTAS Y COMPROBANTES
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun VistaVentasReporte(
    ventas: List<Venta>,
    estado: AnaliticaUiState.Exito,
    moneda: String,
    fmtFecha: SimpleDateFormat,
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    filtro: FiltroVentas,
    onFiltroChange: (FiltroVentas) -> Unit,
    pagina: Int,
    onCambiarPagina: (Int) -> Unit,
    onVerDetalleVenta: (Venta) -> Unit,
    modifier: Modifier = Modifier
) {
    val q = busqueda.trim()
    val anuladasCount = remember(ventas) {
        ventas.count { it.estado.equals(Venta.ESTADO_ANULADA, ignoreCase = true) }
    }
    val filtradas = remember(ventas, q, filtro) {
        ventas.filter { v ->
            val anulada = v.estado.equals(Venta.ESTADO_ANULADA, ignoreCase = true)
            val pasaFiltro = when (filtro) {
                FiltroVentas.TODOS -> true
                FiltroVentas.EMITIDOS -> !anulada
                FiltroVentas.ANULADOS -> anulada
            }
            val pasaBusqueda = q.isBlank() ||
                v.numeroCompleto.contains(q, ignoreCase = true) ||
                v.cliente.nombre.contains(q, ignoreCase = true) ||
                v.cliente.numeroDocumento.contains(q, ignoreCase = true)
            pasaFiltro && pasaBusqueda
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CintaKpiReporte(
            items = listOf(
                ItemKpiCinta(
                    titulo = "Ventas netas",
                    valor = fmtMonedaRep(moneda, estado.estadoResultado.ventasNetas),
                    subtitulo = "${estado.metricas.cantidadTransacciones} comp. efectivos",
                    colorAcento = EstiloApple.acento
                ),
                ItemKpiCinta(
                    titulo = "Total documentos",
                    valor = "${ventas.size}",
                    subtitulo = if (anuladasCount > 0) "$anuladasCount anulados" else "Sin anulaciones",
                    colorAcento = if (anuladasCount > 0) EstiloApple.ambar else EstiloApple.verde
                ),
                ItemKpiCinta(
                    titulo = "Ticket promedio",
                    valor = fmtMonedaRep(moneda, estado.metricas.ticketPromedio),
                    subtitulo = "Por comprobante",
                    colorAcento = EstiloApple.indigo
                )
            )
        )

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            SeccionPaginadaReporte(
                busqueda = busqueda,
                onBusquedaChange = onBusquedaChange,
                marcador = "Buscar comprobante, cliente o documento…",
                filtrosContent = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FiltroVentas.entries.forEach { f ->
                            PastillaFiltroReporte(
                                texto = f.etiqueta,
                                seleccionado = filtro == f,
                                onClick = { onFiltroChange(f) }
                            )
                        }
                    }
                },
                totalElementos = filtradas.size,
                pagina = pagina,
                onCambiarPagina = onCambiarPagina,
                vacioTexto = "No hay comprobantes que coincidan con el filtro.",
                modifier = Modifier.fillMaxSize()
            ) { desde, hasta ->
                val slice = filtradas.subList(desde, hasta)
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(slice, key = { idx, v -> "venta_${v.id.ifBlank { "${desde}_$idx" }}" }) { idx, v ->
                        if (idx > 0) DivisorReporte()
                        val anulada = v.estado.equals(Venta.ESTADO_ANULADA, ignoreCase = true)
                        val metodo = v.pagos.joinToString(" + ") { it.nombreMetodo.ifBlank { it.tipoId } }.ifBlank { "—" }
                        val sigla = v.tipoComprobante.take(3).uppercase(Locale.getDefault()).ifBlank { "DOC" }
                        val colorBadge = if (anulada) EstiloApple.rojo else EstiloApple.acento

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toqueApple { onVerDetalleVenta(v) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 44.dp, height = 34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colorBadge.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sigla,
                                    color = colorBadge,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(modifier = Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = v.numeroCompleto.ifBlank { v.tipoComprobante },
                                        color = EstiloApple.textoTitulo,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                    Text(
                                        text = "·  ${v.cliente.nombre.ifBlank { "Público general" }}",
                                        color = EstiloApple.textoSecundario,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (anulada) {
                                        PastillaEstadoReporte(texto = "Anulada", color = EstiloApple.rojo)
                                    } else if (v.totalDevueltoProrrateado > 0.01) {
                                        PastillaEstadoReporte(
                                            texto = "Dev. −${fmtMonedaRep(moneda, v.totalDevueltoProrrateado)}",
                                            color = EstiloApple.ambar
                                        )
                                    }
                                }
                                Text(
                                    text = "${if (v.fechaHoraMs > 0L) fmtFecha.format(Date(v.fechaHoraMs)) else "—"}  ·  $metodo",
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 12.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = fmtMonedaRep(moneda, v.total),
                                    color = if (anulada) EstiloApple.rojo else EstiloApple.textoTitulo,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Ver detalle",
                                    tint = EstiloApple.textoMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// 4. COMPRAS A PROVEEDORES
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun VistaComprasReporte(
    estado: AnaliticaUiState.Exito,
    moneda: String,
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    filtro: FiltroCompras,
    onFiltroChange: (FiltroCompras) -> Unit,
    pagina: Int,
    onCambiarPagina: (Int) -> Unit,
    onVerDetalleCompra: (FacturaCompra) -> Unit,
    modifier: Modifier = Modifier
) {
    val facturas = estado.compras.facturas
    val saldoTotalPorPagar = estado.compras.deudaPendienteProveedores
    val q = busqueda.trim()
    val filtradas = remember(facturas, q, filtro) {
        facturas.filter { f ->
            val saldo = f.saldoPendienteReal
            val pasaFiltro = when (filtro) {
                FiltroCompras.TODAS -> true
                FiltroCompras.POR_PAGAR -> saldo > 0.01
                FiltroCompras.PAGADAS -> saldo <= 0.01
            }
            val pasaBusqueda = q.isBlank() ||
                f.numeroFactura.contains(q, ignoreCase = true) ||
                f.proveedorNombre.contains(q, ignoreCase = true)
            pasaFiltro && pasaBusqueda
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CintaKpiReporte(
            items = listOf(
                ItemKpiCinta(
                    titulo = "Compras netas",
                    valor = fmtMonedaRep(moneda, estado.compras.comprasNetas),
                    subtitulo = "${facturas.size} facturas",
                    colorAcento = EstiloApple.ambar
                ),
                ItemKpiCinta(
                    titulo = "Facturas pagadas",
                    valor = "${facturas.count { it.saldoPendienteReal <= 0.01 }}",
                    subtitulo = "De ${facturas.size} en el mes",
                    colorAcento = EstiloApple.verde
                ),
                ItemKpiCinta(
                    titulo = "Saldo por pagar",
                    valor = if (saldoTotalPorPagar <= 0.01) "Al día" else fmtMonedaRep(moneda, saldoTotalPorPagar),
                    subtitulo = if (saldoTotalPorPagar <= 0.01) "Sin pendientes" else "A proveedores",
                    colorAcento = if (saldoTotalPorPagar <= 0.01) EstiloApple.verde else EstiloApple.ambar
                )
            )
        )

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            SeccionPaginadaReporte(
                busqueda = busqueda,
                onBusquedaChange = onBusquedaChange,
                marcador = "Buscar factura o proveedor…",
                filtrosContent = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FiltroCompras.entries.forEach { f ->
                            PastillaFiltroReporte(
                                texto = f.etiqueta,
                                seleccionado = filtro == f,
                                onClick = { onFiltroChange(f) }
                            )
                        }
                    }
                },
                totalElementos = filtradas.size,
                pagina = pagina,
                onCambiarPagina = onCambiarPagina,
                vacioTexto = "No hay facturas de compra que coincidan con el filtro.",
                modifier = Modifier.fillMaxSize()
            ) { desde, hasta ->
                val slice = filtradas.subList(desde, hasta)
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(slice, key = { idx, f -> "compra_${f.id.ifBlank { "${desde}_$idx" }}" }) { idx, f ->
                        if (idx > 0) DivisorReporte()
                        val totalReal = f.totalEfectivo
                        val pagadoReal = f.totalAbonadoReal
                        val saldo = f.saldoPendienteReal
                        val pagada = saldo <= 0.01
                        val progreso = if (totalReal > 0.01) (pagadoReal / totalReal).toFloat().coerceIn(0f, 1f) else 1f
                        val colorEstado = if (pagada) EstiloApple.verde else EstiloApple.ambar

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toqueApple { onVerDetalleCompra(f) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colorEstado.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalShipping,
                                    contentDescription = null,
                                    tint = colorEstado,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = f.proveedorNombre.ifBlank { "Proveedor" },
                                        color = EstiloApple.textoTitulo,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    PastillaEstadoReporte(
                                        texto = if (pagada) "Pagada" else "Por pagar",
                                        color = colorEstado
                                    )
                                }
                                Text(
                                    text = "${f.numeroFactura.ifBlank { "S/N" }}  ·  ${f.fechaRegistro.ifBlank { "—" }}  ·  ${f.condicionPago}",
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 12.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }

                            if (!pagada) {
                                Column(
                                    modifier = Modifier.width(120.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(EstiloApple.fondoPista)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(progreso)
                                                .fillMaxHeight()
                                                .background(EstiloApple.ambar)
                                        )
                                    }
                                    Text(
                                        text = "Falta ${fmtMonedaRep(moneda, saldo)}",
                                        color = EstiloApple.ambar,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = fmtMonedaRep(moneda, f.totalEfectivo),
                                    color = EstiloApple.textoTitulo,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.widthIn(min = 95.dp)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Ver detalle de compra",
                                    tint = EstiloApple.textoMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// COMPONENTES COMPARTIDOS (ESTILO APPLE / M3E)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun TarjetaIndiceReporte(
    titulo: String,
    cifra: String,
    detalle: String,
    icono: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .toqueApple(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icono, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = EstiloApple.textoMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = titulo,
                color = EstiloApple.textoSecundario,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = cifra,
                color = EstiloApple.textoTitulo,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = detalle,
                color = EstiloApple.textoMuted,
                fontSize = 12.5.sp,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

private data class ItemKpiCinta(
    val titulo: String,
    val valor: String,
    val subtitulo: String,
    val colorAcento: Color
)

@Composable
private fun CintaKpiReporte(
    items: List<ItemKpiCinta>,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .fillMaxHeight()
                            .padding(vertical = 2.dp)
                            .background(EstiloApple.separador.copy(alpha = 0.7f))
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(item.colorAcento)
                        )
                        Text(
                            text = item.titulo,
                            color = EstiloApple.textoSecundario,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = item.valor,
                            color = EstiloApple.textoTitulo,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1
                        )
                        Text(
                            text = item.subtitulo,
                            color = EstiloApple.textoMuted,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PastillaEstadoReporte(
    texto: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(
            text = texto,
            color = color,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun PastillaFiltroReporte(
    texto: String,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (seleccionado) EstiloApple.acento else EstiloApple.fondoPista)
            .toqueApple(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = texto,
            color = if (seleccionado) Color.White else EstiloApple.textoSecundario,
            fontSize = 12.5.sp,
            fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun DatoMiniReporte(
    etiqueta: String,
    valor: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = etiqueta,
            color = EstiloApple.textoMuted,
            fontSize = 11.sp
        )
        Text(
            text = valor,
            color = EstiloApple.textoTitulo,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun LeyendaPunto(
    etiqueta: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = etiqueta,
            color = EstiloApple.textoSecundario,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun SeccionPaginadaReporte(
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    marcador: String,
    filtrosContent: @Composable () -> Unit,
    totalElementos: Int,
    pagina: Int,
    onCambiarPagina: (Int) -> Unit,
    vacioTexto: String,
    modifier: Modifier = Modifier,
    contenido: @Composable (desde: Int, hasta: Int) -> Unit
) {
    val totalPaginas = ((totalElementos + TAMANO_PAGINA_REPORTE - 1) / TAMANO_PAGINA_REPORTE).coerceAtLeast(1)
    val paginaSegura = pagina.coerceIn(1, totalPaginas)
    val desde = ((paginaSegura - 1) * TAMANO_PAGINA_REPORTE).coerceAtMost(totalElementos)
    val hasta = (desde + TAMANO_PAGINA_REPORTE).coerceAtMost(totalElementos)

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            val cabeceraEnUnaFila = maxWidth >= 820.dp

            if (cabeceraEnUnaFila) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BuscadorApple(
                        texto = busqueda,
                        onTextoCambiado = onBusquedaChange,
                        marcador = marcador,
                        forma = CircleShape,
                        modifier = Modifier
                            .widthIn(min = 210.dp, max = 320.dp)
                            .height(38.dp)
                    )

                    filtrosContent()

                    Spacer(modifier = Modifier.weight(1f))

                    if (totalElementos > TAMANO_PAGINA_REPORTE) {
                        ControlesPaginacionReporte(paginaSegura, totalPaginas, onCambiarPagina)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BuscadorApple(
                            texto = busqueda,
                            onTextoCambiado = onBusquedaChange,
                            marcador = marcador,
                            forma = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        )
                        if (totalElementos > TAMANO_PAGINA_REPORTE) {
                            ControlesPaginacionReporte(paginaSegura, totalPaginas, onCambiarPagina)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        filtrosContent()
                    }
                }
            }
        }

        DivisorReporte()

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (totalElementos == 0) {
                TextoVacioSeccion(vacioTexto)
            } else {
                contenido(desde, hasta)
            }
        }
    }
}

@Composable
private fun FilaResumenReporte(
    etiqueta: String,
    valor: String,
    colorValor: Color = EstiloApple.textoTitulo,
    colorPunto: Color? = null,
    destacado: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (colorPunto != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(colorPunto)
                )
            }
            Text(
                text = etiqueta,
                color = if (destacado) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                fontSize = if (destacado) 14.sp else 13.5.sp,
                fontWeight = if (destacado) FontWeight.SemiBold else FontWeight.Normal
            )
        }
        Text(
            text = valor,
            color = colorValor,
            fontSize = if (destacado) 15.5.sp else 14.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun DivisorReporte() {
    HorizontalDivider(
        color = EstiloApple.separador.copy(alpha = 0.6f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(horizontal = 20.dp)
    )
}

@Composable
private fun TextoVacioSeccion(texto: String) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = texto, color = EstiloApple.textoMuted, fontSize = 13.5.sp)
    }
}

private fun fmtMonedaRep(moneda: String, valor: Double): String =
    if (valor < 0) "−$moneda ${String.format(Locale.US, "%,.2f", abs(valor))}"
    else "$moneda ${String.format(Locale.US, "%,.2f", valor)}"

@Composable
private fun ControlesPaginacionReporte(
    paginaSegura: Int,
    totalPaginas: Int,
    onCambiarPagina: (Int) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista.copy(alpha = if (paginaSegura > 1) 1f else 0.45f))
                .toqueApple(enabled = paginaSegura > 1) { onCambiarPagina(paginaSegura - 1) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.ChevronLeft,
                contentDescription = "Anterior",
                tint = if (paginaSegura > 1) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                modifier = Modifier.size(17.dp)
            )
        }
        Text(
            text = "$paginaSegura / $totalPaginas",
            color = EstiloApple.textoSecundario,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            softWrap = false,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista.copy(alpha = if (paginaSegura < totalPaginas) 1f else 0.45f))
                .toqueApple(enabled = paginaSegura < totalPaginas) { onCambiarPagina(paginaSegura + 1) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = "Siguiente",
                tint = if (paginaSegura < totalPaginas) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}
