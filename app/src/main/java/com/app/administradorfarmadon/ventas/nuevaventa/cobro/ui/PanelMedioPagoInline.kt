package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.Locale

/**
 * Selector y orquestador inline de métodos de pago en el POS de Farmadon.
 * Permite alternar limpiamente entre Efectivo, Pagos Electrónicos Directos (Yape, Plin, Tarjeta, Transferencia)
 * y Pago Mixto multilínea.
 */
@Composable
fun PanelMedioPagoInline(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    onActualizarLineas: (List<PagoVenta>) -> Unit
) {
    val metodosActivos = uiState.metodosPagoDisponibles

    val opcionesDisponibles = remember(metodosActivos) {
        val lista = mutableListOf<OpcionMetodoPagoUi>()
        if (metodosActivos.isNotEmpty()) {
            val agrupados = metodosActivos.groupBy { it.tipoId }
            agrupados.forEach { (tipoId, instancias) ->
                val tipoInfo = TIPOS_PAGO_FIJOS.firstOrNull { it.id == tipoId }
                val inst = instancias.firstOrNull()
                val nombre = tipoInfo?.nombre ?: tipoId
                val icono = tipoInfo?.icono ?: Icons.Outlined.Payments
                lista.add(OpcionMetodoPagoUi(id = tipoId, nombre = nombre, icono = icono, instancia = inst))
            }
        }
        lista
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

    val permitirPagoMixto = opcionesDisponibles.size > 1
    val idxPagoMixto = if (permitirPagoMixto) opcionesDisponibles.size else -1

    var tabSeleccionado by rememberSaveable(opcionesDisponibles.map { it.id }.joinToString(",")) {
        val primero = uiState.lineasPago.firstOrNull()
        if (permitirPagoMixto && (uiState.lineasPago.size > 1 || (uiState.lineasPago.size == 1 && (primero?.monto ?: 0.0) < uiState.total - 0.009))) {
            mutableIntStateOf(idxPagoMixto)
        } else {
            val idxEncontrado = opcionesDisponibles.indexOfFirst { it.id == primero?.tipoId }
            mutableIntStateOf(if (idxEncontrado >= 0) idxEncontrado else 0)
        }
    }

    LaunchedEffect(opcionesDisponibles, idxPagoMixto) {
        if (tabSeleccionado >= opcionesDisponibles.size && (idxPagoMixto == -1 || tabSeleccionado != idxPagoMixto)) {
            tabSeleccionado = 0
        }
    }

    LaunchedEffect(uiState.lineasPago, opcionesDisponibles, permitirPagoMixto) {
        val lineas = uiState.lineasPago
        if (lineas.isEmpty()) return@LaunchedEffect
        if (permitirPagoMixto && tabSeleccionado == idxPagoMixto) return@LaunchedEffect
        if (lineas.size > 1) {
            if (permitirPagoMixto && tabSeleccionado != idxPagoMixto) tabSeleccionado = idxPagoMixto
        } else {
            val idxReal = opcionesDisponibles.indexOfFirst { it.id == lineas.first().tipoId }
            if (idxReal >= 0 && tabSeleccionado != idxReal && tabSeleccionado < opcionesDisponibles.size) {
                tabSeleccionado = idxReal
            }
        }
    }

    var montoInput by remember(uiState.total, tabSeleccionado) {
        val actual = uiState.lineasPago.firstOrNull()?.monto ?: uiState.total
        mutableStateOf(if (actual > 0.0) String.format(Locale.US, "%.2f", actual) else "")
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "MEDIO DE PAGO",
            style = FDType.Label.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            color = FDColors.TextTertiary
        )

        // ────── SELECTOR EN CUADRÍCULA VISIBLE (2 columnas) ──────
        val itemsOpciones = opcionesDisponibles.mapIndexed { idx, opt ->
            Triple(idx, opt.nombre, opt.icono)
        } + if (permitirPagoMixto) listOf(Triple(idxPagoMixto, "Pago mixto", Icons.AutoMirrored.Outlined.CompareArrows)) else emptyList()

        val filasOpciones = remember(itemsOpciones) {
            itemsOpciones.chunked(2)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filasOpciones.forEach { fila ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    fila.forEach { (idx, titulo, icono) ->
                        val esSel = tabSeleccionado == idx
                        val bgTab = if (esSel) FDColors.Primary else FDColors.InputBackground
                        val fgTab = if (esSel) FDColors.PrimaryText else FDColors.TextSecondary

                        Surface(
                            onClick = {
                                val anteriorTab = tabSeleccionado
                                tabSeleccionado = idx
                                val total = uiState.total
                                if (idx < opcionesDisponibles.size) {
                                    val opt = opcionesDisponibles[idx]
                                    onActualizarLineas(
                                        listOf(
                                            PagoVenta(
                                                tipoId = opt.id,
                                                instanciaId = opt.instancia?.id ?: "",
                                                nombreMetodo = opt.nombre,
                                                monto = total,
                                                numeroOperacion = ""
                                            )
                                        )
                                    )
                                    montoInput = String.format(Locale.US, "%.2f", total)
                                } else if (permitirPagoMixto && idx == idxPagoMixto) {
                                    if (anteriorTab != idxPagoMixto) {
                                        onActualizarLineas(emptyList())
                                    }
                                }
                            },
                            enabled = !uiState.procesandoCobro,
                            color = bgTab,
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, if (esSel) FDColors.Primary else FDColors.Border.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = icono,
                                    contentDescription = null,
                                    tint = fgTab,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = titulo,
                                    style = FDType.Label.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (esSel) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = fgTab,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (fila.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // ────── CONTENIDO ESPECÍFICO DEL MÉTODO SELECCIONADO ──────
        if (tabSeleccionado < opcionesDisponibles.size) {
            val optSel = opcionesDisponibles[tabSeleccionado]
            if (optSel.id == "EFECTIVO") {
                PanelPagoEfectivo(
                    uiState = uiState,
                    simboloMoneda = simboloMoneda,
                    instancia = optSel.instancia,
                    montoInput = montoInput,
                    onMontoInputChange = { montoInput = it },
                    onActualizarLineas = onActualizarLineas
                )
            } else {
                PanelPagoDirecto(
                    uiState = uiState,
                    simboloMoneda = simboloMoneda,
                    tipoId = optSel.id,
                    nombreMetodo = optSel.nombre,
                    icono = optSel.icono,
                    instancia = optSel.instancia,
                    onActualizarLineas = onActualizarLineas
                )
            }
        } else {
            PanelPagoMixto(
                uiState = uiState,
                simboloMoneda = simboloMoneda,
                opcionesDisponibles = opcionesDisponibles,
                onActualizarLineas = onActualizarLineas
            )
        }
    }
}
