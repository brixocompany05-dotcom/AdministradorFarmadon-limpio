package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.Calendar
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.Filter
import compose.icons.feathericons.Search
import compose.icons.feathericons.Truck
import compose.icons.feathericons.X
import com.app.administradorfarmadon.compras.ui.componentes.historial.recordarFlingHistorialControlado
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.app.administradorfarmadon.compartido.ui.teclado.viora.rememberCampoTextoViora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.compras.logica.EstadoDirectorioFacturasVacio
import com.app.administradorfarmadon.compras.logica.FiltroEstadoFactura
import com.app.administradorfarmadon.compras.logica.FiltroProveedorFactura
import com.app.administradorfarmadon.compras.logica.OpcionProveedorFactura
import com.app.administradorfarmadon.compras.logica.ResumenFinancieroCuentas
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVacioDirectorioFacturas
import com.app.administradorfarmadon.compras.ui.componentes.comun.NOMBRES_MESES
import com.app.administradorfarmadon.compras.ui.componentes.comun.PopoverMesComprasPadre
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.DocumentoConError
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Columna izquierda de Facturas / Cuentas por Pagar bajo el estándar 2026
 * «Interfaz Táctil, Visual y Silenciosa» (`12-cerebro-diseno` §R31).
 *
 * - **Una sola capa limpia:** sin cajas anidadas para las métricas del mes.
 * - **Estado visual con micro-gráfico:** barra proporcional de balance mensual
 *   (Abonado vs. Por pagar / Vencido) con números tabulares (`tnum`).
 * - **Segmented control iOS:** filtro de estado (*Todas · Por vencer · Vencidas · Pagadas*)
 *   con píldora flotante en vez de botones negros sueltos.
 */
@Composable
fun PanelDirectorioFacturas(
    facturasMostradas: List<FacturaCompra>,
    facturaSeleccionadaId: String?,
    resumenFinanciero: ResumenFinancieroCuentas,
    anioSeleccionado: Int,
    mesSeleccionado: Int,
    onAbrirSelectorMes: () -> Unit = {},
    onCambiarMes: ((anio: Int, mes: Int) -> Unit)? = null,
    filtroEstado: String,
    onFiltroEstadoChange: (String) -> Unit,
    filtroProveedor: String = FiltroProveedorFactura.TODOS,
    opcionesProveedor: List<OpcionProveedorFactura> = emptyList(),
    onFiltroProveedorChange: (String) -> Unit = {},
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    onSeleccionarFactura: (String) -> Unit,
    simboloMoneda: String,
    totalFacturasPeriodo: Int,
    totalFacturasHistorico: Int,
    documentosConError: List<DocumentoConError>,
    listaState: LazyListState,
    cargando: Boolean = false,
    errorEscucha: String? = null,
    onReintentar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val nombreMes = "${NOMBRES_MESES[mesSeleccionado]} $anioSeleccionado"
    val nombreMesCorto = "${NOMBRES_MESES[mesSeleccionado].take(3)} $anioSeleccionado"
    var popoverMesAbierto by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1360.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── A. Barra superior única: buscador compacto a la izquierda | KPIs compactos + selector mes a la derecha ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BuscadorFacturasApple(
                    busqueda = busqueda,
                    onBusquedaChange = onBusquedaChange,
                    modifier = Modifier.width(340.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    ResumenCompactoFacturas(
                        resumen = resumenFinanciero,
                        simboloMoneda = simboloMoneda,
                        cargando = cargando
                    )

                    SelectorMesFacturasApple(
                        nombreMesCorto = nombreMes,
                        popoverMesAbierto = popoverMesAbierto,
                        onAbrir = {
                            if (onCambiarMes != null) popoverMesAbierto = true
                            else onAbrirSelectorMes()
                        },
                        onDismissPopover = { popoverMesAbierto = false },
                        anioSeleccionado = anioSeleccionado,
                        mesSeleccionado = mesSeleccionado,
                        onCambiarMes = onCambiarMes
                    )
                }
            }

            if (documentosConError.isNotEmpty()) {
                AvisoDocumentosConError(documentosConError)
            }

            if (facturasMostradas.isNotEmpty() && errorEscucha != null) {
                AvisoErrorActualizacion(
                    error = errorEscucha,
                    onReintentar = onReintentar
                )
            }

            // ── C. Libro de facturas unificado (Inset Grouped Ledger Card) ──
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = if (FDColors.isDark) 0.dp else 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val esTablaCompleta = maxWidth >= 640.dp
                    val esToolbarAmplia = maxWidth >= 720.dp

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Toolbar limpia dentro de la tarjeta: solo estados a la izquierda y proveedor a la derecha
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (esToolbarAmplia) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SegmentosEstadoFacturasApple(
                                        filtroEstado = filtroEstado,
                                        resumen = resumenFinanciero,
                                        onFiltroEstadoChange = onFiltroEstadoChange,
                                        compacto = false
                                    )
                                    SelectorProveedorFacturasM3E(
                                        filtroProveedor = filtroProveedor,
                                        opcionesProveedor = opcionesProveedor,
                                        onFiltroProveedorChange = onFiltroProveedorChange
                                    )
                                }
                            } else {
                                SegmentosEstadoFacturasApple(
                                    filtroEstado = filtroEstado,
                                    resumen = resumenFinanciero,
                                    onFiltroEstadoChange = onFiltroEstadoChange,
                                    compacto = true
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    SelectorProveedorFacturasM3E(
                                        filtroProveedor = filtroProveedor,
                                        opcionesProveedor = opcionesProveedor,
                                        onFiltroProveedorChange = onFiltroProveedorChange
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            color = EstiloApple.separador.copy(alpha = 0.35f),
                            thickness = 0.5.dp
                        )

                        // Cabecera estructurada espaciosa de 3 bloques + chevron
                        if (esTablaCompleta) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(EstiloApple.fondoPista.copy(alpha = 0.55f))
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                EncabezadoColumnaFactura("PROVEEDOR Y COMPROBANTE", Modifier.weight(0.44f))
                                EncabezadoColumnaFactura("ESTADO Y VENCIMIENTO", Modifier.weight(0.30f))
                                EncabezadoColumnaFactura(
                                    "SALDO",
                                    Modifier.weight(0.22f),
                                    alineacion = TextAlign.End
                                )
                                Box(modifier = Modifier.width(24.dp))
                            }
                            HorizontalDivider(
                                color = EstiloApple.separador.copy(alpha = 0.35f),
                                thickness = 0.5.dp
                            )
                        }

                        // Lista de comprobantes
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            if (facturasMostradas.isEmpty()) {
                                EstadoVacioFacturas(
                                    cargando = cargando,
                                    errorEscucha = errorEscucha,
                                    onReintentar = onReintentar,
                                    nombreMes = nombreMes,
                                    filtroEstado = filtroEstado,
                                    busqueda = busqueda,
                                    totalFacturasPeriodo = totalFacturasPeriodo,
                                    totalFacturasHistorico = totalFacturasHistorico,
                                    onAbrirSelectorMes = {
                                        if (onCambiarMes != null) {
                                            popoverMesAbierto = true
                                        } else {
                                            onAbrirSelectorMes()
                                        }
                                    },
                                    onFiltroEstadoChange = onFiltroEstadoChange,
                                    onFiltroProveedorChange = onFiltroProveedorChange,
                                    filtroProveedor = filtroProveedor,
                                    onBusquedaChange = onBusquedaChange
                                )
                            } else {
                                val itemsFacturaUi = remember(facturasMostradas, simboloMoneda) {
                                    facturasMostradas.map { mapearItemFacturaUi(it, simboloMoneda) }
                                }
                                LazyColumn(
                                    state = listaState,
                                    flingBehavior = recordarFlingHistorialControlado(),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(itemsFacturaUi, key = { _, it -> it.id }) { index, itemFactura ->
                                        val seleccionada = itemFactura.id == (facturaSeleccionadaId ?: "")
                                        TarjetaFacturaLista(
                                            item = itemFactura,
                                            estaSeleccionada = seleccionada,
                                            esTablaCompleta = esTablaCompleta,
                                            onSeleccionar = {
                                                if (seleccionada) onSeleccionarFactura("")
                                                else onSeleccionarFactura(itemFactura.id)
                                            }
                                        )
                                        if (index < itemsFacturaUi.lastIndex) {
                                            HorizontalDivider(
                                                color = EstiloApple.separador.copy(alpha = 0.28f),
                                                thickness = 0.5.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Pie limpio dentro de la tarjeta
                        HorizontalDivider(
                            color = EstiloApple.separador.copy(alpha = 0.35f),
                            thickness = 0.5.dp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EstiloApple.fondoPista.copy(alpha = 0.4f))
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Mostrando ${facturasMostradas.size} de $totalFacturasPeriodo comprobantes · $nombreMesCorto",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = FDColors.TextTertiary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EncabezadoColumnaFactura(
    texto: String,
    modifier: Modifier = Modifier,
    alineacion: TextAlign = TextAlign.Start
) {
    Text(
        text = texto,
        style = EstiloApple.auxiliar.copy(
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp
        ),
        color = FDColors.TextTertiary,
        textAlign = alineacion,
        maxLines = 1,
        modifier = modifier
    )
}

@Composable
private fun BuscadorFacturasApple(
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val estadoTexto = rememberTextoSincronizado(busqueda, onBusquedaChange)
    val textoVisible = estadoTexto.value.text

    Surface(
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = FeatherIcons.Search,
                contentDescription = null,
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            BasicTextFieldAutoAjustable(
                value = estadoTexto.value,
                onValueChange = { estadoTexto.onValueChange(it) },
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 14.5.sp,
                    color = FDColors.TextPrimary
                ),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .vioraKeyboard(
                        idCampo = "dir_buscar_factura",
                        etiqueta = "Buscar factura",
                        valorActual = textoVisible,
                        modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                        placeholder = "Buscar N° de factura o proveedor…",
                        alCambiarValor = { estadoTexto.onTextoDirecto(it) }
                    ),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (textoVisible.isEmpty()) {
                            Text(
                                text = "Buscar N° de factura o proveedor…",
                                style = EstiloApple.auxiliar.copy(fontSize = 14.5.sp),
                                color = FDColors.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (busqueda.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .toqueApple(enabled = true, onClick = { onBusquedaChange("") }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Limpiar búsqueda",
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectorMesFacturasApple(
    nombreMesCorto: String,
    popoverMesAbierto: Boolean,
    onAbrir: () -> Unit,
    onDismissPopover: () -> Unit,
    anioSeleccionado: Int,
    mesSeleccionado: Int,
    onCambiarMes: ((anio: Int, mes: Int) -> Unit)?
) {
    Box {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .height(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .toqueApple(enabled = true, onClick = onAbrir)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = FeatherIcons.Calendar,
                    contentDescription = "Elegir mes",
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = nombreMesCorto,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextPrimary
                )
                Icon(
                    imageVector = FeatherIcons.ChevronDown,
                    contentDescription = null,
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        if (onCambiarMes != null) {
            PopoverMesComprasPadre(
                expandido = popoverMesAbierto,
                onDismissRequest = onDismissPopover,
                anioInicial = anioSeleccionado,
                mesInicial = mesSeleccionado + 1,
                permitirMesesPasados = true,
                permitirMesesFuturos = false,
                onMesSeleccionado = { anio, mes1Indexed ->
                    onCambiarMes(anio, mes1Indexed - 1)
                    onDismissPopover()
                }
            )
        }
    }
}

@Composable
private fun ResumenCompactoFacturas(
    resumen: ResumenFinancieroCuentas,
    simboloMoneda: String,
    cargando: Boolean
) {
    val pendiente = resumen.montoPendientePeriodo.coerceAtLeast(0.0)
    val vencido = resumen.montoVencidoPeriodo.coerceAtLeast(0.0)
    val abonado = resumen.montoPagadoPeriodo.coerceAtLeast(0.0)

    val textoDeuda = if (cargando) "—" else "$simboloMoneda " + String.format(Locale.US, "%,.2f", pendiente)
    val textoVencido = if (cargando) "—" else "$simboloMoneda " + String.format(Locale.US, "%,.2f", vencido)
    val textoAbonado = if (cargando) "—" else "$simboloMoneda " + String.format(Locale.US, "%,.2f", abonado)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        KpiInlineFactura(
            titulo = "Por pagar",
            monto = textoDeuda,
            puntoColor = null,
            colorMonto = FDColors.TextPrimary
        )
        Box(
            modifier = Modifier
                .height(26.dp)
                .width(0.5.dp)
                .background(EstiloApple.separador.copy(alpha = 0.55f))
        )
        KpiInlineFactura(
            titulo = "Vencido",
            monto = textoVencido,
            puntoColor = if (vencido > 0.01) EstiloApple.rojo else EstiloApple.verde,
            colorMonto = if (vencido > 0.01) EstiloApple.rojo else FDColors.TextPrimary
        )
        Box(
            modifier = Modifier
                .height(26.dp)
                .width(0.5.dp)
                .background(EstiloApple.separador.copy(alpha = 0.55f))
        )
        KpiInlineFactura(
            titulo = "Abonado",
            monto = textoAbonado,
            puntoColor = null,
            colorMonto = FDColors.TextPrimary
        )
    }
}

@Composable
private fun KpiInlineFactura(
    titulo: String,
    monto: String,
    puntoColor: Color?,
    colorMonto: Color
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (puntoColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(puntoColor)
                )
            }
            Text(
                text = titulo,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = FDColors.TextTertiary,
                maxLines = 1
            )
        }
        Text(
            text = monto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = colorMonto,
            maxLines = 1
        )
    }
}

/**
 * Resumen financiero del mes sin tarjetas anidadas: tres métricas limpias con números
 * tabulares y una micro-barra gráfica de balance (Abonado vs. Por pagar / Vencido).
 */
@Composable
private fun ResumenVisualMesFacturas(
    resumen: ResumenFinancieroCuentas,
    simboloMoneda: String,
    cargando: Boolean
) {
    val pendiente = resumen.montoPendientePeriodo.coerceAtLeast(0.0)
    val vencido = resumen.montoVencidoPeriodo.coerceAtLeast(0.0)
    val abonado = resumen.montoPagadoPeriodo.coerceAtLeast(0.0)
    val totalFacturado = (pendiente + abonado).coerceAtLeast(0.0)

    val pctPendiente = if (!cargando && totalFacturado > 0.01) (pendiente / totalFacturado).toFloat().coerceIn(0f, 1f) else 0f
    val pctVencido = if (!cargando && totalFacturado > 0.01) (vencido / totalFacturado).toFloat().coerceIn(0f, 1f) else 0f
    val pctAbonado = if (!cargando && totalFacturado > 0.01) (abonado / totalFacturado).toFloat().coerceIn(0f, 1f) else 0f
    val pctAbonadoInt = (pctAbonado * 100f).toInt()

    val textoDeuda = if (cargando) "—" else "$simboloMoneda " + String.format(Locale.US, "%,.2f", pendiente)
    val textoVencido = if (cargando) "—" else "$simboloMoneda " + String.format(Locale.US, "%,.2f", vencido)
    val textoAbonado = if (cargando) "—" else "$simboloMoneda " + String.format(Locale.US, "%,.2f", abonado)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = if (FDColors.isDark) 0.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            WidgetKpiFacturaApple(
                titulo = "Por pagar",
                monto = textoDeuda,
                subtitulo = if (resumen.pendientesDelPeriodo == 1) "1 comprobante activo" else "${resumen.pendientesDelPeriodo} comprobantes activos",
                puntoColor = null,
                colorSubtitulo = FDColors.TextTertiary,
                fraccionBarra = pctPendiente,
                colorBarra = FDColors.TextPrimary.copy(alpha = 0.72f),
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(0.5.dp)
                    .background(EstiloApple.separador.copy(alpha = 0.55f))
            )
            WidgetKpiFacturaApple(
                titulo = "Vencido",
                monto = textoVencido,
                subtitulo = if (vencido > 0.01) {
                    if (resumen.vencidasDelPeriodo == 1) "1 comprobante vencido" else "${resumen.vencidasDelPeriodo} comprobantes vencidos"
                } else {
                    "Sin retrasos"
                },
                puntoColor = if (vencido > 0.01) EstiloApple.rojo else EstiloApple.verde,
                colorSubtitulo = if (vencido > 0.01) EstiloApple.rojo else FDColors.TextSecondary,
                fraccionBarra = pctVencido,
                colorBarra = EstiloApple.rojo,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(0.5.dp)
                    .background(EstiloApple.separador.copy(alpha = 0.55f))
            )
            WidgetKpiFacturaApple(
                titulo = "Abonado en el mes",
                monto = textoAbonado,
                subtitulo = "$pctAbonadoInt% liquidado",
                puntoColor = null,
                colorSubtitulo = FDColors.TextTertiary,
                fraccionBarra = pctAbonado,
                colorBarra = EstiloApple.acento,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WidgetKpiFacturaApple(
    titulo: String,
    monto: String,
    subtitulo: String,
    puntoColor: Color?,
    colorSubtitulo: Color,
    fraccionBarra: Float,
    colorBarra: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 22.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = titulo,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = FDColors.TextSecondary,
                maxLines = 1
            )
            Text(
                text = monto,
                style = EstiloApple.cifra.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (puntoColor != null) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(puntoColor)
                    )
                }
                Text(
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.sp,
                        fontWeight = if (puntoColor == EstiloApple.rojo) FontWeight.Medium else FontWeight.Normal,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colorSubtitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val pista = EstiloApple.fondoPista
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
        ) {
            val radio = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = pista, topLeft = Offset.Zero, size = size, cornerRadius = radio)
            if (fraccionBarra > 0f) {
                drawRoundRect(
                    color = colorBarra,
                    topLeft = Offset.Zero,
                    size = Size(size.width * fraccionBarra, size.height),
                    cornerRadius = radio
                )
            }
        }
    }
}

/**
 * Control segmentado estilo iOS (`12-cerebro-diseno` §R31 §2) para alternar
 * entre Todas, Por vencer, Vencidas y Pagadas sin botones oscuros pesados.
 */
@Composable
private fun SegmentosEstadoFacturasApple(
    filtroEstado: String,
    resumen: ResumenFinancieroCuentas,
    onFiltroEstadoChange: (String) -> Unit,
    compacto: Boolean = false
) {
    val opciones = listOf(
        Triple(FiltroEstadoFactura.TODAS, "Todas", resumen.totalDelPeriodo),
        Triple(FiltroEstadoFactura.PENDIENTES, "Por vencer", resumen.pendientesDelPeriodo),
        Triple(FiltroEstadoFactura.VENCIDAS, "Vencidas", resumen.vencidasDelPeriodo),
        Triple(FiltroEstadoFactura.PAGADAS, "Pagadas", resumen.pagadasDelPeriodo)
    )

    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(10.dp),
        modifier = if (compacto) Modifier.fillMaxWidth() else Modifier
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            opciones.forEach { (clave, etiqueta, conteo) ->
                val seleccionado = filtroEstado == clave
                Surface(
                    onClick = { onFiltroEstadoChange(clave) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (seleccionado) EstiloApple.segmentoActivo else Color.Transparent,
                    shadowElevation = if (seleccionado && !FDColors.isDark) 1.dp else 0.dp,
                    modifier = if (compacto) Modifier.weight(1f) else Modifier
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = if (compacto) 6.dp else 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = etiqueta,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.5.sp,
                                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (seleccionado) FDColors.TextPrimary else FDColors.TextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (conteo > 0 || seleccionado) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "$conteo",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (seleccionado) FDColors.TextSecondary else FDColors.TextTertiary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Aviso compacto de documentos ilegibles, con scroll propio si hay varios. */
@Composable
private fun AvisoDocumentosConError(
    documentos: List<DocumentoConError>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(EstiloApple.ambar.copy(alpha = 0.08f))
            .heightIn(max = 150.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = FeatherIcons.AlertTriangle,
                contentDescription = null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Revisar ${documentos.size} documento(s) ilegible(s)",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                color = FDColors.TextPrimary
            )
        }
        documentos.forEach { doc ->
            Text(
                text = "${doc.id} · ${doc.motivo}" + if (doc.fecha.isNotBlank()) " · ${doc.fecha}" else "",
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 21.dp)
            )
        }
    }
}

/** Aviso de actualización fallida cuando ya hay facturas en pantalla (R3/R19). */
@Composable
private fun AvisoErrorActualizacion(
    error: String,
    onReintentar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(EstiloApple.rojo.copy(alpha = 0.08f))
            .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = FeatherIcons.AlertTriangle,
            contentDescription = null,
            tint = EstiloApple.rojo,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = "No se pudo actualizar en vivo: $error",
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = FDColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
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
 * Estados vacíos honestos del directorio: carga (sin CircularProgressIndicator Material),
 * error real, mes sin comprobantes, filtro sin coincidencias o historial realmente vacío.
 */
@Composable
private fun EstadoVacioFacturas(
    cargando: Boolean,
    errorEscucha: String?,
    onReintentar: () -> Unit,
    nombreMes: String,
    filtroEstado: String,
    busqueda: String,
    totalFacturasPeriodo: Int,
    totalFacturasHistorico: Int,
    onAbrirSelectorMes: () -> Unit,
    onFiltroEstadoChange: (String) -> Unit,
    onFiltroProveedorChange: (String) -> Unit = {},
    filtroProveedor: String = FiltroProveedorFactura.TODOS,
    onBusquedaChange: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        when (clasificarEstadoVacioDirectorioFacturas(cargando, errorEscucha)) {
            EstadoDirectorioFacturasVacio.CARGANDO -> {
                Text(
                    text = "Cargando facturas…",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
            EstadoDirectorioFacturasVacio.ERROR -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.AlertTriangle,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "No se pudieron cargar las facturas",
                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                        color = EstiloApple.rojo,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = errorEscucha.orEmpty(),
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    BotonPastilla(
                        texto = "Reintentar",
                        onClick = onReintentar,
                        principal = true
                    )
                }
            }
            EstadoDirectorioFacturasVacio.SIN_RESULTADOS -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.Filter,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(28.dp)
                    )
                    when {
                        totalFacturasHistorico == 0 -> {
                            Text(
                                text = "Aún no hay facturas registradas",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                                color = FDColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Cuando recibas mercadería con factura o anexes un comprobante a un pedido, aparecerá aquí.",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                color = FDColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                        totalFacturasPeriodo == 0 -> {
                            Text(
                                text = "Sin comprobantes en $nombreMes",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                                color = FDColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Elige otro mes en el calendario superior.",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                color = FDColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            BotonPastilla(
                                texto = "Elegir otro mes",
                                onClick = onAbrirSelectorMes,
                                destacado = true
                            )
                        }
                        else -> {
                            Text(
                                text = "Sin comprobantes para este filtro",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                                color = FDColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            val etiquetaEstado = when (filtroEstado) {
                                FiltroEstadoFactura.PENDIENTES -> "Por vencer"
                                FiltroEstadoFactura.VENCIDAS -> "Vencidas"
                                FiltroEstadoFactura.PAGADAS -> "Pagadas"
                                else -> "Todas"
                            }
                            val detalleBusqueda = if (busqueda.isNotBlank()) " · «$busqueda»" else ""
                            Text(
                                text = "$etiquetaEstado · $nombreMes$detalleBusqueda",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                color = FDColors.TextTertiary,
                                textAlign = TextAlign.Center
                            )
                            BotonPastilla(
                                texto = "Limpiar filtros",
                                onClick = {
                                    onBusquedaChange("")
                                    onFiltroEstadoChange(FiltroEstadoFactura.TODAS)
                                    onFiltroProveedorChange(FiltroProveedorFactura.TODOS)
                                },
                                destacado = true
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Selector expresivo M3E + Apple para filtrar comprobantes por proveedor específico,
 * «Con proveedor» o «Sin proveedor», sin llenar la barra de múltiples chips horizontales.
 */
@Composable
private fun SelectorProveedorFacturasM3E(
    filtroProveedor: String,
    opcionesProveedor: List<OpcionProveedorFactura>,
    onFiltroProveedorChange: (String) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }
    var consultaProveedor by remember { mutableStateOf("") }

    val activo = filtroProveedor != FiltroProveedorFactura.TODOS
    val etiquetaBoton = remember(filtroProveedor, opcionesProveedor) {
        when {
            filtroProveedor == FiltroProveedorFactura.SIN_PROVEEDOR -> "Sin proveedor"
            filtroProveedor == FiltroProveedorFactura.CON_PROVEEDOR -> "Con proveedor"
            filtroProveedor.startsWith(FiltroProveedorFactura.PREFIJO_PROVEEDOR) -> {
                opcionesProveedor.firstOrNull { it.clave == filtroProveedor }?.nombre
                    ?: filtroProveedor.substringAfter("|").ifBlank { "Proveedor" }
            }
            else -> "Todos los proveedores"
        }
    }

    val opcionesFiltradas = remember(opcionesProveedor, consultaProveedor) {
        val q = consultaProveedor.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) opcionesProveedor
        else opcionesProveedor.filter { it.nombre.lowercase(Locale.ROOT).contains(q) }
    }

    val colorFondoPill by animateColorAsState(
        targetValue = if (activo) EstiloApple.acento.copy(alpha = 0.13f) else EstiloApple.fondoPista,
        animationSpec = tween(180),
        label = "bgFiltroProv"
    )
    val colorTextoPill = if (activo) EstiloApple.acento else FDColors.TextPrimary

    Box {
        Surface(
            color = colorFondoPill,
            shape = CircleShape,
            border = if (activo) BorderStroke(0.8.dp, EstiloApple.acento.copy(alpha = 0.38f)) else null,
            modifier = Modifier
                .height(36.dp)
                .clip(CircleShape)
                .clickable {
                    consultaProveedor = ""
                    expandido = true
                }
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 12.dp,
                    end = if (activo) 8.dp else 11.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = FeatherIcons.Truck,
                    contentDescription = "Filtrar por proveedor",
                    tint = if (activo) EstiloApple.acento else FDColors.TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = etiquetaBoton,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 12.5.sp,
                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = colorTextoPill,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 200.dp)
                )
                if (activo) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.acento.copy(alpha = 0.16f))
                            .clickable { onFiltroProveedorChange(FiltroProveedorFactura.TODOS) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = "Quitar filtro de proveedor",
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = FeatherIcons.ChevronDown,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        if (expandido) {
            Dialog(
                onDismissRequest = { expandido = false },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                AplicarBloqueoTecladoVentana()
                ContenedorVentanaConTecladoViora(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { expandido = false },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
                        shadowElevation = 20.dp,
                        modifier = Modifier
                            .padding(horizontal = 24.dp, vertical = 16.dp)
                            .widthIn(min = 340.dp, max = 420.dp)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Encabezado del inspector M3E
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Filtrar por proveedor",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = FDColors.TextPrimary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (activo) {
                                        Text(
                                            text = "Restablecer",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = EstiloApple.acento,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable {
                                                    onFiltroProveedorChange(FiltroProveedorFactura.TODOS)
                                                    expandido = false
                                                }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(
                                        onClick = { expandido = false },
                                        shape = CircleShape,
                                        color = EstiloApple.fondoPista,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = FeatherIcons.X,
                                                contentDescription = "Cerrar filtro de proveedor",
                                                tint = FDColors.TextSecondary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Selector M3E expresivo de 3 segmentos conectados (Todos / Con / Sin)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EstiloApple.fondoPista,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    listOf(
                                        FiltroProveedorFactura.TODOS to "Todos",
                                        FiltroProveedorFactura.CON_PROVEEDOR to "Con prov.",
                                        FiltroProveedorFactura.SIN_PROVEEDOR to "Sin prov."
                                    ).forEach { (clave, titulo) ->
                                        val sel = filtroProveedor == clave
                                        Surface(
                                            onClick = {
                                                onFiltroProveedorChange(clave)
                                                if (clave == FiltroProveedorFactura.SIN_PROVEEDOR || clave == FiltroProveedorFactura.TODOS) {
                                                    expandido = false
                                                }
                                            },
                                            shape = RoundedCornerShape(11.dp),
                                            color = if (sel) EstiloApple.segmentoActivo else Color.Transparent,
                                            shadowElevation = if (sel && !FDColors.isDark) 1.dp else 0.dp,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = titulo,
                                                style = EstiloApple.auxiliar.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium
                                                ),
                                                color = if (sel) EstiloApple.acento else FDColors.TextSecondary,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Buscador conectado al teclado iPadOS/físico según preferencia del usuario
                            val campoProveedor = rememberCampoTextoViora(
                                idCampo = "facturas_buscar_proveedor",
                                valorActual = consultaProveedor
                            )
                            Surface(
                                shape = CircleShape,
                                color = EstiloApple.fondoPista,
                                border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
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
                                        tint = FDColors.TextTertiary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    BasicTextFieldAutoAjustable(
                                        value = campoProveedor.value,
                                        onValueChange = { nuevo ->
                                            campoProveedor.onValueChange(nuevo)
                                            consultaProveedor = nuevo.text
                                        },
                                        textStyle = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            color = FDColors.TextPrimary
                                        ),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .vioraKeyboard(
                                                idCampo = "facturas_buscar_proveedor",
                                                etiqueta = "Buscar proveedor",
                                                valorActual = consultaProveedor,
                                                modo = ModoTecladoViora.ALFANUMERICO,
                                                placeholder = "Buscar proveedor específico…",
                                                alCambiarValor = { consultaProveedor = it }
                                            ),
                                        decorationBox = { inner ->
                                            Box(contentAlignment = Alignment.CenterStart) {
                                                if (consultaProveedor.isEmpty()) {
                                                    Text(
                                                        text = "Buscar proveedor específico…",
                                                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                                        color = FDColors.TextTertiary
                                                    )
                                                }
                                                inner()
                                            }
                                        }
                                    )
                                    if (consultaProveedor.isNotEmpty()) {
                                        Icon(
                                            imageVector = FeatherIcons.X,
                                            contentDescription = "Limpiar búsqueda",
                                            tint = FDColors.TextTertiary,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { consultaProveedor = "" }
                                        )
                                    }
                                }
                            }

                            // Lista limpia M3E de proveedores del mes
                            val opcionesRealesFiltradas = opcionesFiltradas.filter { !it.esSinProveedor }
                            val opcionSinProv = opcionesFiltradas.firstOrNull { it.esSinProveedor }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (opcionesRealesFiltradas.isEmpty() && opcionSinProv == null) {
                                    Text(
                                        text = "Sin proveedores que coincidan",
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                        color = FDColors.TextTertiary,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                    )
                                } else {
                                    opcionesRealesFiltradas.forEach { opcion ->
                                        val sel = filtroProveedor == opcion.clave
                                        val iniciales = opcion.nombre
                                            .split(" ")
                                            .filter { it.isNotBlank() }
                                            .take(2)
                                            .joinToString("") { it.take(1).uppercase(Locale.ROOT) }
                                            .ifBlank { "PR" }

                                        Surface(
                                            onClick = {
                                                onFiltroProveedorChange(opcion.clave)
                                                expandido = false
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (sel) EstiloApple.acento.copy(alpha = 0.12f) else EstiloApple.fondoPista.copy(alpha = 0.55f),
                                            border = if (sel) BorderStroke(0.7.dp, EstiloApple.acento.copy(alpha = 0.35f)) else null,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (sel) EstiloApple.acento else EstiloApple.fondoTarjeta
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = iniciales,
                                                        style = EstiloApple.auxiliar.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = if (sel) Color.White else FDColors.TextSecondary
                                                    )
                                                }

                                                Text(
                                                    text = opcion.nombre,
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 13.sp,
                                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (sel) EstiloApple.acento else FDColors.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )

                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (sel) EstiloApple.acento.copy(alpha = 0.16f) else EstiloApple.fondoTarjeta
                                                ) {
                                                    Text(
                                                        text = "${opcion.cantidadFacturas}",
                                                        style = EstiloApple.auxiliar.copy(
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        color = if (sel) EstiloApple.acento else FDColors.TextSecondary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }

                                                if (sel) {
                                                    Icon(
                                                        imageVector = FeatherIcons.Check,
                                                        contentDescription = null,
                                                        tint = EstiloApple.acento,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (opcionSinProv != null) {
                                        val selSin = filtroProveedor == FiltroProveedorFactura.SIN_PROVEEDOR
                                        Surface(
                                            onClick = {
                                                onFiltroProveedorChange(FiltroProveedorFactura.SIN_PROVEEDOR)
                                                expandido = false
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selSin) EstiloApple.ambar.copy(alpha = 0.14f) else EstiloApple.fondoPista.copy(alpha = 0.55f),
                                            border = if (selSin) BorderStroke(0.7.dp, EstiloApple.ambar.copy(alpha = 0.4f)) else null,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(EstiloApple.ambar.copy(alpha = 0.18f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "SP",
                                                        style = EstiloApple.auxiliar.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = EstiloApple.ambar
                                                    )
                                                }
                                                Text(
                                                    text = "Sin proveedor",
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 13.sp,
                                                        fontWeight = if (selSin) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (selSin) EstiloApple.ambar else FDColors.TextPrimary,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Surface(
                                                    shape = CircleShape,
                                                    color = EstiloApple.fondoTarjeta
                                                ) {
                                                    Text(
                                                        text = "${opcionSinProv.cantidadFacturas}",
                                                        style = EstiloApple.auxiliar.copy(
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        color = FDColors.TextSecondary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                                if (selSin) {
                                                    Icon(
                                                        imageVector = FeatherIcons.Check,
                                                        contentDescription = null,
                                                        tint = EstiloApple.ambar,
                                                        modifier = Modifier.size(14.dp)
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
