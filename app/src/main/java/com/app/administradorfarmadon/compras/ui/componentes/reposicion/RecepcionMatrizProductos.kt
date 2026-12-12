package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.Check
import compose.icons.feathericons.Package
import compose.icons.feathericons.Repeat
import compose.icons.feathericons.Tag
import compose.icons.feathericons.X
import compose.icons.feathericons.Zap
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compras.modelo.LoteExistenteVista
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado.ResultadoEscaneoRecepcion
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MINIMO_ITEMS_PARA_MOSTRAR_BUSCADOR
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import java.util.Locale

/**
 * Matriz izquierda de productos por recibir bajo el estándar R31 «Interfaz Táctil, Visual y Silenciosa»
 * (Apple HIG + Linear + Stripe).
 *
 * Incluye inteligencia de escaneo sin foco previo:
 * - Si se escanea un N° de lote que ya existe en el inventario de la sucursal y pertenece a un
 *   producto de esta orden, el sistema lo detecta automáticamente aunque ningún campo esté enfocado,
 *   rellena el lote, su fecha de vencimiento registrada, suma `+1` unidad y enfoca ese producto.
 * - Si se escanea un lote nuevo (que aún no existe) sin haber enfocado ningún producto:
 *   - Si solo hay 1 producto pendiente en el pedido, se lo asigna directo sin preguntar.
 *   - Si hay varios productos pendientes, despliega una barra táctil con píldoras para tocar en
 *     1 segundo a cuál producto asignarle ese lote nuevo, sin perder lo escaneado.
 * - Si el lote escaneado existe en el inventario pero pertenece a otro medicamento que NO está
 *   en esta orden, avisa con claridad a qué producto pertenece para evitar cruces de stock.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecepcionMatrizProductos(
    estado: RecepcionMercaderiaEstado,
    simboloMoneda: String = "",
    indiceLotes: Map<String, List<LoteExistenteVista>>,
    procesando: Boolean,
    presenciaAjena: String?,
    tecladoAbierto: Boolean = false,
    indexFilaEnFoco: Int,
    rootY: Float,
    onFilaEnFoco: (Int, Float) -> Unit,
    onDescartarFaltante: (String) -> Unit = {},
    /** Resultado del último escaneo: lo resuelve la pantalla (que consume el teclado de la pistola). */
    resultadoEscaneo: ResultadoEscaneoRecepcion? = null,
    /** Cierra el aviso de escaneo cuando la persona lo descarta. */
    onCerrarResultadoEscaneo: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colores = TokensFarmadon.colores
    val bloqueada = estado.edicionBloqueada(procesando, presenciaAjena)

    var filtroVista by remember { mutableStateOf("TODOS") }
    var busquedaProducto by remember { mutableStateOf("") }
    var filaCambiandoPresentacion by remember { mutableStateOf<RecepcionMercaderiaEstado.ItemEdicionFila?>(null) }
    val listaState = rememberLazyListState()

    val filasVisibles = remember(filtroVista, busquedaProducto, estado.items.toList(), indexFilaEnFoco, indiceLotes) {
        val q = busquedaProducto.trim()
        val loteCand = q.uppercase()
        val idsConEseLoteEnInv = indiceLotes[loteCand].orEmpty().map { it.productoId }.toSet()

        val filtradasPorEstado = when (filtroVista) {
            "PENDIENTES" -> estado.items.withIndex().filter { it.index == indexFilaEnFoco || !estado.filaResuelta(it.value) }
            "COTEJADOS" -> estado.items.withIndex().filter { it.index == indexFilaEnFoco || estado.filaResuelta(it.value) }
            else -> estado.items.withIndex()
        }
        if (q.isBlank()) {
            filtradasPorEstado.toList()
        } else {
            val coincidencias = filtradasPorEstado.filter {
                it.value.coincideConBusqueda(q) || it.value.productoId in idsConEseLoteEnInv
            }.toList()
            // Si está escribiendo/escaneando un lote nuevo que no coincide con nombres ni lotes previos,
            // mantenemos las filas visibles para que nunca desaparezca la lista frente a la persona.
            coincidencias.ifEmpty { filtradasPorEstado.toList() }
        }
    }

    // El escaneo se resuelve en la pantalla (que consume el teclado de la pistola);
    // aquí solo se refleja el resultado y se lleva la vista a la fila tocada.
    LaunchedEffect(resultadoEscaneo) {
        val indexFila = when (val res = resultadoEscaneo) {
            is ResultadoEscaneoRecepcion.Exito -> res.indexFila
            is ResultadoEscaneoRecepcion.CodigoAsignado -> res.indexFila
            else -> -1
        }
        if (indexFila < 0) return@LaunchedEffect
        onFilaEnFoco(indexFila, 0f)
        val pos = filasVisibles.indexOfFirst { it.index == indexFila }
        if (pos >= 0) listaState.animateScrollToItem(pos)
    }

    val controllerTeclado = LocalVioraKeyboardController.current
    val sesionTecladoActiva = controllerTeclado?.sesionActiva != null
    val sesionActivaId = controllerTeclado?.sesionActiva?.idCampo

    LaunchedEffect(filtroVista) {
        listaState.scrollToItem(0)
    }

    LaunchedEffect(indexFilaEnFoco, sesionTecladoActiva) {
        if (sesionTecladoActiva && indexFilaEnFoco >= 0) {
            val pos = filasVisibles.indexOfFirst { it.index == indexFilaEnFoco }
            if (pos >= 0) {
                val yaVisible = listaState.layoutInfo.visibleItemsInfo.any { it.index == pos }
                if (!yaVisible) {
                    listaState.animateScrollToItem(pos)
                }
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioPanel),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val totalProductos = estado.items.size
            val totalCapturables = estado.items.count { !it.esCompleta }
            val conCantidad = estado.filasConCantidad
            val progreso = if (totalCapturables == 0) 1f else conCantidad.toFloat() / totalCapturables
            val itemEnFoco = estado.items.getOrNull(indexFilaEnFoco)

            if (totalProductos > 0) {
                val ocultarBuscadorSecundario = tecladoAbierto &&
                    sesionActivaId != "rec_buscar_producto" &&
                    busquedaProducto.isEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = if (tecladoAbierto) 8.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(if (tecladoAbierto) 6.dp else 10.dp)
                ) {
                    // Cabecera en dos pisos: título/estado arriba y captura abajo.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Productos",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = colores.textoPrincipal,
                            maxLines = 1
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (progreso >= 1f && totalCapturables > 0) EstiloApple.verde else EstiloApple.acento)
                            )
                            Text(
                                text = if (totalCapturables == 0) {
                                    "Completos"
                                } else {
                                    "$conCantidad de $totalCapturables recibidos"
                                },
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colores.textoPrincipal,
                                maxLines = 1
                            )
                        }

                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))

                        Text(
                            text = "${(progreso * 100).toInt()}%",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colores.textoSecundario,
                            maxLines = 1
                        )

                        if (totalProductos >= 5) {
                            SegmentoAppleControl(
                                segmentos = listOf(
                                    SegmentoApple("TODOS", "Todos", totalProductos),
                                    SegmentoApple(
                                        "PENDIENTES",
                                        "Pendientes",
                                        estado.items.count { !estado.filaResuelta(it) }
                                    ),
                                    SegmentoApple(
                                        "COTEJADOS",
                                        "Listos",
                                        estado.items.count { estado.filaResuelta(it) }
                                    )
                                ),
                                seleccionado = filtroVista,
                                onSeleccion = { filtroVista = it },
                                compacta = true,
                                colorPista = EstiloApple.fondoPista
                            )
                        }
                    }

                    // Barra de progreso de recepción (R31: estado visual sin prosa)
                    val progresoAnimado by animateFloatAsState(
                        targetValue = progreso.coerceIn(0f, 1f),
                        label = "progreso_recepcion"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(EstiloApple.fondoPista)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progresoAnimado)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (progreso >= 1f) EstiloApple.verde else EstiloApple.acento)
                        )
                    }

                    // El buscador solo aparece cuando la lista es larga o ya hay
                    // una búsqueda escrita: con pocos productos, la lista cabe
                    // a la vista y el campo solo ocupa espacio (R31, R33).
                    if (!ocultarBuscadorSecundario &&
                        (totalProductos >= MINIMO_ITEMS_PARA_MOSTRAR_BUSCADOR ||
                        busquedaProducto.isNotEmpty())
                    ) {
                        BuscadorApple(
                            texto = busquedaProducto,
                            onTextoCambiado = { busquedaProducto = it },
                            marcador = "Buscar producto en el pedido…",
                            colorPista = EstiloApple.fondoPista,
                            campoModifier = Modifier.vioraKeyboard(
                                idCampo = "rec_buscar_producto",
                                etiqueta = "Buscar en el pedido",
                                valorActual = busquedaProducto,
                                modo = ModoTecladoViora.ALFANUMERICO,
                                placeholder = "Producto o código…",
                                alCambiarValor = { busquedaProducto = it }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // ── RESPUESTA INTELIGENTE AL ESCÁNER (LOTE DETECTADO / ELEGIR PRODUCTO / FUERA DE ORDEN) ──
                    when (val res = resultadoEscaneo) {
                        is ResultadoEscaneoRecepcion.RequiereElegirProductoParaCodigo -> {
                            // El CASO B se resuelve en el selector superpuesto de la pantalla.
                            // Aquí no hay nada que pintar.
                            Unit
                        }

                        is ResultadoEscaneoRecepcion.LoteDeOtroProductoFueraDeOrden -> {
                            NotaEnLineaApple(
                                icono = FeatherIcons.AlertTriangle,
                                texto = "El lote ${res.loteNumero} ya existe en inventario y pertenece a '${res.productoNombre}'" +
                                    (if (res.vencimiento.isNotBlank()) " (vence ${res.vencimiento})" else "") +
                                    ", que no está en esta orden.",
                                color = EstiloApple.ambar,
                                accionTexto = "Entendido",
                                onAccion = { onCerrarResultadoEscaneo() }
                            )
                        }

                        is ResultadoEscaneoRecepcion.SinProductosPendientes -> {
                            NotaEnLineaApple(
                                icono = FeatherIcons.Check,
                                texto = "Todos los productos de esta orden ya están completos.",
                                color = EstiloApple.verde,
                                accionTexto = "Cerrar",
                                onAccion = { onCerrarResultadoEscaneo() }
                            )
                        }

                        is ResultadoEscaneoRecepcion.Exito -> {
                            FilaAvisoEscaneoRecepcion(
                                texto = res.resumenAccion,
                                icono = null
                            )
                        }

                        is ResultadoEscaneoRecepcion.CodigoAsignado -> {
                            FilaAvisoEscaneoRecepcion(
                                texto = res.resumenAccion,
                                icono = FeatherIcons.Tag
                            )
                        }

                        null -> {
                            // Si no hay un resultado de escaneo reciente pero sí hay una fila con foco activo
                            // y el teclado no está comprimiendo la vista, mostramos a qué producto pertenece el lote.
                            if (!tecladoAbierto && itemEnFoco != null && !itemEnFoco.esCompleta) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(EstiloApple.fondoPista)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = FeatherIcons.Tag,
                                            contentDescription = null,
                                            tint = FDColors.TextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Capturando lote de:",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = FDColors.TextSecondary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = itemEnFoco.productoNombre,
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = FDColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (itemEnFoco.loteNumero.isNotBlank()) {
                                        Text(
                                            text = "Lote: ${itemEnFoco.loteNumero}",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = FDColors.TextPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                SeparadorFino()
            }

            LazyColumn(
                state = listaState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = if (tecladoAbierto) 56.dp else 24.dp)
            ) {
                if (filasVisibles.isEmpty()) {
                    item(key = "sin_pendientes") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No quedan productos pendientes en este pedido.",
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = colores.textoTerciario,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                items(filasVisibles, key = { it.value.productoId }) { fila ->
                    val index = fila.index
                    val item = fila.value
                    val subtotal = (item.cantidadRecibir.toDoubleOrNull() ?: 0.0) *
                        (item.costoUnitario.replace(',', '.').toDoubleOrNull() ?: 0.0)
                    val enfocado = indexFilaEnFoco == index
                    val conflictoOtro = item.conflictoConOtroProducto(indiceLotes)
                    val mismoProducto = item.loteExistenteMismoProducto(indiceLotes)
                    val loteNumNorm = item.loteNumero.trim().uppercase()
                    val repetidoEnOtraFila = if (loteNumNorm.isNotBlank()) {
                        estado.items.firstOrNull { it !== item && it.loteNumero.trim().uppercase() == loteNumNorm }
                    } else null

                    val vtoNorm = FechaVencimientoHelper.normalizar(item.vencimiento)
                    val diasVto = vtoNorm?.let { FechaVencimientoHelper.diasHastaVencer(it) }
                    val vtoInvalido = item.vencimiento.isNotBlank() && (diasVto == null || diasVto <= 0)
                    val discordanciaVencimiento = if (mismoProducto != null && item.vencimiento.isNotBlank()) {
                        val vtoExistenteNorm = FechaVencimientoHelper.normalizar(mismoProducto.vencimiento.trim())
                            ?: mismoProducto.vencimiento.trim()
                        vtoNorm != null && vtoExistenteNorm.isNotBlank() && vtoNorm != vtoExistenteNorm
                    } else false

                    LaunchedEffect(mismoProducto?.vencimiento) {
                        if (mismoProducto != null && mismoProducto.vencimiento.isNotBlank() && item.vencimiento.isBlank()) {
                            item.vencimiento = mismoProducto.vencimiento
                        }
                    }

                    var mostrarSelectorVencimiento by remember { mutableStateOf(false) }

                    if (mostrarSelectorVencimiento) {
                        SelectorMesAnioVencimiento(
                            valorActual = item.vencimiento,
                            onFechaSeleccionada = {
                                item.vencimiento = it
                                mostrarSelectorVencimiento = false
                            },
                            onDismiss = { mostrarSelectorVencimiento = false }
                        )
                    }

                    val cantRecibidaActual = item.cantidadRecibir.toIntOrNull() ?: 0
                    val cantRegaloActual = item.bonificacionGratis.toIntOrNull() ?: 0
                    val totalUnidadesFila = cantRecibidaActual + cantRegaloActual
                    val filaLista = estado.filaResuelta(item) && totalUnidadesFila > 0

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                when {
                                    enfocado -> EstiloApple.acento.copy(alpha = 0.06f)
                                    filaLista -> EstiloApple.verde.copy(alpha = 0.04f)
                                    else -> Color.Transparent
                                }
                            )
                            .onGloballyPositioned {
                                if (enfocado) onFilaEnFoco(index, it.positionInRoot().y - rootY + (it.size.height / 2f))
                            }
                            .clickable(enabled = !bloqueada) { onFilaEnFoco(index, 0f) }
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // ── PISO 1: Identidad limpia y silenciosa ──
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        if (filaLista) {
                                            EstiloApple.verde.copy(alpha = 0.14f)
                                        } else {
                                            EstiloApple.fondoPista
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (filaLista) FeatherIcons.Check else FeatherIcons.Package,
                                    contentDescription = null,
                                    tint = if (filaLista) EstiloApple.verde else EstiloApple.grisIcono,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = item.productoNombre,
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (item.esCompleta) colores.textoTerciario else colores.textoPrincipal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (item.esAdicional) {
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(EstiloApple.fondoPista)
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(EstiloApple.acento)
                                            )
                                            Text(
                                                text = "Adicional",
                                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                                                color = colores.textoSecundario
                                            )
                                        }
                                    }
                                    if (mismoProducto != null) {
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(EstiloApple.fondoPista)
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(EstiloApple.verde)
                                            )
                                            Text(
                                                text = "Lote registrado",
                                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                                                color = colores.textoSecundario
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    EtiquetaGraficaPresentacionApple(
                                        presentacion = com.app.administradorfarmadon.compras.logica
                                            .CalculoFinancieroFactura.nombrePresentacionVisible(item.presentacionRecibida)
                                            .ifBlank { "Und" },
                                        contenido = item.contenidoPresentacion.toInt(),
                                        unidadBase = item.unidadBaseNombre.ifBlank { "und" }
                                    )

                                    if (item.presentacionesProducto.size > 1 && !bloqueada) {
                                        Text(
                                            text = "Cambiar",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = EstiloApple.acento,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { filaCambiandoPresentacion = item }
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }

                                    if (!item.esAdicional) {
                                        Text(
                                            text = "·",
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                            color = colores.textoTerciario
                                        )
                                        val resumenCantidades = buildString {
                                            append("Pedido ${item.cantidadPedida}")
                                            if (item.cantidadPrevia > 0) {
                                                append(" · Recibido ${item.cantidadPrevia}")
                                            }
                                            if (item.cantidadPendiente > 0 && !item.faltanteDescartado) {
                                                append(" · Pendiente ${item.cantidadPendiente}")
                                            }
                                        }
                                        Text(
                                            text = resumenCantidades,
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 12.sp,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = colores.textoSecundario,
                                            maxLines = 1
                                        )

                                        if (item.cantidadPendiente > 0) {
                                            Text(
                                                text = "·",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                color = colores.textoTerciario
                                            )
                                            Text(
                                                text = if (item.faltanteDescartado) "Restaurar" else "No llegará",
                                                style = EstiloApple.auxiliar.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = colores.textoSecundario,
                                                maxLines = 1,
                                                modifier = Modifier.clickable(enabled = !bloqueada) {
                                                    onDescartarFaltante(item.productoId)
                                                }
                                            )
                                        } else if (item.esCompleta) {
                                            Text(
                                                text = "· Completo",
                                                style = EstiloApple.auxiliar.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = colores.textoSecundario,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!item.esCompleta && !item.faltanteDescartado) {
                                    ControlCantidadTactilApple(
                                        cantidad = item.cantidadRecibir,
                                        cantidadPendiente = if (item.presentacionCambiada) 0 else item.cantidadPendiente,
                                        onCantidadCambio = { entrada ->
                                            onFilaEnFoco(index, 0f)
                                            item.cantidadRecibir = entrada
                                            estado.invalidarDeshacerLlenado()
                                        },
                                        onCompletarTodo = {
                                            onFilaEnFoco(index, 0f)
                                            item.cantidadRecibir = item.cantidadPendiente.toString()
                                            estado.invalidarDeshacerLlenado()
                                        },
                                        habilitado = !bloqueada,
                                        campoTactilId = "rec_cant_${item.productoId}",
                                        etiquetaTactil = "Cantidad · ${item.productoNombre}",
                                        onEnfocado = { onFilaEnFoco(index, 0f) }
                                    )
                                }

                                if (!item.esCompleta) {
                                    Text(
                                        text = (if (simboloMoneda.isNotBlank()) "$simboloMoneda " else "") +
                                            String.format(Locale.US, "%.2f", subtotal),
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (subtotal > 0.0) colores.textoPrincipal else colores.textoTerciario,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        modifier = Modifier.width(88.dp)
                                    )
                                }

                                if (item.esAdicional && !bloqueada) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(EstiloApple.fondoPista)
                                            .toqueApple {
                                                if (indexFilaEnFoco == index) {
                                                    onFilaEnFoco(-1, 0f)
                                                }
                                                estado.removerProductoAdicional(item.productoId)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = FeatherIcons.X,
                                            contentDescription = "Quitar producto adicional",
                                            tint = FDColors.TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // ── PISO 2: Cuadrícula limpia y amplia de 4 columnas (Lote, Vence, Costo, Bonif.) ──
                        if (!item.esCompleta && !item.faltanteDescartado) {
                            val etiquetaCosto = if (simboloMoneda.isNotBlank()) "Costo real $simboloMoneda" else "Costo real"
                            val tieneConflictoLote = conflictoOtro != null || repetidoEnOtraFila != null
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CeldaTrazabilidadApple(
                                    etiqueta = "Lote",
                                    valor = item.loteNumero,
                                    onValorCambio = { entrada ->
                                        val nuevoLote = entrada.uppercase()
                                            .replace("\n", "").replace("\r", "").replace("\t", "")
                                        item.loteNumero = nuevoLote
                                        val loteExistente = item.loteExistenteMismoProducto(indiceLotes)
                                        if (loteExistente != null && loteExistente.vencimiento.isNotBlank() && item.vencimiento.isBlank()) {
                                            item.vencimiento = loteExistente.vencimiento
                                        }
                                    },
                                    placeholder = "LOT-01",
                                    habilitado = !bloqueada,
                                    alerta = tieneConflictoLote,
                                    onEnfocado = { onFilaEnFoco(index, 0f) },
                                    campoTactilId = "rec_lote_${item.productoId}",
                                    modoTecladoTactil = ModoTecladoViora.CODIGO_DOCUMENTO,
                                    accionDerecha = if (!bloqueada) {
                                        {
                                            MicroBotonCeldaApple(
                                                texto = "Autogenerar lote",
                                                icono = FeatherIcons.Zap,
                                                onClick = {
                                                    onFilaEnFoco(index, 0f)
                                                    item.loteNumero = generarCodigoLoteRapido()
                                                }
                                            )
                                        }
                                    } else null,
                                    protegerEscaner = true,
                                    modifier = Modifier.weight(1.2f)
                                )

                                CeldaTrazabilidadSelectorApple(
                                    etiqueta = "Vence",
                                    valor = item.vencimiento,
                                    onClick = {
                                        if (!bloqueada) {
                                            onFilaEnFoco(index, 0f)
                                            if (mismoProducto != null && mismoProducto.vencimiento.isNotBlank()) {
                                                item.vencimiento = mismoProducto.vencimiento
                                            } else {
                                                mostrarSelectorVencimiento = true
                                            }
                                        }
                                    },
                                    placeholder = "MM/AAAA",
                                    habilitado = !bloqueada && !(mismoProducto != null && mismoProducto.vencimiento.isNotBlank()),
                                    alerta = vtoInvalido || discordanciaVencimiento,
                                    accionDerecha = if (!bloqueada && !(mismoProducto != null && mismoProducto.vencimiento.isNotBlank())) {
                                        {
                                            MicroBotonCeldaApple(
                                                texto = "+2a",
                                                onClick = {
                                                    onFilaEnFoco(index, 0f)
                                                    item.vencimiento = fechaVencimientoDosAnios()
                                                }
                                            )
                                        }
                                    } else null,
                                    modifier = Modifier.weight(1.1f)
                                )

                                CeldaTrazabilidadApple(
                                    etiqueta = etiquetaCosto,
                                    valor = item.costoUnitario,
                                    onValorCambio = { entrada ->
                                        item.costoUnitario = entrada.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                        item.costoModificado = true
                                    },
                                    teclado = KeyboardType.Decimal,
                                    placeholder = item.costoReferenciaPlaceholder,
                                    nota = if (item.fechaCostoRecordada.isNotBlank()) {
                                        "últ. ${item.fechaCostoRecordada}"
                                    } else "",
                                    habilitado = !bloqueada,
                                    alerta = item.leFaltaCosto,
                                    onEnfocado = { onFilaEnFoco(index, 0f) },
                                    campoTactilId = "rec_costo_${item.productoId}",
                                    modoTecladoTactil = ModoTecladoViora.NUMERICO_DECIMAL,
                                    modifier = Modifier.weight(1f)
                                )

                                StepperBonificacionApple(
                                    valor = item.bonificacionGratis,
                                    habilitado = !bloqueada,
                                    onCambio = { nuevo ->
                                        onFilaEnFoco(index, 0f)
                                        item.bonificacionGratis = nuevo
                                    },
                                    modifier = Modifier.weight(0.85f)
                                )
                            }

                            // Sugerencia de 1 toque si este producto ya recibió lotes en entregas previas de esta orden (R33)
                            if (item.lotesPreviosOrden.isNotEmpty() && !bloqueada) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (item.lotesPreviosOrden.size == 1) {
                                            "Entrega previa:"
                                        } else {
                                            "Lotes previos:"
                                        },
                                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                        color = colores.textoSecundario,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                    item.lotesPreviosOrden.forEach { previo ->
                                        val seleccionado = item.loteNumero.trim().equals(previo.loteNumero, ignoreCase = true)
                                        val etiquetaChip = buildString {
                                            append(if (seleccionado) "Usando ${previo.loteNumero}" else "Usar mismo lote ${previo.loteNumero}")
                                            if (previo.vencimiento.isNotBlank()) append(" · ${previo.vencimiento}")
                                            if (previo.cantidadPrevia > 0) append(" (${previo.cantidadPrevia} und.)")
                                        }
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    if (seleccionado) EstiloApple.fondoTarjeta else EstiloApple.fondoPista
                                                )
                                                .border(
                                                    width = 0.5.dp,
                                                    color = if (seleccionado) FDColors.Border else EstiloApple.bordeSubbloque,
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    onFilaEnFoco(index, 0f)
                                                    item.loteNumero = previo.loteNumero
                                                    val loteInv = item.loteExistenteMismoProducto(indiceLotes)
                                                    val vtoSugerido = loteInv?.vencimiento?.takeIf { it.isNotBlank() }
                                                        ?: previo.vencimiento
                                                    if (vtoSugerido.isNotBlank()) {
                                                        item.vencimiento = vtoSugerido
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            if (seleccionado) {
                                                Icon(
                                                    imageVector = FeatherIcons.Check,
                                                    contentDescription = null,
                                                    tint = EstiloApple.verde,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                            Text(
                                                text = etiquetaChip,
                                                style = EstiloApple.auxiliar.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = if (seleccionado) FDColors.TextPrimary else EstiloApple.acento,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (item.presentacionCambiada) {
                                NotaEnLineaApple(
                                    icono = FeatherIcons.Repeat,
                                    texto = "Cambio de presentación: pediste ${item.presentacion} · recibes " +
                                        "${item.presentacionRecibida} " +
                                        "(${com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper.formatearCantidad(item.contenidoPresentacion)} " +
                                        "${item.unidadBaseNombre.ifBlank { "und" }}). " +
                                        "La cantidad y el costo se reiniciaron.",
                                    color = EstiloApple.acento,
                                    accionTexto = if (bloqueada) null else "Volver a ${item.presentacion}",
                                    onAccion = if (bloqueada) null else ({
                                        estado.volverPresentacionPedida(item)
                                    })
                                )
                            }

                            // ── ALERTAS HONESTAS DE CONFLICTO REAL EN LA FILA (R3 / R19) ──
                            if (conflictoOtro != null) {
                                NotaEnLineaApple(
                                    icono = FeatherIcons.AlertTriangle,
                                    texto = "El lote ${conflictoOtro.numero} ya pertenece a '${conflictoOtro.productoNombre}' (vence ${conflictoOtro.vencimiento.ifBlank { "?" }}).",
                                    color = EstiloApple.rojo,
                                    accionTexto = if (bloqueada) null else "Limpiar lote",
                                    onAccion = if (bloqueada) null else ({ item.loteNumero = "" })
                                )
                            } else if (repetidoEnOtraFila != null) {
                                NotaEnLineaApple(
                                    icono = FeatherIcons.AlertTriangle,
                                    texto = "Lote ${item.loteNumero} duplicado con '${repetidoEnOtraFila.productoNombre}'.",
                                    color = EstiloApple.rojo,
                                    accionTexto = if (bloqueada) null else "Limpiar aquí",
                                    onAccion = if (bloqueada) null else ({ item.loteNumero = "" })
                                )
                            } else if (discordanciaVencimiento && mismoProducto != null) {
                                NotaEnLineaApple(
                                    icono = FeatherIcons.AlertTriangle,
                                    texto = "Este lote ya existe con vencimiento ${mismoProducto.vencimiento}.",
                                    color = EstiloApple.rojo,
                                    accionTexto = if (bloqueada) null else "Usar ${mismoProducto.vencimiento}",
                                    onAccion = if (bloqueada) null else ({ item.vencimiento = mismoProducto.vencimiento })
                                )
                            } else if (item.esSobrante) {
                                val exceso = (item.cantidadPrevia + cantRecibidaActual) - item.cantidadPedida
                                NotaEnLineaApple(
                                    icono = FeatherIcons.AlertTriangle,
                                    texto = "Supera lo pedido por $exceso und (el exceso va en Bonif.).",
                                    color = EstiloApple.ambar
                                )
                            }
                        }
                    }
                }
            }
        }

    filaCambiandoPresentacion?.let { fila ->
        DialogoCambiarPresentacionRecepcion(
            fila = fila,
            onDismiss = { filaCambiandoPresentacion = null },
            onConfirmar = { nueva ->
                estado.cambiarPresentacionRecibida(fila, nueva)
                filaCambiandoPresentacion = null
            }
        )
    }
}

/**
 * Diálogo de confirmación para cuando el proveedor trae una presentación distinta.
 *
 * No cambia nada por sí solo: la persona ve qué pidió, elige qué llegó y confirma.
 * La cantidad y el costo se reinician para que la factura no herede una deducción.
 */
@Composable
private fun DialogoCambiarPresentacionRecepcion(
    fila: RecepcionMercaderiaEstado.ItemEdicionFila,
    onDismiss: () -> Unit,
    onConfirmar: (PresentacionProducto) -> Unit
) {
    var elegida by remember(fila) {
        mutableStateOf(
            fila.presentacionesProducto.firstOrNull {
                it.presentacionId.isNotBlank() && it.presentacionId == fila.presentacionIdRecibida
            } ?: fila.presentacionesProducto.firstOrNull()
        )
    }
    val nombreVisible = { pres: PresentacionProducto? ->
        pres?.let {
            com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
                .nombrePresentacionVisible(it.empaque.ifBlank { it.nombre })
        }.orEmpty()
    }
    val puedeCambiar = elegida != null && (
        (elegida!!.presentacionId.isNotBlank() &&
            elegida!!.presentacionId != fila.presentacionIdRecibida) ||
            (elegida!!.presentacionId.isBlank() &&
                !elegida!!.nombre.equals(fila.presentacionRecibida, ignoreCase = true))
        )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AplicarBloqueoTecladoVentana()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .padding(24.dp),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "¿Qué llegó?",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = FDColors.TextPrimary
                    )
                    Surface(
                        shape = CircleShape,
                        color = EstiloApple.fondoPista
                    ) {
                        Text(
                            text = "Pediste ${fila.presentacion}",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    val opcionesPresentacion = fila.presentacionesProducto
                        .sortedByDescending { it.cantidad }
                    val claveElegida = elegida
                        ?.presentacionId
                        ?.ifBlank { elegida?.nombre.orEmpty() }
                        .orEmpty()
                    SegmentoAppleControl(
                        segmentos = opcionesPresentacion.map { pres ->
                            SegmentoApple(
                                clave = pres.presentacionId.ifBlank { pres.nombre },
                                etiqueta = nombreVisible(pres)
                            )
                        },
                        seleccionado = claveElegida,
                        onSeleccion = { clave ->
                            elegida = opcionesPresentacion.firstOrNull {
                                it.presentacionId.ifBlank { it.nombre } == clave
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colorPista = EstiloApple.fondoPista
                    )
                    val presElegida = elegida
                    if (presElegida != null) {
                        Text(
                            text = "${com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper.formatearCantidad(presElegida.cantidad)} " +
                                "${fila.unidadBaseNombre.ifBlank { "und" }} por ${nombreVisible(presElegida)}",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextSecondary
                        )
                    }
                    Text(
                        text = "La cantidad y el costo se reinician.",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BotonPastilla(
                            texto = "Cancelar",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        BotonPastilla(
                            texto = "Cambiar a ${nombreVisible(elegida)}",
                            onClick = { elegida?.let(onConfirmar) },
                            principal = true,
                            habilitado = puedeCambiar,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Etiqueta gráfica compacta de presentación y equivalencia de unidades (R31 §3).
 */
@Composable
private fun EtiquetaGraficaPresentacionApple(
    presentacion: String,
    contenido: Int,
    unidadBase: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(EstiloApple.fondoPista)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = presentacion,
            style = EstiloApple.auxiliar.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            ),
            color = FDColors.TextSecondary,
            maxLines = 1
        )
        if (contenido > 1) {
            Icon(
                imageVector = FeatherIcons.ArrowRight,
                contentDescription = null,
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(10.dp)
            )
            Text(
                text = "$contenido $unidadBase",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextSecondary,
                maxLines = 1
            )
        }
    }
}

/**
 * Cápsula interactiva de cantidad bajo el estándar R31 §2 (`−` / `+` y píldora `Todo`).
 */
@Composable
private fun ControlCantidadTactilApple(
    cantidad: String,
    cantidadPendiente: Int,
    onCantidadCambio: (String) -> Unit,
    onCompletarTodo: () -> Unit,
    habilitado: Boolean,
    campoTactilId: String? = null,
    etiquetaTactil: String = "Cantidad",
    onEnfocado: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cantNum = cantidad.toIntOrNull() ?: 0
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(EstiloApple.fondoPista)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = EstiloApple.fondoTarjeta,
                modifier = Modifier
                    .size(34.dp)
                    .toqueApple(enabled = habilitado && cantNum > 0) {
                        val nueva = (cantNum - 1).coerceAtLeast(0)
                        onCantidadCambio(if (nueva == 0) "" else nueva.toString())
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "−",
                        style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        color = if (habilitado && cantNum > 0) FDColors.TextPrimary else FDColors.TextTertiary
                    )
                }
            }

            val estadoCantidad = rememberTextoSincronizado(cantidad) { str ->
                onCantidadCambio(str.filter { it.isDigit() })
            }
            BasicTextFieldAutoAjustable(
                value = estadoCantidad.value,
                onValueChange = { nuevo ->
                    val soloDigitos = nuevo.text.filter { it.isDigit() }
                    estadoCantidad.onValueChange(nuevo.copy(text = soloDigitos, selection = androidx.compose.ui.text.TextRange(soloDigitos.length.coerceAtMost(nuevo.selection.start))))
                },
                enabled = habilitado,
                singleLine = true,
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    textAlign = TextAlign.Center,
                    color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    autoCorrectEnabled = false
                ),
                cursorBrush = SolidColor(EstiloApple.acento),
                modifier = Modifier
                    .width(36.dp)
                    .visibleSobreTeclado(40.dp)
                    .then(
                        if (campoTactilId != null) {
                            Modifier.vioraKeyboard(
                                idCampo = campoTactilId,
                                etiqueta = etiquetaTactil,
                                valorActual = estadoCantidad.value.text,
                                modo = ModoTecladoViora.NUMERICO_ENTERO,
                                habilitado = habilitado,
                                placeholder = "0",
                                longitudMaxima = 6,
                                alCambiarValor = { str -> estadoCantidad.onTextoDirecto(str.filter { it.isDigit() }) }
                            )
                        } else {
                            Modifier
                        }
                    )
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            onEnfocado?.invoke()
                        }
                    },
                decorationBox = { campo ->
                    Box(contentAlignment = Alignment.Center) {
                        if (cantidad.isEmpty()) {
                            Text(
                                text = "0",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    textAlign = TextAlign.Center
                                ),
                                color = FDColors.TextTertiary
                            )
                        }
                        campo()
                    }
                }
            )

            Surface(
                shape = CircleShape,
                color = if (habilitado) EstiloApple.acento else EstiloApple.fondoTarjeta,
                modifier = Modifier
                    .size(34.dp)
                    .toqueApple(enabled = habilitado) {
                        val nueva = cantNum + 1
                        onCantidadCambio(nueva.toString())
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "+",
                        style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        color = if (habilitado) Color.White else FDColors.TextTertiary
                    )
                }
            }
        }

        // Slot fijo para "Todo (N)" / "Completo": al mantener su ancho reservado, la cápsula
        // − [cant] + jamás salta de izquierda a derecha al llegar al total o al restar.
        if (cantidadPendiente > 0) {
            val completo = cantNum == cantidadPendiente
            Box(
                modifier = Modifier.width(96.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (!completo) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(EstiloApple.acento.copy(alpha = 0.16f))
                            .toqueApple(enabled = habilitado, onClick = onCompletarTodo)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Todo ($cantidadPendiente)",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = EstiloApple.acento,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.verde)
                        )
                        Text(
                            text = "Completo",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/**
 * Aviso en línea del resultado de un escaneo (código asignado o lote detectado).
 *
 * Es informativo y se retira solo: nunca bloquea a quien recibe.
 */
@Composable
private fun FilaAvisoEscaneoRecepcion(
    texto: String,
    icono: ImageVector?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(EstiloApple.fondoPista)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icono ?: FeatherIcons.Check,
            contentDescription = null,
            tint = EstiloApple.verde,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = texto,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun generarCodigoLoteRapido(): String {
    val cal = java.util.Calendar.getInstance(com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria())
    val anio = cal.get(java.util.Calendar.YEAR) % 100
    val mes = cal.get(java.util.Calendar.MONTH) + 1
    val num = (10..99).random()
    val letra = ('A'..'Z').filter { it != 'I' && it != 'O' }.random()
    return String.format(java.util.Locale.US, "L%02d%02d-%02d%c", anio, mes, num, letra)
}

private fun fechaVencimientoDosAnios(): String {
    val cal = java.util.Calendar.getInstance(com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria())
    val mes = cal.get(java.util.Calendar.MONTH) + 1
    val anio = cal.get(java.util.Calendar.YEAR) + 2
    return String.format(java.util.Locale.US, "%02d/%04d", mes, anio)
}
