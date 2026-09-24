package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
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

    POSSideSheet(
        visible = true,
        onClose = onDismiss,
        titulo = "Aplicar Descuento",
        ancho = 560.dp,
        acciones = {
            if (uiState.descuento > 0.0) {
                OutlinedButton(
                    onClick = { onAplicar(0.0) },
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = FDShapes.Small
                ) {
                    Text("Quitar", color = FDColors.Error)
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(42.dp),
                shape = FDShapes.Small
            ) {
                Text("Cancelar", color = FDColors.TextSecondary)
            }

            Button(
                onClick = { onAplicar(montoCalculado) },
                enabled = puedeAplicar,
                modifier = Modifier.weight(1.3f).height(42.dp),
                shape = FDShapes.Small,
                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
            ) {
                Text("APLICAR", style = FDType.Label.copy(fontWeight = FontWeight.Black))
            }
        },
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Resumen del Subtotal
                Surface(
                    color = FDColors.InputBackground,
                    shape = FDShapes.Small,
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = {
                            if (!modoPorcentaje) {
                                modoPorcentaje = true
                                inputStr = if (pctCalculado > 0.0) String.format(Locale.US, "%.1f", pctCalculado) else ""
                            }
                        },
                        shape = FDShapes.Small,
                        color = if (modoPorcentaje) FDColors.Primary else FDColors.InputBackground,
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "Porcentaje (%)",
                                style = FDType.Label.copy(fontWeight = if (modoPorcentaje) FontWeight.Black else FontWeight.Medium),
                                color = if (modoPorcentaje) FDColors.PrimaryText else FDColors.TextSecondary
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            if (modoPorcentaje) {
                                modoPorcentaje = false
                                inputStr = if (montoCalculado > 0.0) String.format(Locale.US, "%.2f", montoCalculado) else ""
                            }
                        },
                        shape = FDShapes.Small,
                        color = if (!modoPorcentaje) FDColors.Primary else FDColors.InputBackground,
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "Monto ($simboloMoneda)",
                                style = FDType.Label.copy(fontWeight = if (!modoPorcentaje) FontWeight.Black else FontWeight.Medium),
                                color = if (!modoPorcentaje) FDColors.PrimaryText else FDColors.TextSecondary
                            )
                        }
                    }
                }

                // Input de Valor
                OutlinedTextField(
                    value = inputStr,
                    onValueChange = { inputStr = it },
                    label = { Text(if (modoPorcentaje) "Porcentaje de descuento (%)" else "Monto a descontar ($simboloMoneda)") },
                    placeholder = { Text(if (modoPorcentaje) "Ej: 5" else "Ej: 10.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = FDShapes.Small,
                    modifier = Modifier.fillMaxWidth()
                )

                // Equivalencia y Topes de Sede
                Surface(
                    color = FDColors.InputBackground.copy(alpha = 0.5f),
                    shape = FDShapes.Small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Equivalente:", style = FDType.Caption, color = FDColors.TextSecondary)
                            Text("- $simboloMoneda ${String.format(Locale.US, "%.2f", montoCalculado)} ($pctCalculado%)", style = FDType.Numeric.copy(fontWeight = FontWeight.Bold, color = if (excedeTope) FDColors.Error else FDColors.Success, fontSize = 12.sp))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tope de la sede:", style = FDType.Caption, color = FDColors.TextTertiary)
                            Text("Máx ${posConfig.descuento.maxPct}% o $simboloMoneda ${String.format(Locale.US, "%.2f", posConfig.descuento.maxMonto)}", style = FDType.Caption.copy(fontWeight = FontWeight.Bold), color = FDColors.TextSecondary)
                        }
                    }
                }

                // Reglas Fijas = Permiso Directo
                if (montoCalculado > 0.0) {
                    if (excedeTope) {
                        Surface(
                            color = FDColors.Warning.copy(alpha = 0.1f),
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.35f)),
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
                                        "El descuento supera el tope de la sede (${posConfig.descuento.maxPct}% o $simboloMoneda ${String.format(Locale.US, "%.2f", posConfig.descuento.maxMonto)}).",
                                        style = FDType.Caption,
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = FDColors.Success.copy(alpha = 0.08f),
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.3f)),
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
