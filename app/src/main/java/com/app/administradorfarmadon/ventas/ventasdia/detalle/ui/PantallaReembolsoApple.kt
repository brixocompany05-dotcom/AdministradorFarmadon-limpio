package com.app.administradorfarmadon.ventas.ventasdia.detalle.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucionParam
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.Minus
import compose.icons.feathericons.Package
import compose.icons.feathericons.Plus
import compose.icons.feathericons.Shield
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.round

private enum class PasoReembolsoApple {
    PASO_1_SELECCION,
    PASO_2_ESTADO,
    PASO_3_PAGO
}

private data class ItemReembolsoUi(
    val item: ItemVenta,
    val cantidad: Int
)

private data class ConfetiReembolso(
    val anguloRad: Float,
    val velocidad: Float,
    val radioDp: Float,
    val color: Color,
    val esRectangulo: Boolean
)

/**
 * Flujo guiado en 2 pasos simples para "Devolver dinero (Reembolso)":
 * Paso 1: Qué producto(s) devuelve y si vienen sellados o dañados
 * Paso 2: Por qué medio se devuelve el dinero + animación real de reembolso y cliente feliz
 */
@Composable
fun PantallaReembolsoApple(
    venta: Venta,
    simboloMoneda: String,
    procesando: Boolean,
    errorMensaje: String?,
    devolucionExito: DevolucionVenta?,
    onConfirmar: (
        itemsADevolver: List<ItemDevolucionParam>,
        motivo: String,
        metodoReembolso: String,
        operationId: String
    ) -> Unit,
    onVolver: () -> Unit,
    onListo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val itemsDevolvibles = remember(venta.items) {
        venta.items.filter { it.cantidadDevolvible > 0 }
    }
    var seleccionados by remember(venta.id) {
        val inicial = if (itemsDevolvibles.size == 1 && itemsDevolvibles.first().cantidadDevolvible == 1) {
            listOf(ItemReembolsoUi(itemsDevolvibles.first(), 1))
        } else {
            emptyList()
        }
        mutableStateOf(inicial)
    }
    var condicionElegida by remember(venta.id) { mutableStateOf("") }
    var pasoActual by remember(venta.id) { mutableStateOf(PasoReembolsoApple.PASO_1_SELECCION) }
    var metodoReembolso by remember(venta.id) { mutableStateOf("") }
    val operationId = remember(venta.id) { UUID.randomUUID().toString() }

    val factorDescuento = remember(venta.subtotal, venta.total) {
        if (venta.subtotal > 0.0) (venta.total / venta.subtotal) else 1.0
    }
    val montoReembolso = remember(seleccionados, factorDescuento, venta.total, itemsDevolvibles) {
        if (seleccionados.isEmpty()) {
            0.0
        } else {
            val suma = seleccionados.sumOf { sel ->
                round(sel.cantidad * sel.item.precioUnitario * factorDescuento * 100.0) / 100.0
            }
            val esTodo = itemsDevolvibles.all { itV ->
                val sel = seleccionados.firstOrNull {
                    it.item.productoId == itV.productoId && it.item.presentacionId == itV.presentacionId
                }
                sel != null && sel.cantidad == itV.cantidadDevolvible
            } && venta.items.all { itV ->
                itV.cantidadDevolvible > 0 || itV.cantidadDevuelta > 0
            } && venta.items.all { it.cantidadDevuelta == 0 }
            if (esTodo && kotlin.math.abs(venta.total - suma) <= 0.10) venta.total else round(suma * 100.0) / 100.0
        }
    }

    val colorAcento = Color(0xFFE11D48)
    val pasoNum = when (pasoActual) {
        PasoReembolsoApple.PASO_1_SELECCION -> 1
        PasoReembolsoApple.PASO_2_ESTADO -> 2
        PasoReembolsoApple.PASO_3_PAGO -> 3
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 20.dp)
        ) {
            // Cabecera limpia
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = {
                            if (devolucionExito == null) {
                                when (pasoActual) {
                                    PasoReembolsoApple.PASO_3_PAGO -> {
                                        metodoReembolso = ""
                                        pasoActual = PasoReembolsoApple.PASO_2_ESTADO
                                    }
                                    PasoReembolsoApple.PASO_2_ESTADO -> {
                                        condicionElegida = ""
                                        pasoActual = PasoReembolsoApple.PASO_1_SELECCION
                                    }
                                    PasoReembolsoApple.PASO_1_SELECCION -> onVolver()
                                }
                            } else {
                                onListo()
                            }
                        },
                        enabled = !procesando,
                        shape = CircleShape,
                        color = EstiloApple.fondoPista,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.ArrowLeft,
                                contentDescription = "Volver",
                                modifier = Modifier.size(18.dp),
                                tint = EstiloApple.textoTitulo
                            )
                        }
                    }
                    Text(
                        text = if (pasoActual == PasoReembolsoApple.PASO_1_SELECCION) "Volver" else "Paso anterior",
                        fontFamily = InterPremium,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoSecundario
                    )
                }

                if (devolucionExito == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = EstiloApple.fondoPista,
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                        ) {
                            Text(
                                text = "Paso $pasoNum de 3",
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.textoSecundario,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = colorAcento.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "Devolver dinero",
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colorAcento,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (procesando || devolucionExito != null) {
                EscenaAnimadaReembolso(
                    completado = devolucionExito != null,
                    monto = devolucionExito?.montoReembolso ?: montoReembolso,
                    numeroNotaCredito = devolucionExito?.numeroCompleto.orEmpty(),
                    simboloMoneda = simboloMoneda,
                    onListo = onListo,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {
                AnimatedContent(
                    targetState = pasoActual,
                    transitionSpec = {
                        val avanza = targetState.ordinal > initialState.ordinal
                        if (avanza) {
                            (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180)))
                                .togetherWith(slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(140)))
                        } else {
                            (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(180)))
                                .togetherWith(slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(140)))
                        }
                    },
                    label = "transicionReembolso",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { paso ->
                    when (paso) {
                        PasoReembolsoApple.PASO_1_SELECCION -> {
                            val totalUnidadesDevolvibles = itemsDevolvibles.sumOf { it.cantidadDevolvible }
                            val listState = rememberLazyListState()
                            val hayMasAbajo by remember { derivedStateOf { listState.canScrollForward } }
                            val scopeScroll = rememberCoroutineScope()

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 780.dp)
                                        .fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "¿Qué producto(s) devuelve?",
                                            fontFamily = InterPremium,
                                            fontSize = 21.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EstiloApple.textoTitulo
                                        )

                                        if (totalUnidadesDevolvibles > 1) {
                                            val todoSeleccionado = itemsDevolvibles.all { itV ->
                                                seleccionados.any {
                                                    it.item.productoId == itV.productoId &&
                                                        it.item.presentacionId == itV.presentacionId &&
                                                        it.cantidad == itV.cantidadDevolvible
                                                }
                                            }
                                            Surface(
                                                onClick = {
                                                    seleccionados = if (todoSeleccionado) {
                                                        emptyList()
                                                    } else {
                                                        itemsDevolvibles.map { itV ->
                                                            ItemReembolsoUi(
                                                                item = itV,
                                                                cantidad = itV.cantidadDevolvible
                                                            )
                                                        }
                                                    }
                                                },
                                                shape = CircleShape,
                                                color = if (todoSeleccionado) colorAcento.copy(alpha = 0.10f) else Color.Transparent
                                            ) {
                                                Text(
                                                    text = if (todoSeleccionado) "Quitar todo" else "Devolver todo",
                                                    fontFamily = InterPremium,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colorAcento,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Lista limpia tipo Apple
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        LazyColumn(
                                            state = listState,
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(bottom = 36.dp)
                                        ) {
                                            itemsIndexed(
                                                itemsDevolvibles,
                                                key = { _, itV -> "${itV.productoId}_${itV.presentacionId}" }
                                            ) { index, itV ->
                                                val sel = seleccionados.firstOrNull {
                                                    it.item.productoId == itV.productoId &&
                                                        it.item.presentacionId == itV.presentacionId
                                                }
                                                val estaElegido = sel != null
                                                val precioUnitReal = round(itV.precioUnitario * factorDescuento * 100.0) / 100.0

                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(
                                                            if (estaElegido) colorAcento.copy(alpha = 0.05f)
                                                            else Color.Transparent
                                                        )
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 12.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.weight(1f),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(34.dp)
                                                                    .clip(RoundedCornerShape(10.dp))
                                                                    .background(if (estaElegido) colorAcento else EstiloApple.fondoPista),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (estaElegido) FeatherIcons.Check else FeatherIcons.Package,
                                                                    contentDescription = null,
                                                                    tint = if (estaElegido) Color.White else EstiloApple.textoSecundario,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text(
                                                                    text = itV.nombreProducto,
                                                                    fontFamily = InterPremium,
                                                                    fontSize = 14.5.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = EstiloApple.textoTitulo,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    text = "${itV.cantidadDevolvible} disponible(s) · $simboloMoneda ${String.format(Locale.US, "%.2f", precioUnitReal)} c/u",
                                                                    fontFamily = InterPremium,
                                                                    fontSize = 12.sp,
                                                                    color = EstiloApple.textoSecundario,
                                                                    style = TextStyle(fontFeatureSettings = "tnum")
                                                                )
                                                            }
                                                        }

                                                        Spacer(Modifier.width(10.dp))

                                                        if (sel == null) {
                                                            Surface(
                                                                onClick = {
                                                                    seleccionados = seleccionados + ItemReembolsoUi(
                                                                        item = itV,
                                                                        cantidad = 1
                                                                    )
                                                                },
                                                                shape = CircleShape,
                                                                color = EstiloApple.fondoPista,
                                                                border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta)
                                                            ) {
                                                                Text(
                                                                    text = "Devolver",
                                                                    fontFamily = InterPremium,
                                                                    fontSize = 12.5.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = EstiloApple.textoTitulo,
                                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                                                )
                                                            }
                                                        } else if (itV.cantidadDevolvible <= 1) {
                                                            // Solo 1 disponible: chip limpio "✓ Elegido" (tocar de nuevo quita)
                                                            Surface(
                                                                onClick = {
                                                                    seleccionados = seleccionados.filterNot {
                                                                        it.item.productoId == itV.productoId &&
                                                                            it.item.presentacionId == itV.presentacionId
                                                                    }
                                                                },
                                                                shape = CircleShape,
                                                                color = colorAcento
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                                                ) {
                                                                    Icon(FeatherIcons.Check, null, modifier = Modifier.size(13.dp), tint = Color.White)
                                                                    Text(
                                                                        text = "Elegido",
                                                                        fontFamily = InterPremium,
                                                                        fontSize = 12.5.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = Color.White
                                                                    )
                                                                }
                                                            }
                                                        } else {
                                                            // Solo cuando hay más de 1 unidad: stepper (- 1 +; 0 deselecciona)
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = colorAcento
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                                ) {
                                                                    Surface(
                                                                        onClick = {
                                                                            seleccionados = if (sel.cantidad <= 1) {
                                                                                seleccionados.filterNot {
                                                                                    it.item.productoId == itV.productoId &&
                                                                                        it.item.presentacionId == itV.presentacionId
                                                                                }
                                                                            } else {
                                                                                seleccionados.map {
                                                                                    if (it.item.productoId == itV.productoId &&
                                                                                        it.item.presentacionId == itV.presentacionId
                                                                                    ) it.copy(cantidad = it.cantidad - 1) else it
                                                                                }
                                                                            }
                                                                        },
                                                                        shape = CircleShape,
                                                                        color = Color.White.copy(alpha = 0.22f),
                                                                        modifier = Modifier.size(24.dp)
                                                                    ) {
                                                                        Box(contentAlignment = Alignment.Center) {
                                                                            Icon(FeatherIcons.Minus, null, modifier = Modifier.size(12.dp), tint = Color.White)
                                                                        }
                                                                    }
                                                                    Text(
                                                                        text = "${sel.cantidad}",
                                                                        fontFamily = InterPremium,
                                                                        fontSize = 13.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = Color.White,
                                                                        style = TextStyle(fontFeatureSettings = "tnum")
                                                                    )
                                                                    Surface(
                                                                        onClick = {
                                                                            if (sel.cantidad < itV.cantidadDevolvible) {
                                                                                seleccionados = seleccionados.map {
                                                                                    if (it.item.productoId == itV.productoId &&
                                                                                        it.item.presentacionId == itV.presentacionId
                                                                                    ) it.copy(cantidad = it.cantidad + 1) else it
                                                                                }
                                                                            }
                                                                        },
                                                                        enabled = sel.cantidad < itV.cantidadDevolvible,
                                                                        shape = CircleShape,
                                                                        color = if (sel.cantidad < itV.cantidadDevolvible) Color.White else Color.White.copy(alpha = 0.35f),
                                                                        modifier = Modifier.size(24.dp)
                                                                    ) {
                                                                        Box(contentAlignment = Alignment.Center) {
                                                                            Icon(FeatherIcons.Plus, null, modifier = Modifier.size(12.dp), tint = colorAcento)
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    if (index < itemsDevolvibles.lastIndex) {
                                                        HorizontalDivider(
                                                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f),
                                                            thickness = 0.5.dp,
                                                            modifier = Modifier.padding(horizontal = 10.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = hayMasAbajo,
                                            enter = fadeIn(tween(150)),
                                            exit = fadeOut(tween(150)),
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 6.dp)
                                        ) {
                                            Surface(
                                                onClick = { scopeScroll.launch { listState.animateScrollBy(240f) } },
                                                shape = CircleShape,
                                                color = EstiloApple.fondoTarjeta,
                                                border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                                                shadowElevation = 4.dp
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                                ) {
                                                    Icon(FeatherIcons.ChevronDown, null, tint = EstiloApple.textoTitulo, modifier = Modifier.size(14.dp))
                                                    Text("Más abajo", fontFamily = InterPremium, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = EstiloApple.textoTitulo)
                                                }
                                            }
                                        }
                                    }

                                    // Bandeja inferior viva (sin chips de advertencia)
                                    if (seleccionados.isNotEmpty()) {
                                        val totalUnd = seleccionados.sumOf { it.cantidad }
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = EstiloApple.fondoPista,
                                            border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = if (seleccionados.size == 1) {
                                                            "${seleccionados.first().cantidad}× ${seleccionados.first().item.nombreProducto}"
                                                        } else {
                                                            "${seleccionados.size} productos ($totalUnd und)"
                                                        },
                                                        fontFamily = InterPremium,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = EstiloApple.textoTitulo,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "A devolver: $simboloMoneda ${String.format(Locale.US, "%.2f", montoReembolso)}",
                                                        fontFamily = InterPremium,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colorAcento,
                                                        style = TextStyle(fontFeatureSettings = "tnum")
                                                    )
                                                }

                                                Button(
                                                    onClick = {
                                                        pasoActual = PasoReembolsoApple.PASO_2_ESTADO
                                                    },
                                                    shape = CircleShape,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colorAcento,
                                                        contentColor = Color.White
                                                    ),
                                                    modifier = Modifier.height(42.dp)
                                                ) {
                                                    Text("Continuar", fontFamily = InterPremium, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                                    Spacer(Modifier.width(6.dp))
                                                    Icon(FeatherIcons.ArrowRight, null, modifier = Modifier.size(15.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        PasoReembolsoApple.PASO_2_ESTADO -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 660.dp)
                                        .fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(22.dp)
                                ) {
                                    Text(
                                        text = "¿En qué estado viene el producto?",
                                        fontFamily = InterPremium,
                                        fontSize = 23.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EstiloApple.textoTitulo,
                                        textAlign = TextAlign.Center
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                                    ) {
                                        TarjetaEstadoReembolso(
                                            icono = FeatherIcons.Shield,
                                            titulo = "Sellado, como nuevo",
                                            subtitulo = "Se puede volver a vender",
                                            color = EstiloApple.verde,
                                            onClick = {
                                                condicionElegida = CondicionDevolucion.APTA
                                                metodoReembolso = ""
                                                pasoActual = PasoReembolsoApple.PASO_3_PAGO
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        TarjetaEstadoReembolso(
                                            icono = FeatherIcons.AlertTriangle,
                                            titulo = "Dañado o vencido",
                                            subtitulo = "No se puede volver a vender",
                                            color = EstiloApple.ambar,
                                            onClick = {
                                                condicionElegida = CondicionDevolucion.DANADA
                                                metodoReembolso = ""
                                                pasoActual = PasoReembolsoApple.PASO_3_PAGO
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        PasoReembolsoApple.PASO_3_PAGO -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 640.dp)
                                        .fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    // Tarjeta limpia de resumen
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = EstiloApple.fondoPista,
                                        border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = colorAcento.copy(alpha = 0.12f)
                                            ) {
                                                Text(
                                                    text = "DEVUELVE",
                                                    fontFamily = InterPremium,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colorAcento,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }

                                            seleccionados.take(4).forEach { sel ->
                                                val sub = round(sel.cantidad * sel.item.precioUnitario * factorDescuento * 100.0) / 100.0
                                                val estadoTxt = if (condicionElegida == CondicionDevolucion.APTA) "Sellado" else "Dañado"
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${sel.cantidad}× ${sel.item.nombreProducto} ($estadoTxt)",
                                                        fontFamily = InterPremium,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = EstiloApple.textoTitulo,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        text = "$simboloMoneda ${String.format(Locale.US, "%.2f", sub)}",
                                                        fontFamily = InterPremium,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = EstiloApple.textoSecundario,
                                                        style = TextStyle(fontFeatureSettings = "tnum")
                                                    )
                                                }
                                            }
                                            if (seleccionados.size > 4) {
                                                Text(
                                                    text = "+${seleccionados.size - 4} producto(s) más",
                                                    fontFamily = InterPremium,
                                                    fontSize = 11.5.sp,
                                                    color = EstiloApple.textoSecundario
                                                )
                                            }

                                            HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.7f), thickness = 0.6.dp)

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Total a devolver al cliente",
                                                    fontFamily = InterPremium,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = EstiloApple.textoTitulo
                                                )
                                                Surface(shape = CircleShape, color = colorAcento) {
                                                    Text(
                                                        text = "$simboloMoneda ${String.format(Locale.US, "%.2f", montoReembolso)}",
                                                        fontFamily = InterPremium,
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color.White,
                                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Medio de reembolso (sin Tarjeta POS)
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "¿Cómo le devuelves el dinero?",
                                            fontFamily = InterPremium,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EstiloApple.textoTitulo
                                        )
                                        val opciones = listOf(
                                            "EFECTIVO" to "Efectivo",
                                            "YAPE" to "Yape",
                                            "PLIN" to "Plin",
                                            "TRANSFERENCIA" to "Transferencia"
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            opciones.forEach { (id, nombre) ->
                                                val sel = metodoReembolso == id
                                                Surface(
                                                    onClick = { metodoReembolso = id },
                                                    shape = CircleShape,
                                                    color = if (sel) colorAcento else EstiloApple.fondoPista,
                                                    border = BorderStroke(
                                                        0.6.dp,
                                                        if (sel) colorAcento else EstiloApple.bordeTarjeta
                                                    ),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(
                                                        text = nombre,
                                                        fontFamily = InterPremium,
                                                        fontSize = 13.sp,
                                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (sel) Color.White else EstiloApple.textoTitulo,
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier.padding(vertical = 10.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (!errorMensaje.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = EstiloApple.rojo.copy(alpha = 0.10f),
                                            border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.45f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = errorMensaje,
                                                fontFamily = InterPremium,
                                                fontSize = 12.5.sp,
                                                color = EstiloApple.rojo,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                            )
                                        }
                                    }

                                    val hayDanado = condicionElegida == CondicionDevolucion.DANADA
                                    val motivoAuto = if (hayDanado) {
                                        "Devolución por producto dañado o vencido"
                                    } else {
                                        "Devolución solicitada por el cliente"
                                    }

                                    Button(
                                        onClick = {
                                            onConfirmar(
                                                seleccionados.map {
                                                    ItemDevolucionParam(
                                                        productoId = it.item.productoId,
                                                        presentacionId = it.item.presentacionId,
                                                        cantidad = it.cantidad,
                                                        condicion = condicionElegida
                                                    )
                                                },
                                                motivoAuto,
                                                metodoReembolso,
                                                operationId
                                            )
                                        },
                                        enabled = seleccionados.isNotEmpty() && metodoReembolso.isNotBlank() && !procesando,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colorAcento,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Text(
                                            text = "Devolver $simboloMoneda ${String.format(Locale.US, "%.2f", montoReembolso)} ahora",
                                            fontFamily = InterPremium,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaEstadoReembolso(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    titulo: String,
    subtitulo: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(color),
                contentAlignment = Alignment.Center
            ) {
                Icon(icono, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Text(
                text = titulo,
                fontFamily = InterPremium,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = EstiloApple.textoTitulo,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitulo,
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                color = EstiloApple.textoSecundario,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EscenaAnimadaReembolso(
    completado: Boolean,
    monto: Double,
    numeroNotaCredito: String,
    simboloMoneda: String,
    onListo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progreso = remember { Animatable(0f) }
    val progresoConfeti = remember { Animatable(0f) }
    val escalaPop = remember { Animatable(1f) }

    val transicion = rememberInfiniteTransition(label = "pulsoReembolso")
    val pulsoSuave by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulsoBillete"
    )

    val particulas = remember {
        val paleta = listOf(
            Color(0xFF34C759),
            Color(0xFFE11D48),
            Color(0xFFFFCC00),
            Color(0xFF007AFF),
            Color(0xFF5856D6)
        )
        List(28) { idx ->
            val angulo = ((idx.toFloat() / 28f) * (2f * Math.PI.toFloat())) + ((idx % 3) * 0.11f)
            val vel = 0.58f + ((idx * 31) % 10) * 0.06f
            ConfetiReembolso(
                anguloRad = angulo,
                velocidad = vel,
                radioDp = if (idx % 2 == 0) 5f else 6.8f,
                color = paleta[idx % paleta.size],
                esRectangulo = idx % 3 == 0
            )
        }
    }

    LaunchedEffect(Unit) {
        progreso.animateTo(0.76f, tween(650, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(completado) {
        if (completado) {
            progreso.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
            escalaPop.animateTo(1.10f, tween(110))
            escalaPop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 360f))
            progresoConfeti.snapTo(0f)
            progresoConfeti.animateTo(1f, tween(950, easing = LinearEasing))
        }
    }

    val colorPielIzq = Color(0xFFF3C6A5)
    val colorPielDer = Color(0xFFEBB894)
    val colorMangaIzq = Color(0xFF007AFF)
    val colorMangaDer = Color(0xFF34C759)
    val colorVerde = EstiloApple.verde

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(420.dp)
                .height(235.dp)
                .graphicsLayer {
                    scaleX = escalaPop.value
                    scaleY = escalaPop.value
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val p = progreso.value
                val cy = h * 0.58f

                if (completado && progresoConfeti.value in 0.01f..0.95f) {
                    val cp = progresoConfeti.value
                    drawCircle(
                        color = colorVerde.copy(alpha = (1f - cp) * 0.35f),
                        radius = (34.dp.toPx() + cp * 95.dp.toPx()),
                        center = Offset(w * 0.5f, cy - 8.dp.toPx()),
                        style = Stroke(width = 4.dp.toPx())
                    )
                }

                // Mano farmacia (izquierda) entregando dinero ->
                val izqReach = (w * 0.12f) + p * (w * 0.22f)
                val palmaIzqY = cy - 4.dp.toPx()
                drawRoundRect(color = colorMangaIzq, topLeft = Offset(-20.dp.toPx(), palmaIzqY - 14.dp.toPx()), size = Size(izqReach + 20.dp.toPx(), 28.dp.toPx()), cornerRadius = CornerRadius(14.dp.toPx()))
                drawRoundRect(color = colorPielIzq, topLeft = Offset(izqReach - 8.dp.toPx(), palmaIzqY - 12.dp.toPx()), size = Size(42.dp.toPx(), 24.dp.toPx()), cornerRadius = CornerRadius(12.dp.toPx()))

                // Mano cliente (derecha) entregando caja <-
                val derReach = (w * 0.88f) - p * (w * 0.20f)
                val palmaDerY = cy + 16.dp.toPx()
                drawRoundRect(color = colorMangaDer, topLeft = Offset(derReach, palmaDerY - 14.dp.toPx()), size = Size(w - derReach + 20.dp.toPx(), 28.dp.toPx()), cornerRadius = CornerRadius(14.dp.toPx()))
                drawRoundRect(color = colorPielDer, topLeft = Offset(derReach - 34.dp.toPx(), palmaDerY - 12.dp.toPx()), size = Size(42.dp.toPx(), 24.dp.toPx()), cornerRadius = CornerRadius(12.dp.toPx()))

                // Billetes + monedas yendo hacia el cliente (-> arco superior)
                val moneyStartX = izqReach + 16.dp.toPx()
                val moneyEndX = derReach - 20.dp.toPx()
                val moneyX = moneyStartX + (moneyEndX - moneyStartX) * p
                val bounce = if (completado) 0f else (pulsoSuave * -3.dp.toPx())
                val moneyY = palmaIzqY - 26.dp.toPx() - kotlin.math.sin(p * Math.PI.toFloat()) * 24.dp.toPx() + bounce

                drawRoundRect(color = Color(0xFF34C759), topLeft = Offset(moneyX - 24.dp.toPx(), moneyY - 14.dp.toPx()), size = Size(48.dp.toPx(), 26.dp.toPx()), cornerRadius = CornerRadius(6.dp.toPx()))
                drawRoundRect(color = Color.White.copy(alpha = 0.35f), topLeft = Offset(moneyX - 18.dp.toPx(), moneyY - 9.dp.toPx()), size = Size(36.dp.toPx(), 16.dp.toPx()), cornerRadius = CornerRadius(3.dp.toPx()), style = Stroke(width = 1.4.dp.toPx()))
                drawCircle(color = Color(0xFFFFCC00), radius = 8.dp.toPx(), center = Offset(moneyX + 18.dp.toPx(), moneyY + 10.dp.toPx()))
                drawCircle(color = Color(0xFFFFCC00), radius = 6.5.dp.toPx(), center = Offset(moneyX + 6.dp.toPx(), moneyY + 13.dp.toPx()))

                // Caja devuelta regresando a farmacia (<- arco inferior)
                val boxStartX = derReach - 18.dp.toPx()
                val boxEndX = izqReach + 10.dp.toPx()
                val boxX = boxStartX + (boxEndX - boxStartX) * p
                val boxY = palmaDerY + 18.dp.toPx() + kotlin.math.sin(p * Math.PI.toFloat()) * 18.dp.toPx()
                drawRoundRect(color = Color.White, topLeft = Offset(boxX - 16.dp.toPx(), boxY - 12.dp.toPx()), size = Size(32.dp.toPx(), 24.dp.toPx()), cornerRadius = CornerRadius(6.dp.toPx()))
                drawRoundRect(color = Color(0xFFE11D48), topLeft = Offset(boxX - 16.dp.toPx(), boxY), size = Size(32.dp.toPx(), 12.dp.toPx()), cornerRadius = CornerRadius(5.dp.toPx()))
                drawRoundRect(color = Color(0xFFD1D5DB), topLeft = Offset(boxX - 16.dp.toPx(), boxY - 12.dp.toPx()), size = Size(32.dp.toPx(), 24.dp.toPx()), cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(width = 1.dp.toPx()))

                // Cliente feliz al finalizar
                if (completado) {
                    val faceCx = w - 34.dp.toPx()
                    val faceCy = palmaDerY - 46.dp.toPx()
                    val faceR = 22.dp.toPx()
                    drawCircle(color = colorMangaDer.copy(alpha = 0.16f), radius = faceR + 5.dp.toPx(), center = Offset(faceCx, faceCy))
                    drawCircle(color = colorMangaDer, radius = faceR, center = Offset(faceCx, faceCy))
                    drawCircle(color = Color.White, radius = 2.6.dp.toPx(), center = Offset(faceCx - 7.dp.toPx(), faceCy - 4.dp.toPx()))
                    drawCircle(color = Color.White, radius = 2.6.dp.toPx(), center = Offset(faceCx + 7.dp.toPx(), faceCy - 4.dp.toPx()))
                    drawArc(
                        color = Color.White,
                        startAngle = 15f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(faceCx - 10.dp.toPx(), faceCy - 5.dp.toPx()),
                        size = Size(20.dp.toPx(), 16.dp.toPx()),
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Confeti "¡Pum!"
                if (completado && progresoConfeti.value in 0.01f..0.99f) {
                    val cp = progresoConfeti.value
                    val centro = Offset(w * 0.5f, cy - 8.dp.toPx())
                    val maxRadio = size.minDimension * 0.78f
                    val alphaConfeti = (1f - cp).coerceIn(0f, 1f)
                    particulas.forEach { part ->
                        val dist = maxRadio * cp * part.velocidad
                        val dx = kotlin.math.cos(part.anguloRad) * dist
                        val dy = kotlin.math.sin(part.anguloRad) * dist + (cp * cp * 32.dp.toPx())
                        val pos = Offset(centro.x + dx, centro.y + dy)
                        val rPx = part.radioDp.dp.toPx()
                        val c = part.color.copy(alpha = alphaConfeti)
                        if (part.esRectangulo) {
                            rotate(degrees = cp * 280f, pivot = pos) {
                                drawRect(color = c, topLeft = Offset(pos.x - rPx, pos.y - rPx * 0.6f), size = Size(rPx * 2f, rPx * 1.2f))
                            }
                        } else {
                            drawCircle(color = c, radius = rPx * 0.75f, center = pos)
                        }
                    }
                }
            }

            if (completado) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colorVerde),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(FeatherIcons.Check, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = if (completado) "¡Reembolso listo!" else "Procesando reembolso...",
            fontFamily = InterPremium,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = EstiloApple.textoTitulo
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = if (completado) {
                buildString {
                    append("Se devolvió $simboloMoneda ${String.format(Locale.US, "%.2f", monto)} al cliente.")
                    if (numeroNotaCredito.isNotBlank()) append("\nNota de crédito: $numeroNotaCredito")
                }
            } else {
                "Actualizando caja, inventario y Nota de Crédito..."
            },
            fontFamily = InterPremium,
            fontSize = 14.sp,
            color = EstiloApple.textoSecundario,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )

        if (completado) {
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onListo,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = EstiloApple.verde, contentColor = Color.White),
                modifier = Modifier.width(220.dp).height(46.dp)
            ) {
                Text("Volver a las boletas", fontFamily = InterPremium, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
