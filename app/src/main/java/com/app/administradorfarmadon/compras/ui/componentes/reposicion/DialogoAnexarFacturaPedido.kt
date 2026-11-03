package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compras.logica.fechaEsValida
import com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.compras.ui.componentes.comun.CampoSelectorFechaPadre
import com.app.administradorfarmadon.compras.ui.componentes.comun.DialogoFechaCompletaComprasPadre
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Diálogo modal para anexar una factura tardía a una orden ya recibida con
 * mercadería sin comprobante (R25, UDF).
 *
 * Captura el comprobante físico, su importe, la condición y las fechas, y
 * registra la deuda sin mover existencias. Si el total del papel no coincide
 * con lo recibido, exige justificar la causa (F5, R3). Se dibuja como una
 * tarjeta de iOS: cuerpo desplazable y acciones siempre visibles abajo, para
 * que el teclado nunca tape "Anexar".
 *
 * @param pedido Orden de compra a la que se anexa la factura.
 * @param simboloMoneda Símbolo monetario activo en la farmacia (F3).
 * @param anexandoFactura Operación asíncrona en curso en el servidor.
 * @param errorAnexarFactura Causa real devuelta si la anexación falló.
 * @param onDismissRequest Solicitud de cierre del modal.
 * @param onConfirmarAnexar Dispara el comando con los datos capturados.
 */
@Composable
fun DialogoAnexarFacturaPedido(
    pedido: PedidoCompra,
    simboloMoneda: String,
    anexandoFactura: Boolean,
    errorAnexarFactura: String?,
    onDismissRequest: () -> Unit,
    onConfirmarAnexar: (
        numeroFactura: String,
        monto: Double,
        condicion: String,
        vencimiento: String,
        emision: String,
        metodoPago: String,
        numeroComprobante: String,
        causaDiferencia: String
    ) -> Unit
) {
    val sumaFilasSinPapel = remember(pedido) {
        pedido.recepcionesFisicas
            .filter { it.numeroFactura.isBlank() || RecepcionMercaderiaEstado.esSinComprobante(it.numeroFactura) }
            .flatMap { it.items }
            .sumOf { it.costoTotalReal }
    }

    var numero by remember { mutableStateOf("") }
    var montoTxt by remember(pedido.id) {
        mutableStateOf(if (sumaFilasSinPapel > 0.0) String.format(Locale.US, "%.2f", sumaFilasSinPapel) else "")
    }
    var condicion by remember(pedido.id) { mutableStateOf("") }
    var vencimiento by remember { mutableStateOf("") }
    var emision by remember { mutableStateOf("") }
    var mostrarSelectorVencimiento by remember { mutableStateOf(false) }
    var mostrarSelectorEmision by remember { mutableStateOf(false) }
    var metodoPago by remember { mutableStateOf("") }
    var numeroComprobante by remember { mutableStateOf("") }
    var causaDiferencia by remember(pedido.id) { mutableStateOf("") }
    var procesoIniciado by remember { mutableStateOf(false) }

    LaunchedEffect(anexandoFactura) {
        if (anexandoFactura) {
            procesoIniciado = true
        } else if (procesoIniciado) {
            procesoIniciado = false
            if (errorAnexarFactura == null) {
                onDismissRequest()
            }
        }
    }

    val montoNum = montoTxt.replace(',', '.').toDoubleOrNull() ?: 0.0
    val numeroLimpio = numero.trim().uppercase()
    val esCodigoProvisorio = RecepcionMercaderiaEstado.esSinComprobante(numeroLimpio)
    val numeroValido = numeroLimpio.isNotBlank() && !esCodigoProvisorio

    val esFechaValida: (String) -> Boolean = { texto ->
        if (texto.isBlank()) true
        else fechaEsValida(texto.trim())
    }

    val hayDescuadreAnexo = sumaFilasSinPapel > 0.0 && montoNum > 0.0 &&
        kotlin.math.abs(montoNum - sumaFilasSinPapel) > 0.01

    val puedeConfirmar = numeroValido && montoNum > 0.0 && condicion.isNotBlank() &&
        (!hayDescuadreAnexo || CausaDiferenciaPapel.esValida(causaDiferencia)) &&
        esFechaValida(vencimiento.trim()) && esFechaValida(emision.trim()) && !anexandoFactura

    val explicacionCondicion = when (condicion) {
        "Contado" -> "El papel llegó después de la mercadería. Contado: con comprobante se registra como pagada; sin comprobante nace como pendiente en Cuentas. El stock no se mueve."
        "Crédito" -> "El papel llegó después de la mercadería. Crédito: nace la deuda en Cuentas; el stock no se mueve."
        else -> "El papel llegó después de la mercadería. Indica el número, el total y elige si es Contado o Crédito; el stock no se mueve."
    }

    Dialog(
        onDismissRequest = { if (!anexandoFactura) onDismissRequest() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f))
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 560.dp)
                    .heightIn(max = maxHeight - 40.dp)
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // ── Cabecera fija: qué es y para qué ──
                    Column(
                        modifier = Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Anexar factura",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.3).sp
                                ),
                                color = FDColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (!anexandoFactura) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(EstiloApple.fondoPista)
                                        .toqueApple(enabled = true) { onDismissRequest() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cerrar",
                                        tint = FDColors.TextSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = explicacionCondicion,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }

                    SeparadorFino()

                    // ── Cuerpo desplazable: nada se pierde si el teclado aparece ──
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (numeroLimpio.isNotBlank() && esCodigoProvisorio) {
                            NotaEnLineaApple(
                                icono = Icons.Default.Warning,
                                texto = "Escribe el número real del comprobante tributario. " +
                                    "'$numeroLimpio' es un código provisional sin factura.",
                                color = EstiloApple.rojo
                            )
                        }

                        if (hayDescuadreAnexo) {
                            val diferencia = kotlin.math.abs(montoNum - sumaFilasSinPapel)
                            NotaEnLineaApple(
                                icono = Icons.Default.Warning,
                                texto = "Diferencia de $simboloMoneda " +
                                    String.format(Locale.US, "%.2f", diferencia) +
                                    ": lo recibido sumó $simboloMoneda " +
                                    String.format(Locale.US, "%.2f", sumaFilasSinPapel) +
                                    " y el comprobante indica $simboloMoneda " +
                                    String.format(Locale.US, "%.2f", montoNum) +
                                    ". La deuda será la del papel. Elige la causa para continuar.",
                                color = EstiloApple.ambar
                            )
                            SelectorCausaDiferenciaAnexo(
                                causaSeleccionada = causaDiferencia,
                                onSeleccionarCausa = {
                                    if (!anexandoFactura) causaDiferencia = it
                                }
                            )
                        }

                        if (!errorAnexarFactura.isNullOrBlank()) {
                            NotaEnLineaApple(
                                icono = Icons.Default.Warning,
                                texto = errorAnexarFactura,
                                color = EstiloApple.rojo
                            )
                        }

                        CampoEtiquetaApple(
                            valor = numero,
                            onValorCambio = { numero = it.uppercase() },
                            etiqueta = "N° factura",
                            placeholder = "Número del comprobante",
                            habilitado = !anexandoFactura,
                            textoError = if (numeroLimpio.isNotBlank() && esCodigoProvisorio) {
                                "Ese código es provisional; escribe el número real"
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        CampoEtiquetaApple(
                            valor = montoTxt,
                            onValorCambio = {
                                montoTxt = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                            },
                            etiqueta = "Total del papel ($simboloMoneda)",
                            placeholder = "0.00",
                            teclado = KeyboardType.Decimal,
                            habilitado = !anexandoFactura,
                            modifier = Modifier.fillMaxWidth()
                        )

                        SegmentoAppleControl(
                            segmentos = listOf(
                                SegmentoApple("Contado", "Contado"),
                                SegmentoApple("Crédito", "Crédito")
                            ),
                            seleccionado = condicion,
                            onSeleccion = { if (!anexandoFactura) condicion = it },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (condicion == "Contado") {
                            CampoEtiquetaApple(
                                valor = metodoPago,
                                onValorCambio = { metodoPago = it },
                                etiqueta = "Método de pago (opcional)",
                                placeholder = "Efectivo, transferencia…",
                                habilitado = !anexandoFactura,
                                modifier = Modifier.fillMaxWidth()
                            )
                            CampoEtiquetaApple(
                                valor = numeroComprobante,
                                onValorCambio = { numeroComprobante = it.uppercase() },
                                etiqueta = "N° comprobante / operación (opcional)",
                                placeholder = "Opcional",
                                textoAyuda = if (numeroComprobante.isBlank()) {
                                    "Sin comprobante: nace como pendiente en Cuentas por Pagar"
                                } else {
                                    "Con comprobante: se registra como pagada"
                                },
                                habilitado = !anexandoFactura,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (condicion == "Crédito") {
                            CampoSelectorFechaPadre(
                                valor = vencimiento,
                                etiqueta = "Fecha de vencimiento (opcional)",
                                pista = "Seleccionar fecha de pago",
                                habilitado = !anexandoFactura,
                                esError = !esFechaValida(vencimiento.trim()),
                                mensajeError = if (!esFechaValida(vencimiento.trim())) {
                                    "Fecha no válida"
                                } else {
                                    null
                                },
                                onClick = { mostrarSelectorVencimiento = true },
                                onLimpiar = { vencimiento = "" },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        CampoSelectorFechaPadre(
                            valor = emision,
                            etiqueta = "Fecha de emisión",
                            pista = "Hoy si se deja vacío (toca para cambiar)",
                            habilitado = !anexandoFactura,
                            esError = !esFechaValida(emision.trim()),
                            mensajeError = if (!esFechaValida(emision.trim())) {
                                "Fecha no válida"
                            } else {
                                null
                            },
                            onClick = { mostrarSelectorEmision = true },
                            onLimpiar = { emision = "" },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (mostrarSelectorEmision) {
                            DialogoFechaCompletaComprasPadre(
                                fechaActual = emision.ifBlank { null },
                                titulo = "Fecha de emisión del comprobante",
                                soloPasadasOHoy = true,
                                onFechaSeleccionada = { emision = it },
                                onDismissRequest = { mostrarSelectorEmision = false }
                            )
                        }

                        if (mostrarSelectorVencimiento) {
                            DialogoFechaCompletaComprasPadre(
                                fechaActual = vencimiento.ifBlank { null },
                                titulo = "Fecha de vencimiento del pago",
                                soloFuturasOHoy = true,
                                fechaMinima = emision.ifBlank { null },
                                onFechaSeleccionada = { vencimiento = it },
                                onDismissRequest = { mostrarSelectorVencimiento = false }
                            )
                        }
                    }

                    SeparadorFino()

                    // ── Acciones fijas: el teclado nunca las tapa ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BotonPastilla(
                            texto = "Cancelar",
                            onClick = onDismissRequest,
                            habilitado = !anexandoFactura,
                            modifier = Modifier.weight(1f)
                        )
                        BotonPastilla(
                            texto = "Anexar factura",
                            onClick = {
                                onConfirmarAnexar(
                                    numeroLimpio,
                                    montoNum,
                                    condicion,
                                    vencimiento.trim(),
                                    emision.trim(),
                                    if (condicion == "Contado") metodoPago.trim() else "",
                                    if (condicion == "Contado") numeroComprobante.trim() else "",
                                    if (hayDescuadreAnexo) causaDiferencia else ""
                                )
                            },
                            principal = true,
                            habilitado = puedeConfirmar,
                            cargando = anexandoFactura,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Selector para justificar la diferencia entre el total del comprobante y la
 * mercadería recibida (R23, R3, F5).
 *
 * Se dibuja como una lista de opciones de iOS: ninguna queda marcada en azul
 * hasta que la persona elige, para que la decisión sea consciente.
 *
 * @param causaSeleccionada Identificador de la causa elegida, o vacío.
 * @param onSeleccionarCausa Aviso al elegir una opción.
 */
@Composable
private fun SelectorCausaDiferenciaAnexo(
    causaSeleccionada: String,
    onSeleccionarCausa: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for ((codigo, descripcion) in CausaDiferenciaPapel.OPCIONES) {
            val seleccionado = causaSeleccionada == codigo
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (seleccionado) {
                            EstiloApple.acento.copy(alpha = 0.10f)
                        } else {
                            EstiloApple.fondoCampo
                        }
                    )
                    .toqueApple(enabled = true) { onSeleccionarCausa(codigo) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (seleccionado) EstiloApple.acento else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (seleccionado) {
                                EstiloApple.acento
                            } else {
                                FDColors.TextTertiary.copy(alpha = 0.6f)
                            },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (seleccionado) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Text(
                    text = descripcion,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.5.sp,
                        fontWeight = if (seleccionado) FontWeight.Medium else FontWeight.Normal
                    ),
                    color = if (seleccionado) EstiloApple.acento else FDColors.TextPrimary
                )
            }
        }
    }
}
