package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.pagos.ui.PagosMixtosEditor
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.compras.saldoafavor.ui.SaldoAFavorBanner
import com.app.administradorfarmadon.compras.ui.componentes.comun.DialogoFechaCompletaComprasPadre
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Panel derecho de liquidación para la recepción física de compras.
 *
 * Reúne el cuadre del papel, el comprobante del proveedor, los pagos mixtos,
 * el saldo a favor y la única acción principal de la pantalla: asentar la
 * recepción. Toda la verdad económica vive en [RecepcionMercaderiaEstado].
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
    tecladoAbierto: Boolean = false
) {
    val scope = rememberCoroutineScope()
    // Regla única de edición (R25/R26): la define el estado de la recepción.
    val edicionLibre = !estado.edicionBloqueada(procesando, presenciaAjena)

    Surface(
        modifier = modifier.fillMaxSize(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                // Con el teclado abierto, el campo se detiene 72 dp antes del borde:
                // así nunca queda rozando la barra del teclado.
                .padding(bottom = if (tecladoAbierto) 72.dp else 0.dp)
                .verticalScroll(rememberScrollState())
                // Espacio inferior para que la barra fija no tape el último dato,
                // incluso cuando el pie se apila en dos líneas (tablet chica).
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 200.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── ENCABEZADO EJECUTIVO APPLE ──
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Liquidación de Entrega",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Comprobante físico, cuadre de mercadería y pago",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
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

            // ── SECCIÓN 1: COMPROBANTE DEL PROVEEDOR ──
            Surface(
                color = EstiloApple.fondoCampo,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { onLiquidacionYChange(it.positionInRoot().y - rootY + 40f) }
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "1. COMPROBANTE DEL PROVEEDOR",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = FDColors.TextTertiary
                        )
                        if (estado.facturaContinua) {
                            InsigniaCapsula(texto = "Entrega parcial", color = EstiloApple.acento)
                        } else if (estado.esSinComprobanteActual || estado.numeroFactura.isBlank()) {
                            InsigniaCapsula(texto = "Sin comprobante", color = FDColors.TextTertiary)
                        } else {
                            InsigniaCapsula(texto = "Con factura", color = EstiloApple.verde)
                        }
                    }

                    CampoEtiquetaApple(
                        valor = estado.numeroFactura,
                        onValorCambio = { estado.onFacturaChanged(it) },
                        etiqueta = "N° Factura o Guía",
                        placeholder = "Opcional (vacío = sin comprobante)",
                        habilitado = edicionLibre && !estado.facturaContinua,
                        textoError = when {
                            estado.esFacturaDuplicada -> "Ya registrada en otra orden"
                            else -> null
                        },
                        textoAyuda = when {
                            estado.facturaContinua -> "Misma factura (entrega parcial)"
                            estado.numeroFactura.isBlank() -> "Sin comprobante: se genera SIN-FACT automático"
                            else -> null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.fondoTarjeta.copy(alpha = 0.6f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = if (estado.fechaEmisionInvalida) EstiloApple.rojo else FDColors.TextTertiary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (estado.fechaEmisionPapel.isNotBlank()) {
                                    "Emisión: ${estado.fechaEmisionPapel}"
                                } else {
                                    "Emisión: Hoy (${estado.fechaEmisionFinal})"
                                },
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = if (estado.fechaEmisionInvalida) {
                                    EstiloApple.rojo
                                } else {
                                    FDColors.TextPrimary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!estado.facturaContinua) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (estado.fechaEmisionPapel.isNotBlank()) {
                                    Text(
                                        text = "Usar hoy",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (edicionLibre) EstiloApple.acento else FDColors.TextTertiary,
                                        modifier = Modifier.toqueApple(enabled = edicionLibre) {
                                            estado.onFechaEmisionPapelChanged("")
                                        }
                                    )
                                }
                                Text(
                                    text = if (estado.fechaEmisionPapel.isNotBlank()) "Modificar" else "Cambiar",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (edicionLibre) EstiloApple.acento else FDColors.TextTertiary,
                                    modifier = Modifier.toqueApple(enabled = edicionLibre) {
                                        mostrarDatePickerEmision = true
                                    }
                                )
                            }
                        }
                    }
                    if (estado.fechaEmisionInvalida) {
                        Text(
                            "La fecha de emisión no es válida o es posterior a hoy",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = EstiloApple.rojo,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }

            // ── SECCIÓN 2: CUADRE DE MERCADERÍA Y PAPEL ──
            Surface(
                color = EstiloApple.fondoCampo,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "2. CUADRE DE MERCADERÍA Y PAPEL",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = FDColors.TextTertiary
                    )

                    // 2 tarjetas comparativas: Mercadería hoy vs Total financiero
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(EstiloApple.fondoTarjeta)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Mercadería hoy",
                                style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                                color = FDColors.TextTertiary
                            )
                            Text(
                                text = "$simboloMoneda " + String.format(Locale.US, "%.2f", estado.totalCostoCalculado),
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "${estado.unidadesEstaEntrega} und en ${estado.filasConCantidad} items",
                                style = EstiloApple.auxiliar.copy(fontSize = 10.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(EstiloApple.fondoTarjeta)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = estado.etiquetaResumenRecepcion,
                                style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                                color = FDColors.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$simboloMoneda " + String.format(Locale.US, "%.2f", estado.montoResumenRecepcion),
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.acento
                            )
                            Text(
                                text = if (estado.esSinComprobanteActual) "Sin deuda fiscal" else "Valor a asentar",
                                style = EstiloApple.auxiliar.copy(fontSize = 10.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                    }

                    if (!estado.facturaContinua) {
                        CampoEtiquetaApple(
                            valor = estado.montoFacturaManual,
                            onValorCambio = {
                                if (edicionLibre) {
                                    estado.onMontoFacturaChanged(it.filter { c -> c.isDigit() || c == '.' || c == ',' })
                                }
                            },
                            etiqueta = "Total según factura o papel físico (opcional)",
                            placeholder = "0.00",
                            teclado = KeyboardType.Decimal,
                            habilitado = edicionLibre,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (estado.montoFacturaManual.isBlank() && estado.totalCostoCalculado > 0.0) {
                            NotaEnLineaApple(
                                icono = Icons.Default.Check,
                                texto = "Fijar suma calculada: $simboloMoneda ${String.format(Locale.US, "%.2f", estado.totalCostoCalculado)}",
                                color = EstiloApple.acento,
                                accionTexto = if (edicionLibre) "Usar" else null,
                                onAccion = if (edicionLibre) {
                                    { estado.onMontoFacturaChanged(String.format(Locale.US, "%.2f", estado.totalCostoCalculado)) }
                                } else null
                            )
                        }
                    }

                    // Dinámica de cuadre del papel
                    if (estado.hayDescuadrePapel) {
                        NotaEnLineaApple(
                            icono = Icons.Default.Warning,
                            texto = estado.textoDescuadrePapel(simboloMoneda),
                            color = EstiloApple.ambar
                        )
                    } else if (estado.verdadFactura.hayPapel && estado.verdadFactura.diferencia > 0.01) {
                        val delta = String.format(Locale.US, "%.2f", estado.verdadFactura.diferencia)
                        NotaEnLineaApple(
                            icono = Icons.Default.Info,
                            texto = "El papel dice $simboloMoneda ${String.format(Locale.US, "%.2f", estado.verdadFactura.papel!!)} y lo recibido hoy suma $simboloMoneda ${String.format(Locale.US, "%.2f", estado.verdadFactura.recibido)}. Faltan $simboloMoneda $delta por recibir en próximas entregas.",
                            color = EstiloApple.acento
                        )
                    } else if (estado.montoPapelManual != null && kotlin.math.abs((estado.montoPapelManual ?: 0.0) - estado.totalCostoCalculado) < 0.01) {
                        NotaEnLineaApple(
                            icono = Icons.Default.Check,
                            texto = "Cuadre exacto: la mercadería física coincide con el total del papel.",
                            color = EstiloApple.verde
                        )
                    }

                    // Filas de detalle financiero de esta factura si aplican
                    val deudaFactura = estado.deudaVivaAntesDePago
                    val mostrarDeuda = kotlin.math.abs(deudaFactura - estado.montoResumenRecepcion) > 0.01 &&
                        !(estado.condicionPago == "Crédito" && estado.saldoAFavorAplicado <= 0.01)
                    if (mostrarDeuda) {
                        FilaResumenApple(
                            "Deuda de esta factura",
                            "$simboloMoneda " + String.format(Locale.US, "%.2f", deudaFactura)
                        )
                    }
                    if (estado.saldoAFavorAplicado > 0.0) {
                        FilaResumenApple(
                            "Saldo a favor aplicado",
                            "- $simboloMoneda " + String.format(Locale.US, "%.2f", estado.saldoAFavorAplicado)
                        )
                    }
                    if (estado.montoPagadoAntes > 0.0) {
                        FilaResumenApple(
                            "Abonado anteriormente",
                            "$simboloMoneda " + String.format(Locale.US, "%.2f", estado.montoPagadoAntes)
                        )
                    }
                }
            }

            // ── SECCIÓN 3: CONDICIÓN Y FORMA DE PAGO ──
            Surface(
                color = EstiloApple.fondoCampo,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "3. CONDICIÓN Y FORMA DE PAGO",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = FDColors.TextTertiary
                    )

                    if (estado.esSinComprobanteActual || estado.numeroFactura.isBlank()) {
                        NotaEnLineaApple(
                            icono = Icons.Default.Info,
                            texto = "Ingreso sin comprobante: no registra pago ni deuda en Cuentas por Pagar. Podrás anexar la factura formal cuando llegue.",
                            color = EstiloApple.acento
                        )
                    } else {
                        SegmentoAppleControl(
                            segmentos = listOf(
                                SegmentoApple("Contado", "Al Contado"),
                                SegmentoApple("Crédito", "Al Crédito")
                            ),
                            seleccionado = estado.condicionPago,
                            onSeleccion = { cond ->
                                if (!estado.facturaContinua && edicionLibre) {
                                    estado.onCondicionPagoChanged(cond)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colorPista = EstiloApple.fondoTarjeta
                        )

                        Text(
                            text = when {
                                estado.facturaContinua -> "La condición viene de la factura original y no se cambia en una entrega parcial."
                                estado.condicionPago == "Crédito" -> "La factura queda pendiente en Cuentas por Pagar según su fecha de vencimiento."
                                else -> "Pagas en esta entrega con tus métodos de caja o banco."
                            },
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = FDColors.TextTertiary
                        )

                        // Saldo a favor si aplica
                        SaldoAFavorBanner(
                            liquidacion = estado.liquidacionSaldoAFavor,
                            usar = estado.usarSaldoAFavor,
                            onUsarChange = { estado.onUsarSaldoAFavorChanged(it) },
                            simboloMoneda = simboloMoneda,
                            soloLectura = !edicionLibre
                        )

                        val netoAPagar = estado.liquidacionSaldoAFavor.netoAPagar

                        if (estado.condicionPago == "Crédito") {
                            // Selector de plazos o fecha exacta
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val anchoPlazos = maxWidth
                                val textoDias = { d: Int -> if (anchoPlazos < 300.dp) "${d}d" else "$d días" }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(15, 30, 45, 60).forEach { dias ->
                                        val selDias = estado.diasCredito == dias
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(50))
                                                .background(
                                                    if (selDias) {
                                                        EstiloApple.acento.copy(alpha = 0.12f)
                                                    } else {
                                                        EstiloApple.fondoTarjeta
                                                    }
                                                )
                                                .toqueApple(enabled = edicionLibre && !estado.facturaContinua) {
                                                    estado.onDiasCreditoChanged(dias)
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = textoDias(dias),
                                                style = EstiloApple.auxiliar.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (selDias) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = if (selDias) EstiloApple.acento else FDColors.TextSecondary,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    val esManual = estado.tieneFechaVencimientoFija
                                    Box(
                                        modifier = Modifier
                                            .weight(0.7f)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (esManual) {
                                                    EstiloApple.acento.copy(alpha = 0.12f)
                                                } else {
                                                    EstiloApple.fondoTarjeta
                                                }
                                            )
                                            .toqueApple(enabled = edicionLibre && !estado.facturaContinua) {
                                                mostrarDatePickerVencimiento = true
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = "Fecha exacta",
                                            tint = if (esManual) EstiloApple.acento else FDColors.TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }

                            SeparadorFino()

                            FilaResumenApple(
                                etiqueta = "A pagar a crédito",
                                valor = "$simboloMoneda " + String.format(Locale.US, "%.2f", netoAPagar),
                                destacada = true
                            )
                            FilaResumenApple(
                                etiqueta = "Vence el",
                                valor = estado.fechaVencimientoPagoVisible ?: "Por definir"
                            )
                        } else {
                            // Contado
                            if (netoAPagar <= 0.0 && estado.totalFacturaFinal > 0.0) {
                                NotaEnLineaApple(
                                    icono = Icons.Default.Check,
                                    texto = if (estado.saldoAFavorAplicado > 0.0) {
                                        "El saldo a favor cubre el 100% de esta recepción. No se requiere pago adicional."
                                    } else {
                                        "Esta factura no tiene saldo pendiente. No se requiere pago adicional."
                                    },
                                    color = EstiloApple.verde
                                )
                            } else {
                                PagosMixtosEditor(
                                    estado = estado.editorPagos,
                                    soloLectura = !edicionLibre,
                                    simboloMoneda = simboloMoneda
                                )
                                val pagadoAhora = estado.montoPagadoFinal.coerceAtLeast(0.0)
                                val saldoPendiente = (netoAPagar - pagadoAhora).coerceAtLeast(0.0)
                                if (pagadoAhora > 0.0) {
                                    SeparadorFino()
                                    FilaResumenApple(
                                        etiqueta = "Pagado en métodos",
                                        valor = "$simboloMoneda " + String.format(Locale.US, "%.2f", pagadoAhora)
                                    )
                                    if (saldoPendiente > 0.01) {
                                        FilaResumenApple(
                                            etiqueta = "Falta por cubrir",
                                            valor = "$simboloMoneda " + String.format(Locale.US, "%.2f", saldoPendiente),
                                            destacada = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── ADVERTENCIAS DE CONCURRENCIA Y BLOQUEOS ──
            if (estado.lotesRepetidosNuevos.isNotEmpty()) {
                NotaEnLineaApple(
                    icono = Icons.Default.Warning,
                    texto = "Mismo lote nuevo en varias filas: ${estado.lotesRepetidosNuevos.joinToString()}. Revisa antes de asentar.",
                    color = EstiloApple.rojo
                )
            }

            val errorVisible = errorServidor ?: estado.errorGeneral
            errorVisible?.let { err ->
                BannerErrorLiquidacion(err = err)
            }

            if (errorVisible == null && errorIndiceLotes != null) {
                BannerAdvertenciaLiquidacion(
                    mensaje = "No se pudieron cargar los lotes existentes: $errorIndiceLotes. Verifica cada lote a mano antes de asentar."
                )
            }

            if (!estado.puedeAsentar && edicionLibre && errorVisible == null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    estado.razonesBloqueo.forEach { razon ->
                        Text(
                            "· $razon",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = FDColors.TextTertiary
                        )
                    }
                }
            }

        }

        // Barra inferior fija: total, pendientes y la acción principal siempre visibles (R18).
        // Con el teclado abierto se oculta para no tapar el campo que se está escribiendo.
        if (!tecladoAbierto) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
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

/**
 * Barra fija inferior de la liquidación con el monto que se va a asentar, lo que
 * queda pendiente y la única acción principal de la pantalla.
 *
 * Se mantiene siempre visible aunque el cuerpo scrollee, para que la persona no
 * tenga que buscar el botón al final de una lista larga de productos (R18).
 *
 * @param estado Estado y montos reactivos de la recepción.
 * @param simboloMoneda Símbolo de la moneda del negocio.
 * @param procesando Indica si la recepción se está guardando.
 * @param edicionLibre Indica si la persona puede escribir y asentar.
 * @param presenciaAjena Nombre del compañero que tiene la orden, o null si está libre.
 * @param onAsentar Acción de confirmar la recepción.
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SeparadorFino()
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // En paneles angostos (tablet chica) el total y lo pendiente se apilan
                // para que ningún texto quede aplastado (R18). El 60/40 no se toca.
                if (maxWidth < 320.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ResumenMontoAsentar(estado = estado, simboloMoneda = simboloMoneda)
                        ResumenPendientesAsentar(estado = estado, alineacion = Alignment.Start)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ResumenMontoAsentar(estado = estado, simboloMoneda = simboloMoneda)
                        ResumenPendientesAsentar(estado = estado, alineacion = Alignment.End)
                    }
                }
            }
            if (!estado.puedeAsentar && edicionLibre) {
                estado.razonesBloqueo.firstOrNull()?.let { razon ->
                    Text(
                        text = razon,
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = EstiloApple.ambar,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            BotonPastilla(
                texto = textoAsentar,
                onClick = onAsentar,
                principal = true,
                habilitado = estado.puedeAsentar && edicionLibre,
                cargando = procesando,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            )
        }
    }
}

/**
 * Monto que se va a asentar, en formato grande para lectura rápida.
 *
 * @param estado Estado y montos reactivos de la recepción.
 * @param simboloMoneda Símbolo de la moneda del negocio.
 */
@Composable
private fun ResumenMontoAsentar(
    estado: RecepcionMercaderiaEstado,
    simboloMoneda: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            estado.etiquetaBarraRecepcion,
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = FDColors.TextTertiary
        )
        Text(
            "$simboloMoneda " + String.format(Locale.US, "%.2f", estado.montoBarraRecepcion),
            style = EstiloApple.cuerpo.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            ),
            color = FDColors.TextPrimary
        )
    }
}

/**
 * Estado del pedido para la barra fija: unidades pendientes y productos con cantidad.
 *
 * @param estado Estado y cálculos reactivos de la recepción.
 * @param alineacion Alineación horizontal; a la izquierda cuando la barra se apila.
 */
@Composable
private fun ResumenPendientesAsentar(
    estado: RecepcionMercaderiaEstado,
    alineacion: Alignment.Horizontal
) {
    Column(horizontalAlignment = alineacion, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        val unidadesPendientes = estado.unidadesPendientesDespues
        Text(
            text = if (unidadesPendientes > 0) "Quedan $unidadesPendientes und" else "Pedido completo",
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            color = if (unidadesPendientes > 0) EstiloApple.ambar else EstiloApple.verde
        )
        Text(
            "${estado.filasConCantidad} de ${estado.items.count { !it.esCompleta }} con cantidad",
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = FDColors.TextTertiary
        )
    }
}


/**
 * Banner de error crítico desplegado dentro del panel de liquidación para visibilidad inmediata (R3, R19).
 *
 * @param err Mensaje de error real a desplegar.
 */
@Composable
private fun BannerErrorLiquidacion(err: String) {
    NotaEnLineaApple(
        icono = Icons.Default.Warning,
        texto = err,
        color = EstiloApple.rojo
    )
}

/**
 * Banner de advertencia o concurrencia informativa desplegado dentro del panel de liquidación.
 *
 * @param mensaje Explicación del aviso o conflicto concurrente.
 */
@Composable
private fun BannerAdvertenciaLiquidacion(mensaje: String) {
    NotaEnLineaApple(
        icono = Icons.Default.Warning,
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
                fontWeight = if (destacada) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (destacada) EstiloApple.acento else FDColors.TextPrimary
        )
    }
}


