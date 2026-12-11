package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.modelo.EntradaBitacoraPedido
import com.app.administradorfarmadon.compras.modelo.EntradaDevolucionPedido
import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.RecepcionEntrega
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Detalle de un pedido realizado: productos, movimientos (llegadas y devoluciones)
 * y bitácora. En camino ofrece recibir/cancelar/descartar; en Historial es solo consulta.
 * La historia no se reescribe: crecer entra por enviar, encoger por descarte o devolución.
 */
@Composable
fun ReposicionDetallePedidoRealizado(
    pedido: PedidoCompra,
    simboloMoneda: String,
    onVolver: () -> Unit,
    onRecibirMercaderia: () -> Unit = {},
    onCerrarConAjuste: (onResultado: ((Boolean, String) -> Unit)?) -> Unit = {},
    onCancelar: (onResultado: ((Boolean, String) -> Unit)?) -> Unit = {},
    onDescartarFaltantes: (List<String>, (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    // Solo lectura (historial): muestra todo, no ofrece ninguna acción.
    soloLectura: Boolean = false,
    // Anexar papel tardío: solo cuando hay mercadería sin comprobante (orden con S/C).
    mostrarAnexarFactura: Boolean = false,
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
    ) -> Unit = { _, _, _, _, _, _, _, _ -> }
) {
    var confirmarAjuste by remember { mutableStateOf(false) }
    var procesandoCancelacionDirecta by remember(pedido.id) { mutableStateOf(false) }
    var errorCancelacionDirecta by remember(pedido.id) { mutableStateOf<String?>(null) }
    var mostrarMenu by remember { mutableStateOf(false) }
    var mostrarDialogoAnexar by remember { mutableStateOf(false) }
    var mostrarDialogoDescartar by remember { mutableStateOf(false) }
    var procesandoDescartar by remember { mutableStateOf(false) }
    // Pestañas del detalle: cada historia en su carril, cero scroll infinito.
    var tabDetalle by remember(pedido.id) { mutableIntStateOf(0) } // 0 productos · 1 entregas · 2 bitácora
    // Al cambiar de orden o de pestaña, el contenido vuelve arriba: sin esto,
    // "MOVIMIENTOS" podía abrirse a mitad de la lista anterior.
    val scrollDetalle = rememberScrollState()
    LaunchedEffect(pedido.id, tabDetalle) {
        scrollDetalle.scrollTo(0)
    }

    val puedeRecibir = MaquinaEstadosPedido.puedeRecibir(pedido.estado)
    val tieneFacturaViva = remember(pedido.recepciones) {
        pedido.recepciones.any {
            it.numeroFactura.isNotBlank() &&
                !it.esAnulacion &&
                !it.esNotaCredito &&
                !it.esDevolucion
        }
    }
    val puedeCancelar = MaquinaEstadosPedido.puedeCancelar(
        pedido.estado,
        pedido.totalEntregasFisicas,
        pedido.montoFacturadoReal,
        tieneFacturaViva
    )
    val puedeCerrarConAjuste = MaquinaEstadosPedido.puedeCerrarConAjuste(pedido.estado, pedido.totalEntregasFisicas)
    val esPendiente = MaquinaEstadosPedido.perteneceAEnCamino(pedido.estado)

    val totales = remember(pedido) {
        com.app.administradorfarmadon.compras.logica.calcularTotalesDetalleOrden(pedido)
    }
    // La consulta histórica no reescribe la historia: la única excepción es
    // completar el papel que falta o reemplazar el anulado, que es una
    // corrección documental, no un cambio de la mercadería recibida.
    val hayComprobanteAnulado = remember(pedido.recepciones) {
        pedido.recepcionesFisicas.any { it.comprobanteAnulado }
    }
    val necesitaComprobante = totales.esSinComprobanteActual || hayComprobanteAnulado
    val anexarPermitido = (mostrarAnexarFactura || necesitaComprobante) &&
        (!soloLectura || necesitaComprobante)
    // La recepción quedó sin papel porque su factura fue anulada (no porque haya
    // entrado S/C). Cambia el mensaje y el botón: se pide el comprobante correcto.
    val visual = remember(pedido, totales) {
        com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualDetalle(pedido, totales)
    }
    val colorBadgeEstado = when (pedido.estado) {
        "RECIBIDO" -> if (visual.tieneDeuda) EstiloApple.acento else EstiloApple.verde
        "COMPLETADA_AJUSTE" -> if (visual.tieneDeuda) EstiloApple.acento else EstiloApple.verde
        "CANCELADO" -> EstiloApple.rojo
        "ENTREGA_PARCIAL" -> EstiloApple.acento
        "ENVIADO" -> EstiloApple.acento
        else -> EstiloApple.rojo
    }

    val miIdentificador = remember { com.app.administradorfarmadon.compras.modelo.identificadorPresenciaActual() }
    val ahoraMs = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
    val hayPresenciaAjena = pedido.presenciaAjenaActiva(miIdentificador, ahoraMs)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Cabecera limpia estilo Apple iPadOS (una sola acción de cerrar a la derecha, R31)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Orden ${pedido.numeroOrden.ifBlank { "sin número" }}",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        InsigniaCapsula(
                            texto = visual.etiquetaBadge,
                            color = colorBadgeEstado
                        )
                    }

                    val fechaPrincipal = com.app.administradorfarmadon.compras.logica.fechaVisiblePedido(pedido)
                    val identidadProveedor = buildString {
                        append(pedido.proveedorNombre.ifBlank { "Proveedor sin nombre" })
                        if (pedido.proveedorRuc.isNotBlank()) {
                            append(" · RUC ${pedido.proveedorRuc}")
                        }
                        if (fechaPrincipal.isNotBlank()) {
                            append(" · $fechaPrincipal")
                        }
                    }
                    Text(
                        text = identidadProveedor,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Menú ⋮: acciones secundarias (cancelar, cerrar con ajuste, descartar resto)
                val faltantesCabecera = pedido.items.filter { it.cantidadPendiente > 0 }
                val puedeDescartarResto = !soloLectura && esPendiente && faltantesCabecera.isNotEmpty() && pedido.items.any { it.cantidadRecibida > 0 }
                if (!soloLectura && (puedeCerrarConAjuste || puedeDescartarResto)) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .toqueApple(enabled = true) { mostrarMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Más opciones",
                                tint = FDColors.TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = mostrarMenu,
                            onDismissRequest = { mostrarMenu = false },
                            containerColor = EstiloApple.fondoTarjeta
                        ) {
                            val hayPresenciaActiva = pedido.presenciaActiva(ahoraMs)
                            if (puedeDescartarResto) {
                                DropdownMenuItem(
                                    enabled = !procesandoDescartar && !hayPresenciaActiva,
                                    text = {
                                        Text(
                                            text = "Descartar faltantes (${faltantesCabecera.sumOf { it.cantidadPendiente }} und)",
                                            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                                            color = if (hayPresenciaActiva) FDColors.TextTertiary else FDColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        mostrarMenu = false
                                        mostrarDialogoDescartar = true
                                    }
                                )
                            }
                            if (puedeCerrarConAjuste) {
                                DropdownMenuItem(
                                    enabled = !hayPresenciaActiva,
                                    text = {
                                        Text(
                                            text = if (hayPresenciaActiva) {
                                                "Cerrar con ajuste (en recepción activa)"
                                            } else {
                                                "Cerrar con ajuste"
                                            },
                                            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                                            color = if (hayPresenciaActiva) FDColors.TextTertiary else FDColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        mostrarMenu = false
                                        confirmarAjuste = true
                                    }
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .toqueApple(enabled = !procesandoDescartar, onClick = onVolver),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar detalle",
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 0.5.dp)
        }

        if (visual.textoExplicativo.startsWith("ESTADO NO RECONOCIDO")) {
            NotaEnLineaApple(
                icono = Icons.Default.Warning,
                texto = "Estado no reconocido: esta orden tiene un estado inválido o dañado. Solo se encuentra en modo consulta.",
                color = EstiloApple.rojo
            )
        }

        // ── Control segmentado limpio estilo iOS (cada concepto en su carril, cero mezcla R31) ──
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = EstiloApple.fondoPista,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(
                    Triple(0, "Productos", pedido.items.size),
                    Triple(1, "Finanzas y Entregas", pedido.recepciones.size),
                    Triple(2, "Bitácora", pedido.bitacora.size)
                ).forEach { (idx, etiqueta, conteo) ->
                    val activo = tabDetalle == idx
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (activo) EstiloApple.segmentoActivo else Color.Transparent,
                        shadowElevation = if (activo) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { tabDetalle = idx }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (conteo > 0) "$etiqueta ($conteo)" else etiqueta,
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (activo) FDColors.TextPrimary else FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // ── Contenido dedicado por pestaña: Productos nunca se mezcla con Balance financiero ──
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (tabDetalle) {
                0 -> {
                    Surface(
                        color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (pedido.items.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Esta orden no tiene productos registrados.",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = FDColors.TextSecondary
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                itemsIndexed(
                                    items = pedido.items,
                                    key = { index, item -> "${item.productoId}_$index" }
                                ) { index, item ->
                                    FilaItemConsultaPedido(
                                        item = item,
                                        simboloMoneda = simboloMoneda,
                                        cancelado = pedido.estado == "CANCELADO"
                                    )
                                    if (index < pedido.items.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            color = EstiloApple.separador.copy(alpha = 0.35f),
                                            thickness = 0.5.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollDetalle),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ResumenDineroPedido(
                            totales = totales,
                            simboloMoneda = simboloMoneda,
                            comprobanteAnulado = hayComprobanteAnulado
                        )

                        if (totales.esSinComprobanteActual) {
                            NotaEnLineaApple(
                                icono = Icons.Default.Warning,
                                texto = if (hayComprobanteAnulado) {
                                    "Comprobante anulado: pendiente registrar factura vigente."
                                } else {
                                    "Sin comprobante fiscal registrado."
                                },
                                color = EstiloApple.acento
                            )
                        }

                        if (anexarPermitido) {
                            BotonPastilla(
                                texto = if (hayComprobanteAnulado) "Registrar comprobante correcto" else "Anexar factura",
                                onClick = { mostrarDialogoAnexar = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        SeccionRecepciones(
                            recepciones = pedido.recepciones,
                            devoluciones = pedido.devoluciones,
                            simboloMoneda = simboloMoneda
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollDetalle)
                    ) {
                        SeccionBitacora(pedido.bitacora)
                    }
                }
            }
        }

        // ── Pie fijo de una sola pieza: resumen compacto a la izquierda y única acción principal a la derecha (R31) ──
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 0.5.dp)

            if (!soloLectura && esPendiente && hayPresenciaAjena) {
                NotaEnLineaApple(
                    icono = Icons.Default.Warning,
                    texto = com.app.administradorfarmadon.compras.modelo.describirAvisoPresenciaHumana(
                        pedido.recepcionEditandoPor,
                        miIdentificador
                    ),
                    color = EstiloApple.acento
                )
            }

            val tieneRecibido = pedido.items.any { it.cantidadRecibida > 0 }
            val mostrarBotonRecibir = !soloLectura && esPendiente && puedeRecibir
            val montoPrincipal = if (totales.papelComprobante > 0.009) {
                totales.papelComprobante
            } else {
                pedido.totalInversion.coerceAtLeast(0.0)
            }
            val textoSaldoPie = when {
                pedido.estado == "CANCELADO" -> "Orden cancelada"
                totales.esSinComprobanteActual -> if (hayComprobanteAnulado) "Comprobante anulado" else "Sin comprobante"
                totales.tieneDeuda -> "Por pagar ${formatoMonto(simboloMoneda, totales.deudaPendiente)}"
                totales.pagadoAbonado > 0.009 -> "Pagado ${formatoMonto(simboloMoneda, totales.pagadoAbonado)}"
                else -> "Total estimado"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = buildString {
                            append("${pedido.items.size} prod · ${pedido.totalUnidades} und")
                            if (pedido.totalUnidadesRecibidas > 0) {
                                append(" · Recibidas ${pedido.totalUnidadesRecibidas}")
                            }
                        },
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatoMonto(simboloMoneda, montoPrincipal),
                            style = EstiloApple.cifra.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "· $textoSaldoPie",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = when {
                                pedido.estado == "CANCELADO" -> FDColors.TextTertiary
                                totales.tieneDeuda -> EstiloApple.acento
                                totales.pagadoAbonado > 0.009 -> EstiloApple.verde
                                else -> FDColors.TextSecondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!puedeCancelar && !soloLectura && esPendiente &&
                        (pedido.totalEntregasFisicas > 0 ||
                            pedido.montoFacturadoReal > 0.001 ||
                            tieneFacturaViva)
                    ) {
                        Text(
                            text = "No se cancela: ya tiene recepción, factura o pago. Usa un ajuste o una devolución.",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp
                            ),
                            color = FDColors.TextTertiary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (puedeCancelar || mostrarBotonRecibir) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (puedeCancelar) {
                            BotonPastilla(
                                texto = if (procesandoCancelacionDirecta) "Cancelando…" else "Cancelar orden",
                                onClick = {
                                    if (!hayPresenciaAjena && !procesandoDescartar && !procesandoCancelacionDirecta) {
                                        procesandoCancelacionDirecta = true
                                        errorCancelacionDirecta = null
                                        onCancelar { ok, msg ->
                                            procesandoCancelacionDirecta = false
                                            if (!ok) errorCancelacionDirecta = msg
                                        }
                                    }
                                },
                                icono = Icons.Default.Block,
                                habilitado = !hayPresenciaAjena && !procesandoDescartar && !procesandoCancelacionDirecta,
                                colorFondo = EstiloApple.rojo.copy(alpha = 0.10f),
                                colorTexto = if (hayPresenciaAjena) FDColors.TextTertiary else EstiloApple.rojo,
                                modifier = Modifier.height(40.dp)
                            )
                        }
                        if (mostrarBotonRecibir) {
                            BotonPastilla(
                                texto = when {
                                    hayPresenciaAjena -> "Recepción en curso"
                                    tieneRecibido -> "Recibir faltantes"
                                    else -> "Recibir mercadería"
                                },
                                onClick = onRecibirMercaderia,
                                principal = true,
                                habilitado = !hayPresenciaAjena,
                                modifier = Modifier.height(40.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (errorCancelacionDirecta != null) {
        Text(
            text = errorCancelacionDirecta ?: "",
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = EstiloApple.rojo,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }

    DialogosPedidoEnviado(
        proveedorNombre = pedido.proveedorNombre,
        unidadesPendientes = pedido.items.sumOf { it.cantidadPendiente },
        confirmarAjuste = confirmarAjuste,
        onCancelarAjuste = { confirmarAjuste = false },
        onConfirmarAjusteAction = { onExito, onError ->
            onCerrarConAjuste { ok, msg ->
                if (ok) onExito() else onError(msg)
            }
        }
    )

    // Anexar papel tardío: delegado a su componente limpio DialogoAnexarFacturaPedido.
    if (mostrarDialogoAnexar && anexarPermitido) {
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

    if (mostrarDialogoDescartar) {
        val faltantes = pedido.items.filter { it.cantidadPendiente > 0 }
        val totalFaltante = faltantes.sumOf { it.cantidadPendiente }
        AlertaApple(
            titulo = "Descartar todo el resto",
            mensaje = "Se descartarán $totalFaltante unidades que faltan por recibir. La factura se ajustará a lo recibido.",
            textoPrimario = if (procesandoDescartar) "Procesando…" else "Descartar todo",
            onPrimario = {
                mostrarDialogoDescartar = false
                procesandoDescartar = true
                onDescartarFaltantes(faltantes.map { it.productoId }) { _, _ ->
                    procesandoDescartar = false
                }
            },
            icono = Icons.Default.Warning,
            colorIcono = EstiloApple.ambar,
            textoSecundario = "Cancelar",
            onSecundario = { mostrarDialogoDescartar = false },
            destructiva = true,
            detalle = faltantes.joinToString("\n") { item ->
                "${item.productoNombre}: faltan ${item.cantidadPendiente} de ${item.cantidad}"
            }
        )
    }
}

/**
 * Representa la fila de consulta de un producto individual dentro del pedido,
 * usando etiquetas gráficas compactas y barra de avance en lugar de oraciones (`12-cerebro-diseno` §R31).
 */
@Composable
private fun FilaItemConsultaPedido(
    item: ItemPedidoCompra,
    simboloMoneda: String,
    cancelado: Boolean = false
) {
    val costoReal = item.costoRealUnitarioRecibido
    val precioUnitario = costoReal ?: item.precioCompra
    val presentacionLimpia = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
        .nombrePresentacionVisible(item.presentacion)
        .ifBlank { "Und" }
    val equivalencia = if (item.factorContenido > 1.0) {
        val contenido = item.cantidad * item.factorContenido
        " (${com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper.formatearCantidad(contenido)} ${item.unidadContenido.ifBlank { "und" }})"
    } else {
        ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.productoNombre,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "${item.cantidad} $presentacionLimpia$equivalencia",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                        )
                    }

                    Text(
                        text = if (precioUnitario > 0.0) {
                            "× $simboloMoneda ${String.format(Locale.US, "%,.2f", precioUnitario)}"
                        } else {
                            "Sin costo base"
                        },
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextSecondary
                    )
                }
            }

            Text(
                text = if (cancelado) {
                    "Cancelado"
                } else {
                    "$simboloMoneda ${String.format(Locale.US, "%,.2f", item.subtotal)}"
                },
                style = EstiloApple.cifra.copy(
                    fontSize = if (cancelado) 12.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (cancelado) FDColors.TextTertiary else FDColors.TextPrimary,
                textAlign = TextAlign.End
            )
        }

        if (item.cantidadRecibida > 0 && !cancelado) {
            val completo = item.cantidadPendiente <= 0
            val fraccion = (item.cantidadRecibida.toFloat() / item.cantidad.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val colorPista = EstiloApple.separador.copy(alpha = 0.25f)
            val colorBarra = if (completo) EstiloApple.verde else EstiloApple.acento

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(999.dp))
                ) {
                    val radio = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(color = colorPista, size = size, cornerRadius = radio)
                    if (fraccion > 0f) {
                        drawRoundRect(
                            color = colorBarra,
                            size = Size(width = size.width * fraccion, height = size.height),
                            cornerRadius = radio
                        )
                    }
                }
                Text(
                    text = if (completo) {
                        "${item.cantidadRecibida}/${item.cantidad} recibidas"
                    } else {
                        "${item.cantidadRecibida}/${item.cantidad} · Faltan ${item.cantidadPendiente}"
                    },
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colorBarra
                )
            }
        }
    }
}

/**
 * Ticket financiero visual de una sola capa (`12-cerebro-diseno` §R31):
 * incluye medidor gráfico de balance y cifras tabulares directas, cero párrafos explicativos.
 */
@Composable
private fun ResumenDineroPedido(
    totales: com.app.administradorfarmadon.compras.logica.TotalesDetalleOrden,
    simboloMoneda: String,
    comprobanteAnulado: Boolean = false
) {
    Surface(
        color = EstiloApple.fondoPista.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Balance financiero",
                    style = EstiloApple.tituloGrupo.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextSecondary
                )
                if (totales.esSinComprobanteActual) {
                    InsigniaCapsula(
                        texto = if (comprobanteAnulado) "Comprobante anulado" else "Sin comprobante",
                        color = EstiloApple.ambar
                    )
                } else {
                    InsigniaCapsula(
                        texto = if (totales.tieneDeuda) "Por liquidar" else "Al día",
                        color = if (totales.tieneDeuda) EstiloApple.ambar else EstiloApple.verde
                    )
                }
            }

            // Micro-gráfico de balance financiero (Pagado vs. Deuda pendiente)
            val baseTotal = maxOf(totales.papelComprobante, totales.pagadoAbonado + totales.deudaPendiente, 0.01)
            val fraccionPagado = (totales.pagadoAbonado / baseTotal).toFloat().coerceIn(0f, 1f)
            val colorPista = EstiloApple.separador.copy(alpha = 0.25f)
            val colorPagado = if (totales.tieneDeuda) EstiloApple.acento else EstiloApple.verde
            val colorDeuda = EstiloApple.ambar

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            ) {
                val radio = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(color = colorPista, size = size, cornerRadius = radio)
                val anchoPagado = size.width * fraccionPagado
                if (anchoPagado > 0f) {
                    drawRoundRect(
                        color = colorPagado,
                        size = Size(width = anchoPagado, height = size.height),
                        cornerRadius = radio
                    )
                }
                if (totales.tieneDeuda && anchoPagado < size.width) {
                    val yCentro = size.height / 2f
                    drawLine(
                        color = colorDeuda.copy(alpha = 0.7f),
                        start = Offset(anchoPagado + 4.dp.toPx(), yCentro),
                        end = Offset(size.width - 2.dp.toPx(), yCentro),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
                    )
                }
            }

            FilaTotalDetalle(
                etiqueta = "Comprobante neto",
                valor = formatoMonto(simboloMoneda, totales.papelComprobante)
            )

            FilaTotalDetalle(
                etiqueta = "Mercadería recibida",
                valor = formatoMonto(simboloMoneda, totales.recibidoFisico)
            )

            FilaTotalDetalle(
                etiqueta = "Abonado",
                valor = formatoMonto(simboloMoneda, totales.pagadoAbonado),
                color = if (totales.pagadoAbonado > 0.009) EstiloApple.verde else FDColors.TextPrimary
            )

            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 0.5.dp)

            FilaTotalDetalle(
                etiqueta = if (totales.tieneDeuda) "Saldo por pagar" else "Saldo pendiente",
                valor = formatoMonto(simboloMoneda, totales.deudaPendiente),
                color = if (totales.tieneDeuda) EstiloApple.ambar else EstiloApple.verde,
                destacado = true
            )
        }
    }
}

/** Una fila de total con números tabulares (`tnum`). */
@Composable
private fun FilaTotalDetalle(
    etiqueta: String,
    valor: String,
    color: Color = FDColors.TextPrimary,
    destacado: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontWeight = if (destacado) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = if (destacado) 13.5.sp else 13.sp
            ),
            color = if (destacado) FDColors.TextPrimary else FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = EstiloApple.cifra.copy(
                fontWeight = if (destacado) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = if (destacado) 16.sp else 14.sp,
                fontFeatureSettings = "tnum"
            ),
            color = color
        )
    }
}

/** Formato único de dinero del detalle: símbolo del negocio y dos decimales. */
private fun formatoMonto(simbolo: String, monto: Double): String =
    "$simbolo ${String.format(Locale.US, "%,.2f", monto)}"

/**
 * Visualiza la línea de tiempo histórica del pedido con sus hitos de creación, edición,
 * cancelación o recepciones asociadas.
 *
 * @param bitacora Lista ordenada de eventos registrados en la bitácora del pedido.
 */
@Composable
private fun SeccionBitacora(
    bitacora: List<EntradaBitacoraPedido>
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Bitácora",
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (bitacora.isEmpty()) {
            Text(
                text = "Sin registros de bitácora.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextTertiary
            )
        } else {
            // Línea de tiempo: punto de color por evento unidos por un hilo vertical.
            // Mismo contenido de siempre, ahora se lee como historia.
            val ordenada = bitacora.sortedByDescending { it.fechaMs }
            ordenada.forEachIndexed { index, entrada ->
                val tituloTipo = when (entrada.tipo) {
                    "CREACION" -> "Creación"
                    "CANCELACION" -> "Cancelación"
                    else -> "Edición"
                }
                val colorTipo = when (entrada.tipo) {
                    "CREACION" -> EstiloApple.acento
                    "CANCELACION" -> EstiloApple.rojo
                    else -> EstiloApple.ambar
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(colorTipo, CircleShape)
                        )
                        if (index < ordenada.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(FDColors.Border.copy(alpha = 0.6f))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = if (index < ordenada.lastIndex) 12.dp else 2.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "$tituloTipo · ${entrada.fecha}",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = colorTipo
                        )
                        Text(
                            text = entrada.detalle.ifBlank { "Sin detalle" } +
                                (if (entrada.usuario.isNotBlank()) " — Por ${entrada.usuario}" else ""),
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Despliega los movimientos físicos vinculados a la orden: entregas recibidas en almacén
 * y comprobantes asociados o faltantes, además de notas de crédito y devoluciones físicas (R3, R14, R25).
 *
 * @param recepciones Lista de entregas o devoluciones registradas para este pedido.
 * @param devoluciones Lista de devoluciones físicas al proveedor vinculadas a este pedido.
 * @param simboloMoneda Símbolo monetario correspondiente a la sede.
 */
@Composable
private fun SeccionRecepciones(
    recepciones: List<RecepcionEntrega>,
    devoluciones: List<EntradaDevolucionPedido> = emptyList(),
    simboloMoneda: String
) {
    val entregasFisicas = recepciones.filter { it.esEntregaFisica }.sortedByDescending { it.fechaMs }
    val devolucionesYAnulaciones = recepciones.filter { !it.esEntregaFisica }.sortedByDescending { it.fechaMs }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // ── BLOQUE 1: ENTREGAS RECIBIDAS ──
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Entregas recibidas (${entregasFisicas.size})",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (entregasFisicas.isEmpty()) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Sin entregas recibidas registradas.",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        entregasFisicas.forEachIndexed { index, rec ->
                            val esSc = rec.numeroFactura.isBlank() ||
                                com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado.esSinComprobante(rec.numeroFactura)
                            val montoEntregaReal = if (rec.montoFactura > 0.0) rec.montoFactura else rec.items.sumOf { it.costoTotalReal }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (esSc) {
                                            InsigniaCapsula(
                                                texto = "Sin comprobante",
                                                color = EstiloApple.ambar
                                            )
                                        } else {
                                            Text(
                                                text = "Comprobante ${rec.numeroFactura}",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = FDColors.TextPrimary
                                            )
                                        }
                                        if (rec.fechaLegible.isNotBlank()) {
                                            Text(
                                                text = rec.fechaLegible,
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Recibió: ${rec.usuarioNombre.ifBlank { "Personal de farmacia" }}",
                                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                        color = FDColors.TextTertiary
                                    )
                                    rec.items.forEach { item ->
                                        val loteTxt = if (item.loteNumero.isNotBlank()) " · Lote ${item.loteNumero}" else ""
                                        val vtoTxt = if (item.vencimiento.isNotBlank()) " (${item.vencimiento})" else ""
                                        val cantTxt = if (item.cantidadComprada > 0) {
                                            val pres = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
                                                .nombrePresentacionVisible(item.presentacion)
                                                .ifBlank { "und" }
                                            "${item.cantidadComprada} $pres"
                                        } else {
                                            "${com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper.formatearCantidad(item.cantidadTotal)} und."
                                        }
                                        val unitPrecio = when {
                                            item.cantidadComprada > 0 && item.costoTotalReal > 0.0 -> item.costoTotalReal / item.cantidadComprada
                                            item.costoUnitarioReal > 0.0 -> item.costoUnitarioReal
                                            else -> 0.0
                                        }
                                        val precioTxt = if (unitPrecio > 0.0) {
                                            " × ${formatoMonto(simboloMoneda, unitPrecio)}"
                                        } else ""
                                        Text(
                                            text = "${item.productoNombre}$loteTxt$vtoTxt · $cantTxt$precioTxt",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = FDColors.TextSecondary,
                                            modifier = Modifier.padding(top = 3.dp)
                                        )
                                    }
                                    if (rec.notas.isNotBlank()) {
                                        Text(
                                            text = rec.notas,
                                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                            color = EstiloApple.ambar
                                        )
                                    }
                                    // El cambio de presentación debe quedar visible después de
                                    // asentar: no fue un error del sistema, fue lo que trajo el
                                    // proveedor y así se registró en el acta.
                                    rec.items
                                        .filter { it.presentacionCambiada && it.presentacionPedida.isNotBlank() }
                                        .forEach { item ->
                                            Row(
                                                modifier = Modifier.padding(top = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.SwapHoriz,
                                                    contentDescription = null,
                                                    tint = EstiloApple.acento,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "Pediste ${item.presentacionPedida} · llegó " +
                                                        "${com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper.formatearCantidad(item.cantidadComprada.toDouble())} " +
                                                        "${item.presentacion}",
                                                    style = EstiloApple.auxiliar.copy(
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Medium
                                                    ),
                                                    color = EstiloApple.acento
                                                )
                                            }
                                        }
                                }

                                Text(
                                    text = "$simboloMoneda ${String.format(Locale.US, "%,.2f", montoEntregaReal)}",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextPrimary
                                )
                            }

                            if (index < entregasFisicas.lastIndex) {
                                SeparadorFino()
                            }
                        }
                    }
                }
            }
        }

        // ── BLOQUE 2: DEVOLUCIONES Y NOTAS DE CRÉDITO ──
        if (devolucionesYAnulaciones.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Ajustes, anulaciones y notas de crédito (${devolucionesYAnulaciones.size})",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        devolucionesYAnulaciones.forEachIndexed { index, rec ->
                            val titulo = when {
                                rec.esNotaCredito -> "Nota de crédito"
                                rec.esDevolucion -> "Devolución al proveedor"
                                rec.esAnulacion && rec.conDevolucion -> "Devolución"
                                rec.esAnulacion -> "Factura anulada"
                                else -> "Ajuste"
                            }
                            val colorInsignia = if (rec.esNotaCredito) EstiloApple.acento else EstiloApple.rojo
                            val unidades = if (rec.unidadesDevueltas > 0) rec.unidadesDevueltas 
                                else rec.items.sumOf { it.cantidadComprada + it.bonificacionGratis }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        InsigniaCapsula(
                                            texto = titulo,
                                            color = colorInsignia
                                        )
                                        if (rec.fechaLegible.isNotBlank()) {
                                            Text(
                                                text = rec.fechaLegible,
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                    }
                                    if (rec.numeroFactura.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "Factura afectada: ${rec.numeroFactura}",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                    }
                                    if (rec.esNotaCredito && rec.montoFactura > 0.0) {
                                        Text(
                                            text = "Monto acreditado: $simboloMoneda ${String.format(Locale.US, "%,.2f", rec.montoFactura)}",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = EstiloApple.acento
                                        )
                                    }
                                    rec.items.forEach { item ->
                                        val loteStr = if (item.loteNumero.isNotBlank()) " · Lote: ${item.loteNumero}" else ""
                                        val cantidadTexto = if (item.factorContenido > 0.0 && item.cantidadComprada > 0) {
                                            val contenido = item.cantidadComprada * item.factorContenido
                                            val nombrePres = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
                                                .nombrePresentacionVisible(item.presentacion)
                                                .ifBlank { "und" }
                                            "${item.cantidadComprada} $nombrePres " +
                                                "(${com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper.formatearCantidad(contenido)} ${item.unidadContenido.ifBlank { "und" }})"
                                        } else {
                                            "${com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper.formatearCantidad(item.cantidadTotal)} und."
                                        }
                                        val cambioTexto = if (item.presentacionCambiada && item.presentacionPedida.isNotBlank()) {
                                            " · Pedido: ${item.presentacionPedida} → Recibido: ${item.presentacion}"
                                        } else ""
                                        Text(
                                            text = "Producto: ${item.productoNombre}$loteStr ($cantidadTexto)$cambioTexto",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = FDColors.TextSecondary
                                        )
                                    }
                                    if (unidades > 0 && !rec.esNotaCredito) {
                                        Text(
                                            text = "Salieron $unidades und. del inventario",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = EstiloApple.rojo
                                        )
                                    }
                                    if (rec.motivo.isNotBlank()) {
                                        Text(
                                            text = "Motivo: ${rec.motivo}",
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                            color = FDColors.TextSecondary
                                        )
                                    }
                                    Text(
                                        text = "Responsable: ${rec.usuarioNombre.ifBlank { "Sistema" }}",
                                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                        color = FDColors.TextTertiary
                                    )
                                }
                            }

                            if (index < devolucionesYAnulaciones.lastIndex) {
                                SeparadorFino()
                            }
                        }
                    }
                }
            }
        }

        // ── BLOQUE 3: DEVOLUCIONES FÍSICAS AL PROVEEDOR ──
        if (devoluciones.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Devoluciones físicas de mercadería (${devoluciones.size})",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        devoluciones.sortedByDescending { it.fechaMs }.forEachIndexed { index, dev ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        InsigniaCapsula(
                                            texto = "Devolución física",
                                            color = EstiloApple.ambar
                                        )
                                        if (dev.fechaLegible.isNotBlank()) {
                                            Text(
                                                text = dev.fechaLegible,
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = dev.productoNombre + (if (dev.loteNumero.isNotBlank()) " · Lote: ${dev.loteNumero}" else ""),
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                    val cantStr = com.app.administradorfarmadon.compras.logica.textoDecimalCorto(dev.cantidadDevuelta)
                                    Text(
                                        text = "Salieron $cantStr und. del inventario",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = EstiloApple.rojo
                                    )
                                    if (dev.guiaRetiro.isNotBlank()) {
                                        Text(
                                            text = "Guía / Comprobante: ${dev.guiaRetiro}",
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                            color = FDColors.TextSecondary
                                        )
                                    }
                                    if (dev.motivo.isNotBlank()) {
                                        Text(
                                            text = "Motivo: ${dev.motivo}",
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                            color = FDColors.TextSecondary
                                        )
                                    }
                                    if (dev.usuarioEmail.isNotBlank()) {
                                        Text(
                                            text = "Responsable: ${dev.usuarioEmail}",
                                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                            color = FDColors.TextTertiary
                                        )
                                    }
                                }
                            }
                            if (index < devoluciones.lastIndex) {
                                SeparadorFino()
                            }
                        }
                    }
                }
            }
        }
    }
}
