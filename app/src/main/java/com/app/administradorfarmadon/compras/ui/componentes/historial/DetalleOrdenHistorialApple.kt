package com.app.administradorfarmadon.compras.ui.componentes.historial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.LineaHistorialProducto
import com.app.administradorfarmadon.compras.logica.calcularTotalesDetalleOrden
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualDetalle
import com.app.administradorfarmadon.compras.logica.fechaVisiblePedido
import com.app.administradorfarmadon.compras.logica.lineasProductosHistorial
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.DialogoAnexarFacturaPedido
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TextoAutoAjustadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.X
import java.util.Locale

/**
 * Vista de detalle de una orden en el Historial bajo el estándar 2026 Apple Split View
 * (`12-cerebro-diseno` §R31 & §R32).
 *
 * Presenta en 4 bloques limpios y espaciados sobre el lienzo agrupado:
 * 1. Cabecera con código de orden, estado sobrio, nombre del proveedor, RUC/fecha y cierre `×`.
 * 2. Franja de 3 métricas clave (Total de orden, Recepción, Balance).
 * 3. Tabla Inset Grouped de productos recibidos con lote y vencimiento real.
 * 4. Bloque de dos columnas con estado de recepción, comprobante y desglose contable.
 */
@Composable
fun DetalleOrdenHistorialApple(
    pedido: PedidoCompra,
    simboloMoneda: String,
    anexandoFactura: Boolean = false,
    errorAnexarFactura: String? = null,
    onAnexarFactura: (
        numeroFactura: String,
        monto: Double,
        condicion: String,
        vencimiento: String,
        emision: String,
        metodoPago: String,
        numeroComprobante: String,
        causaDiferencia: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollDetalle = rememberScrollState()
    LaunchedEffect(pedido.id) {
        scrollDetalle.scrollTo(0)
    }

    var mostrarDialogoAnexar by remember(pedido.id) { mutableStateOf(false) }

    val totales = remember(pedido) { calcularTotalesDetalleOrden(pedido) }
    val visual = remember(pedido, totales) { clasificarEstadoVisualDetalle(pedido, totales) }
    val hayComprobanteAnulado = remember(pedido.recepciones) {
        pedido.recepcionesFisicas.any { it.comprobanteAnulado }
    }
    val necesitaComprobante = totales.esSinComprobanteActual || hayComprobanteAnulado
    val fechaVisible = remember(pedido) { fechaVisiblePedido(pedido) }

    val esCancelado = pedido.estado.equals("CANCELADO", ignoreCase = true)
    val colorBadge = when (pedido.estado) {
        "RECIBIDO", "COMPLETADA_AJUSTE" -> if (visual.tieneDeuda) EstiloApple.ambar else EstiloApple.verde
        "CANCELADO" -> EstiloApple.rojo
        else -> EstiloApple.ambar
    }
    val textoBadge = visual.etiquetaBadge.trim().lowercase()
        .replaceFirstChar { it.uppercase() }
        .ifBlank { "Sin estado" }

    val totalOrden = when {
        esCancelado -> 0.0
        totales.papelComprobante > 0.009 -> totales.papelComprobante
        totales.recibidoFisico > 0.009 -> totales.recibidoFisico
        else -> pedido.totalInversion.coerceAtLeast(0.0)
    }

    val unidadesRecibidas = pedido.totalUnidadesRecibidas
    val unidadesDevueltas = pedido.recepciones.sumOf { it.unidadesDevueltas }
    val recepcionSubtitulo = when {
        esCancelado -> "Orden cancelada"
        unidadesDevueltas > 0 -> "Dev. $unidadesDevueltas und."
        pedido.estado == "COMPLETADA_AJUSTE" -> "Cerrada con ajuste"
        else -> "Sin observaciones"
    }
    val recepcionSubtituloColor = if (unidadesDevueltas > 0) EstiloApple.ambar else FDColors.TextTertiary

    val ultimaRecepcionValida = remember(pedido.recepciones) {
        pedido.recepcionesFisicas.lastOrNull()
    }
    val comprobanteTexto = remember(pedido.recepciones) {
        val conFactura = pedido.recepcionesFisicas.lastOrNull {
            it.numeroFactura.isNotBlank() &&
                !it.comprobanteAnulado &&
                !RecepcionMercaderiaEstado.esSinComprobante(it.numeroFactura)
        }
        when {
            conFactura != null -> "${conFactura.condicionPago.ifBlank { "Comprobante" }} · ${conFactura.numeroFactura}"
            hayComprobanteAnulado -> "Comprobante anulado"
            else -> null
        }
    }
    val observacionTexto = remember(pedido) {
        val notasRecepcion = pedido.recepciones
            .mapNotNull { it.motivo.trim().ifBlank { it.notas.trim().ifBlank { null } } }
            .distinct()
            .joinToString(" · ")
        val notasDevolucion = pedido.devoluciones
            .mapNotNull { it.motivo.trim().ifBlank { null } }
            .distinct()
            .joinToString(" · ")
        listOf(notasRecepcion, notasDevolucion, pedido.notas.trim())
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" · ")
    }

    val lineasHistorial = remember(pedido) {
        lineasProductosHistorial(pedido)
    }
    val unidadesRegalo = remember(lineasHistorial) {
        lineasHistorial.sumOf { it.bonificacionGratis }
    }
    val recepcionSubtituloFinal = when {
        esCancelado -> "Orden cancelada"
        unidadesDevueltas > 0 && unidadesRegalo > 0 -> "Dev. $unidadesDevueltas und. · +$unidadesRegalo regalo"
        unidadesDevueltas > 0 -> "Dev. $unidadesDevueltas und."
        unidadesRegalo > 0 -> "+$unidadesRegalo regalo (sin costo)"
        pedido.estado == "COMPLETADA_AJUSTE" -> "Cerrada con ajuste"
        else -> "Sin observaciones"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollDetalle),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── BLOQUE 1: CABECERA DE LA ORDEN ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = pedido.numeroOrden.ifBlank { pedido.id },
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                        InsigniaEstadoSobria(texto = textoBadge, color = colorBadge)
                    }

                    TextoAutoAjustadoApple(
                        texto = pedido.proveedorNombre.ifBlank { "Proveedor sin nombre" },
                        tamanoMax = 20.sp,
                        tamanoMin = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val fechaLimpia = fechaVisible
                        .removePrefix("Recibido el ")
                        .removePrefix("Recibido ")
                        .removePrefix("Emitido el ")
                        .removePrefix("Emitido ")
                        .trim()
                    val lineaMeta = buildString {
                        if (pedido.proveedorRuc.isNotBlank()) {
                            append("RUC ${pedido.proveedorRuc}")
                        }
                        if (fechaLimpia.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(if (esCancelado) "Emitido $fechaLimpia" else "Recibido $fechaLimpia")
                        }
                    }
                    if (lineaMeta.isNotBlank()) {
                        Text(
                            text = lineaMeta,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextSecondary,
                            maxLines = 2
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (necesitaComprobante) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = EstiloApple.acento,
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .toqueApple(enabled = !anexandoFactura) { mostrarDialogoAnexar = true }
                        ) {
                            Text(
                                text = if (hayComprobanteAnulado) "Reemplazar comprobante" else "Adjuntar comprobante",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .toqueApple(enabled = true, onClick = onCerrar)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Cerrar detalle",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // ── BLOQUE 2: FRANJA ÚNICA DE 3 MÉTRICAS CLAVE ──
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Métrica 1: Total de orden
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Total de orden",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                        Text(
                            text = formatoMonedaHistorial(simboloMoneda, totalOrden),
                            style = EstiloApple.cifra.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1
                        )
                    }

                    DivisorVerticalSutil()

                    // Métrica 2: Recepción
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Recepción",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                        Text(
                            text = if (esCancelado) "0 und." else "$unidadesRecibidas und.",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = recepcionSubtituloFinal,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = if (unidadesDevueltas > 0) FontWeight.Medium else FontWeight.Normal
                            ),
                            color = recepcionSubtituloColor,
                            maxLines = 2
                        )
                    }

                    DivisorVerticalSutil()

                    // Métrica 3: Balance
                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .padding(start = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Balance",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                        val (balanceTitulo, balanceSub, colorBalance) = when {
                            esCancelado -> Triple("Cancelada", "Sin cargo", FDColors.TextSecondary)
                            totales.esSinComprobanteActual -> Triple("Sin factura", "Falta papel fiscal", EstiloApple.ambar)
                            totales.tieneDeuda -> Triple(
                                "Pendiente",
                                "Por pagar ${formatoMonedaHistorial(simboloMoneda, totales.deudaPendiente)}",
                                EstiloApple.ambar
                            )
                            else -> Triple(
                                "Pagado",
                                "Cuenta saldada",
                                EstiloApple.verde
                            )
                        }
                        Text(
                            text = balanceTitulo,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colorBalance,
                            maxLines = 1
                        )
                        Text(
                            text = balanceSub,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextTertiary,
                            maxLines = 2
                        )
                    }
                }
            }

            // ── BLOQUE 3: PRODUCTOS RECIBIDOS (TABLA INSET GROUPED APPLE) ──
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Productos recibidos",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary
                        )
                        val resumenConteoItems = buildString {
                            append("${lineasHistorial.size} ${if (lineasHistorial.size == 1) "producto" else "productos"}")
                            append(" · $unidadesRecibidas und.")
                            if (unidadesRegalo > 0) {
                                append(" · +$unidadesRegalo regalo")
                            }
                        }
                        Text(
                            text = resumenConteoItems,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextSecondary
                        )
                    }

                    HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 0.5.dp)

                    // Cabecera de tabla inset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EstiloApple.fondoPista.copy(alpha = 0.55f))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PRODUCTO",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            modifier = Modifier.weight(2.0f)
                        )
                        Text(
                            text = "LOTE",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            modifier = Modifier.weight(1.15f)
                        )
                        Text(
                            text = "CANT.",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = FDColors.TextTertiary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.weight(0.55f)
                        )
                        Text(
                            text = "P. UNIT.",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = FDColors.TextTertiary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.weight(0.85f)
                        )
                        Text(
                            text = "TOTAL",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = FDColors.TextTertiary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.weight(0.85f)
                        )
                    }

                    HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 0.5.dp)

                    lineasHistorial.forEachIndexed { index, linea ->
                        FilaProductoTablaHistorial(
                            linea = linea,
                            simboloMoneda = simboloMoneda
                        )
                        if (index < lineasHistorial.lastIndex) {
                            HorizontalDivider(
                                color = EstiloApple.separador.copy(alpha = 0.28f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                        }
                    }
                }
            }

            // ── BLOQUE 4: BALANCE Y COMPROBANTE (2 COLUMNAS EQUILIBRADAS) ──
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Balance y comprobante",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                    )

                    HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 0.5.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Columna izquierda: Recepción y comprobante
                        Column(
                            modifier = Modifier
                                .weight(1.05f)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            FilaParDato(
                                etiqueta = "Estado",
                                valor = when {
                                    esCancelado -> "Cancelada"
                                    pedido.estado == "COMPLETADA_AJUSTE" -> "Con ajuste"
                                    else -> "Confirmada"
                                }
                            )
                            val fechaCorta = fechaVisible
                                .removePrefix("Recibido el ")
                                .removePrefix("Recibido ")
                                .removePrefix("Emitido el ")
                                .removePrefix("Emitido ")
                                .trim()
                            if (fechaCorta.isNotBlank()) {
                                FilaParDato(
                                    etiqueta = "Fecha",
                                    valor = fechaCorta
                                )
                            }

                            if (observacionTexto.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EstiloApple.ambar.copy(alpha = 0.10f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Observación: $observacionTexto",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp
                                        ),
                                        color = EstiloApple.ambar,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.30f), thickness = 0.5.dp)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Comprobante de compra",
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                        color = FDColors.TextSecondary
                                    )
                                    Text(
                                        text = comprobanteTexto ?: "Pendiente de registro",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (comprobanteTexto != null) FDColors.TextPrimary else FDColors.TextTertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (necesitaComprobante) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = EstiloApple.fondoPista,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .toqueApple(enabled = !anexandoFactura) { mostrarDialogoAnexar = true }
                                    ) {
                                        Text(
                                            text = if (hayComprobanteAnulado) "Reemplazar" else "Adjuntar",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = EstiloApple.acento,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            if (ultimaRecepcionValida != null && ultimaRecepcionValida.usuarioNombre.isNotBlank()) {
                                HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.30f), thickness = 0.5.dp)
                                FilaParDato(
                                    etiqueta = "Recibido por",
                                    valor = ultimaRecepcionValida.usuarioNombre
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .height(210.dp)
                                .background(EstiloApple.separador.copy(alpha = 0.35f))
                        )

                        // Columna derecha: Desglose contable tabular
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            FilaParDato(
                                etiqueta = "Recibido físico",
                                valor = formatoMonedaHistorial(simboloMoneda, totales.recibidoFisico)
                            )
                            if (totales.papelComprobante > 0.009) {
                                FilaParDato(
                                    etiqueta = "En factura",
                                    valor = formatoMonedaHistorial(simboloMoneda, totales.papelComprobante)
                                )
                            }

                            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.30f), thickness = 0.5.dp)

                            FilaParDato(
                                etiqueta = "Total orden",
                                valor = formatoMonedaHistorial(simboloMoneda, totalOrden),
                                negrita = true
                            )
                            FilaParDato(
                                etiqueta = "Pagado",
                                valor = formatoMonedaHistorial(simboloMoneda, totales.pagadoAbonado),
                                colorValor = if (totales.pagadoAbonado > 0.009) EstiloApple.verde else FDColors.TextPrimary
                            )

                            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.30f), thickness = 0.5.dp)

                            FilaParDato(
                                etiqueta = "Por pagar",
                                valor = formatoMonedaHistorial(simboloMoneda, totales.deudaPendiente),
                                negrita = true,
                                colorValor = if (totales.deudaPendiente > 0.009) EstiloApple.ambar else FDColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (mostrarDialogoAnexar && necesitaComprobante) {
        DialogoAnexarFacturaPedido(
            pedido = pedido,
            simboloMoneda = simboloMoneda,
            anexandoFactura = anexandoFactura,
            errorAnexarFactura = errorAnexarFactura,
            onDismissRequest = { mostrarDialogoAnexar = false },
            onConfirmarAnexar = { num, monto, cond, venc, emi, metodo, comp, causa ->
                onAnexarFactura(num, monto, cond, venc, emi, metodo, comp, causa)
            }
        )
    }
}

@Composable
private fun FilaProductoTablaHistorial(
    linea: LineaHistorialProducto,
    simboloMoneda: String
) {
    val loteVencimiento = listOf(linea.loteNumero, linea.vencimiento)
        .filter { it.isNotBlank() }
        .joinToString("\n")
    val presentacion = linea.presentacionVisible
    val nombreCompleto = if (presentacion.isNotBlank() && presentacion != "Und") {
        "${linea.productoNombre} ($presentacion)"
    } else {
        linea.productoNombre
    }
    val cantidadVisible = "${linea.cantidadComprada}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(2.0f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = nombreCompleto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = FDColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (linea.bonificacionGratis > 0) {
                Text(
                    text = "+${linea.bonificacionGratis} regalo (sin costo)",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = loteVencimiento.ifBlank { "—" },
            style = EstiloApple.auxiliar.copy(
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1.15f)
                .padding(end = 8.dp)
        )
        Text(
            text = cantidadVisible,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(0.55f)
        )
        Text(
            text = formatoMonedaHistorial(simboloMoneda, linea.precioUnitario),
            style = EstiloApple.cuerpo.copy(
                fontSize = 12.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(0.85f)
        )
        Text(
            text = formatoMonedaHistorial(simboloMoneda, linea.subtotal),
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(0.85f)
        )
    }
}

@Composable
private fun InsigniaEstadoSobria(texto: String, color: Color) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = texto,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DivisorVerticalSutil() {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .height(38.dp)
            .background(EstiloApple.separador.copy(alpha = 0.35f))
    )
}

@Composable
private fun FilaParDato(
    etiqueta: String,
    valor: String,
    negrita: Boolean = false,
    colorValor: Color = FDColors.TextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                fontWeight = if (negrita) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (negrita) FDColors.TextPrimary else FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = if (negrita) 13.sp else 12.sp,
                fontWeight = if (negrita) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = colorValor,
            maxLines = 1
        )
    }
}

private fun formatoMonedaHistorial(simbolo: String, monto: Double): String =
    "$simbolo ${String.format(Locale.US, "%,.2f", monto)}"
