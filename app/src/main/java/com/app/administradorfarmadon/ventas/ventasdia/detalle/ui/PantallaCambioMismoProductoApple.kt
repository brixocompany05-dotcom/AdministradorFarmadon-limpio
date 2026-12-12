package com.app.administradorfarmadon.ventas.ventasdia.detalle.ui

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.Check
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Clock
import compose.icons.feathericons.HelpCircle
import compose.icons.feathericons.Minus
import compose.icons.feathericons.Package
import compose.icons.feathericons.Plus
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.Shield
import java.util.UUID

private enum class PasoCambioIgual {
    ESTADO_PRODUCTO,
    MOTIVO_CAMBIO
}

/**
 * Flujo guiado tipo juego para "Mismo producto (1 a 1 · S/ 0.00)":
 * - Sin palabras técnicas (cero "lotes sanos", cero "merma").
 * - Una sola pregunta clara a la vez, con avance automático y espacio cómodo en tablet.
 */
@Composable
fun PantallaCambioMismoProductoApple(
    venta: Venta,
    simboloMoneda: String,
    disponibilidadPorItem: Map<String, Int>,
    cargandoDisponibilidad: Boolean,
    procesando: Boolean,
    errorMensaje: String?,
    loteSalidaExito: String?,
    onConfirmar: (item: ItemVenta, cantidad: Int, condicion: String, motivo: String, operationId: String) -> Unit,
    onVolver: () -> Unit,
    onListo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val itemsCambiables = remember(venta.items) {
        venta.items.filter { it.cantidadDevolvible > 0 }
    }
    var itemElegido by remember(venta.id) {
        mutableStateOf(itemsCambiables.firstOrNull())
    }
    val claveItem = itemElegido?.let { "${it.productoId}_${it.presentacionId}" }.orEmpty()
    val maxDisponible = disponibilidadPorItem[claveItem] ?: 0
    val maxPermitido = minOf(itemElegido?.cantidadDevolvible ?: 0, maxDisponible)

    var cantidad by remember(venta.id, claveItem) { mutableIntStateOf(1) }
    LaunchedEffect(maxPermitido) {
        if (maxPermitido > 0 && cantidad > maxPermitido) cantidad = maxPermitido
        if (maxPermitido > 0 && cantidad < 1) cantidad = 1
    }

    var pasoActual by remember(venta.id, claveItem) { mutableStateOf(PasoCambioIgual.ESTADO_PRODUCTO) }
    var condicionElegida by remember(venta.id, claveItem) { mutableStateOf("") }
    var motivoElegido by remember(venta.id, claveItem) { mutableStateOf("") }
    val operationId = remember(venta.id, claveItem) { UUID.randomUUID().toString() }

    Surface(
        color = EstiloApple.fondoTarjeta,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 20.dp)
        ) {
            // Cabecera limpia con botón Volver y progreso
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
                            if (loteSalidaExito == null && pasoActual == PasoCambioIgual.MOTIVO_CAMBIO) {
                                condicionElegida = ""
                                motivoElegido = ""
                                pasoActual = PasoCambioIgual.ESTADO_PRODUCTO
                            } else {
                                onVolver()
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
                        text = if (loteSalidaExito == null && pasoActual == PasoCambioIgual.MOTIVO_CAMBIO) {
                            "Paso anterior"
                        } else {
                            "Volver"
                        },
                        fontFamily = InterPremium,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoSecundario
                    )
                }

                if (loteSalidaExito == null) {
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
                                text = if (pasoActual == PasoCambioIgual.ESTADO_PRODUCTO) "Paso 1 de 2" else "Paso 2 de 2",
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.textoSecundario,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = EstiloApple.acento.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "Mismo producto",
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.acento,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (procesando || loteSalidaExito != null) {
                EscenaAnimadaCambioManos(
                    completado = loteSalidaExito != null,
                    onListo = onListo,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {
                // Cuerpo guiado con transición limpia entre Paso 1 y Paso 2
                AnimatedContent(
                    targetState = pasoActual,
                    transitionSpec = {
                        val avanza = targetState == PasoCambioIgual.MOTIVO_CAMBIO
                        if (avanza) {
                            (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180)))
                                .togetherWith(slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(140)))
                        } else {
                            (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(180)))
                                .togetherWith(slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(140)))
                        }
                    },
                    label = "transicionCambioIgual",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { paso ->
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (paso == PasoCambioIgual.ESTADO_PRODUCTO) {
                            // ── PASO 1: PRODUCTO + DISPONIBILIDAD + ESTADO EN QUE LLEGA ──
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 700.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(22.dp)
                            ) {
                                // Selector rápido si la boleta tiene varios productos
                                if (itemsCambiables.size > 1) {
                                    androidx.compose.foundation.lazy.LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(horizontal = 2.dp)
                                    ) {
                                        items(itemsCambiables.size, key = { idx -> "${itemsCambiables[idx].productoId}_${itemsCambiables[idx].presentacionId}" }) { idx ->
                                            val itItem = itemsCambiables[idx]
                                            val k = "${itItem.productoId}_${itItem.presentacionId}"
                                            val sel = claveItem == k
                                            Surface(
                                                onClick = { if (!procesando) itemElegido = itItem },
                                                shape = CircleShape,
                                                color = if (sel) EstiloApple.acento else EstiloApple.fondoPista,
                                                border = BorderStroke(
                                                    0.6.dp,
                                                    if (sel) EstiloApple.acento else EstiloApple.bordeTarjeta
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

                                // Tarjeta limpia del producto + disponibilidad humana
                                val itemActual = itemElegido
                                if (itemActual != null) {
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
                                                        .background(EstiloApple.acento.copy(alpha = 0.14f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = FeatherIcons.Package,
                                                        contentDescription = null,
                                                        tint = EstiloApple.acento,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = itemActual.nombreProducto,
                                                        fontFamily = InterPremium,
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = EstiloApple.textoTitulo,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (cargandoDisponibilidad) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            CargaApple(color = EstiloApple.acento, size = 13.dp, strokeWidth = 2.dp)
                                                            Text(
                                                                text = "Revisando si hay otro en tienda...",
                                                                fontFamily = InterPremium,
                                                                fontSize = 12.5.sp,
                                                                color = EstiloApple.textoSecundario
                                                            )
                                                        }
                                                    } else if (maxPermitido > 0) {
                                                        val unidadTexto = if (maxDisponible == 1) "1 disponible" else "$maxDisponible disponibles"
                                                        Text(
                                                            text = "En inventario: $unidadTexto para cambiar",
                                                            fontFamily = InterPremium,
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = EstiloApple.verde
                                                        )
                                                    } else {
                                                        Text(
                                                            text = "Sin stock en inventario para cambiar",
                                                            fontFamily = InterPremium,
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = EstiloApple.rojo
                                                        )
                                                    }
                                                }
                                            }

                                            if (maxPermitido > 1) {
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
                                                            onClick = { if (cantidad > 1) cantidad-- },
                                                            enabled = cantidad > 1 && !procesando,
                                                            shape = CircleShape,
                                                            color = EstiloApple.fondoPista,
                                                            modifier = Modifier.size(30.dp)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(FeatherIcons.Minus, null, modifier = Modifier.size(14.dp), tint = EstiloApple.textoTitulo)
                                                            }
                                                        }
                                                        Text(
                                                            text = "$cantidad",
                                                            fontFamily = InterPremium,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = EstiloApple.textoTitulo,
                                                            style = TextStyle(fontFeatureSettings = "tnum")
                                                        )
                                                        Surface(
                                                            onClick = { if (cantidad < maxPermitido) cantidad++ },
                                                            enabled = cantidad < maxPermitido && !procesando,
                                                            shape = CircleShape,
                                                            color = EstiloApple.acento,
                                                            modifier = Modifier.size(30.dp)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(FeatherIcons.Plus, null, modifier = Modifier.size(14.dp), tint = Color.White)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Pregunta grande y clara
                                Text(
                                    text = "¿En qué estado viene el producto?",
                                    fontFamily = InterPremium,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.textoTitulo,
                                    textAlign = TextAlign.Center
                                )

                                val puedeElegir = !cargandoDisponibilidad && maxPermitido > 0 && !procesando
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    TarjetaEstadoProducto(
                                        icono = FeatherIcons.Shield,
                                        titulo = "Sellado, como nuevo",
                                        subtitulo = "Se puede volver a vender",
                                        color = EstiloApple.verde,
                                        enabled = puedeElegir,
                                        seleccionado = condicionElegida == CondicionDevolucion.APTA,
                                        onClick = {
                                            if (condicionElegida != CondicionDevolucion.APTA) {
                                                motivoElegido = ""
                                            }
                                            condicionElegida = CondicionDevolucion.APTA
                                            pasoActual = PasoCambioIgual.MOTIVO_CAMBIO
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    TarjetaEstadoProducto(
                                        icono = FeatherIcons.AlertTriangle,
                                        titulo = "Dañado o vencido",
                                        subtitulo = "No se puede volver a vender",
                                        color = EstiloApple.ambar,
                                        enabled = puedeElegir,
                                        seleccionado = condicionElegida == CondicionDevolucion.DANADA,
                                        onClick = {
                                            if (condicionElegida != CondicionDevolucion.DANADA) {
                                                motivoElegido = ""
                                            }
                                            condicionElegida = CondicionDevolucion.DANADA
                                            pasoActual = PasoCambioIgual.MOTIVO_CAMBIO
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        } else {
                            // ── PASO 2: MOTIVO + CONFIRMAR CAMBIO ──
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 640.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                val estadoTexto = if (condicionElegida == CondicionDevolucion.APTA) {
                                    "Sellado, como nuevo"
                                } else {
                                    "Dañado o vencido"
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = EstiloApple.fondoPista,
                                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                                ) {
                                    Text(
                                        text = "${itemElegido?.nombreProducto.orEmpty()} · $estadoTexto",
                                        fontFamily = InterPremium,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EstiloApple.textoSecundario,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }

                                Text(
                                    text = "¿Por qué se cambia?",
                                    fontFamily = InterPremium,
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.textoTitulo,
                                    textAlign = TextAlign.Center
                                )

                                // Solo los motivos lógicos según lo que eligió en el Paso 1
                                val esApto = condicionElegida == CondicionDevolucion.APTA
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    if (esApto) {
                                        FichaMotivoGrande(
                                            icono = FeatherIcons.RefreshCw,
                                            texto = "Error al entregar",
                                            seleccionado = motivoElegido == "Error al entregar",
                                            enabled = !procesando,
                                            onClick = { motivoElegido = "Error al entregar" },
                                            modifier = Modifier.weight(1f)
                                        )
                                        FichaMotivoGrande(
                                            icono = FeatherIcons.HelpCircle,
                                            texto = "Cambio simple (sellado)",
                                            seleccionado = motivoElegido == "Cambio simple (sellado)",
                                            enabled = !procesando,
                                            onClick = { motivoElegido = "Cambio simple (sellado)" },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        FichaMotivoGrande(
                                            icono = FeatherIcons.AlertCircle,
                                            texto = "Envase roto o golpeado",
                                            seleccionado = motivoElegido == "Envase roto o golpeado",
                                            enabled = !procesando,
                                            onClick = { motivoElegido = "Envase roto o golpeado" },
                                            modifier = Modifier.weight(1f)
                                        )
                                        FichaMotivoGrande(
                                            icono = FeatherIcons.Clock,
                                            texto = "Producto vencido",
                                            seleccionado = motivoElegido == "Producto vencido",
                                            enabled = !procesando,
                                            onClick = { motivoElegido = "Producto vencido" },
                                            modifier = Modifier.weight(1f)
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
                                            fontWeight = FontWeight.Medium,
                                            color = EstiloApple.rojo,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }

                                val puedeConfirmar = itemElegido != null &&
                                    maxPermitido > 0 &&
                                    cantidad in 1..maxPermitido &&
                                    condicionElegida.isNotBlank() &&
                                    motivoElegido.isNotBlank() &&
                                    !procesando

                                Button(
                                    onClick = {
                                        val itSel = itemElegido ?: return@Button
                                        onConfirmar(itSel, cantidad, condicionElegida, motivoElegido, operationId)
                                    },
                                    enabled = puedeConfirmar,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EstiloApple.acento,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    if (procesando) {
                                        CargaApple(color = Color.White, size = 18.dp, strokeWidth = 2.2.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "Cambiando...",
                                            fontFamily = InterPremium,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Text(
                                            text = "Cambiar ahora",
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
private fun TarjetaEstadoProducto(
    icono: ImageVector,
    titulo: String,
    subtitulo: String,
    color: Color,
    enabled: Boolean,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val presionado by interactionSource.collectIsPressedAsState()
    val escala by animateFloatAsState(
        targetValue = if (presionado) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 450f),
        label = "escalaEstado"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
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
                alpha = if (enabled) 1f else 0.5f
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
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = titulo,
                fontFamily = InterPremium,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = EstiloApple.textoTitulo,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitulo,
                fontFamily = InterPremium,
                fontSize = 12.sp,
                color = EstiloApple.textoSecundario,
                textAlign = TextAlign.Center
            )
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
        color = if (seleccionado) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista,
        border = BorderStroke(
            width = if (seleccionado) 1.5.dp else 0.7.dp,
            color = if (seleccionado) EstiloApple.acento else EstiloApple.bordeTarjeta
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
                    .background(if (seleccionado) EstiloApple.acento else EstiloApple.fondoTarjeta),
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
                color = if (seleccionado) EstiloApple.acento else EstiloApple.textoTitulo,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class ConfetiCambio(
    val anguloRad: Float,
    val velocidad: Float,
    val radioDp: Float,
    val color: Color,
    val esRectangulo: Boolean
)

/**
 * Escena animada real (sin marco de foto):
 * - La mano izquierda se acerca entregando la caja de farmacia en un arco suave.
 * - La mano derecha se acerca a recibirla.
 * - Al completarse, "¡Pum!" con onda verde, check feliz y confeti de colores.
 */
@Composable
private fun EscenaAnimadaCambioManos(
    completado: Boolean,
    onListo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progresoEntrega = remember { Animatable(0f) }
    val progresoConfeti = remember { Animatable(0f) }
    val escalaPop = remember { Animatable(1f) }

    val transicion = rememberInfiniteTransition(label = "pulsoEntrega")
    val pulsoSuave by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulsoCaja"
    )

    val particulas = remember {
        val paleta = listOf(
            Color(0xFF34C759),
            Color(0xFF007AFF),
            Color(0xFFFFCC00),
            Color(0xFFFF3B30),
            Color(0xFFAF52DE),
            Color(0xFF5AC8FA)
        )
        List(28) { idx ->
            val angulo = ((idx.toFloat() / 28f) * (2f * Math.PI.toFloat())) + ((idx % 3) * 0.11f)
            val vel = 0.58f + ((idx * 31) % 10) * 0.06f
            ConfetiCambio(
                anguloRad = angulo,
                velocidad = vel,
                radioDp = if (idx % 2 == 0) 5f else 6.8f,
                color = paleta[idx % paleta.size],
                esRectangulo = idx % 3 == 0
            )
        }
    }

    LaunchedEffect(Unit) {
        progresoEntrega.animateTo(0.72f, tween(550, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(completado) {
        if (completado) {
            progresoEntrega.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
            escalaPop.animateTo(1.12f, tween(110))
            escalaPop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 360f))
            progresoConfeti.snapTo(0f)
            progresoConfeti.animateTo(1f, tween(950, easing = LinearEasing))
        }
    }

    val colorPielIzq = Color(0xFFF3C6A5)
    val colorPielIzqSombra = Color(0xFFE0AB85)
    val colorPielDer = Color(0xFFEBB894)
    val colorPielDerSombra = Color(0xFFD69C75)
    val colorMangaIzq = Color(0xFF007AFF)
    val colorMangaDer = Color(0xFF34C759)
    val colorCajaTop = Color(0xFFFFFFFF)
    val colorCajaBase = Color(0xFF0A84FF)
    val colorCajaBorde = Color(0xFFD1D5DB)
    val colorVerde = EstiloApple.verde

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(380.dp)
                .height(230.dp)
                .graphicsLayer {
                    scaleX = escalaPop.value
                    scaleY = escalaPop.value
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val p = progresoEntrega.value
                val cy = h * 0.54f

                // Onda expansiva verde al hacer "¡Pum!"
                if (completado && progresoConfeti.value in 0.01f..0.95f) {
                    val cp = progresoConfeti.value
                    drawCircle(
                        color = colorVerde.copy(alpha = (1f - cp) * 0.35f),
                        radius = (34.dp.toPx() + cp * 95.dp.toPx()),
                        center = Offset(w * 0.5f, cy - 10.dp.toPx()),
                        style = Stroke(width = 4.dp.toPx())
                    )
                }

                // ── MANO IZQUIERDA (entrega desde la izquierda) ──
                val izqReach = (w * 0.10f) + p * (w * 0.21f)
                val palmaIzqX = izqReach
                val palmaIzqY = cy + 6.dp.toPx()
                // Manga / antebrazo izquierdo
                drawRoundRect(
                    color = colorMangaIzq,
                    topLeft = Offset(-20.dp.toPx(), palmaIzqY - 16.dp.toPx()),
                    size = Size(palmaIzqX + 20.dp.toPx(), 34.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx())
                )
                // Mano izquierda
                drawRoundRect(
                    color = colorPielIzq,
                    topLeft = Offset(palmaIzqX - 10.dp.toPx(), palmaIzqY - 14.dp.toPx()),
                    size = Size(48.dp.toPx(), 28.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx())
                )
                // Dedos izquierdos sosteniendo
                drawRoundRect(
                    color = colorPielIzqSombra,
                    topLeft = Offset(palmaIzqX + 22.dp.toPx(), palmaIzqY - 18.dp.toPx()),
                    size = Size(20.dp.toPx(), 10.dp.toPx()),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )

                // ── MANO DERECHA (recibe desde la derecha) ──
                val derReach = (w * 0.90f) - p * (w * 0.21f)
                val palmaDerX = derReach
                val palmaDerY = cy + 8.dp.toPx()
                // Manga / antebrazo derecho
                drawRoundRect(
                    color = colorMangaDer,
                    topLeft = Offset(palmaDerX, palmaDerY - 16.dp.toPx()),
                    size = Size(w - palmaDerX + 20.dp.toPx(), 34.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx())
                )
                // Mano derecha
                drawRoundRect(
                    color = colorPielDer,
                    topLeft = Offset(palmaDerX - 38.dp.toPx(), palmaDerY - 14.dp.toPx()),
                    size = Size(48.dp.toPx(), 28.dp.toPx()),
                    cornerRadius = CornerRadius(14.dp.toPx())
                )
                // Pulgar derecho recibiendo
                drawRoundRect(
                    color = colorPielDerSombra,
                    topLeft = Offset(palmaDerX - 42.dp.toPx(), palmaDerY - 18.dp.toPx()),
                    size = Size(20.dp.toPx(), 10.dp.toPx()),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )

                // ── CAJA DE FARMACIA VIAJANDO EN ARCO DE LA MANO IZQUIERDA A LA DERECHA ──
                val boxW = 74.dp.toPx()
                val boxH = 54.dp.toPx()
                val boxStartX = palmaIzqX + 18.dp.toPx()
                val boxEndX = palmaDerX - 32.dp.toPx()
                val boxCenterX = boxStartX + (boxEndX - boxStartX) * p
                val arcoY = -kotlin.math.sin(p * Math.PI.toFloat()) * 22.dp.toPx()
                val bounceLive = if (completado) 0f else (pulsoSuave * -4.dp.toPx())
                val boxLeft = boxCenterX - boxW / 2f
                val boxTop = cy - boxH + 4.dp.toPx() + arcoY + bounceLive

                // Sombra suave bajo la caja
                drawOval(
                    color = Color.Black.copy(alpha = 0.08f),
                    topLeft = Offset(boxLeft + 6.dp.toPx(), cy + 28.dp.toPx()),
                    size = Size(boxW - 12.dp.toPx(), 10.dp.toPx())
                )
                // Cuerpo blanco superior de la caja
                drawRoundRect(
                    color = colorCajaTop,
                    topLeft = Offset(boxLeft, boxTop),
                    size = Size(boxW, boxH),
                    cornerRadius = CornerRadius(12.dp.toPx())
                )
                // Franja azul inferior de la caja
                drawRoundRect(
                    color = colorCajaBase,
                    topLeft = Offset(boxLeft, boxTop + boxH * 0.56f),
                    size = Size(boxW, boxH * 0.44f),
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
                // Borde sutil de la caja
                drawRoundRect(
                    color = if (completado) colorVerde else colorCajaBorde,
                    topLeft = Offset(boxLeft, boxTop),
                    size = Size(boxW, boxH),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(width = if (completado) 2.dp.toPx() else 1.2.dp.toPx())
                )
                // Cruz médica discreta en la caja
                val crossCx = boxLeft + boxW / 2f
                val crossCy = boxTop + boxH * 0.30f
                drawLine(
                    color = colorCajaBase,
                    start = Offset(crossCx - 6.dp.toPx(), crossCy),
                    end = Offset(crossCx + 6.dp.toPx(), crossCy),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = colorCajaBase,
                    start = Offset(crossCx, crossCy - 6.dp.toPx()),
                    end = Offset(crossCx, crossCy + 6.dp.toPx()),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // ── CONFETI "¡PUM!" AL COMPLETARSE ──
                if (completado && progresoConfeti.value in 0.01f..0.99f) {
                    val cp = progresoConfeti.value
                    val centro = Offset(boxCenterX, boxTop + boxH * 0.4f)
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
                                drawRect(
                                    color = c,
                                    topLeft = Offset(pos.x - rPx, pos.y - rPx * 0.6f),
                                    size = Size(rPx * 2f, rPx * 1.2f)
                                )
                            }
                        } else {
                            drawCircle(color = c, radius = rPx * 0.75f, center = pos)
                        }
                    }
                }
            }

            // Badge feliz verde arriba cuando se completa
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
                    Icon(
                        imageVector = FeatherIcons.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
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

        Text(
            text = if (completado) {
                "Ya puedes entregar el producto nuevo al cliente.\nNo se cobró ni devolvió dinero."
            } else {
                "Registrando el intercambio en el inventario..."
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = EstiloApple.verde,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .width(220.dp)
                    .height(46.dp)
            ) {
                Text(
                    text = "Volver a las boletas",
                    fontFamily = InterPremium,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
