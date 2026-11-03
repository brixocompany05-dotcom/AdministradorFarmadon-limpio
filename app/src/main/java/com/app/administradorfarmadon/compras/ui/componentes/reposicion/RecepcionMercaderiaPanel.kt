package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.modelo.LoteExistenteVista
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Pantalla completa de Recepción Física de Mercadería de Compras.
 *
 * Ocupa todo el ancho y alto disponibles (no es un diálogo) para que la tabla de
 * productos respire y las columnas no se aplasten en tablet horizontal.
 *
 * Arquitectura modular y responsabilidades claras:
 * - Cabecera fija con proveedor, número de orden y salida segura.
 * - Columna izquierda (60%): [RecepcionMatrizProductos] (tabla industrial, lotes, vencimiento, costos).
 * - Columna derecha (40%): [RecepcionPanelLiquidacion] (cuadre financiero, comprobante, pagos, saldo a favor).
 * - Alertas modales: [DialogoAgregarProductoAdicionalFactura], selector de vencimiento y alertas de descuadre.
 */
@Composable
fun RecepcionMercaderiaPanel(
    pedido: PedidoCompra,
    facturaExistente: FacturaCompra? = null,
    procesando: Boolean = false,
    indiceLotes: Map<String, List<LoteExistenteVista>> = emptyMap(),
    saldoAFavorDisponible: Double = 0.0,
    metodosPago: List<InstanciaPago> = emptyList(),
    facturasExistentes: List<FacturaCompra> = emptyList(),
    catalogoProductos: List<PharmProduct> = emptyList(),
    categorias: List<CategoriaProducto> = emptyList(),
    errorServidor: String? = null,
    errorIndiceLotes: String? = null,
    mostrarAvisoOrdenCerrada: Boolean = false,
    mostrarAvisoOrdenActualizada: Boolean = false,
    presenciaAjena: String? = null,
    onActualizarOrden: () -> Unit = {},
    nuevoProductoRecienCreado: PharmProduct? = null,
    onConsumirNuevoProducto: () -> Unit = {},
    onRegistrarNuevoProducto: (proveedorId: String, proveedorNombre: String) -> Unit = { _, _ -> },
    simboloMoneda: String = "",
    onDismiss: () -> Unit,
    onAsentarRecepcion: (
        numeroFactura: String,
        condicionPago: String,
        fechaVencimientoPago: String,
        fechaEmisionPapel: String,
        montoFactura: Double,
        montoPagado: Double,
        metodoPago: String,
        pagosRecepcion: List<PagoDetalle>,
        saldoAFavorUsado: Double,
        itemsRecepcion: List<ItemRecepcionEntrega>,
        cerrarConAjuste: Boolean,
        notasActa: String,
        causaDiferencia: String,
        detalleDiferencia: String,
        faltantesDescartados: List<String>
    ) -> Unit
) {
    // El formulario vive mientras dura la recepción (mismo pedido y misma factura):
    // jamás se recrea por cambio de versión (eso borraba todo lo escrito, R10/R22).
    val estado = remember(pedido.id, facturaExistente?.id) {
        val prefijo = SessionManager.sucursalIdEfectiva.takeIf { it.isNotBlank() }?.take(3)?.uppercase() ?: "SC"
        RecepcionMercaderiaEstado(pedido, indiceLotes, facturaExistente, saldoAFavorDisponible, metodosPago, facturasExistentes, catalogoProductos, prefijo)
    }

    // Si la orden cambió en vivo (otro usuario agregó productos o ajustó cantidades),
    // la nueva versión se FUSIONA dentro del formulario abierto conservando intacto
    // cada lote, vencimiento, costo y dato de comprobante ya escrito (R10, R22, SSOT).
    LaunchedEffect(pedido.version) {
        estado.fusionarOrdenActualizada(pedido)
    }

    LaunchedEffect(indiceLotes) {
        if (indiceLotes.isNotEmpty()) {
            estado.actualizarIndiceLotes(indiceLotes)
        }
    }

    LaunchedEffect(nuevoProductoRecienCreado) {
        val prod = nuevoProductoRecienCreado
        if (prod != null) {
            estado.agregarProductoAdicional(prod)
            onConsumirNuevoProducto()
        }
    }

    var indexFilaEnFoco by remember { mutableIntStateOf(-1) }
    var mostrarConfirmacionDescuadre by remember { mutableStateOf(false) }
    var rootY by remember { mutableFloatStateOf(0f) }
    var mostrarPanelAgregarAdicional by remember { mutableStateOf(false) }
    var mostrarAvisoDescartar by remember { mutableStateOf(false) }

    val intentarCerrar = {
        if (!procesando) {
            if (estado.hayDatosSinGuardar) {
                mostrarAvisoDescartar = true
            } else {
                onDismiss()
            }
        }
    }

    BackHandler(enabled = !procesando) {
        if (mostrarPanelAgregarAdicional) {
            mostrarPanelAgregarAdicional = false
        } else {
            intentarCerrar()
        }
    }

    // El teclado abierto se detecta aquí para que ambos paneles oculten sus botones
    // mientras la persona escribe (R18: el campo siempre debe poder leerse).
    val densidadTeclado = LocalDensity.current
    val tecladoAbierto = WindowInsets.ime.getBottom(densidadTeclado) > 0

    Surface(
        // Escudo de toque: la pantalla completa tapa la app de fondo y no deja
        // que un toque en una zona vacía active pestañas o botones de atrás.
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {},
        color = EstiloApple.fondoAgrupado
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .onGloballyPositioned { rootY = it.positionInRoot().y }
        ) {
            CabeceraRecepcionMercaderia(
                pedido = pedido,
                procesando = procesando,
                onCerrar = intentarCerrar
            )
            AvisoFlotanteOrdenActualizada(
                visible = mostrarAvisoOrdenActualizada,
                onActualizar = onActualizarOrden,
                onDescartar = intentarCerrar
            )
            AvisoFlotanteOrdenCerrada(
                visible = mostrarAvisoOrdenCerrada,
                onEntendido = { if (!procesando) onDismiss() }
            )
            AvisoFlotantePresenciaAjena(nombre = presenciaAjena)
            AvisoFlotanteConflictoLote(
                conflicto = estado.primerConflictoLote,
                onCorregir = {
                    val conflicto = estado.primerConflictoLote
                    if (conflicto != null) {
                        val idx = estado.items.indexOfFirst { it.productoNombre == conflicto.productoActualNombre }
                        if (idx >= 0) {
                            indexFilaEnFoco = idx
                        }
                    }
                }
            )


            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val anchoDisponible = maxWidth
                // Cuando el sidebar se expande o contrae, el ancho cambia dinámicamente.
                // El panel de liquidación se mantiene en un ancho óptimo (entre 320dp y 350dp),
                // para que NUNCA se aplaste y la matriz de productos tenga todo el ancho libre.
                val anchoLiquidacion = when {
                    anchoDisponible >= 960.dp -> 350.dp
                    anchoDisponible >= 800.dp -> 330.dp
                    else -> (anchoDisponible * 0.40f).coerceIn(290.dp, 320.dp)
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Panel Izquierdo: Matriz de Cotejo Apple
                    RecepcionMatrizProductos(
                        estado = estado,
                        indiceLotes = indiceLotes,
                        procesando = procesando,
                        presenciaAjena = presenciaAjena,
                        tecladoAbierto = tecladoAbierto,
                        indexFilaEnFoco = indexFilaEnFoco,
                        rootY = rootY,
                        onFilaEnFoco = { idx, _ ->
                            indexFilaEnFoco = idx
                        },
                        onAgregarProductoAdicional = { if (!procesando) mostrarPanelAgregarAdicional = true },
                        onDescartarFaltante = { productoId -> estado.descartarFaltante(productoId) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    if (mostrarPanelAgregarAdicional && presenciaAjena == null) {
                        // Panel Lateral Apple Integrado (Slide-Over Inspector): Cero diálogos móviles
                        PanelAgregarProductoAdicionalFacturaApple(
                            catalogoProductos = catalogoProductos,
                            proveedorId = pedido.proveedorId,
                            proveedorNombre = pedido.proveedorNombre,
                            productosEnOrden = estado.items.map { it.productoId }.toSet(),
                            procesando = procesando,
                            onProductoSeleccionado = { prod ->
                                estado.agregarProductoAdicional(prod)
                            },
                            onRegistrarNuevoProducto = { provId, provNom ->
                                mostrarPanelAgregarAdicional = false
                                onRegistrarNuevoProducto(provId, provNom)
                            },
                            onCerrar = { mostrarPanelAgregarAdicional = false },
                            modifier = Modifier
                                .width(anchoLiquidacion)
                                .fillMaxHeight()
                        )
                    } else {
                        // Panel Derecho: Liquidación Ejecutiva Apple
                        RecepcionPanelLiquidacion(
                            estado = estado,
                            simboloMoneda = simboloMoneda,
                            procesando = procesando,
                            errorServidor = errorServidor,
                            errorIndiceLotes = errorIndiceLotes,
                            rootY = rootY,
                            onLiquidacionYChange = { },
                            presenciaAjena = presenciaAjena,
                            tecladoAbierto = tecladoAbierto,
                            onConfirmarDescuadreYAsentar = {
                                if (procesando) return@RecepcionPanelLiquidacion
                                val items = estado.construirItemsAAsentar()
                                if (items != null) {
                                    if (estado.hayDescuadrePapel) {
                                        mostrarConfirmacionDescuadre = true
                                        return@RecepcionPanelLiquidacion
                                    }
                                    estado.onErrorMostrado()
                                    onAsentarRecepcion(
                                        estado.numeroFactura.trim().uppercase(),
                                        estado.condicionPago,
                                        if (estado.condicionPago == "Crédito") estado.fechaPagoCredito() ?: "" else "",
                                        estado.fechaEmisionFinal,
                                        estado.montoPapelManual ?: 0.0,
                                        estado.montoPagadoParaAsentar,
                                        estado.metodoPagoParaAsentar,
                                        estado.pagosParaAsentar,
                                        estado.saldoAFavorParaAsentar,
                                        items,
                                        false,
                                        "",
                                        "",
                                        "",
                                        estado.items.filter { it.faltanteDescartado }.map { it.productoId }
                                    )
                                }
                            },
                            modifier = Modifier
                                .width(anchoLiquidacion)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        // Alerta de confirmación de descuadre papel vs recibido (nunca bloquea la
        // mercadería: exige registrar la causa para poder actuar después).
        if (mostrarConfirmacionDescuadre) {
            DialogoDescuadreApple(
                textoDescuadre = estado.textoDescuadrePapel(simboloMoneda),
                causaSeleccionada = estado.causaDiferenciaPapel,
                onCausa = { estado.onCausaDiferenciaChanged(it) },
                detalle = estado.detalleDiferenciaPapel,
                onDetalle = { estado.onDetalleDiferenciaChanged(it) },
                procesando = procesando,
                onAsentar = {
                    mostrarConfirmacionDescuadre = false
                    val items = estado.construirItemsAAsentar() ?: return@DialogoDescuadreApple
                    estado.onErrorMostrado()
                    onAsentarRecepcion(
                        estado.numeroFactura.trim().uppercase(),
                        estado.condicionPago,
                        if (estado.condicionPago == "Crédito") estado.fechaPagoCredito() ?: "" else "",
                        estado.fechaEmisionFinal,
                        estado.montoPapelManual ?: 0.0,
                        estado.montoPagadoParaAsentar,
                        estado.metodoPagoParaAsentar,
                        estado.pagosParaAsentar,
                        estado.saldoAFavorParaAsentar,
                        items,
                        false,
                        estado.notasActaDescuadre(simboloMoneda),
                        estado.causaDiferenciaPapel,
                        estado.detalleDiferenciaPapel.trim(),
                        estado.items.filter { it.faltanteDescartado }.map { it.productoId }
                    )
                },
                onVolver = { mostrarConfirmacionDescuadre = false }
            )
        }

        // Alerta de descarte de cambios
        if (mostrarAvisoDescartar) {
            AlertaApple(
                titulo = "Hay datos sin guardar",
                mensaje = "Has ingresado datos en esta recepción. Si sales ahora, se perderán las cantidades y lotes digitados.",
                textoPrimario = "Descartar",
                onPrimario = {
                    mostrarAvisoDescartar = false
                    onDismiss()
                },
                icono = Icons.Default.Warning,
                colorIcono = EstiloApple.rojo,
                textoSecundario = "Seguir editando",
                onSecundario = { mostrarAvisoDescartar = false },
                destructiva = true
            )
        }
    }
}

/**
 * Cabecera fija de la pantalla de recepción: salida segura, proveedor y orden.
 *
 * La salida se bloquea mientras la recepción se está asentando para que nadie
 * cierre la pantalla a mitad de una escritura.
 *
 * @param pedido Orden de compra que se está recibiendo.
 * @param procesando Indica si la recepción se está guardando en Firebase.
 * @param onCerrar Acción de volver a compras (pide confirmación si hay datos escritos).
 */
@Composable
private fun CabeceraRecepcionMercaderia(
    pedido: PedidoCompra,
    procesando: Boolean,
    onCerrar: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista)
                    .toqueApple(enabled = !procesando, onClick = onCerrar),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver a compras",
                    tint = FDColors.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pedido.proveedorNombre,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Recepción física · ${pedido.numeroOrden.ifBlank { "orden sin número" }}",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            InsigniaCapsula(
                texto = if (procesando) "Asentando…" else "Recibiendo",
                color = if (procesando) EstiloApple.ambar else EstiloApple.acento
            )
        }
        SeparadorFino()
    }
}

/**
 * Pantalla de espera mientras se resuelven los lotes e historial de la orden.
 *
 * Reemplaza al antiguo diálogo de carga para que la recepción nunca aparezca
 * como una ventana flotante.
 */
@Composable
fun RecepcionMercaderiaCargando() {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {},
        color = EstiloApple.fondoAgrupado
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = EstiloApple.acento,
                    strokeWidth = 2.5.dp
                )
                Text(
                    text = "Preparando la recepción",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Verificando lotes e historial del pedido",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}

/**
 * Diálogo de iOS para registrar por qué el papel no cuadra con lo recibido.
 *
 * No es una alerta de sí/no: necesita una causa obligatoria y una nota libre.
 * Por eso usa una tarjeta de iOS con las causas como filas de selección y un
 * campo de detalle; la acción principal solo se activa cuando hay una causa.
 *
 * @param textoDescuadre Explicación del descuadre ya calculada por el estado.
 * @param causaSeleccionada Causa elegida (vacía mientras no elija).
 * @param onCausa Aviso al elegir una causa.
 * @param detalle Nota libre escrita por la persona.
 * @param onDetalle Aviso con la nota nueva.
 * @param procesando true mientras se asienta la recepción.
 * @param onAsentar Confirma el asiento con la diferencia.
 * @param onVolver Cierra el diálogo para seguir revisando.
 */
@Composable
private fun DialogoDescuadreApple(
    textoDescuadre: String,
    causaSeleccionada: String,
    onCausa: (String) -> Unit,
    detalle: String,
    onDetalle: (String) -> Unit,
    procesando: Boolean,
    onAsentar: () -> Unit,
    onVolver: () -> Unit
) {
    Dialog(
        onDismissRequest = onVolver,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 470.dp)
                    .padding(24.dp),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(EstiloApple.ambar.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = EstiloApple.ambar,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "El papel no cuadra con lo recibido",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary
                        )
                    }
                    Text(
                        text = textoDescuadre +
                            "\n\nSi asientas así, el stock entrará por las filas y la deuda quedará por el monto del papel. Esta diferencia quedará escrita en el acta.",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = "¿Por qué no cuadra?",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextSecondary
                    )
                    listOf(
                        CausaDiferenciaPapel.COSTO_MAL_CAPTURADO to "Costo mal capturado — el stock está bien, el precio está mal",
                        CausaDiferenciaPapel.PROVEEDOR_ENTREGO_DE_MAS to "Proveedor entregó de más — el papel está bien"
                    ).forEach { (valor, titulo) ->
                        val sel = causaSeleccionada == valor
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (sel) {
                                        EstiloApple.acento.copy(alpha = 0.10f)
                                    } else {
                                        EstiloApple.fondoCampo
                                    }
                                )
                                .toqueApple(
                                    enabled = !procesando,
                                    onClick = { onCausa(valor) }
                                )
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (sel) EstiloApple.acento else Color.Transparent
                                    )
                                    .border(
                                        1.5.dp,
                                        if (sel) EstiloApple.acento else FDColors.TextTertiary,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (sel) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Text(
                                text = titulo,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                    if (causaSeleccionada.isBlank()) {
                        Text(
                            text = "Elige una causa para asentar: sin causa no se puede guardar la diferencia.",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.rojo
                        )
                    }
                    CampoEtiquetaApple(
                        valor = detalle,
                        onValorCambio = onDetalle,
                        etiqueta = "Detalle (opcional)",
                        placeholder = "Ej. la factura trae 3 cajas más",
                        habilitado = !procesando
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BotonPastilla(
                            texto = "Volver a revisar",
                            onClick = onVolver,
                            habilitado = !procesando,
                            modifier = Modifier.weight(1f)
                        )
                        BotonPastilla(
                            texto = "Asentar igual",
                            onClick = onAsentar,
                            principal = true,
                            habilitado = !procesando && causaSeleccionada.isNotBlank(),
                            cargando = procesando,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
