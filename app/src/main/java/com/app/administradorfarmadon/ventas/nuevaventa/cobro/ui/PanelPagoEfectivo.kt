package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.Locale

/**
 * Panel de cobro en Efectivo con botones rápidos de billetes (S/10, S/20, S/50, S/100, S/200),
 * botón de Monto Exacto y cálculo en vivo del vuelto a entregar.
 */
@Composable
fun PanelPagoEfectivo(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    instancia: InstanciaPago?,
    montoInput: String,
    onMontoInputChange: (String) -> Unit,
    onActualizarLineas: (List<PagoVenta>) -> Unit
) {
    val montoInvalido = montoInput.isNotBlank() && MontoFormateador.normalizarMontoEstricto(montoInput) == null
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 1. Fila de Monto Recibido + Botón "Monto Exacto"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = FDColors.InputBackground,
                shape = FDShapes.Small,
                border = BorderStroke(1.dp, if (montoInvalido) FDColors.Error else FDColors.Border),
                modifier = Modifier.weight(1.2f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = simboloMoneda,
                        style = FDType.Numeric.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = FDColors.TextSecondary)
                    )
                    BasicTextField(
                        value = montoInput,
                        enabled = !uiState.procesandoCobro,
                        onValueChange = { nuevo ->
                            onMontoInputChange(nuevo)
                            if (nuevo.isBlank()) {
                                onActualizarLineas(
                                    listOf(
                                        PagoVenta(
                                            tipoId = "EFECTIVO",
                                            instanciaId = instancia?.id ?: "",
                                            nombreMetodo = "Efectivo",
                                            monto = 0.0,
                                            numeroOperacion = ""
                                        )
                                    )
                                )
                            } else {
                                val parsed = MontoFormateador.normalizarMontoEstricto(nuevo)
                                if (parsed != null) {
                                    onActualizarLineas(
                                        listOf(
                                            PagoVenta(
                                                tipoId = "EFECTIVO",
                                                instanciaId = instancia?.id ?: "",
                                                nombreMetodo = "Efectivo",
                                                monto = parsed,
                                                numeroOperacion = ""
                                            )
                                        )
                                    )
                                }
                            }
                        },
                        textStyle = FDType.Numeric.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = FDColors.TextPrimary
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (montoInput.isNotBlank()) {
                        IconButton(
                            onClick = {
                                onMontoInputChange("")
                                onActualizarLineas(
                                    listOf(
                                        PagoVenta(
                                            tipoId = "EFECTIVO",
                                            instanciaId = instancia?.id ?: "",
                                            nombreMetodo = "Efectivo",
                                            monto = 0.0,
                                            numeroOperacion = ""
                                        )
                                    )
                                )
                            },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                Icons.Default.Cancel,
                                contentDescription = "Limpiar",
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            val esMontoExacto = uiState.total > 0 && uiState.vuelto == 0.0 && uiState.montoFaltante <= 0.009
            OutlinedButton(
                onClick = {
                    val total = uiState.total
                    onMontoInputChange(String.format(Locale.US, "%.2f", total))
                    onActualizarLineas(
                        listOf(
                            PagoVenta(
                                tipoId = "EFECTIVO",
                                instanciaId = instancia?.id ?: "",
                                nombreMetodo = "Efectivo",
                                monto = total,
                                numeroOperacion = ""
                            )
                        )
                    )
                },
                shape = FDShapes.Small,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (esMontoExacto) FDColors.Primary.copy(alpha = 0.12f) else Color.Transparent,
                    contentColor = if (esMontoExacto) FDColors.Primary else FDColors.TextPrimary
                ),
                border = BorderStroke(1.dp, if (esMontoExacto) FDColors.Primary else FDColors.Border),
                modifier = Modifier.height(42.dp)
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = if (esMontoExacto) FDColors.Primary else FDColors.TextSecondary
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "Exacto",
                    style = FDType.Label.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                )
            }
        }
        if (montoInvalido) {
            Text(
                "Monto inválido",
                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = FDColors.Error
            )
        }

        // 2. Billetes Rápidos Cómodos
        val billetes = listOf("10", "20", "50", "100", "200")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            billetes.forEach { b ->
                val valBillete = b.toDouble()
                val esSel = montoInput.trim() == "$b.00" || montoInput.trim() == b
                Surface(
                    onClick = {
                        onMontoInputChange("$b.00")
                        onActualizarLineas(
                            listOf(
                                PagoVenta(
                                    tipoId = "EFECTIVO",
                                    instanciaId = instancia?.id ?: "",
                                    nombreMetodo = "Efectivo",
                                    monto = valBillete,
                                    numeroOperacion = ""
                                )
                            )
                        )
                    },
                    color = if (esSel) FDColors.Primary.copy(alpha = 0.15f) else FDColors.InputBackground,
                    shape = FDShapes.Small,
                    border = BorderStroke(1.dp, if (esSel) FDColors.Primary else FDColors.Border.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "$simboloMoneda $b",
                            style = FDType.Label.copy(
                                fontSize = 11.sp,
                                fontWeight = if (esSel) FontWeight.Black else FontWeight.Bold,
                                color = if (esSel) FDColors.Primary else FDColors.TextPrimary
                            )
                        )
                    }
                }
            }
        }

        // 3. Ficha de Vuelto de Alto Impacto
        Surface(
            color = if (uiState.montoFaltante > 0.009) FDColors.WarningSubtle else if (uiState.vuelto > 0.0) FDColors.SuccessSubtle else FDColors.InputBackground.copy(alpha = 0.4f),
            shape = FDShapes.Small,
            border = BorderStroke(1.dp, if (uiState.montoFaltante > 0.009) FDColors.Warning.copy(alpha = 0.4f) else if (uiState.vuelto > 0.0) FDColors.Success.copy(alpha = 0.4f) else FDColors.Border.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (uiState.montoFaltante > 0.009) "FALTA RECIBIR" else "VUELTO A ENTREGAR",
                        style = FDType.Caption.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.montoFaltante > 0.009) FDColors.Warning else FDColors.TextSecondary
                        )
                    )
                    Text(
                        text = if (uiState.montoFaltante > 0.009)
                            "Faltan $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.montoFaltante)} para cubrir el total"
                        else if (uiState.vuelto > 0.0)
                            "Entregar cambio al cliente"
                        else
                            "Monto exacto, sin cambio",
                        style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextTertiary)
                    )
                }
                Text(
                    text = if (uiState.montoFaltante > 0.009)
                        "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.montoFaltante)}"
                    else
                        "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.vuelto)}",
                    style = FDType.Numeric.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = if (uiState.montoFaltante > 0.009) FDColors.Warning else if (uiState.vuelto > 0.0) FDColors.Success else FDColors.TextPrimary
                    )
                )
            }
        }
    }
}
