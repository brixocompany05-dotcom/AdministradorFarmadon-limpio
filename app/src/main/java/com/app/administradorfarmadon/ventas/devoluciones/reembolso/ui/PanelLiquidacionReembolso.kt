package com.app.administradorfarmadon.ventas.devoluciones.reembolso.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.ui.FDMotivoDropdown
import com.app.administradorfarmadon.ventas.compartido.ui.POSSurfacePanel
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesUiState
import java.util.Locale

/**
 * PANEL 4 · "Resumen y Liquidación" (R1, R3, R6, R14).
 * Verbo: RESUMIR Y COBRAR.
 * Contenido con scroll vertical; botón de confirmación anclado siempre visible abajo.
 */
@Composable
fun PanelLiquidacionReembolso(
    uiState: DevolucionesUiState,
    simboloMoneda: String,
    onMotivoChange: (String) -> Unit,
    onMetodoReembolsoChange: (String) -> Unit,
    onMetodoNuevoChange: (String) -> Unit,
    onConfirmarDevolucion: () -> Unit,
    onConfirmarCambio: () -> Unit,
    onCompletarVentaPendiente: () -> Unit = {},
    onDescartarCambioPendiente: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ocupado = uiState.procesandoDevolucion || uiState.procesandoCambio
    val scrollState = rememberScrollState()

    POSSurfacePanel(
        titulo = "Resumen y Liquidación",
        modifier = modifier
    ) {
        val venta = uiState.ventaSeleccionada
        val pendienteActivo = uiState.cambioPendiente

        if (pendienteActivo != null && (venta == null || uiState.totalItemsADevolver == 0)) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = FDColors.InputBackground,
                        shape = FDShapes.Small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "CAMBIO PENDIENTE ${pendienteActivo.devolucion.numeroCompleto}",
                                style = FDType.Body.copy(fontWeight = FontWeight.Black),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                if (pendienteActivo.errorVenta.isNotBlank()) pendienteActivo.errorVenta
                                else "Elige qué se lleva el cliente en el panel Qué Se Lleva y completa la venta.",
                                style = FDType.Caption,
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FDBotonPrimario(
                        texto = if (uiState.procesandoCambio) "COMPLETANDO VENTA..." else "COMPLETAR VENTA DEL CAMBIO",
                        onClick = onCompletarVentaPendiente,
                        icono = Icons.AutoMirrored.Filled.AssignmentReturn,
                        habilitado = !uiState.procesandoCambio && !uiState.procesandoDevolucion,
                        cargando = uiState.procesandoCambio,
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                    TextButton(
                        onClick = onDescartarCambioPendiente,
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Queda como reembolso simple",
                            style = FDType.Label.copy(fontWeight = FontWeight.Bold),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }
        } else if (venta == null || uiState.totalItemsADevolver == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.AssignmentReturn,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = FDColors.TextTertiary.copy(alpha = 0.3f)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Sin Ítems Seleccionados",
                    style = FDType.Heading3.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                    color = FDColors.TextSecondary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Marca los productos y cantidades a devolver en el panel Qué Devuelve.",
                    style = FDType.Body,
                    color = FDColors.TextTertiary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Contenido scrollable
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1) RESUMEN (solo lectura)
                    if (uiState.itemsNuevos.isNotEmpty()) {
                        // Resumen Modo Cambio
                        Surface(
                            color = FDColors.InputBackground.copy(alpha = 0.6f),
                            shape = FDShapes.Medium,
                            border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Lo que devuelve (${uiState.totalItemsADevolver} u.)",
                                        style = FDType.Body.copy(fontSize = 12.sp),
                                        color = FDColors.TextSecondary
                                    )
                                    Text(
                                        "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.montoReembolsoCalculado)}",
                                        style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Lo que se lleva (${uiState.itemsNuevos.sumOf { it.cantidad }} u.)",
                                        style = FDType.Body.copy(fontSize = 12.sp),
                                        color = FDColors.TextSecondary
                                    )
                                    Text(
                                        "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.totalNuevos)}",
                                        style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary
                                    )
                                }

                                val neto = uiState.netoCambio
                                if (!neto.esNetoUnico && neto.metodoDevuelto.isNotBlank() && neto.metodoNuevo.isNotBlank()) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Métodos:", style = FDType.Caption, color = FDColors.Warning)
                                        Text("${neto.metodoDevuelto} / ${neto.metodoNuevo}", style = FDType.Caption.copy(fontWeight = FontWeight.Bold), color = FDColors.Warning)
                                    }
                                }

                                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "RESULTADO:",
                                        style = FDType.Body.copy(fontWeight = FontWeight.Black, fontSize = 12.5.sp),
                                        color = FDColors.TextPrimary,
                                        modifier = Modifier.weight(1f, fill = false),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    val colorResultado = when {
                                        neto.esCobroAdicional -> FDColors.Success
                                        neto.esReembolso -> FDColors.Error
                                        else -> FDColors.Primary
                                    }
                                    Text(
                                        "$simboloMoneda ${String.format(Locale.US, "%.2f", kotlin.math.abs(neto.montoDiferencia))}",
                                        style = FDType.Numeric.copy(
                                            fontWeight = FontWeight.Black,
                                            fontSize = 18.sp,
                                            color = colorResultado
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    } else {
                        // Resumen Solo Reembolso
                        Surface(
                            color = FDColors.InputBackground.copy(alpha = 0.6f),
                            shape = FDShapes.Medium,
                            border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Devolución (${uiState.totalItemsADevolver} u.)",
                                        style = FDType.Body.copy(fontSize = 12.sp),
                                        color = FDColors.TextSecondary
                                    )
                                    Text(
                                        "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.montoBrutoDevolucion)}",
                                        style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary
                                    )
                                }
                                if (uiState.factorDescuento < 0.999) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Ajuste por descuento/redondeo", style = FDType.Caption, color = FDColors.Warning)
                                        val dif = uiState.montoBrutoDevolucion - uiState.montoReembolsoCalculado
                                        Text("- $simboloMoneda ${String.format(Locale.US, "%.2f", dif)}", style = FDType.Numeric.copy(fontSize = 12.sp, color = FDColors.Warning))
                                    }
                                }

                                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "TOTAL A REEMBOLSAR:",
                                        style = FDType.Body.copy(fontWeight = FontWeight.Black, fontSize = 12.sp),
                                        color = FDColors.TextPrimary,
                                        modifier = Modifier.weight(1f, fill = false),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.montoReembolsoCalculado)}",
                                        style = FDType.Numeric.copy(fontWeight = FontWeight.Black, fontSize = 18.sp, color = FDColors.Error),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Detalle informativo del pago original (R17)
                    val textoPagosOriginales = venta.pagos.filter { it.monto > 0.0 }.joinToString(" · ") { pago ->
                        val nombre = pago.nombreMetodo.ifBlank {
                            TIPOS_PAGO_FIJOS.firstOrNull { it.id == pago.tipoId }?.nombre ?: pago.tipoId
                        }.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                        "$nombre $simboloMoneda ${String.format(Locale.US, "%.2f", pago.monto)}"
                    }
                    if (textoPagosOriginales.isNotBlank()) {
                        Text(
                            text = "Pagó con: $textoPagosOriginales",
                            style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    // 2) Aviso de venta de otro turno (si aplica)
                    if (uiState.esDevolucionOtroTurno) {
                        Surface(
                            color = FDColors.Warning.copy(alpha = 0.1f),
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.History, null, tint = FDColors.Warning, modifier = Modifier.size(18.dp))
                                Text(
                                    uiState.textoOrigenDevolucion,
                                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.Warning
                                )
                            }
                        }
                    }

                    // 3) Motivo Obligatorio
                    FDMotivoDropdown(
                        label = "MOTIVO DE DEVOLUCIÓN *",
                        motivos = CatalogoMotivosCaja.MOTIVOS_DEVOLUCION,
                        seleccionado = uiState.motivo,
                        onSeleccionar = onMotivoChange,
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // 4) Método de Reembolso
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "MÉTODO DE REEMBOLSO",
                            style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                            color = FDColors.TextTertiary
                        )
                        if (uiState.metodosReembolsoDisponibles.isEmpty()) {
                            val mensajeVacio = if (uiState.metodosPagoDisponibles.any { it.tipoId == "TARJETA_POS" }) {
                                "Solo hay Tarjeta (POS) activa; activa Efectivo, Yape o Billetera para poder reembolsar."
                            } else {
                                "No hay formas de pago activas para reembolso en esta sede."
                            }
                            Surface(
                                color = FDColors.Warning.copy(alpha = 0.08f),
                                shape = FDShapes.Small,
                                border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.WarningAmber, null, tint = FDColors.Warning, modifier = Modifier.size(18.dp))
                                    Text(
                                        mensajeVacio,
                                        style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.TextPrimary
                                    )
                                }
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(uiState.metodosReembolsoDisponibles) { instancia ->
                                    val sel = instancia.id == uiState.instanciaReembolsoId
                                    val tipoInfo = TIPOS_PAGO_FIJOS.firstOrNull { it.id == instancia.tipoId }
                                    val nombre = tipoInfo?.nombre ?: instancia.tipoId

                                    Surface(
                                        onClick = { onMetodoReembolsoChange(instancia.id) },
                                        enabled = !ocupado,
                                        color = if (sel) FDColors.Primary else FDColors.InputBackground,
                                        shape = FDShapes.Small,
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                            Text(
                                                nombre,
                                                style = FDType.Label.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = if (sel) FontWeight.Black else FontWeight.Bold
                                                ),
                                                color = if (sel) FDColors.PrimaryText else FDColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (uiState.efectivoInsuficienteEnCaja) {
                            Surface(
                                color = FDColors.ErrorSubtle,
                                shape = FDShapes.Small,
                                border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        null,
                                        tint = FDColors.Error,
                                        modifier = Modifier.size(18.dp).padding(top = 2.dp)
                                    )
                                    Text(
                                        "Efectivo insuficiente en caja: hay $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.estadoCaja.efectivoEsperado)}. Puedes devolver por Yape o billetera.",
                                        style = FDType.Caption.copy(color = FDColors.Error, fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 15.sp)
                                    )
                                }
                            }
                        }

                    // 5) Método con que se cobra lo nuevo (solo cambio)
                    if (uiState.itemsNuevos.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "MÉTODO CON QUE SE COBRA LO NUEVO",
                                style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                                color = FDColors.TextTertiary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(uiState.metodosPagoDisponibles) { instancia ->
                                    val sel = instancia.id == uiState.metodoNuevoSeleccionado?.id
                                    val tipoInfo = TIPOS_PAGO_FIJOS.firstOrNull { it.id == instancia.tipoId }
                                    val nombre = tipoInfo?.nombre ?: instancia.tipoId
                                    Surface(
                                        onClick = { onMetodoNuevoChange(instancia.id) },
                                        enabled = !ocupado,
                                        color = if (sel) FDColors.Primary else FDColors.InputBackground,
                                        shape = FDShapes.Small,
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                            Text(
                                                nombre,
                                                style = FDType.Label.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = if (sel) FontWeight.Black else FontWeight.Bold
                                                ),
                                                color = if (sel) FDColors.PrimaryText else FDColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6) Bloque de cambio pendiente (si existe en servidor o memoria)
                    val pend = uiState.cambioPendiente
                    if (pend != null) {
                        Surface(
                            color = FDColors.WarningSubtle,
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "NC ${pend.devolucion.numeroCompleto} EMITIDA · VENTA POR COMPLETAR",
                                    style = FDType.Label.copy(fontWeight = FontWeight.Black, fontSize = 11.sp),
                                    color = FDColors.Warning
                                )
                                Text(
                                    if (pend.errorVenta.isNotBlank()) pend.errorVenta else "La devolución ya fue registrada en servidor. Falta emitir la venta del cambio.",
                                    style = FDType.Caption.copy(fontSize = 11.sp),
                                    color = FDColors.TextPrimary
                                )
                            }
                        }
                    }
                }

                // 7) Botón anclado abajo (siempre visible)
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val pendiente = uiState.cambioPendiente
                    if (pendiente != null) {
                        FDBotonPrimario(
                            texto = if (uiState.procesandoCambio) "COMPLETANDO VENTA..." else "COMPLETAR VENTA DEL CAMBIO",
                            onClick = onCompletarVentaPendiente,
                            icono = Icons.AutoMirrored.Filled.AssignmentReturn,
                            habilitado = !uiState.procesandoCambio && !uiState.procesandoDevolucion,
                            cargando = uiState.procesandoCambio,
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        )
                        TextButton(
                            onClick = onDescartarCambioPendiente,
                            enabled = !ocupado,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Queda como reembolso simple",
                                style = FDType.Label.copy(fontWeight = FontWeight.Bold),
                                color = FDColors.TextSecondary
                            )
                        }
                    } else if (uiState.itemsNuevos.isNotEmpty()) {
                        val textoCambio = when {
                            uiState.procesandoCambio -> "PROCESANDO CAMBIO..."
                            !uiState.cajaAbierta -> "CAJA CERRADA"
                            uiState.estadoCaja.esTurnoVencido -> "TURNO VENCIDO · SOLO CIERRE"
                            uiState.efectivoInsuficienteEnCaja -> "EFECTIVO INSUFICIENTE EN CAJA"
                            !uiState.recetaNuevosOk -> "VERIFICAR RECETA DE LO NUEVO"
                            else -> "CONFIRMAR CAMBIO"
                        }
                        FDBotonPrimario(
                            texto = textoCambio,
                            onClick = onConfirmarCambio,
                            icono = Icons.AutoMirrored.Filled.AssignmentReturn,
                            habilitado = uiState.puedeConfirmarCambio,
                            cargando = uiState.procesandoCambio,
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        )
                    } else {
                        val textoBtn = when {
                            uiState.procesandoDevolucion -> "PROCESANDO DEVOLUCIÓN..."
                            !uiState.cajaAbierta -> "CAJA CERRADA"
                            uiState.estadoCaja.esTurnoVencido -> "TURNO VENCIDO · SOLO CIERRE"
                            uiState.efectivoInsuficienteEnCaja -> "EFECTIVO INSUFICIENTE EN CAJA"
                            else -> "CONFIRMAR DEVOLUCIÓN ($simboloMoneda ${String.format(Locale.US, "%.2f", uiState.montoReembolsoCalculado)})"
                        }
                        FDBotonPrimario(
                            texto = textoBtn,
                            onClick = onConfirmarDevolucion,
                            icono = Icons.AutoMirrored.Filled.AssignmentReturn,
                            habilitado = uiState.puedeRegistrarDevolucion,
                            cargando = uiState.procesandoDevolucion,
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        )
                    }
                }
            }
        }
    }
}
}
