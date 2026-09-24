package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.BadgeEstadoVenta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TabFiltroVenta(
    label: String,
    conteo: Int,
    seleccionado: Boolean,
    colorActivo: Color = FDColors.Primary,
    onClick: () -> Unit
) {
    Surface(
        color = if (seleccionado) colorActivo.copy(alpha = 0.12f) else FDColors.InputBackground.copy(alpha = 0.5f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (seleccionado) colorActivo else FDColors.Border.copy(alpha = 0.5f)
        ),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium),
                color = if (seleccionado) colorActivo else FDColors.TextPrimary
            )
            Surface(
                color = if (seleccionado) colorActivo else FDColors.Border,
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = conteo.toString(),
                    style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = if (seleccionado) FDColors.PrimaryText else FDColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
fun TablaLibroDiarioVentas(
    ventas: List<Venta>,
    periodo: String,
    totalEmitidos: Int,
    boletasCount: Int,
    facturasCount: Int,
    conDevolucionCount: Int,
    anuladosCount: Int,
    boletas: List<Venta>,
    facturas: List<Venta>,
    conDevolucion: List<Venta>,
    anulados: List<Venta>,
    onVerDetalleVenta: (Venta) -> Unit,
    modifier: Modifier = Modifier
) {
    var tabSeleccionado by remember { mutableStateOf("TODOS") }
    var filtroBusqueda by remember { mutableStateOf("") }
    var paginaActual by remember { mutableIntStateOf(1) }
    val itemsPorPagina = 25

    val ventasFiltradasPorTab = remember(tabSeleccionado, ventas, boletas, facturas, conDevolucion, anulados) {
        when (tabSeleccionado) {
            "BOLETAS" -> boletas
            "FACTURAS" -> facturas
            "CON_DEVOLUCION" -> conDevolucion
            "ANULADOS" -> anulados
            else -> ventas
        }
    }

    val ventasFiltradas = remember(ventasFiltradasPorTab, filtroBusqueda) {
        if (filtroBusqueda.isBlank()) ventasFiltradasPorTab
        else {
            val q = filtroBusqueda.trim()
            ventasFiltradasPorTab.filter {
                it.numeroCompleto.contains(q, ignoreCase = true) ||
                    it.cliente.nombre.contains(q, ignoreCase = true) ||
                    it.cliente.numeroDocumento.contains(q, ignoreCase = true) ||
                    it.cajeroNombre.contains(q, ignoreCase = true) ||
                    it.anulacionMotivo.contains(q, ignoreCase = true) ||
                    it.numeroNotaCredito.contains(q, ignoreCase = true) ||
                    it.devolucionMotivo.contains(q, ignoreCase = true) ||
                    it.devolucionNumeroNotaCredito.contains(q, ignoreCase = true)
            }
        }
    }

    LaunchedEffect(tabSeleccionado, filtroBusqueda) {
        paginaActual = 1
    }

    val totalPaginas = remember(ventasFiltradas.size) {
        maxOf(1, (ventasFiltradas.size + itemsPorPagina - 1) / itemsPorPagina)
    }

    LaunchedEffect(totalPaginas) {
        if (paginaActual > totalPaginas) paginaActual = totalPaginas
    }

    val ventasPaginadas = remember(ventasFiltradas, paginaActual) {
        val start = (paginaActual - 1) * itemsPorPagina
        ventasFiltradas.drop(start).take(itemsPorPagina)
    }

    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cabecera superior con título y buscador
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "LIBRO DIARIO DE COMPROBANTES EMITIDOS",
                        style = FDType.Heading2.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "Historial auditable de boletas y facturas ($totalEmitidos comprobantes en $periodo)",
                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary
                    )
                }

                Surface(
                    color = FDColors.InputBackground,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (filtroBusqueda.isNotBlank()) FDColors.Primary else FDColors.Border
                    ),
                    modifier = Modifier
                        .width(300.dp)
                        .height(40.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Buscar",
                            tint = if (filtroBusqueda.isNotBlank()) FDColors.Primary else FDColors.TextTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (filtroBusqueda.isEmpty()) {
                                Text(
                                    text = "Buscar serie, cliente, motivo...",
                                    style = FDType.Caption.copy(fontSize = 11.5.sp),
                                    color = FDColors.TextTertiary
                                )
                            }
                            BasicTextField(
                                value = filtroBusqueda,
                                onValueChange = { filtroBusqueda = it },
                                singleLine = true,
                                textStyle = FDType.BodySmall.copy(
                                    fontSize = 12.sp,
                                    color = FDColors.TextPrimary,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(FDColors.Primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (filtroBusqueda.isNotBlank()) {
                            IconButton(
                                onClick = { filtroBusqueda = "" },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Limpiar",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Pestañas de filtrado rápido
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TabFiltroVenta("Todos", totalEmitidos, tabSeleccionado == "TODOS") { tabSeleccionado = "TODOS" }
                TabFiltroVenta("Boletas", boletasCount, tabSeleccionado == "BOLETAS", FDColors.Primary) { tabSeleccionado = "BOLETAS" }
                TabFiltroVenta("Facturas", facturasCount, tabSeleccionado == "FACTURAS", FDColors.Success) { tabSeleccionado = "FACTURAS" }
                TabFiltroVenta("Con Devolución", conDevolucionCount, tabSeleccionado == "CON_DEVOLUCION", FDColors.Warning) { tabSeleccionado = "CON_DEVOLUCION" }
                TabFiltroVenta("Anulados", anuladosCount, tabSeleccionado == "ANULADOS", FDColors.Error) { tabSeleccionado = "ANULADOS" }
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.35f))

            // Encabezados de tabla
            Surface(
                color = FDColors.SurfaceElevated,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("FECHA Y HORA", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(1.2f))
                    Text("COMPROBANTE", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(1.5f))
                    Text("CLIENTE", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(2.0f))
                    Text("MEDIO PAGO", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(1.3f))
                    Text("CAJERO", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(1.3f))
                    Text("ESTADO", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), color = FDColors.TextSecondary, modifier = Modifier.weight(1.1f))
                    Text("TOTAL (S/)", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End), color = FDColors.TextSecondary, modifier = Modifier.weight(1.1f))
                }
            }

            // Filas de comprobantes
            if (ventasPaginadas.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (filtroBusqueda.isNotBlank()) "No se encontraron comprobantes para '$filtroBusqueda'" else "Sin comprobantes en esta categoría",
                        style = FDType.Caption,
                        color = FDColors.TextTertiary
                    )
                }
            } else {
                val formatoHora = remember { SimpleDateFormat("dd/MM HH:mm", Locale.US).apply { timeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria() } }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ventasPaginadas.forEachIndexed { idx, v ->
                        val fechaStr = if (v.fechaHoraMs > 0) formatoHora.format(Date(v.fechaHoraMs)) else v.diaClave
                        val primerMetodo = v.pagos.firstOrNull()?.nombreMetodo?.ifBlank { v.pagos.firstOrNull()?.tipoId } ?: "Sin registro"
                        val metodoResumen = if (v.pagos.size > 1) "$primerMetodo (+${v.pagos.size - 1})" else primerMetodo

                        Surface(
                            color = if (idx % 2 == 1) FDColors.Background else FDColors.Surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onVerDetalleVenta(v) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = fechaStr,
                                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                    color = FDColors.TextSecondary,
                                    modifier = Modifier.weight(1.2f)
                                )

                                Column(modifier = Modifier.weight(1.5f)) {
                                    Text(
                                        text = v.numeroCompleto.ifBlank { "S/N" },
                                        style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary
                                    )
                                    Text(
                                        text = v.tipoComprobante,
                                        style = FDType.Caption.copy(fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold),
                                        color = if (v.tipoComprobante == "FACTURA") FDColors.Success else FDColors.Primary
                                    )
                                }

                                Column(modifier = Modifier.weight(2.0f)) {
                                    Text(
                                        text = v.cliente.nombre.ifBlank { "Consumidor Final" },
                                        style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (v.cliente.numeroDocumento.isNotBlank()) {
                                        Text(
                                            text = "${v.cliente.tipoDocumento}: ${v.cliente.numeroDocumento}",
                                            style = FDType.Caption.copy(fontSize = 8.5.sp),
                                            color = FDColors.TextTertiary
                                        )
                                    }
                                }

                                Text(
                                    text = metodoResumen,
                                    style = FDType.Caption.copy(fontSize = 10.sp),
                                    color = FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1.3f)
                                )

                                Text(
                                    text = v.cajeroNombre.ifBlank { "Cajero" },
                                    style = FDType.Caption.copy(fontSize = 10.sp),
                                    color = FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1.3f)
                                )

                                Column(
                                    modifier = Modifier.weight(1.1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    BadgeEstadoVenta(v.estado)
                                    if (v.estado == Venta.ESTADO_ANULADA && v.anulacionMotivo.isNotBlank()) {
                                        Text(
                                            text = v.anulacionMotivo,
                                            style = FDType.Caption.copy(fontSize = 8.sp, fontWeight = FontWeight.Medium),
                                            color = FDColors.Error,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else if (v.totalDevueltoProrrateado > 0.0 || v.devolucionMotivo.isNotBlank()) {
                                        val devTexto = if (v.devolucionMotivo.isNotBlank()) {
                                            "Dev: ${v.devolucionMotivo}"
                                        } else {
                                            "-${v.simbolo} %.2f dev.".format(Locale.US, v.totalDevueltoProrrateado)
                                        }
                                        Text(
                                            text = devTexto,
                                            style = FDType.Caption.copy(fontSize = 8.sp, fontWeight = FontWeight.Medium),
                                            color = FDColors.Warning,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1.1f), horizontalAlignment = Alignment.End) {
                                    if (v.estado == Venta.ESTADO_ANULADA) {
                                        Text(
                                            text = "${v.simbolo} 0.00",
                                            style = FDType.BodySmall.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.End
                                            ),
                                            color = FDColors.Error
                                        )
                                        Text(
                                            text = "Orig: ${v.simbolo} %.2f".format(Locale.US, v.total),
                                            style = FDType.Caption.copy(fontSize = 8.5.sp),
                                            color = FDColors.TextTertiary
                                        )
                                    } else {
                                        val netoFila = (v.total - v.totalDevueltoProrrateado).coerceAtLeast(0.0)
                                        Text(
                                            text = "${v.simbolo} %.2f".format(Locale.US, netoFila),
                                            style = FDType.BodySmall.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.End
                                            ),
                                            color = FDColors.Primary
                                        )
                                        if (v.totalDevueltoProrrateado > 0.0) {
                                            Text(
                                                text = "Emitido: ${v.simbolo} %.2f".format(Locale.US, v.total),
                                                style = FDType.Caption.copy(fontSize = 8.5.sp),
                                                color = FDColors.TextTertiary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Paginador
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val startIdx = (paginaActual - 1) * itemsPorPagina + 1
                    val endIdx = minOf(paginaActual * itemsPorPagina, ventasFiltradas.size)

                    Text(
                        text = "Mostrando $startIdx - $endIdx de ${ventasFiltradas.size} comprobantes",
                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (paginaActual > 1) paginaActual-- },
                            enabled = paginaActual > 1,
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.ChevronLeft, null, modifier = Modifier.size(16.dp))
                            Text("Anterior", style = FDType.Caption.copy(fontSize = 10.sp))
                        }

                        Surface(
                            color = FDColors.InputBackground,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, FDColors.Border)
                        ) {
                            Text(
                                text = "$paginaActual / $totalPaginas",
                                style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        OutlinedButton(
                            onClick = { if (paginaActual < totalPaginas) paginaActual++ },
                            enabled = paginaActual < totalPaginas,
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Siguiente", style = FDType.Caption.copy(fontSize = 10.sp))
                            Icon(Icons.Default.ChevronRight, null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
