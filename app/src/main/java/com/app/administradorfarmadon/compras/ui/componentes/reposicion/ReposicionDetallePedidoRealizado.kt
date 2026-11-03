package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    var confirmarCancelacion by remember { mutableStateOf(false) }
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
    val puedeCancelar = MaquinaEstadosPedido.puedeCancelar(pedido.estado, pedido.totalEntregasFisicas)
    val puedeCerrarConAjuste = MaquinaEstadosPedido.puedeCerrarConAjuste(pedido.estado, pedido.totalEntregasFisicas)
    val esPendiente = MaquinaEstadosPedido.perteneceAEnCamino(pedido.estado)

    val totales = remember(pedido) {
        com.app.administradorfarmadon.compras.logica.calcularTotalesDetalleOrden(pedido)
    }
    // Contrato del componente: una vista de solo lectura jamás muta. El anexo
    // tardío respeta la misma regla que recibir, cancelar, ajustar y descartar.
    val anexarPermitido = (mostrarAnexarFactura || totales.esSinComprobanteActual) && !soloLectura
    // La recepción quedó sin papel porque su factura fue anulada (no porque haya
    // entrado S/C). Cambia el mensaje y el botón: se pide el comprobante correcto.
    val hayComprobanteAnulado = remember(pedido.recepciones) {
        pedido.recepcionesFisicas.any { it.comprobanteAnulado }
    }
    val visual = remember(pedido, totales) {
        com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualDetalle(pedido, totales)
    }
    val colorBadgeEstado = when (pedido.estado) {
        "RECIBIDO" -> if (visual.tieneDeuda) EstiloApple.ambar else EstiloApple.verde
        "COMPLETADA_AJUSTE" -> if (visual.tieneDeuda) EstiloApple.ambar else EstiloApple.verde
        "CANCELADO" -> EstiloApple.rojo
        "ENTREGA_PARCIAL" -> EstiloApple.ambar
        "ENVIADO" -> EstiloApple.acento
        else -> EstiloApple.rojo
    }

    val miIdentificador = remember { com.app.administradorfarmadon.compras.modelo.identificadorPresenciaActual() }
    val ahoraMs = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
    val hayPresenciaAjena = pedido.presenciaAjenaActiva(miIdentificador, ahoraMs)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cabecera de iOS: volver, orden, proveedor y estado; cada dato en su línea.
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .toqueApple(enabled = !procesandoDescartar, onClick = onVolver),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = if (procesandoDescartar) {
                            FDColors.TextTertiary
                        } else {
                            FDColors.TextPrimary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }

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
                                fontSize = 21.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.4).sp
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

                    val identidadProveedor = buildString {
                        append(pedido.proveedorNombre.ifBlank { "Proveedor sin nombre" })
                        if (pedido.proveedorRuc.isNotBlank()) {
                            append(" · RUC ${pedido.proveedorRuc}")
                        }
                    }
                    Text(
                        text = identidadProveedor,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val fechaPrincipal = com.app.administradorfarmadon.compras.logica.fechaVisiblePedido(pedido)
                    val esEstadoDesconocido = visual.textoExplicativo.startsWith("ESTADO NO RECONOCIDO")
                    Text(
                        text = "$fechaPrincipal · ${visual.textoExplicativo}",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = if (esEstadoDesconocido) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = if (esEstadoDesconocido) EstiloApple.rojo else FDColors.TextTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Menú ⋮: las acciones secundarias (cancelar, cerrar con ajuste) viven
                // aquí para que el cuerpo muestre solo "Recibir mercadería".
                // En solo lectura (historial) no hay menú: la historia no se toca.
                if (!soloLectura && (puedeCancelar || puedeCerrarConAjuste)) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .toqueApple(enabled = true) { mostrarMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Más opciones",
                                tint = FDColors.TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = mostrarMenu,
                            onDismissRequest = { mostrarMenu = false },
                            containerColor = EstiloApple.fondoTarjeta
                        ) {
                            val hayPresenciaActiva = pedido.presenciaActiva(ahoraMs)
                            if (puedeCancelar) {
                                DropdownMenuItem(
                                    enabled = !hayPresenciaActiva,
                                    text = {
                                        Text(
                                            text = if (hayPresenciaActiva) {
                                                "Cancelar orden (en recepción activa)"
                                            } else {
                                                "Cancelar orden"
                                            },
                                            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                                            color = if (hayPresenciaActiva) {
                                                FDColors.TextTertiary
                                            } else {
                                                EstiloApple.rojo
                                            }
                                        )
                                    },
                                    onClick = {
                                        mostrarMenu = false
                                        confirmarCancelacion = true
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
                                            color = if (hayPresenciaActiva) {
                                                FDColors.TextTertiary
                                            } else {
                                                FDColors.TextPrimary
                                            }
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
            }
            SeparadorFino()
        }

        if (visual.textoExplicativo.startsWith("ESTADO NO RECONOCIDO")) {
            NotaEnLineaApple(
                icono = Icons.Default.Warning,
                texto = "Estado no reconocido: esta orden tiene un estado inválido o dañado. Solo se encuentra en modo consulta.",
                color = EstiloApple.rojo
            )
        }

        if (pedido.notas.isNotBlank()) {
            Text(
                text = "Motivo: ${pedido.notas}",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary,
                modifier = Modifier.fillMaxWidth()
            )
        }

        SegmentoAppleControl(
            segmentos = listOf(
                SegmentoApple("productos", "Productos", pedido.items.size),
                SegmentoApple("movimientos", "Movimientos", pedido.recepciones.size),
                SegmentoApple("bitacora", "Bitácora", pedido.bitacora.size)
            ),
            seleccionado = when (tabDetalle) {
                1 -> "movimientos"
                2 -> "bitacora"
                else -> "productos"
            },
            onSeleccion = { clave ->
                tabDetalle = when (clave) {
                    "movimientos" -> 1
                    "bitacora" -> 2
                    else -> 0
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // Todo el contenido del detalle comparte un solo scroll: productos o
        // movimientos, resumen de dinero y avisos. En una tablet chica el
        // listado ya no queda aplastado por el pie de totales.
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollDetalle),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Productos del pedido en una tarjeta blanca de iOS, con separadores finos.
            if (tabDetalle == 0) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                        border = BorderStroke(0.5.dp, FDColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            pedido.items.forEachIndexed { index, item ->
                                FilaItemConsultaPedido(
                                    item = item,
                                    simboloMoneda = simboloMoneda,
                                    cancelado = pedido.estado == "CANCELADO"
                                )
                                if (index < pedido.items.lastIndex) {
                                    SeparadorFino()
                                }
                            }
                        }
                    }
                    ResumenProductosPedido(pedido = pedido)
                }
            }
            if (tabDetalle == 2) {
                SeccionBitacora(pedido.bitacora)
            }
            if (tabDetalle == 1) {
                SeccionRecepciones(
                    recepciones = pedido.recepciones,
                    devoluciones = pedido.devoluciones,
                    simboloMoneda = simboloMoneda
                )
            }

            // Pie: resumen de dinero canónico (R3, R5.1)
            ResumenDineroPedido(
                totales = totales,
                simboloMoneda = simboloMoneda,
                comprobanteAnulado = hayComprobanteAnulado
            )

            // ── NOTA DE ESTADO ──
            if (com.app.administradorfarmadon.compras.modelo.esEstadoTerminalPedido(pedido.estado) || soloLectura) {
                NotaEnLineaApple(
                    icono = Icons.Default.Info,
                    texto = "Esta orden está cerrada: solo consulta.",
                    color = FDColors.TextTertiary
                )
            }

            // Visibilidad S/C honesta
            if (totales.esSinComprobanteActual) {
                NotaEnLineaApple(
                    icono = Icons.Default.Warning,
                    texto = if (hayComprobanteAnulado) {
                        "El comprobante de esta compra fue anulado: la orden espera la factura correcta del proveedor."
                    } else {
                        "Sin comprobante fiscal: el documento queda pendiente porque se anexa después."
                    },
                    color = EstiloApple.ambar
                )
            }

            // Papel tardío: solo en vistas con permiso de escritura (anexarPermitido).
            // Nace la deuda; el stock ni se toca.
            if (anexarPermitido) {
                BotonPastilla(
                    texto = if (hayComprobanteAnulado) "Registrar comprobante correcto" else "Anexar factura",
                    onClick = { mostrarDialogoAnexar = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (!soloLectura && esPendiente) {
            // Pedido en camino: el cuerpo muestra SOLO recibir mercadería.
            // Cancelar y cerrar con ajuste viven en el menú ⋮ de la cabecera.
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hayPresenciaAjena) {
                    NotaEnLineaApple(
                        icono = Icons.Default.Warning,
                        texto = com.app.administradorfarmadon.compras.modelo.describirAvisoPresenciaHumana(
                            pedido.recepcionEditandoPor,
                            miIdentificador
                        ),
                        color = EstiloApple.ambar
                    )
                }
                if (puedeRecibir) {
                    BotonPastilla(
                        texto = if (hayPresenciaAjena) {
                            "Recepción en curso"
                        } else {
                            "Recibir mercadería"
                        },
                        onClick = onRecibirMercaderia,
                        principal = true,
                        habilitado = !hayPresenciaAjena,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    )
                }
                val faltantes = pedido.items.filter { it.cantidadPendiente > 0 }
                val tieneRecibido = pedido.items.any { it.cantidadRecibida > 0 }
                if (faltantes.isNotEmpty() && tieneRecibido) {
                    BotonPastilla(
                        texto = if (procesandoDescartar) {
                            "Procesando…"
                        } else {
                            "Descartar todo el resto"
                        },
                        onClick = {
                            if (!procesandoDescartar) mostrarDialogoDescartar = true
                        },
                        habilitado = !procesandoDescartar,
                        colorTexto = EstiloApple.ambar,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    DialogosPedidoEnviado(
        proveedorNombre = pedido.proveedorNombre,
        unidadesPendientes = pedido.items.sumOf { it.cantidadPendiente },
        confirmarAjuste = confirmarAjuste,
        confirmarCancelacion = confirmarCancelacion,
        onCancelarAjuste = { confirmarAjuste = false },
        onCancelarCancelacion = { confirmarCancelacion = false },
        onConfirmarAjusteAction = { onExito, onError ->
            onCerrarConAjuste { ok, msg ->
                if (ok) onExito() else onError(msg)
            }
        },
        onConfirmarCancelacionAction = { onExito, onError ->
            onCancelar { ok, msg ->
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
 * detallando cantidad solicitada, recibida, faltante y costo unitario.
 *
 * @param item Producto y cantidades del pedido.
 * @param simboloMoneda Símbolo de la divisa actual (ej. S/, $).
 * @param cancelado Verdadero si la orden se canceló: el monto de la línea no se gastó.
 */
@Composable
private fun FilaItemConsultaPedido(
    item: ItemPedidoCompra,
    simboloMoneda: String,
    cancelado: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = item.productoNombre,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = FDColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            // Precio de lo que REALMENTE costó si ya llegó; si no, el del pedido.
            // Si no hay precio, se dice "sin precio registrado" (nada de S/ 0.00).
            val costoReal = item.costoRealUnitarioRecibido
            val precioTexto = when {
                costoReal != null -> "$simboloMoneda ${String.format(Locale.US, "%.2f", costoReal)} c/u (lo que costó)"
                item.precioCompra > 0.0 -> "$simboloMoneda ${String.format(Locale.US, "%.2f", item.precioCompra)} c/u (del pedido)"
                else -> "sin precio registrado"
            }
            Text(
                text = "${item.cantidad} ${item.presentacion.ifBlank { "Und" }} · $precioTexto",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary
            )
            if (item.cantidadRecibida > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Recibido ${item.cantidadRecibida} · Falta ${item.cantidadPendiente}",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = if (item.cantidadPendiente > 0) EstiloApple.ambar else EstiloApple.verde
                )
            }
        }
        Text(
            text = if (cancelado) {
                "No comprado"
            } else {
                "$simboloMoneda ${String.format(Locale.US, "%.2f", item.subtotal)}"
            },
            style = EstiloApple.cuerpo.copy(
                fontSize = if (cancelado) 12.sp else 14.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (cancelado) FDColors.TextTertiary else FDColors.TextPrimary,
            textAlign = TextAlign.End
        )
    }
}

/**
 * Bloque canónico de dinero del detalle (R3, R5.1): papel del comprobante,
 * recibido físico, pagado/abonado y deuda pendiente. Las cuatro cifras salen
 * de [com.app.administradorfarmadon.compras.logica.calcularTotalesDetalleOrden],
 * la misma fuente que usa la tarjeta del historial.
 */
@Composable
private fun ResumenDineroPedido(
    totales: com.app.administradorfarmadon.compras.logica.TotalesDetalleOrden,
    simboloMoneda: String,
    comprobanteAnulado: Boolean = false
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Resumen de dinero",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (totales.esSinComprobanteActual) {
                    InsigniaCapsula(
                        texto = if (comprobanteAnulado) "Comprobante anulado" else "Sin comprobante",
                        color = EstiloApple.ambar
                    )
                }
            }

            SeparadorFino()

            FilaTotalDetalle(
                etiqueta = "Monto papel del comprobante",
                valor = formatoMonto(simboloMoneda, totales.papelComprobante)
            )

            FilaTotalDetalle(
                etiqueta = "Recibido físico",
                valor = formatoMonto(simboloMoneda, totales.recibidoFisico)
            )

            FilaTotalDetalle(
                etiqueta = "Pagado / abonado",
                valor = formatoMonto(simboloMoneda, totales.pagadoAbonado)
            )
            Text(
                text = "Lo asentado en caja o en cuentas por pagar.",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextTertiary
            )

            SeparadorFino()

            FilaTotalDetalle(
                etiqueta = "Deuda pendiente",
                valor = formatoMonto(simboloMoneda, totales.deudaPendiente),
                color = if (totales.tieneDeuda) EstiloApple.ambar else EstiloApple.verde,
                destacado = true
            )

            Text(
                text = "Cifras calculadas con las recepciones y pagos registrados en esta orden.",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextTertiary
            )
        }
    }
}

/** Una fila de total: etiqueta a la izquierda y monto a la derecha. */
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
                fontWeight = if (destacado) FontWeight.Medium else FontWeight.Normal,
                fontSize = 13.sp
            ),
            color = if (destacado) color else FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = if (destacado) 15.5.sp else 14.sp
            ),
            color = color
        )
    }
}

/** Formato único de dinero del detalle: símbolo del negocio y dos decimales. */
private fun formatoMonto(simbolo: String, monto: Double): String =
    "$simbolo ${String.format(Locale.US, "%,.2f", monto)}"

/**
 * Resumen de consistencia de la pestaña PRODUCTOS: cuántas líneas y unidades
 * tiene la orden y cuántas llegaron. No repite dinero para no competir con el
 * bloque canónico de totales; aquí solo se confirma el conteo.
 */
@Composable
private fun ResumenProductosPedido(pedido: PedidoCompra) {
    val unidades = pedido.items.sumOf { it.cantidad }
    val recibidas = pedido.totalUnidadesRecibidas

    if (pedido.items.isEmpty()) {
        Text(
            text = "Esta orden no tiene productos registrados.",
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            color = EstiloApple.ambar
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${pedido.items.size} productos · $unidades und.",
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary
        )
        if (recibidas > 0) {
            Text(
                text = "Recibidas $recibidas und.",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (pedido.estado == "CANCELADO") {
                    FDColors.TextTertiary
                } else {
                    EstiloApple.verde
                }
            )
        }
    }

    if (pedido.estado == "CANCELADO") {
        Text(
            text = "Orden cancelada: estos productos no se compraron ni entraron al inventario.",
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = FDColors.TextTertiary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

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
                                    if (rec.notas.isNotBlank()) {
                                        Text(
                                            text = rec.notas,
                                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                            color = EstiloApple.ambar
                                        )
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
                                        Text(
                                            text = "Producto: ${item.productoNombre}$loteStr (${item.cantidadTotal} und.)",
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
