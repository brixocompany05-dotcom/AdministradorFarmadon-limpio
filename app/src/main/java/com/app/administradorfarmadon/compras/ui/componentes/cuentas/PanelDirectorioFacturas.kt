package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.EstadoDirectorioFacturasVacio
import com.app.administradorfarmadon.compras.logica.FiltroEstadoFactura
import com.app.administradorfarmadon.compras.logica.ResumenFinancieroCuentas
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVacioDirectorioFacturas
import com.app.administradorfarmadon.compras.ui.componentes.comun.NOMBRES_MESES
import com.app.administradorfarmadon.compras.ui.componentes.comun.PopoverMesComprasPadre
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.DocumentoConError
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PillSeleccion
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Columna izquierda de Facturas / Cuentas por Pagar.
 *
 * Navegación por mes, igual que el Historial de pedidos: una tarjeta abre el
 * selector de mes y tocarlo aplica el filtro al instante. Debajo, un resumen
 * tipográfico (sin tarjeta gigante) y los chips de estado. El directorio ocupa
 * el resto.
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
    val s = recordarMedidaAdaptativa()
    val nombreMes = "${NOMBRES_MESES[mesSeleccionado]} $anioSeleccionado"
    val nombreMesCorto = "${NOMBRES_MESES[mesSeleccionado].take(3)} $anioSeleccionado"
    var popoverMesAbierto by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(s.gapSmall)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BuscadorApple(
                texto = busqueda,
                onTextoCambiado = onBusquedaChange,
                marcador = "N° de factura o comprobante…",
                modifier = Modifier.weight(1f)
            )
            Box {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, if (FDColors.isDark) FDColors.BorderStrong else Color(0x26000000)),
                    modifier = Modifier
                        .height(s.inputMinH)
                        .clip(RoundedCornerShape(10.dp))
                        .toqueApple(enabled = true, onClick = {
                            if (onCambiarMes != null) {
                                popoverMesAbierto = true
                            } else {
                                onAbrirSelectorMes()
                            }
                        })
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Elegir mes",
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = nombreMesCorto,
                            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary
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
        }

        ResumenCompactoFacturas(
            resumen = resumenFinanciero,
            simboloMoneda = simboloMoneda,
            cargando = cargando
        )

        SeparadorFino()

        ChipsEstadoFacturas(
            filtroEstado = filtroEstado,
            resumen = resumenFinanciero,
            onFiltroEstadoChange = onFiltroEstadoChange
        )

        if (documentosConError.isNotEmpty()) {
            AvisoDocumentosConError(documentosConError)
        }

        if (facturasMostradas.isNotEmpty() && errorEscucha != null) {
            AvisoErrorActualizacion(
                error = errorEscucha,
                onReintentar = onReintentar
            )
        }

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
                    onBusquedaChange = onBusquedaChange
                )
            } else {
                LazyColumn(
                    state = listaState,
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(facturasMostradas, key = { it.id }) { factura ->
                        TarjetaFacturaLista(
                            factura = factura,
                            estaSeleccionada = factura.id == (facturaSeleccionadaId ?: ""),
                            simboloMoneda = simboloMoneda,
                            onSeleccionar = { onSeleccionarFactura(factura.id) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Resumen tipográfico compacto del mes en tres columnas: deuda, vencido y
 * abonado. Sin tarjeta y sin robarle altura a la lista.
 */
@Composable
private fun ResumenCompactoFacturas(
    resumen: ResumenFinancieroCuentas,
    simboloMoneda: String,
    cargando: Boolean
) {
    val hayDeuda = resumen.montoPendientePeriodo > 0.01
    val hayVencido = resumen.montoVencidoPeriodo > 0.01
    val textoDeuda = if (cargando) "—" else "$simboloMoneda " + String.format(Locale.US, "%,.2f", resumen.montoPendientePeriodo)
    val textoVencido = if (cargando) "—" else "$simboloMoneda " + String.format(Locale.US, "%,.2f", resumen.montoVencidoPeriodo)
    val textoAbonado = if (cargando) "—" else "$simboloMoneda " + String.format(Locale.US, "%,.2f", resumen.montoPagadoPeriodo)

    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricaResumenFactura(
                etiqueta = "Por pagar",
                valor = textoDeuda,
                color = if (hayDeuda) FDColors.TextPrimary else FDColors.TextSecondary,
                tamano = 12.5.sp,
                modifier = Modifier.weight(1f)
            )
            MetricaResumenFactura(
                etiqueta = "Vencido",
                valor = textoVencido,
                color = if (hayVencido) FDColors.Error else FDColors.TextSecondary,
                tamano = 12.5.sp,
                modifier = Modifier.weight(1f)
            )
            MetricaResumenFactura(
                etiqueta = "Abonado",
                valor = textoAbonado,
                color = if (resumen.montoPagadoPeriodo > 0.01) FDColors.Success else FDColors.TextSecondary,
                tamano = 12.5.sp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Una métrica del resumen compacto: tarjeta pequeña limpia estilo Apple. */
@Composable
private fun MetricaResumenFactura(
    etiqueta: String,
    valor: String,
    color: Color,
    tamano: TextUnit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = etiqueta.uppercase(),
                style = EstiloApple.tituloGrupo.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp),
                color = FDColors.TextTertiary
            )
            Text(
                text = valor,
                style = EstiloApple.cuerpo.copy(fontSize = tamano, fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Chips de estado con conteo estilo Apple Pill: idéntico al mockup. */
@Composable
private fun ChipsEstadoFacturas(
    filtroEstado: String,
    resumen: ResumenFinancieroCuentas,
    onFiltroEstadoChange: (String) -> Unit
) {
    val opciones = listOf(
        Triple(FiltroEstadoFactura.TODAS, "Todas", resumen.totalDelPeriodo),
        Triple(FiltroEstadoFactura.PENDIENTES, "Por vencer", resumen.pendientesDelPeriodo),
        Triple(FiltroEstadoFactura.VENCIDAS, "Vencidas", resumen.vencidasDelPeriodo),
        Triple(FiltroEstadoFactura.PAGADAS, "Pagadas", resumen.pagadasDelPeriodo)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        opciones.forEach { (clave, etiqueta, conteo) ->
            val seleccionado = filtroEstado == clave
            Surface(
                onClick = { onFiltroEstadoChange(clave) },
                shape = RoundedCornerShape(20.dp),
                color = if (seleccionado) {
                    if (FDColors.isDark) EstiloApple.acento else Color(0xFF1C1C1E)
                } else {
                    EstiloApple.fondoPista
                },
                border = if (seleccionado) null else BorderStroke(0.5.dp, Color(0x1F000000))
            ) {
                Text(
                    text = "$etiqueta ($conteo)",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.sp,
                        fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (seleccionado) Color.White else FDColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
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
                imageVector = Icons.Default.Warning,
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
            imageVector = Icons.Default.Warning,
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
 * Estados vacíos honestos del directorio: carga, error real, mes sin
 * comprobantes, filtro sin coincidencias o historial realmente vacío.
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
                        text = "Cargando facturas…",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
            EstadoDirectorioFacturasVacio.ERROR -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(32.dp)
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
                        imageVector = Icons.Default.FilterListOff,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(32.dp)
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
                                text = "Cuando recibas mercadería con factura o anexes un comprobante a un pedido, aparecerá aquí para controlar sus vencimientos y pagos.",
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
                                text = "Ese mes no tiene facturas registradas. Elige otro mes en el calendario.",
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
                                FiltroEstadoFactura.PENDIENTES -> "Pendientes"
                                FiltroEstadoFactura.VENCIDAS -> "Vencidas"
                                FiltroEstadoFactura.PAGADAS -> "Pagadas"
                                else -> "Todas"
                            }
                            val detalleBusqueda = if (busqueda.isNotBlank()) " · buscando «$busqueda»" else ""
                            Text(
                                text = "Viendo: $etiquetaEstado · $nombreMes$detalleBusqueda",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                color = FDColors.TextTertiary,
                                textAlign = TextAlign.Center
                            )
                            BotonPastilla(
                                texto = "Limpiar filtros",
                                onClick = {
                                    onBusquedaChange("")
                                    onFiltroEstadoChange(FiltroEstadoFactura.TODAS)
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
