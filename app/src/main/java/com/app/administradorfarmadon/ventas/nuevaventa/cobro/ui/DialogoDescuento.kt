package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.OutlinedCajaTextoAutoAjustable
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.Locale
import kotlin.math.round

@Composable
fun DialogoDescuento(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    onDismiss: () -> Unit,
    onAplicar: (monto: Double) -> Unit
) {
    val subtotal = uiState.subtotal
    val posConfig = uiState.posConfig

    var modoPorcentaje by remember { mutableStateOf(true) }
    var inputStr by remember {
        val pctInicial = if (subtotal > 0.0 && uiState.descuento > 0.0) (uiState.descuento / subtotal) * 100.0 else 0.0
        mutableStateOf(if (pctInicial > 0.0) String.format(Locale.US, "%.1f", pctInicial) else "")
    }

    val montoCalculado: Double = remember(inputStr, modoPorcentaje, subtotal) {
        val num = inputStr.toDoubleOrNull() ?: 0.0
        if (num <= 0.0) 0.0
        else if (modoPorcentaje) round((subtotal * (num / 100.0)) * 100.0) / 100.0
        else round(num * 100.0) / 100.0
    }

    val pctCalculado: Double = remember(montoCalculado, subtotal) {
        if (subtotal > 0.0) round(((montoCalculado / subtotal) * 100.0) * 10.0) / 10.0
        else 0.0
    }

    val excedeTope = posConfig.excedeLimitesDescuento(pctCalculado, montoCalculado)
    val puedeAplicar = montoCalculado > 0.0 && montoCalculado < subtotal && !excedeTope
    val topeTexto = remember(posConfig.descuento.maxPct, posConfig.descuento.maxMonto, simboloMoneda) {
        buildList {
            if (posConfig.descuento.maxPct > 0.0) add("${posConfig.descuento.maxPct}%")
            if (posConfig.descuento.maxMonto > 0.0) {
                add("$simboloMoneda ${String.format(Locale.US, "%.2f", posConfig.descuento.maxMonto)}")
            }
        }.joinToString(" o ").ifBlank { "Sin límite" }
    }

    val controllerVioraDesc = LocalVioraKeyboardController.current
    val focusManagerDesc = LocalFocusManager.current
    val confirmarDesdeTeclado = {
        controllerVioraDesc?.cerrar()
        focusManagerDesc.clearFocus(force = true)
        if (puedeAplicar) onAplicar(montoCalculado)
    }

    POSSideSheet(
        visible = true,
        onClose = onDismiss,
        titulo = "Aplicar Descuento",
        ancho = 560.dp,
        acciones = {
            if (uiState.descuento > 0.0) {
                BotonPastilla(
                    texto = "Quitar",
                    onClick = { onAplicar(0.0) },
                    colorTexto = EstiloApple.rojo,
                    colorFondo = EstiloApple.rojo.copy(alpha = 0.12f),
                    modifier = Modifier.weight(1f)
                )
            }

            BotonPastilla(
                texto = "Cancelar",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )

            BotonPastilla(
                texto = "Aplicar",
                onClick = { onAplicar(montoCalculado) },
                principal = true,
                habilitado = puedeAplicar,
                modifier = Modifier.weight(1.3f)
            )
        },
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Resumen del Subtotal
                Surface(
                    color = EstiloApple.fondoCampo,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Subtotal de la venta:", style = FDType.Body, color = FDColors.TextSecondary)
                        Text("$simboloMoneda ${String.format(Locale.US, "%.2f", subtotal)}", style = FDType.Numeric.copy(fontWeight = FontWeight.Black, fontSize = 15.sp))
                    }
                }

                // Selector de Modo: % Porcentaje o S/ Monto fijo
                SegmentoAppleControl(
                    segmentos = listOf(
                        SegmentoApple("PORCENTAJE", "Porcentaje (%)"),
                        SegmentoApple("MONTO", "Monto ($simboloMoneda)")
                    ),
                    seleccionado = if (modoPorcentaje) "PORCENTAJE" else "MONTO",
                    onSeleccion = { modoSel ->
                        if (modoSel == "PORCENTAJE" && !modoPorcentaje) {
                            modoPorcentaje = true
                            inputStr = if (pctCalculado > 0.0) String.format(Locale.US, "%.1f", pctCalculado) else ""
                        } else if (modoSel == "MONTO" && modoPorcentaje) {
                            modoPorcentaje = false
                            inputStr = if (montoCalculado > 0.0) String.format(Locale.US, "%.2f", montoCalculado) else ""
                        }
                    },
                    colorPista = EstiloApple.fondoPista,
                    modifier = Modifier.fillMaxWidth()
                )

                // Input de Valor
                OutlinedCajaTextoAutoAjustable(
                    value = inputStr,
                    onValueChange = { inputStr = it },
                    etiqueta = if (modoPorcentaje) "Porcentaje de descuento (%)" else "Monto a descontar ($simboloMoneda)",
                    placeholder = if (modoPorcentaje) "Ej: 5" else "Ej: 10.00",
                    iconoFin = if (inputStr.isNotEmpty()) {
                        {
                            IconButton(onClick = { inputStr = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Limpiar descuento",
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else null,
                    textStyle = FDType.Numeric.copy(fontSize = 15.sp, color = FDColors.TextPrimary),
                    placeholderStyle = FDType.Body.copy(fontSize = 13.5.sp),
                    placeholderColor = FDColors.TextTertiary,
                    etiquetaColor = FDColors.TextSecondary,
                    cursorColor = FDColors.Primary,
                    containerColor = EstiloApple.fondoCampo,
                    focusedBorderColor = EstiloApple.acento,
                    unfocusedBorderColor = FDColors.Border,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { confirmarDesdeTeclado() }),
                    shape = RoundedCornerShape(14.dp),
                    minHeight = 46.dp,
                    modifier = Modifier.fillMaxWidth(),
                    campoModifier = Modifier.vioraKeyboard(
                        idCampo = "pos_descuento_valor",
                        etiqueta = if (modoPorcentaje) "Descuento (%)" else "Descuento ($simboloMoneda)",
                        valorActual = inputStr,
                        modo = ModoTecladoViora.NUMERICO_DECIMAL,
                        placeholder = if (modoPorcentaje) "Ej: 5" else "Ej: 10.00",
                        longitudMaxima = 8,
                        cerrarAlListo = true,
                        alListo = confirmarDesdeTeclado,
                        alCambiarValor = { inputStr = it }
                    )
                )

                // Equivalencia y Topes de Sede
                Surface(
                    color = EstiloApple.fondoCampo,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Equivalente:", style = FDType.Caption, color = FDColors.TextSecondary)
                            Text("- $simboloMoneda ${String.format(Locale.US, "%.2f", montoCalculado)} ($pctCalculado%)", style = FDType.Numeric.copy(fontWeight = FontWeight.Bold, color = if (excedeTope) FDColors.Error else FDColors.Success, fontSize = 12.sp))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tope de la sede:", style = FDType.Caption, color = FDColors.TextTertiary)
                            Text("Tope: $topeTexto", style = FDType.Caption.copy(fontWeight = FontWeight.Bold), color = FDColors.TextSecondary)
                        }
                    }
                }

                // Reglas Fijas = Permiso Directo
                if (montoCalculado > 0.0) {
                    if (excedeTope) {
                        Surface(
                            color = FDColors.Warning.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = FDColors.Warning, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        "DESCUENTO FUERA DE TOPE",
                                        style = FDType.Caption.copy(fontWeight = FontWeight.Black),
                                        color = FDColors.Warning
                                    )
                                    Text(
                                        "El descuento supera el tope de la sede ($topeTexto).",
                                        style = FDType.Caption,
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = FDColors.Success.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.5.dp, FDColors.Success.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = FDColors.Success, modifier = Modifier.size(18.dp))
                                Text(
                                    "Dentro del tope de la sede. Se aplica directamente por el cajero.",
                                    style = FDType.Caption.copy(fontWeight = FontWeight.Bold),
                                    color = FDColors.Success
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}
