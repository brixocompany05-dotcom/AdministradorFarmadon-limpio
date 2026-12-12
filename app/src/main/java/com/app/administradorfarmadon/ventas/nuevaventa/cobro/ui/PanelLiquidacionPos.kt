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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.logica.CuentaCorrienteReglas
import com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui.PanelAbonoCuenta
import com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui.SelectorClientePOSInline
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import com.app.administradorfarmadon.ventas.nuevaventa.logica.ResultadoDocUi
import kotlinx.coroutines.launch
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
    onAsignarClienteManual: ((tipo: String, numero: String, nombre: String, direccion: String) -> Unit)? = null,
    onAbrirDialogoDescuento: () -> Unit,
    onAjustarDescuentoAlTope: () -> Unit,
    onToggleCanjearPuntos: () -> Unit = {},
    onActualizarLineasPago: (List<PagoVenta>) -> Unit,
    onConfirmarVenta: () -> Unit,
    onDescartarVentaExitosa: () -> Unit = {},
    onRegistrarAbonoCuenta: suspend (montoCentimos: Long, metodoTipoId: String, metodoNombre: String) -> Result<Unit> =
        { _, _, _ -> Result.failure(IllegalStateException("El abono no está disponible en esta pantalla.")) },
    onGuardarConfigCuenta: suspend (permiteFiado: Boolean, limiteCentimos: Long, plazoDias: Int) -> Result<Unit> =
        { _, _, _ -> Result.failure(IllegalStateException("La configuración no está disponible en esta pantalla.")) },
    modifier: Modifier = Modifier
) {
    var mostrarCuenta by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .fillMaxHeight()
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(EstiloApple.radioPanel),
            shadowElevation = EstiloApple.elevacionPanel,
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
                        tieneImpresoraConectada = uiState.tieneImpresora && !uiState.bluetoothApagado,
                        onNuevaVenta = onDescartarVentaExitosa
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
                                instancia = inst,
                                colorMarca = tipoInfo?.colorMarca ?: Color.Unspecified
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
                        // 1. HEROE FIJADO fuera del scroll: el TOTAL A COBRAR queda
                        // siempre visible, incluso con el teclado de efectivo abierto (R31).
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            TarjetaTotalCobro(
                                uiState = uiState,
                                simboloMoneda = simboloMoneda
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {

                            // 2. CLIENTE Y FACTURACIÓN (Inline)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val paisDoc = try {
                                    com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso.trim().uppercase()
                                } catch (_: Exception) { "" }
                                val documentoExigido = try {
                                    uiState.posConfig.documento.exigeDocumento(uiState.total, paisDoc)
                                } catch (_: Exception) { false }
                                SelectorClientePOSInline(
                                    cliente = uiState.cliente,
                                    documentoExigido = documentoExigido,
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

                                // Cuenta del cliente: SOLO si el dueño activó el
                                // módulo en esta sede. Apagado = ni rastro aquí.
                                // Sin crédito habilitado se dice claro, sin ofrecer nada.
                                if (uiState.posConfig.fiado.activo && uiState.cliente.esReal) {
                                    if (uiState.cuentaPermiteFiado || uiState.cuentaSaldoCentimos > 0L) {
                                        Surface(
                                            color = EstiloApple.fondoSubbloque,
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "Cuenta del cliente",
                                                        style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                                        color = FDColors.TextPrimary
                                                    )
                                                    if (uiState.cuentaSaldoCentimos > 0L) {
                                                        TextButton(
                                                            onClick = { mostrarCuenta = true },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                        ) {
                                                            Text(
                                                                text = "Abonar",
                                                                style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = FDColors.Primary)
                                                            )
                                                        }
                                                    }
                                                }
                                                FilaCuentaPos(
                                                    etiqueta = "Debe hoy",
                                                    valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", CuentaCorrienteReglas.montoDesdeCentimos(uiState.cuentaSaldoCentimos))}"
                                                )
                                                FilaCuentaPos(
                                                    etiqueta = "Límite",
                                                    valor = if (uiState.cuentaLimiteCentimos > 0L) {
                                                        "$simboloMoneda ${String.format(Locale.US, "%.2f", CuentaCorrienteReglas.montoDesdeCentimos(uiState.cuentaLimiteCentimos))}"
                                                    } else "Sin tope"
                                                )
                                                if (uiState.cuentaSaldoCentimos > 0L && uiState.cuentaProximoVencimientoMs > 0L) {
                                                    FilaCuentaPos(
                                                        etiqueta = "Vence",
                                                        valor = java.text.SimpleDateFormat("dd/MM/yyyy", Locale.US)
                                                            .format(java.util.Date(uiState.cuentaProximoVencimientoMs))
                                                    )
                                                }
                                                if (uiState.fiadoBloqueadoPorVencida) {
                                                    Text(
                                                        text = "Deuda vencida: abona para volver a fiar.",
                                                        style = EstiloApple.auxiliar.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            color = EstiloApple.ambar
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "Este cliente no tiene fiado habilitado en esta sede.",
                                            style = FDType.Body.copy(fontSize = 11.5.sp),
                                            color = FDColors.TextSecondary
                                        )
                                    }
                                }

                                // Puntos de fidelización: SOLO si el programa está activo y el cliente es real.
                                if (uiState.fidelizacionConfig.activo && uiState.cliente.esReal) {
                                    val puntosDisp = uiState.puntosClienteActual
                                    val puntosGanar = uiState.puntosAGanarEstaVenta
                                    val canje = uiState.resumenCanjePuntos
                                    val canjeActivo = uiState.canjearPuntosActivos && canje.esElegible
                                    Surface(
                                        color = EstiloApple.fondoSubbloque,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            width = if (canjeActivo) 1.dp else 0.5.dp,
                                            color = if (canjeActivo) EstiloApple.acento else EstiloApple.bordeSubbloque
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "Puntos del cliente: $puntosDisp pts",
                                                    style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                                    color = FDColors.TextPrimary
                                                )
                                                val subTxt = when {
                                                    canjeActivo -> "Canjeando ${uiState.puntosACanjear} pts (−$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.descuentoPorPuntos)})"
                                                    puntosGanar > 0L -> "Gana +$puntosGanar pt(s) con esta compra"
                                                    else -> "Mínimo ${uiState.fidelizacionConfig.puntosMinimosCanje} pts para canjear"
                                                }
                                                Text(
                                                    text = subTxt,
                                                    style = FDType.Caption.copy(fontSize = 11.5.sp),
                                                    color = if (canjeActivo) EstiloApple.acento else FDColors.TextSecondary
                                                )
                                            }
                                            if (canje.esElegible) {
                                                Surface(
                                                    onClick = onToggleCanjearPuntos,
                                                    shape = CircleShape,
                                                    color = if (canjeActivo) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.12f)
                                                ) {
                                                    Text(
                                                        text = if (canjeActivo) "Quitar canje" else "Canjear −$simboloMoneda ${String.format(Locale.US, "%.2f", canje.descuentoMonto)}",
                                                        color = if (canjeActivo) Color.White else EstiloApple.acento,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Desglose Financiero (visible si hay descuento, canje, redondeo o alerta para optimizar altura)
                                if (uiState.descuentoTotalAplicado > 0.0 || uiState.redondeo != 0.0 || uiState.descuentoInvalido || uiState.descuentoExcedeTope) {
                                    Surface(
                                        color = EstiloApple.fondoSubbloque,
                                        shape = RoundedCornerShape(EstiloApple.radioRecorte),
                                        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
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

                                            if (uiState.descuentoPorPuntos > 0.0) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        "Canje puntos (${uiState.puntosACanjear} pts):",
                                                        style = FDType.Body.copy(fontSize = 11.5.sp, color = EstiloApple.acento)
                                                    )
                                                    Text(
                                                        "- $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.descuentoPorPuntos)}",
                                                        style = FDType.Numeric.copy(fontSize = 12.sp, color = EstiloApple.acento)
                                                    )
                                                }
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
                                                        "Supera el tope de descuento de la sede.",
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
                        HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f), thickness = 0.5.dp)

                        Surface(
                            color = EstiloApple.fondoTarjeta,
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
                                    !uiState.todosMetodosActivos -> "Método de pago inactivo"
                                    docFormatoMalBtn || rucMalBtn -> "Corregir documento"
                                    docFaltaBtn -> "Falta DNI o RUC"
                                    uiState.hayExcesoNoEfectivo -> "Exceso no efectivo"
                                    uiState.montoFiadoCarritoCentimos > 0L && !uiState.posConfig.fiado.activo -> "Fiado apagado en esta sede"
                                    uiState.montoFiadoCarritoCentimos > 0L && uiState.cuentaCargando -> "Verificando cuenta…"
                                    uiState.montoFiadoCarritoCentimos > 0L && !uiState.cuentaPermiteFiado -> "Cliente sin fiado habilitado"
                                    uiState.fiadoExcedeLimite -> "Supera el límite de fiado"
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

                                Button(
                                    onClick = onConfirmarVenta,
                                    enabled = botonHabilitado,
                                    shape = RoundedCornerShape(99.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = containerColor,
                                        contentColor = Color.White,
                                        disabledContainerColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
                                        disabledContentColor = EstiloApple.grafito
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(
                                        defaultElevation = if (botonHabilitado) 2.dp else 0.dp,
                                        pressedElevation = 0.dp
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp)
                                ) {
                                    Icon(
                                        iconoBoton,
                                        contentDescription = null,
                                        tint = if (botonHabilitado) Color.White else EstiloApple.grafito,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = textoBoton,
                                        style = TextStyle(
                                            fontFamily = InterPremium,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.3).sp,
                                        ),
                                        color = if (botonHabilitado) Color.White else EstiloApple.grafito,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (botonHabilitado) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.White.copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                text = "Enter",
                                                style = TextStyle(
                                                    fontFamily = InterPremium,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = (-0.1).sp,
                                                    color = Color.White
                                                ),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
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

        if (mostrarCuenta) {
            val metodosAbono = remember(uiState.metodosPagoDisponibles) {
                val vistos = linkedMapOf<String, String>()
                uiState.metodosPagoDisponibles.forEach { inst ->
                    val tipoInfo = TIPOS_PAGO_FIJOS.firstOrNull { it.id == inst.tipoId }
                    vistos.putIfAbsent(inst.tipoId, tipoInfo?.nombre ?: inst.tipoId)
                }
                if (!vistos.containsKey("EFECTIVO")) vistos["EFECTIVO"] = "Efectivo"
                vistos.entries.map { it.key to it.value }
            }
            // Panel lateral (sin diálogo): fondo que cierra + inspector a la derecha.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.18f))
                    .clickable { mostrarCuenta = false }
            )
            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                PanelAbonoCuenta(
                    nombreCliente = uiState.cliente.nombre,
                    numeroDocumento = uiState.cliente.numeroDocumento,
                    saldoCentimos = uiState.cuentaSaldoCentimos,
                    limiteCentimos = uiState.cuentaLimiteCentimos,
                    proximoVencimientoMs = uiState.cuentaProximoVencimientoMs,
                    metodosAbono = metodosAbono,
                    simboloMoneda = simboloMoneda,
                    onCerrar = { mostrarCuenta = false },
                    onRegistrarAbono = onRegistrarAbonoCuenta
                )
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

/**
 * Héroe del panel de liquidación: total a cobrar estilo Apple Pay.
 *
 * Una sola superficie inset (R31: sin tarjetas dentro de tarjetas) con el monto
 * grande, el conteo de productos y el ahorro como único color de
 * estado (verde). No contiene acciones: solo informa.
 *
 * @param uiState Estado de la venta; se leen total, conteo y descuento.
 * @param simboloMoneda Símbolo monetario del negocio (F3).
 */
@Composable
private fun TarjetaTotalCobro(
    uiState: NuevaVentaUiState,
    simboloMoneda: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Total a cobrar",
                    style = EstiloApple.tituloGrupo.copy(fontSize = 12.5.sp),
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (uiState.descuento > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = EstiloApple.verde.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "Ahorro $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.descuento)}",
                            style = TextStyle(
                                fontFamily = InterPremium,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = EstiloApple.verde
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.total)}",
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoTitulo,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "${uiState.totalItems} ${if (uiState.totalItems == 1) "producto" else "productos"}",
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.1).sp
                    ),
                    color = EstiloApple.textoSecundario
                )
            }
        }
        HorizontalDivider(
            color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
            thickness = 0.5.dp
        )
    }
}

/** Fila etiqueta/valor tabular dentro de la tarjeta de la cuenta del cliente. */
@Composable
private fun FilaCuentaPos(etiqueta: String, valor: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = FDType.Body.copy(fontSize = 11.5.sp),
            color = FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = FDType.Numeric.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary
        )
    }
}
