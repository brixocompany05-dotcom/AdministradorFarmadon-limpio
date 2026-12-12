package com.app.administradorfarmadon.analitica_reportes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.caja.logica.CalculadoraCajaAnalitica
import com.app.administradorfarmadon.analitica_reportes.caja.logica.DetalleOperativoTurnoAnalitica
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes.formatearNombreMetodoPago
import com.app.administradorfarmadon.inventario.compartido.modelo.AbonoFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Panel lateral acoplado (no flotante) para el detalle ejecutivo e historial completo de un Turno
 * (Apple HIG 2026 · Arqueo, Ventas tocables, Movimientos de gaveta y Devoluciones/Anulaciones).
 */
@Composable
fun PanelLateralDetalleTurnoCaja(
    sesion: CajaSesion,
    ventas: List<Venta> = emptyList(),
    devoluciones: List<DevolucionVenta> = emptyList(),
    movimientos: List<MovimientoCaja> = emptyList(),
    monedaSimbolo: String = "S/",
    onVerDetalleVenta: (Venta) -> Unit = {},
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fmtFecha = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val fmtHora = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val abierta = sesion.estado.equals(CajaSesion.ESTADO_ABIERTA, ignoreCase = true)
    val dif = if (abierta) 0.0 else sesion.diferenciaEfectivo
    val (etiquetaEstado, colorEstado) = when {
        abierta -> "En curso" to EstiloApple.acento
        abs(dif) < 0.01 -> "Cuadra" to EstiloApple.verde
        dif < 0 -> "Faltante" to EstiloApple.rojo
        else -> "Sobrante" to EstiloApple.indigo
    }
    val nombre = sesion.abiertoPorNombre.ifBlank { "Cajero" }
    val inicial = nombre.firstOrNull()?.uppercaseChar()?.toString() ?: "C"
    val ap = if (sesion.aperturaMs > 0L) fmtFecha.format(Date(sesion.aperturaMs)) else "—"
    val ci = if (abierta) "Turno abierto" else if (sesion.cierreMs > 0L) fmtFecha.format(Date(sesion.cierreMs)) else "Cerrado"
    val operativo = remember(sesion.id, sesion.aperturaMs, sesion.cierreMs, ventas, devoluciones, movimientos) {
        CalculadoraCajaAnalitica.extraerDetalleOperativoTurno(sesion, ventas, devoluciones, movimientos)
    }
    val metodosOrdenados = remember(sesion.id, sesion.ventasPorMetodo) {
        sesion.ventasPorMetodo.entries
            .filter { it.value > 0.0 }
            .sortedByDescending { it.value }
    }
    val denominacionesOrdenadas = remember(sesion.id, sesion.conteoDenominaciones) {
        sesion.conteoDenominaciones.entries
            .filter { it.value > 0 }
            .sortedByDescending { it.key.toDoubleOrNull() ?: 0.0 }
    }
    val maxMetodo = (metodosOrdenados.firstOrNull()?.value ?: 1.0).coerceAtLeast(0.01)
    var tab by remember(sesion.id) { mutableIntStateOf(0) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ── CABECERA LIMPIA SIN CAJAS ANIDADAS ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colorEstado.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = inicial,
                            color = colorEstado,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = nombre,
                                color = EstiloApple.textoTitulo,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            EtiquetaSuaveDialogo(texto = etiquetaEstado, color = colorEstado)
                        }
                        Text(
                            text = "$ap  →  $ci",
                            color = EstiloApple.textoMuted,
                            fontSize = 11.5.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    onClick = onCerrar,
                    shape = CircleShape,
                    color = EstiloApple.fondoPista,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar panel de turno",
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // ── RESUMEN HERO DIRECTO EN EL LIENZO ──
            val conteoVentasHero = operativo.ventasValidas.size.takeIf { it > 0 || sesion.cantidadVentas == 0 } ?: sesion.cantidadVentas
            val conteoDevHero = operativo.totalIncidenciasCount.takeIf { it > 0 || sesion.cantidadDevoluciones == 0 } ?: sesion.cantidadDevoluciones
            val textoOpsHero = buildString {
                append("$conteoVentasHero ${if (conteoVentasHero == 1) "venta" else "ventas"}")
                if (conteoDevHero > 0) append(" · $conteoDevHero dev.")
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "Ventas del turno",
                        color = EstiloApple.textoMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = fmtMonedaDialogo(monedaSimbolo, sesion.totalVentas),
                        color = EstiloApple.textoTitulo,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = textoOpsHero,
                        color = EstiloApple.textoSecundario,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    if (sesion.totalAbonosCobrados > 0.001) {
                        Text(
                            text = "Abonos fiado +${fmtMonedaDialogo(monedaSimbolo, sesion.totalAbonosCobrados)}",
                            color = EstiloApple.verde,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }

            // ── RIEL SEGMENTADO APPLE (4 VISTAS DEL TURNO) ──
            Surface(
                color = EstiloApple.fondoPista,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    SegmentoLateralTurno(
                        texto = "Arqueo",
                        seleccionado = tab == 0,
                        onClick = { tab = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentoLateralTurno(
                        texto = "Ventas (${operativo.ventas.size})",
                        seleccionado = tab == 1,
                        onClick = { tab = 1 },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentoLateralTurno(
                        texto = "Gaveta (${operativo.totalMovimientosGaveta})",
                        seleccionado = tab == 2,
                        onClick = { tab = 2 },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentoLateralTurno(
                        texto = "Devol. (${operativo.totalIncidenciasCount})",
                        seleccionado = tab == 3,
                        onClick = { tab = 3 },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            LineaFina()

            // ── CONTENIDO SCROLLEABLE DIRECTO SOBRE EL PANEL ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (tab) {
                    0 -> ContenidoArqueoTurnoLateral(
                        sesion = sesion,
                        metodosOrdenados = metodosOrdenados,
                        denominacionesOrdenadas = denominacionesOrdenadas,
                        maxMetodo = maxMetodo,
                        monedaSimbolo = monedaSimbolo,
                        abierta = abierta,
                        dif = dif,
                        colorEstado = colorEstado
                    )
                    1 -> ContenidoVentasTurnoLateral(
                        ventas = operativo.ventas,
                        monedaSimbolo = monedaSimbolo,
                        fmtHora = fmtHora,
                        onVerDetalleVenta = onVerDetalleVenta
                    )
                    2 -> ContenidoMovimientosTurnoLateral(
                        operativo = operativo,
                        monedaSimbolo = monedaSimbolo,
                        fmtHora = fmtHora
                    )
                    else -> ContenidoDevolucionesTurnoLateral(
                        operativo = operativo,
                        monedaSimbolo = monedaSimbolo,
                        fmtHora = fmtHora
                    )
                }
            }
        }
    }
}

@Composable
private fun ContenidoArqueoTurnoLateral(
    sesion: CajaSesion,
    metodosOrdenados: List<Map.Entry<String, Double>>,
    denominacionesOrdenadas: List<Map.Entry<String, Int>>,
    maxMetodo: Double,
    monedaSimbolo: String,
    abierta: Boolean,
    dif: Double,
    colorEstado: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "ARQUEO DE EFECTIVO",
            color = EstiloApple.textoMuted,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp
        )
        FilaDatoDialogo("Fondo inicial", fmtMonedaDialogo(monedaSimbolo, sesion.fondoInicial))
        if (sesion.totalAbonosCobrados > 0.001) {
            FilaDatoDialogo(
                "Abonos de fiado",
                "+ ${fmtMonedaDialogo(monedaSimbolo, sesion.totalAbonosCobrados)}",
                EstiloApple.verde
            )
        }
        if (sesion.ingresos > 0.001) {
            FilaDatoDialogo("Ingresos a gaveta", "+ ${fmtMonedaDialogo(monedaSimbolo, sesion.ingresos)}", EstiloApple.verde)
        }
        if (sesion.retiros > 0.001) {
            FilaDatoDialogo("Retiros / egresos", "− ${fmtMonedaDialogo(monedaSimbolo, sesion.retiros)}", EstiloApple.ambar)
        }
        if (sesion.devolucionesEfectivo > 0.001) {
            FilaDatoDialogo("Devoluciones efectivo", "− ${fmtMonedaDialogo(monedaSimbolo, sesion.devolucionesEfectivo)}", EstiloApple.rojo)
        }
        if (!abierta) {
            LineaFina()
            FilaDatoDialogo("Efectivo esperado", fmtMonedaDialogo(monedaSimbolo, sesion.efectivoEsperado))
            FilaDatoDialogo("Efectivo contado", fmtMonedaDialogo(monedaSimbolo, sesion.efectivoContado), destacado = true)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorEstado.copy(alpha = 0.09f))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                FilaDatoDialogo(
                    etiqueta = "Diferencia de cierre",
                    valor = if (abs(dif) < 0.01) "Cuadra exacto" else fmtMonedaDialogo(monedaSimbolo, dif),
                    colorValor = colorEstado,
                    destacado = true
                )
            }
        } else {
            LineaFina()
            Text(
                text = "Turno actualmente abierto. El arqueo final se calculará al cerrar la caja.",
                color = EstiloApple.textoMuted,
                fontSize = 12.sp
            )
        }
        if (sesion.observaciones.isNotBlank()) {
            Text(
                text = "Nota: ${sesion.observaciones}",
                color = EstiloApple.textoSecundario,
                fontSize = 12.sp
            )
        }

        if (metodosOrdenados.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            LineaFina()
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "MEDIOS DE PAGO",
                color = EstiloApple.textoMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            )
            metodosOrdenados.forEach { (metodo, monto) ->
                val frac = (monto / maxMetodo).toFloat().coerceIn(0.05f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatearNombreMetodoPago(metodo),
                            color = EstiloApple.textoSecundario,
                            fontSize = 12.5.sp
                        )
                        Text(
                            text = fmtMonedaDialogo(monedaSimbolo, monto),
                            color = EstiloApple.textoTitulo,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .fillMaxHeight()
                                .background(EstiloApple.textoTitulo.copy(alpha = 0.7f))
                        )
                    }
                }
            }
        }

        if (denominacionesOrdenadas.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            LineaFina()
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "CONTEO DE BILLETES Y MONEDAS",
                color = EstiloApple.textoMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            )
            denominacionesOrdenadas.forEach { (denom, cant) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "$monedaSimbolo $denom", color = EstiloApple.textoSecundario, fontSize = 12.5.sp)
                    Text(
                        text = "$cant und",
                        color = EstiloApple.textoTitulo,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}

@Composable
private fun ContenidoVentasTurnoLateral(
    ventas: List<Venta>,
    monedaSimbolo: String,
    fmtHora: SimpleDateFormat,
    onVerDetalleVenta: (Venta) -> Unit
) {
    if (ventas.isEmpty()) {
        TextoVacioDialogo("No hay ventas vinculadas a este turno.")
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(ventas, key = { idx, v -> v.id.ifBlank { "vt_$idx" } }) { idx, v ->
                if (idx > 0) LineaFina(modifier = Modifier.padding(horizontal = 20.dp))
                val anulada = v.estado == Venta.ESTADO_ANULADA
                val devTotal = v.estado == Venta.ESTADO_DEVOLUCION_TOTAL
                val devParcial = v.estado == Venta.ESTADO_DEVOLUCION_PARCIAL
                val estadoTag = when {
                    anulada -> "Anulada" to EstiloApple.rojo
                    devTotal -> "Devuelta" to EstiloApple.ambar
                    devParcial -> "Dev. parcial" to EstiloApple.ambar
                    else -> null
                }
                val metodosTexto = v.pagos
                    .map { it.nombreMetodo.ifBlank { formatearNombreMetodoPago(it.tipoId) } }
                    .distinct()
                    .joinToString(" + ")
                    .ifBlank { "Venta" }
                val hora = if (v.fechaHoraMs > 0L) fmtHora.format(Date(v.fechaHoraMs)) else "—"
                val clienteNombre = v.cliente.nombre.trim().ifBlank { "Venta rápida" }
                val numTicket = v.numeroCompleto.ifBlank { "Ticket" }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toqueApple { onVerDetalleVenta(v) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = numTicket,
                                color = EstiloApple.textoTitulo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            estadoTag?.let { (etq, col) ->
                                EtiquetaSuaveDialogo(texto = etq, color = col)
                            }
                        }
                        Text(
                            text = "$clienteNombre · $metodosTexto · $hora",
                            color = EstiloApple.textoSecundario,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }

                    Text(
                        text = fmtMonedaDialogo(monedaSimbolo, v.total),
                        color = if (anulada || devTotal) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Ver venta",
                        tint = EstiloApple.textoMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ContenidoMovimientosTurnoLateral(
    operativo: DetalleOperativoTurnoAnalitica,
    monedaSimbolo: String,
    fmtHora: SimpleDateFormat
) {
    val todos = remember(operativo) {
        (operativo.ingresos + operativo.retiros + operativo.ajustesCierre)
            .sortedByDescending { it.fechaMs }
    }
    if (todos.isEmpty()) {
        TextoVacioDialogo("Sin ingresos, retiros ni ajustes en este turno.")
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(todos, key = { idx, m -> m.id.ifBlank { "mv_$idx" } }) { idx, m ->
                if (idx > 0) LineaFina(modifier = Modifier.padding(horizontal = 20.dp))
                val esSuma = m.tipo == MovimientoCaja.TIPO_INGRESO ||
                    (m.tipo == MovimientoCaja.TIPO_AJUSTE_CIERRE && m.direccion == MovimientoCaja.AJUSTE_SUMA)
                val etiqueta = when (m.tipo) {
                    MovimientoCaja.TIPO_INGRESO -> "Ingreso"
                    MovimientoCaja.TIPO_RETIRO -> "Retiro / egreso"
                    MovimientoCaja.TIPO_AJUSTE_CIERRE -> "Ajuste de cierre"
                    else -> m.tipo
                }
                val color = if (esSuma) EstiloApple.verde else EstiloApple.ambar
                val signo = if (esSuma) "+" else "−"
                val detalleMotivo = m.motivo.ifBlank { m.observacion }.ifBlank { etiqueta }
                val hora = if (m.fechaMs > 0L) fmtHora.format(Date(m.fechaMs)) else "—"
                val quien = m.usuarioNombre.trim().ifBlank { "Cajero" }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = detalleMotivo,
                                color = EstiloApple.textoTitulo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            EtiquetaSuaveDialogo(texto = etiqueta, color = color)
                        }
                        Text(
                            text = "$quien · $hora",
                            color = EstiloApple.textoSecundario,
                            fontSize = 11.5.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Text(
                        text = "$signo ${fmtMonedaDialogo(monedaSimbolo, abs(m.monto))}",
                        color = color,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}

@Composable
private fun ContenidoDevolucionesTurnoLateral(
    operativo: DetalleOperativoTurnoAnalitica,
    monedaSimbolo: String,
    fmtHora: SimpleDateFormat
) {
    val devs = operativo.devoluciones
    val anuladas = operativo.ventasAnuladasSinDevolucion
    if (devs.isEmpty() && anuladas.isEmpty()) {
        TextoVacioDialogo("No hubo devoluciones ni anulaciones en este turno.")
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(devs, key = { idx, d -> d.id.ifBlank { "dev_$idx" } }) { idx, d ->
                if (idx > 0) LineaFina(modifier = Modifier.padding(horizontal = 20.dp))
                val titulo = d.numeroCompleto.ifBlank { "Devolución" }
                val refVenta = d.numeroVenta.ifBlank { "Venta" }
                val tipoTexto = if (d.esCambio) {
                    "Cambio · Ref. $refVenta"
                } else {
                    "Reembolso ${formatearNombreMetodoPago(d.metodoReembolso)} · $refVenta"
                }
                val motivo = d.motivo.ifBlank { "Sin motivo especificado" }
                val hora = if (d.fechaMs > 0L) fmtHora.format(Date(d.fechaMs)) else "—"
                val quien = d.usuarioNombre.trim().ifBlank { "Cajero" }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = titulo,
                                color = EstiloApple.textoTitulo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            EtiquetaSuaveDialogo(
                                texto = if (d.esCambio) "Cambio" else "Devolución",
                                color = EstiloApple.ambar
                            )
                        }
                        Text(
                            text = motivo,
                            color = EstiloApple.textoTitulo,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$tipoTexto · $quien · $hora",
                            color = EstiloApple.textoSecundario,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Text(
                        text = "− ${fmtMonedaDialogo(monedaSimbolo, abs(d.montoReembolso))}",
                        color = EstiloApple.rojo,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }

            itemsIndexed(anuladas, key = { idx, v -> v.id.ifBlank { "anu_$idx" } }) { idx, v ->
                if (devs.isNotEmpty() || idx > 0) LineaFina(modifier = Modifier.padding(horizontal = 20.dp))
                val num = v.numeroCompleto.ifBlank { "Ticket" }
                val motivo = v.anulacionMotivo.ifBlank { "Comprobante anulado" }
                val horaMs = if (v.anuladaEnMs > 0L) v.anuladaEnMs else v.fechaHoraMs
                val hora = if (horaMs > 0L) fmtHora.format(Date(horaMs)) else "—"
                val quien = v.anuladaPorNombre.trim().ifBlank { v.cajeroNombre.ifBlank { "Cajero" } }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = num,
                                color = EstiloApple.textoTitulo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            EtiquetaSuaveDialogo(texto = "Anulada", color = EstiloApple.rojo)
                        }
                        Text(
                            text = motivo,
                            color = EstiloApple.textoTitulo,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$quien · $hora",
                            color = EstiloApple.textoSecundario,
                            fontSize = 11.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Text(
                        text = "− ${fmtMonedaDialogo(monedaSimbolo, abs(v.total))}",
                        color = EstiloApple.rojo,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentoLateralTurno(
    texto: String,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (seleccionado) EstiloApple.fondoTarjeta else Color.Transparent,
        border = if (seleccionado) BorderStroke(0.5.dp, EstiloApple.bordeTarjeta) else null,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = texto,
                color = if (seleccionado) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                fontSize = 11.5.sp,
                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

/**
 * Modal de detalle ejecutivo para una Factura de Compra a Proveedor (Apple HIG 2026).
 * Separa Productos, Pagos/Abonos y Notas de crédito en pestañas perezosas para soportar
 * facturas con decenas de ítems y pagos sin alargar la ventana.
 */
@Composable
fun DialogoDetalleFacturaCompra(
    factura: FacturaCompra,
    monedaSimbolo: String = "S/",
    onCerrar: () -> Unit
) {
    val totalReal = factura.totalEfectivo
    val pagadoReal = factura.totalAbonadoReal
    val saldo = factura.saldoPendienteReal
    val pagada = saldo <= 0.01 && !factura.esAnulada
    val (etiquetaEstado, colorEstado) = when {
        factura.esAnulada -> "Anulada" to EstiloApple.rojo
        pagada -> "Pagada" to EstiloApple.verde
        else -> "Por pagar" to EstiloApple.ambar
    }
    val progreso = if (totalReal > 0.01) {
        (pagadoReal / totalReal).toFloat().coerceIn(0f, 1f)
    } else 1f
    val abonosActivos = remember(factura.abonos) { factura.abonos.filter { !it.anulado } }

    MarcoFlotanteEnTrabajo(onCerrar = onCerrar) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 16.dp,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ── CABECERA ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${factura.tipoDoc} ${factura.numeroFactura.ifBlank { "S/N" }}",
                                color = EstiloApple.textoTitulo,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            EtiquetaSuaveDialogo(texto = etiquetaEstado, color = colorEstado)
                        }
                        Text(
                            text = buildString {
                                append(factura.proveedorNombre.ifBlank { "Proveedor" })
                                if (factura.rucProveedor.isNotBlank()) append("  ·  RUC ${factura.rucProveedor}")
                            },
                            color = EstiloApple.textoSecundario,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onCerrar, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = EstiloApple.textoSecundario, modifier = Modifier.size(18.dp))
                    }
                }

                LineaFina()

                // ── CUERPO EN 2 COLUMNAS ──
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                ) {
                    if (maxWidth >= 600.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            PanelTabsCompra(
                                factura = factura,
                                abonosActivos = abonosActivos,
                                moneda = monedaSimbolo,
                                modifier = Modifier
                                    .weight(1.18f)
                                    .heightIn(max = 420.dp)
                            )
                            PanelFinancieroCompra(
                                factura = factura,
                                moneda = monedaSimbolo,
                                saldo = saldo,
                                progreso = progreso,
                                colorEstado = colorEstado,
                                onCerrar = onCerrar,
                                modifier = Modifier.weight(0.82f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            PanelTabsCompra(factura, abonosActivos, monedaSimbolo, Modifier.fillMaxWidth().heightIn(max = 240.dp))
                            PanelFinancieroCompra(factura, monedaSimbolo, saldo, progreso, colorEstado, onCerrar, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelTabsCompra(
    factura: FacturaCompra,
    abonosActivos: List<AbonoFactura>,
    moneda: String,
    modifier: Modifier = Modifier
) {
    var tab by remember(factura.id) { mutableIntStateOf(0) }
    val ajustes: List<AjusteFactura> = factura.ajustesFactura

    Surface(
        color = EstiloApple.fondoLienzoInterior,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TabSegmentoDialogo("Productos (${factura.items.size})", tab == 0) { tab = 0 }
                TabSegmentoDialogo("Pagos (${abonosActivos.size})", tab == 1) { tab = 1 }
                if (ajustes.isNotEmpty()) {
                    TabSegmentoDialogo("Notas (${ajustes.size})", tab == 2) { tab = 2 }
                }
            }

            LineaFina()

            when (tab) {
                0 -> if (factura.items.isEmpty()) {
                    TextoVacioDialogo("Sin detalle de productos en esta factura.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        itemsIndexed(factura.items, key = { idx, item -> "item_${item.productoId}_${item.loteNumero}_$idx" }) { idx, item ->
                            if (idx > 0) LineaFina()
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = if (idx > 0) 5.dp else 0.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = item.productoNombre.ifBlank { "Producto" },
                                        color = EstiloApple.textoTitulo,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val cantStr = if (item.cantidadTotal % 1.0 == 0.0) "${item.cantidadTotal.toInt()}" else String.format(Locale.US, "%.2f", item.cantidadTotal)
                                    val meta = buildString {
                                        append("$cantStr ${item.empaque}")
                                        if (item.loteNumero.isNotBlank()) append(" · Lote ${item.loteNumero}")
                                        if (item.vencimiento.isNotBlank()) append(" · Venc. ${item.vencimiento}")
                                    }
                                    Text(
                                        text = meta,
                                        color = EstiloApple.textoSecundario,
                                        fontSize = 11.5.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = fmtMonedaDialogo(moneda, item.costoTotal),
                                    color = EstiloApple.textoTitulo,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }

                1 -> if (abonosActivos.isEmpty()) {
                    TextoVacioDialogo("No hay pagos registrados en esta factura.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        itemsIndexed(abonosActivos, key = { idx, ab -> "ab_${ab.id.ifBlank { "$idx" }}" }) { idx, ab ->
                            if (idx > 0) LineaFina()
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = if (idx > 0) 5.dp else 0.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = ab.metodoPago.ifBlank { "Pago registrado" },
                                        color = EstiloApple.textoTitulo,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = buildString {
                                            append(ab.fechaLegible.ifBlank { "—" })
                                            if (ab.numeroOperacion.isNotBlank()) append(" · Op. ${ab.numeroOperacion}")
                                        },
                                        color = EstiloApple.textoSecundario,
                                        fontSize = 11.5.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                                Text(
                                    text = fmtMonedaDialogo(moneda, ab.monto),
                                    color = EstiloApple.verde,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }

                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    itemsIndexed(ajustes, key = { idx, aj -> "aj_${aj.id.ifBlank { "$idx" }}" }) { idx, aj ->
                        if (idx > 0) LineaFina()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = if (idx > 0) 5.dp else 0.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = aj.numeroDocumento.ifBlank { aj.tipo },
                                    color = EstiloApple.textoTitulo,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${aj.fechaLegible.ifBlank { "—" }} · ${aj.motivo.ifBlank { "Nota de crédito" }}",
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "− ${fmtMonedaDialogo(moneda, aj.monto)}",
                                color = EstiloApple.indigo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelFinancieroCompra(
    factura: FacturaCompra,
    moneda: String,
    saldo: Double,
    progreso: Float,
    colorEstado: Color,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            color = EstiloApple.fondoLienzoInterior,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(
                    text = "Estado de cuenta",
                    color = EstiloApple.textoTitulo,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LineaFina()
                FilaDatoDialogo("Condición", factura.condicionPago)
                FilaDatoDialogo("Fecha registro", factura.fechaRegistro.ifBlank { "—" })
                if (factura.fechaVencimientoPago.isNotBlank()) {
                    FilaDatoDialogo("Vencimiento", factura.fechaVencimientoPago)
                }
                LineaFina()
                if (factura.totalAjustes > 0.01) {
                    FilaDatoDialogo("Total papel", fmtMonedaDialogo(moneda, factura.totalPapel))
                    FilaDatoDialogo("Notas de crédito", "− ${fmtMonedaDialogo(moneda, factura.totalAjustes)}", EstiloApple.indigo)
                }
                FilaDatoDialogo("Total efectivo", fmtMonedaDialogo(moneda, factura.totalEfectivo), destacado = true)
                FilaDatoDialogo("Pagado", fmtMonedaDialogo(moneda, factura.totalAbonadoReal), EstiloApple.verde)
                FilaDatoDialogo(
                    etiqueta = "Saldo pendiente",
                    valor = if (saldo <= 0.01) "Al día" else fmtMonedaDialogo(moneda, saldo),
                    colorValor = colorEstado,
                    destacado = true
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progreso)
                            .fillMaxHeight()
                            .background(colorEstado)
                    )
                }
            }
        }

        BotonPastilla(
            texto = "Cerrar",
            onClick = onCerrar,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TabSegmentoDialogo(
    texto: String,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (seleccionado) EstiloApple.acento else EstiloApple.fondoPista)
            .toqueApple(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = texto,
            color = if (seleccionado) Color.White else EstiloApple.textoSecundario,
            fontSize = 12.sp,
            fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun TextoVacioDialogo(texto: String) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = texto, color = EstiloApple.textoMuted, fontSize = 12.5.sp)
    }
}

@Composable
private fun EtiquetaSuaveDialogo(texto: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            text = texto,
            color = color,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun FilaDatoDialogo(
    etiqueta: String,
    valor: String,
    colorValor: Color = EstiloApple.textoTitulo,
    destacado: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            color = if (destacado) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
            fontSize = if (destacado) 13.5.sp else 12.5.sp,
            fontWeight = if (destacado) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = valor,
            color = colorValor,
            fontSize = if (destacado) 14.sp else 13.sp,
            fontWeight = if (destacado) FontWeight.Bold else FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun MarcoFlotanteEnTrabajo(
    onCerrar: () -> Unit,
    contenido: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onCerrar
            ),
        contentAlignment = Alignment.Center
    ) {
        contenido()
    }
}

private fun fmtMonedaDialogo(moneda: String, valor: Double): String =
    if (valor < 0) "−$moneda ${String.format(Locale.US, "%,.2f", abs(valor))}"
    else "$moneda ${String.format(Locale.US, "%,.2f", valor)}"
