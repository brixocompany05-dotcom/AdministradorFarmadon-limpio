package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.Locale

/**
 * Valor de [tabSeleccionado] que significa "la cajera todavía no eligió con qué cobra".
 * Se usa cuando la sede tiene varios métodos activos: nadie pre-selecciona por ella (R18/R22).
 */
private const val SIN_METODO_SELECCIONADO = -1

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

    val opcionesDisponibles = remember(metodosActivos) {
        metodosActivos.mapIndexed { index, inst ->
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
                instancia = inst
            )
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

    // Carrito vacío = venta nueva: la selección de cobro vuelve a "sin elegir" para
    // que el siguiente cliente no herede el método del anterior.
    LaunchedEffect(uiState.carrito.isEmpty()) {
        if (uiState.carrito.isEmpty()) tabSeleccionado = SIN_METODO_SELECCIONADO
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
        Text(
            text = "MÉTODO DE COBRO",
            style = TextStyle(
                fontFamily = InterPremium,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            ),
            color = FDColors.TextSecondary
        )

        // ────── CONTROL SEGMENTADO APPLE DE MÉTODOS DE COBRO (Cero sombras, 100% iPadOS) ──────
        val itemsOpciones = opcionesDisponibles.mapIndexed { idx, opt ->
            Triple(idx, opt.nombre, opt.icono)
        }

        val filasOpciones = remember(itemsOpciones) {
            val total = itemsOpciones.size
            when {
                total <= 3 -> listOf(itemsOpciones)
                total == 4 -> itemsOpciones.chunked(2)
                total <= 6 -> {
                    val mitad = (total + 1) / 2
                    listOf(itemsOpciones.take(mitad), itemsOpciones.drop(mitad))
                }
                else -> itemsOpciones.chunked((total + 1) / 2)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            filasOpciones.forEach { fila ->
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = EstiloApple.fondoPista,
                    border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.4f)),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(2.5.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        fila.forEach { (idx, titulo, icono) ->
                            val esSel = tabSeleccionado == idx

                            Surface(
                                onClick = {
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
                                },
                                enabled = !uiState.procesandoCobro,
                                color = if (esSel) {
                                    if (FDColors.isDark) Color(0xFF2C2C2E) else Color.White
                                } else {
                                    Color.Transparent
                                },
                                shape = RoundedCornerShape(7.dp),
                                border = if (esSel) {
                                    BorderStroke(0.5.dp, if (FDColors.isDark) Color(0x33FFFFFF) else Color(0x1F000000))
                                } else {
                                    null
                                },
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = icono,
                                        contentDescription = null,
                                        tint = if (esSel) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = titulo,
                                        style = TextStyle(
                                            fontFamily = InterPremium,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (esSel) FontWeight.SemiBold else FontWeight.Medium,
                                            letterSpacing = (-0.2).sp
                                        ),
                                        color = if (esSel) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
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

        // ────── CONTENIDO ESPECÍFICO DEL MÉTODO SELECCIONADO ──────
        when {
            tabSeleccionado in opcionesDisponibles.indices -> {
                val optSel = opcionesDisponibles[tabSeleccionado]
                if (optSel.tipoId == "EFECTIVO") {
                    PanelPagoEfectivo(
                        uiState = uiState,
                        simboloMoneda = simboloMoneda,
                        instancia = optSel.instancia,
                        montoInput = montoInput,
                        opcionesDigitales = opcionesDisponibles.filter { it.tipoId != "EFECTIVO" },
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
            uiState.carrito.isNotEmpty() -> {
                RecordatorioSeleccionMetodo()
            }
        }
    }
}

/**
 * Recordatorio tranquilo que aparece mientras la cajera no elige con qué cobra.
 * No es un error ni un regaño: informa qué falta tocar y por qué importa (R10/R18).
 */
@Composable
private fun RecordatorioSeleccionMetodo() {
    Surface(
        color = FDColors.InputBackground.copy(alpha = 0.5f),
        shape = FDShapes.Small,
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Payments,
                contentDescription = null,
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Selecciona el método de cobro",
                    style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Toca con qué pagó el cliente. Así la caja y el reporte digital quedan exactos.",
                    style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                )
            }
        }
    }
}
