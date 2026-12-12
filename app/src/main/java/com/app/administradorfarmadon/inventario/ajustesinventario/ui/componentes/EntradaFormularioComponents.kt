package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.SelectorVencimientoPadre
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Selector de origen nativo Apple estilo Segmented Control iPadOS.
 *
 * Ofrece acceso táctil inmediato a los motivos de entrada física
 * ("Inventario en anaquel", "Muestra médica", "Donación") sin menús desplegables
 * ni estados bloqueados.
 *
 * @param motivoSeleccionado Motivo actual seleccionado.
 * @param onSeleccionar Notificación al cambiar el motivo de entrada.
 * @param modifier Modificador opcional del contenedor.
 */
@Composable
internal fun FilaOrigenEntradaApple(
    motivoSeleccionado: MotivoEntradaItem?,
    onSeleccionar: (MotivoEntradaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = EstiloApple.fondoPista,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(2.5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            MOTIVOS_ENTRADA.forEach { motivo ->
                val seleccionado = motivo.tipo == motivoSeleccionado?.tipo
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (seleccionado) EstiloApple.fondoTarjeta else Color.Transparent,
                    shadowElevation = if (seleccionado) 2.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable { onSeleccionar(motivo) }
                ) {
                    Text(
                        text = motivo.titulo,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (seleccionado) FDColors.TextPrimary else FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * Fila estilo Inset Grouped para el ingreso del código de lote físico.
 *
 * @param loteNumero Texto actual del lote.
 * @param onLoteNumeroChange Notificación al modificar el texto (convertido a mayúsculas).
 * @param esError Verdadero si el lote presenta conflicto comercial.
 * @param modifier Modificador opcional.
 */
@Composable
internal fun FilaLoteFisicoApple(
    loteNumero: String,
    onLoteNumeroChange: (String) -> Unit,
    esError: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Lote físico",
            style = EstiloApple.cuerpo,
            color = FDColors.TextPrimary,
            modifier = Modifier.widthIn(min = 90.dp)
        )

        val estadoLote = rememberTextoSincronizado(loteNumero) { onLoteNumeroChange(it.uppercase()) }
        BasicTextFieldAutoAjustable(
            value = estadoLote.value,
            onValueChange = { nuevo ->
                estadoLote.onValueChange(nuevo.copy(text = nuevo.text.uppercase()))
            },
            singleLine = true,
            textStyle = EstiloApple.cuerpo.copy(
                color = if (esError) FDColors.Error else FDColors.TextPrimary,
                textAlign = TextAlign.Start,
                fontWeight = FontWeight.Medium
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            modifier = Modifier
                .weight(1f)
                .vioraKeyboard(
                    idCampo = "entrada_form_lote",
                    etiqueta = "Lote físico",
                    valorActual = estadoLote.value.text,
                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                    placeholder = "Ej: LOT-2028-X",
                    alCambiarValor = { estadoLote.onTextoDirecto(it.uppercase()) }
                )
                .visibleSobreTeclado(48.dp),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (loteNumero.isBlank()) {
                        Text(
                            text = "Ej: LOT-2028-X",
                            style = EstiloApple.cuerpo.copy(
                                color = FDColors.TextTertiary,
                                textAlign = TextAlign.Start
                            )
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

/**
 * Fila estilo Inset Grouped para la fecha de vencimiento (mes/año).
 *
 * @param vencimiento Cadena de vencimiento en formato "MM/AAAA".
 * @param onVencimientoChange Notificación al elegir fecha.
 * @param modifier Modificador opcional.
 */
@Composable
internal fun FilaVenceApple(
    vencimiento: String,
    onVencimientoChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Vence",
            style = EstiloApple.cuerpo,
            color = FDColors.TextPrimary,
            modifier = Modifier.widthIn(min = 80.dp)
        )

        SelectorVencimientoPadre(
            vencimiento = vencimiento,
            onVencimientoChange = onVencimientoChange,
            modifier = Modifier.widthIn(max = 180.dp)
        )
    }
}

/**
 * Stepper nativo de iPadOS/Apple para ingreso físico de stock.
 *
 * Cápsula compacta de 36dp con botones táctiles [ − | 1 | + ] y campo numérico central.
 *
 * @param cantidad Valor numérico actual.
 * @param onCantidadCambio Notificación de cambio.
 * @param habilitado Permite pulsar o editar.
 * @param modifier Modificador de diseño.
 */
@Composable
internal fun StepperEntradaApple(
    cantidad: Double,
    onCantidadCambio: (Double) -> Unit,
    habilitado: Boolean,
    modifier: Modifier = Modifier
) {
    val cantStr = if (cantidad % 1.0 == 0.0) cantidad.toInt().toString() else cantidad.toString()

    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(EstiloApple.fondoCampo)
            .border(0.5.dp, EstiloApple.separador, RoundedCornerShape(9.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Botón Menos
        Box(
            modifier = Modifier
                .size(36.dp)
                .toqueApple(enabled = habilitado && cantidad > 1.0) {
                    val nueva = (cantidad - 1.0).coerceAtLeast(1.0)
                    onCantidadCambio(nueva)
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "−",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (habilitado && cantidad > 1.0) EstiloApple.acento else FDColors.TextTertiary
            )
        }

        Box(
            modifier = Modifier
                .width(0.5.dp)
                .height(20.dp)
                .background(EstiloApple.separador)
        )

        // Campo numérico central
        BasicTextFieldAutoAjustable(
            value = cantStr,
            onValueChange = { str ->
                val limpio = str.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
                val num = limpio.toDoubleOrNull() ?: 1.0
                onCantidadCambio(num.coerceIn(1.0, 999999.0))
            },
            enabled = habilitado,
            singleLine = true,
            textStyle = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            cursorBrush = SolidColor(EstiloApple.acento),
            modifier = Modifier
                .width(48.dp)
                .vioraKeyboard(
                    idCampo = "entrada_form_cant",
                    etiqueta = "Cantidad",
                    valorActual = cantStr,
                    modo = ModoTecladoViora.NUMERICO_DECIMAL,
                    habilitado = habilitado,
                    longitudMaxima = 8,
                    alCambiarValor = { str ->
                        val limpio = str.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
                        val num = limpio.toDoubleOrNull() ?: 1.0
                        onCantidadCambio(num.coerceIn(1.0, 999999.0))
                    }
                )
                .visibleSobreTeclado(48.dp),
            decorationBox = { campo ->
                Box(contentAlignment = Alignment.Center) {
                    campo()
                }
            }
        )

        Box(
            modifier = Modifier
                .width(0.5.dp)
                .height(20.dp)
                .background(EstiloApple.separador)
        )

        // Botón Más
        Box(
            modifier = Modifier
                .size(36.dp)
                .toqueApple(enabled = habilitado) {
                    onCantidadCambio((cantidad + 1.0).coerceAtMost(999999.0))
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (habilitado) EstiloApple.acento else FDColors.TextTertiary
            )
        }
    }
}

/**
 * Fila estilo Inset Grouped para visualizar o ingresar el costo unitario referencial.
 *
 * @param costoTexto Texto numérico del costo.
 * @param onCostoTextoChange Notificación de cambio.
 * @param subtitulo Explicación contextual ("Valor base" o "Opcional / sin factura").
 * @param modifier Modificador opcional.
 */
@Composable
internal fun FilaCostoUnitarioApple(
    costoTexto: String,
    onCostoTextoChange: (String) -> Unit,
    subtitulo: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = "Costo unitario",
                style = EstiloApple.cuerpo,
                color = FDColors.TextPrimary
            )
            Text(
                text = subtitulo,
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = MonedaHelper.simboloMoneda(),
                style = EstiloApple.cuerpo.copy(
                    color = FDColors.TextSecondary,
                    fontWeight = FontWeight.Medium
                )
            )
            val estadoCosto = rememberTextoSincronizado(costoTexto) {
                onCostoTextoChange(it.filter { c -> c.isDigit() || c == '.' || c == ',' }.replace(',', '.'))
            }
            BasicTextFieldAutoAjustable(
                value = estadoCosto.value,
                onValueChange = { nuevo ->
                    val limpio = nuevo.text.filter { c -> c.isDigit() || c == '.' || c == ',' }.replace(',', '.')
                    estadoCosto.onValueChange(nuevo.copy(text = limpio, selection = androidx.compose.ui.text.TextRange(limpio.length.coerceAtMost(nuevo.selection.start))))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = EstiloApple.cuerpo.copy(
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.End,
                    fontWeight = FontWeight.SemiBold
                ),
                cursorBrush = SolidColor(EstiloApple.acento),
                modifier = Modifier
                    .width(70.dp)
                    .vioraKeyboard(
                        idCampo = "entrada_form_costo",
                        etiqueta = "Costo (${MonedaHelper.simboloMoneda()})",
                        valorActual = estadoCosto.value.text,
                        modo = ModoTecladoViora.NUMERICO_DECIMAL,
                        placeholder = "0.00",
                        longitudMaxima = 10,
                        alCambiarValor = {
                            estadoCosto.onTextoDirecto(
                                it.filter { c -> c.isDigit() || c == '.' || c == ',' }.replace(',', '.')
                            )
                        }
                    )
                    .visibleSobreTeclado(48.dp),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterEnd) {
                        if (costoTexto.isBlank()) {
                            Text(
                                text = "0.00",
                                style = EstiloApple.cuerpo.copy(
                                    color = FDColors.TextTertiary,
                                    textAlign = TextAlign.End
                                )
                            )
                        }
                        inner()
                    }
                }
            )
        }
    }
}

/**
 * Sección de observación colapsable con costo visual cero por defecto (R22/Apple HIG).
 *
 * @param nota Texto escrito de la observación.
 * @param onNotaChange Notificación de cambio.
 * @param abierta Estado de expansión actual.
 * @param onToggleAbierta Alterna visibilidad.
 * @param modifier Modificador opcional.
 */
@Composable
internal fun SeccionDetalleAdicionalApple(
    nota: String,
    onNotaChange: (String) -> Unit,
    abierta: Boolean,
    onToggleAbierta: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .toqueApple { onToggleAbierta() },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (nota.isBlank()) "+ Agregar nota o detalle de auditoría…" else "Nota: \"$nota\"",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (nota.isBlank()) EstiloApple.acento else FDColors.TextPrimary
            )
            Icon(
                imageVector = if (abierta) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (abierta) "Colapsar observación" else "Expandir observación",
                tint = EstiloApple.acento,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(
            visible = abierta,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CampoInsetApple(
                    valor = nota,
                    onValorChange = onNotaChange,
                    placeholder = "Ej.: Mercadería de prueba entregada por el visitador…",
                    icono = Icons.Outlined.EditNote
                )
                Text(
                    text = "Quedará registrado en el Kardex del producto.",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = FDColors.TextTertiary,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
    }
}

/**
 * Tarjeta de impacto en vivo que previsualiza el nuevo stock resultante en sistema.
 *
 * @param stockActual Stock actual disponible en sistema.
 * @param cantidadIngresada Cantidad que se sumará.
 * @param empaque Nombre del empaque o unidad física.
 * @param modifier Modificador opcional.
 */
@Composable
internal fun TarjetaImpactoStockApple(
    stockActual: Double,
    cantidadIngresada: Double,
    producto: MoldeProductos,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        color = FDColors.Success.copy(alpha = 0.08f),
        border = BorderStroke(0.5.dp, FDColors.Success.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Nuevo stock en sistema:",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = FDColors.Success
            )
            val nuevoStock = stockActual + cantidadIngresada
            Text(
                text = "${FormatoCantidadInventario.formatear(nuevoStock, producto)} " +
                    "(+${FormatoCantidadInventario.formatear(cantidadIngresada, producto)})",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = FDColors.Success
                )
            )
        }
    }
}
