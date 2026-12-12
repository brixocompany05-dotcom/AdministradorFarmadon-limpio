package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun TabFiltroVenta(
    label: String,
    conteo: Int,
    seleccionado: Boolean,
    colorActivo: Color = EstiloApple.acento,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (seleccionado) EstiloApple.textoTitulo else EstiloApple.fondoPista,
        shape = RoundedCornerShape(50),
        border = if (seleccionado) null else BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.heightIn(min = 30.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 12.sp,
                    fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (seleccionado) EstiloApple.fondoTarjeta else EstiloApple.textoSecundario
                ),
                maxLines = 1
            )
            Text(
                text = conteo.toString(),
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = if (seleccionado) EstiloApple.fondoTarjeta.copy(alpha = 0.85f) else EstiloApple.textoMuted
                )
            )
        }
    }
}

/**
 * Tabla auditable del libro diario de comprobantes emitidos.
 * Integra buscador en tiempo real, pestañas de filtrado por tipo,
 * encabezados contables, filas individuales de comprobante y paginador reactivo (R18/R25).
 *
 * @param ventas Lista de comprobantes emitidos en el período.
 * @param periodo Etiqueta legible del período.
 * @param totalEmitidos Conteo de comprobantes totales.
 * @param boletasCount Cantidad de boletas.
 * @param facturasCount Cantidad de facturas.
 * @param conDevolucionCount Cantidad con devolución asociada.
 * @param anuladosCount Cantidad de ventas anuladas.
 * @param boletas Sublista filtrada de boletas.
 * @param facturas Sublista filtrada de facturas.
 * @param conDevolucion Sublista filtrada de ventas con devolución.
 * @param anulados Sublista filtrada de ventas anuladas.
 * @param onVerDetalleVenta Callback para inspeccionar comprobante en modal.
 * @param monedaSimbolo Símbolo monetario canónico del contrato.
 * @param modifier Modificador visual Compose.
 */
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
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    var tabSeleccionado by remember { mutableStateOf("TODOS") }
    var filtroBusqueda by remember { mutableStateOf("") }
    var paginaActual by remember { mutableIntStateOf(1) }
    // Página corta: la lista nunca se vuelve una columna interminable y el
    // scroll es el de toda la pantalla, no el de un bloque.
    val itemsPorPagina = 10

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

    // Cálculo reactivo puro derivado de la página efectiva para evitar parpadeos tardíos en UI (R18/R25)
    val paginaEfectiva = paginaActual.coerceIn(1, maxOf(1, totalPaginas))

    val ventasPaginadas = remember(ventasFiltradas, paginaEfectiva) {
        val start = (paginaEfectiva - 1) * itemsPorPagina
        ventasFiltradas.drop(start).take(itemsPorPagina)
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Cabecera superior con título + filtros en línea y buscador cómodo abajo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Libro diario",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.textoTitulo
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabFiltroVenta("Todos", totalEmitidos, tabSeleccionado == "TODOS") { tabSeleccionado = "TODOS" }
                    if (boletasCount > 0 || tabSeleccionado == "BOLETAS") {
                        TabFiltroVenta("Boletas", boletasCount, tabSeleccionado == "BOLETAS") { tabSeleccionado = "BOLETAS" }
                    }
                    if (facturasCount > 0 || tabSeleccionado == "FACTURAS") {
                        TabFiltroVenta("Facturas", facturasCount, tabSeleccionado == "FACTURAS") { tabSeleccionado = "FACTURAS" }
                    }
                    if (conDevolucionCount > 0 || tabSeleccionado == "CON_DEVOLUCION") {
                        TabFiltroVenta("Devolución", conDevolucionCount, tabSeleccionado == "CON_DEVOLUCION") { tabSeleccionado = "CON_DEVOLUCION" }
                    }
                    if (anuladosCount > 0 || tabSeleccionado == "ANULADOS") {
                        TabFiltroVenta("Anulados", anuladosCount, tabSeleccionado == "ANULADOS") { tabSeleccionado = "ANULADOS" }
                    }
                }
            }

            BuscadorApple(
                texto = filtroBusqueda,
                onTextoCambiado = { filtroBusqueda = it },
                marcador = "Buscar por serie, cliente o medio de pago…",
                modifier = Modifier.fillMaxWidth()
            )

            LineaFina()

            // Encabezados de tabla (5 columnas limpias sin amontonamiento)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Fecha", style = EstiloApple.tituloColumna, modifier = Modifier.weight(1.0f))
                Text("Comprobante", style = EstiloApple.tituloColumna, modifier = Modifier.weight(1.35f))
                Text("Cliente · Pago", style = EstiloApple.tituloColumna, modifier = Modifier.weight(1.45f))
                Text("Estado", style = EstiloApple.tituloColumna.copy(textAlign = TextAlign.Center), modifier = Modifier.weight(1.0f))
                Text("Total ($monedaSimbolo)", style = EstiloApple.tituloColumna.copy(textAlign = TextAlign.End), modifier = Modifier.weight(0.95f))
            }

            LineaFina()

            // Filas de comprobantes
            if (ventasPaginadas.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (filtroBusqueda.isNotBlank()) {
                            "No se encontraron comprobantes para '$filtroBusqueda'"
                        } else {
                            "Sin comprobantes en esta categoría"
                        },
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = EstiloApple.textoMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val formatoHora = remember {
                    SimpleDateFormat("dd/MM HH:mm", Locale.US).apply {
                        timeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria()
                    }
                }

                LazyColumn(
                    flingBehavior = com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave(),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    itemsIndexed(
                        items = ventasPaginadas,
                        key = { idx, v -> v.id.ifBlank { "${v.serie}-${v.correlativo}-$idx" } }
                    ) { _, v ->
                        FilaLibroDiarioVenta(
                            venta = v,
                            formatoHora = formatoHora,
                            onClick = { onVerDetalleVenta(v) }
                        )
                    }
                }

                // Paginador reactivo (R18/R25)
                PaginadorLibroDiario(
                    paginaActual = paginaEfectiva,
                    totalPaginas = totalPaginas,
                    totalRegistros = ventasFiltradas.size,
                    itemsPorPagina = itemsPorPagina,
                    onPaginaAnterior = { if (paginaEfectiva > 1) paginaActual = paginaEfectiva - 1 },
                    onPaginaSiguiente = { if (paginaEfectiva < totalPaginas) paginaActual = paginaEfectiva + 1 }
                )
            }
        }
    }
}
