package com.app.administradorfarmadon.analitica_reportes.caja.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.caja.logica.CalculadoraCajaAnalitica
import com.app.administradorfarmadon.analitica_reportes.caja.logica.CajeroTurnoOpcion
import com.app.administradorfarmadon.analitica_reportes.caja.logica.DetalleOperativoTurnoAnalitica
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.DesgloseLineaFinanciera
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.EstadoVacioSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.formatearNombreMetodoPago
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Submódulo: Cajas — Reporte Oficial de Turnos y Arqueo (Apple HIG 2026).
 *
 * Diseño Maestro-Detalle en 2 columnas:
 * - Izquierda: Lista perezosa (`LazyColumn`) de turnos del período (abiertos y cerrados).
 * - Derecha: Reporte oficial completo del turno seleccionado:
 *   1. Apertura y cierre (cajero y horarios exactos).
 *   2. Operación: tickets emitidos, documentos (boletas/facturas/tickets) y productos vendidos.
 *   3. Ventas por medio de pago.
 *   4. Flujo de gaveta: fondo inicial, ingresos, egresos/retiros, esperado, contado y diferencia.
 */
@Composable
fun AnaliticaCajaSection(
    metricas: MetricasVentas,
    estadoCaja: EstadoCaja = EstadoCaja(),
    historialSesiones: List<CajaSesion> = emptyList(),
    movimientos: List<MovimientoCaja> = emptyList(),
    ventas: List<Venta> = emptyList(),
    devoluciones: List<DevolucionVenta> = emptyList(),
    periodo: String,
    sedeNombre: String = "",
    metodosConfigurados: List<InstanciaPago> = emptyList(),
    s: MedidaAdaptativa,
    monedaSimbolo: String = "S/",
    onVerDetalleVenta: (Venta) -> Unit = {},
    onNavegarSubSeccion: (String) -> Unit = {}
) {
    val sesionActiva = remember(estadoCaja, historialSesiones) {
        val viva = CajaSesion.sintetizarTurnoEnCurso(estadoCaja)
        if (viva != null && historialSesiones.none { it.id == viva.id }) listOf(viva) else emptyList()
    }

    val sesionesOrdenadas = remember(historialSesiones, sesionActiva) {
        (sesionActiva + historialSesiones)
            .distinctBy { it.id }
            .sortedByDescending { if (it.aperturaMs > 0L) it.aperturaMs else it.cierreMs }
    }

    if (sesionesOrdenadas.isEmpty()) {
        EstadoVacioSaaS(
            titulo = "Sin turnos de caja en este período",
            subtitulo = if (sedeNombre.isNotBlank()) {
                "No se registran aperturas ni cierres de caja en $periodo para $sedeNombre."
            } else {
                "No se registran aperturas ni cierres de caja en $periodo."
            }
        )
        return
    }

    val cajerosDisponibles = remember(sesionesOrdenadas) {
        CalculadoraCajaAnalitica.extraerCajerosTurnos(sesionesOrdenadas)
    }
    var cajeroSeleccionado by remember { mutableStateOf<String?>(null) }
    val cajeroActivo = remember(cajerosDisponibles, cajeroSeleccionado) {
        cajeroSeleccionado?.takeIf { clave -> cajerosDisponibles.any { it.clave == clave } }
    }

    var filtroEstado by remember { mutableStateOf("TODOS") }
    val sesionesPorCajero = remember(sesionesOrdenadas, cajeroActivo) {
        CalculadoraCajaAnalitica.filtrarTurnosCaja(sesionesOrdenadas, "TODOS", cajeroActivo)
    }
    val abiertosCount = remember(sesionesPorCajero) {
        sesionesPorCajero.count { it.estado == CajaSesion.ESTADO_ABIERTA }
    }
    val cerradosCount = remember(sesionesPorCajero) {
        sesionesPorCajero.count { it.estado != CajaSesion.ESTADO_ABIERTA }
    }

    val sesionesFiltradas = remember(sesionesPorCajero, filtroEstado) {
        CalculadoraCajaAnalitica.filtrarTurnosCaja(sesionesPorCajero, filtroEstado, null)
    }

    val onSeleccionarCajero: (String?) -> Unit = { nuevaClave ->
        cajeroSeleccionado = nuevaClave
        if (CalculadoraCajaAnalitica.filtrarTurnosCaja(sesionesOrdenadas, filtroEstado, nuevaClave).isEmpty()) {
            filtroEstado = "TODOS"
        }
    }

    var sesionSeleccionadaId by remember { mutableStateOf<String?>(null) }
    val sesionSeleccionada = remember(sesionesFiltradas, sesionSeleccionadaId) {
        sesionesFiltradas.firstOrNull { it.id == sesionSeleccionadaId } ?: sesionesFiltradas.firstOrNull()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= 820.dp) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ── COLUMNA IZQUIERDA: TURNOS DEL PERÍODO (LazyColumn 60fps) ──
                ListaTurnosCajaPanel(
                    sesiones = sesionesFiltradas,
                    totalTodos = sesionesPorCajero.size,
                    abiertosCount = abiertosCount,
                    cerradosCount = cerradosCount,
                    filtroEstado = filtroEstado,
                    onCambiarFiltro = { filtroEstado = it },
                    cajerosDisponibles = cajerosDisponibles,
                    cajeroSeleccionado = cajeroActivo,
                    totalGlobal = sesionesOrdenadas.size,
                    onSeleccionarCajero = onSeleccionarCajero,
                    seleccionadaId = sesionSeleccionada?.id,
                    onSeleccionar = { sesionSeleccionadaId = it.id },
                    sim = monedaSimbolo,
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxHeight()
                )

                // ── COLUMNA DERECHA: REPORTE OFICIAL DEL TURNO ──
                if (sesionSeleccionada != null) {
                    ReporteOficialTurnoPanel(
                        sesion = sesionSeleccionada,
                        movimientos = movimientos,
                        ventas = ventas,
                        devoluciones = devoluciones,
                        sim = monedaSimbolo,
                        onVerDetalleVenta = onVerDetalleVenta,
                        modifier = Modifier
                            .weight(0.65f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ListaTurnosCajaPanel(
                    sesiones = sesionesFiltradas,
                    totalTodos = sesionesPorCajero.size,
                    abiertosCount = abiertosCount,
                    cerradosCount = cerradosCount,
                    filtroEstado = filtroEstado,
                    onCambiarFiltro = { filtroEstado = it },
                    cajerosDisponibles = cajerosDisponibles,
                    cajeroSeleccionado = cajeroActivo,
                    totalGlobal = sesionesOrdenadas.size,
                    onSeleccionarCajero = onSeleccionarCajero,
                    seleccionadaId = sesionSeleccionada?.id,
                    onSeleccionar = { sesionSeleccionadaId = it.id },
                    sim = monedaSimbolo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                )
                if (sesionSeleccionada != null) {
                    ReporteOficialTurnoPanel(
                        sesion = sesionSeleccionada,
                        movimientos = movimientos,
                        ventas = ventas,
                        devoluciones = devoluciones,
                        sim = monedaSimbolo,
                        onVerDetalleVenta = onVerDetalleVenta,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ListaTurnosCajaPanel(
    sesiones: List<CajaSesion>,
    totalTodos: Int,
    abiertosCount: Int,
    cerradosCount: Int,
    filtroEstado: String,
    onCambiarFiltro: (String) -> Unit,
    cajerosDisponibles: List<CajeroTurnoOpcion>,
    cajeroSeleccionado: String?,
    totalGlobal: Int,
    onSeleccionarCajero: (String?) -> Unit,
    seleccionadaId: String?,
    onSeleccionar: (CajaSesion) -> Unit,
    sim: String,
    modifier: Modifier = Modifier
) {
    val tz = remember { com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria() }
    val fmtFecha = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { timeZone = tz } }
    val fmtHora = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()).apply { timeZone = tz } }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Turnos de caja",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EstiloApple.textoTitulo
                )
            )

            if (cajerosDisponibles.size > 1) {
                SelectorCajeroTurnosPanel(
                    cajeros = cajerosDisponibles,
                    cajeroSeleccionado = cajeroSeleccionado,
                    totalGlobal = totalGlobal,
                    onSeleccionarCajero = onSeleccionarCajero
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChipFiltroTurno("Todos", totalTodos, filtroEstado == "TODOS") { onCambiarFiltro("TODOS") }
                if (abiertosCount > 0 || filtroEstado == "ABIERTOS") {
                    ChipFiltroTurno("Abiertos", abiertosCount, filtroEstado == "ABIERTOS") { onCambiarFiltro("ABIERTOS") }
                }
                if (cerradosCount > 0 || filtroEstado == "CERRADOS") {
                    ChipFiltroTurno("Cerrados", cerradosCount, filtroEstado == "CERRADOS") { onCambiarFiltro("CERRADOS") }
                }
            }

            LineaFina()

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(sesiones, key = { it.id }) { s ->
                    val seleccionado = s.id == seleccionadaId
                    val esAbierta = s.estado == CajaSesion.ESTADO_ABIERTA
                    val fechaTexto = if (s.aperturaMs > 0L) fmtFecha.format(Date(s.aperturaMs)) else "Sin fecha"
                    val horaTexto = if (s.aperturaMs > 0L) fmtHora.format(Date(s.aperturaMs)) else "—"

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (seleccionado) EstiloApple.fondoPista else Color.Transparent,
                        border = if (seleccionado) BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.55f)) else BorderStroke(0.6.dp, EstiloApple.bordeTarjeta.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSeleccionar(s) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = s.abiertoPorNombre.ifBlank { "Cajero" },
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EstiloApple.textoTitulo
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$fechaTexto · $horaTexto",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 11.5.sp,
                                        fontFeatureSettings = "tnum",
                                        color = EstiloApple.textoMuted
                                    ),
                                    maxLines = 1
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "$sim %.2f".format(Locale.US, s.totalVentas),
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                        color = EstiloApple.textoTitulo
                                    )
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (esAbierta) EstiloApple.verde else EstiloApple.textoMuted)
                                    )
                                    Text(
                                        text = if (esAbierta) "Abierto" else "Cerrado",
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 10.5.sp,
                                            color = EstiloApple.textoSecundario
                                        )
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

@Composable
private fun ReporteOficialTurnoPanel(
    sesion: CajaSesion,
    movimientos: List<MovimientoCaja>,
    ventas: List<Venta>,
    devoluciones: List<DevolucionVenta>,
    sim: String,
    onVerDetalleVenta: (Venta) -> Unit,
    modifier: Modifier = Modifier
) {
    val tz = remember { com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria() }
    val fmtFechaHora = remember { SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).apply { timeZone = tz } }
    val fmtHora = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()).apply { timeZone = tz } }

    val esAbierta = sesion.estado == CajaSesion.ESTADO_ABIERTA
    val aperturaStr = if (sesion.aperturaMs > 0L) fmtFechaHora.format(Date(sesion.aperturaMs)) else sesion.aperturaLegible.ifBlank { "—" }
    val cierreStr = if (esAbierta) "Turno en curso" else if (sesion.cierreMs > 0L) fmtFechaHora.format(Date(sesion.cierreMs)) else sesion.cierreLegible.ifBlank { "—" }

    val operativo = remember(sesion.id, sesion.aperturaMs, sesion.cierreMs, ventas, devoluciones, movimientos) {
        CalculadoraCajaAnalitica.extraerDetalleOperativoTurno(sesion, ventas, devoluciones, movimientos)
    }
    val ingresosMovs = operativo.ingresos
    val retirosMovs = operativo.retiros
    val ventasValidas = operativo.ventasValidas
    val totalTickets = if (ventasValidas.isNotEmpty()) ventasValidas.size else sesion.cantidadVentas
    val boletasCount = remember(ventasValidas) {
        ventasValidas.count { it.tipoComprobante.contains("BOLETA", ignoreCase = true) || it.serie.startsWith("B", ignoreCase = true) }
    }
    val facturasCount = remember(ventasValidas) {
        ventasValidas.count { it.tipoComprobante.contains("FACTURA", ignoreCase = true) || it.serie.startsWith("F", ignoreCase = true) }
    }
    val ticketsSimplesCount = (totalTickets - boletasCount - facturasCount).coerceAtLeast(0)
    val productosVendidos = remember(ventasValidas) {
        ventasValidas.sumOf { v -> v.items.sumOf { (it.cantidad - it.cantidadDevuelta).coerceAtLeast(0) } }
    }
    val anuladasODev = operativo.totalIncidenciasCount.takeIf { it > 0 } ?: sesion.cantidadDevoluciones

    val docsDetalle = buildList {
        if (boletasCount > 0) add("$boletasCount bol.")
        if (facturasCount > 0) add("$facturasCount fact.")
        if (ticketsSimplesCount > 0) add("$ticketsSimplesCount tkt.")
    }.joinToString(" · ").ifBlank { "Sin documentos" }

    val metodosOrdenados = remember(sesion.ventasPorMetodo) {
        sesion.ventasPorMetodo.entries.filter { it.value > 0.0 }.sortedByDescending { it.value }
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ── 1. ENCABEZADO OFICIAL DEL TURNO ──
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "REPORTE OFICIAL DE CAJA",
                            style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp, letterSpacing = 0.5.sp),
                            color = EstiloApple.textoMuted
                        )
                        Text(
                            text = "Cajero: ${sesion.abiertoPorNombre.ifBlank { "Cajero" }}",
                            style = EstiloApple.tituloSeccion.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            color = EstiloApple.textoTitulo
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = EstiloApple.fondoPista,
                        border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta)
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
                                    .background(if (esAbierta) EstiloApple.verde else EstiloApple.textoMuted)
                            )
                            Text(
                                text = if (esAbierta) "Turno abierto" else "Turno cerrado",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                                color = EstiloApple.textoTitulo
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EstiloApple.fondoPista,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Apertura", style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp), color = EstiloApple.textoMuted)
                            Text(
                                text = aperturaStr,
                                style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                                color = EstiloApple.textoTitulo
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Cierre", style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp), color = EstiloApple.textoMuted)
                            Text(
                                text = cierreStr,
                                style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                                color = EstiloApple.textoTitulo
                            )
                        }
                    }
                }
            }
        }

        // ── 2. RESUMEN OPERATIVO: TICKETS, DOCUMENTOS Y PRODUCTOS ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCajaTile(
                titulo = "VENTAS / TICKETS",
                valor = "$totalTickets",
                detalle = docsDetalle,
                modifier = Modifier.weight(1f)
            )
            StatCajaTile(
                titulo = "PRODUCTOS VENDIDOS",
                valor = "$productosVendidos",
                detalle = if (productosVendidos == 1) "1 unidad" else "$productosVendidos unidades",
                modifier = Modifier.weight(1f)
            )
            StatCajaTile(
                titulo = "TOTAL VENDIDO",
                valor = "$sim %.2f".format(Locale.US, sesion.totalVentas),
                detalle = if (anuladasODev > 0) "$anuladasODev anul./dev." else "Sin anulaciones",
                modifier = Modifier.weight(1f)
            )
        }

        // ── 3. DESGLOSE EN 2 COLUMNAS: MEDIOS DE PAGO + ARQUEO Y MOVIMIENTOS ──
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    TarjetaMediosTurno(
                        metodosOrdenados = metodosOrdenados,
                        totalVentas = sesion.totalVentas,
                        sim = sim,
                        modifier = Modifier.weight(0.9f)
                    )
                    TarjetaArqueoGaveta(
                        sesion = sesion,
                        ingresosMovs = ingresosMovs,
                        retirosMovs = retirosMovs,
                        ajustesMovs = operativo.ajustesCierre,
                        esAbierta = esAbierta,
                        sim = sim,
                        modifier = Modifier.weight(1.1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TarjetaMediosTurno(
                        metodosOrdenados = metodosOrdenados,
                        totalVentas = sesion.totalVentas,
                        sim = sim,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TarjetaArqueoGaveta(
                        sesion = sesion,
                        ingresosMovs = ingresosMovs,
                        retirosMovs = retirosMovs,
                        ajustesMovs = operativo.ajustesCierre,
                        esAbierta = esAbierta,
                        sim = sim,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // ── 4. HISTORIAL DETALLADO DEL TURNO (VENTAS Y DEVOLUCIONES / ANULACIONES) ──
        if (operativo.ventas.isNotEmpty() || operativo.totalIncidenciasCount > 0) {
            TarjetaHistorialOperacionesTurno(
                operativo = operativo,
                sim = sim,
                fmtHora = fmtHora,
                onVerDetalleVenta = onVerDetalleVenta,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun StatCajaTile(
    titulo: String,
    valor: String,
    detalle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = titulo,
                style = EstiloApple.tituloGrupo.copy(fontSize = 10.5.sp, letterSpacing = 0.4.sp),
                color = EstiloApple.textoMuted,
                maxLines = 1
            )
            Text(
                text = valor,
                style = EstiloApple.cifra.copy(fontSize = 20.sp, fontFeatureSettings = "tnum"),
                color = EstiloApple.textoTitulo,
                maxLines = 1
            )
            Text(
                text = detalle,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                color = EstiloApple.textoSecundario,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TarjetaMediosTurno(
    metodosOrdenados: List<Map.Entry<String, Double>>,
    totalVentas: Double,
    sim: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Ventas por medio de pago",
                style = EstiloApple.tituloSeccion.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = EstiloApple.textoTitulo
            )
            LineaFina()

            if (metodosOrdenados.isEmpty()) {
                Text(
                    text = "Sin ventas cobradas en este turno",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                    color = EstiloApple.textoMuted,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                val base = totalVentas.takeIf { it > 0.0 } ?: metodosOrdenados.sumOf { it.value }.coerceAtLeast(1.0)
                metodosOrdenados.forEach { (clave, monto) ->
                    val frac = (monto / base).toFloat().coerceIn(0f, 1f)
                    val pct = (frac * 100).toInt()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatearNombreMetodoPago(clave),
                                style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                text = "$sim %.2f ($pct%%)".format(Locale.US, monto),
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = EstiloApple.textoTitulo
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(EstiloApple.fondoPista)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(EstiloApple.acento)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaArqueoGaveta(
    sesion: CajaSesion,
    ingresosMovs: List<MovimientoCaja>,
    retirosMovs: List<MovimientoCaja>,
    ajustesMovs: List<MovimientoCaja>,
    esAbierta: Boolean,
    sim: String,
    modifier: Modifier = Modifier
) {
    val ventasEfectivo = sesion.ventasPorMetodo.entries
        .filter { it.key.equals("EFECTIVO", ignoreCase = true) }
        .sumOf { it.value }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Arqueo y movimientos de gaveta",
                style = EstiloApple.tituloSeccion.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = EstiloApple.textoTitulo
            )
            LineaFina()

            DesgloseLineaFinanciera("Fondo inicial (Apertura)", "$sim %.2f".format(Locale.US, sesion.fondoInicial), EstiloApple.textoTitulo)
            DesgloseLineaFinanciera("(+) Ventas en efectivo", "$sim %.2f".format(Locale.US, ventasEfectivo), EstiloApple.textoSecundario)
            if (sesion.totalAbonosCobrados > 0.001) {
                DesgloseLineaFinanciera("(+) Abonos de fiado", "$sim %.2f".format(Locale.US, sesion.totalAbonosCobrados), EstiloApple.verde)
            }

            if (sesion.ingresos > 0.0 || ingresosMovs.isNotEmpty()) {
                DesgloseLineaFinanciera("(+) Ingresos a gaveta", "$sim %.2f".format(Locale.US, sesion.ingresos), EstiloApple.textoSecundario)
                ingresosMovs.forEach { m ->
                    Text(
                        text = "  · ${m.motivo.ifBlank { "Ingreso" }}: $sim %.2f".format(Locale.US, m.monto),
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                        color = EstiloApple.textoMuted
                    )
                }
            }

            if (sesion.retiros > 0.0 || retirosMovs.isNotEmpty()) {
                DesgloseLineaFinanciera("(−) Egresos / retiros", "− $sim %.2f".format(Locale.US, sesion.retiros), EstiloApple.textoSecundario)
                retirosMovs.forEach { m ->
                    Text(
                        text = "  · ${m.motivo.ifBlank { "Retiro" }}: −$sim %.2f".format(Locale.US, m.monto),
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                        color = EstiloApple.textoMuted
                    )
                }
            }

            if (ajustesMovs.isNotEmpty()) {
                ajustesMovs.forEach { m ->
                    val signo = if (m.direccion == MovimientoCaja.AJUSTE_SUMA) "+" else "−"
                    val detalle = m.motivo.ifBlank { m.observacion }.ifBlank { "Ajuste de cierre" }
                    Text(
                        text = "  · Ajuste: $detalle ($signo$sim %.2f)".format(Locale.US, abs(m.monto)),
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                        color = EstiloApple.textoMuted
                    )
                }
            }

            if (sesion.devolucionesEfectivo > 0.0) {
                DesgloseLineaFinanciera("(−) Devoluciones en efectivo", "− $sim %.2f".format(Locale.US, sesion.devolucionesEfectivo), EstiloApple.textoSecundario)
            }

            LineaFina()

            DesgloseLineaFinanciera(
                "Efectivo esperado",
                "$sim %.2f".format(Locale.US, sesion.efectivoEsperado),
                EstiloApple.textoTitulo,
                esDestacada = true
            )
            DesgloseLineaFinanciera(
                "Efectivo contado al cierre",
                if (esAbierta) "Pendiente de cierre" else "$sim %.2f".format(Locale.US, sesion.efectivoContado),
                EstiloApple.textoSecundario
            )

            if (!esAbierta) {
                val dif = sesion.diferenciaEfectivo
                val (difTexto, colorDif) = when {
                    dif < -0.01 -> "−$sim %.2f (Faltante)".format(Locale.US, abs(dif)) to EstiloApple.rojo
                    dif > 0.01 -> "+$sim %.2f (Sobrante)".format(Locale.US, dif) to EstiloApple.ambar
                    else -> "$sim 0.00 (Cuadrada)" to EstiloApple.verde
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(EstiloApple.fondoPista)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    DesgloseLineaFinanciera("Diferencia de arqueo", difTexto, colorDif, esDestacada = true)
                }
            }

            if (sesion.observaciones.isNotBlank()) {
                Text(
                    text = "Observación: ${sesion.observaciones}",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                    color = EstiloApple.textoMuted
                )
            }
        }
    }
}

@Composable
private fun TarjetaHistorialOperacionesTurno(
    operativo: DetalleOperativoTurnoAnalitica,
    sim: String,
    fmtHora: SimpleDateFormat,
    onVerDetalleVenta: (Venta) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Ventas, devoluciones y anulaciones del turno",
                style = EstiloApple.tituloSeccion.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = EstiloApple.textoTitulo
            )
            LineaFina()

            if (operativo.devoluciones.isNotEmpty() || operativo.ventasAnuladasSinDevolucion.isNotEmpty()) {
                operativo.devoluciones.forEach { d ->
                    val hora = if (d.fechaMs > 0L) fmtHora.format(Date(d.fechaMs)) else "—"
                    val ref = d.numeroVenta.ifBlank { "Venta" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${if (d.esCambio) "Cambio" else "Devolución"} ${d.numeroCompleto.ifBlank { ref }}",
                                style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.ambar
                            )
                            Text(
                                text = "${d.motivo.ifBlank { "Sin motivo" }} · $hora · ${formatearNombreMetodoPago(d.metodoReembolso)}",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                                color = EstiloApple.textoSecundario,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "−$sim %.2f".format(Locale.US, abs(d.montoReembolso)),
                            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                            color = EstiloApple.rojo
                        )
                    }
                }
                operativo.ventasAnuladasSinDevolucion.forEach { v ->
                    val hora = if (v.fechaHoraMs > 0L) fmtHora.format(Date(v.fechaHoraMs)) else "—"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Anulada ${v.numeroCompleto.ifBlank { "Ticket" }}",
                                style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.rojo
                            )
                            Text(
                                text = "${v.anulacionMotivo.ifBlank { "Comprobante anulado" }} · $hora",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                                color = EstiloApple.textoSecundario,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "−$sim %.2f".format(Locale.US, abs(v.total)),
                            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                            color = EstiloApple.rojo
                        )
                    }
                }
                if (operativo.ventas.isNotEmpty()) LineaFina()
            }

            operativo.ventas.forEachIndexed { idx, v ->
                if (idx > 0) LineaFina()
                val hora = if (v.fechaHoraMs > 0L) fmtHora.format(Date(v.fechaHoraMs)) else "—"
                val metodos = v.pagos.map { it.nombreMetodo.ifBlank { formatearNombreMetodoPago(it.tipoId) } }.distinct().joinToString(" + ").ifBlank { "Venta" }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onVerDetalleVenta(v) }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${v.numeroCompleto.ifBlank { "Ticket" }} · ${v.cliente.nombre.ifBlank { "Venta rápida" }}",
                            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                            color = EstiloApple.textoTitulo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$metodos · $hora",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                            color = EstiloApple.textoMuted
                        )
                    }
                    Text(
                        text = "$sim %.2f".format(Locale.US, v.total),
                        style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                        color = EstiloApple.textoTitulo
                    )
                }
            }
        }
    }
}

@Composable
private fun ChipFiltroTurno(
    etiqueta: String,
    conteo: Int,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        color = if (seleccionado) EstiloApple.textoTitulo else EstiloApple.fondoPista,
        border = if (seleccionado) null else BorderStroke(0.8.dp, EstiloApple.bordeTarjeta)
    ) {
        Text(
            text = "$etiqueta $conteo",
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 11.5.sp,
                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = "tnum",
                color = if (seleccionado) EstiloApple.fondoTarjeta else EstiloApple.textoSecundario
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun SelectorCajeroTurnosPanel(
    cajeros: List<CajeroTurnoOpcion>,
    cajeroSeleccionado: String?,
    totalGlobal: Int,
    onSeleccionarCajero: (String?) -> Unit
) {
    var menuAbierto by remember { mutableStateOf(false) }
    val cajeroActual = remember(cajeros, cajeroSeleccionado) {
        cajeros.firstOrNull { it.clave == cajeroSeleccionado }
    }
    val etiqueta = cajeroActual?.let { "${it.nombre} (${it.cantidadTurnos})" }
        ?: "Todos los cajeros ($totalGlobal)"

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = { menuAbierto = true },
            shape = RoundedCornerShape(10.dp),
            color = EstiloApple.fondoPista,
            border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = EstiloApple.textoSecundario,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = etiqueta,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                            color = EstiloApple.textoTitulo
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Filtrar por cajero",
                    tint = EstiloApple.textoSecundario,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        DropdownMenu(
            expanded = menuAbierto,
            onDismissRequest = { menuAbierto = false },
            containerColor = EstiloApple.fondoTarjeta
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Todos los cajeros ($totalGlobal)",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (cajeroSeleccionado == null) FontWeight.SemiBold else FontWeight.Normal,
                            color = EstiloApple.textoTitulo
                        )
                    )
                },
                trailingIcon = if (cajeroSeleccionado == null) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = EstiloApple.textoTitulo,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                } else null,
                onClick = {
                    menuAbierto = false
                    onSeleccionarCajero(null)
                }
            )
            cajeros.forEach { opcion ->
                val seleccionado = cajeroSeleccionado == opcion.clave
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${opcion.nombre} (${opcion.cantidadTurnos})",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.5.sp,
                                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal,
                                fontFeatureSettings = "tnum",
                                color = EstiloApple.textoTitulo
                            )
                        )
                    },
                    trailingIcon = if (seleccionado) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = EstiloApple.textoTitulo,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        menuAbierto = false
                        onSeleccionarCajero(opcion.clave)
                    }
                )
            }
        }
    }
}
