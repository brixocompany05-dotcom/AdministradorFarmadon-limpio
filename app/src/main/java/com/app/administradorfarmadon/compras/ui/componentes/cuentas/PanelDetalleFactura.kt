package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual
import com.app.administradorfarmadon.compras.logica.InfoVencimientoHumano
import com.app.administradorfarmadon.compras.logica.SubpestanaFactura
import com.app.administradorfarmadon.compras.logica.calcularVencimientoHumano
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualFactura
import com.app.administradorfarmadon.compras.logica.facturaConEstadoSinRespaldo
import com.app.administradorfarmadon.compras.logica.facturaSaldada
import com.app.administradorfarmadon.compras.logica.generarMensajeWhatsAppEstadoCuenta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import java.util.Locale

/**
 * Panel derecho de detalle de una factura de compra.
 *
 * Jerarquía nueva: identidad del documento arriba, saldo siempre visible en el
 * hero, pestañas de consulta y acciones al pie. En tablet chica el detalle
 * ocupa toda la pantalla y ofrece volver al directorio.
 */
@Composable
fun PanelDetalleFactura(
    factura: FacturaCompra?,
    simboloMoneda: String,
    procesandoPago: Boolean,
    procesandoNotaCredito: Boolean = false,
    onAbrirDialogoAbono: (FacturaCompra) -> Unit,
    onAbrirDialogoProrroga: (FacturaCompra) -> Unit,
    onAbrirDialogoNotaCredito: (FacturaCompra) -> Unit,
    onAbrirDialogoAnular: (FacturaCompra) -> Unit,
    mostrarVolver: Boolean = false,
    onVolver: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) FDColors.BorderStrong else FDColors.Border),
        modifier = modifier.fillMaxSize()
    ) {
        if (factura == null) {
            FacturaSinSeleccion()
        } else {
            DetalleFacturaContenido(
                factura = factura,
                simboloMoneda = simboloMoneda,
                procesandoPago = procesandoPago,
                procesandoNotaCredito = procesandoNotaCredito,
                onAbrirDialogoAbono = onAbrirDialogoAbono,
                onAbrirDialogoProrroga = onAbrirDialogoProrroga,
                onAbrirDialogoNotaCredito = onAbrirDialogoNotaCredito,
                onAbrirDialogoAnular = onAbrirDialogoAnular,
                mostrarVolver = mostrarVolver,
                onVolver = onVolver
            )
        }
    }
}

/** Estado de reposo cuando todavía no se eligió una factura. */
@Composable
private fun FacturaSinSeleccion() {
    val s = recordarMedidaAdaptativa()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(s.padCardLarge),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(FDColors.Primary.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = FDColors.Primary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "SELECCIONA UNA FACTURA",
                style = FDType.Heading3.copy(fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Elige un comprobante del directorio para revisar su saldo, sus productos y sus pagos.",
                style = FDType.BodySmall.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Las facturas vencidas se marcan en rojo.",
                style = FDType.Caption.copy(fontSize = 10.5.sp),
                color = FDColors.TextTertiary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DetalleFacturaContenido(
    factura: FacturaCompra,
    simboloMoneda: String,
    procesandoPago: Boolean,
    procesandoNotaCredito: Boolean = false,
    onAbrirDialogoAbono: (FacturaCompra) -> Unit,
    onAbrirDialogoProrroga: (FacturaCompra) -> Unit,
    onAbrirDialogoNotaCredito: (FacturaCompra) -> Unit,
    onAbrirDialogoAnular: (FacturaCompra) -> Unit,
    mostrarVolver: Boolean,
    onVolver: () -> Unit
) {
    val s = recordarMedidaAdaptativa()
    val contexto = LocalContext.current
    val estadoVisual = clasificarEstadoVisualFactura(factura)
    val colorEstado = colorEstadoFacturaVisual(estadoVisual)
    val vencimiento = calcularVencimientoHumano(factura)
    val saldo = factura.saldoPendienteReal
    val total = factura.totalEfectivo
    val abonado = factura.totalAbonadoReal
    val saldada = facturaSaldada(factura)
    val sinRespaldo = facturaConEstadoSinRespaldo(factura)
    val esPagada = saldada
    val esContado = factura.esContado
    val estadoMostrado = when {
        sinRespaldo -> "Revisar"
        saldada && (estadoVisual == EstadoFacturaVisual.PENDIENTE ||
            estadoVisual == EstadoFacturaVisual.VENCIDA ||
            estadoVisual == EstadoFacturaVisual.CONTADO_VENCIDO) -> "Pagada"
        else -> estadoVisual.rotulo
    }
    val colorMostrado = when {
        sinRespaldo -> FDColors.Warning
        saldada && (estadoVisual == EstadoFacturaVisual.PENDIENTE ||
            estadoVisual == EstadoFacturaVisual.VENCIDA ||
            estadoVisual == EstadoFacturaVisual.CONTADO_VENCIDO) -> FDColors.Success
        else -> colorEstado
    }

    var subpestanaSeleccionada by remember(factura.id) { mutableStateOf(SubpestanaFactura.INFORMACION) }
    var menuAbierto by remember(factura.id) { mutableStateOf(false) }
    val scrollDetalle = rememberScrollState()
    LaunchedEffect(factura.id, subpestanaSeleccionada) {
        scrollDetalle.scrollTo(0)
    }

    val pagoLegado = factura.abonos.isEmpty() && factura.montoPagado > 0.01
    val conteoPagos = factura.abonos.size +
        factura.ajustesFactura.size +
        if (pagoLegado || (esContado && esPagada && factura.abonos.isEmpty())) 1 else 0

    Column(modifier = Modifier.fillMaxSize()) {
        CabeceraDetalleFactura(
            factura = factura,
            estadoTexto = estadoMostrado,
            colorEstado = colorMostrado,
            procesandoPago = procesandoPago,
            mostrarVolver = mostrarVolver,
            onVolver = onVolver,
            onCompartir = { compartirEstadoCuenta(contexto, factura, simboloMoneda) },
            onProrrogar = { onAbrirDialogoProrroga(factura) },
            onAnular = { onAbrirDialogoAnular(factura) },
            menuAbierto = menuAbierto,
            onMenuAbiertoChange = { menuAbierto = it },
            puedeProrrogar = !factura.esAnulada && !esContado && !esPagada &&
                !sinRespaldo && estadoVisual != EstadoFacturaVisual.SIN_MONTO
        )

        SeparadorFino()

        HeroSaldoFactura(
            factura = factura,
            estadoVisual = estadoVisual,
            colorEstado = colorMostrado,
            vencimiento = vencimiento,
            saldo = saldo,
            total = total,
            abonado = abonado,
            simboloMoneda = simboloMoneda
        )

        RielSubpestanasFactura(
            seleccionada = subpestanaSeleccionada,
            conteoProductos = factura.items.size,
            conteoPagos = conteoPagos,
            onSeleccionar = { subpestanaSeleccionada = it }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollDetalle)
                .padding(s.padCard),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (subpestanaSeleccionada) {
                SubpestanaFactura.INFORMACION -> SeccionDatosFactura(
                    factura = factura,
                    simboloMoneda = simboloMoneda
                )
                SubpestanaFactura.PRODUCTOS -> SeccionProductosFacturados(
                    factura = factura,
                    simboloMoneda = simboloMoneda
                )
                SubpestanaFactura.HISTORIAL_PAGOS -> SeccionHistorialPagos(
                    factura = factura,
                    simboloMoneda = simboloMoneda
                )
            }
        }

        PieAccionesFactura(
            factura = factura,
            estadoVisual = estadoVisual,
            procesandoPago = procesandoPago,
            procesandoNotaCredito = procesandoNotaCredito,
            onAbrirDialogoAbono = onAbrirDialogoAbono,
            onAbrirDialogoNotaCredito = onAbrirDialogoNotaCredito
        )
    }
}

/** Cabecera: identidad del documento, estado y acciones secundarias. */
@Composable
private fun CabeceraDetalleFactura(
    factura: FacturaCompra,
    estadoTexto: String,
    colorEstado: Color,
    procesandoPago: Boolean,
    mostrarVolver: Boolean,
    onVolver: () -> Unit,
    onCompartir: () -> Unit,
    onProrrogar: () -> Unit,
    onAnular: () -> Unit,
    menuAbierto: Boolean,
    onMenuAbiertoChange: (Boolean) -> Unit,
    puedeProrrogar: Boolean
) {
    val s = recordarMedidaAdaptativa()
    val puedeAnular = !factura.esAnulada
    val hayMenu = puedeProrrogar || puedeAnular

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoTarjeta)
            .padding(
                start = if (mostrarVolver) 4.dp else 16.dp,
                end = 12.dp,
                top = 10.dp,
                bottom = 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (mostrarVolver) {
            IconButton(onClick = onVolver, modifier = Modifier.size(s.btnMediumH)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver al directorio",
                    tint = FDColors.TextPrimary,
                    modifier = Modifier.size(s.iconSmall)
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Factura ${factura.numeroFactura.ifBlank { "S/N" }}",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = colorEstado.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(0.5.dp, colorEstado.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = estadoTexto,
                        style = EstiloApple.auxiliar.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                        color = colorEstado,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = buildString {
                    append(factura.proveedorNombre.ifBlank { "PROVEEDOR SIN NOMBRE" })
                    if (factura.rucProveedor.isNotBlank()) append(" · RUC ${factura.rucProveedor}")
                },
                style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Emitida ${factura.fechaEmision.ifBlank { "—" }} · Recepción ${factura.fechaRegistro.ifBlank { "—" }}",
                style = EstiloApple.auxiliar.copy(fontSize = 10.sp),
                color = FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Acciones superiores en pastilla/caja redondeada estilo Apple
        Surface(
            onClick = onCompartir,
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, if (FDColors.isDark) FDColors.BorderStrong else Color(0x1F000000)),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = "Compartir estado de cuenta",
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (hayMenu) {
            Box {
                Surface(
                    onClick = { onMenuAbiertoChange(true) },
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (FDColors.isDark) FDColors.BorderStrong else Color(0x1F000000)),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Más acciones de la factura",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = menuAbierto,
                    onDismissRequest = { onMenuAbiertoChange(false) },
                    containerColor = FDColors.SurfaceElevated
                ) {
                    if (puedeProrrogar) {
                        DropdownMenuItem(
                            enabled = !procesandoPago,
                            text = {
                                Text(
                                    text = "Prorrogar vencimiento",
                                    style = FDType.Body.copy(fontSize = 12.5.sp),
                                    color = FDColors.TextPrimary
                                )
                            },
                            onClick = {
                                onMenuAbiertoChange(false)
                                onProrrogar()
                            }
                        )
                    }
                    if (puedeAnular) {
                        DropdownMenuItem(
                            enabled = !procesandoPago,
                            text = {
                                Text(
                                    text = "Anular factura",
                                    style = FDType.Body.copy(fontSize = 12.5.sp),
                                    color = FDColors.Error
                                )
                            },
                            onClick = {
                                onMenuAbiertoChange(false)
                                onAnular()
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Hero de saldo estilo Apple Wallet / Recibo: sin estridencias, limpio y profesional. */
@Composable
private fun HeroSaldoFactura(
    factura: FacturaCompra,
    estadoVisual: EstadoFacturaVisual,
    colorEstado: Color,
    vencimiento: InfoVencimientoHumano,
    saldo: Double,
    total: Double,
    abonado: Double,
    simboloMoneda: String
) {
    val esAnulada = estadoVisual == EstadoFacturaVisual.ANULADA
    val sinMonto = estadoVisual == EstadoFacturaVisual.SIN_MONTO
    val saldada = facturaSaldada(factura)
    val sinRespaldo = facturaConEstadoSinRespaldo(factura)
    val esPagada = saldada

    Surface(
        color = if (FDColors.isDark) Color(0xFF1E1E20) else Color(0xFFF6F6F9),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (FDColors.isDark) FDColors.BorderStrong else Color(0x1F000000)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Etiqueta superior
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (esPagada) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF248A3D),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "FACTURA COMPLETAMENTE CANCELADA",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                            color = Color(0xFF248A3D)
                        )
                    } else if (esAnulada) {
                        Text(
                            text = "DOCUMENTO ANULADO",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                            color = FDColors.Error
                        )
                    } else if (vencimiento.esVencido) {
                        Text(
                            text = "SALDO VENCIDO",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                            color = FDColors.Error
                        )
                    } else {
                        Text(
                            text = "SALDO PENDIENTE",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                            color = EstiloApple.acento
                        )
                    }
                }

                // Cifra principal
                val cifraPrincipal = when {
                    esAnulada -> formatoMonedaDetalle(simboloMoneda, 0.0)
                    sinMonto -> "Sin monto"
                    esPagada -> formatoMonedaDetalle(simboloMoneda, total)
                    else -> formatoMonedaDetalle(simboloMoneda, saldo)
                }

                Text(
                    text = cifraPrincipal,
                    style = FDType.NumericLg.copy(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp),
                    color = FDColors.TextPrimary,
                    maxLines = 1
                )

                // Subtexto explicativo
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (esPagada) "Saldo pendiente actual:" else "Total de la factura:",
                        style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = if (esPagada) formatoMonedaDetalle(simboloMoneda, 0.0) else formatoMonedaDetalle(simboloMoneda, total),
                        style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                        color = if (esPagada) Color(0xFF248A3D) else FDColors.TextPrimary
                    )
                }
            }

            // Sello derecho estilo Apple
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (esPagada) {
                    Surface(
                        color = Color(0xFF34C759).copy(alpha = 0.12f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, Color(0xFF34C759).copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color(0xFF248A3D),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "PAGADA",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                color = Color(0xFF248A3D)
                            )
                        }
                    }
                    val fechaLiquidada = factura.fechaRegistro.ifBlank { factura.fechaEmision }
                    if (fechaLiquidada.isNotBlank()) {
                        Text(
                            text = "Cancelada el $fechaLiquidada",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = FDColors.TextTertiary
                        )
                    }
                } else if (!esAnulada && !sinMonto) {
                    val colorVence = when {
                        vencimiento.esVencido -> FDColors.Error
                        vencimiento.esAlertaPronta -> FDColors.Warning
                        else -> FDColors.TextSecondary
                    }
                    Surface(
                        color = colorVence.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.5.dp, colorVence.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = vencimiento.textoTarjeta,
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = colorVence,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Riel de pestañas del detalle estilo Apple Segmented Control. */
@Composable
private fun RielSubpestanasFactura(
    seleccionada: SubpestanaFactura,
    conteoProductos: Int,
    conteoPagos: Int,
    onSeleccionar: (SubpestanaFactura) -> Unit
) {
    Surface(
        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFEBEBF0),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SubpestanaFactura.entries.forEach { pestana ->
                val esSeleccionada = seleccionada == pestana
                val titulo = when (pestana) {
                    SubpestanaFactura.INFORMACION -> "Resumen y Datos"
                    SubpestanaFactura.PRODUCTOS -> "Productos"
                    SubpestanaFactura.HISTORIAL_PAGOS -> "Historial de Pagos"
                }
                val conteo = when (pestana) {
                    SubpestanaFactura.INFORMACION -> -1
                    SubpestanaFactura.PRODUCTOS -> conteoProductos
                    SubpestanaFactura.HISTORIAL_PAGOS -> conteoPagos
                }
                Surface(
                    onClick = { onSeleccionar(pestana) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (esSeleccionada) {
                        if (FDColors.isDark) Color(0xFF3A3A3C) else Color.White
                    } else {
                        Color.Transparent
                    },
                    shadowElevation = if (esSeleccionada) 1.dp else 0.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = titulo,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 12.sp,
                                fontWeight = if (esSeleccionada) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (esSeleccionada) FDColors.TextPrimary else FDColors.TextSecondary
                        )
                        if (conteo >= 0) {
                            Spacer(Modifier.width(5.dp))
                            Surface(
                                color = if (esSeleccionada) EstiloApple.acento.copy(alpha = 0.12f) else Color(0x14000000),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "$conteo",
                                    style = EstiloApple.auxiliar.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = if (esSeleccionada) EstiloApple.acento else FDColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Pie de acciones estilo Apple: jerarquía balanceada y sin botones gigantes desproporcionados. */
@Composable
private fun PieAccionesFactura(
    factura: FacturaCompra,
    estadoVisual: EstadoFacturaVisual,
    procesandoPago: Boolean,
    procesandoNotaCredito: Boolean = false,
    onAbrirDialogoAbono: (FacturaCompra) -> Unit,
    onAbrirDialogoNotaCredito: (FacturaCompra) -> Unit
) {
    val esAnulada = factura.esAnulada
    val saldada = facturaSaldada(factura)
    val esCubierta = factura.esCubiertaPorNotaCredito || factura.esCubiertaPorCredito
    val sinMonto = estadoVisual == EstadoFacturaVisual.SIN_MONTO
    val puedePagar = !esAnulada && !saldada && !esCubierta && !sinMonto && !factura.esTotalmentePagada
    val tieneImporteAjustable = (factura.totalPapel - factura.totalAjustes) > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
    val puedeNota = !esAnulada && !sinMonto && tieneImporteAjustable

    Surface(
        color = if (FDColors.isDark) Color(0xFF1E1E20) else Color(0xFFF9F9FB),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) FDColors.BorderStrong else Color(0x1A000000))
    ) {
        if (!puedePagar && !puedeNota) {
            val mensajeInactivo = when {
                esAnulada -> "Factura anulada · solo consulta."
                sinMonto -> "Sin monto de papel registrado."
                // Un solo mensaje para el mismo hecho: no queda nada por pagar
                // ni por acreditar (se retiró el duplicado de "sin saldo ajustable").
                esCubierta || !tieneImporteAjustable ->
                    "Cubierta por notas de crédito · no queda saldo por pagar ni por acreditar."
                else -> "Documento totalmente liquidado."
            }
            Text(
                text = mensajeInactivo,
                style = EstiloApple.cuerpo.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                color = FDColors.TextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (puedePagar) {
                    FDBotonPrimario(
                        texto = "REGISTRAR PAGO",
                        onClick = { onAbrirDialogoAbono(factura) },
                        icono = Icons.Default.AddCard,
                        habilitado = !procesandoPago
                    )
                } else {
                    Text(
                        text = "Documento completamente conciliado y pagado",
                        style = EstiloApple.cuerpo.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        color = FDColors.TextSecondary
                    )
                }

                if (puedeNota) {
                    Surface(
                        onClick = { onAbrirDialogoNotaCredito(factura) },
                        enabled = !procesandoPago && !procesandoNotaCredito,
                        shape = RoundedCornerShape(10.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(1.dp, if (FDColors.isDark) FDColors.BorderStrong else Color(0x26000000))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Nota de Crédito",
                                style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Copia el estado de cuenta y abre WhatsApp; si no hay app, deja el texto copiado. */
private fun compartirEstadoCuenta(
    contexto: Context,
    factura: FacturaCompra,
    simboloMoneda: String
) {
    val texto = generarMensajeWhatsAppEstadoCuenta(
        factura = factura,
        sucursalNombre = SessionManager.sucursalNombre,
        simboloMoneda = simboloMoneda
    )
    val clipboard = contexto.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Factura ${factura.numeroFactura}", texto))
    try {
        val uri = "https://api.whatsapp.com/send?text=${android.net.Uri.encode(texto)}"
        contexto.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(uri)))
        android.widget.Toast.makeText(contexto, "Resumen copiado y abriendo WhatsApp…", android.widget.Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        android.widget.Toast.makeText(contexto, "Resumen copiado al portapapeles", android.widget.Toast.LENGTH_SHORT).show()
    }
}

/** Formato de dinero del detalle, consistente con la lista. */
private fun formatoMonedaDetalle(simbolo: String, monto: Double): String =
    "$simbolo " + String.format(Locale.US, "%,.2f", monto)
