package com.app.administradorfarmadon.compras.pagos.ui

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.ChevronUp
import compose.icons.feathericons.CreditCard
import compose.icons.feathericons.DollarSign
import compose.icons.feathericons.FileText
import compose.icons.feathericons.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.pagos.logica.EtiquetaMetodoPago
import com.app.administradorfarmadon.compras.pagos.logica.PagosMixtosEditorState
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import java.util.Locale

/**
 * Selector táctil y silencioso de métodos de pago bajo el estándar R31 (Apple Pay / Linear).
 *
 * Presenta las cuentas del negocio en una superficie agrupada limpia de una sola capa
 * (`EstiloApple.fondoPista` con separadores de pelo), donde el nombre del método
 * ("Yape", "Efectivo") se separa del detalle de cuenta ("915152833 · jeovanny") y el
 * importe se visualiza con tipografía tabular a la derecha, sin párrafos ni tarjetas
 * anidadas. Cero reglas de negocio aquí: la verdad vive en [PagosMixtosEditorState].
 *
 * @param estado Estado y operaciones reactivas del editor mixto.
 * @param modificador Modificador visual externo de Compose.
 * @param soloLectura Indica si los campos se dibujan bloqueados.
 * @param simboloMoneda Símbolo monetario canónico del contrato fiscal (F3).
 */
@Composable
fun PagosMixtosEditor(
    estado: PagosMixtosEditorState,
    modificador: Modifier = Modifier,
    soloLectura: Boolean = false,
    simboloMoneda: String = "",
) {
    val esMetodoUnicoAuto = estado.autoCompletarTotalUnicoMetodo && estado.filas.size == 1

    Column(
        modifier = modificador.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (estado.filas.size > 1 && estado.montoMaximoActual > 0.0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                InsigniaCapsula(
                    texto = "${estado.filas.size} métodos",
                    color = EstiloApple.acento
                )
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", estado.sumaPorciones)} / ${String.format(Locale.US, "%.2f", estado.montoMaximoActual)}",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (estado.sumaExcedeTotal) EstiloApple.rojo else FDColors.TextSecondary
                )
            }
        }

        // Bloque agrupado iOS de una sola capa (Bento / Apple Pay sheet)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(EstiloApple.fondoPista)
        ) {
            estado.opcionesMetodo.forEachIndexed { index, opcion ->
                val filaSeleccionada = estado.filas.firstOrNull { it.metodo == opcion }
                val usado = filaSeleccionada != null
                val nombrePrincipal = EtiquetaMetodoPago.nombreCorto(opcion)
                val subtituloCuenta = EtiquetaMetodoPago.detalleCuenta(opcion)
                val iconoMetodo = iconoParaMetodoPago(nombrePrincipal)

                if (index > 0) {
                    SeparadorFino()
                }

                FilaMetodoPagoApplePay(
                    nombrePrincipal = nombrePrincipal,
                    subtituloCuenta = subtituloCuenta,
                    icono = iconoMetodo,
                    seleccionado = usado,
                    fila = filaSeleccionada,
                    esMetodoUnicoAuto = esMetodoUnicoAuto,
                    montoMaximoActual = estado.montoMaximoActual,
                    montoMaximoFila = filaSeleccionada?.let { estado.montoMaximoParaFila(it.id) } ?: 0.0,
                    simboloMoneda = simboloMoneda,
                    soloLectura = soloLectura,
                    onAlternarSeleccion = {
                        if (usado) {
                            estado.quitarPorMetodo(opcion)
                        } else {
                            estado.agregarMetodoEspecifico(opcion)
                        }
                    },
                    onMontoCambio = { nuevoMonto ->
                        filaSeleccionada?.let { estado.cambiarMonto(it.id, nuevoMonto) }
                    },
                    onOperacionCambio = { nuevaOperacion ->
                        filaSeleccionada?.let { estado.cambiarOperacion(it.id, nuevaOperacion) }
                    }
                )
            }
        }

        // Solo se muestra alerta en línea si existe un exceso real en pago dividido (R31 §3)
        val estaExcedido = estado.sumaExcedeTotal || estado.algunaPorcionExcede
        if (estaExcedido && estado.estadoVerificacion.isNotBlank()) {
            NotaEnLineaApple(
                icono = FeatherIcons.AlertTriangle,
                texto = estado.estadoVerificacion,
                color = EstiloApple.rojo
            )
        }
    }
}

/**
 * Fila limpia estilo Apple Pay para elegir un método o cuenta de pago sin bordes anidados.
 */
@Composable
private fun FilaMetodoPagoApplePay(
    nombrePrincipal: String,
    subtituloCuenta: String,
    icono: ImageVector,
    seleccionado: Boolean,
    fila: PagosMixtosEditorState.FilaPago?,
    esMetodoUnicoAuto: Boolean,
    montoMaximoActual: Double,
    montoMaximoFila: Double,
    simboloMoneda: String,
    soloLectura: Boolean,
    onAlternarSeleccion: () -> Unit,
    onMontoCambio: (String) -> Unit,
    onOperacionCambio: (String) -> Unit
) {
    val fondoFila = if (seleccionado) {
        EstiloApple.acento.copy(alpha = if (FDColors.isDark) 0.14f else 0.08f)
    } else {
        Color.Transparent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(fondoFila)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .toqueApple(enabled = !soloLectura, onClick = onAlternarSeleccion)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (seleccionado) {
                            EstiloApple.acento.copy(alpha = 0.18f)
                        } else {
                            EstiloApple.fondoTarjeta.copy(alpha = 0.65f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = if (seleccionado) EstiloApple.acento else FDColors.TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = nombrePrincipal,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtituloCuenta.isNotBlank()) {
                    Text(
                        text = subtituloCuenta,
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (seleccionado && esMetodoUnicoAuto && montoMaximoActual > 0.0) {
                Text(
                    text = "$simboloMoneda " + String.format(Locale.US, "%.2f", montoMaximoActual),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.acento,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (seleccionado) EstiloApple.acento else Color.Transparent
                    )
                    .then(
                        if (!seleccionado) {
                            Modifier.border(1.5.dp, FDColors.TextTertiary.copy(alpha = 0.4f), CircleShape)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (seleccionado) {
                    Icon(
                        imageVector = FeatherIcons.Check,
                        contentDescription = "Seleccionado",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        if (seleccionado && fila != null) {
            val necesitaOperacion = EtiquetaMetodoPago.requiereOperacion(fila.metodo)
            var operacionAbierta by remember(fila.id) { mutableStateOf(fila.operacion.isNotBlank()) }
            val requiereMostrarDetalle = !esMetodoUnicoAuto || necesitaOperacion

            if (requiereMostrarDetalle) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 58.dp, end = 14.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!esMetodoUnicoAuto) {
                        MontoFilaPagoApple(
                            valor = fila.montoTexto,
                            onValorCambio = onMontoCambio,
                            simboloMoneda = simboloMoneda,
                            maximo = montoMaximoFila,
                            excede = fila.montoTexto.replace(',', '.').toDoubleOrNull()
                                ?.let {
                                    it > montoMaximoFila + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
                                } ?: false,
                            habilitado = !soloLectura,
                            campoTactilId = "pago_monto_${fila.id}",
                            etiquetaTactil = "Monto ($nombrePrincipal)",
                        )
                    }

                    if (necesitaOperacion) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .toqueApple(enabled = true) {
                                    operacionAbierta = !operacionAbierta
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (operacionAbierta) "Ocultar N° de operación" else "+ N° de operación (opcional)",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = EstiloApple.acento
                            )
                            Icon(
                                imageVector = if (operacionAbierta) FeatherIcons.ChevronUp else FeatherIcons.ChevronDown,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (operacionAbierta || fila.operacion.isNotBlank()) {
                            CampoEtiquetaApple(
                                valor = fila.operacion,
                                onValorCambio = onOperacionCambio,
                                etiqueta = "N° de operación",
                                placeholder = "Código de operación",
                                habilitado = !soloLectura,
                                campoModifier = Modifier.vioraKeyboard(
                                    idCampo = "pago_op_${fila.id}",
                                    etiqueta = "N° de operación ($nombrePrincipal)",
                                    valorActual = fila.operacion,
                                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                                    habilitado = !soloLectura,
                                    placeholder = "Código de operación",
                                    longitudMaxima = 40,
                                    alCambiarValor = onOperacionCambio
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Monto de una porción editable en el sitio: cifra grande, símbolo del negocio
 * y píldora "Todo" que llena el máximo de esa fila. Sin caja gris de formulario.
 */
@Composable
private fun MontoFilaPagoApple(
    valor: String,
    onValorCambio: (String) -> Unit,
    simboloMoneda: String,
    maximo: Double,
    excede: Boolean,
    habilitado: Boolean,
    campoTactilId: String,
    etiquetaTactil: String,
) {
    Column(
        modifier = Modifier.visibleSobreTeclado(56.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Monto",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = simboloMoneda,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextTertiary
                )
                val estadoValor = rememberTextoSincronizado(valor, onValorCambio)
                BasicTextFieldAutoAjustable(
                    value = estadoValor.value,
                    onValueChange = { estadoValor.onValueChange(it) },
                    enabled = habilitado,
                    singleLine = true,
                    tamanoMinimoSp = 10.5f,
                    textStyle = EstiloApple.cuerpo.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (excede) EstiloApple.rojo else EstiloApple.acento,
                        textAlign = TextAlign.End,
                        fontFeatureSettings = "tnum"
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    decorationBox = { campo ->
                        if (estadoValor.value.text.isBlank()) {
                            Text(
                                text = "0.00",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FDColors.TextTertiary,
                                    textAlign = TextAlign.End
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        campo()
                    },
                    modifier = Modifier
                        .width(92.dp)
                        .vioraKeyboard(
                            idCampo = campoTactilId,
                            etiqueta = etiquetaTactil,
                            valorActual = estadoValor.value.text,
                            modo = ModoTecladoViora.NUMERICO_DECIMAL,
                            habilitado = habilitado,
                            placeholder = "0.00",
                            longitudMaxima = 14,
                            alCambiarValor = { estadoValor.onTextoDirecto(it) }
                        )
                )
                Surface(
                    color = EstiloApple.acento.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.5.dp, EstiloApple.acento.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = habilitado && maximo > 0.0) {
                            onValorCambio(String.format(Locale.US, "%.2f", maximo))
                        }
                ) {
                    Text(
                        text = "Todo",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.acento
                        ),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
        if (excede) {
            Text(
                text = "Máx. $simboloMoneda ${String.format(Locale.US, "%.2f", maximo)}",
                style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                color = EstiloApple.rojo
            )
        }
    }
}

/**
 * Devuelve un ícono limpio para cada familia de método de pago.
 */
private fun iconoParaMetodoPago(nombreCorto: String): ImageVector {
    val n = nombreCorto.lowercase(Locale.ROOT)
    return when {
        n.contains("yape") || n.contains("plin") || n.contains("qr") || n.contains("billetera") ->
            FeatherIcons.Tag
        n.contains("transferencia") || n.contains("banco") || n.contains("depósito") || n.contains("deposito") ->
            FeatherIcons.CreditCard
        n.contains("cheque") || n.contains("letra") ->
            FeatherIcons.FileText
        else ->
            FeatherIcons.DollarSign
    }
}
