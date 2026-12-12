package com.app.administradorfarmadon.analitica_reportes.ui.componentes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.datos.TipoReporteAnalitica
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaUiState
import com.app.administradorfarmadon.analitica_reportes.modelo.AlertaVerdadNegocio
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/**
 * Tablero ejecutivo único de Analítica del negocio (Apple HIG + Material 3 Expressive).
 *
 * Muestra toda la salud real de la farmacia en una sola vista fluida, animada y sin pestañas
 * secundarias: Ventas, Utilidad, Caja, Medios de pago, Rentabilidad por producto, Riesgos de
 * inventario, Proveedores y Alertas comprobadas.
 */
@Composable
fun TableroAnaliticaUnico(
    uiState: AnaliticaUiState,
    monedaSimbolo: String,
    esAncho: Boolean,
    onReintentar: () -> Unit,
    onAbrirReporte: (TipoReporteAnalitica) -> Unit = {},
    modifier: Modifier = Modifier
) {
    when (uiState) {
        is AnaliticaUiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                    size = 28.dp,
                    strokeWidth = 2.5.dp,
                    color = EstiloApple.acento
                )
            }
        }
        is AnaliticaUiState.Error -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = EstiloApple.rojo,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No se pudo cargar la analítica",
                            color = EstiloApple.textoTitulo,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = uiState.mensaje,
                            color = EstiloApple.textoSecundario,
                            fontSize = 13.5.sp
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(EstiloApple.acento)
                                .toqueApple(onClick = onReintentar)
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("Volver a intentar", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        is AnaliticaUiState.Exito -> {
            ContenidoTableroExito(
                estado = uiState,
                moneda = monedaSimbolo,
                esAncho = esAncho,
                onAbrirReporte = onAbrirReporte,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun ContenidoTableroExito(
    estado: AnaliticaUiState.Exito,
    moneda: String,
    esAncho: Boolean,
    onAbrirReporte: (TipoReporteAnalitica) -> Unit,
    modifier: Modifier = Modifier
) {
    val res = estado.estadoResultado
    val caja = estado.dineroYCaja
    val inv = estado.inventario
    val comp = estado.compras

    val ventasAnim by animateFloatAsState(
        targetValue = res.ventasNetas.toFloat(),
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "kpiVentas"
    )
    val utilidadAnim by animateFloatAsState(
        targetValue = res.utilidadNeta.toFloat(),
        animationSpec = tween(560, easing = FastOutSlowInEasing),
        label = "kpiUtilidad"
    )
    val cajaAnim by animateFloatAsState(
        targetValue = caja.flujoNetoDinero.toFloat(),
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "kpiCaja"
    )
    val comprasAnim by animateFloatAsState(
        targetValue = comp.comprasNetas.toFloat(),
        animationSpec = tween(640, easing = FastOutSlowInEasing),
        label = "kpiCompras"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ── 1. PULSO DEL NEGOCIO (4 MÉTRICAS PRINCIPALES, ALTURA UNIFORME) ──
        item(key = "hero_kpis") {
            val deltaTxt = res.diferenciaVsPeriodoAnteriorPct?.let { pct ->
                val signo = if (pct >= 0) "+" else ""
                "$signo${String.format(Locale.US, "%.0f", pct)}% vs anterior"
            } ?: textoCantidad(estado.metricas.cantidadTransacciones, "venta", "ventas")

            val notaCaja = when {
                caja.turnosPendientesDeCierre > 0 -> textoCantidad(caja.turnosPendientesDeCierre, "turno abierto", "turnos abiertos")
                abs(caja.diferenciaCajaTotal) > 0.01 -> "Dif. ${fmtDinero(moneda, caja.diferenciaCajaTotal)}"
                caja.cantidadTurnosCerrados > 0 -> "${caja.cantidadTurnosCerrados} turnos cuadrados"
                else -> "Sin turnos cerrados"
            }

            val notaCompras = if (comp.deudaPendienteProveedores > 0.01) {
                "Por pagar: ${fmtDinero(moneda, comp.deudaPendienteProveedores)}"
            } else {
                textoCantidad(comp.cantidadFacturasCompra, "factura", "facturas")
            }

            if (esAncho) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TarjetaKpiM3E(
                        titulo = "Ventas netas",
                        valor = fmtDinero(moneda, ventasAnim.toDouble()),
                        detalle = deltaTxt,
                        icono = Icons.Rounded.TrendingUp,
                        color = EstiloApple.acento,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    TarjetaKpiM3E(
                        titulo = "Ganancia neta",
                        valor = fmtDinero(moneda, utilidadAnim.toDouble()),
                        detalle = "Margen ${String.format(Locale.US, "%.1f", res.margenNeto)}%",
                        icono = Icons.Rounded.Payments,
                        color = if (res.utilidadNeta >= 0) EstiloApple.verde else EstiloApple.rojo,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    TarjetaKpiM3E(
                        titulo = "Flujo en caja",
                        valor = fmtDinero(moneda, cajaAnim.toDouble()),
                        detalle = notaCaja,
                        icono = Icons.Rounded.AccountBalanceWallet,
                        color = if (caja.cantidadCajasConFaltante > 0) EstiloApple.ambar else EstiloApple.indigo,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    TarjetaKpiM3E(
                        titulo = "Compras",
                        valor = fmtDinero(moneda, comprasAnim.toDouble()),
                        detalle = notaCompras,
                        icono = Icons.Rounded.LocalShipping,
                        color = if (comp.deudaPendienteProveedores > 0.01) EstiloApple.ambar else EstiloApple.textoSecundario,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TarjetaKpiM3E(
                            titulo = "Ventas netas",
                            valor = fmtDinero(moneda, ventasAnim.toDouble()),
                            detalle = deltaTxt,
                            icono = Icons.Rounded.TrendingUp,
                            color = EstiloApple.acento,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        TarjetaKpiM3E(
                            titulo = "Ganancia neta",
                            valor = fmtDinero(moneda, utilidadAnim.toDouble()),
                            detalle = "Margen ${String.format(Locale.US, "%.1f", res.margenNeto)}%",
                            icono = Icons.Rounded.Payments,
                            color = if (res.utilidadNeta >= 0) EstiloApple.verde else EstiloApple.rojo,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TarjetaKpiM3E(
                            titulo = "Flujo en caja",
                            valor = fmtDinero(moneda, cajaAnim.toDouble()),
                            detalle = notaCaja,
                            icono = Icons.Rounded.AccountBalanceWallet,
                            color = if (caja.cantidadCajasConFaltante > 0) EstiloApple.ambar else EstiloApple.indigo,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        TarjetaKpiM3E(
                            titulo = "Compras",
                            valor = fmtDinero(moneda, comprasAnim.toDouble()),
                            detalle = notaCompras,
                            icono = Icons.Rounded.LocalShipping,
                            color = if (comp.deudaPendienteProveedores > 0.01) EstiloApple.ambar else EstiloApple.textoSecundario,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
        }

        // ── 2. MEDIOS DE PAGO + SALUD DE CAJA (ALTURA IGUALADA) ──
        item(key = "pagos_y_caja") {
            val metodos = remember(estado.metricas.ventasPorMetodo) {
                estado.metricas.ventasPorMetodo.entries
                    .filter { it.value > 0.001 }
                    .sortedByDescending { it.value }
            }
            if (esAncho) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (metodos.isNotEmpty()) {
                        BloqueMediosPago(
                            metodos = metodos,
                            moneda = moneda,
                            modifier = Modifier.weight(1f).fillMaxHeight().toqueApple { onAbrirReporte(TipoReporteAnalitica.VENTAS_COMPROBANTES) }
                        )
                    }
                    BloqueSaludCaja(
                        estado = estado,
                        moneda = moneda,
                        modifier = Modifier.weight(1f).fillMaxHeight().toqueApple { onAbrirReporte(TipoReporteAnalitica.CIERRES_CAJA) }
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (metodos.isNotEmpty()) {
                        BloqueMediosPago(
                            metodos = metodos,
                            moneda = moneda,
                            modifier = Modifier.fillMaxWidth().toqueApple { onAbrirReporte(TipoReporteAnalitica.VENTAS_COMPROBANTES) }
                        )
                    }
                    BloqueSaludCaja(
                        estado = estado,
                        moneda = moneda,
                        modifier = Modifier.fillMaxWidth().toqueApple { onAbrirReporte(TipoReporteAnalitica.CIERRES_CAJA) }
                    )
                }
            }
        }

        // ── 2b. CONTROL DE FIADOS (solo si hay fiado real en esta sede) ──
        if (estado.fiado.hayDatosFiado) {
            item(key = "control_fiado") {
                BloqueFiadoControl(
                    estado = estado,
                    moneda = moneda,
                    modifier = Modifier.fillMaxWidth()
                        .toqueApple { onAbrirReporte(TipoReporteAnalitica.FIADOS) }
                )
            }
        }

        // ── 3. TOP PRODUCTOS RENTABLES + INVENTARIO EN RIESGO (CON TOPE COMPACTO) ──
        item(key = "productos_e_inventario") {
            val topProductos = remember(estado.rentabilidad.productosMayorGananciaDinero) {
                estado.rentabilidad.productosMayorGananciaDinero
            }
            if (esAncho) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (topProductos.isNotEmpty()) {
                        BloqueTopProductos(
                            productos = topProductos,
                            moneda = moneda,
                            modifier = Modifier.weight(1f).fillMaxHeight().toqueApple { onAbrirReporte(TipoReporteAnalitica.RENTABILIDAD_PRODUCTOS) }
                        )
                    }
                    BloqueInventarioRiesgo(
                        inv = inv,
                        moneda = moneda,
                        modifier = Modifier.weight(1f).fillMaxHeight().toqueApple { onAbrirReporte(TipoReporteAnalitica.INVENTARIO_RIESGO) }
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (topProductos.isNotEmpty()) {
                        BloqueTopProductos(
                            productos = topProductos,
                            moneda = moneda,
                            modifier = Modifier.fillMaxWidth().toqueApple { onAbrirReporte(TipoReporteAnalitica.RENTABILIDAD_PRODUCTOS) }
                        )
                    }
                    BloqueInventarioRiesgo(
                        inv = inv,
                        moneda = moneda,
                        modifier = Modifier.fillMaxWidth().toqueApple { onAbrirReporte(TipoReporteAnalitica.INVENTARIO_RIESGO) }
                    )
                }
            }
        }

        // ── 4. PROVEEDORES + ALERTAS REALES (SOLO SI APORTAN VALOR, SIN HUECOS VACÍOS) ──
        item(key = "proveedores_y_alertas") {
            val topProveedores = remember(comp.comprasPorProveedor) {
                comp.comprasPorProveedor.entries
                    .filter { it.value > 0.001 }
                    .sortedByDescending { it.value }
            }
            if (esAncho && topProveedores.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BloqueProveedores(
                        proveedores = topProveedores,
                        moneda = moneda,
                        modifier = Modifier.weight(1f).fillMaxHeight().toqueApple { onAbrirReporte(TipoReporteAnalitica.COMPRAS_PROVEEDORES) }
                    )
                    BloqueAlertasReales(alertas = estado.alertasVerdad, moneda = moneda, modifier = Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (topProveedores.isNotEmpty()) {
                        BloqueProveedores(
                            proveedores = topProveedores,
                            moneda = moneda,
                            modifier = Modifier.fillMaxWidth().toqueApple { onAbrirReporte(TipoReporteAnalitica.COMPRAS_PROVEEDORES) }
                        )
                    }
                    BloqueAlertasReales(alertas = estado.alertasVerdad, moneda = moneda, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun TarjetaKpiM3E(
    titulo: String,
    valor: String,
    detalle: String,
    icono: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titulo,
                    color = EstiloApple.textoSecundario,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icono, contentDescription = null, tint = color, modifier = Modifier.size(17.dp))
                }
            }
            Text(
                text = valor,
                color = EstiloApple.textoTitulo,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detalle,
                color = EstiloApple.textoMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BloqueMediosPago(
    metodos: List<Map.Entry<String, Double>>,
    moneda: String,
    modifier: Modifier = Modifier
) {
    val total = remember(metodos) { metodos.sumOf { it.value }.coerceAtLeast(1.0) }
    var expandido by remember { mutableStateOf(false) }
    val visibles = if (expandido) metodos else metodos.take(4)
    val porcentajes = remember(visibles) { porcentajesEnteros(visibles.map { it.value }) }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cómo pagaron los clientes",
                    color = EstiloApple.textoTitulo,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (metodos.size > 4) {
                    Text(
                        text = if (expandido) "Ver menos" else "Ver todos (${metodos.size})",
                        color = EstiloApple.acento,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .toqueApple { expandido = !expandido }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            visibles.forEachIndexed { idx, entry ->
                    val ratio = (entry.value / total).toFloat().coerceIn(0f, 1f)
                    val animRatio by animateFloatAsState(
                        targetValue = ratio,
                        animationSpec = tween(550 + idx * 70, easing = FastOutSlowInEasing),
                        label = "barPago$idx"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (entry.key.equals("CUENTA_CORRIENTE", ignoreCase = true)) {
                                    "Fiar a cuenta (por cobrar)"
                                } else {
                                    entry.key
                                },
                                color = EstiloApple.textoTitulo,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${fmtDinero(moneda, entry.value)} (${porcentajes[idx]}%)",
                                color = EstiloApple.textoSecundario,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animRatio)
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.acento)
                            )
                        }
                    }
                }
        }
    }
}

@Composable
private fun BloqueFiadoControl(
    estado: AnaliticaUiState.Exito,
    moneda: String,
    modifier: Modifier = Modifier
) {
    val fiado = estado.fiado
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fiados por cobrar",
                    color = EstiloApple.textoTitulo,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Ver reporte ›",
                    color = EstiloApple.acento,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            FilaDatoSimple(
                etiqueta = "Por cobrar hoy",
                valor = if (fiado.saldoActualLegible) fmtDinero(moneda, fiado.saldoPorCobrarActual) else "Sin leer",
                colorValor = if (fiado.montoVencido > 0.001) EstiloApple.ambar else EstiloApple.textoTitulo
            )
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
            FilaDatoSimple(
                etiqueta = "Fiado vendido en el período",
                valor = fmtDinero(moneda, fiado.vendidoFiadoPeriodo)
            )
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
            FilaDatoSimple(
                etiqueta = "Abonos cobrados en el período",
                valor = if (fiado.abonosLegibles) fmtDinero(moneda, fiado.abonosCobradosPeriodo) else "Sin leer"
            )
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
            FilaDatoSimple(
                etiqueta = "Clientes con deuda",
                valor = if (fiado.saldoActualLegible) {
                    if (fiado.cantidadVencidas > 0) {
                        "${fiado.clientesConDeuda} · ${fiado.cantidadVencidas} vencida(s)"
                    } else {
                        "${fiado.clientesConDeuda}"
                    }
                } else {
                    "Sin leer"
                }
            )
            fiado.deudores.firstOrNull()?.let { mayor ->
                Text(
                    text = "Mayor deudor: ${mayor.nombre} · ${fmtDinero(moneda, mayor.saldo)}",
                    color = EstiloApple.textoMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Lo fiado no entró a caja el día de la venta; el abono sí entró, en el turno que cobró. Los abonos no son ventas nuevas.",
                color = EstiloApple.textoMuted,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun BloqueSaludCaja(
    estado: AnaliticaUiState.Exito,
    moneda: String,
    modifier: Modifier = Modifier
) {
    val caja = estado.dineroYCaja
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Control de caja",
                    color = EstiloApple.textoTitulo,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Ver turnos ›",
                    color = EstiloApple.acento,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            FilaDatoSimple("Ingresos por ventas y cobros", fmtDinero(moneda, caja.cobrosTotales))
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
            FilaDatoSimple("Salidas y gastos de caja", fmtDinero(moneda, caja.egresosTotales))
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
            // Turno cuadrado: un solo monto; los dos montos solo cuando difieren
            val textoEsperadoContado = if (abs(caja.diferenciaCajaTotal) < 0.01) {
                fmtDinero(moneda, caja.cajaContadaTotal)
            } else {
                "${fmtDinero(moneda, caja.cajaEsperadaTotal)} / ${fmtDinero(moneda, caja.cajaContadaTotal)}"
            }
            FilaDatoSimple("Esperado vs contado", textoEsperadoContado)
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
            val colorDif = when {
                abs(caja.diferenciaCajaTotal) < 0.01 -> EstiloApple.verde
                caja.diferenciaCajaTotal < 0 -> EstiloApple.rojo
                else -> EstiloApple.acento
            }
            FilaDatoSimple(
                etiqueta = "Diferencia acumulada",
                valor = fmtDinero(moneda, caja.diferenciaCajaTotal),
                colorValor = colorDif
            )
        }
    }
}

@Composable
private fun BloqueTopProductos(
    productos: List<com.app.administradorfarmadon.analitica_reportes.modelo.MargenProductoItem>,
    moneda: String,
    modifier: Modifier = Modifier
) {
    var expandido by remember { mutableStateOf(false) }
    val visibles = if (expandido) productos.take(10) else productos.take(4)

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Productos que más ganancia dejan",
                    color = EstiloApple.textoTitulo,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (productos.size > 4) {
                    Text(
                        text = if (expandido) "Ver menos" else "Top 10",
                        color = EstiloApple.acento,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .toqueApple { expandido = !expandido }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            visibles.forEachIndexed { idx, p ->
                    if (idx > 0) {
                        HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p.nombre,
                                color = EstiloApple.textoTitulo,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${textoCantidad(p.unidadesEfectivas, "vendido", "vendidos")} · Margen ${String.format(Locale.US, "%.0f", p.margenPorcentaje)}%",
                                color = EstiloApple.textoSecundario,
                                fontSize = 12.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        Text(
                            text = fmtDinero(moneda, p.utilidad),
                            color = EstiloApple.verde,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
        }
    }
}

@Composable
private fun BloqueInventarioRiesgo(
    inv: com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics,
    moneda: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Salud del inventario",
                    color = EstiloApple.textoTitulo,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = EstiloApple.textoSecundario, modifier = Modifier.size(18.dp))
            }
            FilaDatoSimple("Capital total en stock", fmtDinero(moneda, inv.valorInventarioTotal))
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
            FilaDatoSimple(
                etiqueta = "Por vencer en 30 días",
                valor = fmtDinero(moneda, inv.dineroEnRiesgoVencimiento30d),
                colorValor = if (inv.dineroEnRiesgoVencimiento30d > 0.01) EstiloApple.ambar else EstiloApple.textoTitulo
            )
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
            FilaDatoSimple(
                etiqueta = "Productos sin stock / bajo mínimo",
                valor = "${inv.cantidadQuiebresStock}",
                colorValor = if (inv.cantidadQuiebresStock > 0) EstiloApple.rojo else EstiloApple.verde
            )
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
            FilaDatoSimple("Capital sin movimiento", fmtDinero(moneda, inv.capitalInmovilizado))
        }
    }
}

@Composable
private fun BloqueProveedores(
    proveedores: List<Map.Entry<String, Double>>,
    moneda: String,
    modifier: Modifier = Modifier
) {
    val maxCompra = remember(proveedores) { proveedores.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0 }
    var expandido by remember { mutableStateOf(false) }
    val visibles = if (expandido) proveedores.take(10) else proveedores.take(4)

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Principales proveedores",
                    color = EstiloApple.textoTitulo,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (proveedores.size > 4) {
                    Text(
                        text = if (expandido) "Ver menos" else "Ver todos (${proveedores.size})",
                        color = EstiloApple.acento,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .toqueApple { expandido = !expandido }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            visibles.forEachIndexed { idx, entry ->
                    val ratio = (entry.value / maxCompra).toFloat().coerceIn(0f, 1f)
                    val animRatio by animateFloatAsState(
                        targetValue = ratio,
                        animationSpec = tween(550 + idx * 70, easing = FastOutSlowInEasing),
                        label = "barProv$idx"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = entry.key,
                                color = EstiloApple.textoTitulo,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = fmtDinero(moneda, entry.value),
                                color = EstiloApple.textoSecundario,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animRatio)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.indigo)
                            )
                        }
                    }
                }
        }
    }
}

@Composable
private fun BloqueAlertasReales(
    alertas: List<AlertaVerdadNegocio>,
    moneda: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Puntos que requieren atención",
                color = EstiloApple.textoTitulo,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (alertas.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EstiloApple.verde, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Todo está cuadrado y sin alertas pendientes en este período.",
                        color = EstiloApple.textoSecundario,
                        fontSize = 13.5.sp
                    )
                }
            } else {
                alertas.take(5).forEachIndexed { idx, alerta ->
                    if (idx > 0) {
                        HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.5f), thickness = 0.5.dp)
                    }
                    val color = when (alerta.severidad) {
                        "ERROR" -> EstiloApple.rojo
                        "WARNING" -> EstiloApple.ambar
                        else -> EstiloApple.acento
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 5.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = alerta.titulo,
                                color = EstiloApple.textoTitulo,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = alerta.descripcion,
                                color = EstiloApple.textoSecundario,
                                fontSize = 12.sp
                            )
                        }
                        alerta.monto?.let { m ->
                            Text(
                                text = fmtDinero(moneda, m),
                                color = color,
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
private fun FilaDatoSimple(
    etiqueta: String,
    valor: String,
    colorValor: Color = EstiloApple.textoTitulo
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            color = EstiloApple.textoSecundario,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valor,
            color = colorValor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

private fun fmtDinero(moneda: String, valor: Double): String =
    "$moneda ${String.format(Locale.US, "%,.2f", valor)}"

private fun textoCantidad(cantidad: Int, singular: String, plural: String): String =
    if (cantidad == 1) "$cantidad $singular" else "$cantidad $plural"

// Mayor-resto: los porcentajes visibles cuadran a 100% cuando se muestran todos los métodos
private fun porcentajesEnteros(valores: List<Double>): List<Int> {
    if (valores.isEmpty()) return emptyList()
    val total = valores.sum()
    if (total <= 0.0) return List(valores.size) { 0 }
    val exactos = valores.map { it / total * 100.0 }
    val enteros = exactos.map { floor(it).toInt() }.toMutableList()
    var porRepartir = 100 - enteros.sum()
    exactos.withIndex()
        .sortedByDescending { it.value - floor(it.value) }
        .forEach { (idx, _) ->
            if (porRepartir > 0) {
                enteros[idx] += 1
                porRepartir--
            }
        }
    return enteros
}
