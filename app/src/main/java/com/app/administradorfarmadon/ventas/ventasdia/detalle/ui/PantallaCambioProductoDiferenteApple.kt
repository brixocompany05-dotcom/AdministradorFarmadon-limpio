package com.app.administradorfarmadon.ventas.ventasdia.detalle.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.Clock
import compose.icons.feathericons.HelpCircle
import compose.icons.feathericons.Minus
import compose.icons.feathericons.Package
import compose.icons.feathericons.Plus
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.Search
import compose.icons.feathericons.Shield
import compose.icons.feathericons.X
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

private enum class PasoCambioDiferente {
    PASO_1_DEVUELVE,
    PASO_2_ELIGE_NUEVO,
    PASO_3_CONFIRMA
}

data class ItemNuevoCambioUi(
    val producto: MoldeProductos,
    val presentacion: PresentacionProducto,
    val cantidad: Int,
    val recetaVerificada: Boolean
)

private fun normalizarTextoBusquedaCambio(texto: String): String {
    val nfd = java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD)
    return nfd.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase(Locale.ROOT)
        .trim()
}

/**
 * Flujo guiado en 3 pasos simples para "Producto diferente":
 * Paso 1: Qué devuelve y cómo llegó
 * Paso 2: Qué producto(s) nuevo(s) se lleva (calcula diferencia en vivo)
 * Paso 3: Confirmar y ajustar diferencia si hay + animación real de manos y "¡Pum!"
 */
@Composable
fun PantallaCambioProductoDiferenteApple(
    venta: Venta,
    simboloMoneda: String,
    catalogo: List<MoldeProductos>,
    cargandoCatalogo: Boolean,
    permitirCambioMenorValor: Boolean = true,
    procesando: Boolean,
    errorMensaje: String?,
    diferenciaExito: com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository.ResultadoCambioProductoDiferente?,
    onBuscarCatalogo: (String) -> Unit,
    onConfirmar: (
        itemDevuelto: ItemVenta,
        cantidadDevuelta: Int,
        condicionEntrada: String,
        motivo: String,
        productosNuevos: List<ItemNuevoCambioUi>,
        metodoDiferencia: String,
        operationId: String
    ) -> Unit,
    onVolver: () -> Unit,
    onListo: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        if (catalogo.isEmpty() && !cargandoCatalogo) {
            onBuscarCatalogo("")
        }
    }

    val itemsCambiables = remember(venta.items) {
        venta.items.filter { it.cantidadDevolvible > 0 }
    }
    var itemDevuelto by remember(venta.id) { mutableStateOf(itemsCambiables.firstOrNull()) }
    var cantidadDevuelta by remember(venta.id, itemDevuelto) { mutableIntStateOf(1) }
    var condicionElegida by remember(venta.id) { mutableStateOf("") }

    var pasoActual by remember(venta.id) { mutableStateOf(PasoCambioDiferente.PASO_1_DEVUELVE) }

    var busqueda by remember(venta.id) { mutableStateOf("") }
    var seleccionados by remember(venta.id) { mutableStateOf<List<ItemNuevoCambioUi>>(emptyList()) }

    var metodoDiferencia by remember(venta.id) { mutableStateOf("") }
    var motivoElegido by remember(venta.id) { mutableStateOf("") }
    val operationId = remember(venta.id) { UUID.randomUUID().toString() }

    val catalogoFiltrado = remember(catalogo, busqueda) {
        val tokens = normalizarTextoBusquedaCambio(busqueda)
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) {
            catalogo
        } else {
            catalogo.filter { prod ->
                val texto = normalizarTextoBusquedaCambio(
                    listOf(
                        prod.nombre,
                        prod.codigo,
                        prod.categoriaNombre,
                        prod.productoBase.principioActivo,
                        prod.productoBase.laboratorio,
                        prod.productoBase.formaFarmaceutica,
                        prod.productoBase.concentracion,
                        prod.productoBase.concentracionUnidad,
                        prod.presentaciones.joinToString(" ") { it.nombre }
                    ).joinToString(" ")
                )
                tokens.all { texto.contains(it) }
            }
        }
    }

    val valorDevuelto = remember(itemDevuelto, cantidadDevuelta) {
        ((itemDevuelto?.precioUnitario ?: 0.0) * cantidadDevuelta * 100.0).let { kotlin.math.round(it) / 100.0 }
    }
    val valorNuevo = remember(seleccionados) {
        val suma = seleccionados.sumOf { it.presentacion.precioventa * it.cantidad }
        kotlin.math.round(suma * 100.0) / 100.0
    }
    val diferencia = remember(valorDevuelto, valorNuevo) {
        kotlin.math.round((valorNuevo - valorDevuelto) * 100.0) / 100.0
    }

    val pasoNum = when (pasoActual) {
        PasoCambioDiferente.PASO_1_DEVUELVE -> 1
        PasoCambioDiferente.PASO_2_ELIGE_NUEVO -> 2
        PasoCambioDiferente.PASO_3_CONFIRMA -> 3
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
                            if (diferenciaExito == null) {
                                when (pasoActual) {
                                    PasoCambioDiferente.PASO_3_CONFIRMA -> {
                                        metodoDiferencia = ""
                                        motivoElegido = ""
                                        pasoActual = PasoCambioDiferente.PASO_2_ELIGE_NUEVO
                                    }
                                    PasoCambioDiferente.PASO_2_ELIGE_NUEVO -> {
                                        condicionElegida = ""
                                        motivoElegido = ""
                                        pasoActual = PasoCambioDiferente.PASO_1_DEVUELVE
                                    }
                                    PasoCambioDiferente.PASO_1_DEVUELVE -> onVolver()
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
                        text = if (pasoActual == PasoCambioDiferente.PASO_1_DEVUELVE) "Volver" else "Paso anterior",
                        fontFamily = InterPremium,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoSecundario
                    )
                }

                if (diferenciaExito == null) {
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
                            color = Color(0xFF5856D6).copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "Producto diferente",
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF5856D6),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (procesando || diferenciaExito != null) {
                EscenaAnimadaCambioDiferente(
                    completado = diferenciaExito != null,
                    diferencia = diferenciaExito?.diferencia ?: diferencia,
                    numeroNotaCredito = diferenciaExito?.numeroNotaCredito.orEmpty(),
                    nuevoComprobanteNumero = diferenciaExito?.nuevoComprobanteNumero.orEmpty(),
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
                    label = "transicionCambioDif",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { paso ->
                    when (paso) {
                        PasoCambioDiferente.PASO_1_DEVUELVE -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 700.dp)
                                        .fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(20.dp)
                                ) {
                                    if (itemsCambiables.size > 1) {
                                        androidx.compose.foundation.lazy.LazyRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            contentPadding = PaddingValues(horizontal = 2.dp)
                                        ) {
                                            items(itemsCambiables.size, key = { idx -> "${itemsCambiables[idx].productoId}_${itemsCambiables[idx].presentacionId}" }) { idx ->
                                                val itItem = itemsCambiables[idx]
                                                val sel = itemDevuelto?.productoId == itItem.productoId &&
                                                    itemDevuelto?.presentacionId == itItem.presentacionId
                                                Surface(
                                                    onClick = { itemDevuelto = itItem },
                                                    shape = CircleShape,
                                                    color = if (sel) Color(0xFF5856D6) else EstiloApple.fondoPista,
                                                    border = BorderStroke(
                                                        0.6.dp,
                                                        if (sel) Color(0xFF5856D6) else EstiloApple.bordeTarjeta
                                                    ),
                                                    modifier = Modifier.widthIn(min = 110.dp, max = 230.dp)
                                                ) {
                                                    Text(
                                                        text = itItem.nombreProducto,
                                                        fontFamily = InterPremium,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (sel) Color.White else EstiloApple.textoTitulo,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    val itSel = itemDevuelto
                                    if (itSel != null) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = EstiloApple.fondoPista,
                                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .clip(RoundedCornerShape(11.dp))
                                                            .background(Color(0xFF5856D6).copy(alpha = 0.14f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = FeatherIcons.Package,
                                                            contentDescription = null,
                                                            tint = Color(0xFF5856D6),
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                    Column {
                                                        Text(
                                                            text = itSel.nombreProducto,
                                                            fontFamily = InterPremium,
                                                            fontSize = 16.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = EstiloApple.textoTitulo,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "Valor pagado: $simboloMoneda ${String.format(Locale.US, "%.2f", valorDevuelto)}",
                                                            fontFamily = InterPremium,
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = Color(0xFF5856D6),
                                                            style = TextStyle(fontFeatureSettings = "tnum")
                                                        )
                                                    }
                                                }

                                                if (itSel.cantidadDevolvible > 1) {
                                                    StepperCapsulaApple(
                                                        cantidad = cantidadDevuelta,
                                                        min = 1,
                                                        max = itSel.cantidadDevolvible,
                                                        colorAcento = Color(0xFF5856D6),
                                                        onChange = { cantidadDevuelta = it }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = "¿En qué estado viene el producto?",
                                        fontFamily = InterPremium,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EstiloApple.textoTitulo,
                                        textAlign = TextAlign.Center
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                                    ) {
                                        TarjetaEstadoSolida(
                                            icono = FeatherIcons.Shield,
                                            titulo = "Sellado, como nuevo",
                                            subtitulo = "Se puede volver a vender",
                                            color = EstiloApple.verde,
                                            onClick = {
                                                condicionElegida = CondicionDevolucion.APTA
                                                motivoElegido = ""
                                                pasoActual = PasoCambioDiferente.PASO_2_ELIGE_NUEVO
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        TarjetaEstadoSolida(
                                            icono = FeatherIcons.AlertTriangle,
                                            titulo = "Dañado o vencido",
                                            subtitulo = "No se puede volver a vender",
                                            color = EstiloApple.ambar,
                                            onClick = {
                                                condicionElegida = CondicionDevolucion.DANADA
                                                motivoElegido = ""
                                                pasoActual = PasoCambioDiferente.PASO_2_ELIGE_NUEVO
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        PasoCambioDiferente.PASO_2_ELIGE_NUEVO -> {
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
                                            text = "¿Qué producto(s) se lleva?",
                                            fontFamily = InterPremium,
                                            fontSize = 21.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EstiloApple.textoTitulo
                                        )

                                        if (!permitirCambioMenorValor && valorDevuelto > 0.0) {
                                            val progresoRaw = (valorNuevo / valorDevuelto).toFloat().coerceIn(0f, 1f)
                                            val progresoAnim by animateFloatAsState(
                                                targetValue = progresoRaw,
                                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                                                label = "progresoMetaCambio"
                                            )
                                            val metaCumplida = valorNuevo + 0.009 >= valorDevuelto
                                            val colorMeta = if (metaCumplida) EstiloApple.verde else EstiloApple.ambar
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (metaCumplida) EstiloApple.verde.copy(alpha = 0.12f) else EstiloApple.fondoPista,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (metaCumplida) EstiloApple.verde.copy(alpha = 0.55f) else EstiloApple.bordeTarjeta
                                                ),
                                                modifier = Modifier.widthIn(min = 195.dp, max = 250.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                        ) {
                                                            if (metaCumplida) {
                                                                Icon(
                                                                    imageVector = FeatherIcons.Check,
                                                                    contentDescription = null,
                                                                    tint = EstiloApple.verde,
                                                                    modifier = Modifier.size(13.dp)
                                                                )
                                                            }
                                                            Text(
                                                                text = if (metaCumplida) "Meta lista" else "Mínimo",
                                                                fontFamily = InterPremium,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (metaCumplida) EstiloApple.verde else EstiloApple.textoSecundario
                                                            )
                                                        }
                                                        Text(
                                                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", valorNuevo)} / ${String.format(Locale.US, "%.2f", valorDevuelto)}",
                                                            fontFamily = InterPremium,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (metaCumplida) EstiloApple.verde else EstiloApple.textoTitulo,
                                                            style = TextStyle(fontFeatureSettings = "tnum")
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(6.dp)
                                                            .clip(CircleShape)
                                                            .background(EstiloApple.bordeTarjeta.copy(alpha = 0.7f))
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth(progresoAnim)
                                                                .fillMaxHeight()
                                                                .clip(CircleShape)
                                                                .background(colorMeta)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Buscador Spotlight instantáneo (mayúsculas, minúsculas, presentación, código)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = EstiloApple.fondoPista,
                                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = FeatherIcons.Search,
                                                contentDescription = null,
                                                tint = EstiloApple.textoSecundario,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Box(modifier = Modifier.weight(1f)) {
                                                if (busqueda.isEmpty()) {
                                                    Text(
                                                        text = "Buscar producto, presentación o código...",
                                                        fontFamily = InterPremium,
                                                        fontSize = 13.5.sp,
                                                        color = EstiloApple.textoMuted
                                                    )
                                                }
                                                BasicTextFieldAutoAjustable(
                                                    value = busqueda,
                                                    onValueChange = { busqueda = it },
                                                    singleLine = true,
                                                    textStyle = TextStyle(
                                                        fontFamily = InterPremium,
                                                        fontSize = 13.5.sp,
                                                        color = EstiloApple.textoTitulo
                                                    ),
                                                    cursorBrush = SolidColor(EstiloApple.acento),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .vioraKeyboard(
                                                            idCampo = "cambio_dif_buscador",
                                                            etiqueta = "Buscar producto nuevo",
                                                            valorActual = busqueda,
                                                            modo = ModoTecladoViora.ALFANUMERICO,
                                                            placeholder = "Nombre, presentación o código...",
                                                            alCambiarValor = { busqueda = it }
                                                        )
                                                )
                                            }
                                            if (busqueda.isNotEmpty()) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(EstiloApple.bordeTarjeta)
                                                        .clickable { busqueda = "" },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(FeatherIcons.X, null, modifier = Modifier.size(12.dp), tint = EstiloApple.textoTitulo)
                                                }
                                            }
                                        }
                                    }

                                    // Lista limpia tipo Apple + flecha real solo si hay más abajo
                                    val listState = rememberLazyListState()
                                    val hayMasAbajo by remember { derivedStateOf { listState.canScrollForward } }
                                    val scopeScroll = rememberCoroutineScope()

                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        if (cargandoCatalogo && catalogo.isEmpty()) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                CargaApple(color = EstiloApple.acento, size = 28.dp, strokeWidth = 2.5.dp)
                                            }
                                        } else if (catalogoFiltrado.isEmpty()) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "No se encontraron productos disponibles",
                                                    fontFamily = InterPremium,
                                                    fontSize = 14.sp,
                                                    color = EstiloApple.textoSecundario
                                                )
                                            }
                                        } else {
                                            LazyColumn(
                                                state = listState,
                                                modifier = Modifier.fillMaxSize(),
                                                contentPadding = PaddingValues(bottom = 36.dp)
                                            ) {
                                                itemsIndexed(catalogoFiltrado, key = { _, it -> it.indice }) { index, prod ->
                                                    val presList = prod.presentaciones.filter { it.precioventa > 0.0 }
                                                    if (presList.isNotEmpty()) {
                                                        val seleccionadosProd = seleccionados.filter { it.producto.indice == prod.indice }
                                                        val tieneAlgoElegido = seleccionadosProd.isNotEmpty()
                                                        val stockTotal = prod.loteInfo.lotes.values.sumOf { it.cantidad }.toInt()

                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(14.dp))
                                                                .background(
                                                                    if (tieneAlgoElegido) Color(0xFF5856D6).copy(alpha = 0.06f)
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
                                                                            .background(
                                                                                if (tieneAlgoElegido) Color(0xFF5856D6)
                                                                                else EstiloApple.fondoPista
                                                                            ),
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = if (tieneAlgoElegido) FeatherIcons.Check else FeatherIcons.Package,
                                                                            contentDescription = null,
                                                                            tint = if (tieneAlgoElegido) Color.White else EstiloApple.textoSecundario,
                                                                            modifier = Modifier.size(16.dp)
                                                                        )
                                                                    }

                                                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                        Text(
                                                                            text = prod.nombre,
                                                                            fontFamily = InterPremium,
                                                                            fontSize = 14.5.sp,
                                                                            fontWeight = FontWeight.SemiBold,
                                                                            color = EstiloApple.textoTitulo,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                        val concLimpia = prod.productoBase.concentracion.trim().let { c ->
                                                                            val u = prod.productoBase.concentracionUnidad.trim()
                                                                            when {
                                                                                c.isBlank() -> ""
                                                                                u.isBlank() || c.endsWith(u, ignoreCase = true) -> c
                                                                                else -> "$c $u"
                                                                            }
                                                                        }
                                                                        val extraInfo = listOfNotNull(
                                                                            prod.productoBase.formaFarmaceutica.takeIf { it.isNotBlank() },
                                                                            concLimpia.takeIf { it.isNotBlank() }
                                                                        ).joinToString(" · ")
                                                                        Text(
                                                                            text = buildString {
                                                                                append("$stockTotal en tienda")
                                                                                if (extraInfo.isNotBlank()) append(" · $extraInfo")
                                                                                if (prod.requiereReceta) append(" · Receta")
                                                                            },
                                                                            fontFamily = InterPremium,
                                                                            fontSize = 12.sp,
                                                                            color = EstiloApple.textoSecundario,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                }

                                                                Spacer(Modifier.width(12.dp))

                                                                // Presentaciones a la derecha en la misma fila
                                                                Row(
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    if (tieneAlgoElegido && prod.requiereReceta) {
                                                                        val recetaOk = seleccionadosProd.all { it.recetaVerificada }
                                                                        Surface(
                                                                            onClick = {
                                                                                val nuevoVal = !recetaOk
                                                                                seleccionados = seleccionados.map { item ->
                                                                                    if (item.producto.indice == prod.indice) item.copy(recetaVerificada = nuevoVal) else item
                                                                                }
                                                                            },
                                                                            shape = CircleShape,
                                                                            color = if (recetaOk) EstiloApple.verde.copy(alpha = 0.14f) else EstiloApple.ambar.copy(alpha = 0.16f),
                                                                            border = BorderStroke(
                                                                                0.6.dp,
                                                                                if (recetaOk) EstiloApple.verde else EstiloApple.ambar
                                                                            )
                                                                        ) {
                                                                            Text(
                                                                                text = if (recetaOk) "Receta OK" else "Confirmar receta",
                                                                                fontFamily = InterPremium,
                                                                                fontSize = 11.5.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                color = if (recetaOk) EstiloApple.verde else EstiloApple.ambar,
                                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                                            )
                                                                        }
                                                                    }

                                                                    presList.take(2).forEach { pres ->
                                                                        val elegido = seleccionados.firstOrNull {
                                                                            it.producto.indice == prod.indice &&
                                                                                it.presentacion.presentacionId == pres.presentacionId
                                                                        }
                                                                        if (elegido == null) {
                                                                            Surface(
                                                                                onClick = {
                                                                                    seleccionados = seleccionados + ItemNuevoCambioUi(
                                                                                        producto = prod,
                                                                                        presentacion = pres,
                                                                                        cantidad = 1,
                                                                                        recetaVerificada = !prod.requiereReceta
                                                                                    )
                                                                                },
                                                                                shape = CircleShape,
                                                                                color = EstiloApple.fondoPista,
                                                                                border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta)
                                                                            ) {
                                                                                Text(
                                                                                    text = "${pres.nombre.ifBlank { "Und" }} · $simboloMoneda ${String.format(Locale.US, "%.2f", pres.precioventa)}",
                                                                                    fontFamily = InterPremium,
                                                                                    fontSize = 12.5.sp,
                                                                                    fontWeight = FontWeight.SemiBold,
                                                                                    color = EstiloApple.textoTitulo,
                                                                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                                                                )
                                                                            }
                                                                        } else {
                                                                            Surface(
                                                                                shape = CircleShape,
                                                                                color = Color(0xFF5856D6)
                                                                            ) {
                                                                                Row(
                                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                                                ) {
                                                                                    Text(
                                                                                        text = "$simboloMoneda ${String.format(Locale.US, "%.2f", pres.precioventa)}",
                                                                                        fontFamily = InterPremium,
                                                                                        fontSize = 12.sp,
                                                                                        fontWeight = FontWeight.SemiBold,
                                                                                        color = Color.White.copy(alpha = 0.9f),
                                                                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                                                                        modifier = Modifier.padding(start = 4.dp)
                                                                                    )
                                                                                    Surface(
                                                                                        onClick = {
                                                                                            seleccionados = if (elegido.cantidad <= 1) {
                                                                                                seleccionados.filterNot {
                                                                                                    it.producto.indice == prod.indice &&
                                                                                                        it.presentacion.presentacionId == pres.presentacionId
                                                                                                }
                                                                                            } else {
                                                                                                seleccionados.map {
                                                                                                    if (it.producto.indice == prod.indice &&
                                                                                                        it.presentacion.presentacionId == pres.presentacionId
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
                                                                                        text = "${elegido.cantidad}",
                                                                                        fontFamily = InterPremium,
                                                                                        fontSize = 13.sp,
                                                                                        fontWeight = FontWeight.Bold,
                                                                                        color = Color.White,
                                                                                        style = TextStyle(fontFeatureSettings = "tnum")
                                                                                    )
                                                                                    Surface(
                                                                                        onClick = {
                                                                                            seleccionados = seleccionados.map {
                                                                                                if (it.producto.indice == prod.indice &&
                                                                                                    it.presentacion.presentacionId == pres.presentacionId
                                                                                                ) it.copy(cantidad = (it.cantidad + 1).coerceAtMost(99)) else it
                                                                                            }
                                                                                        },
                                                                                        shape = CircleShape,
                                                                                        color = Color.White,
                                                                                        modifier = Modifier.size(24.dp)
                                                                                    ) {
                                                                                        Box(contentAlignment = Alignment.Center) {
                                                                                            Icon(FeatherIcons.Plus, null, modifier = Modifier.size(12.dp), tint = Color(0xFF5856D6))
                                                                                        }
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                            if (index < catalogoFiltrado.lastIndex) {
                                                                HorizontalDivider(
                                                                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f),
                                                                    thickness = 0.5.dp,
                                                                    modifier = Modifier.padding(horizontal = 10.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // Flecha real solo cuando hay más contenido debajo
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = hayMasAbajo,
                                                enter = fadeIn(tween(150)),
                                                exit = fadeOut(tween(150)),
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .padding(bottom = 6.dp)
                                            ) {
                                                Surface(
                                                    onClick = {
                                                        scopeScroll.launch {
                                                            listState.animateScrollBy(260f)
                                                        }
                                                    },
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
                                                        Icon(
                                                            imageVector = FeatherIcons.ChevronDown,
                                                            contentDescription = "Más productos abajo",
                                                            tint = EstiloApple.textoTitulo,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = "Más abajo",
                                                            fontFamily = InterPremium,
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = EstiloApple.textoTitulo
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Bandeja inferior viva con resumen y botón morado Continuar
                                    if (seleccionados.isNotEmpty()) {
                                        val faltanRecetas = seleccionados.any { it.producto.requiereReceta && !it.recetaVerificada }
                                        val bloqueadoPorMenorValor = !permitirCambioMenorValor && diferencia < -0.009
                                        val totalUnidades = seleccionados.sumOf { it.cantidad }
                                        val resumenProductos = if (seleccionados.size == 1) {
                                            val unico = seleccionados.first()
                                            "${unico.cantidad}× ${unico.producto.nombre} (${unico.presentacion.nombre})"
                                        } else {
                                            "${seleccionados.size} productos ($totalUnidades und) · $simboloMoneda ${String.format(Locale.US, "%.2f", valorNuevo)}"
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = EstiloApple.fondoPista,
                                            border = BorderStroke(0.8.dp, Color(0xFF5856D6).copy(alpha = 0.45f)),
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
                                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Text(
                                                        text = resumenProductos,
                                                        fontFamily = InterPremium,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = EstiloApple.textoTitulo,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (faltanRecetas) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = EstiloApple.ambar.copy(alpha = 0.16f)
                                                        ) {
                                                            Text(
                                                                text = "Falta confirmar receta en un producto",
                                                                fontFamily = InterPremium,
                                                                fontSize = 11.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = EstiloApple.ambar,
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                            )
                                                        }
                                                    } else if (bloqueadoPorMenorValor) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Text(
                                                                text = "FALTA PARA LA META",
                                                                fontFamily = InterPremium,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = EstiloApple.textoSecundario
                                                            )
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = EstiloApple.ambar.copy(alpha = 0.16f)
                                                            ) {
                                                                Text(
                                                                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", abs(diferencia))}",
                                                                    fontFamily = InterPremium,
                                                                    fontSize = 12.5.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = EstiloApple.ambar,
                                                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                                                )
                                                            }
                                                        }
                                                    } else {
                                                        val (etiquetaDiff, montoDiffTxt, colorDiff) = when {
                                                            diferencia > 0.009 -> Triple(
                                                                "EL CLIENTE PAGA DE MÁS",
                                                                "+ $simboloMoneda ${String.format(Locale.US, "%.2f", diferencia)}",
                                                                EstiloApple.acento
                                                            )
                                                            diferencia < -0.009 -> Triple(
                                                                "DEVUELVES AL CLIENTE",
                                                                "$simboloMoneda ${String.format(Locale.US, "%.2f", abs(diferencia))}",
                                                                EstiloApple.verde
                                                            )
                                                            else -> Triple(
                                                                "CAMBIO EXACTO",
                                                                "$simboloMoneda 0.00",
                                                                EstiloApple.textoSecundario
                                                            )
                                                        }
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Text(
                                                                text = etiquetaDiff,
                                                                fontFamily = InterPremium,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = EstiloApple.textoSecundario
                                                            )
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = colorDiff.copy(alpha = 0.14f)
                                                            ) {
                                                                Text(
                                                                    text = montoDiffTxt,
                                                                    fontFamily = InterPremium,
                                                                    fontSize = 12.5.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = colorDiff,
                                                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                Button(
                                                    onClick = {
                                                        metodoDiferencia = ""
                                                        pasoActual = PasoCambioDiferente.PASO_3_CONFIRMA
                                                    },
                                                    enabled = !faltanRecetas && !bloqueadoPorMenorValor,
                                                    shape = CircleShape,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = Color(0xFF5856D6),
                                                        contentColor = Color.White
                                                    ),
                                                    modifier = Modifier.height(42.dp)
                                                ) {
                                                    Text(
                                                        text = "Continuar",
                                                        fontFamily = InterPremium,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Icon(FeatherIcons.ArrowRight, null, modifier = Modifier.size(15.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        PasoCambioDiferente.PASO_3_CONFIRMA -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 720.dp)
                                        .fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    // Comparación ordenada: 2 tarjetas lado a lado con flecha →
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // Tarjeta Izquierda: DEVUELVE
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = EstiloApple.fondoPista,
                                            border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(16.dp),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = EstiloApple.bordeTarjeta.copy(alpha = 0.7f)
                                                    ) {
                                                        Text(
                                                            text = "DEVUELVE",
                                                            fontFamily = InterPremium,
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = EstiloApple.textoSecundario,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "${cantidadDevuelta}× ${itemDevuelto?.nombreProducto.orEmpty()}",
                                                            fontFamily = InterPremium,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = EstiloApple.textoTitulo,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(
                                                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", valorDevuelto)}",
                                                            fontFamily = InterPremium,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = EstiloApple.textoSecundario,
                                                            style = TextStyle(fontFeatureSettings = "tnum")
                                                        )
                                                    }
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    HorizontalDivider(
                                                        color = EstiloApple.bordeTarjeta.copy(alpha = 0.7f),
                                                        thickness = 0.6.dp,
                                                        modifier = Modifier.padding(top = 8.dp)
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "Total devuelve",
                                                            fontFamily = InterPremium,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            color = EstiloApple.textoSecundario
                                                        )
                                                        Text(
                                                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", valorDevuelto)}",
                                                            fontFamily = InterPremium,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = EstiloApple.textoTitulo,
                                                            style = TextStyle(fontFeatureSettings = "tnum")
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // Flecha central limpia (Antes → Después)
                                        Surface(
                                            shape = CircleShape,
                                            color = EstiloApple.fondoTarjeta,
                                            border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
                                            shadowElevation = 2.dp,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = FeatherIcons.ArrowRight,
                                                    contentDescription = null,
                                                    tint = Color(0xFF5856D6),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                        // Tarjeta Derecha: SE LLEVA
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = Color(0xFF5856D6).copy(alpha = 0.05f),
                                            border = BorderStroke(1.dp, Color(0xFF5856D6).copy(alpha = 0.28f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(16.dp),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color(0xFF5856D6).copy(alpha = 0.14f)
                                                    ) {
                                                        Text(
                                                            text = "SE LLEVA",
                                                            fontFamily = InterPremium,
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF5856D6),
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                    seleccionados.take(3).forEach { sel ->
                                                        val sub = sel.presentacion.precioventa * sel.cantidad
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "${sel.cantidad}× ${sel.producto.nombre}",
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
                                                    if (seleccionados.size > 3) {
                                                        Text(
                                                            text = "+${seleccionados.size - 3} producto(s) más",
                                                            fontFamily = InterPremium,
                                                            fontSize = 11.5.sp,
                                                            color = EstiloApple.textoSecundario
                                                        )
                                                    }
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    HorizontalDivider(
                                                        color = Color(0xFF5856D6).copy(alpha = 0.18f),
                                                        thickness = 0.6.dp,
                                                        modifier = Modifier.padding(top = 8.dp)
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "Total nuevo",
                                                            fontFamily = InterPremium,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            color = Color(0xFF5856D6)
                                                        )
                                                        Text(
                                                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", valorNuevo)}",
                                                            fontFamily = InterPremium,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF5856D6),
                                                            style = TextStyle(fontFeatureSettings = "tnum")
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Resultado limpio de la diferencia + medio de pago
                                    val hayDiferencia = abs(diferencia) > 0.009
                                    if (hayDiferencia) {
                                        val esCobro = diferencia > 0.0
                                        val colorCajaDiff = if (esCobro) EstiloApple.acento else EstiloApple.verde
                                        val opcionesPago = if (esCobro) {
                                            listOf("EFECTIVO" to "Efectivo", "YAPE" to "Yape", "PLIN" to "Plin", "TARJETA_POS" to "Tarjeta")
                                        } else {
                                            listOf("EFECTIVO" to "Efectivo", "YAPE" to "Yape", "PLIN" to "Plin")
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (esCobro) "Diferencia a cobrar al cliente" else "Diferencia a devolver al cliente",
                                                fontFamily = InterPremium,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EstiloApple.textoTitulo
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = colorCajaDiff
                                            ) {
                                                Text(
                                                    text = if (esCobro) {
                                                        "+ $simboloMoneda ${String.format(Locale.US, "%.2f", diferencia)}"
                                                    } else {
                                                        "- $simboloMoneda ${String.format(Locale.US, "%.2f", abs(diferencia))}"
                                                    },
                                                    fontFamily = InterPremium,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                                )
                                            }
                                        }

                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (esCobro) "¿Con qué paga la diferencia?" else "¿Cómo se le devuelve?",
                                                fontFamily = InterPremium,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = EstiloApple.textoSecundario
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                opcionesPago.forEach { (id, nombre) ->
                                                    val sel = metodoDiferencia == id
                                                    Surface(
                                                        onClick = { metodoDiferencia = id },
                                                        shape = CircleShape,
                                                        color = if (sel) Color(0xFF5856D6) else EstiloApple.fondoPista,
                                                        border = BorderStroke(
                                                            0.6.dp,
                                                            if (sel) Color(0xFF5856D6) else EstiloApple.bordeTarjeta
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
                                    } else {
                                        Surface(
                                            shape = CircleShape,
                                            color = EstiloApple.verde.copy(alpha = 0.12f),
                                            border = BorderStroke(0.6.dp, EstiloApple.verde.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "Sin diferencia de dinero · Cambio exacto",
                                                fontFamily = InterPremium,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EstiloApple.verde,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                            )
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

                                    val motivoAuto = if (condicionElegida == CondicionDevolucion.APTA) {
                                        "Cambio por preferencia del cliente"
                                    } else {
                                        "Cambio por producto dañado o vencido"
                                    }

                                    val puedeConfirmar = itemDevuelto != null &&
                                        seleccionados.isNotEmpty() &&
                                        (!hayDiferencia || metodoDiferencia.isNotBlank()) &&
                                        !procesando

                                    val textoBoton = when {
                                        diferencia > 0.009 -> "Cambiar y cobrar $simboloMoneda ${String.format(Locale.US, "%.2f", diferencia)}"
                                        diferencia < -0.009 -> "Cambiar y devolver $simboloMoneda ${String.format(Locale.US, "%.2f", abs(diferencia))}"
                                        else -> "Cambiar ahora"
                                    }

                                    Button(
                                        onClick = {
                                            val itD = itemDevuelto ?: return@Button
                                            onConfirmar(
                                                itD,
                                                cantidadDevuelta,
                                                condicionElegida,
                                                motivoAuto,
                                                seleccionados,
                                                metodoDiferencia,
                                                operationId
                                            )
                                        },
                                        enabled = puedeConfirmar,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF5856D6),
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Text(
                                            text = textoBoton,
                                            fontFamily = InterPremium,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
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
private fun StepperCapsulaApple(
    cantidad: Int,
    min: Int,
    max: Int,
    colorAcento: Color,
    onChange: (Int) -> Unit
) {
    Surface(
        shape = CircleShape,
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Surface(
                onClick = { if (cantidad > min) onChange(cantidad - 1) },
                enabled = cantidad > min,
                shape = CircleShape,
                color = EstiloApple.fondoPista,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(FeatherIcons.Minus, null, modifier = Modifier.size(14.dp), tint = EstiloApple.textoTitulo)
                }
            }
            Text(
                text = "$cantidad",
                fontFamily = InterPremium,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = EstiloApple.textoTitulo,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Surface(
                onClick = { if (cantidad < max) onChange(cantidad + 1) },
                enabled = cantidad < max,
                shape = CircleShape,
                color = colorAcento,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(FeatherIcons.Plus, null, modifier = Modifier.size(14.dp), tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun TarjetaEstadoSolida(
    icono: ImageVector,
    titulo: String,
    subtitulo: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val presionado by interactionSource.collectIsPressedAsState()
    val escala by animateFloatAsState(
        targetValue = if (presionado) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 450f),
        label = "escalaEstadoDif"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(22.dp),
        color = EstiloApple.fondoPista,
        border = BorderStroke(
            width = if (presionado) 1.5.dp else 0.8.dp,
            color = if (presionado) color else EstiloApple.bordeTarjeta
        ),
        shadowElevation = 0.dp,
        modifier = modifier
            .height(152.dp)
            .graphicsLayer {
                scaleX = escala
                scaleY = escala
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icono, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(titulo, fontFamily = InterPremium, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = EstiloApple.textoTitulo, textAlign = TextAlign.Center)
            Spacer(Modifier.height(3.dp))
            Text(subtitulo, fontFamily = InterPremium, fontSize = 12.sp, color = EstiloApple.textoSecundario, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun FichaMotivoGrande(
    icono: ImageVector,
    texto: String,
    seleccionado: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = if (seleccionado) Color(0xFF5856D6).copy(alpha = 0.14f) else EstiloApple.fondoPista,
        border = BorderStroke(
            width = if (seleccionado) 1.5.dp else 0.7.dp,
            color = if (seleccionado) Color(0xFF5856D6) else EstiloApple.bordeTarjeta
        ),
        modifier = modifier.height(74.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (seleccionado) Color(0xFF5856D6) else EstiloApple.fondoTarjeta),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = if (seleccionado) Color.White else EstiloApple.textoSecundario,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = texto,
                fontFamily = InterPremium,
                fontSize = 14.sp,
                fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.SemiBold,
                color = if (seleccionado) Color(0xFF5856D6) else EstiloApple.textoTitulo,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class ConfetiDiferente(
    val anguloRad: Float,
    val velocidad: Float,
    val radioDp: Float,
    val color: Color,
    val esRectangulo: Boolean
)

@Composable
private fun EscenaAnimadaCambioDiferente(
    completado: Boolean,
    diferencia: Double,
    numeroNotaCredito: String,
    nuevoComprobanteNumero: String,
    simboloMoneda: String,
    onListo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progresoEntrega = remember { Animatable(0f) }
    val progresoConfeti = remember { Animatable(0f) }
    val escalaPop = remember { Animatable(1f) }

    val transicion = rememberInfiniteTransition(label = "pulsoEntregaDif")
    val pulsoSuave by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulsoCajaDif"
    )

    val particulas = remember {
        val paleta = listOf(
            Color(0xFF34C759),
            Color(0xFF5856D6),
            Color(0xFFFFCC00),
            Color(0xFFFF3B30),
            Color(0xFF007AFF),
            Color(0xFF5AC8FA)
        )
        List(28) { idx ->
            val angulo = ((idx.toFloat() / 28f) * (2f * Math.PI.toFloat())) + ((idx % 3) * 0.11f)
            val vel = 0.58f + ((idx * 31) % 10) * 0.06f
            ConfetiDiferente(
                anguloRad = angulo,
                velocidad = vel,
                radioDp = if (idx % 2 == 0) 5f else 6.8f,
                color = paleta[idx % paleta.size],
                esRectangulo = idx % 3 == 0
            )
        }
    }

    LaunchedEffect(Unit) {
        progresoEntrega.animateTo(0.82f, tween(950, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(completado) {
        if (completado) {
            progresoEntrega.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
            escalaPop.animateTo(1.10f, tween(110))
            escalaPop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 360f))
            progresoConfeti.snapTo(0f)
            progresoConfeti.animateTo(1f, tween(950, easing = LinearEasing))
        }
    }

    val colorPielIzq = Color(0xFFF3C6A5)
    val colorPielDer = Color(0xFFEBB894)
    val colorMangaIzq = Color(0xFF5856D6)
    val colorMangaDer = Color(0xFF34C759)
    val colorEstante = Color(0xFFE5E7EB)
    val colorEstanteMarco = Color(0xFFCBD5E1)
    val colorVerde = EstiloApple.verde

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(460.dp)
                .height(250.dp)
                .graphicsLayer {
                    scaleX = escalaPop.value
                    scaleY = escalaPop.value
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val p = progresoEntrega.value
                val cy = h * 0.56f

                // Fase 1 (0..0.42): revisa estante y saca varios productos
                // Fase 2 (0.42..1.0): entrega varios productos (→) y cliente entrega el suyo (←)
                val faseShelf = (p / 0.42f).coerceIn(0f, 1f)
                val faseSwap = ((p - 0.42f) / 0.58f).coerceIn(0f, 1f)

                if (completado && progresoConfeti.value in 0.01f..0.95f) {
                    val cp = progresoConfeti.value
                    drawCircle(
                        color = colorVerde.copy(alpha = (1f - cp) * 0.35f),
                        radius = (36.dp.toPx() + cp * 105.dp.toPx()),
                        center = Offset(w * 0.56f, cy - 8.dp.toPx()),
                        style = Stroke(width = 4.dp.toPx())
                    )
                }

                // ── ESTANTE DE INVENTARIO (Izquierda) ──
                val shelfX = 14.dp.toPx()
                val shelfY = h * 0.16f
                val shelfW = 86.dp.toPx()
                val shelfH = 148.dp.toPx()
                drawRoundRect(
                    color = colorEstante.copy(alpha = 0.55f),
                    topLeft = Offset(shelfX, shelfY),
                    size = Size(shelfW, shelfH),
                    cornerRadius = CornerRadius(12.dp.toPx())
                )
                drawRoundRect(
                    color = colorEstanteMarco,
                    topLeft = Offset(shelfX, shelfY),
                    size = Size(shelfW, shelfH),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(width = 1.4.dp.toPx())
                )
                // 3 repisas del estante
                for (rowIdx in 1..2) {
                    val ry = shelfY + (shelfH / 3f) * rowIdx
                    drawLine(
                        color = colorEstanteMarco,
                        start = Offset(shelfX + 6.dp.toPx(), ry),
                        end = Offset(shelfX + shelfW - 6.dp.toPx(), ry),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                // Cajas decorativas fijas en el estante
                val decorColors = listOf(Color(0xFF007AFF), Color(0xFF5AC8FA), Color(0xFF34C759), Color(0xFFFF9500))
                drawRoundRect(color = decorColors[0], topLeft = Offset(shelfX + 10.dp.toPx(), shelfY + 14.dp.toPx()), size = Size(20.dp.toPx(), 26.dp.toPx()), cornerRadius = CornerRadius(4.dp.toPx()))
                drawRoundRect(color = decorColors[1], topLeft = Offset(shelfX + 35.dp.toPx(), shelfY + 18.dp.toPx()), size = Size(18.dp.toPx(), 22.dp.toPx()), cornerRadius = CornerRadius(4.dp.toPx()))
                drawRoundRect(color = decorColors[2], topLeft = Offset(shelfX + 12.dp.toPx(), shelfY + 62.dp.toPx()), size = Size(22.dp.toPx(), 28.dp.toPx()), cornerRadius = CornerRadius(4.dp.toPx()))
                drawRoundRect(color = decorColors[3], topLeft = Offset(shelfX + 12.dp.toPx(), shelfY + 114.dp.toPx()), size = Size(26.dp.toPx(), 24.dp.toPx()), cornerRadius = CornerRadius(4.dp.toPx()))

                // Lupa/destello revisando el estante durante Fase 1
                if (faseShelf < 0.98f) {
                    val scanY = shelfY + 26.dp.toPx() + (kotlin.math.sin(faseShelf * Math.PI.toFloat() * 2f) * 30.dp.toPx() + 30.dp.toPx()) * 0.6f
                    val scanCx = shelfX + shelfW * 0.65f
                    drawCircle(
                        color = colorMangaIzq.copy(alpha = (1f - faseShelf) * 0.25f),
                        radius = 18.dp.toPx(),
                        center = Offset(scanCx, scanY)
                    )
                    drawCircle(
                        color = colorMangaIzq.copy(alpha = 1f - faseShelf),
                        radius = 13.dp.toPx(),
                        center = Offset(scanCx, scanY),
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }

                // ── MANO FARMACIA (Izquierda, morada) ──
                val izqReach = if (faseSwap == 0f) {
                    shelfX + shelfW - 6.dp.toPx() + faseShelf * 32.dp.toPx()
                } else {
                    shelfX + shelfW + 26.dp.toPx() + faseSwap * (w * 0.22f)
                }
                val palmaIzqY = cy - 4.dp.toPx()
                drawRoundRect(
                    color = colorMangaIzq,
                    topLeft = Offset(shelfX + shelfW * 0.45f, palmaIzqY - 14.dp.toPx()),
                    size = Size((izqReach - (shelfX + shelfW * 0.45f)).coerceAtLeast(24.dp.toPx()), 28.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx())
                )
                drawRoundRect(
                    color = colorPielIzq,
                    topLeft = Offset(izqReach - 8.dp.toPx(), palmaIzqY - 12.dp.toPx()),
                    size = Size(40.dp.toPx(), 24.dp.toPx()),
                    cornerRadius = CornerRadius(12.dp.toPx())
                )

                // ── MANO CLIENTE (Derecha, verde) ──
                val derReach = (w * 0.92f) - faseSwap * (w * 0.20f)
                val palmaDerY = cy + 16.dp.toPx()
                drawRoundRect(
                    color = colorMangaDer,
                    topLeft = Offset(derReach, palmaDerY - 14.dp.toPx()),
                    size = Size(w - derReach + 20.dp.toPx(), 28.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx())
                )
                drawRoundRect(
                    color = colorPielDer,
                    topLeft = Offset(derReach - 32.dp.toPx(), palmaDerY - 12.dp.toPx()),
                    size = Size(40.dp.toPx(), 24.dp.toPx()),
                    cornerRadius = CornerRadius(12.dp.toPx())
                )

                // ── VARIOS PRODUCTOS NUEVOS (Estante -> Mano Izq -> Cliente Der, arco superior →) ──
                val originX = shelfX + shelfW - 14.dp.toPx()
                val originY = shelfY + 66.dp.toPx()
                val midX = izqReach + 24.dp.toPx()
                val midY = palmaIzqY - 26.dp.toPx()
                val destDerX = derReach - 18.dp.toPx()
                val destDerY = palmaDerY - 30.dp.toPx()

                val grupoX = if (faseSwap == 0f) {
                    originX + (midX - originX) * faseShelf
                } else {
                    midX + (destDerX - midX) * faseSwap
                }
                val arcoTopY = if (faseSwap == 0f) 0f else -kotlin.math.sin(faseSwap * Math.PI.toFloat()) * 26.dp.toPx()
                val bounceLive = if (completado) 0f else (pulsoSuave * -3.dp.toPx())
                val grupoY = (if (faseSwap == 0f) originY + (midY - originY) * faseShelf else midY + (destDerY - midY) * faseSwap) + arcoTopY + bounceLive

                // Producto 1 (caja morada/blanca)
                drawRoundRect(color = Color.White, topLeft = Offset(grupoX - 24.dp.toPx(), grupoY - 14.dp.toPx()), size = Size(30.dp.toPx(), 26.dp.toPx()), cornerRadius = CornerRadius(6.dp.toPx()))
                drawRoundRect(color = colorMangaIzq, topLeft = Offset(grupoX - 24.dp.toPx(), grupoY), size = Size(30.dp.toPx(), 12.dp.toPx()), cornerRadius = CornerRadius(5.dp.toPx()))
                drawRoundRect(color = Color(0xFFD1D5DB), topLeft = Offset(grupoX - 24.dp.toPx(), grupoY - 14.dp.toPx()), size = Size(30.dp.toPx(), 26.dp.toPx()), cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(width = 1.dp.toPx()))

                // Producto 2 (caja azul/blanca al lado)
                drawRoundRect(color = Color.White, topLeft = Offset(grupoX + 8.dp.toPx(), grupoY - 10.dp.toPx()), size = Size(26.dp.toPx(), 22.dp.toPx()), cornerRadius = CornerRadius(6.dp.toPx()))
                drawRoundRect(color = Color(0xFF007AFF), topLeft = Offset(grupoX + 8.dp.toPx(), grupoY + 1.dp.toPx()), size = Size(26.dp.toPx(), 11.dp.toPx()), cornerRadius = CornerRadius(5.dp.toPx()))
                drawRoundRect(color = Color(0xFFD1D5DB), topLeft = Offset(grupoX + 8.dp.toPx(), grupoY - 10.dp.toPx()), size = Size(26.dp.toPx(), 22.dp.toPx()), cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(width = 1.dp.toPx()))

                // Producto 3 (frasquito verde arriba)
                drawRoundRect(color = Color(0xFF34C759), topLeft = Offset(grupoX - 6.dp.toPx(), grupoY - 30.dp.toPx()), size = Size(16.dp.toPx(), 20.dp.toPx()), cornerRadius = CornerRadius(5.dp.toPx()))
                drawRoundRect(color = Color.White, topLeft = Offset(grupoX - 3.dp.toPx(), grupoY - 34.dp.toPx()), size = Size(10.dp.toPx(), 5.dp.toPx()), cornerRadius = CornerRadius(2.dp.toPx()))

                // ── PRODUCTO DEVUELTO DEL CLIENTE (Cliente Der -> Farmacia Izq, arco inferior ←) ──
                val devStartX = derReach - 16.dp.toPx()
                val devEndX = izqReach + 12.dp.toPx()
                val devX = devStartX + (devEndX - devStartX) * faseSwap
                val arcoLowY = kotlin.math.sin(faseSwap * Math.PI.toFloat()) * 22.dp.toPx()
                val devY = (palmaDerY + 18.dp.toPx()) + arcoLowY

                drawRoundRect(color = Color.White, topLeft = Offset(devX - 16.dp.toPx(), devY - 12.dp.toPx()), size = Size(32.dp.toPx(), 24.dp.toPx()), cornerRadius = CornerRadius(6.dp.toPx()))
                drawRoundRect(color = EstiloApple.ambar, topLeft = Offset(devX - 16.dp.toPx(), devY), size = Size(32.dp.toPx(), 12.dp.toPx()), cornerRadius = CornerRadius(5.dp.toPx()))
                drawRoundRect(color = Color(0xFFD1D5DB), topLeft = Offset(devX - 16.dp.toPx(), devY - 12.dp.toPx()), size = Size(32.dp.toPx(), 24.dp.toPx()), cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(width = 1.dp.toPx()))

                // ── CLIENTE FELIZ AL FINALIZAR (Derecha) ──
                if (completado) {
                    val faceCx = w - 34.dp.toPx()
                    val faceCy = palmaDerY - 46.dp.toPx()
                    val faceR = 22.dp.toPx()
                    drawCircle(
                        color = colorMangaDer.copy(alpha = 0.16f),
                        radius = faceR + 5.dp.toPx(),
                        center = Offset(faceCx, faceCy)
                    )
                    drawCircle(
                        color = colorMangaDer,
                        radius = faceR,
                        center = Offset(faceCx, faceCy)
                    )
                    // Ojitos felices
                    drawCircle(color = Color.White, radius = 2.6.dp.toPx(), center = Offset(faceCx - 7.dp.toPx(), faceCy - 4.dp.toPx()))
                    drawCircle(color = Color.White, radius = 2.6.dp.toPx(), center = Offset(faceCx + 7.dp.toPx(), faceCy - 4.dp.toPx()))
                    // Sonrisa amplia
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

                // ── CONFETI "¡PUM!" ──
                if (completado && progresoConfeti.value in 0.01f..0.99f) {
                    val cp = progresoConfeti.value
                    val centro = Offset(w * 0.56f, cy - 8.dp.toPx())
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
            text = if (completado) "¡Cambio listo!" else "Cambiando tu producto...",
            fontFamily = InterPremium,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = EstiloApple.textoTitulo
        )

        Spacer(Modifier.height(8.dp))

        val detalleExito = when {
            diferencia > 0.009 -> "Diferencia cobrada: $simboloMoneda ${String.format(Locale.US, "%.2f", diferencia)}"
            diferencia < -0.009 -> "Diferencia devuelta: $simboloMoneda ${String.format(Locale.US, "%.2f", abs(diferencia))}"
            else -> "No se cobró ni devolvió dinero."
        }
        val docsFiscalesTxt = listOfNotNull(
            numeroNotaCredito.takeIf { it.isNotBlank() }?.let { "NC $it" },
            nuevoComprobanteNumero.takeIf { it.isNotBlank() }?.let { "Nuevo comprobante $it" }
        ).joinToString(" · ")
        Text(
            text = if (completado) {
                buildString {
                    append("Ya puedes entregar el producto nuevo.\n$detalleExito")
                    if (docsFiscalesTxt.isNotBlank()) append("\n$docsFiscalesTxt")
                }
            } else {
                "Registrando el cambio, inventario y comprobantes..."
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
