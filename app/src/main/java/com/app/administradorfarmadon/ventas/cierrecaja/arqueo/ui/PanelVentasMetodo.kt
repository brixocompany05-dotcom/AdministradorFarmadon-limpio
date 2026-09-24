package com.app.administradorfarmadon.ventas.cierrecaja.arqueo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import java.util.Locale

/**
 * Panel de desglose de ventas por método de pago (Efectivo, Yape, Plin, Tarjeta, etc.).
 */
@Composable
fun PanelVentasMetodo(
    uiState: CierreCajaUiState,
    simboloMoneda: String
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    val ventasMap = uiState.estadoCaja.ventasPorMetodo
    val totalVentasTodas = ventasMap.values.sum()
    val esCiego = uiState.esCierreCiego
    val ventasVisibles = if (esCiego) ventasMap.filterKeys { it != "EFECTIVO" } else ventasMap

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Text(
                "Ventas por Método de Pago",
                style = FDType.Heading2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
            Text(
                "Desglose de recaudación según forma de cobro en mostrador",
                style = FDType.Caption.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
        }

        Surface(
            color = FDColors.InputBackground.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "MÉTODO DE PAGO",
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextTertiary
                )
                Text(
                    "TOTAL COBRADO",
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextTertiary
                )
            }
        }

        if (esCiego) {
            Text(
                "Efectivo oculto en conteo a ciegas: el resultado se muestra al confirmar.",
                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextSecondary
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (ventasVisibles.isEmpty()) {
                item {
                    POSEmptyState(
                        icono = Icons.Default.PointOfSale,
                        titulo = if (esCiego) "Efectivo oculto en conteo a ciegas" else "Sin ventas registradas",
                        subtitulo = if (esCiego) "Los montos en efectivo se revelan al confirmar el cierre."
                        else "Las ventas cobradas por efectivo, Yape, Plin o tarjetas aparecerán aquí."
                    )
                }
            } else {
                items(ventasVisibles.entries.toList()) { (metodo, total) ->
                    val nombreMetodo = when (metodo) {
                        "EFECTIVO" -> "Efectivo"
                        "YAPE" -> "Yape"
                        "PLIN" -> "Plin"
                        "TARJETA_POS" -> "Tarjeta POS"
                        "TRANSFERENCIA" -> "Transferencia"
                        "CHEQUE" -> "Cheque"
                        else -> metodo
                    }
                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                nombreMetodo,
                                style = FDType.Body.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                formatearMoneda(total),
                                style = FDType.Numeric.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

        Surface(
            color = FDColors.InputBackground,
            shape = FDShapes.Medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "TOTAL RECAUDADO",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = FDColors.TextSecondary
                    )
                )
                Text(
                    if (esCiego) "*** (Ciego)" else formatearMoneda(totalVentasTodas),
                    style = FDType.Numeric.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = if (esCiego) FDColors.TextSecondary else FDColors.Primary
                    )
                )
            }
        }
    }
}
