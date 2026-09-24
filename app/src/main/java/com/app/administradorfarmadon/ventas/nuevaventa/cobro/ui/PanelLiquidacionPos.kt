package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui.SelectorClientePOSInline
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import com.app.administradorfarmadon.ventas.nuevaventa.logica.ResultadoDocUi
import java.util.Locale

/**
 * Panel Derecho (40%): Liquidación financiera en tiempo real, selección de tipo de comprobante,
 * cliente inline con consulta directa, métodos de pago configurados y botón primario de cobro.
 */
@Composable
fun PanelLiquidacionPos(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    bloqueoMostrador: Boolean,
    onConsultarDoc: (String) -> Unit,
    onAplicarResultadoDoc: (ResultadoDocUi.Encontrado) -> Unit,
    onLimpiarResultadoDoc: () -> Unit,
    onLimpiarCliente: () -> Unit,
    onAbrirManualCliente: () -> Unit,
    onAbrirDialogoDescuento: () -> Unit,
    onAjustarDescuentoAlTope: () -> Unit,
    onActualizarLineasPago: (List<PagoVenta>) -> Unit,
    onConfirmarVenta: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
    ) {
        Surface(
            color = FDColors.Surface,
            shape = FDShapes.Medium,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (bloqueoMostrador) {
                        Modifier
                            .blur(14.dp)
                            .alpha(0.15f)
                    } else {
                        Modifier
                    }
                )
        ) {
            when {
                uiState.procesandoCobro -> {
                    PanelProcesandoCobro()
                }
                else -> {
                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // 1. Hero Total a Cobrar
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "TOTAL A COBRAR",
                                    style = FDType.Label.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp
                                    ),
                                    color = FDColors.TextTertiary
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = simboloMoneda,
                                        style = FDType.Numeric.copy(fontSize = 18.sp, color = FDColors.TextSecondary)
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.2f", uiState.total),
                                        style = FDType.Numeric.copy(fontSize = 36.sp, fontWeight = FontWeight.Black),
                                        color = FDColors.TextPrimary
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    color = FDColors.InputBackground.copy(alpha = 0.6f),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.3f))
                                ) {
                                    Text(
                                        text = "${uiState.totalItems} PRODUCTO${if (uiState.totalItems == 1) "" else "S"}",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                                        style = FDType.Label.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            color = FDColors.TextSecondary
                                        )
                                    )
                                }
                            }

                            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f))

                            // 2. CLIENTE Y FACTURACIÓN (Inline)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SelectorClientePOSInline(
                                    cliente = uiState.cliente,
                                    consultando = uiState.consultandoDoc,
                                    resultadoDoc = uiState.resultadoConsultaDoc,
                                    esClienteRegistrado = uiState.cliente.numeroDocumento.isNotBlank() &&
                                        uiState.directorioClientes.any {
                                            it.numeroDocumento.filter { c -> c.isDigit() } == uiState.cliente.numeroDocumento.filter { c -> c.isDigit() }
                                        },
                                    onConsultarDoc = onConsultarDoc,
                                    onAplicarResultado = onAplicarResultadoDoc,
                                    onLimpiarResultado = onLimpiarResultadoDoc,
                                    onLimpiarCliente = onLimpiarCliente,
                                    onAbrirManual = onAbrirManualCliente
                                )

                                // Desglose Financiero
                                Surface(
                                    color = FDColors.InputBackground.copy(alpha = 0.35f),
                                    shape = FDShapes.Small,
                                    border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Subtotal:", style = FDType.Body.copy(fontSize = 12.sp), color = FDColors.TextSecondary)
                                            Text(
                                                "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.subtotal)}",
                                                style = FDType.Numeric.copy(fontSize = 12.5.sp)
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.clickable { if (uiState.carrito.isNotEmpty()) onAbrirDialogoDescuento() }
                                            ) {
                                                Text(
                                                    "Descuento ${if (uiState.subtotal > 0) String.format(Locale.US, "%.0f", (uiState.descuento / uiState.subtotal) * 100) else "0"}%:",
                                                    style = FDType.Body.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                                                )
                                                Text(
                                                    "Aplicar",
                                                    style = FDType.Body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = FDColors.Primary)
                                                )
                                            }
                                            Text(
                                                "- $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.descuento)}",
                                                style = FDType.Numeric.copy(fontSize = 12.5.sp, color = FDColors.TextSecondary)
                                            )
                                        }

                                        if (uiState.descuentoInvalido) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "El descuento supera al subtotal. Deja total en $simboloMoneda 0.00.",
                                                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                                    color = FDColors.Error,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(onClick = onAbrirDialogoDescuento) {
                                                    Text("Corregir", style = FDType.Caption.copy(fontWeight = FontWeight.Bold), color = FDColors.Primary)
                                                }
                                            }
                                        } else if (uiState.descuentoExcedeTope) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "Supera el tope (${uiState.posConfig.descuento.maxPct}% / $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.posConfig.descuento.maxMonto)}).",
                                                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                                    color = FDColors.Error,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(onClick = onAjustarDescuentoAlTope) {
                                                    Text("Ajustar", style = FDType.Caption.copy(fontWeight = FontWeight.Bold), color = FDColors.Primary)
                                                }
                                            }
                                        }

                                        if (uiState.redondeo != 0.0) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "Redondeo:",
                                                    style = FDType.Body.copy(fontSize = 12.sp),
                                                    color = FDColors.TextSecondary
                                                )
                                                val signo = if (uiState.redondeo > 0.0) "+" else "−"
                                                val montoAbs = kotlin.math.abs(uiState.redondeo)
                                                Text(
                                                    "$signo $simboloMoneda ${String.format(Locale.US, "%.2f", montoAbs)}",
                                                    style = FDType.Numeric.copy(fontSize = 12.5.sp, color = FDColors.TextSecondary)
                                                )
                                            }
                                        }

                                        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Total:", style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Black), color = FDColors.TextPrimary)
                                            Text(
                                                "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.total)}",
                                                style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Black, color = FDColors.Primary)
                                            )
                                        }
                                    }
                                }
                            }

                            // 3. MEDIO DE PAGO (Pestañas + Panel con Muesca)
                            PanelMedioPagoInline(
                                uiState = uiState,
                                simboloMoneda = simboloMoneda,
                                onActualizarLineas = onActualizarLineasPago
                            )
                        }

                        // 4. Botón Operacional de Cobro FIJO ABAJO (fuera del scroll)
                        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f), thickness = 0.5.dp)

                        Surface(
                            color = FDColors.Surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Detector silencioso de impresora (R3/R15): avisa ANTES de cobrar
                                    // con una línea amable. Sin impresora igual se vende, sin trabas.
                                    val impresoraLista = uiState.tieneImpresora && !uiState.bluetoothApagado
                                    Surface(
                                        color = if (impresoraLista) FDColors.Success.copy(alpha = 0.08f)
                                        else FDColors.Warning.copy(alpha = 0.10f),
                                        shape = CircleShape,
                                        border = BorderStroke(
                                            1.dp,
                                            if (impresoraLista) FDColors.Success.copy(alpha = 0.4f)
                                            else FDColors.Warning.copy(alpha = 0.45f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                if (impresoraLista) Icons.Default.Print else Icons.Default.WarningAmber,
                                                contentDescription = null,
                                                tint = if (impresoraLista) FDColors.Success else FDColors.Warning,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (impresoraLista) "Impresora lista"
                                                else "Sin impresora · igual puedes vender",
                                                style = FDType.Caption.copy(
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                    }
                                // Conexión lenta: la conexión existe, solo tarda. Los paneles
                                // NO se ocultan y la venta conserva su idempotencia (no duplicar).
                                if (uiState.conexionLenta && uiState.isOnline && uiState.carrito.isNotEmpty()) {
                                    Text(
                                        text = "${com.app.administradorfarmadon.appconexioninternet.MensajesConexion.TITULO_LENTA}. ${com.app.administradorfarmadon.appconexioninternet.MensajesConexion.MENSAJE_LENTA}",
                                        style = FDType.Caption.copy(fontSize = 11.sp),
                                        color = FDColors.Warning
                                    )
                                }
                                val tipoCliBtn = uiState.cliente.tipoDocumento.trim().uppercase()
                                val paisCobroBtn = try {
                                    com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso.trim().uppercase()
                                } catch (_: Exception) { "" }
                                val docLimpioBtn = try {
                                    com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
                                        .normalizarDocumento(paisCobroBtn, uiState.cliente.numeroDocumento).trim()
                                } catch (_: Exception) { uiState.cliente.numeroDocumento.trim() }
                                val docFormatoMalBtn = docLimpioBtn.isNotBlank() && tipoCliBtn != "NINGUNO" &&
                                    !com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig
                                        .validaFormatoDocumento(tipoCliBtn, docLimpioBtn, paisCobroBtn)
                                val rucMalBtn = tipoCliBtn == "RUC" && docLimpioBtn.length == 11 &&
                                    com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig.esPeru(paisCobroBtn) &&
                                    !com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig.esRucValido(docLimpioBtn)
                                val docFaltaBtn = try {
                                    uiState.cliente.esConsumidorFinal &&
                                        uiState.posConfig.documento.exigeDocumento(uiState.total, paisCobroBtn)
                                } catch (_: Exception) { false }
                                val textoBoton = when {
                                    uiState.carrito.isEmpty() -> "COBRAR"
                                    !uiState.checklist.todoListo -> "APERTURA PENDIENTE"
                                    uiState.descuentoInvalido -> "DESCUENTO INVÁLIDO"
                                    uiState.descuentoExcedeTope -> "DESCUENTO EXCEDE TOPE"
                                    uiState.hayProblemasDisponibilidad -> "STOCK NO DISPONIBLE"
                                    !uiState.recetaTodoVerificado -> "VERIFICAR RECETA EN CARRITO"
                                    !uiState.todosMetodosActivos -> "MÉTODO DE PAGO INACTIVO"
                                    docFormatoMalBtn || rucMalBtn -> "CORREGIR DOCUMENTO"
                                    docFaltaBtn -> "FALTA DNI/RUC"
                                    uiState.hayExcesoNoEfectivo -> "EXCESO NO EFECTIVO"
                                    uiState.excedeVueltoMax -> "VUELTO EXCEDE MÁXIMO"
                                    uiState.montoFaltante > 0.009 -> "FALTA CUBRIR $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.montoFaltante)}"
                                    uiState.vuelto > 0.0 -> "COBRAR · VUELTO $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.vuelto)}"
                                    else -> "COBRAR $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.total)}"
                                }

                                val iconoBoton = when {
                                    uiState.puedeCobrar && !bloqueoMostrador -> Icons.Default.CheckCircle
                                    else -> Icons.Default.Lock
                                }

                                val botonHabilitado = uiState.puedeCobrar && !bloqueoMostrador && !uiState.procesandoCobro && !uiState.suspendiendoVenta && uiState.reanudandoVentaId == null && !uiState.vaciandoCarrito
                                val containerColor = if (botonHabilitado) FDColors.Success else FDColors.InputBackground.copy(alpha = 0.6f)

                                Button(
                                    onClick = onConfirmarVenta,
                                    enabled = botonHabilitado,
                                    shape = FDShapes.Medium,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = containerColor,
                                        contentColor = Color.White,
                                        disabledContainerColor = FDColors.InputBackground.copy(alpha = 0.6f),
                                        disabledContentColor = FDColors.TextTertiary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                ) {
                                    Icon(
                                        iconoBoton,
                                        contentDescription = null,
                                        tint = if (botonHabilitado) Color.White else FDColors.TextTertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = textoBoton,
                                        style = FDType.Label.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = if (botonHabilitado) Color.White else FDColors.TextTertiary
                                    )
                                }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Si el mostrador está bloqueado (caja cerrada o turno vencido): panel derecho no interactivo (R1/R3/R14)
        if (bloqueoMostrador) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FDColors.Surface.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = true,
                        onClick = {} // Intercepta clics para blindar el panel derecho
                    )
            )
        }
    }
}
