package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.modelo.LoteExistenteVista
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoCompactoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoCompactoSelectorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Lista de productos por recibir, con el aire de una app de iOS.
 *
 * Cada producto se lee en dos partes: arriba su nombre, cuánto se pidió y cuánto
 * falta; abajo los datos de la entrega —recibir, lote, vencimiento, costo y
 * bonificación— en cápsulas con la etiqueta a la izquierda. Nunca una tabla ni
 * una hoja de cálculo: los campos se leen como una lista de ajustes y se pueden
 * tocar sin apuntar a una celda diminuta.
 *
 * Regla de concurrencia (R26): si `presenciaAjena` indica que otro compañero está recibiendo
 * esta orden, TODA la edición viene bloqueada desde el primer segundo para que la segunda
 * persona no trabaje en vano tecleando datos que no podrá asentar.
 *
 * Incluye una guía de progreso, un salto a la primera fila pendiente y un filtro de
 * pendientes. Son decisiones de vista: la verdad de negocio sigue viviendo en
 * [RecepcionMercaderiaEstado].
 */
@Composable
fun RecepcionMatrizProductos(
    estado: RecepcionMercaderiaEstado,
    indiceLotes: Map<String, List<LoteExistenteVista>>,
    procesando: Boolean,
    presenciaAjena: String?,
    tecladoAbierto: Boolean = false,
    indexFilaEnFoco: Int,
    rootY: Float,
    onFilaEnFoco: (Int, Float) -> Unit,
    onAgregarProductoAdicional: () -> Unit,
    onDescartarFaltante: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colores = TokensFarmadon.colores
    // Regla única de edición (R25/R26): la define el estado de la recepción, no cada pantalla.
    val bloqueada = estado.edicionBloqueada(procesando, presenciaAjena)

    // Filtro por segmentos, búsqueda/escáner y navegación local de la tabla
    var filtroVista by remember { mutableStateOf("TODOS") } // "TODOS" | "PENDIENTES" | "COTEJADOS"
    var busquedaOEscaner by remember { mutableStateOf("") }
    val listaState = rememberLazyListState()
    val alcanceVista = rememberCoroutineScope()

    val filasVisibles = remember(filtroVista, busquedaOEscaner, estado.items.toList(), indexFilaEnFoco) {
        val q = busquedaOEscaner.trim()
        val filtradasPorEstado = when (filtroVista) {
            "PENDIENTES" -> estado.items.withIndex().filter { it.index == indexFilaEnFoco || !estado.filaResuelta(it.value) }
            "COTEJADOS" -> estado.items.withIndex().filter { it.index == indexFilaEnFoco || estado.filaResuelta(it.value) }
            else -> estado.items.withIndex()
        }
        if (q.isBlank()) {
            filtradasPorEstado.toList()
        } else {
            filtradasPorEstado.filter { it.value.coincideConBusqueda(q) }.toList()
        }
    }

    val procesarEscaneoPistola = {
        val codigo = busquedaOEscaner.trim()
        if (codigo.isNotBlank()) {
            val coincidencia = estado.items.withIndex().firstOrNull { it.value.esCoincidenciaExactaCodigo(codigo) }
                ?: estado.items.withIndex().firstOrNull { it.value.coincideConBusqueda(codigo) }
            if (coincidencia != null) {
                val idx = coincidencia.index
                onFilaEnFoco(idx, 0f)
                val cantActual = coincidencia.value.cantidadRecibir.toIntOrNull() ?: 0
                if (cantActual == 0 && coincidencia.value.cantidadPendiente > 0) {
                    coincidencia.value.cantidadRecibir = "1"
                }
                alcanceVista.launch {
                    val pos = filasVisibles.indexOfFirst { it.index == idx }
                    if (pos >= 0) listaState.animateScrollToItem(pos)
                }
                busquedaOEscaner = ""
            }
        }
    }

    // Al cambiar el filtro volvemos arriba:
    LaunchedEffect(filtroVista) {
        listaState.scrollToItem(0)
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Guía de progreso: cuánto se lleva capturado, qué falta revisar y un toque
            // para saltar a la primera fila que necesita atención (R3, R18).
            val totalProductos = estado.items.size
            // Solo cuentan como parte de esta entrega las filas con saldo por recibir.
            val totalCapturables = estado.items.count { !it.esCompleta }
            val conCantidad = estado.filasConCantidad
            val progreso = if (totalCapturables == 0) 1f else conCantidad.toFloat() / totalCapturables
            val pendientesDatos = buildList {
                val nLote = estado.itemsSinLote.size
                val nVto = estado.itemsVtoInvalido.size
                val nCosto = estado.itemsSinCosto.size
                if (nLote > 0) add(textoCantidad(nLote, "lote", "lotes"))
                if (nVto > 0) add(textoCantidad(nVto, "vencimiento", "vencimientos"))
                if (nCosto > 0) add(textoCantidad(nCosto, "costo", "costos"))
            }
            val tienePendientesSinLlenar = estado.items.any { it.cantidadPendiente > 0 && it.cantidadRecibir.isBlank() }
            val indicePendiente = estado.primerIndicePendiente

            if (totalProductos > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Productos por recibir",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.3).sp
                                ),
                                color = colores.textoPrincipal
                            )
                            Text(
                                text = if (totalCapturables == 0) {
                                    "Todos los productos ya estaban completos"
                                } else {
                                    "$conCantidad de $totalCapturables con cantidad"
                                },
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                color = colores.textoSecundario
                            )
                        }
                        Text(
                            text = "${(progreso * 100).toInt()}%",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (progreso >= 1f) EstiloApple.verde else colores.textoSecundario
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(EstiloApple.fondoCampo)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progreso)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(EstiloApple.acento)
                        )
                    }
                    if (pendientesDatos.isNotEmpty()) {
                        NotaEnLineaApple(
                            icono = Icons.Default.Info,
                            texto = "Por revisar: ${pendientesDatos.joinToString(" · ")}",
                            color = EstiloApple.ambar
                        )
                    }

                    // Buscador y lector universal con pistola de código de barras
                    BuscadorApple(
                        texto = busquedaOEscaner,
                        onTextoCambiado = { busquedaOEscaner = it },
                        marcador = "Escanear código de barras con pistola o buscar…",
                        onEnviar = procesarEscaneoPistola,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Barra de navegación de filtros: solo se muestra en pedidos de 5 o más productos (Opción 1)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                                modifier = Modifier.wrapContentWidth(),
                                colorPista = EstiloApple.fondoCampo
                            )
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }

                        if (!tecladoAbierto) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (estado.puedeDeshacerLlenado) {
                                    BotonPastilla(
                                        texto = "Deshacer cantidades",
                                        onClick = { estado.deshacerLlenado() },
                                        icono = Icons.AutoMirrored.Filled.Undo,
                                        habilitado = !bloqueada
                                    )
                                } else if (tienePendientesSinLlenar) {
                                    BotonPastilla(
                                        texto = "Recibir todo",
                                        onClick = {
                                            filtroVista = "TODOS"
                                            estado.completarCantidadesPendientes()
                                        },
                                        icono = Icons.Default.Check,
                                        habilitado = !bloqueada
                                    )
                                }
                            }
                        }
                    }
                }
                SeparadorFino()
            }

            LazyColumn(state = listaState, modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (filasVisibles.isEmpty()) {
                    item(key = "sin_pendientes") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No quedan productos pendientes en este pedido.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = colores.textoTerciario,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                items(filasVisibles, key = { it.value.productoId }) { fila ->
                    val index = fila.index
                    val item = fila.value
                    val subtotal = (item.cantidadRecibir.toDoubleOrNull() ?: 0.0) * (item.costoUnitario.replace(',', '.').toDoubleOrNull() ?: 0.0)
                    val enfocado = indexFilaEnFoco == index
                    val coincidencias = item.coincidenciasLote(indiceLotes)
                    val conflictoOtro = item.conflictoConOtroProducto(indiceLotes)
                    val mismoProducto = item.loteExistenteMismoProducto(indiceLotes)
                    val loteNumNorm = item.loteNumero.trim().uppercase()
                    val repetidoEnOtraFila = if (loteNumNorm.isNotBlank()) {
                        estado.items.firstOrNull { it !== item && it.loteNumero.trim().uppercase() == loteNumNorm }
                    } else null
                    
                    // Auditoría de Verdad en tiempo real (R13)

                    val vtoNorm = FechaVencimientoHelper.normalizar(item.vencimiento)
                    val diasVto = vtoNorm?.let { FechaVencimientoHelper.diasHastaVencer(it) }
                    val vtoInvalido = item.vencimiento.isNotBlank() && (diasVto == null || diasVto <= 0)
                    val vtoCortaFecha = item.vencimiento.isNotBlank() && diasVto != null && diasVto in 1..90
                    val vtoMuyLejano = item.vencimiento.isNotBlank() && diasVto != null && diasVto > 3650
                    val discordanciaVencimiento = if (mismoProducto != null && item.vencimiento.isNotBlank()) {
                        val vtoExistenteNorm = FechaVencimientoHelper.normalizar(mismoProducto.vencimiento.trim()) ?: mismoProducto.vencimiento.trim()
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

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .onGloballyPositioned { 
                                if (enfocado) onFilaEnFoco(index, it.positionInRoot().y - rootY + (it.size.height / 2f))
                            }
                            .clickable(enabled = !bloqueada) { onFilaEnFoco(index, 0f) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (enfocado) {
                            if (FDColors.isDark) Color(0xFF161F2E) else Color(0xFFF0F9FF)
                        } else {
                            EstiloApple.fondoTarjeta
                        },
                        border = BorderStroke(1.dp, if (enfocado) EstiloApple.acento else FDColors.Border)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            // ── PISO 1: Identidad del Producto y Estado del Cotejo ──
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Icono clínico universal neutro
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (FDColors.isDark) Color(0xFF27272A) else Color(0xFFF1F5F9)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Medication,
                                        contentDescription = null,
                                        tint = if (FDColors.isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))

                                Column(Modifier.weight(1f).padding(end = 4.dp)) {
                                    Text(
                                        text = item.productoNombre,
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (item.esCompleta) colores.textoTerciario else colores.textoPrincipal,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    
                                    // Detalle limpio en 1 sola línea compacta: Presentación · Pedido: X und · Falta: Y und
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = item.presentacion.ifBlank { "Und" },
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                            color = colores.textoSecundario,
                                            maxLines = 1
                                        )
                                        Text("·", style = EstiloApple.auxiliar.copy(fontSize = 12.sp), color = colores.textoTerciario)
                                        
                                        if (item.esAdicional) {
                                            Text(
                                                text = "Adicional",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                                color = EstiloApple.ambar,
                                                maxLines = 1
                                            )
                                        } else {
                                            Text(
                                                text = "Pedido: ${item.cantidadPedida} und",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                                color = EstiloApple.acento,
                                                maxLines = 1
                                            )
                                        }

                                        if (!item.esAdicional) {
                                            if (item.cantidadPrevia > 0) {
                                                Text("·", style = EstiloApple.auxiliar.copy(fontSize = 12.sp), color = colores.textoTerciario)
                                                Text(
                                                    text = "Recibido: ${item.cantidadPrevia}",
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                    color = colores.textoTerciario,
                                                    maxLines = 1
                                                )
                                            }
                                            if (item.cantidadPendiente > 0) {
                                                Text("·", style = EstiloApple.auxiliar.copy(fontSize = 12.sp), color = colores.textoTerciario)
                                                if (item.faltanteDescartado) {
                                                    Text(
                                                        text = "Descartado",
                                                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                                        color = colores.textoTerciario,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                    Text("·", style = EstiloApple.auxiliar.copy(fontSize = 12.sp), color = colores.textoTerciario)
                                                    Text(
                                                        text = "Deshacer",
                                                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                                        color = EstiloApple.acento,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.clickable(enabled = !bloqueada) {
                                                            onDescartarFaltante(item.productoId)
                                                        }
                                                    )
                                                } else {
                                                    Text(
                                                        text = "Falta: ${item.cantidadPendiente} und",
                                                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                                        color = EstiloApple.ambar,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                    Text("·", style = EstiloApple.auxiliar.copy(fontSize = 12.sp), color = colores.textoTerciario)
                                                    Text(
                                                        text = "Descartar",
                                                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                                        color = EstiloApple.rojo,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.clickable(enabled = !bloqueada) {
                                                            onDescartarFaltante(item.productoId)
                                                        }
                                                    )
                                                }
                                            } else if (item.esCompleta) {
                                                Text("·", style = EstiloApple.auxiliar.copy(fontSize = 12.sp), color = colores.textoTerciario)
                                                Text(
                                                    text = "✓ Completo",
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                                    color = EstiloApple.verde,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (!item.esCompleta) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = String.format(Locale.US, "%.2f", subtotal),
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = colores.textoPrincipal
                                            )
                                            Text(
                                                text = "subtotal",
                                                style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                                                color = colores.textoTerciario
                                            )
                                        }
                                    }

                                    val cantRecibidaActual = item.cantidadRecibir.toIntOrNull() ?: 0
                                    val estaCompleto = item.esCompleta || (cantRecibidaActual >= item.cantidadPedida && item.cantidadPedida > 0)
                                    val faltaCantidad = (item.cantidadPendiente - cantRecibidaActual).coerceAtLeast(0)

                                    if (estaCompleto) {
                                        InsigniaCapsula(
                                            texto = "✓ Completo",
                                            color = EstiloApple.verde
                                        )
                                    } else if (cantRecibidaActual > 0) {
                                        InsigniaCapsula(
                                            texto = "Falta $faltaCantidad und",
                                            color = EstiloApple.ambar
                                        )
                                    } else {
                                        InsigniaCapsula(
                                            texto = "Por cotejar",
                                            color = EstiloApple.grafito
                                        )
                                    }
                                }
                            }

                            if (!item.esCompleta) {
                                SeparadorFino()

                                // ── PISO 2: Controles Ergonómicos en 2 Zonas (Cantidad + Trazabilidad) ──
                                BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                val anchoFila = maxWidth
                                if (anchoFila >= 580.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Zona A: Stepper de conteo táctil (integra botón Todo interno)
                                        ControlCantidadTactilApple(
                                            cantidad = item.cantidadRecibir,
                                            cantidadPendiente = item.cantidadPendiente,
                                            onCantidadCambio = { entrada ->
                                                item.cantidadRecibir = entrada
                                                estado.invalidarDeshacerLlenado()
                                            },
                                            onCompletarTodo = {
                                                item.cantidadRecibir = item.cantidadPendiente.toString()
                                                estado.invalidarDeshacerLlenado()
                                            },
                                            habilitado = !bloqueada
                                        )

                                        // Zona B: Bloque Agrupado de Trazabilidad
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                                placeholder = "LOTE",
                                                habilitado = !bloqueada,
                                                alerta = (item.loteNumero.isBlank() && (item.cantidadRecibir.toIntOrNull() ?: 0) > 0) || conflictoOtro != null || repetidoEnOtraFila != null,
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
                                                placeholder = "MM/AA",
                                                habilitado = !bloqueada && !(mismoProducto != null && mismoProducto.vencimiento.isNotBlank()),
                                                alerta = vtoInvalido || discordanciaVencimiento || (item.vencimiento.isBlank() && (item.cantidadRecibir.toIntOrNull() ?: 0) > 0),
                                                modifier = Modifier.weight(1f)
                                            )

                                            CeldaTrazabilidadApple(
                                                etiqueta = "Costo",
                                                valor = item.costoUnitario,
                                                onValorCambio = { entrada ->
                                                    item.costoUnitario = entrada.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                                },
                                                teclado = KeyboardType.Decimal,
                                                habilitado = !bloqueada,
                                                alerta = item.leFaltaCosto,
                                                modifier = Modifier.weight(1f)
                                            )

                                            CeldaTrazabilidadApple(
                                                etiqueta = "Bonif.",
                                                valor = item.bonificacionGratis,
                                                onValorCambio = { entrada ->
                                                    item.bonificacionGratis = entrada.filter { c -> c.isDigit() }
                                                },
                                                teclado = KeyboardType.Number,
                                                placeholder = "0",
                                                habilitado = !bloqueada,
                                                modifier = Modifier.weight(0.85f)
                                            )
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // Zona A (Arriba): Stepper de conteo táctil (integra botón Todo interno)
                                        ControlCantidadTactilApple(
                                            cantidad = item.cantidadRecibir,
                                            cantidadPendiente = item.cantidadPendiente,
                                            onCantidadCambio = { entrada ->
                                                item.cantidadRecibir = entrada
                                                estado.invalidarDeshacerLlenado()
                                            },
                                            onCompletarTodo = {
                                                item.cantidadRecibir = item.cantidadPendiente.toString()
                                                estado.invalidarDeshacerLlenado()
                                            },
                                            habilitado = !bloqueada
                                        )

                                        // Zona B (Abajo)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                                placeholder = "LOTE",
                                                habilitado = !bloqueada,
                                                alerta = (item.loteNumero.isBlank() && (item.cantidadRecibir.toIntOrNull() ?: 0) > 0) || conflictoOtro != null || repetidoEnOtraFila != null,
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
                                                placeholder = "MM/AA",
                                                habilitado = !bloqueada && !(mismoProducto != null && mismoProducto.vencimiento.isNotBlank()),
                                                alerta = vtoInvalido || discordanciaVencimiento || (item.vencimiento.isBlank() && (item.cantidadRecibir.toIntOrNull() ?: 0) > 0),
                                                modifier = Modifier.weight(1f)
                                            )

                                            CeldaTrazabilidadApple(
                                                etiqueta = "Costo",
                                                valor = item.costoUnitario,
                                                onValorCambio = { entrada ->
                                                    item.costoUnitario = entrada.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                                },
                                                teclado = KeyboardType.Decimal,
                                                habilitado = !bloqueada,
                                                alerta = item.leFaltaCosto,
                                                modifier = Modifier.weight(1f)
                                            )

                                            CeldaTrazabilidadApple(
                                                etiqueta = "Bonif.",
                                                valor = item.bonificacionGratis,
                                                onValorCambio = { entrada ->
                                                    item.bonificacionGratis = entrada.filter { c -> c.isDigit() }
                                                },
                                                teclado = KeyboardType.Number,
                                                placeholder = "0",
                                                habilitado = !bloqueada,
                                                modifier = Modifier.weight(0.85f)
                                            )
                                        }
                                    }
                                }
                            }

                            // Inteligencia de lote en vivo: protege contra duplicados y mezclas (R1, R3, R18)
                            if (conflictoOtro != null) {
                                NotaEnLineaApple(
                                    icono = Icons.Default.Warning,
                                    texto = "Lote existente N° ${conflictoOtro.numero} pertenece a '${conflictoOtro.productoNombre}' (stock: ${conflictoOtro.cantidad.toInt()} und, vence ${conflictoOtro.vencimiento.ifBlank { "?" }}). Cada medicamento debe tener su propio lote físico.",
                                    color = EstiloApple.rojo,
                                    accionTexto = if (bloqueada) null else "Borrar",
                                    onAccion = if (bloqueada) null else ({ item.loteNumero = "" }),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                                )
                            } else if (repetidoEnOtraFila != null) {
                                NotaEnLineaApple(
                                    icono = Icons.Default.Warning,
                                    texto = "Le estás asignando este lote a '${repetidoEnOtraFila.productoNombre}'. Bórralo en esa fila si quieres asignarlo a este producto, o cambia el número aquí.",
                                    color = EstiloApple.rojo,
                                    accionTexto = if (bloqueada) null else "Borrar de aquí",
                                    onAccion = if (bloqueada) null else ({ item.loteNumero = "" }),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                                )
                            } else if (mismoProducto != null) {
                                NotaEnLineaApple(
                                    icono = Icons.Default.Info,
                                    texto = "Lote existente en este producto · Se sumará al stock actual (${mismoProducto.cantidad.toInt()} und) · Vence: ${mismoProducto.vencimiento.ifBlank { "?" }} (fijo)",
                                    color = EstiloApple.ambar,
                                    accionTexto = if (
                                        !bloqueada &&
                                        item.vencimiento != mismoProducto.vencimiento &&
                                        mismoProducto.vencimiento.isNotBlank()
                                    ) {
                                        "Fijar vto."
                                    } else {
                                        null
                                    },
                                    onAccion = if (
                                        !bloqueada &&
                                        item.vencimiento != mismoProducto.vencimiento &&
                                        mismoProducto.vencimiento.isNotBlank()
                                    ) {
                                        ({ item.vencimiento = mismoProducto.vencimiento })
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                                )
                            }

                            if (discordanciaVencimiento && mismoProducto != null) {
                                NotaEnLineaApple(
                                    icono = Icons.Default.Warning,
                                    texto = "Discordancia: En inventario este lote vence ${mismoProducto.vencimiento}. Ingresaste ${item.vencimiento}.",
                                    color = EstiloApple.rojo,
                                    accionTexto = if (bloqueada) null else "Fijar ${mismoProducto.vencimiento}",
                                    onAccion = if (bloqueada) null else ({
                                        item.vencimiento = mismoProducto.vencimiento
                                    }),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                                )
                            }

                            if (vtoCortaFecha && !vtoInvalido) {
                                NotaEnLineaApple(
                                    icono = Icons.Default.Warning,
                                    texto = "Lote de corta fecha: Vence en $diasVto días ($vtoNorm). Verifica que la rotación o política del proveedor lo admita.",
                                    color = EstiloApple.ambar,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                                )
                            }

                            if (vtoMuyLejano && !vtoInvalido) {
                                NotaEnLineaApple(
                                    icono = Icons.Default.Info,
                                    texto = "Vencimiento a más de 10 años ($vtoNorm). Verifica que el año sea correcto.",
                                    color = EstiloApple.ambar,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                                )
                            }

                            if (item.costoModificado && item.precioCompraInicial > 0.0) {
                                val costUn = item.costoUnitario.replace(',', '.').toDoubleOrNull() ?: 0.0
                                val dif = costUn - item.precioCompraInicial
                                val signo = if (dif > 0) "+" else ""
                                NotaEnLineaApple(
                                    icono = Icons.Default.Info,
                                    texto = "Precio cambiado: En la orden costaba ${String.format(Locale.US, "%.2f", item.precioCompraInicial)} y hoy ingresa a ${String.format(Locale.US, "%.2f", costUn)} ($signo${String.format(Locale.US, "%.2f", dif)}). Confirma este costo con la factura física.",
                                    color = EstiloApple.ambar,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                                )
                            }



                            // Aviso de sobreentrega
                            if (item.esSobrante && !item.esCompleta) {
                                val exceso = (item.cantidadPrevia + (item.cantidadRecibir.toIntOrNull() ?: 0)) - item.cantidadPedida
                                NotaEnLineaApple(
                                    icono = Icons.Default.Warning,
                                    texto = "Excede lo pedido en $exceso und. (entrega mayor a la orden)",
                                    color = EstiloApple.ambar,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                                )
                            }

                            // Traducción de presentación al contenido
                            val cantRec = item.cantidadRecibir.toIntOrNull() ?: 0
                            val cantReg = item.bonificacionGratis.toIntOrNull() ?: 0
                            val totRec = cantRec + cantReg
                            val contenidoPres = item.contenidoPresentacion
                            val factorInv = item.factorContenido
                            if (totRec > 0 && contenidoPres > 1.0) {
                                val equivaleContenido = (totRec * contenidoPres).toInt()
                                val fisicoEstante = UnidadVentaHelper
                                    .unidadesFisicasParaEstante(totRec.toDouble(), contenidoPres, factorInv)
                                val unidadNombre = item.unidadBaseNombre.ifBlank { "unidades" }
                                NotaEnLineaApple(
                                    icono = Icons.Default.Calculate,
                                    texto = "Equivale a $equivaleContenido $unidadNombre · Entra al estante: $fisicoEstante und. del lote",
                                    color = EstiloApple.acento,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                                )
                            }
                            }

                            if (fila != filasVisibles.lastOrNull()) SeparadorFino()
                        }
                    }
                }
            }

            // Botón para agregar producto adicional de la factura.
            // Se oculta mientras el teclado está abierto para dejar aire al campo.
            if (!tecladoAbierto) {
                BotonPastilla(
                    texto = "Agregar producto de la factura",
                    onClick = { onAgregarProductoAdicional() },
                    icono = Icons.Default.Add,
                    habilitado = !bloqueada,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

/**
 * Redacta un conteo con su sustantivo en singular o plural.
 *
 * @param cantidad Número de elementos.
 * @param singular Forma para una sola unidad (ej. "lote").
 * @param plural Forma para dos o más unidades (ej. "lotes").
 */
private fun textoCantidad(cantidad: Int, singular: String, plural: String): String =
    "$cantidad ${if (cantidad == 1) singular else plural}"

/**
 * Selector numérico táctil estilo Apple para recepciones físicas de mercadería.
 *
 * Ofrece pulsadores táctiles circulares [-] y [+] para conteo rápido con un solo toque,
 * entrada de texto directa y botón pastilla "Todo" para cotejar la cantidad pendiente al instante.
 *
 * @param cantidad Valor actual digitado en el campo.
 * @param cantidadPendiente Unidades restantes pedidas en la orden.
 * @param onCantidadCambio Aviso con la nueva cantidad digitada o incrementada.
 * @param onCompletarTodo Asigna la totalidad de la cantidad pendiente en un solo toque.
 * @param habilitado Permite la edición si la orden no está bloqueada ni procesando.
 * @param modifier Modificador de diseño del contenedor.
 */
@Composable
private fun ControlCantidadTactilApple(
    cantidad: String,
    cantidadPendiente: Int,
    onCantidadCambio: (String) -> Unit,
    onCompletarTodo: () -> Unit,
    habilitado: Boolean,
    modifier: Modifier = Modifier
) {
    val cantNum = cantidad.toIntOrNull() ?: 0
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(EstiloApple.radioCampo))
            .background(EstiloApple.fondoCampo)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Botón Circular Menos
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .toqueApple(enabled = habilitado && cantNum > 0) {
                    val nueva = (cantNum - 1).coerceAtLeast(0)
                    onCantidadCambio(if (nueva == 0) "" else nueva.toString())
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "−",
                style = EstiloApple.cuerpo.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = if (habilitado && cantNum > 0) FDColors.TextPrimary else FDColors.TextTertiary
            )
        }

        // Input Numérico Central
        BasicTextField(
            value = cantidad,
            onValueChange = { str ->
                onCantidadCambio(str.filter { it.isDigit() })
            },
            enabled = habilitado,
            singleLine = true,
            textStyle = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            cursorBrush = SolidColor(EstiloApple.acento),
            modifier = Modifier.width(38.dp),
            decorationBox = { campo ->
                Box(contentAlignment = Alignment.Center) {
                    if (cantidad.isEmpty()) {
                        Text(
                            text = "0",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            ),
                            color = FDColors.TextTertiary
                        )
                    }
                    campo()
                }
            }
        )

        // Botón Circular Más
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .toqueApple(enabled = habilitado) {
                    val nueva = cantNum + 1
                    onCantidadCambio(nueva.toString())
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                style = EstiloApple.cuerpo.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
            )
        }

        // Botón Pastilla Todo
        if (cantidadPendiente > 0 && cantNum != cantidadPendiente) {
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(EstiloApple.acento.copy(alpha = 0.12f))
                    .toqueApple(enabled = habilitado, onClick = onCompletarTodo)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Todo",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.acento
                )
            }
        }
    }
}
