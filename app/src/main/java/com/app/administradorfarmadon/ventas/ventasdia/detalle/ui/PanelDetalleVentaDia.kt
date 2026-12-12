package com.app.administradorfarmadon.ventas.ventasdia.detalle.ui

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.Check
import compose.icons.feathericons.MessageCircle
import compose.icons.feathericons.MoreHorizontal
import compose.icons.feathericons.Printer
import compose.icons.feathericons.RotateCcw
import compose.icons.feathericons.Slash
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.ventasdia.logica.EventoGloboImpresion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ModoInlineComprobante {
    NINGUNO,
    ANULAR
}

/**
 * Estado vacío cuando no hay una venta seleccionada estilo Apple iPadOS.
 */
@Composable
fun DetalleVaciaState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EstiloApple.fondoPista,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = EstiloApple.textoSecundario
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Selecciona una venta",
            fontFamily = InterPremium,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = EstiloApple.textoTitulo
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = "Toca cualquier comprobante de la lista izquierda para consultar el desglose de productos, reimprimir el ticket o gestionar devoluciones.",
            fontFamily = InterPremium,
            fontSize = 13.sp,
            color = EstiloApple.textoSecundario,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

/**
 * Comprobante Digital inline (R31/R32):
 * - Buscador interno por producto o lote cuando hay varios ítems.
 * - Selector Detallado | Lista compacta para comprobantes extensos.
 * - Anulación inline con selector de motivo y confirmación en el lugar (cero popups).
 * - Devolver abre el módulo Devoluciones con la venta precargada: ahí se decide
 *   reembolso (nota de crédito) o cambio por otro producto (una sola puerta).
 */
@Composable
fun PanelDetalleVentaDia(
    venta: Venta,
    modoInline: ModoInlineComprobante,
    onModoInline: (ModoInlineComprobante) -> Unit,
    simbolo: String,
    esDeTurnoCerrado: Boolean = false,
    esTurnoVencido: Boolean = false,
    imprimiendo: Boolean = false,
    procesandoAnulacion: Boolean = false,
    errorAnulacion: String? = null,
    devolucionesDeVenta: List<DevolucionVenta> = emptyList(),
    puedeDevolver: Boolean = true,
    puedeAnular: Boolean = true,
    onImprimir: () -> Unit,
    onConfirmarAnular: (String) -> Unit,
    onImprimirConstanciaDevolucion: ((DevolucionVenta?) -> Unit)? = null,
    // Puerta única de devolución: abre el módulo Devoluciones con esta venta precargada.
    // La decisión reembolso (nota de crédito) vs cambio vive dentro de ese flujo.
    onDevolver: () -> Unit,
    accionesCabecera: (@Composable RowScope.() -> Unit)? = null,
    eventoGloboImpresion: EventoGloboImpresion? = null,
    onConsumirGloboImpresion: () -> Unit = {}
) {
    val context = LocalContext.current
    val fmtHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val fmtFecha = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val fechaHoraMs = venta.fechaHoraMs
    val horaTexto = if (fechaHoraMs > 0) {
        "${fmtFecha.format(Date(fechaHoraMs))} · ${fmtHora.format(Date(fechaHoraMs))}"
    } else "--"

    var vistaCompacta by remember(venta.id) { mutableStateOf(venta.items.size > 8) }
    var filtroItems by remember(venta.id) { mutableStateOf("") }
    var motivoAnulacion by remember(venta.id) { mutableStateOf(CatalogoMotivosCaja.MOTIVOS_ANULACION.first()) }

    LaunchedEffect(venta.estado) {
        if (venta.estado == Venta.ESTADO_ANULADA && modoInline == ModoInlineComprobante.ANULAR) {
            onModoInline(ModoInlineComprobante.NINGUNO)
        }
    }

    val palabraEstado = when (venta.estado) {
        Venta.ESTADO_DEVOLUCION_PARCIAL -> "Devuelta parcial"
        Venta.ESTADO_DEVOLUCION_TOTAL -> "Devuelta total"
        Venta.ESTADO_ANULADA -> "Anulada"
        else -> "Completada"
    }
    val colorEstado = when (venta.estado) {
        Venta.ESTADO_DEVOLUCION_PARCIAL -> EstiloApple.ambar
        Venta.ESTADO_DEVOLUCION_TOTAL, Venta.ESTADO_ANULADA -> EstiloApple.rojo
        else -> EstiloApple.verde
    }

    // Medios de pago usados en la venta, para la línea de cabecera (R33: el
    // detalle siempre dice cómo se pagó, sin que la cajera lo busque).
    val metodosPagoTexto = venta.pagos
        .map { it.nombreMetodo }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" + ")
        .ifBlank { "Pago" }

    val itemsFiltrados = remember(venta.items, filtroItems) {
        val q = filtroItems.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) {
            venta.items
        } else {
            venta.items.filter { item ->
                val lotes = item.lotesConsumidos.joinToString(" ") { it.loteNumero } + " " + item.loteSugerido
                item.nombreProducto.lowercase(Locale.ROOT).contains(q) ||
                    item.presentacionNombre.lowercase(Locale.ROOT).contains(q) ||
                    lotes.lowercase(Locale.ROOT).contains(q)
            }
        }
    }

    val tipoDocumentoLabel = when (venta.tipoComprobante.trim().uppercase()) {
        "BOLETA" -> "BOLETA DE VENTA"
        "FACTURA" -> "FACTURA ELECTRÓNICA"
        "TICKET" -> "TICKET DE VENTA"
        "" -> "COMPROBANTE"
        else -> venta.tipoComprobante.trim().uppercase()
    }
    val numeroComprobanteDato = venta.numeroCompleto.ifBlank { "—" }
    val clienteResumen = venta.cliente.nombre.takeIf { it.isNotBlank() }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ── HOJA DE BOLETA MODERNA (solo información del comprobante) ──
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // ── CABECERA DE BOLETA: etiqueta de tipo ≠ dato de número ──
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tipoDocumentoLabel,
                                fontFamily = InterPremium,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.1.sp,
                                color = EstiloApple.textoSecundario,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (accionesCabecera != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    content = accionesCabecera
                                )
                            }
                        }

                        Text(
                            text = numeroComprobanteDato,
                            fontFamily = InterPremium,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoTitulo,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.5.dp)
                                    .background(colorEstado, CircleShape)
                            )
                            val lineaContexto = listOfNotNull(
                                palabraEstado,
                                horaTexto,
                                clienteResumen
                            ).joinToString(" · ")
                            Text(
                                text = lineaContexto,
                                fontFamily = InterPremium,
                                fontSize = 11.5.sp,
                                color = EstiloApple.textoSecundario,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Filtro y modo compacto juntos en una fila: solo en lectura con lista larga
                        if (venta.items.size > 4 && modoInline == ModoInlineComprobante.NINGUNO) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = EstiloApple.fondoPista,
                                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = EstiloApple.textoMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (filtroItems.isEmpty()) {
                                                Text(
                                                    text = "Filtrar entre los ${venta.items.size} productos por nombre o lote...",
                                                    fontFamily = InterPremium,
                                                    fontSize = 12.sp,
                                                    color = EstiloApple.textoMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            val estadoFiltro = rememberTextoSincronizado(filtroItems) { filtroItems = it }
                                            BasicTextFieldAutoAjustable(
                                                value = estadoFiltro.value,
                                                onValueChange = { estadoFiltro.onValueChange(it) },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    fontFamily = InterPremium,
                                                    fontSize = 12.5.sp,
                                                    color = EstiloApple.textoTitulo
                                                ),
                                                cursorBrush = SolidColor(EstiloApple.acento),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .vioraKeyboard(
                                                        idCampo = "ventas_dia_filtro_items",
                                                        etiqueta = "Filtrar productos del comprobante",
                                                        valorActual = estadoFiltro.value.text,
                                                        modo = ModoTecladoViora.ALFANUMERICO,
                                                        placeholder = "Nombre o lote...",
                                                        alCambiarValor = { estadoFiltro.onTextoDirecto(it) }
                                                    )
                                            )
                                        }
                                        if (filtroItems.isNotEmpty()) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Limpiar filtro",
                                                tint = EstiloApple.textoSecundario,
                                                modifier = Modifier
                                                    .size(15.dp)
                                                    .clickable { filtroItems = "" }
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = { vistaCompacta = !vistaCompacta },
                                    shape = CircleShape,
                                    color = if (vistaCompacta) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista,
                                    border = BorderStroke(
                                        0.5.dp,
                                        if (vistaCompacta) EstiloApple.acento.copy(alpha = 0.45f) else EstiloApple.bordeTarjeta
                                    )
                                ) {
                                    Text(
                                        text = if (vistaCompacta) "Compacta" else "Detallada",
                                        fontFamily = InterPremium,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (vistaCompacta) EstiloApple.acento else EstiloApple.textoSecundario,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Aviso de anulación ya ejecutada
                        if (venta.estado == Venta.ESTADO_ANULADA) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EstiloApple.rojo.copy(alpha = 0.08f),
                                border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "ANULACIÓN AUDITADA · ${venta.anulacionMotivo.ifBlank { "Sin motivo" }}",
                                        fontFamily = InterPremium,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EstiloApple.rojo,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (venta.numeroNotaCredito.isNotBlank()) {
                                        Text(
                                            text = "NC: ${venta.numeroNotaCredito}",
                                            fontFamily = InterPremium,
                                            fontSize = 11.sp,
                                            color = EstiloApple.textoTitulo
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                    // ── LISTA LAZY DE PRODUCTOS COMO ÍTEMS DE BOLETA (SIN TARJETAS) ──
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        if (modoInline == ModoInlineComprobante.ANULAR) {
                            item(key = "banner_anular_inline") {
                                BannerAnulacionInline(
                                    venta = venta,
                                    motivoSeleccionado = motivoAnulacion,
                                    procesando = procesandoAnulacion,
                                    error = errorAnulacion,
                                    onSeleccionarMotivo = { motivoAnulacion = it },
                                    onCancelar = { onModoInline(ModoInlineComprobante.NINGUNO) },
                                    onConfirmar = { onConfirmarAnular(motivoAnulacion) }
                                )
                            }
                        }
                        itemsIndexed(
                            items = itemsFiltrados,
                            key = { idx, item -> "${item.productoId}_${item.presentacionId}_$idx" }
                        ) { index, item ->
                            FilaItemComprobanteApple(
                                item = item,
                                simbolo = simbolo,
                                compacto = vistaCompacta
                            )
                            if (index < itemsFiltrados.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f)
                                )
                            }
                        }
                    }

                    // ── PIE DE BOLETA: divisor punteado + método de pago + TOTAL ──
                    PieBoletaModerna(
                        metodosPagoTexto = metodosPagoTexto,
                        total = venta.total,
                        simbolo = simbolo
                    )
                }
            }
        }

        // ── BARRA EXTERNA: acciones excluidas de la boleta (Imprimir + WhatsApp) ──
        BarraAccionesComprobanteApple(
            imprimiendo = imprimiendo,
            eventoGloboImpresion = eventoGloboImpresion,
            onConsumirGloboImpresion = onConsumirGloboImpresion,
            onImprimir = onImprimir,
            onCompartirWhatsApp = { compartirComprobantePorWhatsApp(context, venta, simbolo) }
        )

        // ── NOTAS DE CRÉDITO / DEVOLUCIONES ASOCIADAS (fuera del papel de la boleta) ──
        if (devolucionesDeVenta.isNotEmpty() || venta.devolucionNumeroNotaCredito.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            SeccionNotasCreditoExternasApple(
                venta = venta,
                devoluciones = devolucionesDeVenta,
                simbolo = simbolo,
                onImprimirConstancia = onImprimirConstanciaDevolucion
            )
        }
    }
}

@Composable
private fun SeccionNotasCreditoExternasApple(
    venta: Venta,
    devoluciones: List<DevolucionVenta>,
    simbolo: String,
    onImprimirConstancia: ((DevolucionVenta?) -> Unit)?
) {
    var expandido by remember(venta.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (devoluciones.isNotEmpty()) {
            devoluciones.forEach { dev ->
                Surface(
                    onClick = { expandido = !expandido },
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoPista,
                    border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = EstiloApple.rojo.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = "NC",
                                        fontFamily = InterPremium,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EstiloApple.rojo,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = dev.numeroCompleto.ifBlank { "Nota de crédito" },
                                        fontFamily = InterPremium,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EstiloApple.textoTitulo,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                    Text(
                                        text = "${dev.metodoReembolso.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() }} · ${if (expandido) "Ocultar detalle" else "Ver detalle"}",
                                        fontFamily = InterPremium,
                                        fontSize = 11.5.sp,
                                        color = EstiloApple.textoSecundario
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "- $simbolo ${String.format(Locale.US, "%.2f", dev.montoReembolso)}",
                                    fontFamily = InterPremium,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.rojo,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                if (onImprimirConstancia != null) {
                                    Surface(
                                        onClick = { onImprimirConstancia(dev) },
                                        shape = CircleShape,
                                        color = EstiloApple.fondoTarjeta,
                                        border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta)
                                    ) {
                                        Text(
                                            text = "Imprimir",
                                            fontFamily = InterPremium,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EstiloApple.textoTitulo,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (expandido && dev.items.isNotEmpty()) {
                            HorizontalDivider(
                                color = EstiloApple.bordeTarjeta.copy(alpha = 0.65f),
                                thickness = 0.5.dp
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                dev.items.forEach { itD ->
                                    val condTxt = if (itD.condicion == "APTA") "Sellado" else "Dañado"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${itD.cantidad}× ${itD.nombreProducto} ($condTxt)",
                                            fontFamily = InterPremium,
                                            fontSize = 12.sp,
                                            color = EstiloApple.textoTitulo,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "$simbolo ${String.format(Locale.US, "%.2f", itD.monto)}",
                                            fontFamily = InterPremium,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EstiloApple.textoSecundario,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (venta.devolucionNumeroNotaCredito.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EstiloApple.fondoPista,
                border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nota de crédito ${venta.devolucionNumeroNotaCredito}",
                        fontFamily = InterPremium,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = EstiloApple.textoTitulo
                    )
                    if (venta.devolucionMetodoReembolso.isNotBlank()) {
                        Text(
                            text = venta.devolucionMetodoReembolso.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() },
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.rojo
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerAnulacionInline(
    venta: Venta,
    motivoSeleccionado: String,
    procesando: Boolean,
    error: String?,
    onSeleccionarMotivo: (String) -> Unit,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EstiloApple.rojo.copy(alpha = 0.08f),
        border = BorderStroke(0.8.dp, EstiloApple.rojo.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Anular ${venta.tipoComprobante.uppercase()} ${venta.numeroCompleto}",
                        fontFamily = InterPremium,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = EstiloApple.rojo
                    )
                    Text(
                        text = "Se comunicará la baja y se repondrá el stock del lote automáticamente.",
                        fontFamily = InterPremium,
                        fontSize = 11.5.sp,
                        color = EstiloApple.textoSecundario
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BotonGuiaDirecta(tutorialId = "ventas_anular")

                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = EstiloApple.textoSecundario,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(enabled = !procesando) { onCancelar() }
                    )
                }
            }

            Text(
                text = "MOTIVO DE ANULACIÓN",
                fontFamily = InterPremium,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                color = EstiloApple.textoSecundario
            )
            SelectorCompactoInline(
                texto = motivoSeleccionado,
                esPlaceholder = false,
                opciones = CatalogoMotivosCaja.MOTIVOS_ANULACION.map { it to it },
                onSeleccionar = onSeleccionarMotivo,
                modifier = Modifier.fillMaxWidth()
            )

            if (error != null) {
                Text(
                    text = error,
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EstiloApple.rojo
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onCancelar,
                    enabled = !procesando,
                    shape = RoundedCornerShape(8.dp),
                    color = EstiloApple.fondoPista,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                ) {
                    Text(
                        text = "Conservar boleta",
                        fontFamily = InterPremium,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.textoTitulo,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onConfirmar,
                    enabled = !procesando,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EstiloApple.rojo),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    if (procesando) {
                        CargaApple(size = 14.dp, strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = "Confirmar Anulación",
                        fontFamily = InterPremium,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectorCompactoInline(
    texto: String,
    esPlaceholder: Boolean,
    opciones: List<Pair<String, String>>,
    onSeleccionar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandido by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { expandido = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = texto,
                    fontFamily = InterPremium,
                    fontSize = 12.sp,
                    fontWeight = if (esPlaceholder) FontWeight.Normal else FontWeight.Medium,
                    color = if (esPlaceholder) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = EstiloApple.textoSecundario,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        DropdownMenu(
            expanded = expandido,
            onDismissRequest = { expandido = false },
            modifier = Modifier.background(EstiloApple.fondoTarjeta)
        ) {
            opciones.forEach { (id, titulo) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = titulo,
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            color = EstiloApple.textoTitulo
                        )
                    },
                    onClick = {
                        expandido = false
                        onSeleccionar(id)
                    }
                )
            }
        }
    }
}

/**
 * Fila limpia de producto como ítem de boleta (sin tarjeta envolvente).
 */
@Composable
private fun FilaItemComprobanteApple(
    item: ItemVenta,
    simbolo: String,
    compacto: Boolean
) {
    val loteTexto = when {
        item.lotesConsumidos.isNotEmpty() -> "Lote: ${item.lotesConsumidos.joinToString { it.loteNumero }}"
        item.loteSugerido.isNotBlank() -> "Lote: ${item.loteSugerido}"
        else -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (compacto) 7.dp else 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = "${item.cantidad}×",
                fontFamily = InterPremium,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = EstiloApple.textoSecundario,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.widthIn(min = 24.dp)
            )

            if (compacto) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = item.nombreProducto,
                        fontFamily = InterPremium,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoTitulo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (loteTexto.isNotBlank()) {
                        Text(
                            text = loteTexto,
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            color = EstiloApple.textoSecundario,
                            maxLines = 1
                        )
                    }
                    if (item.cantidadDevuelta > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = EstiloApple.ambar.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${item.cantidadDevuelta} dev.",
                                fontFamily = InterPremium,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = EstiloApple.ambar,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            } else {
                val totalmenteDevuelto = item.cantidadDevolvible == 0 && item.cantidadDevuelta > 0
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.nombreProducto,
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (totalmenteDevuelto) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                            textDecoration = if (totalmenteDevuelto) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.cantidadDevuelta > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (totalmenteDevuelto) EstiloApple.rojo.copy(alpha = 0.12f) else EstiloApple.ambar.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (totalmenteDevuelto) "Devuelto" else "${item.cantidadDevuelta} devuelto · quedan ${item.cantidadDevolvible}",
                                    fontFamily = InterPremium,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (totalmenteDevuelto) EstiloApple.rojo else EstiloApple.ambar,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    val detalleLinea = listOfNotNull(
                        item.presentacionNombre.takeIf { it.isNotBlank() },
                        loteTexto.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (detalleLinea.isNotBlank()) {
                        Text(
                            text = detalleLinea,
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            color = EstiloApple.textoSecundario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (item.cambiosMismoProducto.isNotEmpty()) {
                        val fmtCambio = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
                        item.cambiosMismoProducto.forEach { ch ->
                            val fechaStr = if (ch.fechaMs > 0L) fmtCambio.format(Date(ch.fechaMs)) else ""
                            val textoCambio = listOfNotNull(
                                "Cambiado ${ch.cantidad}×",
                                fechaStr.takeIf { it.isNotBlank() },
                                ch.motivo.takeIf { it.isNotBlank() }
                            ).joinToString(" · ")
                            Text(
                                text = textoCambio,
                                fontFamily = InterPremium,
                                fontSize = 10.sp,
                                color = EstiloApple.textoMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        val totalmenteDevueltoPrecio = item.cantidadDevolvible == 0 && item.cantidadDevuelta > 0
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$simbolo ${String.format(Locale.US, "%.2f", item.subtotal)}",
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (totalmenteDevueltoPrecio) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                textDecoration = if (totalmenteDevueltoPrecio) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            if (!compacto && item.cantidad > 1) {
                Text(
                    text = "$simbolo ${String.format(Locale.US, "%.2f", item.precioUnitario)} c/u",
                    fontFamily = InterPremium,
                    fontSize = 10.sp,
                    color = EstiloApple.textoMuted,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

/**
 * Pie de boleta moderna: línea punteada tipo ticket, método de pago y monto TOTAL abajo.
 */
@Composable
private fun PieBoletaModerna(
    metodosPagoTexto: String,
    total: Double,
    simbolo: String
) {
    val colorLinea = EstiloApple.bordeTarjeta
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
        ) {
            drawLine(
                color = colorLinea,
                start = Offset(0f, 0f),
                end = Offset(size.width, 0f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pagado con",
                fontFamily = InterPremium,
                fontSize = 11.5.sp,
                color = EstiloApple.textoSecundario
            )
            Text(
                text = metodosPagoTexto,
                fontFamily = InterPremium,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "TOTAL",
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = EstiloApple.textoSecundario
            )
            Text(
                text = "$simbolo ${String.format(Locale.US, "%.2f", total)}",
                fontFamily = InterPremium,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                color = EstiloApple.textoTitulo,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

/**
 * Botón discreto `⋯` en la cabecera del comprobante para revelar Devolver y Anular
 * sin invadir la barra inferior de acciones frecuentes.
 */
@Composable
fun BotonMenuAccionesComprobante(
    esDeTurnoCerrado: Boolean,
    esTurnoVencido: Boolean,
    estadoVenta: String,
    anulacionActiva: Boolean,
    puedeDevolver: Boolean,
    puedeAnular: Boolean,
    onDevolver: () -> Unit,
    onAnular: () -> Unit,
    tamanoBoton: Dp = 36.dp,
    tamanoIcono: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val mostrarDevolver = puedeDevolver && estadoVenta != Venta.ESTADO_ANULADA
    val mostrarAnular = puedeAnular && estadoVenta == Venta.ESTADO_COMPLETADA
    if (!mostrarDevolver && !mostrarAnular) return

    val permiteDevolver = estadoVenta != Venta.ESTADO_DEVOLUCION_TOTAL && !esTurnoVencido
    val habilitadoAnular = !esDeTurnoCerrado && !esTurnoVencido
    var menuExpandido by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { menuExpandido = true },
            shape = CircleShape,
            color = if (menuExpandido) {
                EstiloApple.acento.copy(alpha = 0.14f)
            } else if (FDColors.isDark) {
                Color(0xFF2C2C2E)
            } else {
                Color(0xFFF2F2F7)
            },
            modifier = Modifier.size(tamanoBoton)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = FeatherIcons.MoreHorizontal,
                    contentDescription = "Más opciones del comprobante",
                    modifier = Modifier.size(tamanoIcono),
                    tint = if (menuExpandido) {
                        EstiloApple.acento
                    } else if (FDColors.isDark) {
                        Color(0xFFA1A1AA)
                    } else {
                        Color(0xFF86868B)
                    }
                )
            }
        }

        if (menuExpandido) {
            val offsetY = with(LocalDensity.current) { (tamanoBoton + 6.dp).roundToPx() }
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, offsetY),
                onDismissRequest = { menuExpandido = false },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 14.dp,
                    modifier = Modifier.width(256.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (mostrarDevolver) {
                            ItemMenuPopoverApple(
                                icono = FeatherIcons.RotateCcw,
                                titulo = "Devolver productos",
                                subtitulo = if (permiteDevolver) {
                                    "Cambiar o reembolsar"
                                } else if (esTurnoVencido) {
                                    "Turno vencido"
                                } else {
                                    "Ya devuelta totalmente"
                                },
                                habilitado = permiteDevolver,
                                esDestructivo = false,
                                onClick = {
                                    menuExpandido = false
                                    onDevolver()
                                }
                            )
                        }

                        if (mostrarDevolver && mostrarAnular) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = EstiloApple.bordeTarjeta,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }

                        if (mostrarAnular) {
                            ItemMenuPopoverApple(
                                icono = FeatherIcons.Slash,
                                titulo = if (anulacionActiva) "Cerrar anulación" else "Anular comprobante",
                                subtitulo = if (habilitadoAnular) {
                                    "Deja sin efecto la venta"
                                } else if (esDeTurnoCerrado) {
                                    "Turno ya cerrado"
                                } else {
                                    "Turno vencido"
                                },
                                habilitado = habilitadoAnular,
                                esDestructivo = true,
                                onClick = {
                                    menuExpandido = false
                                    onAnular()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemMenuPopoverApple(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    titulo: String,
    subtitulo: String,
    habilitado: Boolean,
    esDestructivo: Boolean,
    onClick: () -> Unit
) {
    val colorTitulo = when {
        !habilitado -> EstiloApple.textoSecundario
        esDestructivo -> EstiloApple.rojo
        else -> EstiloApple.textoTitulo
    }
    val fondoInsignia = when {
        !habilitado -> EstiloApple.fondoPista
        esDestructivo -> EstiloApple.rojo.copy(alpha = 0.12f)
        else -> EstiloApple.fondoPista
    }
    val colorIcono = when {
        !habilitado -> EstiloApple.textoMuted
        esDestructivo -> EstiloApple.rojo
        else -> EstiloApple.textoTitulo
    }

    Surface(
        onClick = onClick,
        enabled = habilitado,
        shape = RoundedCornerShape(11.dp),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(fondoInsignia),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = colorIcono
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = titulo,
                    fontFamily = InterPremium,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitulo,
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Barra inferior de acciones frecuentes del comprobante: Imprimir y Compartir por WhatsApp.
 */
@Composable
private fun BarraAccionesComprobanteApple(
    imprimiendo: Boolean,
    eventoGloboImpresion: EventoGloboImpresion?,
    onConsumirGloboImpresion: () -> Unit,
    onImprimir: () -> Unit,
    onCompartirWhatsApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estadoImpresora by ImpresionPrefs.estadoFlow.collectAsState()
    val tieneImpresora = estadoImpresora.tieneImpresoraAsignada

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (eventoGloboImpresion != null) {
                    GloboImpresionFlotante(
                        evento = eventoGloboImpresion,
                        onTerminar = onConsumirGloboImpresion
                    )
                }

                Surface(
                    onClick = onImprimir,
                    enabled = !imprimiendo,
                    shape = CircleShape,
                    color = EstiloApple.fondoPista,
                    border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (imprimiendo) {
                        CargaApple(color = EstiloApple.textoTitulo, size = 15.dp, strokeWidth = 2.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "Imprimiendo...",
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.textoTitulo
                        )
                    } else {
                        Icon(
                            imageVector = FeatherIcons.Printer,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = if (tieneImpresora) EstiloApple.textoTitulo else EstiloApple.textoSecundario
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "Imprimir",
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (tieneImpresora) EstiloApple.textoTitulo else EstiloApple.textoSecundario
                        )
                    }
                }
            }
            }

            Button(
                onClick = onCompartirWhatsApp,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EstiloApple.verde,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1.25f)
                    .height(38.dp)
            ) {
                Icon(
                    imageVector = FeatherIcons.MessageCircle,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "Enviar por WhatsApp",
                    fontFamily = InterPremium,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class ParticulaConfeti(
    val anguloRad: Float,
    val velocidad: Float,
    val radioDp: Float,
    val color: Color,
    val esRectangulo: Boolean
)

/**
 * Globo flotante que nace desde el botón Imprimir:
 * - Error: globo rojo con balanceo suave lateral que muestra la causa y se desvanece.
 * - Éxito: globo verde que sube y explota en confeti de colores.
 */
@Composable
private fun GloboImpresionFlotante(
    evento: EventoGloboImpresion,
    onTerminar: () -> Unit
) {
    val subida = remember(evento.id) { Animatable(0f) }
    val alfaGlobo = remember(evento.id) { Animatable(1f) }
    val escalaGlobo = remember(evento.id) { Animatable(0.65f) }
    val progresoConfeti = remember(evento.id) { Animatable(0f) }
    var mostrandoConfeti by remember(evento.id) { mutableStateOf(false) }

    val vaiven by rememberInfiniteTransition(label = "vaiven_globo").animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "oscilacion"
    )

    val particulas = remember(evento.id) {
        val paleta = listOf(
            Color(0xFF34C759),
            Color(0xFF007AFF),
            Color(0xFFFFCC00),
            Color(0xFFFF3B30),
            Color(0xFFAF52DE),
            Color(0xFF5AC8FA)
        )
        List(22) { idx ->
            val angulo = ((idx.toFloat() / 22f) * (2f * Math.PI.toFloat())) + ((idx % 3) * 0.14f)
            val vel = 0.65f + ((idx * 37) % 10) * 0.055f
            ParticulaConfeti(
                anguloRad = angulo,
                velocidad = vel,
                radioDp = if (idx % 2 == 0) 4.5f else 6f,
                color = paleta[idx % paleta.size],
                esRectangulo = idx % 3 == 0
            )
        }
    }

    LaunchedEffect(evento.id) {
        subida.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        escalaGlobo.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
        if (evento.exito) {
            kotlinx.coroutines.delay(300)
            mostrandoConfeti = true
            escalaGlobo.animateTo(1.25f, tween(140))
            alfaGlobo.animateTo(0f, tween(140))
            progresoConfeti.animateTo(1f, tween(780, easing = LinearEasing))
            onTerminar()
        } else {
            kotlinx.coroutines.delay(2500)
            alfaGlobo.animateTo(0f, tween(260))
            onTerminar()
        }
    }

    val density = LocalDensity.current
    val offsetY = with(density) { 46.dp.roundToPx() }
    val colorGlobo = if (evento.exito) EstiloApple.verde else EstiloApple.rojo

    Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(0, -offsetY),
        properties = PopupProperties(focusable = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .widthIn(min = 190.dp, max = 260.dp)
                .height(110.dp)
        ) {
            if (mostrandoConfeti) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = progresoConfeti.value
                    val centro = Offset(size.width / 2f, size.height * 0.58f)
                    val maxRadio = size.minDimension * 0.65f
                    val alphaConfeti = (1f - p).coerceIn(0f, 1f)
                    particulas.forEach { part ->
                        val dist = maxRadio * p * part.velocidad
                        val dx = kotlin.math.cos(part.anguloRad) * dist
                        val dy = kotlin.math.sin(part.anguloRad) * dist + (p * p * 26.dp.toPx())
                        val pos = Offset(centro.x + dx, centro.y + dy)
                        val rPx = part.radioDp.dp.toPx()
                        val c = part.color.copy(alpha = alphaConfeti)
                        if (part.esRectangulo) {
                            rotate(degrees = p * 260f, pivot = pos) {
                                drawRect(
                                    color = c,
                                    topLeft = Offset(pos.x - rPx, pos.y - rPx * 0.6f),
                                    size = Size(rPx * 2f, rPx * 1.2f)
                                )
                            }
                        } else {
                            drawCircle(color = c, radius = rPx * 0.7f, center = pos)
                        }
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    val desplazamientoSube = (1f - subida.value) * 18.dp.toPx()
                    val balanceoX = if (evento.exito) 0f else vaiven * 4.dp.toPx()
                    val rotacion = if (evento.exito) 0f else vaiven * 2.2f
                    translationY = desplazamientoSube
                    translationX = balanceoX
                    rotationZ = rotacion
                    scaleX = escalaGlobo.value
                    scaleY = escalaGlobo.value
                    alpha = alfaGlobo.value
                }
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colorGlobo,
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (evento.exito) FeatherIcons.Check else FeatherIcons.AlertCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = evento.mensaje,
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // Piquito / nudo inferior del globo apuntando al botón Imprimir
                Canvas(modifier = Modifier.size(width = 14.dp, height = 7.dp)) {
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width / 2f, size.height)
                        close()
                    }
                    drawPath(path = path, color = colorGlobo)
                }
            }
        }
    }
}

private fun compartirComprobantePorWhatsApp(
    context: Context,
    venta: Venta,
    simbolo: String
) {
    val fmtFechaHora = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    val fechaTexto = if (venta.fechaHoraMs > 0) fmtFechaHora.format(Date(venta.fechaHoraMs)) else "--"
    val tituloComprobante = "${venta.tipoComprobante.uppercase()} ${venta.numeroCompleto}".trim()
    val metodos = venta.pagos
        .map { it.nombreMetodo }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" + ")
        .ifBlank { "Efectivo" }

    val resumen = buildString {
        appendLine("*$tituloComprobante*")
        appendLine("Fecha: $fechaTexto")
        if (venta.cliente.nombre.isNotBlank()) {
            appendLine("Cliente: ${venta.cliente.nombre}")
        }
        if (venta.estado == Venta.ESTADO_ANULADA) {
            appendLine("Estado: ANULADA")
        }
        appendLine()
        venta.items.forEach { item ->
            val subtotalTxt = String.format(Locale.US, "%.2f", item.subtotal)
            appendLine("• ${item.cantidad}x ${item.nombreProducto} — $simbolo $subtotalTxt")
        }
        appendLine()
        appendLine("*Total: $simbolo ${String.format(Locale.US, "%.2f", venta.total)}* ($metodos)")
    }.trim()

    try {
        val pm = context.packageManager
        val paqueteWa = listOf("com.whatsapp", "com.whatsapp.w4b")
            .firstOrNull { pm.getLaunchIntentForPackage(it) != null }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, resumen)
            if (paqueteWa != null) `package` = paqueteWa
        }
        if (paqueteWa != null) {
            context.startActivity(intent)
        } else {
            context.startActivity(Intent.createChooser(intent, "Enviar comprobante por WhatsApp"))
        }
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "No se pudo abrir WhatsApp: ${e.message ?: "aplicación no disponible"}",
            Toast.LENGTH_SHORT
        ).show()
    }
}
