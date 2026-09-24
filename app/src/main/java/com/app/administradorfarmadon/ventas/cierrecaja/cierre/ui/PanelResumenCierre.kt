package com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.cierrecaja.logica.CierreCajaUiState
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import java.util.Locale
import kotlin.math.round

/**
 * Panel de resumen financiero del turno y gatillador del cierre definitivo.
 */
@Composable
fun PanelResumenCierre(
    uiState: CierreCajaUiState,
    simboloMoneda: String,
    observacionesTexto: String,
    onObservacionesChange: (String) -> Unit,
    onConfirmarCierre: () -> Unit
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    val p = uiState.estadoCaja
    val ventasEfectivoNeto = p.ventasPorMetodo["EFECTIVO"] ?: 0.0
    val ventasEfectivoBruto = round((ventasEfectivoNeto + p.devolucionesEfectivo) * 100.0) / 100.0

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            "Resumen Financiero y Cierre Definitivo",
            style = FDType.Heading2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextPrimary
        )
        if (uiState.configPosNoLeida) {
            Text(
                "Configuración no leída: conteo a ciegas por seguridad. El resultado completo se revela al cerrar.",
                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = FDColors.Warning
            )
        }

        Surface(
            color = FDColors.InputBackground.copy(alpha = 0.4f),
            shape = FDShapes.Medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ItemResumenCaja("Cajero a cargo", p.abiertoPorNombre.ifBlank { "Personal activo" })
                ItemResumenCaja("Apertura", p.fechaAperturaLegible())
                if (uiState.esCierreCiego) {
                    Text(
                        "Desglose de efectivo oculto en conteo a ciegas: el resultado se muestra al confirmar.",
                        style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextSecondary
                    )
                } else {
                    ItemResumenCaja("Fondo Inicial", formatearMoneda(p.fondoInicial))
                    ItemResumenCaja(
                        "Ventas Efectivo bruto (+)",
                        formatearMoneda(ventasEfectivoBruto)
                    )
                    ItemResumenCaja("Ingresos manuales (+)", formatearMoneda(p.ingresos))
                    ItemResumenCaja("Retiros (−)", formatearMoneda(p.retiros))
                    ItemResumenCaja(
                        "Devoluciones Efectivo (−)",
                        formatearMoneda(p.devolucionesEfectivo)
                    )
                }
                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
                if (uiState.esCierreCiego) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "ESPERADO EN CAJÓN",
                                style = FDType.Label.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = FDColors.Primary
                                )
                            )
                            Text(
                                "Modalidad Entrega Ciega Activa",
                                style = FDType.Caption.copy(fontSize = 10.sp, color = FDColors.TextTertiary)
                            )
                        }
                        Text(
                            "*** (Ciego)",
                            style = FDType.Numeric.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = FDColors.TextSecondary
                            )
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "ESPERADO EN CAJÓN",
                            style = FDType.Label.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = FDColors.Primary
                            )
                        )
                        Text(
                            formatearMoneda(p.efectivoEsperado),
                            style = FDType.Numeric.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                color = FDColors.Primary
                            )
                        )
                    }
                }
            }
        }

        FDTextField(
            value = observacionesTexto,
            onValueChange = onObservacionesChange,
            label = "OBSERVACIONES Y NOTAS DEL TURNO",
            placeholder = "Escriba notas relevantes del cierre (opcional)...",
            singleLine = false,
            minLines = 3,
            enabled = !uiState.procesandoAccion,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.weight(1f))

        Button(
            onClick = onConfirmarCierre,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = FDShapes.Small,
            colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary),
            enabled = !uiState.procesandoAccion
        ) {
            if (uiState.procesandoAccion) {
                CircularProgressIndicator(
                    color = FDColors.PrimaryText,
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(Icons.Default.Lock, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "CERRAR TURNO DE CAJA DEFINITIVAMENTE",
                    style = FDType.Label.copy(fontSize = 13.sp, fontWeight = FontWeight.Black)
                )
            }
        }
    }
}

@Composable
private fun ItemResumenCaja(label: String, valor: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = FDType.Caption.copy(fontSize = 12.sp), color = FDColors.TextSecondary)
        Text(
            valor,
            style = FDType.Numeric.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextPrimary
        )
    }
}
