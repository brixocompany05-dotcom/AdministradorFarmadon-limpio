package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.verticalScroll
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.Calendar
import compose.icons.feathericons.Check
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.FileText
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.app.administradorfarmadon.compras.pagos.ui.PagosMixtosEditor
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.compras.saldoafavor.ui.SaldoAFavorBanner
import com.app.administradorfarmadon.compras.ui.componentes.comun.DialogoFechaCompletaComprasPadre
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.CreditoDisponibleNota
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Panel derecho de liquidación para la recepción física de compras bajo la regla R31
 * «Interfaz Táctil, Visual y Silenciosa» (estándar 2026: Apple HIG + Linear + Stripe).
 *
 * Funciona como un ticket financiero moderno de una sola pieza:
 * - Superficie Bento de una sola capa con aire generoso (`padding` de 20.dp y bloques con 16.dp).
 * - Medidores visuales (barra de balance dividida en tiempo real) en lugar de párrafos explicativos.
 * - Edición directa del total según factura con números tabulares (`tnum`).
 * - Selección táctil de métodos de pago tipo Apple Pay y botón único de asentamiento fijo al pie.
 */
@Composable
fun RecepcionPanelLiquidacion(
    estado: RecepcionMercaderiaEstado,
    simboloMoneda: String,
    procesando: Boolean,
    errorServidor: String?,
    errorIndiceLotes: String?,
    rootY: Float,
    onLiquidacionYChange: (Float) -> Unit,
    onConfirmarDescuadreYAsentar: () -> Unit,
    modifier: Modifier = Modifier,
    presenciaAjena: String? = null,
    tecladoAbierto: Boolean = false,
    /** Notas y devoluciones que formaron el saldo a favor. */
    creditosSaldoAFavor: List<CreditoDisponibleNota> = emptyList()
) {
    // Regla única de edición (R25/R26): la define el estado de la recepción.
    val edicionLibre = !estado.edicionBloqueada(procesando, presenciaAjena)

    val scrollLiquidacion = rememberScrollState()
    val alcanceLiquidacion = rememberCoroutineScope()
    val focusComprobante = remember { FocusRequester() }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioPanel),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollLiquidacion)
                    .padding(
                        start = 20.dp,
                        top = if (tecladoAbierto) 12.dp else 18.dp,
                        end = 20.dp,
                        bottom = if (tecladoAbierto) 72.dp else 190.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── CABECERA SILENCIOSA (TÍTULO + SELECTOR SIN/CON FACTURA) ──
                var quiereFacturaManual by remember(estado) {
                    mutableStateOf(!estado.esSinComprobanteActual && estado.numeroFactura.isNotBlank())
                }
                LaunchedEffect(estado.numeroFactura, estado.esSinComprobanteActual, estado.usarSaldoAFavor) {
                    if ((!estado.esSinComprobanteActual && estado.numeroFactura.isNotBlank()) || estado.usarSaldoAFavor) {
                        quiereFacturaManual = true
                    }
                }
                val mostrarCamposComprobante = estado.facturaContinua ||
                    quiereFacturaManual ||
                    estado.usarSaldoAFavor ||
                    (!estado.esSinComprobanteActual && estado.numeroFactura.isNotBlank())

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Liquidación",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = FDColors.TextPrimary
                    )
                    if (estado.facturaContinua) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InsigniaCapsula(
                                texto = "Entrega parcial",
                                color = FDColors.TextSecondary
                            )
                            if (edicionLibre) {
                                Text(
                                    text = "Otra factura",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EstiloApple.acento,
                                    modifier = Modifier.clickable {
                                        quiereFacturaManual = true
                                        estado.activarOtraFacturaEnParcial()
                                    }
                                )
                            }
                        }
                    } else {
                        val modoDoc = if (mostrarCamposComprobante) {
                            "CON_FACTURA"
                        } else {
                            "SIN_FACTURA"
                        }
                        SegmentoAppleControl(
                            segmentos = listOf(
                                SegmentoApple("SIN_FACTURA", "Sin factura"),
                                SegmentoApple("CON_FACTURA", "Con factura")
                            ),
                            seleccionado = modoDoc,
                            onSeleccion = { modo ->
                                if (edicionLibre) {
                                    if (modo == "SIN_FACTURA") {
                                        quiereFacturaManual = false
                                        estado.activarModoSinFactura()
                                    } else {
                                        quiereFacturaManual = true
                                    }
                                }
                            },
                            compacta = true,
                            colorPista = EstiloApple.fondoPista
                        )
                    }
                }

                if (estado.puedeUsarOtraFacturaEnParcial && estado.usarNuevaFacturaEnParcial && edicionLibre) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Comprobante independiente para esta entrega",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Volver a ${estado.numeroFacturaPrevia}",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.acento,
                            modifier = Modifier.clickable {
                                quiereFacturaManual = true
                                estado.volverAFacturaPreviaEnParcial()
                            }
                        )
                    }
                } else if (!estado.puedeUsarOtraFacturaEnParcial &&
                    estado.tieneEntregasPreviasSinComprobante &&
                    mostrarCamposComprobante
                ) {
                    Text(
                        text = "Solo cubre lo recibido en esta entrega (la entrega anterior quedó sin comprobante).",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary
                    )
                }

                var mostrarDatePickerEmision by remember { mutableStateOf(false) }

                if (mostrarDatePickerEmision) {
                    DialogoFechaCompletaComprasPadre(
                        fechaActual = estado.fechaEmisionPapel.ifBlank { null },
                        titulo = "Fecha de emisión del comprobante",
                        soloPasadasOHoy = true,
                        onFechaSeleccionada = { estado.onFechaEmisionPapelChanged(it) },
                        onDismissRequest = { mostrarDatePickerEmision = false }
                    )
                }

                var mostrarDatePickerVencimiento by remember { mutableStateOf(false) }

                if (mostrarDatePickerVencimiento) {
                    DialogoFechaCompletaComprasPadre(
                        fechaActual = estado.fechaVencimientoPagoManual?.ifBlank { null },
                        titulo = "Fecha de vencimiento del pago",
                        soloFuturasOHoy = true,
                        fechaMinima = estado.fechaEmisionPapel.ifBlank { null },
                        onFechaSeleccionada = { estado.onFechaVencimientoPagoManualChanged(it) },
                        onDismissRequest = { mostrarDatePickerVencimiento = false }
                    )
                }

                LaunchedEffect(estado.totalCostoCalculado, estado.montoFacturaManual, estado.usarSaldoAFavor, estado.condicionPago) {
                    if (estado.condicionPago == "Contado") {
                        estado.sincronizarPagoContado()
                    }
                }

                // ── BLOQUE 1: COMPROBANTE FÍSICO (2 WIDGETS EN FILA O NOTA SIN FACTURA) ──
                if (!mostrarCamposComprobante) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Ingreso sin comprobante · sin deuda",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        InsigniaCapsula(
                            texto = estado.fechaEmisionFinal,
                            color = FDColors.TextSecondary
                        )
                    }
                } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { onLiquidacionYChange(it.positionInRoot().y - rootY + 40f) },
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Celda izquierda: N° Factura o Guía
                        Column(
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 54.dp)
                                .visibleSobreTeclado(62.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(EstiloApple.fondoPista)
                                .then(
                                    when {
                                        estado.esFacturaDuplicada -> Modifier.border(1.dp, EstiloApple.rojo, RoundedCornerShape(12.dp))
                                        estado.usarSaldoAFavor && estado.numeroFactura.isBlank() -> Modifier.border(1.2.dp, EstiloApple.acento, RoundedCornerShape(12.dp))
                                        else -> Modifier
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (estado.usarSaldoAFavor && estado.numeroFactura.isBlank()) {
                                    "Comprobante · para aplicar saldo"
                                } else {
                                    "Comprobante"
                                },
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = when {
                                    estado.esFacturaDuplicada -> EstiloApple.rojo
                                    estado.usarSaldoAFavor && estado.numeroFactura.isBlank() -> EstiloApple.acento
                                    else -> FDColors.TextTertiary
                                },
                                maxLines = 1
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.FileText,
                                    contentDescription = null,
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                                val estadoFactura = rememberTextoSincronizado(estado.numeroFactura) { estado.onFacturaChanged(it) }
                                BasicTextFieldAutoAjustable(
                                    value = estadoFactura.value,
                                    onValueChange = { estadoFactura.onValueChange(it) },
                                    enabled = edicionLibre && !estado.facturaContinua,
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(focusComprobante)
                                        .vioraKeyboard(
                                            idCampo = "rec_num_factura",
                                            etiqueta = "N° de comprobante",
                                            valorActual = estadoFactura.value.text,
                                            modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                                            habilitado = edicionLibre && !estado.facturaContinua,
                                            placeholder = "F001-0000",
                                            longitudMaxima = 40,
                                            alCambiarValor = { estadoFactura.onTextoDirecto(it) }
                                        ),
                                    textStyle = EstiloApple.cuerpo.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (edicionLibre && !estado.facturaContinua) FDColors.TextPrimary else FDColors.TextSecondary
                                    ),
                                    cursorBrush = SolidColor(EstiloApple.acento),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Next,
                                        autoCorrectEnabled = false
                                    ),
                                    decorationBox = { campo ->
                                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                            if (estado.numeroFactura.isEmpty()) {
                                                Text(
                                                    text = "F001-0000 (opcional)",
                                                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                                                    color = FDColors.TextTertiary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            campo()
                                        }
                                    }
                                )
                            }
                        }

                        // Celda derecha: Emisión
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(EstiloApple.fondoPista)
                                .then(
                                    if (estado.fechaEmisionInvalida) {
                                        Modifier.border(1.dp, EstiloApple.rojo, RoundedCornerShape(12.dp))
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(enabled = edicionLibre && !estado.facturaContinua) {
                                    mostrarDatePickerEmision = true
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Emisión",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = if (estado.fechaEmisionInvalida) EstiloApple.rojo else FDColors.TextTertiary,
                                    maxLines = 1
                                )
                                if (!estado.facturaContinua && estado.fechaEmisionPapel.isNotBlank()) {
                                    Text(
                                        text = "Hoy",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = EstiloApple.acento,
                                        modifier = Modifier.clickable(enabled = edicionLibre) {
                                            estado.onFechaEmisionPapelChanged("")
                                        }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = estado.fechaEmisionFinal,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (estado.fechaEmisionInvalida) EstiloApple.rojo else FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = FeatherIcons.Calendar,
                                    contentDescription = "Cambiar fecha de emisión",
                                    tint = if (estado.fechaEmisionInvalida) EstiloApple.rojo else FDColors.TextTertiary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    if (estado.esFacturaDuplicada) {
                        Text(
                            text = "Ya registrada en otra orden de este proveedor",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = EstiloApple.rojo
                        )
                    }
                    if (estado.fechaEmisionInvalida) {
                        Text(
                            text = "Fecha inválida o futura",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = EstiloApple.rojo
                        )
                    }
                }
                }

                // Avance contra factura previa continuada (solo si ya existía un total fijo distinto).
                val papel = estado.verdadFactura.papel ?: 0.0
                val recibidoAcumulado = estado.verdadFactura.recibido
                if (estado.facturaContinua && estado.verdadFactura.hayPapel && papel > 0.01 && kotlin.math.abs(estado.verdadFactura.diferencia) > 0.01) {
                    MedidorBalanceFacturaApple(
                        simboloMoneda = simboloMoneda,
                        recibido = recibidoAcumulado,
                        papel = papel,
                        esExceso = estado.hayDescuadrePapel
                    )
                }

                // Saldo a favor del proveedor: se ubica antes de elegir condición/métodos de pago
                // para descontarlo de arriba hacia abajo. Si falta el N° de factura, activarlo
                // abre "Con factura" y lleva el foco directo a Comprobante sin bloquear ni hacer volver.
                val esSinPapel = estado.esSinComprobanteActual || estado.numeroFactura.isBlank()
                if (!estado.esPedidoSinProveedor) {
                    val necesitaFactura = esSinPapel
                    SaldoAFavorBanner(
                        liquidacion = estado.liquidacionSaldoAFavor,
                        usar = estado.usarSaldoAFavor,
                        onUsarChange = { activar ->
                            if (activar && necesitaFactura) {
                                quiereFacturaManual = true
                                estado.onUsarSaldoAFavorChanged(true)
                                alcanceLiquidacion.launch {
                                    scrollLiquidacion.animateScrollTo(0)
                                    delay(90L)
                                    focusComprobante.requestFocus()
                                }
                            } else {
                                estado.onUsarSaldoAFavorChanged(activar)
                            }
                        },
                        simboloMoneda = simboloMoneda,
                        soloLectura = !edicionLibre,
                        aplicable = !necesitaFactura,
                        esperandoComprobante = necesitaFactura,
                        motivoNoAplicable = if (estado.usarSaldoAFavor && necesitaFactura) {
                            "Saldo listo · escribe el N° de comprobante arriba para descontarlo"
                        } else if (necesitaFactura) {
                            "Al activar se abrirá el campo de comprobante arriba"
                        } else {
                            ""
                        },
                        creditos = creditosSaldoAFavor,
                        montoAPagar = if (estado.condicionPago == "Contado") {
                            estado.montoPagoContadoSugerido
                        } else {
                            null
                        }
                    )
                }

                // ── BLOQUE 3: CONDICIÓN Y MÉTODO DE PAGO (APPLE PAY TICKET) ──
                if (!esSinPapel) {
                    SeparadorFino()

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val puedeCambiarCondicion = !estado.facturaContinua && edicionLibre && !estado.esPedidoSinProveedor

                        if (!estado.facturaContinua && !estado.esPedidoSinProveedor) {
                            SegmentoAppleControl(
                                segmentos = listOf(
                                    SegmentoApple("Contado", "Al Contado"),
                                    SegmentoApple("Crédito", "Al Crédito")
                                ),
                                seleccionado = estado.condicionPago,
                                onSeleccion = { cond ->
                                    if (puedeCambiarCondicion) {
                                        estado.onCondicionPagoChanged(cond)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colorPista = EstiloApple.fondoPista
                            )
                        }

                        val netoAPagar = estado.liquidacionSaldoAFavor.netoAPagar

                        if (estado.condicionPago == "Crédito") {
                            // Píldoras táctiles de plazo (15, 30, 45, 60 días + calendario)
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val anchoPlazos = maxWidth
                                val textoDias = { d: Int -> if (anchoPlazos < 300.dp) "${d}d" else "$d días" }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(15, 30, 45, 60).forEach { dias ->
                                        val selDias = estado.diasCredito == dias
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (selDias) EstiloApple.segmentoActivo else EstiloApple.fondoPista
                                                )
                                                .then(
                                                    if (selDias) {
                                                        Modifier.border(
                                                            0.5.dp,
                                                            FDColors.Border,
                                                            RoundedCornerShape(10.dp)
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .toqueApple(enabled = edicionLibre && !estado.facturaContinua) {
                                                    estado.onDiasCreditoChanged(dias)
                                                }
                                                .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = textoDias(dias),
                                                style = EstiloApple.auxiliar.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = if (selDias) FontWeight.SemiBold else FontWeight.Medium
                                                ),
                                                color = if (selDias) FDColors.TextPrimary else FDColors.TextSecondary,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    val esManual = estado.tieneFechaVencimientoFija
                                    Box(
                                        modifier = Modifier
                                            .weight(0.75f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (esManual) EstiloApple.segmentoActivo else EstiloApple.fondoPista
                                            )
                                            .then(
                                                if (esManual) {
                                                    Modifier.border(
                                                        0.5.dp,
                                                        FDColors.Border,
                                                        RoundedCornerShape(10.dp)
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .toqueApple(enabled = edicionLibre && !estado.facturaContinua) {
                                                mostrarDatePickerVencimiento = true
                                            }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = FeatherIcons.Calendar,
                                            contentDescription = "Fecha exacta",
                                            tint = if (esManual) EstiloApple.acento else FDColors.TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            FilaResumenApple(
                                etiqueta = "Vencimiento",
                                valor = estado.fechaVencimientoPagoVisible ?: "Elige plazo",
                                destacada = estado.fechaVencimientoPagoVisible != null
                            )
                        } else {
                            // Contado
                            if (!estado.facturaSinTotalFijo && netoAPagar <= 0.0 &&
                                (estado.totalFacturaFinal > 0.0 || estado.montoPagadoAntes > 0.0)
                            ) {
                                // Factura ya pagada al 100% o cubierta por saldo a favor: insignia compacta
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(EstiloApple.fondoPista)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(EstiloApple.verde)
                                        )
                                        Text(
                                            text = if (estado.saldoAFavorAplicado > 0.0) {
                                                "Cubierto con saldo a favor"
                                            } else {
                                                "Factura pagada al 100%"
                                            },
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                    }
                                    Text(
                                        text = "$simboloMoneda 0.00",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                }
                            } else {
                                // Entrega parcial con mercadería recibida hoy y saldo por cubrir
                                if (estado.pagosPendientesMercaderia &&
                                    estado.verdadFactura.diferencia > 0.01 &&
                                    estado.totalCostoCalculado > 0.0 &&
                                    netoAPagar > 0.01
                                ) {
                                    SelectorPagoParcialApple(
                                        estado = estado,
                                        simboloMoneda = simboloMoneda,
                                        habilitado = edicionLibre
                                    )
                                }

                                PagosMixtosEditor(
                                    estado = estado.editorPagos,
                                    soloLectura = !edicionLibre,
                                    simboloMoneda = simboloMoneda
                                )
                            }
                        }
                    }
                }

                // ── LISTA DE VERIFICACIÓN TRANQUILA (R31: estado visual directo) ──
                ListaVerificacionRecepcionApple(estado = estado)

                // ── ALERTAS HONESTAS DE ERROR REAL (R3 / R19) ──
                if (estado.lotesRepetidosNuevos.isNotEmpty()) {
                    NotaEnLineaApple(
                        icono = FeatherIcons.AlertTriangle,
                        texto = "Lote repetido: ${estado.lotesRepetidosNuevos.joinToString()}",
                        color = EstiloApple.rojo
                    )
                }

                val errorVisible = errorServidor ?: estado.errorGeneral
                errorVisible?.let { err ->
                    BannerErrorLiquidacion(err = err)
                }

                if (errorVisible == null && errorIndiceLotes != null) {
                    BannerAdvertenciaLiquidacion(
                        mensaje = "Sin conexión a lotes: $errorIndiceLotes"
                    )
                }
            }

            // Barra inferior fija: total, estado directo y acción principal siempre visibles (R18 / R31 §4)
            if (!tecladoAbierto) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(2f),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    BarraAsentarRecepcion(
                        estado = estado,
                        simboloMoneda = simboloMoneda,
                        procesando = procesando,
                        edicionLibre = edicionLibre,
                        presenciaAjena = presenciaAjena,
                        onAsentar = onConfirmarDescuadreYAsentar
                    )
                }
            }
        }
    }
}

/**
 * Lista de verificación tranquila en Liquidación: muestra de un vistazo qué
 * requisitos de la recepción ya están listos y qué falta completar.
 */
@Composable
private fun ListaVerificacionRecepcionApple(estado: RecepcionMercaderiaEstado) {
    val itemsConIngreso = estado.items.filter { item ->
        val cant = item.cantidadRecibir.toIntOrNull() ?: 0
        val reg = item.bonificacionGratis.toIntOrNull() ?: 0
        cant > 0 || reg > 0
    }
    val totalUnidades = itemsConIngreso.sumOf { item ->
        (item.cantidadRecibir.toIntOrNull() ?: 0) + (item.bonificacionGratis.toIntOrNull() ?: 0)
    }
    val hayUnidades = totalUnidades > 0
    val faltantesTrazabilidad = itemsConIngreso.count { item ->
        val faltaLote = item.loteNumero.isBlank()
        val faltaVto = item.vencimiento.isBlank()
        val faltaCosto = item.leFaltaCosto
        faltaLote || faltaVto || faltaCosto
    }
    val trazabilidadLista = hayUnidades && faltantesTrazabilidad == 0
    val comprobanteListo = !estado.esFacturaDuplicada

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EstiloApple.fondoPista)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "VERIFICACIÓN",
            style = EstiloApple.auxiliar.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            color = FDColors.TextTertiary
        )
        FilaChecklistRecepcion(
            listo = hayUnidades,
            texto = if (hayUnidades) {
                "$totalUnidades unidades listas para ingresar"
            } else {
                "Elige las unidades que están llegando"
            }
        )
        FilaChecklistRecepcion(
            listo = trazabilidadLista,
            texto = when {
                !hayUnidades -> "Lotes, vencimientos y costos pendientes"
                faltantesTrazabilidad == 0 -> "Lotes, vencimientos y costos completos"
                else -> "Falta lote, vencimiento o costo en $faltantesTrazabilidad producto(s)"
            }
        )
        FilaChecklistRecepcion(
            listo = comprobanteListo,
            texto = when {
                estado.esFacturaDuplicada -> "Comprobante repetido en otra orden"
                estado.esSinComprobanteActual || estado.numeroFactura.isBlank() -> "Sin comprobante · ingreso directo"
                else -> "Comprobante ${estado.numeroFactura.trim().uppercase()}"
            }
        )
    }
}

@Composable
private fun FilaChecklistRecepcion(listo: Boolean, texto: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(
                    if (listo) EstiloApple.verde.copy(alpha = 0.16f)
                    else EstiloApple.ambar.copy(alpha = 0.16f)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (listo) {
                Icon(
                    imageVector = FeatherIcons.Check,
                    contentDescription = null,
                    tint = EstiloApple.verde,
                    modifier = Modifier.size(11.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.ambar)
                )
            }
        }
        Text(
            text = texto,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                fontWeight = if (listo) FontWeight.Medium else FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = if (listo) FDColors.TextPrimary else FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Medidor visual de balance (R31 §3: micro-chart en lugar de párrafos explicativos).
 *
 * Representa gráficamente la relación entre lo recibido (`recibido`) y el total del
 * comprobante (`papel`) mediante una barra de progreso con trazo azul para lo recibido
 * y trazo gris punteado para el saldo pendiente (o ámbar si hay exceso).
 */
@Composable
private fun MedidorBalanceFacturaApple(
    simboloMoneda: String,
    recibido: Double,
    papel: Double,
    esExceso: Boolean
) {
    val formato = { v: Double -> String.format(Locale.US, "%.2f", v) }
    val proporcion = if (papel > 0.0) (recibido / papel).toFloat().coerceIn(0f, 1f) else 0f
    val diferencia = kotlin.math.abs(papel - recibido)
    val colorActivo = if (esExceso) EstiloApple.ambar else EstiloApple.acento
    val colorPista = FDColors.TextTertiary.copy(alpha = 0.28f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EstiloApple.fondoPista)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(colorActivo)
                )
                Text(
                    text = "Recibido $simboloMoneda ${formato(recibido)}",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextPrimary
                )
            }
            Text(
                text = if (esExceso) {
                    "Exceso +$simboloMoneda ${formato(diferencia)}"
                } else {
                    "Falta $simboloMoneda ${formato(diferencia)} de $simboloMoneda ${formato(papel)}"
                },
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextSecondary
            )
        }

        // Barra dividida: trazo continuo para lo recibido + trazo punteado para lo pendiente (R31 §3)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        ) {
            val alto = size.height
            val anchoTotal = size.width
            val anchoActivo = (anchoTotal * proporcion).coerceAtLeast(if (recibido > 0) 8.dp.toPx() else 0f)

            // Pista punteada para el saldo pendiente
            drawLine(
                color = colorPista,
                start = Offset(0f, alto / 2f),
                end = Offset(anchoTotal, alto / 2f),
                strokeWidth = alto,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
            )

            // Barra sólida para lo recibido
            if (anchoActivo > 0f) {
                drawRoundRect(
                    color = colorActivo,
                    topLeft = Offset.Zero,
                    size = Size(anchoActivo.coerceAtMost(anchoTotal), alto),
                    cornerRadius = CornerRadius(alto / 2f, alto / 2f)
                )
            }
        }
    }
}

/**
 * Elección compacta en una entrega parcial: pagar solo lo recibido hoy o la factura completa.
 */
@Composable
private fun SelectorPagoParcialApple(
    estado: RecepcionMercaderiaEstado,
    simboloMoneda: String,
    habilitado: Boolean
) {
    val factura = estado.deudaVivaAntesDePago.takeIf { it > 0.0 } ?: (estado.verdadFactura.papel ?: 0.0)
    val recibido = estado.totalCostoCalculado
    val formato = { valor: Double -> String.format(Locale.US, "%.2f", valor) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OpcionMontoParcialTile(
            titulo = "Pagar recibido",
            monto = "$simboloMoneda ${formato(recibido)}",
            seleccionado = !estado.pagoFacturaCompleta,
            habilitado = habilitado,
            onClick = { estado.onPagoFacturaCompletaChanged(false) },
            modifier = Modifier.weight(1f)
        )
        OpcionMontoParcialTile(
            titulo = "Pagar factura",
            monto = "$simboloMoneda ${formato(factura)}",
            seleccionado = estado.pagoFacturaCompleta,
            habilitado = habilitado,
            onClick = { estado.onPagoFacturaCompletaChanged(true) },
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Píldora táctil para elegir entre pagar lo recibido hoy o el total de la factura.
 */
@Composable
private fun OpcionMontoParcialTile(
    titulo: String,
    monto: String,
    seleccionado: Boolean,
    habilitado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fondo = if (seleccionado) {
        EstiloApple.acento.copy(alpha = if (FDColors.isDark) 0.14f else 0.08f)
    } else {
        EstiloApple.fondoPista
    }
    val borde = if (seleccionado) {
        EstiloApple.acento.copy(alpha = 0.45f)
    } else {
        EstiloApple.bordeSubbloque
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(fondo)
            .border(
                width = if (seleccionado) 1.2.dp else 0.5.dp,
                color = borde,
                shape = RoundedCornerShape(12.dp)
            )
            .toqueApple(enabled = habilitado, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = titulo,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (seleccionado) EstiloApple.acento else FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (seleccionado) {
                Icon(
                    imageVector = FeatherIcons.Check,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Text(
            text = monto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextPrimary,
            maxLines = 1
        )
    }
}

/**
 * Barra fija inferior de la liquidación con el monto que se va a asentar, el siguiente
 * paso corto y la única acción principal de la pantalla (R18 / R31).
 */
@Composable
private fun BarraAsentarRecepcion(
    estado: RecepcionMercaderiaEstado,
    simboloMoneda: String,
    procesando: Boolean,
    edicionLibre: Boolean,
    presenciaAjena: String?,
    onAsentar: () -> Unit
) {
    val textoAsentar = when {
        procesando -> "Asentando recepción…"
        presenciaAjena != null -> com.app.administradorfarmadon.compras.modelo.describirChipPresenciaHumana(presenciaAjena)
        else -> "Asentar recepción"
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SeparadorFino()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = estado.etiquetaBarraRecepcion,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        ),
                        color = FDColors.TextTertiary,
                        maxLines = 1
                    )
                    val unidadesTexto = if (estado.unidadesEstaEntrega > 0) "${estado.etiquetaUnidadesEntrega} · " else ""
                    if (estado.puedeAsentar && edicionLibre) {
                        val unidadesPendientes = estado.unidadesPendientesDespues
                        Text(
                            text = if (unidadesPendientes > 0) {
                                "$unidadesTexto Quedan $unidadesPendientes und pendientes".replace("  ", " ")
                            } else {
                                "${unidadesTexto}Listo para asentar"
                            },
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (estado.unidadesEstaEntrega > 0) {
                        Text(
                            text = estado.etiquetaUnidadesEntrega,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = "$simboloMoneda " + String.format(Locale.US, "%.2f", estado.montoBarraRecepcion),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1
                )
            }
            BotonPastilla(
                texto = textoAsentar,
                onClick = onAsentar,
                icono = FeatherIcons.CheckCircle,
                principal = true,
                habilitado = estado.puedeAsentar && edicionLibre,
                cargando = procesando,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            )
        }
    }
}

/**
 * Banner de error crítico desplegado dentro del panel de liquidación para visibilidad inmediata (R3, R19).
 */
@Composable
private fun BannerErrorLiquidacion(err: String) {
    NotaEnLineaApple(
        icono = FeatherIcons.AlertTriangle,
        texto = err,
        color = EstiloApple.rojo
    )
}

/**
 * Banner de advertencia o concurrencia informativa desplegado dentro del panel de liquidación.
 */
@Composable
private fun BannerAdvertenciaLiquidacion(mensaje: String) {
    NotaEnLineaApple(
        icono = FeatherIcons.AlertTriangle,
        texto = mensaje,
        color = EstiloApple.ambar
    )
}

/**
 * Fila ejecutiva para resumir datos económicos con diseño Apple limpio.
 */
@Composable
private fun FilaResumenApple(
    etiqueta: String,
    valor: String,
    destacada: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = if (destacada) 13.5.sp else 12.5.sp,
                fontWeight = if (destacada) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = if (destacada) EstiloApple.acento else FDColors.TextPrimary
        )
    }
}
