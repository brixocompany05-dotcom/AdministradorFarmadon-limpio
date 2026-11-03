package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.logica.PASO_VENTANA_ABIERTOS
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PanelDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ReglaDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple

/**
 * Panel de pedidos de Reposición. UNA sola lista, sin pestañas ni doble trabajo:
 *  - POR RECIBIR: pedidos que siguen en camino (enviados o parciales), con sus
 *    acciones: ingresar mercadería a stock, cerrar con ajuste, descartar faltantes
 *    o cancelar. Así la persona sabe exactamente cuál va a recibir.
 *  - HISTORIAL: pedidos ya resueltos (recibido, recibido parcial, cerrado por ajuste,
 *    cancelado), con su estado y su detalle. Si un pedido no se resolvió, sigue en POR RECIBIR.
 * No existe borrador: armar un pedido se hace en el catálogo del proveedor.
 *
 * Es un panel continuo igual que el directorio: mismo ancho, misma superficie y
 * misma sombra. Cada orden es una sección del documento (separada por reglas de
 * pelo), no una tarjeta suelta dentro de otra tarjeta.
 */
@Composable
fun ReposicionPanelPedidos(
    pedidosAbiertos: List<PedidoCompra>,
    simboloMoneda: String,
    s: MedidaAdaptativa,
    listaState: LazyListState = rememberLazyListState(),
    paddingTarjeta: Dp,
    /** Carga y error PROPIOS de la escucha de órdenes abiertas (no se confunden con otros fallos). */
    pedidosCargando: Boolean = false,
    pedidosError: String? = null,
    /** El servidor confirmó que hay más órdenes abiertas que las cargadas. */
    hayMasAbiertos: Boolean = false,
    /** Ampliación de la ventana en curso ("Cargando…"). */
    cargandoMasAbiertos: Boolean = false,
    /** Causa real del último fallo al ampliar; se muestra al pie sin tapar la lista. */
    errorMasAbiertos: String? = null,
    onCargarMas: () -> Unit = {},
    onReintentar: () -> Unit = {},
    onRecibirMercaderia: (PedidoCompra) -> Unit,
    onCerrarConAjuste: (PedidoCompra, ((Boolean, String) -> Unit)?) -> Unit,
    onCancelarPedido: (String, ((Boolean, String) -> Unit)?) -> Unit,
    onDescartarFaltantes: (PedidoCompra, List<String>, (Boolean, String) -> Unit) -> Unit = { _, _, _ -> },
    anexandoFactura: Boolean = false,
    errorAnexarFactura: String? = null,
    onAnexarFactura: (
        pedidoId: String,
        numeroFactura: String,
        monto: Double,
        condicion: String,
        vencimiento: String,
        emision: String,
        metodoPago: String,
        numeroComprobante: String,
        causaDiferencia: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> }
) {
    var pedidoAbiertoId by remember { mutableStateOf<String?>(null) }

    val pedidosPorRecibir = remember(pedidosAbiertos) {
        pedidosAbiertos
            .filter { MaquinaEstadosPedido.perteneceAEnCamino(it.estado) }
            .sortedByDescending { it.fechaEmisionMs }
    }

    // Verdad vigente: el detalle se resuelve desde las órdenes en camino (no se mezcla con historial).
    val abierto = pedidoAbiertoId?.let { id -> pedidosPorRecibir.find { it.id == id } }

    // El botón atrás del sistema cierra el detalle abierto antes de salir de la pestaña.
    BackHandler(enabled = pedidoAbiertoId != null) {
        pedidoAbiertoId = null
    }

    // Auto-cierre post-mutación (R14 Estado Post-Mutación):
    // Si la orden abierta fue recibida, cerrada con ajuste, cancelada o eliminada,
    // o si se registró una nueva entrega física en ella, se cierra el detalle automáticamente
    // regresando a la lista de órdenes en camino. Cero botones residuales ni repetición accidental.
    var recepcionesPreviasCount by remember(pedidoAbiertoId) {
        mutableStateOf(abierto?.recepciones?.size ?: 0)
    }
    LaunchedEffect(pedidosAbiertos, abierto?.recepciones?.size) {
        if (pedidoAbiertoId != null) {
            val ordenEnServidor = pedidosAbiertos.find { it.id == pedidoAbiertoId }
            val recepcionesActuales = abierto?.recepciones?.size ?: 0
            val yaNoEstaEnCamino = ordenEnServidor == null || !MaquinaEstadosPedido.perteneceAEnCamino(ordenEnServidor.estado)
            val nuevaEntregaAsentada = recepcionesActuales > recepcionesPreviasCount
            if (yaNoEstaEnCamino || nuevaEntregaAsentada) {
                pedidoAbiertoId = null
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoPanel,
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (abierto != null) {
                Box(modifier = Modifier.fillMaxSize().padding(paddingTarjeta)) {
                    ReposicionDetallePedidoRealizado(
                        pedido = abierto,
                        simboloMoneda = simboloMoneda,
                        anexandoFactura = anexandoFactura,
                        errorAnexarFactura = errorAnexarFactura,
                        onVolver = { pedidoAbiertoId = null },
                        onRecibirMercaderia = { onRecibirMercaderia(abierto) },
                        onCerrarConAjuste = { onResultado -> onCerrarConAjuste(abierto, onResultado) },
                        onCancelar = { onResultado -> onCancelarPedido(abierto.id, onResultado) },
                        onDescartarFaltantes = { productoIds, onResultado ->
                            onDescartarFaltantes(abierto, productoIds, onResultado)
                        },
                        onAnexarFactura = { num, monto, cond, venc, emi, metodo, comp, causa ->
                            onAnexarFactura(abierto.id, num, monto, cond, venc, emi, metodo, comp, causa)
                        }
                    )
                }
            } else if (pedidosPorRecibir.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(s.padCard),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        pedidosCargando -> {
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
                                    text = "Cargando pedidos en camino…",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                        }
                        pedidosError != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = "No se pudieron cargar los pedidos en camino",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Motivo: $pedidosError",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                    color = EstiloApple.rojo,
                                    textAlign = TextAlign.Center
                                )
                                BotonPastilla(
                                    texto = "Reintentar",
                                    onClick = onReintentar,
                                    principal = true
                                )
                            }
                        }
                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocalShipping,
                                    null,
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Sin pedidos en camino",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    text = "Cuando envíes un pedido a un proveedor, aparecerá aquí para que puedas recibir su mercadería física.",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                    color = FDColors.TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                // ── Header Bar del Panel ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EstiloApple.fondoCabeceraPanel)
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "En camino",
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = EstiloApple.textoTitulo
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(EstiloApple.acento)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${pedidosPorRecibir.size}",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                    Text(
                        text = "Scroll interno",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = EstiloApple.textoMuted
                    )
                }

                HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.4f), thickness = 1.dp)

                LazyColumn(
                    state = listaState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(EstiloApple.fondoLienzoInterior),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(pedidosPorRecibir, key = { _, pedido -> pedido.id }) { _, pedido ->
                        TarjetaPedidoEnviado(
                            pedido = pedido,
                            simboloMoneda = simboloMoneda,
                            onRecibirMercaderia = { onRecibirMercaderia(pedido) },
                            onAbrirDetalle = { pedidoAbiertoId = pedido.id }
                        )
                    }
                    // Pie de la lista: SOLO existe cuando el servidor confirmó que hay
                    // más órdenes abiertas (o mientras se traen). Nunca promete de más.
                    if (hayMasAbiertos || cargandoMasAbiertos) {
                        item(key = "pie_ver_mas_abiertos") {
                            PieVerMasAbiertos(
                                cargando = cargandoMasAbiertos,
                                error = errorMasAbiertos,
                                onCargarMas = onCargarMas
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pie del panel "En camino": la pastilla "Ver 50 más" y su nota honesta.
 *
 * Vive **al final de la lista**, nunca en la cabecera: es una acción de la lista,
 * no del panel. Al tocarla, la persona sigue en la misma tarjeta y las nuevas
 * órdenes entran debajo (la lista solo crece; jamás vuelve al principio).
 *
 * @param cargando true mientras el servidor devuelve la ventana ampliada.
 * @param error Causa real del último fallo al ampliar, si lo hay.
 * @param onCargarMas Aviso al tocar la pastilla.
 */
@Composable
private fun PieVerMasAbiertos(
    cargando: Boolean,
    error: String?,
    onCargarMas: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val texto = when {
            cargando -> "Cargando…"
            error != null -> "Reintentar"
            else -> "Ver $PASO_VENTANA_ABIERTOS más"
        }
        Surface(
            modifier = Modifier
                .height(38.dp)
                .toqueApple(enabled = !cargando, onClick = onCargarMas),
            shape = RoundedCornerShape(999.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
            shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (cargando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = EstiloApple.acento
                    )
                }
                Text(
                    text = texto,
                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.acento
                )
                if (!cargando) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        // Mientras trae, la pastilla ya dice "Cargando…": la nota se calla (cero ruido).
        if (!cargando) {
            Text(
                text = if (error != null) {
                    "No se pudieron cargar más. $error"
                } else {
                    "Quedan más pedidos abiertos"
                },
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                color = if (error != null) FDColors.TextSecondary else EstiloApple.textoMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
