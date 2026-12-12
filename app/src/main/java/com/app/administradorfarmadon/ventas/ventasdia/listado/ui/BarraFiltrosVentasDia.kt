package com.app.administradorfarmadon.ventas.ventasdia.listado.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.CreditCard
import compose.icons.feathericons.Search
import compose.icons.feathericons.X

/**
 * Barra de filtros de Ventas del Día con diseño Apple iPadOS / M3E:
 * - Buscador Spotlight en cápsula con contraste claro/oscuro
 * - Selector popover de medio de pago
 * - Control segmentado de estados en cápsula Apple
 */
@Composable
fun BarraFiltrosVentasDia(
    filtroTexto: String,
    filtroEstado: String,
    filtroMetodo: String,
    conteosEstado: Map<String, Int>,
    metodosDisponibles: List<String>,
    onTextoChange: (String) -> Unit,
    onEstadoChange: (String) -> Unit,
    onMetodoChange: (String) -> Unit,
    onBuscarEnDevoluciones: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Fila 1: Buscador Spotlight + Selector de Medio de pago
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BuscadorVentasDiaApple(
                busqueda = filtroTexto,
                onBusquedaChange = onTextoChange,
                placeholder = "Boleta, cliente o producto...",
                modifier = Modifier.weight(1f)
            )

            if (metodosDisponibles.isNotEmpty()) {
                SelectorMetodoPagoApple(
                    filtroMetodo = filtroMetodo,
                    metodosDisponibles = metodosDisponibles,
                    onMetodoChange = onMetodoChange
                )
            }
        }

        // Fila 2: Control Segmentado de Estados en Cápsula Apple
        SegmentedControlEstadosVentaApple(
            filtroEstado = filtroEstado,
            conteosEstado = conteosEstado,
            onEstadoChange = onEstadoChange,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun BuscadorVentasDiaApple(
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    var campoLocal by remember {
        mutableStateOf(TextFieldValue(busqueda, TextRange(busqueda.length)))
    }
    var ultimoTextoEnviado by remember { mutableStateOf(busqueda) }
    val enviosPendientes = remember { ArrayDeque<String>() }

    fun emitirCambio(nuevo: TextFieldValue) {
        campoLocal = nuevo
        if (nuevo.text != ultimoTextoEnviado) {
            ultimoTextoEnviado = nuevo.text
            enviosPendientes.addLast(nuevo.text)
            onBusquedaChange(nuevo.text)
        }
    }

    LaunchedEffect(busqueda) {
        val idx = enviosPendientes.indexOf(busqueda)
        if (idx >= 0) {
            repeat(idx + 1) { enviosPendientes.removeFirst() }
        } else if (busqueda != campoLocal.text) {
            ultimoTextoEnviado = busqueda
            campoLocal = TextFieldValue(busqueda, TextRange(busqueda.length))
        }
    }

    val textoVisible = campoLocal.text

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EstiloApple.fondoPista,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = FeatherIcons.Search,
                contentDescription = null,
                tint = if (textoVisible.isNotEmpty()) EstiloApple.acento else EstiloApple.textoSecundario,
                modifier = Modifier.size(15.dp)
            )

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (textoVisible.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontFamily = InterPremium,
                        fontSize = 12.5.sp,
                        color = EstiloApple.textoMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                BasicTextFieldAutoAjustable(
                    value = campoLocal,
                    onValueChange = { emitirCambio(it) },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 12.5.sp,
                        color = EstiloApple.textoTitulo
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    modifier = Modifier
                        .fillMaxWidth()
                        .vioraKeyboard(
                            idCampo = "ventas_dia_buscador_principal",
                            etiqueta = "Buscar boleta, cliente o producto",
                            valorActual = textoVisible,
                            modo = ModoTecladoViora.ALFANUMERICO,
                            placeholder = placeholder,
                            alCambiarValor = { texto ->
                                emitirCambio(TextFieldValue(texto, TextRange(texto.length)))
                            }
                        )
                )
            }

            if (textoVisible.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.bordeTarjeta.copy(alpha = 0.7f))
                        .clickable {
                            enviosPendientes.clear()
                            ultimoTextoEnviado = ""
                            campoLocal = TextFieldValue("")
                            onBusquedaChange("")
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Limpiar búsqueda",
                        tint = EstiloApple.textoTitulo,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * Control segmentado en cápsula continua estilo Apple iOS / iPadOS
 */
@Composable
private fun SegmentedControlEstadosVentaApple(
    filtroEstado: String,
    conteosEstado: Map<String, Int>,
    onEstadoChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val estados = remember(conteosEstado) {
        listOf(
            Triple("TODOS", "Todos", conteosEstado["TODOS"] ?: 0),
            Triple("COMPLETADA", "Completas", conteosEstado["COMPLETADA"] ?: 0),
            Triple("DEVOLUCIONES", "Devueltas", conteosEstado["DEVOLUCIONES"] ?: 0),
            Triple("ANULADA", "Anuladas", conteosEstado["ANULADA"] ?: 0)
        )
    }

    Surface(
        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
        shape = CircleShape,
        modifier = modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            estados.forEach { (clave, label, conteo) ->
                val isSel = filtroEstado == clave

                Surface(
                    onClick = { onEstadoChange(clave) },
                    color = if (isSel) (if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White) else Color.Transparent,
                    shape = CircleShape,
                    border = if (isSel) BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 3.dp)
                    ) {
                        Text(
                            text = label,
                            fontFamily = InterPremium,
                            fontSize = 11.sp,
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSel) (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)) else (if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.width(3.dp))

                        Surface(
                            shape = CircleShape,
                            color = if (isSel) (if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF0F0F3)) else Color.Transparent
                        ) {
                            Text(
                                text = "$conteo",
                                fontFamily = InterPremium,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSel) (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)) else (if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Selector desplegable de medio de pago con popover estilo Apple / M3E
 */
@Composable
private fun SelectorMetodoPagoApple(
    filtroMetodo: String,
    metodosDisponibles: List<String>,
    onMetodoChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpandido by remember { mutableStateOf(false) }
    val esFiltrado = filtroMetodo != "TODOS"
    val nombreMetodoActual = when (filtroMetodo) {
        "TODOS" -> "Medio de pago"
        "EFECTIVO" -> "Efectivo"
        "YAPE" -> "Yape"
        "PLIN" -> "Plin"
        "TARJETA_POS" -> "Tarjeta"
        "TRANSFERENCIA" -> "Transferencia"
        "CHEQUE" -> "Cheque"
        else -> filtroMetodo
    }

    Box(modifier = modifier) {
        Surface(
            onClick = { menuExpandido = true },
            color = if (esFiltrado) EstiloApple.acento.copy(alpha = 0.12f) else EstiloApple.fondoPista,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
                0.5.dp,
                if (esFiltrado) EstiloApple.acento.copy(alpha = 0.55f) else EstiloApple.bordeTarjeta
            ),
            modifier = Modifier.height(38.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 11.dp)
            ) {
                Icon(
                    imageVector = FeatherIcons.CreditCard,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (esFiltrado) EstiloApple.acento else EstiloApple.textoSecundario
                )
                Text(
                    text = nombreMetodoActual,
                    fontFamily = InterPremium,
                    fontSize = 12.sp,
                    fontWeight = if (esFiltrado) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (esFiltrado) EstiloApple.acento else EstiloApple.textoTitulo,
                    maxLines = 1
                )
                if (esFiltrado) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Limpiar filtro de medio de pago",
                        modifier = Modifier
                            .size(13.dp)
                            .clickable { onMetodoChange("TODOS") },
                        tint = EstiloApple.acento
                    )
                } else {
                    Icon(
                        imageVector = FeatherIcons.ChevronDown,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = EstiloApple.textoSecundario
                    )
                }
            }
        }

        if (menuExpandido) {
            val offsetY = with(LocalDensity.current) { 44.dp.roundToPx() }
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, offsetY),
                onDismissRequest = { menuExpandido = false },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 14.dp,
                    modifier = Modifier.width(220.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val opciones = listOf("TODOS") + metodosDisponibles
                        opciones.forEach { metodo ->
                            val isSel = filtroMetodo == metodo
                            val label = when (metodo) {
                                "TODOS" -> "Todos los medios de pago"
                                "EFECTIVO" -> "Efectivo"
                                "YAPE" -> "Yape"
                                "PLIN" -> "Plin"
                                "TARJETA_POS" -> "Tarjeta"
                                "TRANSFERENCIA" -> "Transferencia"
                                "CHEQUE" -> "Cheque"
                                else -> metodo
                            }
                            Surface(
                                onClick = {
                                    menuExpandido = false
                                    onMetodoChange(metodo)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSel) EstiloApple.acento.copy(alpha = 0.12f) else Color.Transparent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSel) {
                                            Icon(
                                                imageVector = FeatherIcons.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                                tint = EstiloApple.acento
                                            )
                                        }
                                    }
                                    Text(
                                        text = label,
                                        fontFamily = InterPremium,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSel) EstiloApple.acento else EstiloApple.textoTitulo,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
