package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.modelo.EntradaBitacoraPedido
import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.RecepcionEntrega
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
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
    s: MedidaAdaptativa,
    onVolver: () -> Unit,
    onRecibirMercaderia: () -> Unit = {},
    onCerrarConAjuste: (onResultado: ((Boolean, String) -> Unit)?) -> Unit = {},
    onCancelar: (onResultado: ((Boolean, String) -> Unit)?) -> Unit = {},
    onDescartarProducto: (productoId: String, onResultado: ((Boolean, String) -> Unit)?) -> Unit = { _, _ -> },
    // Solo lectura (historial): muestra todo, no ofrece ninguna acción.
    soloLectura: Boolean = false,
    // Anexar papel tardío: solo cuando hay mercadería sin comprobante (orden con S/C).
    mostrarAnexarFactura: Boolean = false,
    anexandoFactura: Boolean = false,
    errorAnexarFactura: String? = null,
    onAnexarFactura: (String, Double, String, String, String) -> Unit = { _, _, _, _, _ -> }
) {
    var confirmarAjuste by remember { mutableStateOf(false) }
    var confirmarCancelacion by remember { mutableStateOf(false) }
    var mostrarMenu by remember { mutableStateOf(false) }
    var productoParaDescartar by remember { mutableStateOf<ItemPedidoCompra?>(null) }
    var mostrarDialogoAnexar by remember { mutableStateOf(false) }
    // Pestañas del detalle: cada historia en su carril, cero scroll infinito.
    var tabDetalle by remember(pedido.id) { mutableIntStateOf(0) } // 0 productos · 1 entregas · 2 bitácora

    val puedeRecibir = MaquinaEstadosPedido.puedeRecibir(pedido.estado)
    val puedeCancelar = MaquinaEstadosPedido.puedeCancelar(pedido.estado, pedido.totalEntregasFisicas)
    val puedeCerrarConAjuste = MaquinaEstadosPedido.puedeCerrarConAjuste(pedido.estado, pedido.totalEntregasFisicas)
    val esPendiente = MaquinaEstadosPedido.perteneceAEnCamino(pedido.estado)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(s.gapMedium)
    ) {
        // Cabecera profesional integrada
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.gapTiny)
        ) {
            IconButton(
                onClick = onVolver,
                modifier = Modifier.size(s.iconMedium)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    null,
                    tint = FDColors.TextPrimary,
                    modifier = Modifier.size(s.iconSmall)
                )
            }

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = pedido.proveedorNombre.uppercase(),
                    style = FDType.Label.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 12.5.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val textoEstado = estadoLegiblePedido(pedido.estado)
                val esEstadoDesconocido = textoEstado.startsWith("ESTADO NO RECONOCIDO")
                Text(
                    text = "ORDEN: ${pedido.numeroOrden.ifBlank { "SIN NRO" }} · $textoEstado",
                    style = FDType.Numeric.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (esEstadoDesconocido) FDColors.Error else FDColors.TextTertiary
                )
            }

            // Menú ⋮ : las acciones secundarias (cancelar, cerrar con ajuste) viven aquí
            // para que el cuerpo muestre solo RECIBIR MERCADERÍA. Sin opciones, sin icono.
            // En solo lectura (historial) no hay menú: la historia no se toca.
            if (!soloLectura && (puedeCancelar || puedeCerrarConAjuste)) {
                Box {
                    IconButton(
                        onClick = { mostrarMenu = true },
                        modifier = Modifier.size(s.iconMedium)
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Más opciones",
                            tint = FDColors.TextPrimary,
                            modifier = Modifier.size(s.iconSmall)
                        )
                    }
                    DropdownMenu(
                        expanded = mostrarMenu,
                        onDismissRequest = { mostrarMenu = false },
                        containerColor = FDColors.SurfaceElevated
                    ) {
                        if (puedeCancelar) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Cancelar orden",
                                        style = FDType.Body.copy(fontSize = 12.5.sp),
                                        color = FDColors.Error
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
                                text = {
                                    Text(
                                        "Cerrar con ajuste",
                                        style = FDType.Body.copy(fontSize = 12.5.sp),
                                        color = FDColors.TextPrimary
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

        if (estadoLegiblePedido(pedido.estado).startsWith("ESTADO NO RECONOCIDO")) {
            Surface(
                color = FDColors.Error.copy(alpha = 0.1f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "ESTADO NO RECONOCIDO — REVISAR: Esta orden tiene un estado inválido o dañado. Solo se encuentra en modo consulta.",
                    style = FDType.Caption.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                    color = FDColors.Error,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))

        if (pedido.notas.isNotBlank()) {
            Text(
                text = "Motivo: ${pedido.notas}",
                style = FDType.BodySmall.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Pestañas del detalle (iOS Segmented Control Rail)
        Surface(
            color = FDColors.InputBackground,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(0.8.dp, FDColors.InputBorder),
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple(0, "PRODUCTOS", pedido.items.size),
                    Triple(1, "MOVIMIENTOS", pedido.recepciones.size),
                    Triple(2, "BITÁCORA", pedido.bitacora.size)
                ).forEach { (idx, label, count) ->
                    val seleccionado = tabDetalle == idx
                    Surface(
                        onClick = { tabDetalle = idx },
                        shape = RoundedCornerShape(8.dp),
                        color = if (seleccionado) FDColors.SurfaceElevated else Color.Transparent,
                        border = if (seleccionado) BorderStroke(0.8.dp, FDColors.Border) else null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = label,
                                style = FDType.Label.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium,
                                    letterSpacing = 0.4.sp
                                ),
                                color = if (seleccionado) FDColors.TextPrimary else FDColors.TextSecondary
                            )
                            Spacer(Modifier.width(4.dp))
                            Surface(
                                color = if (seleccionado) FDColors.Primary.copy(alpha = 0.12f) else FDColors.SurfaceElevated.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "$count",
                                    style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                    color = if (seleccionado) FDColors.Primary else FDColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 0.5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Items del pedido (Inset Grouped Card iPadOS Style)
        Box(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (tabDetalle == 0) {
                Surface(
                    color = FDColors.Surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.8.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        pedido.items.forEachIndexed { index, item ->
                            val textoAccion = if (!soloLectura && esPendiente && item.saldoPendiente > 0) {
                                if (pedido.recepciones.isEmpty()) "Quitar de la orden"
                                else "No llegará el faltante (${item.saldoPendiente})"
                            } else null
                            FilaItemConsultaPedido(
                                item = item,
                                simboloMoneda = simboloMoneda,
                                s = s,
                                textoAccion = textoAccion,
                                onNoLlegara = { productoParaDescartar = item }
                            )
                            if (index < pedido.items.lastIndex) {
                                HorizontalDivider(
                                    color = FDColors.Border.copy(alpha = 0.4f),
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (tabDetalle == 2) {
                SeccionBitacora(pedido.bitacora, s = s)
            }
            if (tabDetalle == 1) {
                SeccionRecepciones(
                    recepciones = pedido.recepciones,
                    simboloMoneda = simboloMoneda,
                    s = s
                )
            }
        }

        // Pie: el dinero que de verdad corresponde según lo que pasó con la orden.
        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
            val dineroPie = com.app.administradorfarmadon.compras.modelo.dineroRealDelPedido(pedido)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.ShoppingCart,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        dineroPie.etiqueta,
                        style = FDType.Label.copy(fontWeight = FontWeight.Black, fontSize = 13.sp),
                        color = FDColors.TextPrimary
                    )
                }
                if (dineroPie.costado <= 0.0 && pedido.estado == "CANCELADO") {
                    Text(
                        text = "No se pagó nada",
                        style = FDType.Numeric.copy(fontWeight = FontWeight.Black, fontSize = 18.sp),
                        color = FDColors.TextTertiary
                    )
                } else {
                    Text(
                        text = "$simboloMoneda ${String.format(Locale.US, "%.2f", dineroPie.costado)}",
                        style = FDType.Numeric.copy(fontWeight = FontWeight.Black, fontSize = 18.sp),
                        color = FDColors.TextPrimary
                    )
                }
            }
            // Una línea que diga qué significa ese número, sin jerga.
            Text(
                text = when (pedido.estado) {
                    "CANCELADO" -> "Se canceló antes de que llegara mercadería. No se pagó al proveedor."
                    "COMPLETADA_AJUSTE" -> "Solo llegó una parte. El resto no vino y se dio por cerrado."
                    "RECIBIDO" -> "Llegó todo lo pedido."
                    "ENTREGA_PARCIAL" -> "Ya llegó una parte; el resto sigue en camino."
                    else -> ""
                },
                style = FDType.BodySmall.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary,
                modifier = Modifier.fillMaxWidth()
            )
            if (pedido.montoFacturadoReal > 0 && pedido.estado != "CANCELADO") {
                val difiere = kotlin.math.abs(pedido.montoFacturadoReal - dineroPie.costado) > 0.01
                Text(
                    text = if (difiere) {
                        "Facturado por el proveedor: $simboloMoneda ${String.format(Locale.US, "%.2f", pedido.montoFacturadoReal)} (no cuadra con lo de arriba)"
                    } else {
                        "Facturado por el proveedor: $simboloMoneda ${String.format(Locale.US, "%.2f", pedido.montoFacturadoReal)}"
                    },
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                    color = if (difiere) FDColors.Warning else FDColors.Primary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End
                )
            } else if (pedido.recepcionesFisicas.isNotEmpty() && pedido.estado != "CANCELADO") {
                Text(
                    text = "Sin comprobante: la mercadería entró S/C",
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                    color = FDColors.Warning,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End
                )
            }
            // Papel tardío: hay mercadería sin comprobante. Nace la deuda, el stock ni se toca.
            if (mostrarAnexarFactura) {
                OutlinedButton(
                    onClick = { mostrarDialogoAnexar = true },
                    shape = RoundedCornerShape(s.radiusButton),
                    border = BorderStroke(s.borderWidth, FDColors.Primary.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FDColors.Primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(s.btnSmallH * 0.85f)
                ) {
                    Text(
                        "ANEXAR FACTURA",
                        style = FDType.Label.copy(
                            fontSize = s.textLabel.value.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
            if (!soloLectura && esPendiente) {
                // Pedido en camino: el cuerpo muestra SOLO recibir mercadería.
                // Cancelar y cerrar con ajuste viven en el menú ⋮ de la cabecera.
                if (puedeRecibir) {
                    Button(
                        onClick = onRecibirMercaderia,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FDColors.Primary,
                            contentColor = FDColors.PrimaryText
                        ),
                        shape = RoundedCornerShape(s.radiusButton),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(s.btnMediumH)
                    ) {
                        Icon(
                            Icons.Default.Inventory,
                            null,
                            modifier = Modifier.size(s.iconSmall)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "RECIBIR MERCADERÍA",
                            style = FDType.Label.copy(
                                fontSize = s.textLabel.value.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.4.sp
                            )
                        )
                    }
                }
            }
    }

    DialogosPedidoEnviado(
        proveedorNombre = pedido.proveedorNombre,
        unidadesPendientes = pedido.items.sumOf { it.saldoPendiente },
        confirmarAjuste = confirmarAjuste,
        confirmarCancelacion = confirmarCancelacion,
        productoParaDescartar = productoParaDescartar,
        s = s,
        onCancelarAjuste = { confirmarAjuste = false },
        onCancelarCancelacion = { confirmarCancelacion = false },
        onCancelarDescartar = { productoParaDescartar = null },
        onConfirmarAjusteAction = { onExito, onError ->
            onCerrarConAjuste { ok, msg ->
                if (ok) onExito() else onError(msg)
            }
        },
        onConfirmarCancelacionAction = { onExito, onError ->
            onCancelar { ok, msg ->
                if (ok) onExito() else onError(msg)
            }
        },
        onConfirmarDescartarAction = { idProd, onExito, onError ->
            onDescartarProducto(idProd) { ok, msg ->
                if (ok) onExito() else onError(msg)
            }
        }
    )

    // Anexar papel tardío: número + total del papel + condición. Nace la deuda;
    // el stock ni se toca (ya entró). La fecha de emisión es hoy salvo que se indique.
    if (mostrarDialogoAnexar) {
        var numero by remember { mutableStateOf("") }
        var montoTxt by remember { mutableStateOf("") }
        var condicion by remember { mutableStateOf("Crédito") }
        var vencimiento by remember { mutableStateOf("") }
        var emision by remember { mutableStateOf("") }
        // F1: el formulario NO se cierra hasta saber el resultado. Si falla la red,
        // lo escrito se conserva y el error se ve aquí mismo.
        var esperandoResultado by remember { mutableStateOf(false) }
        LaunchedEffect(anexandoFactura, errorAnexarFactura) {
            if (esperandoResultado && !anexandoFactura) {
                esperandoResultado = false
                if (errorAnexarFactura == null) mostrarDialogoAnexar = false
            }
        }
        val montoNum = montoTxt.replace(',', '.').toDoubleOrNull() ?: 0.0
        val numeroLimpio = numero.trim().uppercase()
        val numeroValido = numeroLimpio.isNotBlank() &&
            numeroLimpio != "S/C" && !numeroLimpio.startsWith("S/C")
        // F1: fecha real, no solo regex (32/13/2020 no entra).
        val fechaValida: (String) -> Boolean = { texto ->
            if (texto.isBlank()) true
            else com.app.administradorfarmadon.compras.logica.fechaEsValida(texto.trim())
        }
        val puedeConfirmar = numeroValido && montoNum > 0.0 &&
            fechaValida(vencimiento.trim()) && fechaValida(emision.trim()) && !anexandoFactura
        // F1: el descuadre papel vs filas se dice antes de guardar, como en la recepción.
        // SOLO las filas sin comprobante (S/C): las que ya tienen factura ya tienen su
        // papel y no deben compararse contra este.
        val sumaFilasSinPapel = pedido.recepcionesFisicas
            .filter { it.numeroFactura.isBlank() || RecepcionMercaderiaEstado.esSinComprobante(it.numeroFactura) }
            .flatMap { it.items }
            .sumOf { it.costoTotalReal }
        val hayDescuadreAnexo = sumaFilasSinPapel > 0.0 && montoNum > 0.0 &&
            kotlin.math.abs(montoNum - sumaFilasSinPapel) > 0.01
        AlertDialog(
            // Mientras se espera el resultado del servidor no se cierra: si se cierra
            // y luego falla, el error quedaría huérfano sin nadie que lo vea.
            onDismissRequest = { if (!anexandoFactura && !esperandoResultado) mostrarDialogoAnexar = false },
            containerColor = FDColors.SurfaceElevated,
            title = {
                Text(
                    "Anexar factura",
                    style = FDType.Heading3.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (condicion == "Contado") {
                            "El papel llegó después. Contado = ya está pagada; no queda deuda. El stock no se mueve."
                        } else {
                            "El papel llegó después de la mercadería. Crédito = nace la deuda en Cuentas; el stock no se mueve."
                        },
                        style = FDType.Body.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary
                    )
                    if (hayDescuadreAnexo) {
                        Text(
                            "Lo que llegó sin papel suma $simboloMoneda ${String.format(Locale.US, "%.2f", sumaFilasSinPapel)} y el papel dice $simboloMoneda ${String.format(Locale.US, "%.2f", montoNum)}. La deuda será la del papel.",
                            style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Warning
                        )
                    }
                    errorAnexarFactura?.let { err ->
                        Text(
                            err,
                            style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Error
                        )
                    }
                    OutlinedTextField(
                        value = numero,
                        onValueChange = { numero = it.uppercase() },
                        label = { Text("N° FACTURA", fontSize = 10.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = montoTxt,
                        onValueChange = { montoTxt = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                        label = { Text("TOTAL DEL PAPEL", fontSize = 10.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Contado", "Crédito").forEach { cond ->
                            val sel = condicion == cond
                            Surface(
                                color = if (sel) FDColors.Primary.copy(alpha = 0.12f) else FDColors.Surface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (sel) FDColors.Primary else FDColors.Border),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { condicion = cond }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        cond.uppercase(),
                                        style = FDType.Label.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = if (sel) FontWeight.Black else FontWeight.Medium
                                        ),
                                        color = if (sel) FDColors.Primary else FDColors.TextTertiary
                                    )
                                }
                            }
                        }
                    }
                    if (condicion == "Crédito") {
                        OutlinedTextField(
                            value = vencimiento,
                            onValueChange = { vencimiento = it },
                            label = { Text("VENCE (dd/mm/aaaa, opcional)", fontSize = 10.sp) },
                            singleLine = true,
                            isError = !fechaValida(vencimiento.trim()),
                            supportingText = if (!fechaValida(vencimiento.trim())) ({
                                Text("Usa formato dd/mm/aaaa", fontSize = 9.sp)
                            }) else null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = emision,
                        onValueChange = { emision = it },
                        label = { Text("EMITIDO (dd/mm/aaaa, hoy si vacío)", fontSize = 10.sp) },
                        singleLine = true,
                        isError = !fechaValida(emision.trim()),
                        supportingText = if (!fechaValida(emision.trim())) ({
                            Text("Usa formato dd/mm/aaaa", fontSize = 9.sp)
                        }) else null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        // F1: no se cierra hasta que el servidor responda.
                        esperandoResultado = true
                        onAnexarFactura(numeroLimpio, montoNum, condicion, vencimiento.trim(), emision.trim())
                    },
                    enabled = puedeConfirmar,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FDColors.Primary,
                        contentColor = FDColors.PrimaryText
                    ),
                    shape = RoundedCornerShape(s.radiusInput * 0.75f)
                ) {
                    if (anexandoFactura) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(s.iconSmall),
                            color = FDColors.PrimaryText,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "ANEXAR",
                            style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black)
                        )
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { mostrarDialogoAnexar = false },
                    enabled = !anexandoFactura,
                    shape = RoundedCornerShape(s.radiusInput * 0.75f)
                ) {
                    Text(
                        "CANCELAR",
                        style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
        )
    }
}

private fun estadoLegiblePedido(estado: String): String = when (estado) {
    "ENTREGA_PARCIAL" -> "AÚN EN CAMINO · falta el resto"
    "RECIBIDO" -> "TODO LLEGÓ"
    "COMPLETADA_AJUSTE" -> "CERRADO · NO LLEGÓ EL RESTO"
    "CANCELADO" -> "CANCELADO · NO LLEGÓ NADA"
    "ENVIADO" -> "EN CAMINO"
    else -> "ESTADO NO RECONOCIDO — REVISAR"
}

/** Pestaña subrayada con contador sutil: la seleccionada lleva la línea inferior. */
@Composable
private fun PestanaDetalle(
    texto: String,
    conteo: Int,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp)
    ) {
        Text(
            text = "$texto [ $conteo ]",
            style = FDType.Label.copy(
                fontSize = 10.5.sp,
                fontWeight = if (seleccionado) FontWeight.Black else FontWeight.Medium,
                letterSpacing = 0.5.sp
            ),
            color = if (seleccionado) FDColors.Primary else FDColors.TextTertiary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(2.dp)
                .background(
                    if (seleccionado) FDColors.Primary else Color.Transparent,
                    RoundedCornerShape(1.dp)
                )
        )
    }
}

@Composable
private fun FilaItemConsultaPedido(
    item: ItemPedidoCompra,
    simboloMoneda: String,
    s: MedidaAdaptativa,
    textoAccion: String? = null,
    onNoLlegara: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = item.productoNombre,
                style = FDType.Body.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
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
                style = FDType.Caption.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${item.cantidad} ${item.presentacion.ifBlank { "Und" }} x $simboloMoneda ${String.format(Locale.US, "%.2f", item.precioCompra)}",
                style = FDType.BodySmall.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary
            )
            if (item.cantidadRecibida > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Recibido ${item.cantidadRecibida} · Falta ${item.saldoPendiente}",
                    style = FDType.Label.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (item.saldoPendiente > 0) FDColors.Warning else FDColors.Success
                )
            }
            textoAccion?.let { accion ->
                Spacer(Modifier.height(3.dp))
                Text(
                    text = accion,
                    style = FDType.Label.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline
                    ),
                    color = FDColors.Error,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onNoLlegara() }
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                )
            }
        }
        Text(
            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", item.subtotal)}",
            style = FDType.Numeric.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Black
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun SeccionBitacora(
    bitacora: List<EntradaBitacoraPedido>,
    s: MedidaAdaptativa
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(s.gapMedium))
        Text(
            text = "BITÁCORA INTERNA",
            style = FDType.Label.copy(
                fontWeight = FontWeight.Black,
                fontSize = s.textLabel.value.sp,
                letterSpacing = 1.sp
            ),
            color = FDColors.TextTertiary
        )
        Spacer(modifier = Modifier.height(s.gapSmall * 0.5f))
        if (bitacora.isEmpty()) {
            Text(
                text = "Sin registros de bitácora.",
                style = FDType.BodySmall.copy(fontSize = 11.sp),
                color = FDColors.TextTertiary
            )
        } else {
            // Línea de tiempo: punto de color por evento unidos por un hilo vertical.
            // Mismo contenido de siempre, ahora se lee como historia.
            val ordenada = bitacora.sortedByDescending { it.fechaMs }
            ordenada.forEachIndexed { index, entrada ->
                val tituloTipo = when (entrada.tipo) {
                    "CREACION" -> "CREACIÓN"
                    "CANCELACION" -> "CANCELACIÓN"
                    else -> "EDICIÓN"
                }
                val colorTipo = when (entrada.tipo) {
                    "CREACION" -> FDColors.Primary
                    "CANCELACION" -> FDColors.Error
                    else -> FDColors.Warning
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
                            style = FDType.Label.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp
                            ),
                            color = colorTipo
                        )
                        Text(
                            text = entrada.detalle.ifBlank { "Sin detalle" } +
                                (if (entrada.usuario.isNotBlank()) " — Por ${entrada.usuario}" else ""),
                            style = FDType.BodySmall.copy(fontSize = 10.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeccionRecepciones(
    recepciones: List<RecepcionEntrega>,
    simboloMoneda: String,
    s: MedidaAdaptativa
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(s.gapMedium))
        Text(
            text = "ENTREGAS Y DEVOLUCIONES",
            style = FDType.Label.copy(
                fontWeight = FontWeight.Black,
                fontSize = s.textLabel.value.sp,
                letterSpacing = 1.sp
            ),
            color = FDColors.TextTertiary
        )
        Spacer(modifier = Modifier.height(s.gapSmall * 0.5f))
        if (recepciones.isEmpty()) {
            Text(
                text = "Sin entregas ni devoluciones.",
                style = FDType.BodySmall.copy(fontSize = 11.sp),
                color = FDColors.TextTertiary
            )
        } else {
            recepciones.sortedByDescending { it.fechaMs }.forEach { rec ->
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Lenguaje de mostrador, no de expediente.
                        val titulo = when {
                            !rec.esAnulacion -> "LLEGADA · ${rec.fechaLegible}"
                            rec.conDevolucion -> "DEVOLUCIÓN · ${rec.fechaLegible}"
                            else -> "FACTURA ANULADA · ${rec.fechaLegible}"
                        }
                        Text(
                            text = titulo,
                            style = FDType.Label.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp
                            ),
                            color = if (rec.esAnulacion) FDColors.Error else FDColors.Primary
                        )
                    }
                    if (rec.esAnulacion) {
                        if (rec.motivo.isNotBlank()) {
                            Text(
                                text = rec.motivo,
                                style = FDType.BodySmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary
                            )
                        }
                        if (rec.conDevolucion && rec.unidadesDevueltas > 0) {
                            Text(
                                text = "Salieron ${rec.unidadesDevueltas} und. del estante",
                                style = FDType.BodySmall.copy(fontSize = 10.5.sp),
                                color = FDColors.Error
                            )
                        }
                    } else {
                        Text(
                            text = "Factura: ${rec.numeroFactura.ifBlank { "S/C" }} · $simboloMoneda ${String.format(Locale.US, "%.2f", rec.montoFactura)}",
                            style = FDType.BodySmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                        if (rec.notas.isNotBlank()) {
                            Text(
                                text = rec.notas,
                                style = FDType.BodySmall.copy(fontSize = 10.5.sp),
                                color = FDColors.Warning
                            )
                        }
                    }
                    Text(
                        text = "${if (rec.esAnulacion) "Lo hizo" else "Recibió"}: ${rec.usuarioNombre.ifBlank { "Sistema" }}",
                        style = FDType.BodySmall.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }
    }
}
