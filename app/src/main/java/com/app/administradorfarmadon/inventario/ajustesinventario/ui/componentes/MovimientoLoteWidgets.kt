package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.CapturaPresentaciones
import com.app.administradorfarmadon.inventario.compartido.logica.FilaCapturaPresentacion
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado

/**
 * Pastillas para elegir cuál presentación real se está editando.
 *
 * Cambiar de pastilla solo mueve el contador grande a esa presentación: las
 * cantidades ya capturadas en las demás se conservan, para poder mover, por
 * ejemplo, una caja y dos blísteres en la misma operación.
 *
 * @param captura Presentaciones reales del producto.
 * @param indiceSeleccionado Presentación activa.
 * @param habilitado Permite elegir.
 * @param onSeleccionar Aviso con el índice elegido.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectorPresentacionCompacta(
    captura: CapturaPresentaciones,
    indiceSeleccionado: Int,
    habilitado: Boolean,
    onSeleccionar: (Int) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        captura.filas.forEachIndexed { indice, item ->
            val seleccionado = indice == indiceSeleccionado
            Surface(
                color = if (seleccionado) {
                    EstiloApple.acento.copy(alpha = 0.12f)
                } else {
                    EstiloApple.fondoPista
                },
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    0.5.dp,
                    if (seleccionado) {
                        EstiloApple.acento.copy(alpha = 0.45f)
                    } else {
                        EstiloApple.separador
                    }
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = habilitado) { onSeleccionar(indice) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = item.etiqueta,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (seleccionado) EstiloApple.acento else FDColors.TextPrimary
                    )
                    item.detalle?.let { detalle ->
                        Text(
                            text = detalle,
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Contador central grande de la presentación activa.
 *
 * Los botones y la cifra actúan solo sobre esa presentación; el total de la
 * mezcla lo controla [CapturaPresentaciones] con el disponible real del lote.
 *
 * @param fila Presentación activa.
 * @param valorTexto Cantidad escrita en palabras.
 * @param habilitado Permite editar.
 * @param puedeRestar Permite bajar.
 * @param puedeSumar Permite subir sin pasar el disponible.
 * @param onMenos Resta una unidad.
 * @param onMas Suma una unidad.
 */
@Composable
internal fun ContadorCantidadCompacto(
    fila: FilaCapturaPresentacion?,
    valorTexto: String,
    habilitado: Boolean,
    puedeRestar: Boolean,
    puedeSumar: Boolean,
    onMenos: () -> Unit,
    onMas: () -> Unit,
    onValorEdicion: ((Double) -> Unit)? = null
) {
    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.separador),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BotonPasoCompacto(
                simbolo = "−",
                habilitado = habilitado && puedeRestar,
                onClick = onMenos
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .visibleSobreTeclado(72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (onValorEdicion != null) {
                    var textoLocal by remember(valorTexto) { mutableStateOf(valorTexto) }
                    LaunchedEffect(valorTexto) { textoLocal = valorTexto }
                    BasicTextFieldAutoAjustable(
                        value = textoLocal,
                        onValueChange = { texto ->
                            val permiteDecimales = fila?.permiteDecimales ?: false
                            if (permiteDecimales) {
                                val limpio = texto
                                    .filter { it.isDigit() || it == '.' || it == ',' }
                                    .replace(',', '.')
                                if (limpio.count { it == '.' } <= 1) {
                                    textoLocal = limpio
                                    if (limpio.isNotEmpty() && limpio != "." && !limpio.endsWith(".")) {
                                        onValorEdicion(limpio.toDoubleOrNull() ?: 0.0)
                                    }
                                }
                            } else {
                                val digitos = texto.filter { it.isDigit() }.take(6)
                                textoLocal = digitos
                                onValorEdicion((digitos.toIntOrNull() ?: 0).toDouble())
                            }
                        },
                        enabled = habilitado,
                        singleLine = true,
                        textStyle = EstiloApple.tituloSeccion.copy(
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center,
                            color = FDColors.TextPrimary
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if ((fila?.permiteDecimales ?: false)) KeyboardType.Decimal else KeyboardType.Number
                        ),
                        cursorBrush = SolidColor(EstiloApple.acento),
                        modifier = Modifier
                            .fillMaxWidth()
                            .vioraKeyboard(
                                idCampo = "mov_lote_cant_${fila?.etiqueta ?: "u"}",
                                etiqueta = "Cantidad (${fila?.etiqueta ?: "unidad"})",
                                valorActual = textoLocal,
                                modo = if ((fila?.permiteDecimales ?: false)) ModoTecladoViora.NUMERICO_DECIMAL else ModoTecladoViora.NUMERICO_ENTERO,
                                habilitado = habilitado,
                                longitudMaxima = 8,
                                alCambiarValor = { texto ->
                                    val permiteDecimales = fila?.permiteDecimales ?: false
                                    if (permiteDecimales) {
                                        val limpio = texto
                                            .filter { it.isDigit() || it == '.' || it == ',' }
                                            .replace(',', '.')
                                        if (limpio.count { it == '.' } <= 1) {
                                            textoLocal = limpio
                                            if (limpio.isNotEmpty() && limpio != "." && !limpio.endsWith(".")) {
                                                onValorEdicion(limpio.toDoubleOrNull() ?: 0.0)
                                            }
                                        }
                                    } else {
                                        val digitos = texto.filter { it.isDigit() }.take(6)
                                        textoLocal = digitos
                                        onValorEdicion((digitos.toIntOrNull() ?: 0).toDouble())
                                    }
                                }
                            )
                    )
                } else {
                    Text(
                        text = valorTexto,
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = buildString {
                        append(fila?.etiqueta?.lowercase() ?: "unidad")
                        fila?.detalle?.let { append(" · $it") }
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BotonPasoCompacto(
                simbolo = "+",
                habilitado = habilitado && puedeSumar,
                onClick = onMas
            )
        }
    }
}

/**
 * Línea compacta con el desglose de la mezcla capturada.
 *
 * Solo aparece cuando hay dos o más presentaciones con cantidad, para no
 * repetir lo que ya dice el contador grande: «Llevas: 1 caja + 2 blísteres».
 *
 * @param captura Captura con las cantidades de cada presentación.
 */
@Composable
internal fun DesgloseCapturaCompacto(captura: CapturaPresentaciones) {
    val presentacionesConCantidad = captura.filas.count { it.tieneCantidad }
    if (presentacionesConCantidad < 2) return
    Text(
        text = "Llevas: ${captura.textoCaptura()}",
        style = EstiloApple.auxiliar.copy(
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        ),
        color = FDColors.TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Botón circular de paso del contador.
 *
 * @param simbolo Signo visible (− o +).
 * @param habilitado Permite tocarlo.
 * @param onClick Ajusta la cantidad.
 */
@Composable
internal fun BotonPasoCompacto(
    simbolo: String,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (habilitado) EstiloApple.fondoTarjeta else EstiloApple.fondoPista,
        shape = CircleShape,
        border = BorderStroke(
            0.5.dp,
            if (habilitado) EstiloApple.separador else EstiloApple.separador.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = habilitado) { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = simbolo,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (habilitado) FDColors.TextPrimary else FDColors.TextDisabled
            )
        }
    }
}

/**
 * Línea de saldo que queda después del movimiento.
 *
 * @param etiqueta Qué representa el saldo.
 * @param valor Cantidad ya formateada.
 */
@Composable
internal fun ResumenSaldoCompacto(
    etiqueta: String,
    valor: String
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
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            ),
            color = FDColors.TextPrimary
        )
    }
}
