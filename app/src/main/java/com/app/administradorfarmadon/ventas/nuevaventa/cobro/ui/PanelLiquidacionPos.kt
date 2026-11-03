package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui.SelectorClientePOSInline
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import com.app.administradorfarmadon.ventas.nuevaventa.logica.ResultadoDocUi
import kotlinx.coroutines.launch
import java.util.Locale

import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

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
    onAsignarClienteManual: ((tipo: String, numero: String, nombre: String, direccion: String) -> Unit)? = null,
    onAbrirDialogoDescuento: () -> Unit,
    onAjustarDescuentoAlTope: () -> Unit,
    onActualizarLineasPago: (List<PagoVenta>) -> Unit,
    onConfirmarVenta: () -> Unit,
    onDescartarVentaExitosa: () -> Unit = {},
    onVerVenta: ((Venta) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 0.dp,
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
                    val metodoTexto = uiState.lineasPago.joinToString(", ") { it.nombreMetodo }
                    PanelProcesandoCobro(
                        monto = uiState.total,
                        metodo = metodoTexto,
                        simboloMoneda = simboloMoneda
                    )
                }
                uiState.ventaExitosa != null -> {
                    PanelExitoCobroIos(
                        venta = uiState.ventaExitosa,
                        simboloMoneda = simboloMoneda,
                        imprimiendoTicket = uiState.imprimiendoTicket,
                        errorImpresion = uiState.errorImpresion,
                        mensajeImpresion = uiState.mensajeImpresion,
                        onNuevaVenta = onDescartarVentaExitosa,
                        onVerVenta = { onVerVenta?.invoke(uiState.ventaExitosa) }
                    )
                }
                else -> {
                    val scrollState = rememberScrollState()
                    val coroutineScope = rememberCoroutineScope()
                    val onScrollAlFondo: () -> Unit = {
                        coroutineScope.launch {
                            scrollState.animateScrollTo(scrollState.maxValue)
                        }
                    }

                    // Opciones de métodos de pago mapeadas para el POS
                    val opcionesDisponibles = remember(uiState.metodosPagoDisponibles) {
                        uiState.metodosPagoDisponibles.mapIndexed { index, inst ->
                            val tipoInfo = TIPOS_PAGO_FIJOS.firstOrNull { it.id == inst.tipoId }
                            val nombreBase = tipoInfo?.nombre ?: inst.tipoId
                            val hayVarias = uiState.metodosPagoDisponibles.count { it.tipoId == inst.tipoId } > 1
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

                    // Opciones disponibles para completar el saldo restante en 1 solo toque
                    val opcionesRestantesParaMixto = remember(opcionesDisponibles, uiState.lineasPago) {
                        if (uiState.lineasPago.isEmpty()) emptyList()
                        else {
                            val tiposUsados = uiState.lineasPago.map { it.tipoId }.toSet()
                            val instanciasUsadas = uiState.lineasPago.map { it.instanciaId }.filter { it.isNotBlank() }.toSet()
                            opcionesDisponibles.filter { opt ->
                                if (opt.instancia != null && opt.instancia.id.isNotBlank()) {
                                    opt.instancia.id !in instanciasUsadas
                                } else {
                                    opt.tipoId !in tiposUsados
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // 1. Hero Total a Cobrar (Barra Apple clara, sobria y sin bloque negro agresivo)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (FDColors.isDark) Color(0xFF2C2C2E) else EstiloApple.fondoPista,
                                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0x33FFFFFF) else EstiloApple.bordeTarjeta),
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "TOTAL",
                                            style = TextStyle(
                                                fontFamily = InterPremium,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = 0.4.sp
                                            ),
                                            color = if (FDColors.isDark) Color.White.copy(alpha = 0.7f) else EstiloApple.textoSecundario
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (FDColors.isDark) Color.White.copy(alpha = 0.15f) else EstiloApple.fondoTarjeta,
                                            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color.Transparent else EstiloApple.bordeTarjeta)
                                        ) {
                                            Text(
                                                text = "${uiState.totalItems} ${if (uiState.totalItems == 1) "item" else "items"}",
                                                style = TextStyle(
                                                    fontFamily = InterPremium,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = (-0.1).sp,
                                                    color = if (FDColors.isDark) Color.White else EstiloApple.textoSecundario
                                                ),
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                        if (uiState.descuento > 0.0) {
                                            Text(
                                                text = "(- $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.descuento)})",
                                                style = TextStyle(
                                                    fontFamily = InterPremium,
                                                    fontSize = 10.5.sp,
                                                    color = Color(0xFFFF9F0A),
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = (-0.1).sp
                                                )
                                            )
                                        }
                                    }

                                    Text(
                                        text = "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.total)}",
                                        style = TextStyle(
                                            fontFamily = InterPremium,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.5).sp
                                        ),
                                        color = if (FDColors.isDark) Color.White else EstiloApple.textoTitulo
                                    )
                                }
                            }

                            // 2. CLIENTE Y FACTURACIÓN (Inline)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    onAsignarManual = onAsignarClienteManual
                                )

                                // Desglose Financiero (visible si hay descuento, redondeo o alerta para optimizar altura)
                                if (uiState.descuento > 0.0 || uiState.redondeo != 0.0 || uiState.descuentoInvalido || uiState.descuentoExcedeTope) {
                                    Surface(
                                        color = EstiloApple.fondoPista,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("Subtotal:", style = FDType.Body.copy(fontSize = 11.5.sp), color = FDColors.TextSecondary)
                                                Text(
                                                    "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.subtotal)}",
                                                    style = FDType.Numeric.copy(fontSize = 12.sp)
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
                                                        style = FDType.Body.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                                                    )
                                                    Text(
                                                        "Aplicar",
                                                        style = FDType.Body.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FDColors.Primary)
                                                    )
                                                }
                                                Text(
                                                    "- $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.descuento)}",
                                                    style = FDType.Numeric.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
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
                                                        style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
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
                                                        style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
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
                                                        style = FDType.Body.copy(fontSize = 11.5.sp),
                                                        color = FDColors.TextSecondary
                                                    )
                                                    val signo = if (uiState.redondeo > 0.0) "+" else "−"
                                                    val montoAbs = kotlin.math.abs(uiState.redondeo)
                                                    Text(
                                                        "$signo $simboloMoneda ${String.format(Locale.US, "%.2f", montoAbs)}",
                                                        style = FDType.Numeric.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. Método de cobro (Cápsula matriz unificada)
                            PanelMedioPagoInline(
                                uiState = uiState,
                                simboloMoneda = simboloMoneda,
                                onActualizarLineas = onActualizarLineasPago,
                                onScrollAlFondo = onScrollAlFondo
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
                                // Conexión lenta: la conexión existe, solo tarda. Los paneles
                                // NO se ocultan y la venta conserva su idempotencia (no duplicar).
                                if (uiState.conexionLenta && uiState.isOnline && uiState.carrito.isNotEmpty()) {
                                    Text(
                                        text = com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor.AVISO_CONEXION_LENTA_COMPLETO,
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
                                    uiState.carrito.isEmpty() -> "Cobrar"
                                    !uiState.checklist.todoListo -> "Apertura pendiente"
                                    uiState.descuentoInvalido -> "Descuento inválido"
                                    uiState.descuentoExcedeTope -> "Descuento excede tope"
                                    uiState.hayProblemasDisponibilidad -> "Stock no disponible"
                                    !uiState.recetaTodoVerificado -> "Verificar receta médica"
                                    !uiState.todosMetodosActivos -> "Método de pago inactivo"
                                    docFormatoMalBtn || rucMalBtn -> "Corregir documento"
                                    docFaltaBtn -> "Falta DNI o RUC"
                                    uiState.hayExcesoNoEfectivo -> "Exceso no efectivo"
                                    uiState.excedeVueltoMax -> "Vuelto excede máximo"
                                    uiState.lineasPago.isEmpty() && uiState.metodosPagoDisponibles.size > 1 ->
                                        "Selecciona el método de cobro"
                                    uiState.montoFaltante > 0.009 -> "Falta cubrir $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.montoFaltante)}"
                                    uiState.vuelto > 0.0 -> "Cobrar · Vuelto $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.vuelto)}"
                                    uiState.lineasPago.size > 1 -> "Cobrar $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.total)} (Mixto)"
                                    else -> "Cobrar $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.total)}"
                                }

                                val iconoBoton = when {
                                    uiState.puedeCobrar && !bloqueoMostrador -> Icons.Default.CheckCircle
                                    else -> Icons.Default.Lock
                                }

                                val botonHabilitado = uiState.puedeCobrar && !bloqueoMostrador && !uiState.procesandoCobro && !uiState.suspendiendoVenta && uiState.reanudandoVentaId == null && !uiState.vaciandoCarrito
                                val containerColor = if (botonHabilitado) EstiloApple.acento else EstiloApple.fondoPista

                                val hayFaltanteConOpciones = uiState.montoFaltante > 0.009 &&
                                    uiState.lineasPago.isNotEmpty() &&
                                    opcionesRestantesParaMixto.isNotEmpty()

                                if (hayFaltanteConOpciones) {
                                    // Dock inteligente de completar saldo en 1 toque (Fijo, 100% visible, reemplaza al botón bloqueado)
                                    DockCompletarSaldoFijo(
                                        uiState = uiState,
                                        opcionesRestantes = opcionesRestantesParaMixto,
                                        simboloMoneda = simboloMoneda,
                                        onCompletarConMetodo = { opt ->
                                            val primeraLinea = uiState.lineasPago.first()
                                            val segundaLinea = PagoVenta(
                                                tipoId = opt.tipoId,
                                                instanciaId = opt.instancia?.id ?: "",
                                                nombreMetodo = opt.nombre,
                                                monto = uiState.montoFaltante,
                                                numeroOperacion = ""
                                            )
                                            onActualizarLineasPago(listOf(primeraLinea, segundaLinea))
                                        }
                                    )
                                } else {
                                    if (uiState.lineasPago.size > 1) {
                                        TarjetaPagoMixtoConfirmado(
                                            uiState = uiState,
                                            simboloMoneda = simboloMoneda,
                                            onDeshacer = {
                                                val primeraLinea = uiState.lineasPago.first()
                                                onActualizarLineasPago(listOf(primeraLinea))
                                            }
                                        )
                                    }

                                    Button(
                                        onClick = onConfirmarVenta,
                                        enabled = botonHabilitado,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = containerColor,
                                            contentColor = Color.White,
                                            disabledContainerColor = EstiloApple.fondoPista,
                                            disabledContentColor = EstiloApple.grafito
                                        ),
                                        elevation = ButtonDefaults.buttonElevation(
                                            defaultElevation = 0.dp,
                                            pressedElevation = 0.dp
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(46.dp)
                                    ) {
                                        Icon(
                                            iconoBoton,
                                            contentDescription = null,
                                            tint = if (botonHabilitado) Color.White else EstiloApple.grafito,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = textoBoton,
                                            style = TextStyle(
                                                fontFamily = InterPremium,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = (-0.2).sp
                                            ),
                                            color = if (botonHabilitado) Color.White else EstiloApple.grafito
                                        )
                                        if (botonHabilitado) {
                                            Spacer(Modifier.width(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = Color.White.copy(alpha = 0.22f)
                                            ) {
                                                Text(
                                                    text = "Enter",
                                                    style = TextStyle(
                                                        fontFamily = InterPremium,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        letterSpacing = (-0.1).sp,
                                                        color = Color.White
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
