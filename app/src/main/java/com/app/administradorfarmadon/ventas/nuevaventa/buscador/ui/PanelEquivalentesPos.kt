package com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.BuscadorEquivalentesPos
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.EquivalenteProductoPos
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.OrdenPrecioEquivalentes
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.PresentacionEquivalentePos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.EstadoPanelEquivalentesPos
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.Search
import java.util.Locale

/**
 * Panel lateral derecho (iPadOS / Apple HIG 2026) para comparar equivalentes en esta sede:
 * ordenación rápida por precio (menor a mayor / mayor a menor) y selector expandible de presentaciones.
 */
@Composable
fun PanelEquivalentesPos(
    estado: EstadoPanelEquivalentesPos,
    simboloMoneda: String,
    onCerrar: () -> Unit,
    onReintentar: () -> Unit,
    onSeleccionarEquivalente: (MoldeProductos, PresentacionProducto) -> Unit
) {
    val tecladoViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(estado.origen.indice) {
        tecladoViora?.cerrar()
        focusManager.clearFocus()
    }

    BackHandler(enabled = true) {
        onCerrar()
    }

    var ordenPrecio by remember(estado.origen.indice) {
        mutableStateOf(OrdenPrecioEquivalentes.MENOR_A_MAYOR)
    }

    val itemReemplazo = estado.itemCarritoAReemplazar
    val esReemplazo = itemReemplazo != null
    val titulo = if (esReemplazo) "Cambiar producto" else "Equivalentes"
    val formula = remember(estado.origen) {
        BuscadorEquivalentesPos.describirFormula(estado.origen)
            .ifBlank { estado.origen.nombre }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCerrar
            ),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(min = 480.dp, max = 560.dp)
                .fillMaxWidth(0.46f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Cabecera clara y directa
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 18.dp, top = 20.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = titulo,
                            style = EstiloApple.cuerpo.copy(
                                fontFamily = InterPremium,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formula,
                            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                            color = EstiloApple.textoSecundario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (itemReemplazo != null) {
                            Text(
                                text = "Sustituye a ${itemReemplazo.nombreProducto} (${itemReemplazo.cantidad} und.)",
                                style = EstiloApple.cuerpo.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = EstiloApple.textoMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = onCerrar,
                        shape = CircleShape,
                        color = EstiloApple.fondoPista,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = EstiloApple.textoSecundario,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Selector segmentado limpio: Menor precio | Mayor precio (+ Por vencer si aplica)
                val tieneResultados = estado.resultado != null && !estado.resultado.estaVacio
                val hayProximosAVencer = estado.resultado?.tieneProximoAVencer == true
                val ordenEfectivo = if (!hayProximosAVencer && ordenPrecio == OrdenPrecioEquivalentes.PROXIMO_A_VENCER) {
                    OrdenPrecioEquivalentes.MENOR_A_MAYOR
                } else {
                    ordenPrecio
                }
                if (tieneResultados) {
                    SelectorOrdenPrecioApple(
                        ordenActual = ordenEfectivo,
                        incluirProximoAVencer = hayProximosAVencer,
                        onCambiarOrden = { ordenPrecio = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 22.dp, bottom = 14.dp)
                    )
                }

                HorizontalDivider(
                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f),
                    thickness = 0.5.dp
                )

                // Cuerpo único scrollable
                when {
                    estado.error != null -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.AlertCircle,
                                contentDescription = null,
                                tint = EstiloApple.rojo,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = estado.error,
                                style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                                color = EstiloApple.textoTitulo,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                onClick = onReintentar,
                                shape = CircleShape,
                                color = EstiloApple.acento.copy(alpha = 0.12f),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    Text(
                                        text = "Reintentar",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = EstiloApple.acento
                                    )
                                }
                            }
                        }
                    }

                    estado.cargando && estado.resultado == null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CargaApple(size = 24.dp, strokeWidth = 2.5.dp)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Buscando equivalentes en esta sede...",
                                style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                                color = EstiloApple.textoSecundario
                            )
                        }
                    }

                    estado.resultado == null || estado.resultado.estaVacio -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(EstiloApple.fondoPista, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.Search,
                                    contentDescription = null,
                                    tint = EstiloApple.textoMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Sin equivalentes disponibles",
                                style = EstiloApple.cuerpo.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "No hay otra opción con esta fórmula y stock en la sede.",
                                style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                                color = EstiloApple.textoSecundario
                            )
                        }
                    }

                    else -> {
                        val exactosOrdenados = remember(estado.resultado.exactos, ordenEfectivo) {
                            BuscadorEquivalentesPos.ordenarPorPrecio(estado.resultado.exactos, ordenEfectivo)
                        }
                        val relacionadosOrdenados = remember(estado.resultado.relacionados, ordenEfectivo) {
                            BuscadorEquivalentesPos.ordenarPorPrecio(estado.resultado.relacionados, ordenEfectivo)
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            if (estado.cargando) {
                                item(key = "cargando_refinamiento") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CargaApple(size = 13.dp, strokeWidth = 2.dp)
                                        Text(
                                            text = "Actualizando precios y stock...",
                                            style = EstiloApple.cuerpo.copy(fontSize = 12.sp),
                                            color = EstiloApple.textoSecundario
                                        )
                                    }
                                }
                            }

                            if (exactosOrdenados.isNotEmpty()) {
                                item(key = "grupo_exactos") {
                                    GrupoEquivalentesInset(
                                        titulo = "Misma fórmula y dosis (${exactosOrdenados.size})",
                                        colorPunto = EstiloApple.verde,
                                        lista = exactosOrdenados,
                                        ordenPrecio = ordenEfectivo,
                                        simboloMoneda = simboloMoneda,
                                        esReemplazo = esReemplazo,
                                        onSeleccionarEquivalente = onSeleccionarEquivalente
                                    )
                                }
                            }

                            if (relacionadosOrdenados.isNotEmpty()) {
                                item(key = "grupo_relacionados") {
                                    GrupoEquivalentesInset(
                                        titulo = "Otra dosis o formato (${relacionadosOrdenados.size})",
                                        colorPunto = EstiloApple.ambar,
                                        lista = relacionadosOrdenados,
                                        ordenPrecio = ordenEfectivo,
                                        simboloMoneda = simboloMoneda,
                                        esReemplazo = esReemplazo,
                                        onSeleccionarEquivalente = onSeleccionarEquivalente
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

@Composable
private fun SelectorOrdenPrecioApple(
    ordenActual: OrdenPrecioEquivalentes,
    incluirProximoAVencer: Boolean,
    onCambiarOrden: (OrdenPrecioEquivalentes) -> Unit,
    modifier: Modifier = Modifier
) {
    val opciones = if (incluirProximoAVencer) {
        listOf(
            OrdenPrecioEquivalentes.MENOR_A_MAYOR to "Menor precio",
            OrdenPrecioEquivalentes.MAYOR_A_MENOR to "Mayor precio",
            OrdenPrecioEquivalentes.PROXIMO_A_VENCER to "Por vencer"
        )
    } else {
        listOf(
            OrdenPrecioEquivalentes.MENOR_A_MAYOR to "Menor a mayor precio",
            OrdenPrecioEquivalentes.MAYOR_A_MENOR to "Mayor a menor precio"
        )
    }
    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            opciones.forEach { (opcion, texto) ->
                val activo = ordenActual == opcion
                Surface(
                    onClick = { onCambiarOrden(opcion) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (activo) EstiloApple.fondoTarjeta else Color.Transparent,
                    shadowElevation = if (activo) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = texto,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 12.5.sp,
                                fontWeight = if (activo) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (activo) FDColors.TextPrimary else EstiloApple.textoSecundario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GrupoEquivalentesInset(
    titulo: String,
    colorPunto: Color,
    lista: List<EquivalenteProductoPos>,
    ordenPrecio: OrdenPrecioEquivalentes,
    simboloMoneda: String,
    esReemplazo: Boolean,
    onSeleccionarEquivalente: (MoldeProductos, PresentacionProducto) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(horizontal = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(colorPunto, CircleShape)
            )
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
        }

        Surface(
            color = EstiloApple.fondoCampo,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                lista.forEachIndexed { index, eq ->
                    FilaEquivalentePos(
                        eq = eq,
                        ordenPrecio = ordenPrecio,
                        simboloMoneda = simboloMoneda,
                        esReemplazo = esReemplazo,
                        colorPunto = colorPunto,
                        onAccion = { presentacion ->
                            onSeleccionarEquivalente(eq.producto, presentacion)
                        }
                    )
                    if (index < lista.lastIndex) {
                        HorizontalDivider(
                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaEquivalentePos(
    eq: EquivalenteProductoPos,
    ordenPrecio: OrdenPrecioEquivalentes,
    simboloMoneda: String,
    esReemplazo: Boolean,
    colorPunto: Color,
    onAccion: (PresentacionProducto) -> Unit
) {
    val presentacionesOrdenadas = remember(eq.presentacionesVendibles, ordenPrecio) {
        when (ordenPrecio) {
            OrdenPrecioEquivalentes.MENOR_A_MAYOR,
            OrdenPrecioEquivalentes.PROXIMO_A_VENCER -> eq.presentacionesVendibles.sortedBy { it.precioPresentacion }
            OrdenPrecioEquivalentes.MAYOR_A_MENOR -> eq.presentacionesVendibles.sortedByDescending { it.precioPresentacion }
        }
    }

    val opcionActiva = remember(eq, ordenPrecio) {
        eq.presentacionParaOrden(ordenPrecio)
    }
    var expandido by remember(eq.producto.indice) { mutableStateOf(false) }
    val tieneVariasPresentaciones = presentacionesOrdenadas.size > 1
    val giroChevron by animateFloatAsState(
        targetValue = if (expandido) 180f else 0f,
        animationSpec = tween(160),
        label = "chevronPresEq"
    )

    val labTexto = eq.producto.laboratorio.trim()
    val pres = opcionActiva.presentacion

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (labTexto.isNotBlank()) "${eq.producto.nombre} · $labTexto" else eq.producto.nombre,
                    style = EstiloApple.cuerpo.copy(
                        fontFamily = InterPremium,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val nombrePres = pres.nombre.ifBlank { eq.producto.empaque.ifBlank { "Unidad" } }
                val textoPresentacion = if (eq.etiquetaDiferencia != null) {
                    "Presentación: $nombrePres · ${eq.etiquetaDiferencia}"
                } else {
                    "Presentación: $nombrePres"
                }
                Text(
                    text = textoPresentacion,
                    style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(colorPunto, CircleShape)
                    )
                    Text(
                        text = formatearDisponibleCorto(eq.producto, pres, opcionActiva.stockDisponible),
                        style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                        color = EstiloApple.textoSecundario,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (eq.prontoAVencerTexto != null) {
                        Text(
                            text = "·",
                            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp),
                            color = EstiloApple.textoMuted
                        )
                        TextoProximoVencimientoPos(texto = eq.prontoAVencerTexto)
                    }
                }

                if (tieneVariasPresentaciones) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { expandido = !expandido }
                            .padding(vertical = 2.dp, horizontal = 2.dp)
                    ) {
                        Text(
                            text = if (expandido) {
                                "Ocultar presentaciones"
                            } else {
                                "Ver ${presentacionesOrdenadas.size} presentaciones"
                            },
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.acento
                        )
                        Icon(
                            imageVector = FeatherIcons.ChevronDown,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer { rotationZ = giroChevron }
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", opcionActiva.precioPresentacion)}",
                    style = EstiloApple.cuerpo.copy(
                        fontFamily = InterPremium,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = FDColors.TextPrimary
                )
            }

            Button(
                onClick = { onAccion(pres) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EstiloApple.acento,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Icon(
                    imageVector = if (esReemplazo) Icons.Default.SwapHoriz else Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (esReemplazo) "Cambiar" else "Agregar",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        // Lista desplegable limpia de todas las presentaciones disponibles de este producto
        AnimatedVisibility(
            visible = expandido && tieneVariasPresentaciones,
            enter = expandVertically(animationSpec = tween(180)) + fadeIn(animationSpec = tween(160)),
            exit = shrinkVertically(animationSpec = tween(150)) + fadeOut(animationSpec = tween(120))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.fondoTarjeta.copy(alpha = 0.55f))
            ) {
                HorizontalDivider(
                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.4f),
                    thickness = 0.5.dp
                )
                presentacionesOrdenadas.forEachIndexed { idxPres, op ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Presentación: ${op.presentacion.nombre.ifBlank { "Unidad" }}",
                                style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatearDisponibleCorto(eq.producto, op.presentacion, op.stockDisponible),
                                style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp),
                                color = EstiloApple.textoSecundario
                            )
                        }

                        Text(
                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", op.precioPresentacion)}",
                            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )

                        Surface(
                            onClick = { onAccion(op.presentacion) },
                            shape = CircleShape,
                            color = EstiloApple.acento.copy(alpha = 0.14f),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = if (esReemplazo) "Cambiar" else "Elegir",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EstiloApple.acento
                                )
                            }
                        }
                    }
                    if (idxPres < presentacionesOrdenadas.lastIndex) {
                        HorizontalDivider(
                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.35f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 24.dp, end = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatearDisponibleCorto(
    producto: MoldeProductos,
    presentacion: PresentacionProducto,
    stockDisponible: Int
): String {
    if (stockDisponible == Int.MAX_VALUE) return "Disponible en inventario"
    val unidadBase = presentacion.empaque.ifBlank { producto.empaque.ifBlank { "unidad" } }.lowercase(Locale.ROOT)
    val uni = if (stockDisponible == 1) unidadBase else FormatoCantidadInventario.pluralizarUnidad(unidadBase).lowercase(Locale.ROOT)
    return "Disponible: $stockDisponible $uni"
}

/**
 * Enlace tipográfico limpio para abrir equivalentes desde una fila secundaria sin
 * añadir cajas ni robar espacio al precio o al botón principal.
 */
/**
 * Único componente visual para abrir equivalentes desde buscador o carrito,
 * garantizando coherencia uniforme entre productos agotados y con stock.
 */
@Composable
fun EnlaceEquivalentesPos(
    onClick: () -> Unit,
    texto: String = "Equivalentes"
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Icon(
            imageVector = Icons.Default.SwapHoriz,
            contentDescription = null,
            tint = EstiloApple.acento,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = texto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = EstiloApple.acento,
            maxLines = 1
        )
    }
}
