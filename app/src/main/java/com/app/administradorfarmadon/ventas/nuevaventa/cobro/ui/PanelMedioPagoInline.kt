package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.Locale

/**
 * Valor de [tabSeleccionado] que significa "la cajera todavía no eligió con qué cobra".
 * Se usa cuando la sede tiene varios métodos activos: nadie pre-selecciona por ella (R18/R22).
 */
private const val SIN_METODO_SELECCIONADO = -1

/**
 * Orden operativo de métodos de cobro: los medios cotidianos de mostrador
 * aparecen primero para no empujar Efectivo ni Tarjeta fuera de pantalla (R31/R32).
 */
internal fun prioridadMetodoPagoPos(tipoId: String): Int = when (tipoId.uppercase(Locale.ROOT)) {
    "EFECTIVO" -> 0
    "YAPE" -> 1
    "PLIN" -> 2
    "TARJETA" -> 3
    "TRANSFERENCIA" -> 4
    "BILLETERA" -> 5
    "CHEQUE" -> 6
    else -> 7
}

/**
 * Selector y orquestador inline de métodos de pago en el POS de Farmadon.
 * Permite alternar limpiamente entre Efectivo, Pagos Electrónicos Directos (Yape, Plin, Tarjeta, Transferencia)
 * y Pago Mixto multilínea.
 */
@Composable
fun PanelMedioPagoInline(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    onActualizarLineas: (List<PagoVenta>) -> Unit,
    onScrollAlFondo: () -> Unit = {}
) {
    val metodosActivos = uiState.metodosPagoDisponibles

    val baseDisponibles = remember(metodosActivos) {
        metodosActivos
            .sortedWith(
                compareBy(
                    { prioridadMetodoPagoPos(it.tipoId) },
                    { TIPOS_PAGO_FIJOS.firstOrNull { t -> t.id == it.tipoId }?.nombre ?: it.tipoId }
                )
            )
            .mapIndexed { index, inst ->
            val tipoInfo = TIPOS_PAGO_FIJOS.firstOrNull { it.id == inst.tipoId }
            val nombreBase = tipoInfo?.nombre ?: inst.tipoId
            val hayVarias = metodosActivos.count { it.tipoId == inst.tipoId } > 1
            val nombre = if (hayVarias) {
                val tieneDatos = inst.datos.values.any { it.isNotBlank() }
                val identificador = if (tieneDatos && tipoInfo != null) {
                    inst.nombreLegible(tipoInfo)
                } else {
                    inst.id.takeLast(4).ifBlank { index.toString() }
                }
                "$nombreBase · $identificador"
            } else {
                nombreBase
            }
            OpcionMetodoPagoUi(
                id = inst.id.ifBlank { "${inst.tipoId}_$index" },
                tipoId = inst.tipoId,
                nombre = nombre,
                icono = tipoInfo?.icono ?: Icons.Outlined.Payments,
                instancia = inst,
                colorMarca = tipoInfo?.colorMarca ?: Color.Unspecified
            )
        }
    }

    // Fiado: tarjeta sintética SOLO si el dueño activó el módulo en esta
    // sede y el cliente real tiene crédito habilitado. Apagado = invisible.
    val mostrarFiado = uiState.fiadoOfrecible
    val opcionesDisponibles = remember(baseDisponibles, mostrarFiado) {
        if (mostrarFiado) {
            baseDisponibles + OpcionMetodoPagoUi(
                id = "CUENTA_CORRIENTE_FIJA",
                tipoId = CuentaCorrienteContrato.TIPO_PAGO,
                nombre = CuentaCorrienteContrato.NOMBRE_VISIBLE,
                icono = Icons.Outlined.AccountBalanceWallet,
                instancia = null,
                colorMarca = Color.Unspecified
            )
        } else {
            baseDisponibles
        }
    }

    if (opcionesDisponibles.isEmpty()) {
        Surface(
            color = FDColors.WarningSubtle,
            shape = FDShapes.Medium,
            border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = FDColors.Warning,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Sin métodos de pago en esta sucursal",
                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "Esta sucursal no tiene métodos de pago activos configurados en Firestore. Configúralos en Configuración > Métodos de Pago para poder cobrar.",
                        style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                    )
                }
            }
        }
        return
    }

    var tabSeleccionado by rememberSaveable(opcionesDisponibles.map { it.id }.joinToString(",")) {
        val primero = uiState.lineasPago.firstOrNull()
        val idxEfectivo = opcionesDisponibles.indexOfFirst { it.tipoId == "EFECTIVO" }
        when {
            uiState.lineasPago.size > 1 ->
                mutableIntStateOf(if (idxEfectivo >= 0) idxEfectivo else 0)
            // Varios métodos y ninguna línea: no se elige por la cajera (R18/R22).
            opcionesDisponibles.size > 1 && uiState.lineasPago.isEmpty() ->
                mutableIntStateOf(SIN_METODO_SELECCIONADO)
            else -> {
                val idxEncontrado = opcionesDisponibles.indexOfFirst { opt ->
                    primero?.usaOpcion(opt) == true
                }
                mutableIntStateOf(if (idxEncontrado >= 0) idxEncontrado else if (idxEfectivo >= 0) idxEfectivo else 0)
            }
        }
    }

    var modoMixto by rememberSaveable { mutableStateOf(uiState.lineasPago.size > 1) }

    // Carrito vacío = venta nueva: la selección de cobro vuelve a "sin elegir" para
    // que el siguiente cliente no herede el método del anterior.
    LaunchedEffect(uiState.carrito.isEmpty()) {
        if (uiState.carrito.isEmpty()) {
            tabSeleccionado = SIN_METODO_SELECCIONADO
            modoMixto = false
        }
    }

    LaunchedEffect(uiState.lineasPago.size) {
        if (uiState.lineasPago.size > 1) {
            modoMixto = true
        }
    }

    LaunchedEffect(opcionesDisponibles) {
        if (tabSeleccionado >= opcionesDisponibles.size) {
            tabSeleccionado = 0
        }
    }

    LaunchedEffect(uiState.lineasPago, opcionesDisponibles) {
        val lineas = uiState.lineasPago
        if (lineas.isEmpty()) return@LaunchedEffect
        val tabActualValido = tabSeleccionado in opcionesDisponibles.indices
        if (tabActualValido && lineas.any { it.usaOpcion(opcionesDisponibles[tabSeleccionado]) }) {
            // El usuario ya está en una de las opciones que componen el cobro (ej: Yape o Efectivo).
            // No cambiamos de pestaña para no marear la vista.
            return@LaunchedEffect
        }
        val primeraLinea = lineas.first()
        val idxReal = opcionesDisponibles.indexOfFirst { opt -> primeraLinea.usaOpcion(opt) }
        if (idxReal >= 0 && tabSeleccionado != idxReal) {
            tabSeleccionado = idxReal
        }
    }

    var montoInput by remember(uiState.total, tabSeleccionado) {
        val actual = uiState.lineasPago.firstOrNull()?.monto ?: uiState.total
        mutableStateOf(if (actual > 0.0) String.format(Locale.US, "%.2f", actual) else "")
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Si la sede prohibió fiar parcial, el mixto se oculta apenas el
        // fiado entra en juego (línea fiada o tarjeta elegida): la venta
        // fiada va completa o no va.
        val fiadoEnJuego = uiState.lineasPago.any {
            it.tipoId == CuentaCorrienteContrato.TIPO_PAGO
        } || opcionesDisponibles.getOrNull(tabSeleccionado)?.tipoId == CuentaCorrienteContrato.TIPO_PAGO
        val permiteMixto = uiState.posConfig.pagos.permitirPagoMixto &&
            opcionesDisponibles.size >= 2 &&
            (uiState.posConfig.fiado.permitirParcial || !fiadoEnJuego)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Método de cobro",
                style = TextStyle(
                    fontFamily = InterPremium,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = EstiloApple.textoSecundario
            )
        }

        val itemsOpciones = opcionesDisponibles.mapIndexed { idx, opt ->
            idx to opt
        }

        fun toggleMedioMixto(idx: Int) {
            if (idx !in opcionesDisponibles.indices) return
            val opt = opcionesDisponibles[idx]
            val actuales = uiState.lineasPago.toMutableList()
            val idxExistente = actuales.indexOfFirst { it.usaOpcion(opt) }
            if (idxExistente >= 0) {
                if (actuales.size <= 1) return
                actuales.removeAt(idxExistente)
                val sumaRestante = actuales.dropLast(1).sumOf { it.monto }
                val ultimo = actuales.last()
                actuales[actuales.lastIndex] = ultimo.copy(
                    monto = kotlin.math.max(0.0, kotlin.math.round((uiState.total - sumaRestante) * 100.0) / 100.0)
                )
                onActualizarLineas(actuales)
            } else {
                val n = actuales.size + 1
                if (n == 1) {
                    actuales.add(
                        PagoVenta(
                            tipoId = opt.tipoId,
                            instanciaId = opt.instancia?.id ?: "",
                            nombreMetodo = opt.nombre,
                            monto = uiState.total,
                            numeroOperacion = ""
                        )
                    )
                } else if (n == 2) {
                    val montoPrimero = actuales[0].monto
                    val usuarioEditoPrimero = kotlin.math.abs(montoPrimero - uiState.total) > 0.009
                    val montoLinea1 = if (usuarioEditoPrimero) {
                        kotlin.math.max(0.0, kotlin.math.round(montoPrimero * 100.0) / 100.0)
                    } else {
                        kotlin.math.round((uiState.total / 2.0) * 100.0) / 100.0
                    }
                    val resto = kotlin.math.max(
                        0.0,
                        kotlin.math.round((uiState.total - montoLinea1) * 100.0) / 100.0
                    )
                    actuales[0] = actuales[0].copy(monto = montoLinea1)
                    actuales.add(
                        PagoVenta(
                            tipoId = opt.tipoId,
                            instanciaId = opt.instancia?.id ?: "",
                            nombreMetodo = opt.nombre,
                            monto = resto,
                            numeroOperacion = ""
                        )
                    )
                } else {
                    val sumaActual = actuales.sumOf { it.monto }
                    val faltante = kotlin.math.max(0.0, kotlin.math.round((uiState.total - sumaActual) * 100.0) / 100.0)
                    actuales.add(
                        PagoVenta(
                            tipoId = opt.tipoId,
                            instanciaId = opt.instancia?.id ?: "",
                            nombreMetodo = opt.nombre,
                            monto = faltante,
                            numeroOperacion = ""
                        )
                    )
                }
                onActualizarLineas(actuales)
            }
            onScrollAlFondo()
        }

        fun seleccionarMedio(idx: Int) {
            if (modoMixto) {
                toggleMedioMixto(idx)
                return
            }
            onScrollAlFondo()
            tabSeleccionado = idx
            val total = uiState.total
            if (idx in opcionesDisponibles.indices) {
                val opt = opcionesDisponibles[idx]
                onActualizarLineas(
                    listOf(
                        PagoVenta(
                            tipoId = opt.tipoId,
                            instanciaId = opt.instancia?.id ?: "",
                            nombreMetodo = opt.nombre,
                            monto = total,
                            numeroOperacion = ""
                        )
                    )
                )
                montoInput = String.format(Locale.US, "%.2f", total)
            }
        }

        // Cuadrícula 2 en 2: botones grandes de mostrador (ritmo alto, toque
        // sin mirar). El panel de cobro scrollea si hay muchos métodos; el
        // botón Cobrar queda fijo abajo fuera del scroll (PanelLiquidacionPos).
        itemsOpciones.chunked(2).forEach { fila ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                fila.forEach { (idx, opt) ->
                    val seleccionadoEnMixto = modoMixto &&
                        idx in opcionesDisponibles.indices &&
                        uiState.lineasPago.any { it.usaOpcion(opcionesDisponibles[idx]) }
                    TileMedioPago(
                        titulo = opt.nombre,
                        icono = opt.icono,
                        colorMarca = opt.colorMarca,
                        seleccionado = if (modoMixto) seleccionadoEnMixto else tabSeleccionado == idx,
                        modifier = Modifier.weight(1f),
                        onClick = { seleccionarMedio(idx) }
                    )
                }
                if (fila.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // «Pago mixto» vive debajo de los medios, como la opción de cruzarlos:
        // tocarla convierte el cobro en multilínea (o vuelve a un solo medio).
        if (permiteMixto && uiState.carrito.isNotEmpty()) {
            Surface(
                onClick = {
                    val nuevoModo = !modoMixto
                    modoMixto = nuevoModo
                    if (!nuevoModo && uiState.lineasPago.size > 1) {
                        val primera = uiState.lineasPago.first()
                        onActualizarLineas(listOf(primera.copy(monto = uiState.total)))
                        montoInput = String.format(Locale.US, "%.2f", uiState.total)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                color = if (modoMixto) EstiloApple.acento.copy(alpha = 0.10f) else EstiloApple.fondoPista,
                border = BorderStroke(
                    width = if (modoMixto) 1.dp else 0.5.dp,
                    color = if (modoMixto) EstiloApple.acento else EstiloApple.bordeTarjeta
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                        contentDescription = null,
                        tint = if (modoMixto) EstiloApple.acento else EstiloApple.textoSecundario,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (modoMixto) "Pago mixto activo" else "Pago mixto",
                            style = TextStyle(
                                fontFamily = InterPremium,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (modoMixto) EstiloApple.acento else EstiloApple.textoTitulo
                        )
                        Text(
                            text = "Divide el total entre 2 o más medios",
                            style = TextStyle(
                                fontFamily = InterPremium,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            color = EstiloApple.textoSecundario
                        )
                    }
                    if (modoMixto) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // ────── CONTENIDO ESPECÍFICO DEL MÉTODO SELECCIONADO ──────
        when {
            modoMixto -> {
                PanelPagoMixtoClaro(
                    uiState = uiState,
                    simboloMoneda = simboloMoneda,
                    onActualizarLineas = onActualizarLineas,
                    onQuitarLinea = { idxLinea ->
                        val actuales = uiState.lineasPago.toMutableList()
                        if (idxLinea in actuales.indices && actuales.size > 1) {
                            actuales.removeAt(idxLinea)
                            val suma = actuales.dropLast(1).sumOf { it.monto }
                            actuales[actuales.lastIndex] = actuales.last().copy(
                                monto = kotlin.math.max(0.0, kotlin.math.round((uiState.total - suma) * 100.0) / 100.0)
                            )
                            onActualizarLineas(actuales)
                        }
                    }
                )
            }
            tabSeleccionado in opcionesDisponibles.indices -> {
                val optSel = opcionesDisponibles[tabSeleccionado]
                if (optSel.tipoId == CuentaCorrienteContrato.TIPO_PAGO) {
                    PanelCuentaCorrienteInfo(uiState = uiState, simboloMoneda = simboloMoneda)
                } else if (optSel.tipoId == "EFECTIVO") {
                    PanelPagoEfectivo(
                        uiState = uiState,
                        simboloMoneda = simboloMoneda,
                        instancia = optSel.instancia,
                        montoInput = montoInput,
                        opcionesDigitales = opcionesDisponibles.filter {
                            it.tipoId != "EFECTIVO" && it.tipoId != CuentaCorrienteContrato.TIPO_PAGO
                        },
                        onMontoInputChange = { montoInput = it },
                        onActualizarLineas = onActualizarLineas,
                        onScrollAlFondo = onScrollAlFondo
                    )
                } else {
                    PanelPagoDirecto(
                        uiState = uiState,
                        simboloMoneda = simboloMoneda,
                        tipoId = optSel.tipoId,
                        nombreMetodo = optSel.nombre,
                        icono = optSel.icono,
                        instancia = optSel.instancia,
                        montoInput = montoInput,
                        opcionesRestantes = opcionesDisponibles.filter { it.id != optSel.id },
                        onMontoInputChange = { montoInput = it },
                        onActualizarLineas = onActualizarLineas,
                        onScrollAlFondo = onScrollAlFondo
                    )
                }
            }
            else -> {
                // Sin método elegido no se muestra nada: las tarjetas de arriba
                // ya invitan el toque y el botón Cobrar dice el estado.
            }
        }
    }
}


/**
 * Tarjeta grande de método de pago en la cuadrícula 2 en 2 del mostrador.
 *
 * Vertical y alta (92dp): icono y nombre neutros siempre; el color de marca
 * (verde efectivo, violeta Yape…) NO se pinta (skills 21/22: el color es solo
 * de la acción principal). El elegido se marca con el acento de acción,
 * fondo teñido suave y pastilla ✓ en la esquina; en pago mixto la pastilla
 * dice «este medio ya es parte del cobro».
 *
 * @param titulo Nombre del medio (puede llevar identificador de la instancia).
 * @param icono Icono del medio.
 * @param colorMarca Color de marca del tipo fijo; se conserva en el contrato
 * pero no se usa para pintar (tratamiento neutro único).
 * @param seleccionado Si es el medio elegido o parte del pago mixto.
 * @param onClick Avisa la eleccion del medio.
 */
@Composable
private fun TileMedioPago(
    titulo: String,
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    colorMarca: Color,
    seleccionado: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = true,
        color = if (seleccionado) EstiloApple.acento.copy(alpha = 0.08f) else EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (seleccionado) 1.5.dp else 0.dp,
            color = if (seleccionado) EstiloApple.acento else Color.Transparent
        ),
        shadowElevation = if (seleccionado) 0.dp else 1.dp,
        modifier = modifier.height(96.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = if (seleccionado) EstiloApple.acento else EstiloApple.grafito,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = titulo,
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 15.sp,
                        fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    ),
                    color = if (seleccionado) (if (FDColors.isDark) Color.White else EstiloApple.textoTitulo) else EstiloApple.textoTitulo.copy(alpha = 0.82f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (seleccionado) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .size(20.dp)
                        .background(color = EstiloApple.acento, shape = androidx.compose.foundation.shape.CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * Panel claro de Pago Mixto (R31/R32):
 * - Toca 2+ métodos arriba (ej. Yape y Plin) y se dividen 50/50 automáticamente.
 * - Toca cualquier monto para ajustarlo y el otro método absorbe la diferencia automáticamente.
 */
@Composable
private fun PanelPagoMixtoClaro(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    onActualizarLineas: (List<PagoVenta>) -> Unit,
    onQuitarLinea: (Int) -> Unit
) {
    val focusRequesterMixto = remember { FocusRequester() }
    var indiceEditando by remember(uiState.lineasPago.size) { mutableIntStateOf(-1) }
    var bufferMonto by remember(indiceEditando, uiState.total) {
        val m = uiState.lineasPago.getOrNull(indiceEditando)?.monto ?: 0.0
        mutableStateOf(if (m > 0.0) String.format(Locale.US, "%.2f", m) else "")
    }
    var reemplazarAlEscribir by remember(indiceEditando) { mutableStateOf(true) }

    LaunchedEffect(indiceEditando) {
        if (indiceEditando in uiState.lineasPago.indices) {
            try { focusRequesterMixto.requestFocus() } catch (_: Exception) {}
        }
    }

    fun aplicarMontoALinea(idx: Int, nuevoMonto: Double) {
        val lista = uiState.lineasPago.toMutableList()
        if (idx !in lista.indices) return
        val montoLimpio = kotlin.math.max(0.0, kotlin.math.round(nuevoMonto * 100.0) / 100.0)
        lista[idx] = lista[idx].copy(monto = montoLimpio)
        // Con exactamente 2 métodos, el otro absorbe automáticamente el restante;
        // con 3 o más métodos, cada monto queda a decisión manual de la persona.
        if (lista.size == 2) {
            val otroIdx = if (idx == 0) 1 else 0
            val resto = kotlin.math.max(0.0, kotlin.math.round((uiState.total - montoLimpio) * 100.0) / 100.0)
            lista[otroIdx] = lista[otroIdx].copy(monto = resto)
        }
        onActualizarLineas(lista)
    }

    fun onTeclaMixto(char: String) {
        if (indiceEditando !in uiState.lineasPago.indices) return
        val base = if (reemplazarAlEscribir) "" else bufferMonto
        reemplazarAlEscribir = false
        val next = when {
            char == "." && base.contains(".") -> base
            char == "." && base.isEmpty() -> "0."
            else -> base + char
        }
        bufferMonto = next
        aplicarMontoALinea(indiceEditando, next.toDoubleOrNull() ?: 0.0)
    }

    fun onBorrarMixto() {
        if (indiceEditando !in uiState.lineasPago.indices) return
        reemplazarAlEscribir = false
        val next = bufferMonto.dropLast(1)
        bufferMonto = next
        aplicarMontoALinea(indiceEditando, next.toDoubleOrNull() ?: 0.0)
    }

    fun onLimpiarMixto() {
        if (indiceEditando !in uiState.lineasPago.indices) return
        reemplazarAlEscribir = false
        bufferMonto = ""
        aplicarMontoALinea(indiceEditando, 0.0)
    }

    // El campo real recibe el texto completo (Viora o teclado físico); se traduce
    // a la misma lógica de una tecla por vez que usaban el pad y las teclas físicas.
    fun aplicarEdicionMixta(nuevo: String) {
        val anterior = bufferMonto
        if (nuevo == anterior) return
        if (nuevo.length > anterior.length) {
            val c = nuevo.getOrNull(anterior.length)
            if (c != null && (c.isDigit() || c == '.')) onTeclaMixto(c.toString())
        } else {
            onBorrarMixto()
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (uiState.lineasPago.size < 2) {
            Text(
                text = "Toca otro método arriba (ej. Yape o Plin) para dividir el cobro.",
                style = FDType.Caption.copy(fontSize = 11.5.sp, color = EstiloApple.acento, fontWeight = FontWeight.Medium)
            )
        } else if (indiceEditando == -1) {
            Text(
                text = if (uiState.lineasPago.size == 2) {
                    "Toca un monto para editarlo; el otro se ajusta automático."
                } else {
                    "Toca cada método para ingresar su monto."
                },
                style = FDType.Caption.copy(fontSize = 11.sp, color = EstiloApple.textoSecundario)
            )
        }

        uiState.lineasPago.forEachIndexed { idx, linea ->
            val editando = indiceEditando == idx
            val valorMostrado = if (editando && !reemplazarAlEscribir) {
                bufferMonto
            } else {
                String.format(Locale.US, "%.2f", linea.monto)
            }
            Surface(
                onClick = {
                    val nuevoIdx = if (editando) -1 else idx
                    indiceEditando = nuevoIdx
                    if (nuevoIdx >= 0) {
                        try { focusRequesterMixto.requestFocus() } catch (_: Exception) {}
                    }
                },
                shape = RoundedCornerShape(10.dp),
                color = if (editando) EstiloApple.acento.copy(alpha = 0.08f) else EstiloApple.fondoPista,
                border = BorderStroke(
                    if (editando) 1.dp else 0.6.dp,
                    if (editando) EstiloApple.acento.copy(alpha = 0.55f) else EstiloApple.bordeTarjeta
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = linea.nombreMetodo,
                        style = TextStyle(
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.textoTitulo,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Cuadrito tipo campo de texto editable con cursor parpadeante al enfocar
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                            border = BorderStroke(
                                width = if (editando) 1.5.dp else 0.8.dp,
                                color = if (editando) EstiloApple.acento else EstiloApple.bordeTarjeta
                            ),
                            modifier = Modifier.widthIn(min = 96.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "$simboloMoneda ",
                                    style = TextStyle(
                                        fontFamily = InterPremium,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = EstiloApple.textoSecundario
                                )
                                if (editando) {
                                    BasicTextFieldAutoAjustable(
                                        value = bufferMonto,
                                        onValueChange = ::aplicarEdicionMixta,
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = InterPremium,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                            color = EstiloApple.acento
                                        ),
                                        cursorBrush = SolidColor(EstiloApple.acento),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Decimal,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { indiceEditando = -1 }
                                        ),
                                        modifier = Modifier
                                            .widthIn(min = 64.dp)
                                            .focusRequester(focusRequesterMixto)
                                            .vioraKeyboard(
                                                idCampo = "pago_mixto_$idx",
                                                etiqueta = linea.nombreMetodo,
                                                valorActual = bufferMonto,
                                                modo = ModoTecladoViora.NUMERICO_DECIMAL,
                                                alCambiarValor = ::aplicarEdicionMixta,
                                                alListo = { indiceEditando = -1 }
                                            )
                                    )
                                } else {
                                    Text(
                                        text = valorMostrado,
                                        style = TextStyle(
                                            fontFamily = InterPremium,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = EstiloApple.textoTitulo
                                    )
                                }
                            }
                        }
                        if (uiState.lineasPago.size > 1) {
                            Surface(
                                onClick = { onQuitarLinea(idx) },
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = Color.Transparent
                            ) {
                                Text(
                                    text = "✕",
                                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = EstiloApple.textoSecundario,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.lineasPago.size >= 3) {
            val sumaLineas = kotlin.math.round(uiState.lineasPago.sumOf { it.monto } * 100.0) / 100.0
            val diferencia = kotlin.math.round((uiState.total - sumaLineas) * 100.0) / 100.0
            val textoDiferencia = when {
                diferencia > 0.009 -> "Falta asignar $simboloMoneda ${String.format(Locale.US, "%.2f", diferencia)}"
                diferencia < -0.009 -> "Excede por $simboloMoneda ${String.format(Locale.US, "%.2f", -diferencia)}"
                else -> "Total cuadrado ✓"
            }
            val colorDiferencia = when {
                kotlin.math.abs(diferencia) <= 0.009 -> FDColors.Success
                else -> FDColors.Warning
            }
            Text(
                text = textoDiferencia,
                style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = colorDiferencia
            )
        }


    }
}

@Composable
private fun CursorParpadeantePagoMixto(color: Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "cursorPagoMixto")
    val cursorAlpha = infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlphaPagoMixto"
    )
    Box(
        modifier = Modifier
            .padding(start = 2.dp)
            .width(2.dp)
            .height(16.dp)
            .graphicsLayer { alpha = cursorAlpha.value }
            .background(color = color, shape = RoundedCornerShape(1.dp))
    )
}

/**
 * Resumen sereno de la cuenta al elegir fiar: deuda actual, límite,
 * disponible tras esta venta y vencimiento. Sin número de operación:
 * el cargo nace de la venta misma, no de un código externo.
 */
@Composable
private fun PanelCuentaCorrienteInfo(
    uiState: NuevaVentaUiState,
    simboloMoneda: String
) {
    fun fmt(centimos: Long): String =
        "$simboloMoneda ${String.format(Locale.US, "%.2f", centimos / 100.0)}"

    val disponibleTras = uiState.cuentaDisponibleCentimos
    val venceTxt = if (uiState.cuentaProximoVencimientoMs > 0L) {
        java.text.SimpleDateFormat("dd/MM/yyyy", Locale.US).format(java.util.Date(uiState.cuentaProximoVencimientoMs))
    } else null

    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "Se fiará a la cuenta de ${uiState.cliente.nombre.ifBlank { "este cliente" }}",
                style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
            FilaInfoCuenta("Debe hoy", fmt(uiState.cuentaSaldoCentimos))
            FilaInfoCuenta(
                "Límite de crédito",
                if (uiState.cuentaLimiteCentimos > 0L) fmt(uiState.cuentaLimiteCentimos) else "Sin tope"
            )
            FilaInfoCuenta(
                "Le quedará libre",
                if (disponibleTras == Long.MAX_VALUE) "Sin tope" else fmt(disponibleTras)
            )
            if (venceTxt != null) {
                FilaInfoCuenta("Vence la deuda actual", venceTxt)
            }
            HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)
            FilaInfoCuenta(
                "Quedará debiendo",
                fmt(uiState.cuentaSaldoCentimos + uiState.montoFiadoCarritoCentimos),
                destacado = true
            )
            Text(
                text = "Plazo: ${uiState.cuentaPlazoDias} días desde hoy. Su deuda se ve en Cuentas por cobrar (CRM).",
                style = FDType.Caption.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}

@Composable
private fun FilaInfoCuenta(etiqueta: String, valor: String, destacado: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = FDType.Body.copy(
                fontSize = 11.5.sp,
                fontWeight = if (destacado) FontWeight.Bold else FontWeight.Normal
            ),
            color = FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = FDType.Numeric.copy(
                fontSize = if (destacado) 13.sp else 12.sp,
                fontWeight = FontWeight.Bold
            ),
            color = FDColors.TextPrimary
        )
    }
}
